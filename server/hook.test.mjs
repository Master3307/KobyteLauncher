import assert from 'node:assert/strict';
import { execFileSync } from 'node:child_process';
import { createHmac } from 'node:crypto';
import { mkdirSync, mkdtempSync, readdirSync, readFileSync, symlinkSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { Readable } from 'node:stream';
import { test } from 'node:test';
import { createHook } from './hook.mjs';

const secret = 'only for this test, but long enough';
const [one, two] = ['1'.repeat(40), '2'.repeat(40)];

/** Like GitHub packs a branch: everything is in one folder. */
function pack(files, link) {
  const folder = mkdtempSync(join(tmpdir(), 'kobyte-site-'));
  mkdirSync(join(folder, 'site/de'), { recursive: true });
  for (const [name, text] of Object.entries(files)) writeFileSync(join(folder, 'site', name), text);
  if (link) symlinkSync(link, join(folder, 'site/secret.html'));
  return execFileSync('tar', ['-cz', '-C', folder, 'site']);
}

async function start() {
  const folder = mkdtempSync(join(tmpdir(), 'kobyte-hook-'));
  const github = {
    commit: one,
    fetched: [],
    sites: { [one]: pack({ 'index.html': 'one', 'de/index.html': 'eins' }), [two]: pack({ 'index.html': 'two' }) },
    wait: 1,
    newest: async () => github.commit,
    fetchSite: async (commit) => (github.fetched.push(commit), Buffer.isBuffer(github.sites[commit]) ? Readable.from([github.sites[commit]]) : Readable.from(github.sites[commit])),
  };
  const { server, update } = createHook(folder, secret, github);
  await new Promise((done) => server.listen(0, '127.0.0.1', done));
  const call = async (content, key = secret) => {
    const body = JSON.stringify(content);
    const headers = { 'X-Hub-Signature-256': `sha256=${createHmac('sha256', key).update(body).digest('hex')}` };
    const response = await fetch(`http://127.0.0.1:${server.address().port}/hook`, { method: 'POST', body, headers });
    return { status: response.status, ...(await response.json()) };
  };
  return { folder, github, update, call, close: () => server.close(), page: (name = 'index.html') => readFileSync(join(folder, 'current', name), 'utf8') };
}

test('only a signed call about the finished website starts an update', async () => {
  const s = await start();
  assert.equal((await s.call({ ref: 'refs/heads/site', after: one }, 'someone else guessed this secret!')).status, 403);
  assert.equal((await s.call({ ref: 'refs/heads/master', after: one })).updating, false);
  assert.equal((await s.call({ zen: 'the test call of GitHub' })).updating, false);
  assert.deepEqual(s.github.fetched, []);
  assert.equal((await s.call({ ref: 'refs/heads/site', after: one })).updating, true);
  await s.update();
  assert.equal(s.page('de/index.html'), 'eins');
  assert.throws(() => createHook(s.folder, ''));
  // kobyte-update waits for this file
  assert.equal((await s.call({ ref: 'refs/heads/servers', after: two })).updating, true);
  assert.equal(readFileSync(join(s.folder, 'servers'), 'utf8'), two);
  s.close();
});

test('it waits until GitHub names the new version, and a repeated old call changes nothing', async () => {
  const s = await start();
  await s.update();
  setTimeout(() => (s.github.commit = two), 3);
  await s.update(two);
  assert.equal(s.page(), 'two');
  await s.update(one);
  assert.equal(s.page(), 'two');
  assert.deepEqual(s.github.fetched, [one, two]);
  assert.deepEqual(readdirSync(s.folder).sort(), [two, 'current']);
  s.close();
});

test('a call during an update is not lost', async () => {
  const s = await start();
  const first = s.update(one);
  s.github.commit = two;
  s.update(two);
  await first;
  assert.equal(s.page(), 'two');
  s.close();
});

test('something broken or with links changes nothing', async () => {
  const s = await start();
  await s.update();
  s.github.commit = two;
  const cutOff = async function* () {
    yield pack({ 'index.html': 'two' }).subarray(0, 60);
    throw new Error('the connection broke');
  };
  for (const site of [Buffer.from('not a website'), cutOff(), pack({ 'other.html': 'two' }), pack({ 'index.html': 'two' }, '/etc/passwd')]) {
    s.github.sites[two] = site;
    await s.update();
    assert.equal(s.page(), 'one');
    assert.deepEqual(readdirSync(s.folder).sort(), [one, 'current']);
  }
  s.close();
});
