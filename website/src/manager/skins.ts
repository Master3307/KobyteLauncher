// The file with the synced skins, which is also the one for sharing them: a zip with the pictures and skins.json.
// The launcher reads and writes the same (SkinFile.java).
import { crc32, inflate, type Picture, readSkinPng } from './png';
import { isSlim } from './skinPainting';

type Bytes = Uint8Array<ArrayBuffer>;
/** What can be left out when sharing. */
export const details = ['name', 'author', 'tags', 'notes', 'source', 'added'] as const;
export type Detail = (typeof details)[number];
export type Skin = {
  /** From its pixels, so the same skin is found again, and can't be there twice. */
  id: string;
  name: string;
  /** Arms that are three instead of four pixels wide. */
  slim: boolean;
  author?: string;
  notes?: string;
  tags: string[];
  /** The link it came from. */
  source?: string;
  /** The day it came into the library, like 2026-12-25. */
  added?: string;
  /** The PNG as it was added, because some mods hide more in it than Minecraft uses. */
  file: Bytes;
  /** Null if this kind of PNG can't be shown here. The launcher may know it. */
  image: Picture | null;
};

const INDEX = 'skins.json';
/** More than anyone has, but few enough to not fill the memory. The same number as in the launcher. */
const MAX_SKINS = 2000;
const MAX_FILE = 8_000_000;

export const hash = async (data: Bytes) =>
  [...new Uint8Array(await crypto.subtle.digest('SHA-256', data))].map((byte) => byte.toString(16).padStart(2, '0')).join('');

/** The files in a zip by their names. No encryption and no zip64, which nobody needs for skins. */
async function unzip(bytes: Bytes) {
  const view = new DataView(bytes.buffer, bytes.byteOffset, bytes.byteLength);
  let end = bytes.length - 22;
  while (end >= 0 && view.getUint32(end, true) !== 0x06054b50) end--;
  if (end < 0) throw new Error('This is no zip');
  const files = new Map<string, Bytes>();
  let at = view.getUint32(end + 16, true);
  for (let left = view.getUint16(end + 10, true); left > 0 && files.size <= MAX_SKINS; left--) {
    const [method, size, nameLength, extra, comment, start] = [
      view.getUint16(at + 10, true), view.getUint32(at + 20, true), view.getUint16(at + 28, true),
      view.getUint16(at + 30, true), view.getUint16(at + 32, true), view.getUint32(at + 42, true),
    ] as const;
    const name = new TextDecoder().decode(bytes.subarray(at + 46, at + 46 + nameLength));
    if (name === INDEX || /\.png$/i.test(name)) {
      const from = start + 30 + view.getUint16(start + 26, true) + view.getUint16(start + 28, true);
      const data = bytes.slice(from, from + size);
      files.set(name, method === 0 ? data : await inflate(data, 'deflate-raw', MAX_FILE));
    }
    at += 46 + nameLength + extra + comment;
  }
  return files;
}

/** The files as they are, because PNGs don't get smaller. The same files always make the same zip. */
function zip(files: [string, Bytes][]) {
  const parts: Bytes[] = [];
  const list: Bytes[] = [];
  let at = 0;
  for (const [path, data] of files) {
    const name = new TextEncoder().encode(path);
    // what both headers have in common: version, names in UTF-8, not packed, some day in 2001, checksum, sizes
    const common = new Uint8Array(26);
    const view = new DataView(common.buffer);
    [20, 0x800, 0, 0, 11_049].forEach((value, i) => view.setUint16(i * 2, value, true));
    [crc32(data), data.length, data.length].forEach((value, i) => view.setUint32(10 + i * 4, value, true));
    view.setUint16(22, name.length, true);
    const head = new Uint8Array(30);
    head.set([0x50, 0x4b, 3, 4]);
    head.set(common, 4);
    const entry = new Uint8Array(46);
    entry.set([0x50, 0x4b, 1, 2, 20, 0]);
    entry.set(common, 6);
    new DataView(entry.buffer).setUint32(42, at, true);
    parts.push(head, name, data);
    list.push(entry, name);
    at += head.length + name.length + data.length;
  }
  const end = new Uint8Array(22);
  const view = new DataView(end.buffer);
  view.setUint32(0, 0x06054b50, true);
  view.setUint16(8, files.length, true);
  view.setUint16(10, files.length, true);
  view.setUint32(12, list.reduce((sum, { length }) => sum + length, 0), true);
  view.setUint32(16, at, true);
  return new Blob([...parts, ...list, end]).arrayBuffer().then((buffer) => new Uint8Array(buffer));
}

const text = (value: unknown) => (typeof value === 'string' && value.trim() ? value : undefined);
/** A skin from its PNG. What is known about it can be anything, because it comes from another computer. */
export async function toSkin(file: Bytes, path: string, entry?: Record<string, unknown>): Promise<Skin> {
  const image = await readSkinPng(file).catch(() => null);
  const seen = image && Uint32Array.from([image.height, ...image.pixels], (pixel, i) => (i && pixel < 0x1000000 ? 0 : pixel));
  return {
    id: (await hash(seen ? new Uint8Array(seen.buffer) : file)).slice(0, 32),
    name: text(entry?.name) ?? (path.replace(/^.*[/\\]|\.png$/gi, '') || 'Skin'),
    slim: entry ? entry.slim === true : image !== null && isSlim(image),
    author: text(entry?.author),
    notes: text(entry?.notes),
    tags: Array.isArray(entry?.tags) ? entry.tags.filter((tag) => typeof tag === 'string') : [],
    source: text(entry?.source),
    added: text(entry?.added),
    file,
    image,
  };
}

/** In the launcher's order, then pictures that aren't in the list. Any other zip with skins works too. */
export async function readSkins(bytes: Bytes): Promise<Skin[]> {
  const files = await unzip(bytes);
  const index = files.get(INDEX);
  files.delete(INDEX);
  const saved: unknown = index && JSON.parse(new TextDecoder().decode(index)).skins;
  const skins: Skin[] = [];
  for (const entry of Array.isArray(saved) ? saved : []) {
    const file = files.get(entry?.file);
    if (file) skins.push(await toSkin(file, entry.file, entry));
    files.delete(entry?.file);
  }
  for (const [path, file] of files) skins.push(await toSkin(file, path));
  return skins;
}

/** Without what Windows doesn't allow in names. */
export const toFileName = (name = '') =>
  // oxlint-disable-next-line no-control-regex
  name.replace(/[\\/:*?"<>|\p{Cc}]/gu, '').replace(/[. ]+$/, '').trim().slice(0, 80) || 'Skin';

/** @param shared what others may see. The arms always come along, because they would look wrong otherwise. */
export function writeSkins(skins: Skin[], shared: readonly Detail[] = details) {
  const names = new Set<string>();
  const entries = skins.map((skin) => {
    const known = Object.fromEntries(shared.map((detail) => [detail, skin[detail]]));
    const name = toFileName(shared.includes('name') ? skin.name : undefined);
    let unique = name;
    for (let i = 2; names.has(unique.toLowerCase()); i++) unique = `${name} ${i}`;
    names.add(unique.toLowerCase());
    return { file: `skins/${unique}.png`, slim: skin.slim, ...known };
  });
  const index = new TextEncoder().encode(JSON.stringify({ format: 1, skins: entries }));
  return zip([...entries.map(({ file }, i): [string, Bytes] => [file, skins[i]!.file]), [INDEX, index]]);
}

/** New ones go to the top. One that is there already keeps its details. */
export const addSkins = (library: Skin[], fresh: Skin[]) => [
  ...fresh.filter(({ id }, i) => fresh.findIndex((other) => other.id === id) === i && library.every((other) => other.id !== id)),
  ...library,
];

/** After editing. It keeps its place, or goes to the top if it is new or was deleted on another device meanwhile. */
export function replaceSkin(library: Skin[], old: string | undefined, changed: Skin) {
  const others = library.filter(({ id }) => id === old || id !== changed.id);
  return others.some(({ id }) => id === old) ? others.map((skin) => (skin.id === old ? changed : skin)) : [changed, ...others];
}
