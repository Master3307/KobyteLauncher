// Puts the newest website online. GitHub builds it after the checks passed, saves the finished pages in the branch "site"
// (.github/workflows/website.yml) and calls this. Runs as its own user, away from everything people store.
// The call only means "go and look": what goes online is always what is in that branch now, so a forged or repeated call
// can't bring anything else. The servers and the dashboard are in the branch "servers". This may not replace them, so it only
// writes the call down, and deploy/kobyte-update does it.
import { execFile } from 'node:child_process';
import { createHmac, timingSafeEqual } from 'node:crypto';
import { existsSync, mkdirSync, readdirSync, readFileSync, readlinkSync, renameSync, rmSync, symlinkSync, writeFileSync } from 'node:fs';
import { createServer } from 'node:http';
import { join } from 'node:path';
import { Readable } from 'node:stream';
import { pipeline } from 'node:stream/promises';
import { setTimeout as sleep } from 'node:timers/promises';
import { promisify } from 'node:util';
import { createLimits, listener, readBytes, Refused } from './shared.mjs';

const repo = 'Master3307/KobyteLauncher';
const isCommit = /^[0-9a-f]{40}$/;

const exec = promisify(execFile);

/** Loads something from GitHub, or throws. */
async function open(url, headers) {
  const response = await fetch(url, { headers: { 'User-Agent': 'kobyte-server', ...headers }, signal: AbortSignal.timeout(120_000) });
  if (!response.ok) throw new Error(`${url} answered ${response.status}`);
  return response;
}
/** Where the website comes from. The tests use their own instead. `wait` is in milliseconds. */
const github = {
  newest: async () => (await open(`https://api.github.com/repos/${repo}/commits/site`, { Accept: 'application/vnd.github.sha' })).text(),
  fetchSite: async (commit) => Readable.fromWeb((await open(`https://codeload.github.com/${repo}/tar.gz/${commit}`)).body),
  wait: 10_000,
};

/** `folder` has one folder for each version of the website, and "current", a link to the one that is online. */
export function createHook(folder, secret, { newest, fetchSite, wait } = github) {
  if (secret.length < 32) throw new Error('The secret of the hook is missing or too short');
  const current = join(folder, 'current');
  const { limit } = createLimits();

  /** Downloads a version, checks it and then puts it online. The one before is deleted. */
  async function publish(commit) {
    const site = await fetchSite(commit);
    const pages = join(folder, commit);
    rmSync(pages, { recursive: true, force: true });
    mkdirSync(pages);
    try {
      // unpacked while it arrives: the whole website doesn't fit into this service's memory
      const tar = exec('tar', ['-xz', '--strip-components=1', '--no-same-owner', '--no-same-permissions', '-C', pages]);
      const failed = (await Promise.allSettled([pipeline(site, tar.child.stdin), tar])).find(({ reason }) => reason);
      if (failed) throw failed.reason;
      // a link could show visitors other files of the server
      const entries = readdirSync(pages, { recursive: true, withFileTypes: true });
      if (!entries.every((entry) => entry.isFile() || entry.isDirectory())) throw new Error('The website contains something other than files');
      if (!existsSync(join(pages, 'index.html'))) throw new Error('The website has no start page');
    } catch (error) {
      rmSync(pages, { recursive: true, force: true });
      throw error;
    }
    // A link is replaced in one step, so there is always a complete website.
    rmSync(`${current}.new`, { force: true });
    symlinkSync(commit, `${current}.new`);
    renameSync(`${current}.new`, current);
    for (const old of readdirSync(folder)) if (isCommit.test(old) && old !== commit) rmSync(join(folder, old), { recursive: true, force: true });
    console.log(`Online: ${commit}`);
  }

  let wanted;
  let running;
  /** Goes on until the newest version is online, also if another call came in meanwhile. */
  async function look() {
    let seen;
    do {
      seen = wanted;
      let commit = await newest();
      // GitHub's answer can be a moment behind its call
      for (let tries = 0; seen && commit !== seen && tries < 6; tries++) {
        await sleep(wait);
        commit = await newest();
      }
      if (!isCommit.test(commit)) throw new Error('GitHub did not name a version');
      if (!existsSync(current) || readlinkSync(current) !== commit) await publish(commit);
    } while (wanted !== seen);
    wanted = undefined;
  }
  /** Only one at a time. A call that comes in meanwhile is looked at afterwards. If it fails, the old website stays. */
  function update(commit) {
    wanted = commit ?? wanted;
    running ??= look()
      .catch((error) => console.error(`Not updated: ${error.message}`))
      .finally(() => (running = undefined));
    return running;
  }

  /** The only address of this server. GitHub signs its calls with the secret we share. */
  async function answer(request) {
    if (request.method !== 'POST' || request.url !== '/hook') throw new Refused(404, 'not-found', 'There is nothing here');
    limit(request, 'hook', 60, 10);
    const body = await readBytes(request, 1_000_000);
    const right = Buffer.from(`sha256=${createHmac('sha256', secret).update(body).digest('hex')}`);
    const given = Buffer.from(String(request.headers['x-hub-signature-256'] ?? ''));
    if (given.length !== right.length || !timingSafeEqual(given, right)) throw new Refused(403, 'wrong-signature', 'This does not come from GitHub');
    const { ref, after } = JSON.parse(body.toString());
    if (!isCommit.test(after)) return { updating: false };
    if (ref === 'refs/heads/site') update(after);
    else if (ref === 'refs/heads/servers') writeFileSync(join(folder, 'servers'), after);
    else return { updating: false };
    return { updating: true };
  }

  return { server: createServer(listener(answer)), update };
}

if (import.meta.main) {
  const { STATE_DIRECTORY, CREDENTIALS_DIRECTORY } = process.env;
  const hook = createHook(STATE_DIRECTORY, readFileSync(join(CREDENTIALS_DIRECTORY, 'hook-secret'), 'utf8').trim());
  hook.server.listen(4403, '127.0.0.1');
  hook.update();
  // GitHub calls only once, so this also finds what it missed while the server was off.
  setInterval(() => hook.update(), 3_600_000);
}
