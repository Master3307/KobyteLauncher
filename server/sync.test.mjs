import assert from 'node:assert/strict';
import { once } from 'node:events';
import { mkdtempSync, readdirSync, readFileSync, rmSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { after, test } from 'node:test';
import { checkPath, createSync } from './sync.mjs';

const folders = [];
after(() => folders.forEach((folder) => rmSync(folder, { recursive: true, force: true })));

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
  return { ...sync, folder, call, join: async (ip) => call('POST', '/account', { body: { device: 'PC' }, ip }) };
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
  assert.ok(!readFileSync(join(s.folder, 'sync.db')).includes(one.token), 'tokens are only stored as hashes');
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
  assert.equal((await s.call('POST', '/recover', { body: { recoveryKey } })).status, 200);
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
