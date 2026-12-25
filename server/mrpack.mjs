// Checks a Modrinth pack before our launcher gets to see it.
import { closeSync, fstatSync, openSync, readSync } from 'node:fs';
import { inflateRawSync } from 'node:zlib';
import { isSafePath, Refused } from './shared.mjs';

// The addresses the Modrinth format allows: https://support.modrinth.com/en/articles/8802351-modrinth-modpack-format-mrpack
const hosts = ['cdn.modrinth.com', 'github.com', 'raw.githubusercontent.com', 'gitlab.com'];
const mostEntries = 10_000;
/** In bytes. A small file can unpack to an endless one. */
const mostUnpacked = 2_000_000_000;
const bad = (message) => new Refused(400, 'bad-pack', message);

/** The names in a zip file. Strict on purpose: anything unusual could be read differently by the launcher. */
function readZip(file) {
  const read = (at, length) => {
    const buffer = Buffer.alloc(length);
    if (at < 0 || readSync(file, buffer, 0, length, at) !== length) throw bad('This is not a complete .mrpack file');
    return buffer;
  };
  const size = fstatSync(file).size;
  const tail = read(Math.max(0, size - 65_557), Math.min(size, 65_557));
  const end = tail.lastIndexOf(Buffer.from('PK\x05\x06', 'latin1'));
  if (end < 0 || tail.length - end < 22) throw bad('This is not a .mrpack file');
  const count = tail.readUInt16LE(end + 10);
  const length = tail.readUInt32LE(end + 12);
  const start = tail.readUInt32LE(end + 16);
  if (count > mostEntries || length > 20_000_000 || start + length > size) throw bad('This pack has too many files');

  const list = read(start, length);
  const entries = new Map();
  let unpacked = 0;
  for (let at = 0, i = 0; i < count; i++) {
    if (at + 46 > length || list.readUInt32LE(at) !== 0x02014b50) throw bad('This .mrpack file is damaged');
    const nameLength = list.readUInt16LE(at + 28);
    const entry = {
      flags: list.readUInt16LE(at + 8),
      method: list.readUInt16LE(at + 10),
      packed: list.readUInt32LE(at + 20),
      size: list.readUInt32LE(at + 24),
      offset: list.readUInt32LE(at + 42),
    };
    const nameBytes = list.subarray(at + 46, at + 46 + nameLength);
    const name = nameBytes.toString();
    const isLink = ((list.readUInt32LE(at + 38) >>> 28) & 0xf) === 0xa;
    if (!isSafePath(name.replace(/\/$/, '')) || isLink) throw bad(`The pack contains a file with an unsafe name: ${name.slice(0, 100)}`);
    if (entry.flags & 1 || ![0, 8].includes(entry.method)) throw bad('The pack is packed in a way the launcher can not read');
    if (entries.has(name.toLowerCase())) throw bad(`The pack contains a file twice: ${name}`);
    const local = read(entry.offset, 30 + nameLength);
    if (local.readUInt32LE(0) !== 0x04034b50 || !local.subarray(30).equals(nameBytes)) throw bad('This .mrpack file is damaged');
    entry.data = entry.offset + 30 + nameLength + local.readUInt16LE(28);
    entries.set(name.toLowerCase(), { name, ...entry });
    unpacked += entry.size;
    at += 46 + nameLength + list.readUInt16LE(at + 30) + list.readUInt16LE(at + 32);
  }
  if (unpacked > mostUnpacked) throw bad('This pack is too large when it is unpacked');
  return { entries, read };
}

/**
 * Reads a pack and returns what the dashboard shows of it. Throws Refused with a text for the admin if something is
 * wrong.
 */
export function checkPack(path) {
  const file = openSync(path);
  try {
    const { entries, read } = readZip(file);
    const entry = entries.get('modrinth.index.json');
    if (!entry) throw bad('This is not a pack in the Modrinth format');
    let index;
    try {
      if (entry.packed > 5_000_000) throw new Error('too large');
      const data = read(entry.data, entry.packed);
      index = JSON.parse((entry.method ? inflateRawSync(data, { maxOutputLength: 10_000_000 }) : data).toString());
    } catch {
      throw bad('The list of mods in this pack can not be read');
    }
    const { name, versionId: version, summary, dependencies, files } = index ?? {};
    const text = (value, most) => typeof value === 'string' && value.trim() && value.length <= most;
    if (index?.formatVersion !== 1 || index.game !== 'minecraft') throw bad('This is not a pack for Minecraft: Java Edition');
    if (!text(name, 100) || !text(version, 50)) throw bad('The pack needs a name and a version');
    if (!text(dependencies?.minecraft, 50)) throw bad('The pack has no Minecraft version');
    if (!Array.isArray(files) || files.length > mostEntries) throw bad('The list of mods in this pack can not be read');
    for (const mod of files) {
      if (typeof mod?.path !== 'string' || !isSafePath(mod.path)) throw bad('A mod in this pack has an unsafe file name');
      if (!/^[\da-f]{128}$/i.test(mod.hashes?.sha512)) throw bad(`${mod.path} has no checksum`);
      if (!Array.isArray(mod.downloads) || !mod.downloads.length) throw bad(`${mod.path} has no download address`);
      for (const address of mod.downloads) {
        const url = URL.canParse(address) ? new URL(address) : null;
        if (url?.protocol !== 'https:' || url.port || url.username || !hosts.includes(url.hostname))
          throw bad(`${mod.path} is downloaded from an address that is not allowed`);
      }
    }
    return {
      name: name.trim(),
      version: version.trim(),
      minecraft: dependencies.minecraft.trim(),
      description: typeof summary === 'string' ? summary.trim().slice(0, 500) : '',
      mods: files.length,
      // Not from Modrinth, so somebody has to check that these may be shared.
      included: [...entries.values()].map((item) => item.name).filter((item) => /\.(jar|zip|exe|dll|so|dylib|bat|cmd|sh)$/i.test(item)),
    };
  } finally {
    closeSync(file);
  }
}
