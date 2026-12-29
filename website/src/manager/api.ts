// Everything the manager asks the server. How it is sent differs: #platform is web.ts on the website and
// app/phone/android.ts in the Android app. Times are in milliseconds, sizes in bytes.
import * as platform from '#platform';
import { hash as getHash, readSkins, type Skin, writeSkins } from './skins';

/** What a platform gets back, before anything is read from it. */
export type Answer = { status: number; text: string };
/** How the cube and the title of the home page look (src/homeGlow.ts). */
export type Surface = 'clean' | 'detailed';
export type Device = { id: string; name: string; added: number; seen: number; current: boolean };
/** A quota of null means that there is no limit. */
export type Account = { id: string; name: string | null; picture: string | null; twoStep: boolean; admin: boolean; paidUntil: number | null; quota: number | null; used: number; files: number; devices: Device[]; hiddenNotes: string[] | null; surface: Surface | null };
type File = { path: string; size: number; changed: number };

/** Something the launcher synced. On the server it is one or more files called "kind/names/hash-part-parts". */
export type Item = { key: string; kind: string; names: string[]; size: number; changed: number; paths: string[]; all: string[] };
/** What is shown of a synced pack list. `note` names mods that aren't from Modrinth. */
export type Pack = { name: string; minecraft: string; loader: string; note: string; mods: { name: string; page: string | null }[] };

/** `code` is the server's short name for the error. The texts for it are in text.ts. */
export class ApiError extends Error {
  code: string;
  constructor(code: string, message: string) {
    super(message);
    this.code = code;
  }
}

/** Sends a request and reads the JSON of the answer. */
export const call = <T>(method: string, path: string, body?: object) => read<T>(platform.call(method, path, body));

async function read<T>(request: Promise<Answer>): Promise<T> {
  let answer: Answer;
  try {
    answer = await request;
  } catch {
    throw new ApiError('offline', 'The server can not be reached');
  }
  let data;
  try {
    data = JSON.parse(answer.text);
  } catch {
    // nginx refuses visitors itself until sync is open
    throw new ApiError(answer.status === 403 ? 'closed' : 'server', `The server answered ${answer.status}`);
  }
  if (answer.status !== 200) throw new ApiError(data.error ?? 'server', data.message ?? '');
  return data;
}

/** Where a stored file is. Its path can have any character. */
const address = (path: string) => `/sync/files/${path.split('/').map(encodeURIComponent).join('/')}`;
const PART = /^(.+)\/([0-9a-f]{64})-(\d{1,5})-(\d{1,5})$/;

/** Puts the parts together. Of a version that is still being uploaded nothing is shown yet, only its space counts. */
export function toItems(files: File[]): Item[] {
  const keys = Map.groupBy(
    files.flatMap((file) => {
      const [, key, hash, part, parts] = PART.exec(file.path) ?? [];
      return key && hash ? [{ ...file, key, hash, part: Number(part), parts: Number(parts) }] : [];
    }),
    ({ key }) => key,
  );
  return [...keys].flatMap(([key, entries]) => {
    const complete = [...Map.groupBy(entries, ({ hash }) => hash).values()].filter((version) => version.length === version[0]!.parts);
    const changed = (version: typeof entries) => Math.max(...version.map((entry) => entry.changed));
    const newest = complete.toSorted((a, b) => changed(b) - changed(a))[0];
    const [kind = '', ...names] = key.split('/').map((name) => decodeURIComponent(name.replaceAll('+', ' ')));
    if (!newest) return [];
    return {
      key,
      kind,
      names,
      size: entries.reduce((sum, entry) => sum + entry.size, 0),
      changed: changed(newest),
      paths: newest.toSorted((a, b) => a.part - b.part).map(({ path }) => path),
      all: entries.map(({ path }) => path),
    };
  });
}

/** Reads a synced pack list, a modrinth.index.json. It comes from another computer, so anything can be missing. */
export function toPack(text: string): Pack {
  const data = JSON.parse(text);
  const { minecraft = '?', ...loaders } = data.dependencies ?? {};
  const [loader] = Object.entries(loaders);
  const loaderNames: Record<string, string> = { 'fabric-loader': 'Fabric', 'quilt-loader': 'Quilt', forge: 'Forge', neoforge: 'NeoForge' };
  return {
    name: String(data.name ?? '?'),
    minecraft: String(minecraft),
    loader: loader ? `${loaderNames[loader[0]] ?? loader[0]} ${loader[1]}` : '',
    note: String(data.summary ?? ''),
    mods: (Array.isArray(data.files) ? data.files : []).map((file: { path?: string; downloads?: string[] }) => {
      const id = /^https:\/\/cdn\.modrinth\.com\/data\/(\w+)\/versions\//.exec(file.downloads?.[0] ?? '')?.[1];
      return { name: String(file.path).split('/').pop()!, page: id ? `https://modrinth.com/mod/${id}` : null };
    }),
  };
}

export async function loadAccount() {
  const account = await call<Account>('GET', '/sync/account');
  rememberNotes(account.hiddenNotes);
  rememberSurface(account.surface);
  return account;
}
/**
 * Languages whose note about the translation is hidden (public/note.js), on all devices of the account. Without any choice
 * in the account yet, it takes over the ones of this browser.
 */
function rememberNotes(languages: string[] | null) {
  if (languages) dispatchEvent(new CustomEvent('hidden-notes', { detail: languages }));
  try {
    localStorage.setItem('signed-in', '1');
    const here = localStorage.getItem('hidden-notes');
    if (!languages && here) void saveNotes(here.split(' ')).catch(() => {});
  } catch {
    // Storage is blocked, so there is nothing to take over
  }
}
/** The same for the surface, which public/theme.js applies. */
function rememberSurface(surface: Surface | null) {
  if (surface) return void dispatchEvent(new CustomEvent('surface', { detail: surface }));
  try {
    const here = localStorage.getItem('surface');
    if (here === 'clean' || here === 'detailed') void saveSurface(here).catch(() => {});
  } catch {
    // as above
  }
}
export const saveSurface = (surface: Surface) => call('POST', '/sync/surface', { surface });
export const saveNotes = (languages: string[]) => call('POST', '/sync/hidden-notes', { languages });
export const loadItems = async () => toItems((await call<{ files: File[] }>('GET', '/sync/files')).files);
/** A pack list is small, so it is always in one part. */
export async function loadPack(item: Item) {
  const answer = await platform.call('GET', address(item.paths[0]!));
  if (answer.status !== 200) throw new ApiError('not-found', '');
  return toPack(answer.text);
}
/** The whole collection. Even thousands of skins fit into one part. */
export const loadSkins = async (path: string) => readSkins(await platform.load(address(path)));
/**
 * Changes the collection. It is loaded again first, so what another device changed meanwhile stays. The new version is
 * complete before the old one goes, like in the launcher (SyncRun.java).
 */
export async function changeSkins(change: (skins: Skin[]) => Skin[]) {
  const item = (await loadItems()).find(({ kind }) => kind === 'skins');
  const skins = change(item ? await loadSkins(item.paths[0]!) : []);
  if (!skins.length) return item && removeItem(item);
  const file = await writeSkins(skins);
  const path = `skins/${await getHash(file)}-1-1`;
  if (!item?.all.includes(path)) await read(platform.upload(address(path), file));
  for (const old of item?.all ?? []) if (old !== path) await call('DELETE', address(old));
}
/** Saves something made here under this name. */
export const saveFile = platform.save;
/** Also deletes older versions and uploads that were cut off. */
export async function removeItem(item: Item) {
  for (const path of item.all) await call('DELETE', address(path));
}
/** Saves a file under this name. */
export const downloadItem = (item: Item, name: string) => platform.download(item.paths.map(address), name);

/** The four ways to connect this device. Two of them make a new recovery key, which is shown only once. */
const ways = { signIn: 'sign-in', create: 'account', key: 'recover', code: 'link/use' };
export type Way = keyof typeof ways;
/** Connects this device. Returns the new recovery key, if there is one. */
export async function connect(way: Way, fields: object) {
  const answer = await call<{ token?: string; recoveryKey?: string }>('POST', `/sync/${ways[way]}`, { ...fields, device: platform.deviceName });
  await platform.connected(answer.token);
  return answer.recoveryKey;
}

/** The launcher opened this page and waits on this computer for an answer: #port=…&challenge=…&device=… */
export type LauncherRequest = { port: number; challenge: string; device: string };
/** Null if this isn't a request, or if something in it is wrong. */
export function readRequest(hash: string): LauncherRequest | null {
  const values = new URLSearchParams(hash.slice(1));
  const port = Number(values.get('port'));
  const challenge = values.get('challenge') ?? '';
  if (!Number.isInteger(port) || port < 1024 || port > 65_535 || !/^[0-9a-f]{64}$/.test(challenge)) return null;
  return { port, challenge, device: (values.get('device') ?? '').slice(0, 60) };
}
/** Where the browser goes next. The code is useless to anyone but the launcher that asked. */
export async function answerLauncher({ port, challenge }: LauncherRequest, allowed: boolean) {
  const launcher = `http://127.0.0.1:${port}/`;
  if (!allowed) return launcher;
  const { code } = await call<{ code: string }>('POST', '/sync/link/allow', { challenge });
  return `${launcher}?code=${code}`;
}

export const setName = (name: string) => call('POST', '/sync/name', { name });
export const setPassword = (password: string, newPassword: string) => call('POST', '/sync/password', { password, newPassword });
/** Makes the old recovery key useless and returns the new one, which is shown only once. */
export const renewKey = async (fields: object) => (await call<{ recoveryKey: string }>('POST', '/sync/recovery-key', fields)).recoveryKey;
/** Two-step sign-in. `key` is what the authenticator app makes the codes from, `totp` its first code. */
export const turnOnTwoStep = (fields: { key: string; password: string; totp: string }) => call('POST', '/sync/two-step', fields);
export const turnOffTwoStep = (totp: string) => call('POST', '/sync/two-step/off', { totp });
/** A new key for an authenticator app, in the letters they all use. */
export const newAppKey = () => Array.from(crypto.getRandomValues(new Uint8Array(32)), (byte) => 'ABCDEFGHIJKLMNOPQRSTUVWXYZ234567'[byte & 31]).join('');
/** What the QR code says. On a phone, the link opens the authenticator app. */
export const appAddress = (name: string, key: string) => `otpauth://totp/Kobyte:${name}?secret=${key}&issuer=Kobyte`;
/** `picture` changes with the picture, so the browser never shows an old one. */
export const loadPicture = (picture: string) => platform.picture(`/sync/picture?${picture}`);
/** Only the middle of the picture is sent, small and drawn anew, so the place a photo was taken at is not in it. */
export async function setPicture(file: Blob | null) {
  if (!file) return call('POST', '/sync/picture', {});
  const image = await createImageBitmap(file).catch(() => {
    throw new ApiError('bad-picture', '');
  });
  const canvas = document.createElement('canvas');
  canvas.width = canvas.height = 256;
  const side = Math.min(image.width, image.height);
  canvas.getContext('2d')!.drawImage(image, (image.width - side) / 2, (image.height - side) / 2, side, side, 0, 0, 256, 256);
  return call('POST', '/sync/picture', { picture: canvas.toDataURL('image/png').split(',')[1] });
}

export const renameDevice = (id: string, name: string) => call('PUT', `/sync/devices/${id}`, { name });
/** "this" is the device in use, which is signed out then. */
export async function removeDevice(id: string) {
  await call('DELETE', `/sync/devices/${id}`);
  if (id === 'this') await platform.disconnected();
}
/** Deletes the account at once. There is no backup. */
export async function deleteEverything() {
  await call('POST', '/sync/delete', { confirm: 'DELETE' });
  await platform.disconnected();
}
