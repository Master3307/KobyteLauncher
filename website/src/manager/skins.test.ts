import { readFileSync } from 'node:fs';
import { deflateRawSync } from 'node:zlib';
import { expect, test } from 'vitest';
import { readSkinPng, writePng } from './png';
import { SkinModel } from './skinModel';
import { addBlinking, drawLine, fill, getBlank, getBlinking, getBoxes, getGlowing, isSlim, removeBlinking, toggleGlow, toModern } from './skinPainting';
import { addSkins, readSkins, replaceSkin, toFileName, toSkin, writeSkins } from './skins';

/** A zip like Java writes it: the sizes are only in the list at the end. */
function zip(files: Record<string, string>) {
  const parts: Buffer[] = [];
  const list: Buffer[] = [];
  let at = 0;
  for (const [name, text] of Object.entries(files)) {
    const data = deflateRawSync(Buffer.from(text));
    const head = Buffer.alloc(30);
    head.writeUInt32LE(0x04034b50, 0);
    head.writeUInt16LE(8, 8);
    head.writeUInt16LE(Buffer.byteLength(name), 26);
    const entry = Buffer.alloc(46);
    entry.writeUInt32LE(0x02014b50, 0);
    entry.writeUInt16LE(8, 10);
    entry.writeUInt32LE(data.length, 20);
    entry.writeUInt16LE(Buffer.byteLength(name), 28);
    entry.writeUInt32LE(at, 42);
    list.push(entry, Buffer.from(name));
    parts.push(head, Buffer.from(name), data);
    at += 30 + Buffer.byteLength(name) + data.length;
  }
  const end = Buffer.alloc(22);
  end.writeUInt32LE(0x06054b50, 0);
  end.writeUInt16LE(Object.keys(files).length, 10);
  end.writeUInt32LE(at, 16);
  return new Uint8Array(Buffer.concat([...parts, ...list, end]));
}
const defaultSkin = new Uint8Array(readFileSync('../src/main/resources/assets/image/skins/default.png'));

test('skins are read in the order of the list, and entries without a picture are left out', async () => {
  const skins = await readSkins(
    zip({
      'skins/a.png': 'A',
      'skins/Bär.png': 'B',
      'other/c.png': 'C',
      'readme.txt': 'no skin',
      'skins.json': JSON.stringify({ skins: [{ file: 'skins/Bär.png', slim: true, tags: ['x', 1] }, { file: 'gone.png', name: 'Gone' }, null, { file: 'skins/a.png', name: 'First' }] }),
    }),
  );
  expect(skins.map(({ name, slim, tags, file }) => [name, slim, tags, new TextDecoder().decode(file)])).toEqual([
    ['Bär', true, ['x'], 'B'], ['First', false, [], 'A'], ['c', false, [], 'C'],
  ]);
  await expect(readSkins(new Uint8Array(40))).rejects.toThrow();
});

test('a written file has the same skins, and only the details that may be shared', async () => {
  const skin = { ...(await toSkin(defaultSkin, 'default.png')), name: 'A/B?', author: 'Me', notes: 'Secret', tags: ['one'], added: '2026-12-25' };
  const file = await writeSkins([skin, { ...skin, slim: true }]);
  expect(await readSkins(file)).toEqual([skin, { ...skin, slim: true }]);
  expect(await writeSkins([skin, { ...skin, slim: true }])).toEqual(file);
  const [shared] = await readSkins(await writeSkins([skin], ['author']));
  expect([shared!.name, shared!.author, shared!.notes, shared!.added]).toEqual(['Skin', 'Me', undefined, undefined]);
  expect(toFileName('CON: a. ')).toBe('CON a');
});

test('a picture stays the same, also colours that are see-through', async () => {
  const image = await readSkinPng(defaultSkin);
  expect(image.width).toBe(64);
  const pixels = Uint32Array.from({ length: 4096 }, (_, i) => (i * 1_048_583) >>> 0);
  pixels[0] = 0x00123456;
  expect((await readSkinPng(await writePng({ width: 64, height: 64, pixels }))).pixels).toEqual(pixels);
  await expect(readSkinPng(await writePng({ width: 128, height: 64, pixels: new Uint32Array(128 * 64) }))).rejects.toThrow('64x64');
  await expect(readSkinPng(defaultSkin.slice(0, 200))).rejects.toThrow();
});

test('new skins go to the top, the same ones stay as they are, and an edited one keeps its place', async () => {
  const base = await toSkin(defaultSkin, '');
  const [a, b, c] = ['a', 'b', 'c'].map((id) => ({ ...base, id, name: id }));
  expect(addSkins([a!, b!], [c!, { ...c! }, { ...a!, name: 'other' }]).map(({ name }) => name)).toEqual(['c', 'a', 'b']);
  expect(replaceSkin([a!, b!, c!], 'b', { ...b!, id: 'new' }).map(({ id }) => id)).toEqual(['a', 'new', 'c']);
  // painted so that it is the same as another one
  expect(replaceSkin([a!, b!, c!], 'b', { ...b!, id: 'c' }).map(({ id }) => id)).toEqual(['a', 'c']);
  expect(replaceSkin([a!], 'gone', b!).map(({ id }) => id)).toEqual(['b', 'a']);
  expect(replaceSkin([a!], 'a', { ...a!, name: 'renamed' }).map(({ name }) => name)).toEqual(['renamed']);
});

test('painting only changes what the game shows', () => {
  const boxes = getBoxes(false);
  const blank = getBlank();
  expect(isSlim({ width: 64, height: 64, pixels: blank })).toBe(false);
  const line = drawLine(blank, boxes, { x: 0, y: 8 }, { x: 0, y: 0 }, 0xff123456);
  expect([line[8 * 64], line[7 * 64], blank[8 * 64]]).toEqual([0xff123456, 0, 0xffc4c4c4]);
  // the head has two rows of sides, and the body next to it keeps its colour
  expect(fill(blank, boxes, { x: 8, y: 8 }, 0xff000001).filter((pixel) => pixel === 0xff000001).length).toBe(384);
  const old = toModern({ width: 64, height: 32, pixels: new Uint32Array(64 * 32).fill(0xff010203) });
  expect([old[8 * 64 + 40], old[52 * 64 + 20]]).toEqual([0, 0xff010203]);
});

test('glowing and blinking can be turned on and off', () => {
  const blank = getBlank();
  const glowing = toggleGlow(blank, blank[8 * 64 + 8]!);
  expect([...getGlowing(glowing)]).toEqual([0xffc4c4c4]);
  expect(getGlowing(toggleGlow(glowing, 0xffc4c4c4)).size).toBe(0);
  const blinking = addBlinking(glowing, 5, 2);
  expect(getBlinking(blinking).length).toBe(2);
  expect(getGlowing(blinking).size).toBe(1);
  expect(getBlinking(removeBlinking(blinking))).toEqual([]);
});

test('the player is in the middle, and what is drawn is found again', () => {
  const model = new SkinModel();
  model.skin = getBlank();
  model.yaw = model.pitch = 0;
  const pixels = model.draw(48, 80);
  expect([pixels[0]! >>> 24, pixels[40 * 48 + 24]! >>> 24]).toEqual([0, 255]);
  // the middle of the face
  expect(model.getPlace(23, 16)).toEqual({ x: 11, y: 12 });
  expect(model.getPlace(0, 0)).toBeNull();
});
