import { createHash } from 'node:crypto';
import assert from 'node:assert/strict';
import { once } from 'node:events';
import { mkdtempSync, readdirSync, readFileSync, rmSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { DatabaseSync } from 'node:sqlite';
import { after, test } from 'node:test';
import { appCode, newSecret } from './shared.mjs';
import { checkPath, createSync } from './sync.mjs';

const folders = [];
after(() => folders.forEach((folder) => rmSync(folder, { recursive: true, force: true })));

const password = 'a long password';
let players = 0;

async function start(options) {
  const folder = mkdtempSync(join(tmpdir(), 'kobyte-sync-'));
  folders.push(folder);
  const sync = createSync(folder, { freeQuota: 100, paidQuota: 1000, capacity: 10_000, keepFree: 0, ...options });
  sync.server.listen(0, '127.0.0.1');
  await once(sync.server, 'listening');
  const call = async (method, path, { token, body, ip = '192.0.2.1' } = {}) => {
    const response = await fetch(`http://127.0.0.1:${sync.server.address().port}/sync${path}`, {
      method,
      body: typeof body === 'object' ? JSON.stringify(body) : body,
      headers: { 'CF-Connecting-IP': ip, ...(token && { Authorization: `Bearer ${token}` }) },
    });
    const text = await response.text();
    return { status: response.status, text, ...(text.startsWith('{') ? JSON.parse(text) : {}) };
  };
  return { ...sync, folder, call, join: async (ip, name = `player${++players}`) => call('POST', '/account', { body: { name, password, device: 'PC' }, ip }) };
}

test('files can be saved, replaced, read and removed', async () => {
  const s = await start();
  const { token, id } = await s.join();
  assert.equal((await s.call('PUT', '/files/instances/My%20Pack/options.txt', { token, body: 'old' })).status, 200);
  assert.equal((await s.call('PUT', '/files/instances/My%20Pack/options.txt', { token, body: 'newer' })).size, 5);
  assert.equal((await s.call('GET', '/files/instances/My%20Pack/options.txt', { token })).text, 'newer');
  assert.equal(readdirSync(join(s.folder, 'users', id)).length, 1, 'the old copy is gone from the disk');
  assert.equal((await s.call('DELETE', '/files/instances/My%20Pack/options.txt', { token })).deleted, true);
  assert.deepEqual(readdirSync(join(s.folder, 'users', id)), []);
  s.close();
});

test('the quota holds, also for uploads at the same time, and grows with the paid plan', async () => {
  const s = await start();
  const { token, id } = await s.join();
  const both = await Promise.all(['a', 'b'].map((name) => s.call('PUT', `/files/${name}`, { token, body: 'x'.repeat(60) })));
  assert.deepEqual(both.map(({ status }) => status).sort(), [200, 413]);
  s.setPaidUntil(id, Date.now() + 60_000);
  assert.equal((await s.call('PUT', '/files/c', { token, body: 'x'.repeat(500) })).status, 200);
  // The plan ends: nothing is deleted, but nothing new fits either.
  s.setPaidUntil(id, 0);
  assert.equal((await s.call('PUT', '/files/d', { token, body: 'x' })).error, 'full');
  assert.equal((await s.call('GET', '/files/c', { token })).status, 200);
  s.close();
});

test('nobody reaches the files or devices of someone else', async () => {
  const s = await start();
  const one = await s.join();
  const two = await s.join();
  await s.call('PUT', '/files/secret', { token: one.token, body: 'mine' });
  assert.equal((await s.call('GET', '/files/secret', { token: two.token })).status, 404);
  assert.equal((await s.call('GET', '/files/secret')).status, 401);
  const { devices } = await s.call('GET', '/account', { token: one.token });
  assert.equal((await s.call('DELETE', `/devices/${devices[0].id}`, { token: two.token })).status, 404);
  assert.equal((await s.call('PUT', `/devices/${devices[0].id}`, { token: two.token, body: { name: 'Mine now' } })).status, 404);
  assert.ok(!readFileSync(join(s.folder, 'sync.db')).includes(one.token), 'tokens are only stored as hashes');
  s.close();
});

test('a launcher that was allowed in the browser gets in, and nobody else', async () => {
  const s = await start();
  const { token } = await s.join();
  const secret = 'only the launcher knows this';
  const allow = async () => (await s.call('POST', '/link/allow', { token, body: { challenge: createHash('sha256').update(secret).digest('hex') } })).code;
  const use = async (body) => (await s.call('POST', '/link/use', { body: { device: 'Launcher', ...body } })).status;
  assert.equal(await use({ code: await allow(), secret }), 200);
  assert.equal(await use({ code: await allow() }), 403, 'the code alone is worth nothing');
  assert.equal(await use({ code: await allow(), secret: 'a guess' }), 403);
  const code = await allow();
  await use({ code, secret: 'a guess' });
  assert.equal(await use({ code, secret }), 403, 'one try only');
  const other = await s.call('POST', '/link', { token });
  assert.equal(await use({ code: other.code, secret }), 403, 'nobody can put their own account into a waiting launcher');
  assert.equal((await s.call('POST', '/link/allow', { token, body: { challenge: 'x' } })).status, 400);
  s.close();
});

test('a phone connects with a code that works once, and can be removed', async () => {
  const s = await start();
  const { token, recoveryKey } = await s.join();
  const { code } = await s.call('POST', '/link', { token });
  const phone = await s.call('POST', '/link/use', { body: { code: code.toLowerCase(), device: 'Phone' } });
  assert.equal(phone.status, 200);
  assert.equal((await s.call('POST', '/link/use', { body: { code } })).status, 403);
  const { devices } = await s.call('GET', '/account', { token });
  await s.call('DELETE', `/devices/${devices.find(({ name }) => name === 'Phone').id}`, { token });
  assert.equal((await s.call('GET', '/account', { token: phone.token })).status, 401);
  assert.equal((await s.call('POST', '/recover', { body: { recoveryKey, password } })).status, 200);
  s.close();
});

test('a device gets another name, checked like the first one', async () => {
  const s = await start();
  const { token } = await s.join();
  const [{ id }] = (await s.call('GET', '/account', { token })).devices;
  const rename = async (name) => {
    await s.call('PUT', `/devices/${id}`, { token, body: { name } });
    return (await s.call('GET', '/account', { token })).devices[0].name;
  };
  assert.equal(await rename('  Living room\n '), 'Living room');
  assert.equal(await rename('x'.repeat(100)), 'x'.repeat(60));
  assert.equal(await rename(' '), 'Unnamed device');
  s.close();
});

test('deleting removes everything at once, for every device', async () => {
  const s = await start();
  const { token, id, recoveryKey } = await s.join();
  await s.call('PUT', '/files/world.zip', { token, body: 'data' });
  assert.equal((await s.call('POST', '/delete', { token, body: {} })).error, 'confirm');
  assert.equal((await s.call('POST', '/delete', { token, body: { confirm: 'DELETE' } })).deleted, true);
  assert.deepEqual(readdirSync(join(s.folder, 'users')), []);
  assert.equal((await s.call('GET', '/account', { token })).status, 401);
  assert.equal((await s.call('POST', '/recover', { body: { recoveryKey } })).status, 403);
  assert.deepEqual(s.overview(), { accounts: 0, paid: 0, used: 0, promised: 0, capacity: 10_000 });
  for (const file of readdirSync(s.folder).filter((name) => name.startsWith('sync.db')))
    assert.ok(!readFileSync(join(s.folder, file)).includes(id), `${file} still has the account`);
  s.close();
});

test('the server does not promise more space than it has, and slows down guessing', async () => {
  const s = await start({ capacity: 200 });
  assert.equal((await s.join('192.0.2.1')).status, 200);
  assert.equal((await s.join('192.0.2.2')).status, 200);
  assert.equal((await s.join('192.0.2.3')).error, 'no-places');
  assert.equal(s.overview().accounts, 2);
  const tries = [];
  for (let i = 0; i < 11; i++) tries.push((await s.call('POST', '/recover', { body: { recoveryKey: 'WRONG' } })).status);
  assert.equal(tries.at(-1), 429);
  s.clean();
  assert.equal(readdirSync(join(s.folder, 'users')).length, 2, 'the folder of the refused account is cleaned up');
  s.close();
});

test('unused accounts are deleted, paid ones are not', async () => {
  const s = await start({ inactiveDays: -1 });
  const free = await s.join();
  const paid = await s.join();
  s.setPaidUntil(paid.id, Date.now() + 60_000);
  s.clean();
  assert.equal((await s.call('GET', '/account', { token: free.token })).status, 401);
  assert.equal((await s.call('GET', '/account', { token: paid.token })).status, 200);
  s.close();
});

test('sign-in data, programs and tricky names are refused', () => {
  for (const path of ['configs/accounts.json', 'a/ACCOUNTS.JSON', 'mods/a.jar', '../x', 'a//b', '/a', 'a\\b', 'a\nb', 'a.', 'C:x', ''])
    assert.throws(() => checkPath(path), undefined, path);
  assert.equal(checkPath('instances/Übung 1/saves/world.zip'), 'instances/Übung 1/saves/world.zip');
});

test('a name and password sign in, and a new password signs everyone else out', async () => {
  const s = await start();
  const { token } = await s.join('192.0.2.1', 'Steve');
  const signIn = (name, given, ip = '192.0.2.9') => s.call('POST', '/sign-in', { body: { name, password: given, device: 'Laptop' }, ip });
  assert.equal((await s.join('192.0.2.2', 'steve')).error, 'name-taken');
  assert.equal((await signIn('Steve', 'wrong password')).error, 'wrong-password');
  assert.deepEqual(await signIn('Nobody', password), await signIn('Steve', 'wrong password'), 'does not tell which names exist');
  const laptop = await signIn('steve', password);
  assert.equal(laptop.status, 200);
  const newPassword = 'another password';
  assert.equal((await s.call('POST', '/password', { token, body: { password: 'wrong password', newPassword } })).status, 403);
  assert.equal((await s.call('POST', '/password', { token, body: { password, newPassword: 'short' } })).error, 'bad-password');
  assert.equal((await s.call('POST', '/password', { token, body: { password, newPassword } })).status, 200);
  assert.equal((await s.call('GET', '/account', { token })).status, 200);
  assert.equal((await s.call('GET', '/account', { token: laptop.token })).status, 401);
  assert.equal((await signIn('Steve', password)).status, 403);
  assert.equal((await signIn('Steve', newPassword)).status, 200);
  assert.ok(!readFileSync(join(s.folder, 'sync.db')).includes(newPassword) && !readFileSync(join(s.folder, 'sync.db-wal')).includes(newPassword));
  for (const name of ['ab', 'a b', '<b>name</b>', 'x'.repeat(21), undefined]) assert.equal((await s.call('POST', '/name', { token, body: { name } })).error, 'bad-name');
  s.close();
});

test('the recovery key sets a new password once and is replaced', async () => {
  const s = await start();
  const { token, recoveryKey } = await s.join('192.0.2.1', 'Alex');
  const recover = (key, given) => s.call('POST', '/recover', { body: { recoveryKey: key, password: given } });
  assert.equal((await recover(recoveryKey, 'short')).error, 'bad-password');
  const { recoveryKey: next, status } = await recover(recoveryKey, 'a new password');
  assert.equal(status, 200);
  assert.equal((await s.call('GET', '/account', { token })).status, 401, 'old devices are signed out');
  assert.equal((await recover(recoveryKey, 'a new password')).status, 403);
  assert.equal((await recover(next, 'a new password')).status, 200);
  s.close();
});

test('two-step sign-in asks for a code, and the recovery key gets around a lost phone', async () => {
  const s = await start();
  const { token, recoveryKey } = await s.join('192.0.2.1', 'Robin');
  let ip = 10;
  const post = (path, body) => s.call('POST', path, { token, body, ip: `192.0.2.${ip++}` });
  const signIn = (totp, given = password) => post('/sign-in', { name: 'Robin', password: given, totp });
  const key = newSecret();
  const now = Math.floor(Date.now() / 30_000);
  assert.equal((await post('/two-step', { password, key, totp: '000000' })).error, 'wrong-app-code', 'the app has to know the key');
  assert.equal((await post('/two-step', { password: 'wrong password', key, totp: appCode(key, now - 1) })).error, 'wrong-password');
  assert.equal((await post('/two-step', { password, key: 'short', totp: appCode(key, now - 1) })).status, 400);
  assert.equal((await signIn()).status, 200, 'still off');
  assert.equal((await post('/two-step', { password, key, totp: appCode(key, now - 1) })).status, 200);
  assert.equal((await s.call('GET', '/account', { token })).twoStep, true);

  assert.equal((await signIn(undefined, 'wrong password')).error, 'wrong-password', 'nobody else learns that there is a code');
  assert.equal((await signIn()).error, 'code-needed');
  assert.equal((await signIn(appCode(key, now - 1))).error, 'wrong-app-code', 'each code works once');
  assert.equal((await signIn(appCode(key, now))).status, 200);
  assert.equal((await post('/recovery-key', { password })).error, 'code-needed', 'or the key would be a way around the code');
  for (let i = 0; i < 4; i++) assert.equal((await post('/two-step/off', { totp: '000000' })).status, 403);
  await signIn('000000');
  assert.equal((await signIn(appCode(key, now + 1))).status, 403, 'nobody can try all codes');

  assert.equal((await post('/recover', { recoveryKey, password: 'a new password' })).status, 200);
  const laptop = await signIn(undefined, 'a new password');
  assert.equal((await s.call('GET', '/account', { token: laptop.token })).twoStep, false);
  const fresh = await s.call('POST', '/recovery-key', { token: laptop.token, body: { password: 'a new password' } });
  assert.equal((await post('/recover', { recoveryKey: fresh.recoveryKey, password })).status, 200);
  s.close();
});

test('only a small PNG can be the picture', async () => {
  const s = await start();
  const { token } = await s.join();
  const png = (size) => {
    const data = Buffer.alloc(40);
    Buffer.from('89504e470d0a1a0a0000000d49484452', 'hex').copy(data);
    data.writeUInt32BE(size, 16);
    data.writeUInt32BE(size, 20);
    return data.toString('base64');
  };
  const send = (picture) => s.call('POST', '/picture', { token, body: { picture } });
  assert.equal((await send(png(257))).status, 400);
  assert.equal((await send(Buffer.from('<svg onload="alert(1)"/>').toString('base64'))).status, 400);
  assert.equal((await send('A'.repeat(500_000))).status, 413);
  assert.equal((await send(png(256))).status, 200);
  assert.ok((await s.call('GET', '/account', { token })).picture);
  assert.equal((await s.call('GET', '/picture', { token })).status, 200);
  await send(null);
  assert.equal((await s.call('GET', '/picture', { token })).status, 404);
  s.close();
});

test('downloads are only a number, and an admin does not count', async () => {
  const s = await start({ origin: 'https://kobyte.test' });
  const download = async (headers) => {
    const response = await fetch(`http://127.0.0.1:${s.server.address().port}/sync/downloads`, { method: 'POST', headers: { Origin: 'https://kobyte.test', ...headers } });
    return (await response.json()).counted ?? response.status;
  };
  const { id, token } = await s.join();
  const cookie = { Cookie: `__Host-kobyte=${token}` };
  assert.equal(await download({}), true);
  assert.equal(await download(cookie), true, 'someone with a normal account counts');
  new DatabaseSync(join(s.folder, 'sync.db')).exec(`UPDATE accounts SET admin = 1 WHERE id = '${id}'`);
  assert.equal(await download(cookie), false);
  assert.equal(await download({ Cookie: '__Host-kobyte-admin=x' }), false, 'signed in on the dashboard');
  assert.equal(await download({ Origin: 'https://evil.example' }), 403);
  assert.equal((await s.call('GET', '/downloads')).downloads, 2);
  s.close();
});

test('hidden notes about unfinished languages are remembered for the account', async () => {
  const s = await start();
  const { token } = await s.join();
  assert.equal((await s.call('GET', '/account', { token })).hiddenNotes, null);
  assert.equal((await s.call('POST', '/hidden-notes', { token, body: { languages: ['fr', 'swg', 'fr'] } })).status, 200);
  assert.deepEqual((await s.call('GET', '/account', { token })).hiddenNotes, ['fr', 'swg']);
  for (const languages of ['fr', [1], ['<b>'], undefined]) assert.equal((await s.call('POST', '/hidden-notes', { token, body: { languages } })).status, 400);
  assert.equal((await s.call('POST', '/hidden-notes', { body: { languages: [] } })).status, 401);
  assert.deepEqual((await s.call('GET', '/account', { token })).hiddenNotes, ['fr', 'swg']);
  s.close();
});

test('the surface of the cube is remembered for the account', async () => {
  const s = await start();
  const { token } = await s.join();
  assert.equal((await s.call('GET', '/account', { token })).surface, null);
  assert.equal((await s.call('POST', '/surface', { token, body: { surface: 'clean' } })).status, 200);
  for (const surface of ['shiny', 1, null, undefined]) assert.equal((await s.call('POST', '/surface', { token, body: { surface } })).status, 400);
  assert.equal((await s.call('POST', '/surface', { body: { surface: 'clean' } })).status, 401);
  assert.equal((await s.call('GET', '/account', { token })).surface, 'clean');
  s.close();
});
