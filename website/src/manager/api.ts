import * as platform from '#platform';

export type Answer = { status: number; text: string };
export type Device = { id: string; name: string; added: number; seen: number; current: boolean };
export type Account = { id: string; name: string | null; picture: string | null; paidUntil: number | null; quota: number | null; used: number; files: number; devices: Device[] };
type File = { path: string; size: number; changed: number };

/** Something the launcher synced. On the server it is one or more files called "kind/names/hash-part-parts". */
export type Item = { key: string; kind: string; names: string[]; size: number; changed: number; paths: string[]; all: string[] };
export type Pack = { name: string; minecraft: string; loader: string; note: string; mods: { name: string; page: string | null }[] };

export class ApiError extends Error {
  code: string;
  constructor(code: string, message: string) {
    super(message);
    this.code = code;
  }
}

export async function call<T>(method: string, path: string, body?: object): Promise<T> {
  let answer: Answer;
  try {
    answer = await platform.call(method, path, body);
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

export const loadAccount = () => call<Account>('GET', '/sync/account');
export const loadItems = async () => toItems((await call<{ files: File[] }>('GET', '/sync/files')).files);
export async function loadPack(item: Item) {
  const answer = await platform.call('GET', address(item.paths[0]!));
  if (answer.status !== 200) throw new ApiError('not-found', '');
  return toPack(answer.text);
}
export async function removeItem(item: Item) {
  for (const path of item.all) await call('DELETE', address(path));
}
export const downloadItem = (item: Item, name: string) => platform.download(item.paths.map(address), name);

/** The four ways to connect this device. Two of them make a new recovery key, which is shown only once. */
const ways = { signIn: 'sign-in', create: 'account', key: 'recover', code: 'link/use' };
export type Way = keyof typeof ways;
export async function connect(way: Way, fields: object) {
  const answer = await call<{ token?: string; recoveryKey?: string }>('POST', `/sync/${ways[way]}`, { ...fields, device: platform.deviceName });
  await platform.connected(answer.token);
  return answer.recoveryKey;
}

/** The launcher opened this page and waits on this computer for an answer: #port=…&challenge=…&device=… */
export type LauncherRequest = { port: number; challenge: string; device: string };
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

export async function removeDevice(id: string) {
  await call('DELETE', `/sync/devices/${id}`);
  if (id === 'this') await platform.disconnected();
}
export async function deleteEverything() {
  await call('POST', '/sync/delete', { confirm: 'DELETE' });
  await platform.disconnected();
}
