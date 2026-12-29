#!/usr/bin/env node
// Writes the files that Homebrew, Scoop and winget need to install the newest version from GitHub Releases.
//   node make.mjs FOLDER          Casks/ and bucket/, for the repository homebrew-kobyte. What else is in it is in repository/,
//                                and its workflow there runs this every day.
//   node make.mjs FOLDER winget   the three files for a pull request to microsoft/winget-pkgs
import { mkdirSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';

const repo = 'https://github.com/Master3307/KobyteLauncher';
const website = 'https://kobyte.master3307.org/';
const description = 'Sets up Minecraft modpacks and keeps each one separate';

const [folder, kind] = process.argv.slice(2);
if (!folder) throw new Error('Usage: node make.mjs FOLDER [winget]');

const response = await fetch(`${repo.replace('github.com', 'api.github.com/repos')}/releases?per_page=1`, {
  // without a token, GitHub only answers 60 times an hour, and its build computers share that
  headers: process.env.GITHUB_TOKEN ? { Authorization: `Bearer ${process.env.GITHUB_TOKEN}` } : {},
  signal: AbortSignal.timeout(20_000),
});
if (!response.ok) throw new Error(`GitHub answered ${response.status}`);
const [release] = await response.json();
const version = release.tag_name.replace(/^v/, '');
if (!/^\d+(\.\d+){3}$/.test(version)) throw new Error(`${release.tag_name} is not a version`);

/** The checksum that GitHub made of a file. These files run on other people's computers, so there has to be one. */
function sha256(name) {
  const digest = release.assets.find((asset) => asset.name === name)?.digest;
  if (!/^sha256:[\da-f]{64}$/.test(digest)) throw new Error(`${release.tag_name} has no ${name} with a checksum`);
  return digest.slice(7);
}
const url = (name, tag = version) => `${repo}/releases/download/v${tag}/${name}`;

function write(name, text) {
  mkdirSync(join(folder, name, '..'), { recursive: true });
  writeFileSync(join(folder, name), text);
}

function homebrew() {
  write(
    'Casks/kobytelauncher.rb',
    `cask "kobytelauncher" do
  version "${version}"
  sha256 "${sha256(`KobyteLauncher-${version}.zip`)}"

  url "${url('KobyteLauncher-#{version}.zip', '#{version}')}",
      verified: "github.com/Master3307/KobyteLauncher/"
  name "Kobyte Launcher"
  desc "${description}"
  homepage "${website}"

  depends_on cask: "temurin@17"

  app "KobyteLauncher.app"

  # Not ~/Library/Application Support/.kobytelauncher: the worlds are in there
  zap trash: "~/Library/Saved Application State/io.github.master3307.KobyteLauncher.savedState"

  caveats <<~EOS
    The app is not signed by Apple, so macOS blocks it the first time. Open it once, then go to
    System Settings, Privacy & Security, and choose "Open Anyway".
  EOS
end
`,
  );
}

function scoop() {
  const name = `KobyteLauncher-${version}.exe`;
  // everything the launcher saves next to its exe, or an update of the package would lose it
  const persist = ['assets', 'backups', 'configs', 'downloads', 'instances', 'jre', 'libraries', 'loaders', 'runtimes', 'servers', 'skins'];
  const manifest = {
    version,
    description,
    homepage: website,
    license: 'GPL-3.0-or-later',
    suggest: { JRE: 'java/temurin17-jre' },
    url: `${url(name)}#/KobyteLauncher.exe`,
    hash: sha256(name),
    // Scoop updates it, so the launcher only says that there is a new version. No "bin": it saves everything in the folder it is started from
    shortcuts: [['KobyteLauncher.exe', 'Kobyte Launcher', '--no-launcher-update']],
    persist,
  };
  write('bucket/kobytelauncher.json', `${JSON.stringify(manifest, null, 4)}\n`);
}

function winget() {
  const id = 'Master3307.KobyteLauncher';
  const file = (type, name, lines) =>
    write(
      `${id}${name}.yaml`,
      `# yaml-language-server: $schema=https://aka.ms/winget-manifest.${type}.1.10.0.schema.json

PackageIdentifier: ${id}
PackageVersion: ${version}
${lines}
ManifestType: ${type}
ManifestVersion: 1.10.0
`,
    );
  const setup = `KobyteLauncher-setup-${version}.exe`;
  file('version', '', 'DefaultLocale: en-US');
  file(
    'installer',
    '.installer',
    `InstallerType: inno
Scope: user
UpgradeBehavior: install
ProductCode: '{7D2F06AB-1BFF-4348-AEE3-E7027CB84491}_is1'
ReleaseDate: ${release.published_at.slice(0, 10)}
Installers:
- Architecture: x64
  InstallerUrl: ${url(setup)}
  InstallerSha256: ${sha256(setup).toUpperCase()}`,
  );
  file(
    'defaultLocale',
    '.locale.en-US',
    `PackageLocale: en-US
Publisher: Korbinian Hirmer
PublisherUrl: https://github.com/Master3307
PublisherSupportUrl: ${repo}/issues
PrivacyUrl: ${website}privacy
PackageName: Kobyte Launcher
PackageUrl: ${website}
License: GPL-3.0-or-later
LicenseUrl: ${repo}/blob/master/LICENSE
ShortDescription: ${description}
Description: A modified fork of ATLauncher, which does not endorse or support it. Not an official Minecraft product, and not approved by or associated with Mojang or Microsoft.
Moniker: kobytelauncher
Tags:
- launcher
- minecraft
- minecraft-launcher
- modpacks
ReleaseNotesUrl: ${repo}/releases/tag/v${version}`,
  );
}

if (kind === 'winget') winget();
else {
  homebrew();
  scoop();
}
console.log(`Wrote ${version} to ${folder}`);
