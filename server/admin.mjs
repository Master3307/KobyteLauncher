// Kobyte admin: sign-in and dashboard for the person who runs the server, and the packs in the launcher's Kobyte tab.
// Its own process and system user, so a hole in the public server can't change what players install. An admin is a normal
// Kobyte account: the sync server checks the password, but the key for the app's codes is only here.
import { createHash, createHmac, randomBytes, timingSafeEqual } from 'node:crypto';
import { chmodSync, copyFileSync, createReadStream, createWriteStream, existsSync, mkdirSync, readdirSync, renameSync, rmSync, statfsSync, writeFileSync } from 'node:fs';
import { createSocket } from 'node:dgram';
import { createServer, request as httpRequest } from 'node:http';
import { join } from 'node:path';
import { createInterface } from 'node:readline/promises';
import { DatabaseSync } from 'node:sqlite';
import { Transform, Writable } from 'node:stream';
import { pipeline } from 'node:stream/promises';
import { checkPack } from './mrpack.mjs';
import { checkOrigin, checkPicture, code, cookie, createLimits, DAY, hash, listener, readBytes, readCookie, readJson, Refused, sendPicture } from './shared.mjs';

const COOKIE = '__Host-kobyte-admin';
const MINUTE = 60_000;
/** The limits. Sizes are in bytes. The tests set their own. */
export const defaults = {
  origin: 'https://kobyte.master3307.org',
  idleMinutes: 30,
  mostHours: 12,
  // Cloudflare refuses uploads over 100 MB on the free plan.
  maxPack: 95_000_000,
  keepFree: 100_000_000_000,
};

const base32 = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ234567';
/** The key an authenticator app is set up with. */
const newSecret = () => Array.from(randomBytes(32), (byte) => base32[byte & 31]).join('');
/** The bytes behind such a key. */
function fromBase32(text) {
  const bits = [...text].map((letter) => base32.indexOf(letter).toString(2).padStart(5, '0')).join('');
  return Buffer.from(bits.match(/.{8}/g).map((byte) => Number.parseInt(byte, 2)));
}
/** The six digits an authenticator app shows in this half minute (RFC 6238). */
export function appCode(secret, step = Math.floor(Date.now() / 30_000)) {
  const counter = Buffer.alloc(8);
  counter.writeBigUInt64BE(BigInt(step));
  const mac = createHmac('sha1', fromBase32(secret)).update(counter).digest();
  return String((mac.readUInt32BE(mac.at(-1) & 15) & 0x7fffffff) % 1_000_000).padStart(6, '0');
}

/**
 * The dashboard's server. `dataDir` is private and has the database and drafts, `publicDir` is what the launcher can
 * read.
 */
export function createAdmin(dataDir, publicDir, options = {}) {
  const config = { ...defaults, ...options };
  const store = join(dataDir, 'packs');
  mkdirSync(store, { recursive: true, mode: 0o700 });
  mkdirSync(publicDir, { recursive: true });
  const db = new DatabaseSync(join(dataDir, 'admin.db'));
  chmodSync(join(dataDir, 'admin.db'), 0o600);
  db.exec(`
    PRAGMA journal_mode = WAL;
    PRAGMA foreign_keys = ON;
    PRAGMA secure_delete = ON;
    CREATE TABLE IF NOT EXISTS admins (
      name TEXT PRIMARY KEY COLLATE NOCASE, salt BLOB NOT NULL, password BLOB NOT NULL, secret TEXT NOT NULL,
      last_step INTEGER NOT NULL DEFAULT 0, wrong_codes INTEGER NOT NULL DEFAULT 0, locked_until INTEGER NOT NULL DEFAULT 0
    ) STRICT;
    CREATE TABLE IF NOT EXISTS sessions (
      id TEXT PRIMARY KEY, token TEXT NOT NULL UNIQUE, admin TEXT NOT NULL REFERENCES admins ON DELETE CASCADE,
      browser TEXT NOT NULL, created INTEGER NOT NULL, seen INTEGER NOT NULL
    ) STRICT;
    CREATE TABLE IF NOT EXISTS log (time INTEGER NOT NULL, admin TEXT NOT NULL, action TEXT NOT NULL, detail TEXT NOT NULL) STRICT;
    CREATE TABLE IF NOT EXISTS packs (
      id TEXT PRIMARY KEY, name TEXT NOT NULL, description TEXT NOT NULL, picture INTEGER NOT NULL DEFAULT 0,
      position INTEGER NOT NULL, live TEXT, downloads INTEGER NOT NULL DEFAULT 0
    ) STRICT;
    CREATE TABLE IF NOT EXISTS versions (
      id TEXT PRIMARY KEY, pack TEXT NOT NULL REFERENCES packs ON DELETE CASCADE, version TEXT NOT NULL,
      minecraft TEXT NOT NULL, mods INTEGER NOT NULL, included TEXT NOT NULL, size INTEGER NOT NULL, sha256 TEXT NOT NULL,
      added INTEGER NOT NULL, downloads INTEGER NOT NULL DEFAULT 0
    ) STRICT;
  `);
  // Older versions had a password of their own in this table. Admins from then have no account and can't sign in.
  if (db.prepare('PRAGMA table_info(admins)').all().every(({ name }) => name !== 'account')) db.exec('ALTER TABLE admins ADD COLUMN account TEXT');
  const get = (sql, ...values) => db.prepare(sql).get(...values);
  const all = (sql, ...values) => db.prepare(sql).all(...values);
  const run = (sql, ...values) => db.prepare(sql).run(...values);
  /** Writes down who did what. The dashboard shows it under Security. */
  const log = (admin, action, detail = '') => run('INSERT INTO log VALUES (?, ?, ?, ?)', Date.now(), admin, action, detail);
  const { limit, count, clean: cleanLimits } = createLimits();

  // --- sign-in ---

  /** Each code works once. Whoever knows the password but not the code is stopped after a few tries. */
  function useCode(name, given) {
    const admin = get('SELECT * FROM admins WHERE name = ?', name);
    if (admin.locked_until > Date.now()) return false;
    const now = Math.floor(Date.now() / 30_000);
    const step = [now - 1, now, now + 1].find(
      (candidate) => candidate > admin.last_step && /^\d{6}$/.test(given ?? '') && timingSafeEqual(Buffer.from(appCode(admin.secret, candidate)), Buffer.from(String(given))),
    );
    if (step) {
      run('UPDATE admins SET last_step = ?, wrong_codes = 0 WHERE name = ?', step, name);
      return true;
    }
    const wrong = admin.wrong_codes + 1;
    const wait = wrong % 5 === 0 ? Math.min(15 * 2 ** (wrong / 5 - 1), 24 * 60) * MINUTE : 0;
    run('UPDATE admins SET wrong_codes = ?, locked_until = ? WHERE name = ?', wrong, wait ? Date.now() + wait : 0, name);
    if (wait) log(admin.name, 'Codes blocked', `${wrong} wrong codes with the right password`);
    return false;
  }

  /** Asks for a fresh code when signing in, and before something that players notice or that can't be undone. */
  function confirm(session, given) {
    if (!useCode(session.admin, given)) throw new Refused(403, 'wrong-code', 'This code is wrong or was used already. Wait for the next one');
  }

  /** First name and password, then the same again with the code. */
  async function signIn(request, response) {
    limit(request, 'sign-in', 10, 15);
    // guessing from many addresses at once
    count('sign-in from anywhere', 100, 60);
    const { name, password, code: given } = await readJson(request);
    const account = await checkAccount(name, password);
    // the id, because people can change their name and somebody else can take the old one
    const admin = get('SELECT * FROM admins WHERE account = ?', account.id);
    if (!admin) throw new Refused(403, 'not-admin', 'This account is not an admin');
    if (!given) throw new Refused(403, 'code-needed', 'Enter the code from your authenticator app');
    confirm({ admin: admin.name }, given);
    const token = randomBytes(32).toString('base64url');
    const browser = String(request.headers['user-agent'] ?? '').replace(/\p{Cc}/gu, '').slice(0, 200);
    run('INSERT INTO sessions VALUES (?, ?, ?, ?, ?, ?)', code(10), hash(token), admin.name, browser, Date.now(), Date.now());
    log(admin.name, 'Signed in');
    response.setHeader('Set-Cookie', cookie(COOKIE, token, config.mostHours * 3600));
    return { name: admin.name };
  }

  /** Ends sessions that weren't used for a while or are too old. */
  const cleanSessions = () =>
    run('DELETE FROM sessions WHERE seen < ? OR created < ?', Date.now() - config.idleMinutes * MINUTE, Date.now() - config.mostHours * 60 * MINUTE);

  /** The session of this request, which it also keeps alive. */
  function signedIn(request) {
    cleanSessions();
    const token = readCookie(request, COOKIE);
    const session = token && get('SELECT * FROM sessions WHERE token = ?', hash(token));
    if (!session) throw new Refused(401, 'signed-out', 'Please sign in');
    run('UPDATE sessions SET seen = ? WHERE id = ?', Date.now(), session.id);
    return session;
  }

  // --- packs ---

  const packFile = (version) => join(store, `${version}.mrpack`);
  const pictureFile = (pack) => join(store, `${pack}.png`);
  /** A name as a part of a file name. */
  const slug = (text) => text.toLowerCase().replace(/[^a-z0-9.]+/g, '-').replace(/^[-.]+|[-.]+$/g, '').slice(0, 60) || 'pack';
  const findPack = (id) => get('SELECT * FROM packs WHERE id = ?', id) ?? (() => { throw new Refused(404, 'not-found', 'There is no such pack'); })();
  const findVersion = (pack, id) =>
    get('SELECT * FROM versions WHERE id = ? AND pack = ?', id, pack) ?? (() => { throw new Refused(404, 'not-found', 'There is no such version'); })();

  /** Writes what the launcher reads. The files come before the list, and old files go after it. */
  function publish() {
    const put = (source, name) => {
      const target = join(publicDir, name);
      if (existsSync(target)) return name;
      copyFileSync(source, `${target}.part`);
      chmodSync(`${target}.part`, 0o644);
      renameSync(`${target}.part`, target);
      return name;
    };
    const list = all('SELECT p.*, v.version, v.minecraft, v.id AS file FROM packs p JOIN versions v ON v.id = p.live ORDER BY position').map((pack) => ({
      name: pack.name,
      version: pack.version,
      minecraft: pack.minecraft,
      description: pack.description,
      file: put(packFile(pack.file), `${slug(pack.name)}-${slug(pack.version)}-${pack.file}.mrpack`),
      ...(pack.picture && { icon: put(pictureFile(pack.id), `${pack.id}-${pack.picture}.png`) }),
    }));
    const target = join(publicDir, 'packs.json');
    writeFileSync(`${target}.part`, JSON.stringify(list, null, 2), { mode: 0o644 });
    renameSync(`${target}.part`, target);
    const used = new Set(['packs.json', ...list.flatMap(({ file, icon }) => [file, icon])]);
    for (const name of readdirSync(publicDir)) if (!used.has(name)) rmSync(join(publicDir, name), { force: true });
  }

  /** Saves a pack as a draft. Players only get it after it is published. Without `packId`, it becomes a new pack. */
  async function upload(request, session, packId) {
    const size = Number(request.headers['content-length']);
    if (!Number.isInteger(size) || size <= 0) throw new Refused(411, 'no-size', 'The size of the file is missing');
    if (size > config.maxPack) throw new Refused(413, 'too-large', `The pack can be at most ${config.maxPack / 1_000_000} MB`);
    const disk = statfsSync(store);
    // once as a draft, once for the launcher
    if (disk.bavail * disk.bsize - 2 * size < config.keepFree) throw new Refused(507, 'server-full', 'The disk of the server is full');
    const id = code(12);
    const digest = createHash('sha256');
    let received = 0;
    try {
      await pipeline(
        request,
        new Transform({
          transform(chunk, _, done) {
            received += chunk.length;
            digest.update(chunk);
            done(received > size ? new Refused(400, 'incomplete', 'The upload is larger than announced') : null, chunk);
          },
        }),
        createWriteStream(packFile(id), { mode: 0o600, flags: 'wx' }),
      );
      if (received !== size) throw new Refused(400, 'incomplete', 'The upload was cut off');
      const found = checkPack(packFile(id));
      const pack = packId ?? code(12);
      if (packId) findPack(packId);
      else if (get('SELECT 1 FROM packs WHERE name = ? COLLATE NOCASE', found.name))
        throw new Refused(409, 'exists', `There is a pack called ${found.name} already. Open it to add a new version`);
      else run('INSERT INTO packs (id, name, description, position) VALUES (?, ?, ?, (SELECT coalesce(max(position), 0) + 1 FROM packs))', pack, found.name, found.description);
      if (get('SELECT 1 FROM versions WHERE pack = ? AND version = ?', pack, found.version))
        throw new Refused(409, 'exists', `Version ${found.version} is there already. Raise the version when you export the pack`);
      run('INSERT INTO versions (id, pack, version, minecraft, mods, included, size, sha256, added) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)', id, pack, found.version, found.minecraft, found.mods, JSON.stringify(found.included), size, digest.digest('hex'), Date.now());
      log(session.admin, 'Uploaded a pack', `${found.name} ${found.version}`);
      return { pack, version: id };
    } catch (error) {
      rmSync(packFile(id), { force: true });
      throw error;
    }
  }

  /** Every address that starts with packs. `action` has ID and VERSION in the places of the real ones. */
  async function answerPacks(request, response, session, action, id, version) {
    if (action === 'GET packs')
      return all('SELECT * FROM packs ORDER BY position').map((pack) => ({
        ...pack,
        versions: all('SELECT * FROM versions WHERE pack = ? ORDER BY added DESC, rowid DESC', pack.id).map((row) => ({ ...row, included: JSON.parse(row.included) })),
      }));
    if (action === 'POST packs') return upload(request, session);
    if (action === 'POST packs order') {
      const { ids } = await readJson(request);
      const known = all('SELECT id FROM packs').map((pack) => pack.id);
      if (!Array.isArray(ids) || ids.length !== known.length || !known.every((pack) => ids.includes(pack))) throw new Refused(409, 'changed', 'The list has changed. Load it again');
      ids.forEach((pack, i) => run('UPDATE packs SET position = ? WHERE id = ?', i + 1, pack));
      publish();
      return { ok: true };
    }
    const pack = findPack(id);
    if (action === 'POST packs ID versions') return upload(request, session, id);
    if (action === 'PATCH packs ID') {
      const { name, description } = await readJson(request);
      const clean = (text) => (typeof text === 'string' ? text.replace(/\p{Cc}/gu, ' ').trim() : '');
      if (!clean(name) || clean(name).length > 100 || clean(description).length > 500) throw new Refused(400, 'bad-text', 'The name needs 1 to 100 letters, the description at most 500');
      if (get('SELECT 1 FROM packs WHERE name = ? COLLATE NOCASE AND id != ?', clean(name), id)) throw new Refused(409, 'exists', 'Another pack has this name');
      run('UPDATE packs SET name = ?, description = ? WHERE id = ?', clean(name), clean(description), id);
      publish();
      log(session.admin, 'Changed a pack', clean(name));
      return { ok: true };
    }
    if (action === 'PUT packs ID picture') {
      const data = await readBytes(request, 1_000_000);
      checkPicture(data, 1024);
      writeFileSync(pictureFile(id), data, { mode: 0o600 });
      run('UPDATE packs SET picture = ? WHERE id = ?', Date.now(), id);
      publish();
      log(session.admin, 'Changed a picture', pack.name);
      return { ok: true };
    }
    if (action === 'GET packs ID picture') {
      if (!pack.picture) throw new Refused(404, 'not-found', 'This pack has no picture');
      response.writeHead(200, { 'Content-Type': 'image/png', 'X-Content-Type-Options': 'nosniff', 'Cache-Control': 'private, no-cache' });
      await pipeline(createReadStream(pictureFile(id)), response);
      return undefined;
    }
    if (action === 'POST packs ID publish') {
      const { version: wanted, code: given } = await readJson(request);
      const chosen = findVersion(id, String(wanted));
      confirm(session, given);
      run('UPDATE packs SET live = ? WHERE id = ?', chosen.id, id);
      publish();
      log(session.admin, 'Published a pack', `${pack.name} ${chosen.version}`);
      return { ok: true };
    }
    if (action === 'POST packs ID hide') {
      run('UPDATE packs SET live = NULL WHERE id = ?', id);
      publish();
      log(session.admin, 'Hid a pack', pack.name);
      return { ok: true };
    }
    if (action === 'DELETE packs ID versions VERSION') {
      const old = findVersion(id, version);
      if (pack.live === old.id) throw new Refused(409, 'live', 'Players get this version right now. Publish another one or hide the pack first');
      run('DELETE FROM versions WHERE id = ?', old.id);
      rmSync(packFile(old.id), { force: true });
      log(session.admin, 'Deleted a version', `${pack.name} ${old.version}`);
      return { ok: true };
    }
    if (action === 'DELETE packs ID') {
      confirm(session, (await readJson(request)).code);
      const files = all('SELECT id FROM versions WHERE pack = ?', id).map((row) => packFile(row.id));
      run('DELETE FROM packs WHERE id = ?', id);
      publish();
      for (const file of [...files, pictureFile(id)]) rmSync(file, { force: true });
      log(session.admin, 'Deleted a pack', pack.name);
      return { ok: true };
    }
    throw new Refused(404, 'not-found', 'There is nothing here');
  }

  // --- what the public server knows ---

  /** Asks the sync server, which knows accounts and crashes, over a socket that only we can open. */
  function askSync(method, path, body) {
    return new Promise((resolve, reject) => {
      const call = httpRequest({ socketPath: config.syncSocket, method, path, timeout: 10_000 }, async (response) => {
        try {
          const data = JSON.parse(await readBytes(response, 20_000_000));
          if (response.statusCode !== 200) throw new Refused(response.statusCode, data.error, data.message);
          resolve(data);
        } catch (error) {
          reject(error);
        }
      });
      call.on('timeout', () => call.destroy(new Error('timeout')));
      call.on('error', () => reject(new Refused(502, 'sync-offline', 'The sync server does not answer')));
      call.end(body && JSON.stringify(body));
    });
  }

  /** The id and name of a Kobyte account, if the password is right. */
  const checkAccount = (name, password) => askSync('POST', '/sign-in', { name, password });

  /** Every other address of the dashboard. Only signing in works without a session. */
  async function answer(request, response) {
    const [kind, id, part, version] = decodeURIComponent(new URL(request.url, 'http://admin').pathname).replace(/^\/admin\/api\//, '').split('/');
    const isId = /^[A-Za-z0-9]{8,20}$/;
    const action = [request.method, kind, id && (id === 'order' ? id : 'ID'), part, version && 'VERSION'].filter(Boolean).join(' ');
    checkOrigin(request, config.origin);
    if (action === 'POST session') return signIn(request, response);
    const session = signedIn(request);
    if (id && id !== 'order' && !isId.test(id)) throw new Refused(404, 'not-found', 'There is nothing here');
    if (kind === 'packs') return answerPacks(request, response, session, action, id, version);

    if (action === 'GET session') return { name: session.admin };
    if (action === 'DELETE session') {
      run('DELETE FROM sessions WHERE id = ?', session.id);
      response.setHeader('Set-Cookie', cookie(COOKIE, '', 0));
      return { ok: true };
    }
    if (action === 'GET sessions')
      return all('SELECT id, browser, created, seen FROM sessions ORDER BY seen DESC').map((row) => ({ ...row, current: row.id === session.id }));
    if (action === 'DELETE sessions ID') {
      if (!run('DELETE FROM sessions WHERE id = ?', id).changes) throw new Refused(404, 'not-found', 'This session has ended already');
      log(session.admin, 'Ended a session');
      return { ok: true };
    }
    if (action === 'GET log') return all('SELECT * FROM log ORDER BY rowid DESC LIMIT 200');
    if (action === 'GET overview') {
      const disk = statfsSync(store);
      // the dashboard still opens when the other server is down
      const sync = await askSync('GET', '/overview').catch(() => null);
      return {
        sync,
        disk: { free: disk.bavail * disk.bsize, size: disk.blocks * disk.bsize },
        packs: get('SELECT count(*) AS n FROM packs WHERE live IS NOT NULL').n,
        drafts: get('SELECT count(*) AS n FROM packs WHERE live IS NULL').n,
      };
    }
    if (['GET accounts', 'GET crashes', 'GET crashes ID'].includes(action)) return askSync('GET', id ? `/${kind}/${id}` : `/${kind}`);
    if (action === 'GET accounts ID picture') {
      const { picture } = await askSync('GET', `/accounts/${id}/picture`);
      return sendPicture(response, Buffer.from(picture, 'base64'));
    }
    if (action === 'POST accounts ID plan') {
      const { until, unlimited } = await readJson(request);
      const result = await askSync('POST', `/accounts/${id}/plan`, { until, unlimited });
      const plan = unlimited === true ? 'unlimited' : until > Date.now() ? `paid until ${new Date(until).toISOString().slice(0, 10)}` : 'free';
      log(session.admin, 'Changed a plan', `${id}: ${plan}`);
      return result;
    }
    if (action === 'DELETE accounts ID') {
      confirm(session, (await readJson(request)).code);
      const result = await askSync('DELETE', `/accounts/${id}`);
      log(session.admin, 'Deleted an account', id);
      return result;
    }
    if (action === 'POST crashes ID fixed') return askSync('POST', `/crashes/${id}/fixed`, { fixed: (await readJson(request)).fixed === true });
    if (action === 'DELETE crashes ID') return askSync('DELETE', `/crashes/${id}`);
    throw new Refused(404, 'not-found', 'There is nothing here');
  }

  /** The sync server asks this when an admin signs in there. Only reachable inside the container. */
  async function answerCode(request) {
    const { account, code: given } = await readJson(request);
    const admin = get('SELECT name FROM admins WHERE account = ?', String(account));
    return { ok: Boolean(admin) && useCode(admin.name, given) };
  }

  /** nginx sends the name of each pack file that was downloaded, and nothing else. The number is all that is kept. */
  function countDownload(message) {
    const id = /\/files\/packs\/[\w.-]+-([A-Z0-9]{12})\.mrpack$/.exec(message)?.[1];
    if (!id || !run('UPDATE versions SET downloads = downloads + 1 WHERE id = ?', id).changes) return;
    // on its own, so it stays when an old version is deleted
    run('UPDATE packs SET downloads = downloads + 1 WHERE id = (SELECT pack FROM versions WHERE id = ?)', id);
  }

  return {
    server: createServer(listener(answer)),
    codeServer: createServer(listener(answerCode)),
    countDownload,
    clean() {
      cleanSessions();
      cleanLimits();
      run('DELETE FROM log WHERE time < ?', Date.now() - 365 * DAY);
    },
    checkAccount,
    /** Makes the account of checkAccount() an admin, or gives an admin a new code and ends all sessions. */
    async setAdmin({ id, name }, secret = newSecret()) {
      await askSync('POST', `/accounts/${id}/admin`, {});
      run('DELETE FROM admins WHERE name = ? OR account = ?', name, id);
      // The two columns for a password can't be removed or empty, see above. No password fits to random ones.
      run('INSERT INTO admins (name, account, salt, password, secret) VALUES (?, ?, ?, ?, ?)', name, id, randomBytes(16), randomBytes(32), secret);
      log(name, 'Made an admin on the server');
      return secret;
    },
    close() {
      this.server.close();
      this.codeServer.close();
      db.close();
    },
  };
}

/** Asks for the password without showing it. */
async function askPassword(question) {
  const silent = new Writable({ write: (_, __, done) => done() });
  const input = createInterface({ input: process.stdin, output: silent, terminal: true });
  process.stdout.write(question);
  const answer = await input.question('');
  input.close();
  process.stdout.write('\n');
  return answer;
}

if (import.meta.main) {
  const { ADMIN_DATA, PACKS_FOLDER, SYNC_SOCKET, ORIGIN, PORT, DOWNLOADS_PORT } = process.env;
  // A missing disk must not look like an empty server, so the folder is never made here.
  if (!ADMIN_DATA || !existsSync(ADMIN_DATA) || !PACKS_FOLDER) throw new Error('ADMIN_DATA and PACKS_FOLDER have to be set');
  const admin = createAdmin(ADMIN_DATA, PACKS_FOLDER, { syncSocket: SYNC_SOCKET, ...(ORIGIN && { origin: ORIGIN }) });
  const [command, name] = process.argv.slice(2);
  if (command === 'set-admin' && name) {
    // only the sentence, not where in the code it happened
    process.on('uncaughtException', (error) => {
      console.error(error.message);
      process.exit(1);
    });
    if (!process.stdin.isTTY) throw new Error('Run this in a terminal');
    const account = await admin.checkAccount(name, await askPassword(`The password of the Kobyte account ${name}: `));
    const secret = newSecret();
    console.log(`\nAdd this key to your authenticator app (time based, 6 digits):\n\n  ${secret.match(/.{4}/g).join(' ')}\n`);
    const input = createInterface({ input: process.stdin, output: process.stdout });
    const given = await input.question('The code it shows now: ');
    input.close();
    const now = Math.floor(Date.now() / 30_000);
    if (![now - 1, now, now + 1].some((step) => appCode(secret, step) === given.replace(/\s/g, ''))) throw new Error('This code is wrong. Nothing was changed');
    await admin.setAdmin(account, secret);
    console.log(`${account.name} can sign in to the dashboard now. The key is not shown again.`);
    admin.close();
  } else if (command) {
    console.log('Usage: admin.mjs set-admin NAME    makes a Kobyte account an admin, or sets a new code');
    admin.close();
  } else {
    admin.clean();
    setInterval(() => admin.clean(), DAY);
    admin.server.listen(Number(PORT ?? 4401), '127.0.0.1', () => console.log('Kobyte admin is running'));
    admin.codeServer.listen(4404, '127.0.0.1');
    createSocket('udp4', (message) => admin.countDownload(message.toString().trim())).bind(Number(DOWNLOADS_PORT ?? 4402), '127.0.0.1');
  }
}
