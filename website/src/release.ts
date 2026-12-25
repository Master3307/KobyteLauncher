/** Every way to get the launcher, in the order the download page shows them. */
export const systems = [
  { id: 'windows', formats: ['windows-setup', 'windows-portable'] },
  { id: 'macos', formats: ['macos-app'] },
  { id: 'linux', formats: ['linux-deb', 'linux-rpm', 'linux-aur', 'linux-aur-bin', 'linux-flathub'] },
  { id: 'other', formats: ['jar'] },
  { id: 'android', formats: ['android-apk'] },
] as const;

export type Format = (typeof systems)[number]['formats'][number];

/** These are pages of other services, not files on this server. */
const storePages: Partial<Record<Format, RegExp>> = {
  'linux-aur': /^https:\/\/aur\.archlinux\.org\/packages\/[\w.-]+$/,
  'linux-aur-bin': /^https:\/\/aur\.archlinux\.org\/packages\/[\w.-]+$/,
  'linux-flathub': /^https:\/\/flathub\.org\/apps\/[\w.-]+$/,
};
const fileFormats: string[] = systems.flatMap(({ formats }) => formats.filter((format) => !(format in storePages)));

/** A release as scripts/release.mjs writes it. */
export type Release = {
  version: string;
  date: string;
  files: { format: Format; url: string; signatureUrl: string; size: number; sha256: string }[];
  stores: { format: Format; url: string }[];
};

/** Only files on our own server. */
const isDownloadPath = (value: unknown) => typeof value === 'string' && /^\/files\/[\w.-]+$/.test(value);

/** Checks /files/latest.json, so a broken file never turns into a broken download link. */
export function parseRelease(data: unknown): Release {
  const release = data as Release;
  const valid =
    /^\d+(\.\d+)+$/.test(release?.version) &&
    /^\d{4}-\d{2}-\d{2}$/.test(release.date) &&
    !Number.isNaN(Date.parse(release.date)) &&
    Array.isArray(release.files) &&
    release.files.length > 0 &&
    release.files.every(
      (file) =>
        fileFormats.includes(file?.format) &&
        isDownloadPath(file.url) &&
        isDownloadPath(file.signatureUrl) &&
        Number.isInteger(file.size) &&
        file.size > 0 &&
        /^[\da-f]{64}$/i.test(file.sha256),
    ) &&
    Array.isArray(release.stores) &&
    release.stores.every((store) => storePages[store?.format]?.test(store.url)) &&
    new Set([...release.files, ...release.stores].map(({ format }) => format)).size ===
      release.files.length + release.stores.length;
  if (!valid) throw new Error('latest.json is not valid');
  return release;
}

/** /files/versions.json: every release, the newest first. */
export function parseReleases(data: unknown): Release[] {
  if (!Array.isArray(data)) throw new Error('versions.json is not valid');
  return data.map(parseRelease);
}
