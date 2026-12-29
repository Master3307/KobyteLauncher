import assert from 'node:assert/strict';
import { once } from 'node:events';
import { existsSync, mkdtempSync, readdirSync, readFileSync, rmSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { after, test } from 'node:test';
import { crc32, deflateRawSync, gzipSync } from 'node:zlib';
import { createAdmin } from './admin.mjs';
import { scrub } from './crashes.mjs';
import { appCode } from './shared.mjs';
import { createSync } from './sync.mjs';

const folder = mkdtempSync(join(tmpdir(), 'kobyte-admin-'));
after(() => rmSync(folder, { recursive: true, force: true }));
const origin = 'https://test.example';
const password = 'only for this test';
let number = 0;

async function start(options) {
  const base = join(folder, String(number++));
  const files = join(base, 'public');
  const socket = join(base, 'sync.sock');
  const admin = createAdmin(join(base, 'admin'), files, { origin, keepFree: 0, syncSocket: socket, ...options });
  admin.codeServer.listen(0, '127.0.0.1');
  await once(admin.codeServer, 'listening');
  admin.codeServer.unref();
  const sync = createSync(join(base, 'sync'), { origin, keepFree: 0, codeServer: `http://127.0.0.1:${admin.codeServer.address().port}` });
  sync.adminServer.listen(socket);
  sync.server.listen(0, '127.0.0.1');
  await Promise.all([once(sync.server, 'listening'), once(sync.adminServer, 'listening')]);
  sync.server.unref();
  sync.adminServer.unref();
  const address = `http://127.0.0.1:${sync.server.address().port}`;
  /** Sends something to the public server. */
  const visit = async (path, body, token) => {
    const response = await fetch(`${address}/sync/${path}`, { method: 'POST', body: JSON.stringify(body), headers: token && { Authorization: `Bearer ${token}` } });
    return { status: response.status, data: await response.json() };
  };
  const { data: boss } = await visit('account', { name: 'boss', password });
  const secret = await admin.setAdmin(await admin.checkAccount('boss', password));
  admin.server.listen(0, '127.0.0.1');
  await once(admin.server, 'listening');
  // a test that fails doesn't close it, and would keep the others waiting forever
  admin.server.unref();
  // the oldest valid code must not run out in the middle of a test
  const left = 30_000 - (Date.now() % 30_000);
  if (left < 3000) await new Promise((done) => setTimeout(done, left));
  let step = Math.floor(Date.now() / 30_000) - 1;
  const call = async (method, path, { body, cookie, ip = '192.0.2.1', from = origin } = {}) => {
    const response = await fetch(`http://127.0.0.1:${admin.server.address().port}/admin/api/${path}`, {
      method,
      body: body && !Buffer.isBuffer(body) ? JSON.stringify(body) : body,
      headers: { 'CF-Connecting-IP': ip, ...(from && { Origin: from }), ...(cookie && { Cookie: cookie }) },
    });
    const data = response.headers.get('content-type') === 'application/json' ? await response.json() : await response.arrayBuffer();
    return { status: response.status, data, setCookie: response.headers.get('set-cookie') };
  };
  // three codes are valid at any time, and each works once
  const nextCode = () => appCode(secret, step++);
  const signIn = async () => {
    const { status, setCookie } = await call('POST', 'session', { body: { name: 'boss', password, code: nextCode() } });
    assert.equal(status, 200);
    return setCookie.split(';')[0];
  };
  return { admin, sync, address, visit, boss, base, files, secret, call, nextCode, signIn };
}

function zip(files) {
  const parts = [];
  const list = [];
  let at = 0;
  for (const [name, content] of files) {
    const data = Buffer.from(content);
    const packed = deflateRawSync(data);
    const head = Buffer.alloc(26);
    head.writeUInt16LE(20, 0);
    head.writeUInt16LE(8, 4);
    head.writeUInt32LE(crc32(data), 10);
    head.writeUInt32LE(packed.length, 14);
    head.writeUInt32LE(data.length, 18);
    head.writeUInt16LE(Buffer.byteLength(name), 22);
    const central = Buffer.alloc(14);
    central.writeUInt32LE(at, 10);
    parts.push(Buffer.from('PK\x03\x04'), head, Buffer.from(name), packed);
    list.push(Buffer.from('PK\x01\x02\x14\x00'), head, central, Buffer.from(name));
    at += 30 + Buffer.byteLength(name) + packed.length;
  }
  const directory = Buffer.concat(list);
  const end = Buffer.alloc(22);
  end.write('PK\x05\x06');
  end.writeUInt16LE(files.length, 8);
  end.writeUInt16LE(files.length, 10);
  end.writeUInt32LE(directory.length, 12);
  end.writeUInt32LE(at, 16);
  return Buffer.concat([...parts, directory, end]);
}
const mod = (change) => ({ path: 'mods/a.jar', hashes: { sha512: 'a'.repeat(128) }, downloads: ['https://cdn.modrinth.com/a.jar'], ...change });
const pack = (version, { files = [mod()], extra = [], ...change } = {}) =>
  zip([['modrinth.index.json', JSON.stringify({ formatVersion: 1, game: 'minecraft', name: 'My Pack', versionId: version, summary: 'Fun', dependencies: { minecraft: '1.21' }, files, ...change })], ...extra]);
const png = (width) => {
  const data = Buffer.alloc(40);
  Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]).copy(data);
  data.write('IHDR', 12);
  data.writeUInt32BE(width, 16);
  data.writeUInt32BE(width, 20);
  return data;
};

test('the codes are those of every authenticator app (RFC 6238)', () => {
  assert.equal(appCode('GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ', Math.floor(1111111109 / 30)), '081804');
  assert.equal(appCode('GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ', Math.floor(2000000000 / 30)), '279037');
});

test('signing in needs the name, the password and then a code that was not used before', async () => {
  const s = await start();
  const good = { name: 'boss', password, code: s.nextCode() };
  const refused = async (change) => (await s.call('POST', 'session', { body: { ...good, ...change } })).data.error;
  assert.deepEqual([await refused({ name: 'nobody' }), await refused({ password: 'wrong' })], ['wrong-password', 'wrong-password'], 'does not tell which names exist');
  assert.equal(await refused({ password: 'wrong', code: undefined }), 'wrong-password', 'the code is only asked after the right password');
  assert.equal(await refused({ code: undefined }), 'code-needed');
  assert.equal(await refused({ code: '000000' }), 'wrong-code');
  const { status, setCookie } = await s.call('POST', 'session', { body: good });
  assert.equal(status, 200);
  assert.match(setCookie, /^__Host-.*; Path=\/; .*Secure; HttpOnly; SameSite=Strict$/);
  assert.equal((await s.call('POST', 'session', { body: good, ip: '192.0.2.2' })).status, 403, 'the code is used up');
  assert.equal((await s.call('POST', 'session', { body: good })).status, 403);
  for (let i = 0; i < 3; i++) await s.call('POST', 'session', { body: good });
  assert.equal((await s.call('POST', 'session', { body: good })).status, 429, 'guessing gets slower');
  const file = readFileSync(join(s.base, 'admin/admin.db'));
  assert.ok(!file.includes(setCookie.slice(22, 60)) && !file.includes(password));
  s.admin.close();
});

test('an admin is a Kobyte account, whatever its name is', async () => {
  const s = await start();
  await s.visit('account', { name: 'Steve', password });
  assert.equal((await s.call('POST', 'session', { body: { name: 'Steve', password, code: s.nextCode() } })).status, 403, 'other accounts stay out');
  await assert.rejects(s.admin.checkAccount('boss', 'wrong password'));

  const newPassword = 'another one for this test';
  assert.equal((await s.visit('name', { name: 'chief' }, s.boss.token)).status, 200);
  assert.equal((await s.visit('password', { password, newPassword }, s.boss.token)).status, 200);
  await s.visit('account', { name: 'boss', password });
  const code = s.nextCode();
  assert.equal((await s.call('POST', 'session', { body: { name: 'boss', password, code } })).status, 403, 'the old name belongs to somebody else');
  assert.equal((await s.call('POST', 'session', { body: { name: 'chief', password: newPassword, code } })).status, 200);
  assert.equal((await s.call('GET', 'overview')).status, 401);
  s.sync.close();
  s.admin.close();
});

test('an admin also needs the code on the public server, with the password and with the recovery key', async () => {
  const s = await start();
  const signIn = (totp) => s.visit('sign-in', { name: 'boss', password, totp });
  assert.equal((await signIn()).data.error, 'code-needed');
  assert.equal((await signIn('000000')).data.error, 'wrong-app-code');
  const code = s.nextCode();
  assert.equal((await signIn(code)).status, 200);
  assert.equal((await signIn(code)).status, 403, 'each code works once');
  assert.equal((await s.call('POST', 'session', { body: { name: 'boss', password, code } })).status, 403, 'on both servers');
  const recover = (totp) => s.visit('recover', { recoveryKey: s.boss.recoveryKey, password: 'a new password', totp });
  assert.equal((await recover()).data.error, 'code-needed');
  assert.equal((await signIn(s.nextCode())).status, 200, 'the old password still works');
  assert.equal((await recover(s.nextCode())).status, 200);
  s.admin.codeServer.close();
  s.admin.codeServer.closeAllConnections();
  assert.equal((await s.visit('sign-in', { name: 'boss', password: 'a new password', totp: '123456' })).data.error, 'code-offline');
  s.sync.close();
  s.admin.close();
});

test('with the right password, codes can not be guessed', async () => {
  const s = await start();
  for (let i = 0; i < 5; i++) await s.call('POST', 'session', { ip: `192.0.2.${i}`, body: { name: 'boss', password, code: 'xxxxxx' } });
  assert.equal((await s.call('POST', 'session', { ip: '192.0.2.9', body: { name: 'boss', password, code: s.nextCode() } })).status, 403);
  s.admin.close();
});

test('nothing works without a session or from another page, and sessions end', async () => {
  const s = await start({ idleMinutes: 1 / 60 });
  for (const path of ['session', 'sessions', 'packs', 'log', 'overview', 'accounts', 'crashes', 'crashes/ABCDEFGH']) assert.equal((await s.call('GET', path)).status, 401, path);
  for (const path of ['packs', 'packs/order', 'packs/ABCDEFGHIJKL/publish', 'accounts/ABCDEFGHIJKL/plan']) assert.equal((await s.call('POST', path, { body: {} })).status, 401, path);
  const cookie = await s.signIn();
  assert.equal((await s.call('GET', 'session', { cookie })).data.name, 'boss');
  for (const from of ['https://evil.example', null]) assert.equal((await s.call('POST', 'packs', { cookie, from, body: pack('1') })).status, 403);
  await new Promise((done) => setTimeout(done, 1200));
  assert.equal((await s.call('GET', 'session', { cookie })).status, 401, 'unused for too long');
  s.admin.close();
});

test('a pack goes from a draft to the launcher and back', async () => {
  const s = await start();
  const cookie = await s.signIn();
  const online = () => JSON.parse(readFileSync(join(s.files, 'packs.json')));
  const { data: first } = await s.call('POST', 'packs', { cookie, body: pack('1.0', { extra: [['overrides/mods/own.jar', 'x']] }) });
  assert.ok(!existsSync(join(s.files, 'packs.json')), 'a draft is not online');
  assert.deepEqual((await s.call('GET', 'packs', { cookie })).data[0].versions[0].included, ['overrides/mods/own.jar']);

  const publish = (version, code) => s.call('POST', `packs/${first.pack}/publish`, { cookie, body: { version, code } });
  assert.equal((await publish(first.version, '000000')).status, 403, 'publishing needs a code');
  assert.equal((await publish(first.version, s.nextCode())).status, 200);
  assert.equal((await s.call('PUT', `packs/${first.pack}/picture`, { cookie, body: png(64) })).status, 200);
  await s.call('PATCH', `packs/${first.pack}`, { cookie, body: { name: 'Better name', description: 'Text' } });
  const [entry] = online();
  assert.deepEqual([entry.id, entry.name, entry.version, entry.minecraft, entry.description], [first.pack, 'Better name', '1.0', '1.21', 'Text']);
  assert.deepEqual(readdirSync(s.files).sort(), [entry.file, entry.icon, 'packs.json'].sort());

  assert.equal((await s.call('POST', 'packs', { cookie, body: pack('1.0', { name: 'better NAME' }) })).status, 409);
  const { data: second } = await s.call('POST', `packs/${first.pack}/versions`, { cookie, body: pack('1.1') });
  assert.equal(online()[0].version, '1.0', 'a new version waits until it is published');
  assert.equal((await s.call('DELETE', `packs/${first.pack}/versions/${first.version}`, { cookie })).status, 409, 'players still get it');
  assert.equal((await publish(second.version, s.nextCode())).status, 200);
  assert.equal(online()[0].version, '1.1');
  assert.equal(readdirSync(s.files).length, 3, 'the old file is gone');
  await s.call('POST', `packs/${first.pack}/hide`, { cookie });
  assert.deepEqual([online(), readdirSync(s.files)], [[], ['packs.json']]);
  s.admin.close();
});

test('downloads are counted without knowing whose they are', async () => {
  const s = await start();
  const cookie = await s.signIn();
  const { data } = await s.call('POST', 'packs', { cookie, body: pack('1.0') });
  const line = `<190>Dec 25 05:21:00 nginx: /files/packs/my-pack-1.0-${data.version}.mrpack`;
  for (const message of [line, line, `${line}.part`, '/files/packs/x-AAAAAAAAAAAA.mrpack', "x' OR 1=1"]) s.admin.countDownload(message);
  const { data: packs } = await s.call('GET', 'packs', { cookie });
  assert.deepEqual([packs[0].downloads, packs[0].versions[0].downloads], [2, 2]);
  s.admin.close();
});

test('dangerous packs and pictures are refused and leave nothing behind', async () => {
  const s = await start();
  const cookie = await s.signIn();
  const broken = pack('1');
  const bad = {
    'not a zip': Buffer.from('hello'),
    'cut off': broken.subarray(0, broken.length - 30),
    'other game': pack('1', { game: 'other' }),
    'out of the folder': pack('1', { extra: [['overrides/../../evil', 'x']] }),
    'absolute': pack('1', { extra: [['/etc/evil', 'x']] }),
    'windows path': pack('1', { extra: [['overrides\\..\\evil', 'x']] }),
    'twice': pack('1', { extra: [['overrides/a', 'x'], ['overrides/A', 'y']] }),
    'mod out of the folder': pack('1', { files: [mod({ path: '../evil.jar' })] }),
    'other host': pack('1', { files: [mod({ downloads: ['https://evil.example/a.jar'] })] }),
    'fake host': pack('1', { files: [mod({ downloads: ['https://cdn.modrinth.com@evil.example/a.jar'] })] }),
    'no https': pack('1', { files: [mod({ downloads: ['http://cdn.modrinth.com/a.jar'] })] }),
    'no checksum': pack('1', { files: [mod({ hashes: {} })] }),
  };
  for (const [name, body] of Object.entries(bad)) assert.equal((await s.call('POST', 'packs', { cookie, body })).status, 400, name);
  assert.deepEqual(readdirSync(join(s.base, 'admin/packs')), []);
  const { data } = await s.call('POST', 'packs', { cookie, body: pack('1') });
  for (const body of [Buffer.from('<svg onload="alert(1)"/>'.padEnd(50)), png(5000)]) assert.equal((await s.call('PUT', `packs/${data.pack}/picture`, { cookie, body })).status, 400);
  s.admin.close();
});

test('the dashboard sees accounts and crashes, but no files', async () => {
  const s = await start();
  const { sync, address } = s;
  const account = await (await fetch(`${address}/sync/account`, { method: 'POST', body: '{"name":"Steve","password":"a long password","device":"My PC"}' })).json();
  await fetch(`${address}/sync/files/worlds/secret`, { method: 'PUT', body: 'x', headers: { Authorization: `Bearer ${account.token}` } });

  const event = (line) =>
    JSON.stringify({
      user: { ip_address: '1.2.3.4', username: 'anna' },
      release: 'kobyte@0.1.0.0',
      tags: { 'os.name': 'Linux', 'java.version': '17' },
      exception: { values: [{ module: 'java.io', type: 'IOException', value: 'No file /home/anna/pack for anna@example.org', stacktrace: { frames: [{ module: 'com.atlauncher.App', function: 'main', lineno: line }] } }] },
    });
  const send = (text) => fetch(`${address}/crash/api/1/envelope/`, { method: 'POST', body: gzipSync(`{"event_id":"1"}\n{"type":"event","length":${Buffer.byteLength(text)}}\n${text}\n`), headers: { 'Content-Encoding': 'gzip' } });
  assert.equal((await send(event(1))).status, 200);
  assert.equal((await send(event(2))).status, 200);
  assert.equal((await fetch(`${address}/crash/api/1/envelope/`, { method: 'POST', body: 'x\n{broken\n' })).status, 400);

  const cookie = await s.signIn();
  const accounts = (await s.call('GET', 'accounts', { cookie })).data.filter(({ name }) => name !== 'boss');
  assert.deepEqual([accounts.length, accounts[0].id, accounts[0].name, accounts[0].used], [1, account.id, 'Steve', 1]);
  const { data: crashes } = await s.call('GET', 'crashes', { cookie });
  assert.deepEqual([crashes.length, crashes[0].count], [1, 2], 'the same crash is one entry');
  const { data: reports } = await s.call('GET', `crashes/${crashes[0].id}`, { cookie });
  assert.equal(reports[0].errors[0].message, 'No file /home/NAME/pack for EMAIL');
  assert.equal(reports[0].release, 'kobyte@0.1.0.0');
  assert.ok(!/anna|1\.2\.3\.4|secret|My PC/.test(JSON.stringify([accounts, crashes, reports])));
  const limits = async () => (await fetch(`${address}/sync/account`, { headers: { Authorization: `Bearer ${account.token}` } })).json();
  assert.equal((await limits()).quota, 3_000_000_000);
  assert.equal((await s.call('POST', `accounts/${account.id}/plan`, { cookie, body: { until: 0, unlimited: true } })).status, 200);
  assert.equal((await limits()).quota, null, 'no limit');
  assert.equal((await s.call('GET', 'overview', { cookie })).data.sync.promised, 1, 'only counts what is used');
  assert.equal((await fetch(`${address}/overview`)).status, 401, 'the public side does not answer this');
  assert.equal((await s.call('DELETE', `accounts/${account.id}`, { cookie, body: { code: '000000' } })).status, 403);
  assert.equal((await s.call('DELETE', `accounts/${account.id}`, { cookie, body: { code: s.nextCode() } })).status, 200);
  assert.equal((await s.call('GET', 'overview', { cookie })).data.sync.accounts, 1);
  sync.close();
  assert.equal((await s.call('GET', 'overview', { cookie })).data.sync, null, 'the dashboard works without the other server');
  s.admin.close();
});

test('names in paths and addresses are removed from messages', () => {
  assert.equal(scrub('C:\\Users\\Anna Smith\\a.txt'), 'C:\\Users\\NAME\\a.txt');
  assert.equal(scrub('/home/anna'), '/home/NAME');
  assert.equal(scrub('to 192.168.1.5 or 2001:db8:1:2:3:4:5:6'), 'to ADDRESS or ADDRESS');
  assert.equal(scrub(`token ${'a1'.repeat(20)}`), 'token KEY');
});
