// The manager's connection to the server in the Android app. website/src/manager/web.ts does the same for the website.
import { CapacitorHttp, registerPlugin } from '@capacitor/core';
import type { Answer } from '../../website/src/manager/api';

const server = import.meta.env.VITE_SERVER ?? 'https://kobyte.master3307.org';

/** VaultPlugin.java: keeps the key encrypted, and saves downloads where the person finds them. */
const vault = registerPlugin<{
  load(): Promise<{ token?: string; version: string }>;
  save(options: { token: string }): Promise<void>;
  clear(): Promise<void>;
  download(options: { urls: string[]; name: string }): Promise<void>;
}>('Vault');

let token: string | undefined;
let version = '';

/** Has to be done before anything is sent. */
export async function start() {
  ({ token, version } = await vault.load());
}

/** Sent by the app and not by the page, so the server does not have to allow other pages. */
export async function call(method: string, path: string, body?: object): Promise<Answer> {
  const { status, data } = await CapacitorHttp.request({
    url: server + path,
    method,
    headers: { ...(token && { Authorization: `Bearer ${token}` }), ...(body && { 'Content-Type': 'application/json' }) },
    ...(body && { data: body }),
    responseType: 'text',
    connectTimeout: 15_000,
    readTimeout: 30_000,
  });
  return { status, text: typeof data === 'string' ? data : JSON.stringify(data) };
}

/** The page itself has no key, so the app loads it. */
export async function picture(path: string) {
  const { data } = await CapacitorHttp.get({ url: server + path, headers: { Authorization: `Bearer ${token}` }, responseType: 'arraybuffer' });
  return `data:image/png;base64,${data}`;
}

/** The name in the list of connected devices. */
export const deviceName = 'Android app';

/** Saves the key of this phone for the next start. */
export async function connected(newToken?: string) {
  if (!newToken) return;
  token = newToken;
  await vault.save({ token });
}
export async function disconnected() {
  token = undefined;
  await vault.clear();
}

/** Saves a file, whose parts are at these addresses, into Downloads. */
export const download = (paths: string[], name: string) => vault.download({ urls: paths.map((path) => server + path), name });

/** "0.1.2.0" as numbers. */
const parts = (value: string) => value.split('.').map(Number);

/** The app is not in a store, so it looks for new versions itself. */
export async function findUpdate() {
  const { status, text } = await call('GET', '/files/latest.json');
  if (status !== 200) return false;
  const release = JSON.parse(text);
  const [mine, latest] = [parts(version), parts(release.version)];
  const different = latest.findIndex((part, i) => part !== mine[i]);
  const hasApp = release.files.some(({ format }: { format: string }) => format === 'android-apk');
  return hasApp && different >= 0 && latest[different]! > (mine[different] ?? 0);
}
