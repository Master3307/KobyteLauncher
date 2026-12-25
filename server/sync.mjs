// Kobyte sync: keeps settings, pack lists and own files of people who turned sync on. See README.md for the rules.
import { createHash, randomBytes, randomInt } from 'node:crypto';
import { createReadStream, createWriteStream, existsSync, mkdirSync, readdirSync, rmSync, statfsSync } from 'node:fs';
import { rename, rm, stat } from 'node:fs/promises';
import { createServer } from 'node:http';
import { join } from 'node:path';
import { DatabaseSync } from 'node:sqlite';
import { Transform } from 'node:stream';
import { pipeline } from 'node:stream/promises';

const GB = 1_000_000_000;
const DAY = 86_400_000;
export const defaults = {
  freeQuota: 3 * GB,
  paidQuota: 13 * GB,
  // Space promised to all accounts together. New accounts are refused when it is used up.
  capacity: 500 * GB,
  // Uploads stop before the disk, which other services use too, gets this full.
  keepFree: 100 * GB,
  // Cloudflare refuses uploads over 100 MB on the free plan, so the launcher has to split larger files.
  maxFile: 95_000_000,
  maxFiles: 20_000,
  inactiveDays: 365,
  emptyDays: 7,
  linkMinutes: 10,
};

const hash = (text) => createHash('sha256').update(text).digest('hex');
const letters = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
const code = (length) => Array.from({ length }, () => letters[randomInt(letters.length)]).join('');
const readable = (text) => text.match(/.{4}/g).join('-');
const normal = (text) => String(text ?? '').toUpperCase().replace(/[^A-Z0-9]/g, '');

class Refused extends Error {
  constructor(status, error, message) {
    super(message);
    this.status = status;
    this.error = error;
  }
}

/** Paths are only names in the database, never paths on this disk. They still end up on other computers. */
export function checkPath(path) {
  const parts = path.split('/');
  if (
    path.length > 300 ||
    /[\p{Cc}\\:*?"<>|]/u.test(path) ||
    parts.some((part) => part === '' || part === '.' || part === '..' || /[. ]$/.test(part))
  )
    throw new Refused(400, 'bad-path', 'This file name is not allowed');
  const name = parts.at(-1).toLowerCase();
  if (name === 'accounts.json') throw new Refused(400, 'secret', 'Sign-in data is never synced');
  if (/\.(jar|exe|dll|so|dylib|bat|cmd|msi)$/.test(name))
    throw new Refused(400, 'program', 'Mods and programs are not stored. Sync the pack list instead');
  return path;
}

export function createSync(dataDir, options = {}) {
  const config = { ...defaults, ...options };
  const users = join(dataDir, 'users');
  mkdirSync(users, { recursive: true, mode: 0o700 });
  const db = new DatabaseSync(join(dataDir, 'sync.db'));
  db.exec(`
    PRAGMA journal_mode = WAL;
    PRAGMA foreign_keys = ON;
    PRAGMA secure_delete = ON;
    CREATE TABLE IF NOT EXISTS accounts (
      id TEXT PRIMARY KEY, recovery TEXT NOT NULL UNIQUE, created INTEGER NOT NULL, seen INTEGER NOT NULL,
      paid_until INTEGER NOT NULL DEFAULT 0
    ) STRICT;
    CREATE TABLE IF NOT EXISTS devices (
      id TEXT PRIMARY KEY, account TEXT NOT NULL REFERENCES accounts ON DELETE CASCADE,
      token TEXT NOT NULL UNIQUE, name TEXT NOT NULL, added INTEGER NOT NULL, seen INTEGER NOT NULL
    ) STRICT;
    CREATE TABLE IF NOT EXISTS links (
      code TEXT PRIMARY KEY, account TEXT NOT NULL REFERENCES accounts ON DELETE CASCADE, expires INTEGER NOT NULL
    ) STRICT;
    CREATE TABLE IF NOT EXISTS files (
      account TEXT NOT NULL REFERENCES accounts ON DELETE CASCADE, path TEXT NOT NULL, blob TEXT NOT NULL,
      size INTEGER NOT NULL, sha256 TEXT NOT NULL, changed INTEGER NOT NULL, PRIMARY KEY (account, path)
    ) STRICT;
  `);
  const get = (sql, ...values) => db.prepare(sql).get(...values);
  const all = (sql, ...values) => db.prepare(sql).all(...values);
  const run = (sql, ...values) => db.prepare(sql).run(...values);
  const transaction = (work) => {
    db.exec('BEGIN IMMEDIATE');
    try {
      const result = work();
      db.exec('COMMIT');
      return result;
    } catch (error) {
      db.exec('ROLLBACK');
      throw error;
    }
  };

  const quotaOf = (account) => (account.paid_until > Date.now() ? config.paidQuota : config.freeQuota);
  const usedBy = (id) => get('SELECT coalesce(sum(size), 0) AS used, count(*) AS files FROM files WHERE account = ?', id);
  const promised = () => all('SELECT paid_until FROM accounts').reduce((sum, account) => sum + quotaOf(account), 0);

  // Addresses stay in memory for the length of the limit and are never written down.
  const tries = new Map();
  function limit(request, action, most, minutes) {
    const address = String(request.headers['cf-connecting-ip'] ?? request.socket.remoteAddress);
    // an IPv6 customer gets a whole /64
    const key = `${action} ${address.includes(':') ? address.split(':').slice(0, 4).join(':') : address}`;
    const now = Date.now();
    const entry = tries.get(key);
    if (!entry || entry.until < now) tries.set(key, { count: 1, until: now + minutes * 60_000 });
    else if (++entry.count > most) throw new Refused(429, 'too-many', 'Too many tries. Please wait a while');
  }

  function addDevice(account, name) {
    const token = randomBytes(32).toString('base64url');
    const now = Date.now();
    const clean = String(name ?? '').replace(/\p{Cc}/gu, '').trim().slice(0, 60) || 'Unnamed device';
    run('INSERT INTO devices VALUES (?, ?, ?, ?, ?, ?)', code(10), account, hash(token), clean, now, now);
    return token;
  }

  function signedIn(request) {
    const token = /^Bearer ([\w-]{43})$/.exec(request.headers.authorization ?? '')?.[1];
    const device = token && get('SELECT * FROM devices WHERE token = ?', hash(token));
    if (!device) throw new Refused(401, 'signed-out', 'This device is not connected');
    const now = Date.now();
    if (now - device.seen > 3_600_000) {
      run('UPDATE devices SET seen = ? WHERE id = ?', now, device.id);
      run('UPDATE accounts SET seen = ? WHERE id = ?', now, device.account);
    }
    return { device, account: get('SELECT * FROM accounts WHERE id = ?', device.account) };
  }

  /** Everything at once: the rows in one step, then the folder. If the folder can't go now, clean() retries. */
  function deleteAccount(id) {
    run('DELETE FROM accounts WHERE id = ?', id);
    db.exec('PRAGMA wal_checkpoint(TRUNCATE)');
    rmSync(join(users, id), { recursive: true, force: true });
  }

  function clean() {
    const now = Date.now();
    const old = all(
      `SELECT id FROM accounts WHERE paid_until < ?1 AND (seen < ?2
         OR (seen < ?3 AND NOT EXISTS (SELECT 1 FROM files WHERE account = id)))`,
      now, now - config.inactiveDays * DAY, now - config.emptyDays * DAY,
    );
    for (const { id } of old) deleteAccount(id);
    run('DELETE FROM links WHERE expires < ?', now);
    for (const [key, { until }] of tries) if (until < now) tries.delete(key);
    for (const id of readdirSync(users)) {
      if (!get('SELECT 1 FROM accounts WHERE id = ?', id)) {
        rmSync(join(users, id), { recursive: true, force: true });
        continue;
      }
      const known = new Set(all('SELECT blob FROM files WHERE account = ?', id).map(({ blob }) => blob));
      for (const blob of readdirSync(join(users, id)))
        if (!known.has(blob) && !uploading.has(blob)) rmSync(join(users, id, blob), { force: true });
    }
  }

  const uploading = new Map(); // blob -> { account, size }
  async function upload(request, account, path) {
    const size = Number(request.headers['content-length']);
    if (!Number.isInteger(size) || size < 0) throw new Refused(411, 'no-size', 'The size of the file is missing');
    if (size > config.maxFile) throw new Refused(413, 'too-large', 'This file is too large for one upload');
    const checkSpace = () => {
      const { used, files } = usedBy(account.id);
      const old = get('SELECT size FROM files WHERE account = ? AND path = ?', account.id, path);
      let others = 0;
      for (const [id, entry] of uploading) if (entry.account === account.id && id !== blob) others += entry.size;
      if (used - (old?.size ?? 0) + others + size > quotaOf(account)) throw new Refused(413, 'full', 'Your storage is full');
      if (!old && files >= config.maxFiles) throw new Refused(413, 'too-many-files', 'You have reached the most files');
    };
    const blob = randomBytes(16).toString('hex');
    checkSpace();
    const disk = statfsSync(users);
    if (disk.bavail * disk.bsize - size < config.keepFree) throw new Refused(507, 'server-full', 'The server is full');

    const target = join(users, account.id, blob);
    const digest = createHash('sha256');
    let received = 0;
    uploading.set(blob, { account: account.id, size });
    try {
      await pipeline(
        request,
        new Transform({
          transform(chunk, _, done) {
            received += chunk.length;
            digest.update(chunk);
            done(null, chunk);
          },
        }),
        createWriteStream(`${target}.part`, { mode: 0o600, flags: 'wx' }),
      );
      if (received !== size) throw new Refused(400, 'incomplete', 'The upload was cut off');
      const sha256 = digest.digest('hex');
      await rename(`${target}.part`, target);
      const old = transaction(() => {
        checkSpace();
        const before = get('SELECT blob FROM files WHERE account = ? AND path = ?', account.id, path);
        // fails when the account was deleted in the meantime
        run('INSERT OR REPLACE INTO files VALUES (?, ?, ?, ?, ?, ?)', account.id, path, blob, size, sha256, Date.now());
        return before;
      });
      if (old) await rm(join(users, account.id, old.blob), { force: true });
      return { path, size, sha256 };
    } catch (error) {
      await rm(`${target}.part`, { force: true });
      await rm(target, { force: true });
      throw error;
    } finally {
      uploading.delete(blob);
    }
  }

  async function body(request) {
    let text = '';
    for await (const chunk of request) {
      text += chunk;
      if (text.length > 10_000) throw new Refused(413, 'too-large', 'This request is too large');
    }
    try {
      return JSON.parse(text || '{}') ?? {};
    } catch {
      throw new Refused(400, 'bad-json', 'This request is not valid');
    }
  }

  async function answer(request, response) {
    const path = decodeURIComponent(new URL(request.url, 'http://sync').pathname);
    const action = `${request.method} ${path}`;

    if (action === 'GET /sync/health') return { ok: Boolean(get('SELECT 1')) };
    if (action === 'POST /sync/account') {
      limit(request, 'account', 3, 24 * 60);
      const { device } = await body(request);
      const recoveryKey = code(32);
      const id = code(12);
      mkdirSync(join(users, id), { mode: 0o700 });
      const token = transaction(() => {
        if (promised() + config.freeQuota > config.capacity)
          throw new Refused(507, 'no-places', 'There is no free place at the moment');
        run('INSERT INTO accounts (id, recovery, created, seen) VALUES (?, ?, ?, ?)', id, hash(recoveryKey), Date.now(), Date.now());
        return addDevice(id, device);
      });
      return { id, token, recoveryKey: readable(recoveryKey) };
    }
    if (action === 'POST /sync/recover') {
      limit(request, 'sign-in', 10, 10);
      const { recoveryKey, device } = await body(request);
      const account = get('SELECT id FROM accounts WHERE recovery = ?', hash(normal(recoveryKey)));
      if (!account) throw new Refused(403, 'wrong-key', 'This recovery key is not right');
      return { id: account.id, token: addDevice(account.id, device) };
    }
    if (action === 'POST /sync/link/use') {
      limit(request, 'sign-in', 10, 10);
      const { code: given, device } = await body(request);
      return transaction(() => {
        const link = get('DELETE FROM links WHERE code = ? RETURNING account, expires', hash(normal(given)));
        if (!link || link.expires < Date.now()) return null;
        return { id: link.account, token: addDevice(link.account, device) };
      }) ?? Promise.reject(new Refused(403, 'wrong-code', 'This code is wrong or too old'));
    }

    const { account, device } = signedIn(request);
    if (action === 'GET /sync/account') {
      const { used, files } = usedBy(account.id);
      return {
        id: account.id,
        created: account.created,
        paidUntil: account.paid_until > Date.now() ? account.paid_until : null,
        quota: quotaOf(account),
        used,
        files,
        devices: all('SELECT id, name, added, seen FROM devices WHERE account = ? ORDER BY added', account.id).map((row) => ({
          ...row,
          current: row.id === device.id,
        })),
      };
    }
    if (action === 'POST /sync/link') {
      const linkCode = code(8);
      run('DELETE FROM links WHERE account = ?', account.id);
      run('INSERT INTO links VALUES (?, ?, ?)', hash(linkCode), account.id, Date.now() + config.linkMinutes * 60_000);
      return { code: readable(linkCode), minutes: config.linkMinutes };
    }
    if (action === 'POST /sync/delete') {
      const { confirm } = await body(request);
      if (confirm !== 'DELETE') throw new Refused(400, 'confirm', 'Send DELETE to confirm');
      deleteAccount(account.id);
      return { deleted: true };
    }
    if (request.method === 'DELETE' && path.startsWith('/sync/devices/')) {
      const { changes } = run('DELETE FROM devices WHERE id = ? AND account = ?', path.slice(14), account.id);
      if (!changes) throw new Refused(404, 'not-found', 'There is no such device');
      return { deleted: true };
    }
    if (action === 'GET /sync/files')
      return { files: all('SELECT path, size, sha256, changed FROM files WHERE account = ? ORDER BY path', account.id) };
    if (path.startsWith('/sync/files/')) {
      const name = checkPath(path.slice(12));
      if (request.method === 'PUT') return upload(request, account, name);
      const file = get('SELECT * FROM files WHERE account = ? AND path = ?', account.id, name);
      if (!file) throw new Refused(404, 'not-found', 'There is no such file');
      const blob = join(users, account.id, file.blob);
      if (request.method === 'DELETE') {
        run('DELETE FROM files WHERE account = ? AND path = ?', account.id, name);
        await rm(blob, { force: true });
        return { deleted: true };
      }
      if (request.method === 'GET') {
        await stat(blob);
        // Always a download, so an uploaded page can never run on our address.
        response.writeHead(200, {
          'Content-Type': 'application/octet-stream',
          'Content-Disposition': 'attachment',
          'Content-Length': file.size,
          'X-Content-Type-Options': 'nosniff',
          'Cache-Control': 'no-store',
        });
        await pipeline(createReadStream(blob), response);
        return undefined;
      }
    }
    throw new Refused(404, 'not-found', 'There is nothing here');
  }

  const server = createServer(async (request, response) => {
    let status = 200;
    let result;
    try {
      result = await answer(request, response);
    } catch (error) {
      if (response.headersSent) return response.destroy();
      if (error instanceof URIError) error = new Refused(400, 'bad-path', 'This address is not valid');
      if (error instanceof Refused) result = { error: error.error, message: error.message };
      else {
        if (error.code !== 'ECONNRESET' && error.code !== 'ERR_STREAM_PREMATURE_CLOSE') console.error(error);
        result = { error: 'server', message: 'Something went wrong on the server' };
      }
      status = error.status ?? 500;
    }
    if (result === undefined) return undefined;
    // The rest of a refused upload is not worth reading.
    if (!request.complete) response.setHeader('Connection', 'close');
    response.writeHead(status, { 'Content-Type': 'application/json', 'Cache-Control': 'no-store' });
    return response.end(JSON.stringify(result));
  });

  return {
    server,
    clean,
    /** For the person who runs the server. No names or file names, only what is needed to manage space. */
    overview: () => ({
      accounts: get('SELECT count(*) AS n FROM accounts').n,
      paid: get('SELECT count(*) AS n FROM accounts WHERE paid_until > ?', Date.now()).n,
      used: get('SELECT coalesce(sum(size), 0) AS n FROM files').n,
      promised: promised(),
      capacity: config.capacity,
    }),
    setPaidUntil(id, time) {
      if (!run('UPDATE accounts SET paid_until = ? WHERE id = ?', time, id).changes) throw new Error(`No account ${id}`);
    },
    close() {
      server.close();
      db.close();
    },
  };
}

if (import.meta.main) {
  const dataDir = process.env.SYNC_DATA;
  // A missing disk must not look like an empty server, so the folder is never made here.
  if (!dataDir || !existsSync(dataDir)) throw new Error('SYNC_DATA has to be the folder with the synced data');
  const sync = createSync(dataDir);
  const [command, id, date] = process.argv.slice(2);
  if (command === 'overview') console.log(sync.overview());
  else if (command === 'paid') {
    const until = Date.parse(date);
    if (Number.isNaN(until)) throw new Error('Usage: sync.mjs paid ACCOUNT-ID YYYY-MM-DD');
    sync.setPaidUntil(id, until);
    console.log(`${id} has the paid plan until ${date}`);
  } else {
    sync.clean();
    setInterval(() => sync.clean(), DAY);
    sync.server.listen(Number(process.env.PORT ?? 4400), '127.0.0.1', () => console.log('Kobyte sync is running'));
  }
}
