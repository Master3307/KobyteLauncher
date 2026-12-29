// Saves the list of releases on GitHub for the download page, so visitors only connect to GitHub when they download.
// Runs before the build. If GitHub can't be reached, the saved list stays as it is.
import { writeFile } from 'node:fs/promises';

const api = 'https://api.github.com/repos/Master3307/KobyteLauncher/releases?per_page=20';

/** Which way to get the launcher a file is, by its name. The workflow "Application" makes them. */
const formats = [
  ['windows-setup', /-setup-[\d.]+\.exe$/],
  ['windows-portable', /\.exe$/],
  ['macos-app', /\.zip$/],
  ['linux-appimage', /-x86_64\.AppImage$/],
  ['linux-appimage-arm64', /-aarch64\.AppImage$/],
  ['linux-deb', /\.deb$/],
  ['linux-rpm', /\.rpm$/],
  ['jar', /\.jar$/],
  ['android-apk', /\.apk$/],
];

try {
  const response = await fetch(api, {
    // without a token, GitHub only answers 60 times an hour, and its build computers share that
    headers: process.env.GITHUB_TOKEN ? { Authorization: `Bearer ${process.env.GITHUB_TOKEN}` } : {},
    signal: AbortSignal.timeout(10_000),
  });
  if (!response.ok) throw new Error(`${api} answered ${response.status}`);
  const releases = (await response.json())
    .filter((release) => !release.draft && release.assets.length)
    .map((release) => ({
      version: release.tag_name.replace(/^v/, ''),
      date: release.published_at.slice(0, 10),
      files: release.assets
        .flatMap(({ name, size, digest, browser_download_url: url }) => {
          const format = formats.find(([, pattern]) => pattern.test(name))?.[0];
          return format && digest ? [{ format, url, size, sha256: digest.replace('sha256:', '') }] : [];
        })
        .toSorted((a, b) => formats.findIndex(([id]) => id === a.format) - formats.findIndex(([id]) => id === b.format)),
      stores: [],
    }));
  if (!releases.length) throw new Error('there is no release');
  await writeFile('src/releases.json', `${JSON.stringify(releases, null, 2)}\n`);
} catch (error) {
  console.warn(`List of releases not updated: ${error.message}`);
}
