// Kobyte sync: keeps settings, pack lists and own files of people who turned sync on. See README.md for the rules.
import { createHash, randomBytes, timingSafeEqual } from 'node:crypto';
import { chmodSync, createReadStream, createWriteStream, existsSync, mkdirSync, readdirSync, rmSync, statfsSync } from 'node:fs';
import { rename, rm, stat } from 'node:fs/promises';
import { createServer } from 'node:http';
import { join } from 'node:path';
import { DatabaseSync } from 'node:sqlite';
import { Transform } from 'node:stream';
import { pipeline } from 'node:stream/promises';
import { createCrashes } from './crashes.mjs';
import { checkAppCode, checkOrigin, checkPicture, code, cookie, createLimits, DAY, derive, hash, isSafePath, listener, readCookie, readJson, Refused, sendPicture } from './shared.mjs';

const GB = 1_000_000_000;
/** The limits. Sizes are in bytes. The tests set their own. */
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
  origin: 'https://kobyte.master3307.org',
  // where the dashboard's server checks the codes of admins
  codeServer: 'http://127.0.0.1:4404',
};

const COOKIE = '__Host-kobyte';
/** The dashboard's. This server can't check it and only looks whether it is there. */
const ADMIN_COOKIE = '__Host-kobyte-admin';
/** A code in groups of four, easier to write down. */
const readable = (text) => text.match(/.{4}/g).join('-');
/** What was typed, without the lines, spaces and small letters that people add. */
const normal = (text) => String(text ?? '').toUpperCase().replace(/[^A-Z0-9]/g, '');

/** Returns the name if it is allowed. It ends up in web pages, so only few characters are. */
function checkName(name) {
  if (!/^[\w-]{3,20}$/.test(name ?? '')) throw new Refused(400, 'bad-name', 'A name has 3 to 20 letters, numbers, - or _');
  return name;
}
/** Returns the password if it is long enough and not the name. */
function checkPassword(password, name) {
  if (typeof password !== 'string' || password.length < 10 || password.length > 200 || password.toLowerCase() === name?.toLowerCase())
    throw new Refused(400, 'bad-password', 'A password needs at least 10 characters and is not your name');
  return password;
}

/** Paths are only names in the database, never paths on this disk. They still end up on other computers. */
export function checkPath(path) {
  if (!isSafePath(path)) throw new Refused(400, 'bad-path', 'This file name is not allowed');
  const name = path.split('/').at(-1).toLowerCase();
  if (name === 'accounts.json') throw new Refused(400, 'secret', 'Sign-in data is never synced');
  if (/\.(jar|exe|dll|so|dylib|bat|cmd|msi)$/.test(name))
    throw new Refused(400, 'program', 'Mods and programs are not stored. Sync the pack list instead');
  return path;
}

/** The sync server with its database in `dataDir`. The files are in users/ACCOUNT, under random names. */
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
    CREATE TABLE IF NOT EXISTS two_step (
      account TEXT PRIMARY KEY REFERENCES accounts ON DELETE CASCADE, secret TEXT NOT NULL,
      last_step INTEGER NOT NULL, wrong_codes INTEGER NOT NULL DEFAULT 0, locked_until INTEGER NOT NULL DEFAULT 0
    ) STRICT;
    CREATE TABLE IF NOT EXISTS numbers (name TEXT PRIMARY KEY, value INTEGER NOT NULL) STRICT;
  `);
  const columns = new Set(db.prepare('PRAGMA table_info(accounts)').all().map(({ name }) => name));
  const added = { unlimited: 'INTEGER NOT NULL DEFAULT 0', admin: 'INTEGER NOT NULL DEFAULT 0', name: 'TEXT COLLATE NOCASE', salt: 'BLOB', password: 'BLOB', picture: 'BLOB', hidden_notes: 'TEXT', surface: 'TEXT' };
  for (const [name, type] of Object.entries(added)) if (!columns.has(name)) db.exec(`ALTER TABLE accounts ADD COLUMN ${name} ${type}`);
  db.exec('CREATE UNIQUE INDEX IF NOT EXISTS account_names ON accounts (name)');
  if (db.prepare('PRAGMA table_info(links)').all().every(({ name }) => name !== 'challenge')) db.exec('ALTER TABLE links ADD COLUMN challenge TEXT');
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

  /** How many bytes an account may use. */
  const quotaOf = (account) => (account.unlimited ? Infinity : account.paid_until > Date.now() ? config.paidQuota : config.freeQuota);
  /** How many bytes and files an account has. */
  const usedBy = (id) => get('SELECT coalesce(sum(size), 0) AS used, count(*) AS files FROM files WHERE account = ?', id);
  // without a limit, only what is really used counts
  /** What we would need if everyone used all of their space. */
  const promised = () =>
    all('SELECT id, paid_until, unlimited FROM accounts').reduce((sum, account) => sum + (account.unlimited ? usedBy(account.id).used : quotaOf(account)), 0);

  const { limit, count, clean: cleanLimits } = createLimits();
  const crashes = createCrashes(db);

  /** What a device is called in the list. People choose it, so it is cut and has no control characters. */
  const deviceName = (name) => String(name ?? '').replace(/\p{Cc}/gu, '').trim().slice(0, 60) || 'Unnamed device';

  /** Connects a device and returns its key. Only the hash is kept, so the key can't be read from the database. */
  function addDevice(account, name) {
    const token = randomBytes(32).toString('base64url');
    const now = Date.now();
    run('INSERT INTO devices VALUES (?, ?, ?, ?, ?, ?)', code(10), account, hash(token), deviceName(name), now, now);
    return token;
  }

  /** Who sends this request. Apps send their key in a header, browsers in the cookie. */
  function signedIn(request) {
    let token = /^Bearer ([\w-]{43})$/.exec(request.headers.authorization ?? '')?.[1];
    if (!token && (token = readCookie(request, COOKIE))) checkOrigin(request, config.origin);
    const device = token && get('SELECT * FROM devices WHERE token = ?', hash(token));
    if (!device) throw new Refused(401, 'signed-out', 'This device is not connected');
    const now = Date.now();
    if (now - device.seen > 3_600_000) {
      run('UPDATE devices SET seen = ? WHERE id = ?', now, device.id);
      run('UPDATE accounts SET seen = ? WHERE id = ?', now, device.account);
    }
    return { device, account: get('SELECT * FROM accounts WHERE id = ?', device.account) };
  }

  const noSalt = randomBytes(16);
  const noPassword = randomBytes(32);
  /**
   * The same work and the same answer, whether the name or the password is wrong. The dashboard's tries are counted on
   * their own, so nobody can lock the admin out by guessing here.
   */
  async function checkSignIn(name, password, counted = 'password') {
    if (typeof name !== 'string' || typeof password !== 'string' || password.length > 200) throw new Refused(400, 'missing', 'Something is missing');
    // guessing from many addresses at once. The recovery key and connected devices still work then.
    count(`${counted} ${hash(name.toLowerCase())}`, 50, 60);
    const account = get('SELECT * FROM accounts WHERE name = ?', name);
    const derived = await derive(password, account?.salt ?? noSalt);
    // the second check: it was not changed while this one was calculated
    if (!timingSafeEqual(derived, account?.password ?? noPassword) || !get('SELECT 1 FROM accounts WHERE id = ? AND password = ?', account.id, derived))
      throw new Refused(403, 'wrong-password', 'The name or password is wrong');
    return account;
  }

  const twoStep = (account) => get('SELECT * FROM two_step WHERE account = ?', account.id);
  /**
   * The second step of signing in, after the password was right, for accounts that have one. The key for an admin's codes
   * is only on the dashboard's server, so a hole in this one can't give it away. If that server is down, admins can't sign
   * in here.
   */
  async function checkCode(account, given) {
    const own = twoStep(account);
    if (!account.admin && !own) return;
    if (!given) throw new Refused(403, 'code-needed', 'This account also needs a code. In the launcher, sign in with the browser');
    const wrong = new Refused(403, 'wrong-app-code', 'This code is wrong or was used already. Wait for the next one');
    if (!account.admin) {
      const { ok, last_step, wrong_codes, locked_until } = checkAppCode(own, given);
      run('UPDATE two_step SET last_step = ?, wrong_codes = ?, locked_until = ? WHERE account = ?', last_step, wrong_codes, locked_until, account.id);
      if (!ok) throw wrong;
      return;
    }
    const response = await fetch(config.codeServer, {
      method: 'POST',
      body: JSON.stringify({ account: account.id, code: String(given) }),
      signal: AbortSignal.timeout(5000),
    }).catch(() => null);
    if (!response?.ok) throw new Refused(502, 'code-offline', 'The code can not be checked at the moment');
    if (!(await response.json()).ok) throw wrong;
  }

  /** Whoever knew the old password or key is signed out everywhere. */
  async function setPassword(id, password, keep = '') {
    const salt = randomBytes(16);
    const derived = await derive(password, salt);
    transaction(() => {
      run('UPDATE accounts SET salt = ?, password = ? WHERE id = ?', salt, derived, id);
      run('DELETE FROM devices WHERE account = ? AND id != ?', id, keep);
      run('DELETE FROM links WHERE account = ?', id);
    });
  }

  /** Refuses a name that somebody has. `id` is the account that may keep its own. */
  const nameIsFree = (name, id = '') => {
    if (get('SELECT 1 FROM accounts WHERE name = ? AND id != ?', name, id)) throw new Refused(409, 'name-taken', 'This name is taken');
  };

  /** Everything at once: the rows in one step, then the folder. If the folder can't go now, clean() retries. */
  function deleteAccount(id) {
    run('DELETE FROM accounts WHERE id = ?', id);
    db.exec('PRAGMA wal_checkpoint(TRUNCATE)');
    rmSync(join(users, id), { recursive: true, force: true });
  }

  /** Once a day: deletes accounts nobody uses, old codes and files that no account knows. */
  function clean() {
    const now = Date.now();
    const old = all(
      `SELECT id FROM accounts WHERE paid_until < ?1 AND NOT unlimited AND (seen < ?2
         OR (seen < ?3 AND NOT EXISTS (SELECT 1 FROM files WHERE account = id)))`,
      now, now - config.inactiveDays * DAY, now - config.emptyDays * DAY,
    );
    for (const { id } of old) deleteAccount(id);
    run('DELETE FROM links WHERE expires < ?', now);
    cleanLimits();
    crashes.clean();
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
  /** Saves a file under a new name first, so a cut-off upload never harms the old one. */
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

  /** A page can't read this cookie, so a script that sneaks in can't take it away. Apps get the key itself. */
  function connected(request, response, id, token, recoveryKey) {
    const key = recoveryKey && { recoveryKey: readable(recoveryKey) };
    if (request.headers['x-kobyte-client'] !== 'web') return { id, token, ...key };
    checkOrigin(request, config.origin);
    response.setHeader('Set-Cookie', cookie(COOKIE, token, 365 * 86_400));
    return { id, ...key };
  }

  /** Every address of the public server. What is above signedIn() works without an account. */
  async function answer(request, response) {
    const path = decodeURIComponent(new URL(request.url, 'http://sync').pathname);
    const action = `${request.method} ${path}`;

    if (action === 'GET /sync/health') return { ok: Boolean(get('SELECT 1')) };
    if (action === 'POST /crash/api/1/envelope/') {
      limit(request, 'crash', 30, 60);
      return crashes.receive(request);
    }
    if (action === 'GET /sync/downloads') return { downloads: get("SELECT value FROM numbers WHERE name = 'downloads'")?.value ?? 0 };
    if (action === 'POST /sync/downloads') {
      // Someone started a download of the launcher. Only the number is kept. An admin's own ones don't count.
      checkOrigin(request, config.origin);
      const token = readCookie(request, COOKIE);
      const isAdmin =
        readCookie(request, ADMIN_COOKIE) ||
        (token && get('SELECT 1 FROM devices JOIN accounts ON accounts.id = devices.account WHERE token = ? AND admin = 1', hash(token)));
      if (isAdmin) return { counted: false };
      // for all together, so no address is needed. A script can't make the number grow without an end.
      count('downloads', 2000, 60);
      run("INSERT INTO numbers VALUES ('downloads', 1) ON CONFLICT (name) DO UPDATE SET value = value + 1");
      return { counted: true };
    }
    if (action === 'POST /sync/account') {
      limit(request, 'account-tries', 20, 10);
      const { name, password, device } = await readJson(request);
      checkName(name);
      checkPassword(password, name);
      nameIsFree(name);
      limit(request, 'account', 3, 24 * 60);
      const salt = randomBytes(16);
      const derived = await derive(password, salt);
      const recoveryKey = code(32);
      const id = code(12);
      mkdirSync(join(users, id), { mode: 0o700 });
      const token = transaction(() => {
        nameIsFree(name);
        if (promised() + config.freeQuota > config.capacity)
          throw new Refused(507, 'no-places', 'There is no free place at the moment');
        run('INSERT INTO accounts (id, recovery, created, seen, name, salt, password) VALUES (?, ?, ?, ?, ?, ?, ?)',
          id, hash(recoveryKey), Date.now(), Date.now(), name, salt, derived);
        return addDevice(id, device);
      });
      return connected(request, response, id, token, recoveryKey);
    }
    if (action === 'POST /sync/sign-in') {
      limit(request, 'sign-in', 10, 10);
      const { name, password, totp, device } = await readJson(request);
      const account = await checkSignIn(name, password);
      await checkCode(account, totp);
      return connected(request, response, account.id, addDevice(account.id, device));
    }
    if (action === 'POST /sync/recover') {
      limit(request, 'sign-in', 10, 10);
      const { recoveryKey, password, totp, device } = await readJson(request);
      const old = hash(normal(recoveryKey));
      const account = get('SELECT id, name, admin FROM accounts WHERE recovery = ?', old);
      if (!account) throw new Refused(403, 'wrong-key', 'This recovery key is not right');
      checkPassword(password, account.name);
      // For everyone else this key is the way back in when the phone with the codes is gone. Admins get new codes on the server.
      if (account.admin) await checkCode(account, totp);
      const newKey = code(32);
      if (!run('UPDATE accounts SET recovery = ? WHERE recovery = ?', hash(newKey), old).changes)
        throw new Refused(403, 'wrong-key', 'This recovery key is not right');
      run('DELETE FROM two_step WHERE account = ?', account.id);
      await setPassword(account.id, password);
      return connected(request, response, account.id, addDevice(account.id, device), newKey);
    }
    if (action === 'POST /sync/link/use') {
      limit(request, 'sign-in', 10, 10);
      const { code: given, device, secret } = await readJson(request);
      const used = transaction(() => {
        const link = get('DELETE FROM links WHERE code = ? RETURNING account, expires, challenge', hash(normal(given)));
        // A code from the browser only works for the launcher that asked, and a launcher that asked takes no other code.
        if (!link || link.expires < Date.now() || link.challenge !== (secret ? hash(String(secret)) : null)) return null;
        return { id: link.account, token: addDevice(link.account, device) };
      });
      if (!used) throw new Refused(403, 'wrong-code', 'This code is wrong or too old');
      return connected(request, response, used.id, used.token);
    }

    const { account, device } = signedIn(request);
    if (action === 'GET /sync/account') {
      const { used, files } = usedBy(account.id);
      return {
        id: account.id,
        name: account.name,
        // changes with the picture, so that nobody sees an old one
        picture: account.picture && hash(account.picture).slice(0, 12),
        created: account.created,
        twoStep: Boolean(account.admin || twoStep(account)),
        admin: Boolean(account.admin),
        paidUntil: account.paid_until > Date.now() ? account.paid_until : null,
        // null in the answer when there is no limit
        quota: quotaOf(account),
        used,
        files,
        // null until somebody hides or shows one
        hiddenNotes: account.hidden_notes === null ? null : JSON.parse(account.hidden_notes),
        // whether the cube is clean or detailed, null until somebody chooses
        surface: account.surface,
        devices: all('SELECT id, name, added, seen FROM devices WHERE account = ? ORDER BY added', account.id).map((row) => ({
          ...row,
          current: row.id === device.id,
        })),
      };
    }
    if (action === 'POST /sync/hidden-notes') {
      // the languages whose note about the unfinished translation somebody doesn't want to see any more
      const { languages } = await readJson(request);
      if (!Array.isArray(languages) || languages.length > 100 || !languages.every((language) => /^[a-z]{2,3}$/.test(language)))
        throw new Refused(400, 'bad-request', 'These are not languages');
      run('UPDATE accounts SET hidden_notes = ? WHERE id = ?', JSON.stringify([...new Set(languages)]), account.id);
      return { ok: true };
    }
    if (action === 'POST /sync/surface') {
      const { surface } = await readJson(request);
      if (surface !== 'clean' && surface !== 'detailed') throw new Refused(400, 'bad-request', 'There is no such surface');
      run('UPDATE accounts SET surface = ? WHERE id = ?', surface, account.id);
      return { ok: true };
    }
    if (action === 'POST /sync/name') {
      limit(request, 'account-tries', 20, 10);
      const name = checkName((await readJson(request)).name);
      nameIsFree(name, account.id);
      run('UPDATE accounts SET name = ? WHERE id = ?', name, account.id);
      return { ok: true };
    }
    if (action === 'POST /sync/password') {
      limit(request, 'sign-in', 10, 10);
      const { password, newPassword } = await readJson(request);
      await checkSignIn(account.name, password);
      await setPassword(account.id, checkPassword(newPassword, account.name), device.id);
      return { ok: true };
    }
    if (action === 'POST /sync/recovery-key') {
      limit(request, 'sign-in', 10, 10);
      const { password, totp } = await readJson(request);
      await checkSignIn(account.name, password);
      await checkCode(account, totp);
      const recoveryKey = code(32);
      run('UPDATE accounts SET recovery = ? WHERE id = ?', hash(recoveryKey), account.id);
      return { recoveryKey: readable(recoveryKey) };
    }
    if (action === 'POST /sync/two-step') {
      // The page made the key. A first code shows that the app has it, or nobody could sign in any more.
      limit(request, 'sign-in', 10, 10);
      const { password, key, totp } = await readJson(request);
      if (!/^[A-Z2-7]{32}$/.test(key)) throw new Refused(400, 'bad-request', 'This key is not valid');
      await checkSignIn(account.name, password);
      if (account.admin || twoStep(account)) throw new Refused(409, 'two-step-on', 'Two-step sign-in is on already');
      const { ok, last_step } = checkAppCode({ secret: key, last_step: 0, wrong_codes: 0, locked_until: 0 }, totp);
      if (!ok) throw new Refused(403, 'wrong-app-code', 'This code is wrong. Wait for the next one');
      run('INSERT INTO two_step (account, secret, last_step) VALUES (?, ?, ?)', account.id, key, last_step);
      return { ok: true };
    }
    if (action === 'POST /sync/two-step/off') {
      limit(request, 'sign-in', 10, 10);
      if (account.admin) throw new Refused(403, 'admin', 'An admin always needs the code');
      await checkCode(account, (await readJson(request)).totp);
      run('DELETE FROM two_step WHERE account = ?', account.id);
      return { ok: true };
    }
    if (action === 'POST /sync/picture') {
      // The apps make it small before they send it. Without a picture, the old one is removed.
      const { picture } = await readJson(request, 400_000);
      const data = picture ? Buffer.from(String(picture), 'base64') : null;
      if (data) checkPicture(data, 256);
      run('UPDATE accounts SET picture = ? WHERE id = ?', data, account.id);
      return { ok: true };
    }
    if (action === 'GET /sync/picture') {
      if (!account.picture) throw new Refused(404, 'not-found', 'There is no picture');
      return sendPicture(response, account.picture);
    }
    if (action === 'POST /sync/link') {
      const linkCode = code(8);
      run('DELETE FROM links WHERE account = ?', account.id);
      run('INSERT INTO links (code, account, expires) VALUES (?, ?, ?)', hash(linkCode), account.id, Date.now() + config.linkMinutes * 60_000);
      return { code: readable(linkCode), minutes: config.linkMinutes };
    }
    if (action === 'POST /sync/link/allow') {
      // Someone allowed their launcher in the browser. The page hands the code to the launcher on the same computer.
      const { challenge } = await readJson(request);
      if (!/^[0-9a-f]{64}$/.test(challenge)) throw new Refused(400, 'bad-request', 'The launcher did not ask for this');
      const linkCode = code(32);
      run('INSERT INTO links (code, account, expires, challenge) VALUES (?, ?, ?, ?)', hash(linkCode), account.id, Date.now() + 60_000, challenge);
      return { code: linkCode };
    }
    if (action === 'POST /sync/delete') {
      const { confirm } = await readJson(request);
      if (confirm !== 'DELETE') throw new Refused(400, 'confirm', 'Send DELETE to confirm');
      deleteAccount(account.id);
      response.setHeader('Set-Cookie', cookie(COOKIE, '', 0));
      return { deleted: true };
    }
    if (request.method === 'DELETE' && path.startsWith('/sync/devices/')) {
      const id = path.slice(14) === 'this' ? device.id : path.slice(14);
      const { changes } = run('DELETE FROM devices WHERE id = ? AND account = ?', id, account.id);
      if (id === device.id) response.setHeader('Set-Cookie', cookie(COOKIE, '', 0));
      if (!changes) throw new Refused(404, 'not-found', 'There is no such device');
      return { deleted: true };
    }
    if (request.method === 'PUT' && path.startsWith('/sync/devices/')) {
      const name = deviceName((await readJson(request)).name);
      if (!run('UPDATE devices SET name = ? WHERE id = ? AND account = ?', name, path.slice(14), account.id).changes)
        throw new Refused(404, 'not-found', 'There is no such device');
      return { name };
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

  /** Numbers for the dashboard. Nothing about single people. */
  const overview = () => ({
    accounts: get('SELECT count(*) AS n FROM accounts').n,
    paid: get('SELECT count(*) AS n FROM accounts WHERE paid_until > ?', Date.now()).n,
    used: get('SELECT coalesce(sum(size), 0) AS n FROM files').n,
    promised: promised(),
    capacity: config.capacity,
  });
  /** `time` is the end of the paid plan in milliseconds, 0 for the free one. */
  function setPaidUntil(id, time) {
    if (!run('UPDATE accounts SET paid_until = ? WHERE id = ?', time, id).changes) throw new Refused(404, 'not-found', `No account ${id}`);
  }

  /** For the admin server, over a socket that only it can open. No file names, only what is needed to manage space. */
  async function answerAdmin(request) {
    const [, kind, id, part] = new URL(request.url, 'http://sync').pathname.split('/');
    const action = [request.method, kind, id && 'ID', part].filter(Boolean).join(' ');
    if (action === 'GET overview') return overview();
    if (action === 'POST sign-in') {
      const { name, password } = await readJson(request);
      const account = await checkSignIn(name, password, 'dashboard');
      return { id: account.id, name: account.name };
    }
    if (action === 'GET accounts')
      return all(`SELECT id, name, picture IS NOT NULL AS picture, created, seen, paid_until AS paidUntil, unlimited,
        (SELECT coalesce(sum(size), 0) FROM files WHERE account = accounts.id) AS used,
        (SELECT count(*) FROM devices WHERE account = accounts.id) AS devices FROM accounts ORDER BY seen DESC`);
    if (action === 'GET accounts ID picture') {
      const row = get('SELECT picture FROM accounts WHERE id = ?', id);
      if (!row?.picture) throw new Refused(404, 'not-found', 'There is no picture');
      return { picture: Buffer.from(row.picture).toString('base64') };
    }
    if (action === 'POST accounts ID plan') {
      const { until, unlimited } = await readJson(request);
      if (!Number.isSafeInteger(until) || until < 0) throw new Refused(400, 'bad-date', 'This date is not valid');
      setPaidUntil(id, until);
      run('UPDATE accounts SET unlimited = ? WHERE id = ?', unlimited === true ? 1 : 0, id);
      return { ok: true };
    }
    if (action === 'POST accounts ID admin') {
      // accounts without a limit are never deleted for being unused, and without the account nobody could sign in
      if (!run('UPDATE accounts SET admin = 1, unlimited = 1 WHERE id = ?', id).changes) throw new Refused(404, 'not-found', `No account ${id}`);
      // from now on the dashboard's server has the key
      run('DELETE FROM two_step WHERE account = ?', id);
      return { ok: true };
    }
    if (action === 'DELETE accounts ID') {
      if (!get('SELECT 1 FROM accounts WHERE id = ?', id)) throw new Refused(404, 'not-found', `No account ${id}`);
      deleteAccount(id);
      return { ok: true };
    }
    if (action === 'GET crashes') return crashes.list();
    if (action === 'GET crashes ID') return crashes.details(id);
    const done =
      (action === 'POST crashes ID fixed' && crashes.setFixed(id, (await readJson(request)).fixed === true)) ||
      (action === 'DELETE crashes ID' && crashes.remove(id));
    if (!done) throw new Refused(404, 'not-found', 'There is nothing here');
    return { ok: true };
  }

  const server = createServer(listener(answer));
  const adminServer = createServer(listener(answerAdmin));

  return {
    server,
    clean,
    adminServer,
    overview,
    setPaidUntil,
    close() {
      server.close();
      adminServer.close();
      db.close();
    },
  };
}

if (import.meta.main) {
  const dataDir = process.env.SYNC_DATA;
  // A missing disk must not look like an empty server, so the folder is never made here.
  if (!dataDir || !existsSync(dataDir)) throw new Error('SYNC_DATA has to be the folder with the synced data');
  const sync = createSync(dataDir, process.env.ORIGIN ? { origin: process.env.ORIGIN } : {});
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
    const socket = process.env.ADMIN_SOCKET;
    if (socket) {
      rmSync(socket, { force: true });
      // the admin server is in this group
      sync.adminServer.listen(socket, () => chmodSync(socket, 0o660));
    }
    sync.server.listen(Number(process.env.PORT ?? 4400), '127.0.0.1', () => console.log('Kobyte sync is running'));
  }
}
