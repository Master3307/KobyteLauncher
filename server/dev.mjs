// Both servers with example data, only for this computer. "pnpm dev" in website/ and app/ connect to them.
// The made-up sign-in is saved in testServer/sign-in.json. "node server/dev.mjs code" shows the current admin code.
import { createHash, randomBytes } from 'node:crypto';
import { existsSync, mkdirSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';
import { createAdmin } from './admin.mjs';
import { appCode } from './shared.mjs';
import { createSync } from './sync.mjs';

const folder = join(import.meta.dirname, '../testServer');
const saved = join(folder, 'sign-in.json');
if (process.argv[2] === 'code') {
  console.log(appCode(JSON.parse(readFileSync(saved)).admin.secret));
  process.exit();
}

mkdirSync(folder, { recursive: true });
const socket = join(folder, 'sync.sock');
rmSync(socket, { force: true });
const sync = createSync(join(folder, 'sync'), { origin: 'http://localhost:5173', keepFree: 0 });
const admin = createAdmin(join(folder, 'admin'), join(folder, 'files/packs'), { origin: 'http://localhost:5174', keepFree: 0, syncSocket: socket });
sync.adminServer.listen(socket);
admin.server.listen(4401, '127.0.0.1');
admin.codeServer.listen(4404, '127.0.0.1');
sync.server.listen(4400, '127.0.0.1', async () => {
  if (existsSync(saved)) return console.log('Running with the data in testServer/');
  const call = async (method, path, body, token) => {
    const response = await fetch(`http://127.0.0.1:4400${path}`, { method, body, headers: token && { Authorization: `Bearer ${token}` } });
    if (!response.ok) throw new Error(`${path}: ${await response.text()}`);
    return response.json();
  };
  const put = (key, content, token) =>
    call('PUT', `/sync/files/${key}/${createHash('sha256').update(content).digest('hex')}-1-1`, content, token);
  const password = randomBytes(15).toString('base64url');
  await call('POST', '/sync/account', JSON.stringify({ name: 'admin', password, device: 'Test computer' }));
  const secret = await admin.setAdmin(await admin.checkAccount('admin', password));
  const userPassword = randomBytes(15).toString('base64url');
  const user = await call('POST', '/sync/account', JSON.stringify({ name: 'player', password: userPassword, device: 'Test computer' }));
  const pack = (name, minecraft, mods, summary) =>
    JSON.stringify({
      formatVersion: 1, game: 'minecraft', name, versionId: '1.0', summary, dependencies: { minecraft, 'fabric-loader': '0.17.2' },
      files: mods.map((mod) => ({ path: `mods/${mod}.jar`, fileSize: 1_200_000, downloads: [`https://cdn.modrinth.com/data/${mod}.jar`] })),
    });
  await put('settings', '{}', user.token);
  await put('packs/CozyFarm', pack('Cozy Farm', '1.21.8', ['sodium', 'farmers-delight', 'supplementaries']), user.token);
  await put('packs/SkyTest', pack('Sky Test', '1.20.1', ['lithium'], 'Not from Modrinth, add them yourself: example.jar'), user.token);
  await put('worlds/CozyFarm/New+World', randomBytes(3_000_000), user.token);
  const event = JSON.stringify({
    release: 'kobyte@0.1.0.0', tags: { 'os.name': 'Linux', 'os.version': '7.3', 'java.version': '17.0.17' },
    exception: { values: [{ module: 'java.lang', type: 'NullPointerException', value: 'Example at /home/somebody/file', stacktrace: { frames: [{ module: 'com.atlauncher.App', function: 'main', lineno: 12 }, { module: 'com.atlauncher.data.Example', function: 'load', lineno: 34 }] } }] },
  });
  await call('POST', '/crash/api/1/envelope/', `{}\n{"type":"event","length":${Buffer.byteLength(event)}}\n${event}\n`);
  writeFileSync(saved, JSON.stringify({ admin: { name: 'admin', password, secret }, user: { name: 'player', password: userPassword, recoveryKey: user.recoveryKey } }, null, 2), { mode: 0o600 });
  console.log('Made example data. The sign-in is in testServer/sign-in.json');
});
