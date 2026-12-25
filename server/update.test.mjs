import assert from 'node:assert/strict';
import { execFileSync, spawnSync } from 'node:child_process';
import { chmodSync, existsSync, mkdirSync, mkdtempSync, readdirSync, readFileSync, symlinkSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join, resolve } from 'node:path';
import { test } from 'node:test';

const [one, two, three] = ['1', '2', '3'].map((number) => number.repeat(40));

/** Runs the real script with a made-up GitHub and systemctl. The servers answer, unless sync.mjs says "broken". */
function container() {
  const folder = mkdtempSync(join(tmpdir(), 'kobyte-update-'));
  const at = (...path) => join(folder, ...path);
  mkdirSync(at('bin'));
  const program = (name, text) => (writeFileSync(at('bin', name), `#!/bin/bash\n${text}\n`), chmodSync(at('bin', name), 0o755));
  program('systemctl', `echo "$@" >> ${at('restarts')}`);
  program('sleep', `[ ! -e ${at('later')} ] || mv ${at('later')} ${at('newest')}`);
  program('curl', `case "\${@: -1}" in
    https://api.github.com/*) cat ${at('newest')} ;;
    https://codeload.github.com/*) cat "${at()}/$(basename "\${@: -1}").tar.gz" ;;
    *4400*) grep -q broken ${at('live')}/sync.mjs && printf 000 || printf 200 ;;
    *4401*) printf 401 ;;
    *4403*) printf 403 ;;
  esac`);
  return {
    at,
    release(commit, sync, dashboard = 'dashboard', link) {
      mkdirSync(at(commit, 'pack/admin'), { recursive: true });
      const files = { 'sync.mjs': sync, 'admin.mjs': '', 'hook.mjs': '', 'admin/index.html': dashboard };
      for (const [name, text] of Object.entries(files)) writeFileSync(at(commit, 'pack', name), text);
      if (link) symlinkSync(link, at(commit, 'pack/admin/secret'));
      execFileSync('tar', ['-czf', at(`${commit}.tar.gz`), '-C', at(commit), 'pack']);
      writeFileSync(at('newest'), commit);
    },
    update() {
      const env = { ...process.env, PATH: `${at('bin')}:${process.env.PATH}`, VERSIONS: at('versions'), LINK: at('live'), CALL: at('call') };
      return spawnSync('bash', [resolve(import.meta.dirname, 'deploy/kobyte-update')], { env, encoding: 'utf8' });
    },
    live: (name = 'sync.mjs') => readFileSync(at('live', name), 'utf8'),
    restarts: () => (existsSync(at('restarts')) ? readFileSync(at('restarts'), 'utf8').trim().split('\n').length : 0),
  };
}

test('it brings the newest version, and restarts the servers only when they changed', () => {
  const c = container();
  c.release(one, 'first');
  assert.equal(c.update().status, 0);
  assert.deepEqual([c.live(), c.restarts()], ['first', 1]);
  c.release(two, 'first', 'new dashboard');
  assert.equal(c.update().status, 0);
  assert.deepEqual([c.live('admin/index.html'), c.restarts()], ['new dashboard', 1]);
  c.release(three, 'second');
  c.update();
  assert.deepEqual([c.live(), c.restarts()], ['second', 2]);
  c.update();
  assert.equal(c.restarts(), 2);
  assert.deepEqual(readdirSync(c.at('versions')), [three]);
});

test('if the new version does not answer, the old one comes back and it is not tried again', () => {
  const c = container();
  c.release(one, 'first');
  c.update();
  c.release(two, 'broken');
  const result = c.update();
  assert.equal(result.status, 1);
  assert.match(result.stdout, /The old version is back/);
  assert.deepEqual([c.live(), c.restarts()], ['first', 3]);
  assert.equal(c.update().status, 0);
  assert.deepEqual([c.live(), c.restarts()], ['first', 3]);
  c.release(three, 'repaired');
  assert.equal(c.update().status, 0);
  assert.equal(c.live(), 'repaired');
});

test('something incomplete or with links changes nothing', () => {
  const c = container();
  c.release(one, 'first');
  c.update();
  c.release(two, 'second', 'dashboard', '/etc/passwd');
  assert.equal(c.update().status, 1);
  writeFileSync(c.at(`${two}.tar.gz`), 'half a file');
  assert.notEqual(c.update().status, 0);
  writeFileSync(c.at('newest'), '../../etc');
  assert.equal(c.update().status, 1);
  assert.deepEqual([c.live(), c.restarts()], ['first', 1]);
});

test('it waits until GitHub names the version it called about', () => {
  const c = container();
  c.release(two, 'second');
  c.release(one, 'first');
  writeFileSync(c.at('call'), two);
  writeFileSync(c.at('later'), two);
  assert.equal(c.update().status, 0);
  assert.equal(c.live(), 'second');
});
