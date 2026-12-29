import { describe, expect, it } from 'vitest';
import { writeModel } from './files';
import { buildModel, type Inks, type Scene, sortOutlines, triangles, trianglesOf } from './scene';
import { LAYERS, lightFrom, SURFACE } from './surface';
import list from './scenes.json';

const scenes = list as unknown as Scene[];
const inks: Inks = { look: 'dark', onlyOne: false, shaded: true, glows: false };
const find = (item: string, letters = 'normal') => scenes.find((scene) => scene.item === item && scene.letters === letters)!;

const square = (from: number, to: number): [number, number][] => [[from, from], [from, to], [to, to], [to, from]];
const place = (point: number[]) => point.map((value) => value.toFixed(3)).join();
const colours = (own: Inks) => new Set(buildModel(find('logo', '3d'), own).groups.concat(buildModel(find('logo', '3d'), own).cube!.blocks).flatMap(({ shapes }) => shapes.flatMap(({ faces }) => faces.map(({ colour }) => colour))));

describe('The brand pictures in 3D', () => {
  it('fill letters with holes', () => {
    // a square with a hole, both in the wrong direction, and another square in the hole
    const sorted = sortOutlines([square(0, 10), square(2, 8).toReversed(), square(4, 6)]);
    expect(sorted.map((outlines) => outlines.length)).toEqual([2, 1]);
    const areas = sorted.map((outlines) => triangles(outlines).reduce((sum, [a, b, c]) => sum + ((b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0])) / 2, 0));
    expect(areas).toEqual([64, 4]);
  });

  it('are closed, so that they can be printed', () => {
    for (const scene of scenes) {
      const { groups, cube } = buildModel(scene, inks);
      for (const shape of [...groups.flatMap(({ shapes }) => shapes), ...(cube?.still ?? [])]) {
        // each edge must be used as often in one direction as in the other
        const edges = new Map<string, number>();
        for (const three of trianglesOf(shape))
          for (const [index, { point }] of three.entries()) {
            const [from, to] = [place(point), place(three[(index + 1) % 3]!.point)];
            edges.set(`${from}|${to}`, (edges.get(`${from}|${to}`) ?? 0) + 1);
            edges.set(`${to}|${from}`, (edges.get(`${to}|${from}`) ?? 0) - 1);
          }
        expect([...edges.values()].filter(Boolean), `${scene.item} ${scene.style} ${scene.letters} ${shape.name}`).toHaveLength(0);
      }
    }
  });

  it('can be built in every look', () => {
    for (const scene of scenes)
      for (const look of ['dark', 'light'] as const)
        for (const onlyOne of [false, true]) for (const glows of [false, true]) expect(() => buildModel(scene, { ...inks, look, onlyOne, glows }), `${scene.item} ${scene.style} ${look}`).not.toThrow();
  });

  it('take the chosen colours', () => {
    expect(colours(inks)).toContain('#f57900');
    expect(colours({ ...inks, own: { block: '#2563eb', cubes: '' } })).toContain('#2563eb');
    expect(colours({ ...inks, own: { block: '#2563eb', cubes: '' } })).not.toContain('#f57900');
    // block, cubes, both words and their sides
    expect(colours({ ...inks, shaded: false }).size).toBeLessThanOrEqual(6);
  });

  it.each([false, true])('become files that programs can read, glowing: %s', async (glows) => {
    const light = glows ? lightFrom(new Uint8Array(LAYERS.length * SURFACE ** 2).fill(128)) : undefined;
    for (const [item, letters] of [['logo', 'normal'], ['title', '3d'], ['card', '3d'], ['hero', 'normal']] as const) {
      const model = buildModel(find(item, letters), { ...inks, glows });
      const project = JSON.parse(await (await writeModel('bbmodel', 'test', model, true, light)).text());
      expect(project.animations.map(({ name }: { name: string }) => name)).toEqual(['float', 'build']);
      const glb = new DataView(await (await writeModel('glb', 'test', model, true, light)).arrayBuffer());
      expect([glb.getUint32(0, true), glb.getUint32(8, true)]).toEqual([0x46546c67, glb.byteLength]);
      const gltf = JSON.parse(new TextDecoder().decode(new Uint8Array(glb.buffer, 20, glb.getUint32(12, true))));
      expect(gltf.animations).toHaveLength(2);
      const stl = new DataView(await (await writeModel('stl', 'test', model, true, light)).arrayBuffer());
      expect(stl.byteLength).toBe(84 + 50 * stl.getUint32(80, true));
      expect(await (await writeModel('obj', 'test', model, true, light)).text()).not.toMatch(/NaN|undefined/);
    }
  }, 30_000);
});
