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
packaging/windows-setup/build.sh, and build the Android app (app/README.md). Every file has to be there.
packaging/linux/repository/build.sh adds it for apt and dnf, before the upload.
Publish the AUR packages before too: links to AUR and Flathub are only added if the pages exist.`;

const root = join(import.meta.dirname, '..');
const folder = join(root, 'release');
/** Where visitors and launchers find the files. */
const online = 'https://kobyte.master3307.org/files/';
/** Outside the repository, so it can't be committed. */
const keyFile = join(homedir(), '.config/kobyte/release-key.pem');
const fail = (message) => {
  console.error(message);
  process.exit(1);
};
const publicKey = () => createPublicKey(createPrivateKey(readFileSync(keyFile)));
/** The line Constants.java needs, so that launchers trust this key. */
const constantsLine = () => `UPDATE_PUBLIC_KEY = "${publicKey().export({ type: 'spki', format: 'der' }).toString('base64')}"`;

/** Never replaces a key: launchers that people have only trust the old one. */
function makeKey() {
  if (existsSync(keyFile)) fail(`There is already a key in ${keyFile}. Launchers that are out there only trust that one.`);
  mkdirSync(join(keyFile, '..'), { recursive: true, mode: 0o700 });
  const { privateKey } = generateKeyPairSync('ec', { namedCurve: 'P-256' });
  writeFileSync(keyFile, privateKey.export({ type: 'pkcs8', format: 'pem' }), { mode: 0o600 });
  console.log(`Saved ${keyFile}. Put this into Constants.java:\n\n${constantsLine()}`);
}

/** Writes the signature next to the file, and checks it. */
function signFile(file) {
  const data = readFileSync(file);
  const signature = sign('sha256', data, readFileSync(keyFile));
  if (!verify('sha256', data, publicKey(), signature)) fail(`The signature of ${file} is wrong`);
  writeFileSync(`${file}.sig`, signature);
}

/** The list online is the real one: without it, older entries would vanish. */
async function onlineList(name) {
  const response = await fetch(online + name, { cache: 'no-store' });
  if (!response.ok && response.status !== 404) fail(`${online}${name} answered ${response.status}`);
  return response.ok ? response.json() : [];
}

/** The other places people can get it from, if it is there already. */
async function findStores() {
  const pages = {
    'linux-aur': 'https://aur.archlinux.org/packages/kobytelauncher',
    'linux-aur-bin': 'https://aur.archlinux.org/packages/kobytelauncher-bin',
    'linux-flathub': 'https://flathub.org/apps/io.github.master3307.KobyteLauncher',
  };
  const stores = [];
  for (const [format, url] of Object.entries(pages)) {
    if ((await fetch(url)).ok) stores.push({ format, url });
    else console.warn(`Left out ${format}: ${url} does not exist yet`);
  }
  return stores;
}

/** Adds this version to the lists, only if every file is there. Uploads nothing. */
async function add() {
  const version = readFileSync(join(root, 'src/main/resources/version'), 'utf8').trim();
  if (!/^\d+\.\d+\.\d+\.\d+$/.test(version)) fail(`${version} is not a release version. Remove ".Beta" and build again.`);
  if (!existsSync(keyFile)) fail('There is no signing key yet. Run "node scripts/release.mjs key" first.');
  if (!readFileSync(join(root, 'src/main/java/com/atlauncher/constants/Constants.java'), 'utf8').includes(constantsLine()))
    fail(`Constants.java has another key, so this release could not update itself. Expected:\n${constantsLine()}`);

  mkdirSync(folder, { recursive: true });
  const list = join(folder, 'versions.json');
  const versions = await onlineList('versions.json');
  if (versions.some((release) => release.version === version)) fail(`${version} is already released. Raise the version.`);

  const linux = join(root, 'packaging/linux/out');
  const rpm = existsSync(linux) && readdirSync(linux).find((name) => name.startsWith(`kobytelauncher-${version}-`) && name.endsWith('.rpm'));
  const sources = {
    'windows-setup': join(root, `packaging/windows-setup/Output/KobyteLauncher-setup-${version}.exe`),
    'windows-portable': join(root, `dist/KobyteLauncher-${version}.exe`),
    'macos-app': join(root, `dist/KobyteLauncher-${version}.zip`),
    'linux-deb': join(linux, `kobytelauncher-${version}.deb`),
    'linux-appimage': join(linux, `KobyteLauncher-${version}-x86_64.AppImage`),
    'linux-appimage-arm64': join(linux, `KobyteLauncher-${version}-aarch64.AppImage`),
    'linux-rpm': rpm ? join(linux, rpm) : join(linux, 'rpm'),
    jar: join(root, `dist/KobyteLauncher-${version}.jar`),
    'android-apk': join(root, `app/android/app/build/outputs/apk/release/app-release.apk`),
  };
  const missing = Object.entries(sources).filter(([, source]) => !existsSync(source));
  if (missing.length) fail(`Not built yet:\n${missing.map(([format, source]) => `  ${format}: ${source}`).join('\n')}`);
  const files = [];
  for (const [format, source] of Object.entries(sources)) {
    const name = format === 'android-apk' ? `KobyteLauncher-${version}.apk` : basename(source);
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

  const release = { version, date: new Date().toISOString().slice(0, 10), files, stores: await findStores() };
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
