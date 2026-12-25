#!/usr/bin/env node
// Signs the built files and adds them to the release folder that the download page and the launcher's updater read.
import { createHash, createPrivateKey, createPublicKey, generateKeyPairSync, sign, verify } from 'node:crypto';
import { copyFileSync, existsSync, mkdirSync, readdirSync, readFileSync, writeFileSync } from 'node:fs';
import { homedir } from 'node:os';
import { basename, join } from 'node:path';

const help = `Usage:
  node scripts/release.mjs key              Makes the signing key, once. Keep a copy somewhere safe and never share it.
  node scripts/release.mjs add              Adds the version in src/main/resources/version to release/.
                                            Then server/deploy/deploy.sh files uploads it.

Before "add": remove ".Beta" from the version, then run ./gradlew build, packaging/linux/build.sh and
packaging/windows-setup/build.sh. The jar and the exe are required, the other files are added when they are there.`;

const root = join(import.meta.dirname, '..');
const folder = join(root, 'release');
const onlineList = 'https://kobyte.master3307.org/files/versions.json';
const keyFile = join(homedir(), '.config/kobyte/release-key.pem');
const fail = (message) => {
  console.error(message);
  process.exit(1);
};
const publicKey = () => createPublicKey(createPrivateKey(readFileSync(keyFile)));
const constantsLine = () => `UPDATE_PUBLIC_KEY = "${publicKey().export({ type: 'spki', format: 'der' }).toString('base64')}"`;

function makeKey() {
  if (existsSync(keyFile)) fail(`There is already a key in ${keyFile}. Launchers that are out there only trust that one.`);
  mkdirSync(join(keyFile, '..'), { recursive: true, mode: 0o700 });
  const { privateKey } = generateKeyPairSync('ec', { namedCurve: 'P-256' });
  writeFileSync(keyFile, privateKey.export({ type: 'pkcs8', format: 'pem' }), { mode: 0o600 });
  console.log(`Saved ${keyFile}. Put this into Constants.java:\n\n${constantsLine()}`);
}

function signFile(file) {
  const data = readFileSync(file);
  const signature = sign('sha256', data, readFileSync(keyFile));
  if (!verify('sha256', data, publicKey(), signature)) fail(`The signature of ${file} is wrong`);
  writeFileSync(`${file}.sig`, signature);
}

async function add() {
  const version = readFileSync(join(root, 'src/main/resources/version'), 'utf8').trim();
  if (!/^\d+\.\d+\.\d+\.\d+$/.test(version)) fail(`${version} is not a release version. Remove ".Beta" and build again.`);
  if (!existsSync(keyFile)) fail('There is no signing key yet. Run "node scripts/release.mjs key" first.');
  if (!readFileSync(join(root, 'src/main/java/com/atlauncher/constants/Constants.java'), 'utf8').includes(constantsLine()))
    fail(`Constants.java has another key, so this release could not update itself. Expected:\n${constantsLine()}`);

  mkdirSync(folder, { recursive: true });
  const list = join(folder, 'versions.json');
  // The list online is the real one: without it, older versions would vanish from the website.
  const response = await fetch(onlineList, { cache: 'no-store' });
  if (!response.ok && response.status !== 404) fail(`${onlineList} answered ${response.status}`);
  const versions = response.ok ? await response.json() : [];
  if (versions.some((release) => release.version === version)) fail(`${version} is already released. Raise the version.`);

  const linux = join(root, 'packaging/linux/out');
  const rpm = existsSync(linux) && readdirSync(linux).find((name) => name.startsWith(`kobytelauncher-${version}-`) && name.endsWith('.rpm'));
  const sources = {
    'windows-setup': join(root, `packaging/windows-setup/Output/KobyteLauncher-setup-${version}.exe`),
    'windows-portable': join(root, `dist/KobyteLauncher-${version}.exe`),
    'macos-app': join(root, `dist/KobyteLauncher-${version}.zip`),
    'linux-deb': join(linux, `kobytelauncher-${version}.deb`),
    'linux-rpm': rpm ? join(linux, rpm) : join(linux, 'rpm'),
    jar: join(root, `dist/KobyteLauncher-${version}.jar`),
  };
  const files = [];
  for (const [format, source] of Object.entries(sources)) {
    if (!existsSync(source)) {
      if (format === 'jar' || format === 'windows-portable') fail(`${source} is missing. Run ./gradlew build.`);
      console.warn(`Left out ${format}: it is not built`);
      continue;
    }
    const name = basename(source);
    copyFileSync(source, join(folder, name));
    signFile(join(folder, name));
    const data = readFileSync(source);
    files.push({
      format,
      url: `/files/${name}`,
      signatureUrl: `/files/${name}.sig`,
      size: data.length,
      sha256: createHash('sha256').update(data).digest('hex'),
    });
  }

  const release = { version, date: new Date().toISOString().slice(0, 10), files, stores: [] };
  writeFileSync(list, JSON.stringify([release, ...versions], null, 2));
  writeFileSync(join(folder, 'latest.json'), JSON.stringify(release, null, 2));
  signFile(join(folder, 'latest.json'));
  writeFileSync(join(folder, 'kobyte-release.pem'), publicKey().export({ type: 'spki', format: 'pem' }));
  console.log(`Added ${version} with ${files.length} files to ${folder}`);
}

const [command] = process.argv.slice(2);
if (command === 'key') makeKey();
else if (command === 'add') await add();
else console.log(help);
