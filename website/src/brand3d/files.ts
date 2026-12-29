// Writes a brand picture as a 3D model: for Blockbench, as GLB, OBJ and STL. The first two also have the movements of its cube.
import { writePng } from '../manager/png';
import { cross, minus, unit, type Vector } from './letters';
import { mix, rgb } from './motion';
import { type Block, type Face, type Model, type Movement, type Shape, trianglesOf } from './scene';
import { type Light, lit } from './surface';

type Bytes = Uint8Array<ArrayBuffer>;
type Rgb = [number, number, number];
type Key = [time: number, value: number];
const even = (value: number): Vector => [value, value, value];
/** So small that nobody sees it. Nothing would leave some programs with a broken shape. */
const TINY = 0.001;
const limit = (value: number) => Math.min(1, Math.max(0, value));

// ---------------------------------------------------------------- the texture: a field for each colour, or a piece of the glowing surface

/** One field of the texture. `paint` gives the colour at a place between 0 and 1, and `at` the place of a face's corner. */
type Field = { w: number; h: number; paint: (x: number, y: number) => Rgb; at: (face: Face, corner: number) => [number, number]; x: number; y: number };
/** How many pixels the glowing surface gets on a side of the block. */
const DETAIL = 256;

function buildTexture(model: Model, light?: Light) {
  const fields = new Map<string, Field>();
  const keyOf = ({ colour, end, glow }: Face) => (glow && light && !glow.isRim ? `${glow.piece} ${colour}` : `${colour}${end ?? ''}`);
  const faces = [...model.groups, ...(model.cube?.blocks ?? [])].flatMap(({ shapes }) => shapes.flatMap((shape) => shape.faces));
  const pieces = Map.groupBy(faces, keyOf);
  const known = new Map<string, Rgb[]>();
  /** A colour with every strength of light, because the same ones are needed for many pixels. */
  const shades = (colour: string) => {
    if (!known.has(colour)) known.set(colour, Array.from({ length: 256 }, (_, strength) => lit(rgb(colour), strength / 255)));
    return known.get(colour)!;
  };
  for (const [key, some] of pieces) {
    const { colour, end, glow } = some[0]!;
    if (!glow || !light || glow.isRim) {
      fields.set(key, {
        x: 0, y: 0, w: 4, h: end ? 64 : 4,
        paint: (_, y) => rgb(end ? mix(colour, end, y) : colour),
        // a face of one colour still gets a real field, because Blockbench shows it to paint on
        at: ({ shares }, corner) => (end ? [0.5, shares![corner]!] : [Number(corner > 1), Number(corner % 3 > 0)]),
      });
      continue;
    }
    const corners = some.flatMap((face) => face.glow!.at);
    const [left, top, right, low] = [0, 1].flatMap((side) => [0, 1].map((axis) => (side ? Math.max : Math.min)(...corners.map((corner) => corner[axis]!)))) as [number, number, number, number];
    const pixels = (from: number, to: number) => Math.max(4, Math.ceil((to - from) * DETAIL));
    fields.set(key, {
      x: 0, y: 0, w: pixels(left, right), h: pixels(top, low),
      paint: (x, y) => shades(end ? mix(colour, end, y) : colour)[Math.round(light(glow.on, left + x * (right - left), top + y * (low - top)) * 255)]!,
      at: (face, corner) => {
        const [x, y] = face.glow!.at[corner]!;
        return [(x - left) / (right - left), (y - top) / (low - top)];
      },
    });
  }
  // the highest first, in rows
  const width = light ? 2048 : 128;
  let [x, y, high] = [0, 0, 0];
  for (const field of [...fields.values()].toSorted((a, b) => b.h - a.h)) {
    if (x + field.w > width) [x, y, high] = [0, y + high, 0];
    [field.x, field.y, high] = [x, y, Math.max(high, field.h)];
    x += field.w;
  }
  const height = 2 ** Math.ceil(Math.log2(Math.max(y + high, width / 2)));
  const pixels = new Uint32Array(width * height);
  for (const { x: left, y: top, w, h, paint } of fields.values())
    for (let row = 0; row < h; row++)
      for (let column = 0; column < w; column++) {
        // the outermost pixels are a little outside, so that no other colour shows at the edges
        const [r, g, b] = paint(limit((column - 1) / (w - 3)), limit((row - 1) / (h - 3)));
        pixels[(top + row) * width + left + column] = ((255 << 24) | (r << 16) | (g << 8) | b) >>> 0;
      }
  return {
    width,
    height,
    png: writePng({ width, height, pixels }),
    /** The place for one corner of a face. */
    at(face: Face, corner: number): [number, number] {
      const field = fields.get(keyOf(face))!;
      const [px, py] = field.at(face, corner);
      return [field.x + 1.5 + px * (field.w - 3), field.y + 1.5 + py * (field.h - 3)];
    },
  };
}

// ---------------------------------------------------------------- the movements as lists of moments

/** Only the moments that are needed: between them, everything changes evenly. */
function fewer(keys: Key[]): Key[] {
  if (keys.length < 3) return keys;
  const [[start, from], [end, to]] = [keys[0]!, keys.at(-1)!];
  const away = keys.map(([time, value]) => Math.abs(from + ((to - from) * (time - start)) / (end - start) - value));
  const most = away.indexOf(Math.max(...away));
  return away[most]! <= 0.004 ? [keys[0]!, keys.at(-1)!] : [...fewer(keys.slice(0, most + 1)), ...fewer(keys.slice(most)).slice(1)];
}
/** For each block its height above its place and its size, because models can't be see-through, and when the last one is lit. */
function tracks({ long, at }: Movement, { blocks, edge }: NonNullable<Model['cube']>) {
  const times = Array.from({ length: Math.round(long * 50) + 1 }, (_, index) => Math.min(long, index / 50));
  // the end is the beginning again
  const moments = times.map((time) => at(time >= long ? 0 : time));
  const track = (value: (moment: (typeof moments)[number]) => number) => fewer(moments.map((moment, step): Key => [times[step]!, value(moment)]));
  return {
    blocks: blocks.map((_, position) => {
      const index = position + 8 - blocks.length;
      const isLast = index === 7;
      return { up: track((moment) => (-(moment.blocks[index]!.y + (isLast ? moment.down : 0)) / 40) * edge), size: track((moment) => Math.max(TINY, moment.blocks[index]!.opacity)) };
    }),
    // the light flickers when it fails
    lit: moments.map(({ strength }, step): Key => [times[step]!, strength > 0.6 ? 1 : 0]).filter(([, value], step, all) => step === 0 || value !== all[step - 1]![1]),
  };
}
/** The two parts of the last block take turns, because models can't change colours. */
const LIGHTS = [(isOn: number) => even(isOn || TINY), (isOn: number) => even(isOn ? TINY : 1)] as const;

// ---------------------------------------------------------------- the files

const uuid = () => {
  const bytes = [...crypto.getRandomValues(new Uint8Array(16))].map((byte) => byte.toString(16).padStart(2, '0')).join('');
  return bytes.replace(/^(.{8})(.{4}).(.{3}).(.{3})(.{12})$/, '$1-$2-4$3-a$4-$5');
};
const number = (value: number) => Number(value.toFixed(4));

/** For Blockbench, in its own format for any kind of model, so that nobody needs a plugin. */
async function bbmodel(name: string, model: Model, light?: Light) {
  const texture = buildTexture(model, light);
  const elements: unknown[] = [];
  /** `center` is where its own middle is in the shape, and `origin` where that is in the model. */
  const mesh = ({ name: title, points, faces }: Shape, center: Vector = [0, 0, 0], origin = center) => {
    const id = uuid();
    elements.push({
      name: title, type: 'mesh', origin: origin.map(number), rotation: [0, 0, 0], color: 0, visibility: true, locked: false, export: true, uuid: id,
      vertices: Object.fromEntries(points.map((point, index) => [`v${index}`, minus(point, center).map(number)])),
      faces: Object.fromEntries(faces.map((face, index) => [`f${index}`, { uv: Object.fromEntries(face.at.map((at, corner) => [`v${at}`, texture.at(face, corner).map(number)])), vertices: face.at.map((at) => `v${at}`), texture: 0 }])),
    });
    return id;
  };
  type Group = { name: string; uuid: string; children: (Group | string)[] };
  const group = (title: string, children: Group['children'], origin: Vector = [0, 0, 0], rotation: Vector = [0, 0, 0]) =>
    ({ name: title, origin: origin.map(number), rotation, color: 0, uuid: uuid(), export: true, isOpen: false, locked: false, visibility: true, autouv: 0, children }) as Group;
  const outliner: Group[] = model.groups.map(({ name: title, shapes }) => group(title, shapes.map((shape) => mesh(shape))));
  const animations = [];
  if (model.cube) {
    const { middle, turn, blocks } = model.cube;
    const bones = blocks.map(({ name: title, middle: center, shapes }) => {
      const origin = center.map((value, axis) => value + middle[axis]!) as Vector;
      const meshes = shapes.map((shape) => mesh(shape, center, origin));
      return group(title, meshes.length > 1 ? meshes.map((each, index) => group(shapes[index]!.name, [each], origin)) : meshes, origin);
    });
    // Blockbench turns around x first, then y, then z
    const angles = [Math.atan2(turn[2][1], turn[2][2]), Math.asin(-turn[2][0]), Math.atan2(turn[1][0], turn[0][0])].map((angle) => number((angle * 180) / Math.PI)) as Vector;
    outliner.push(group('cube', bones, middle, angles));
    for (const movement of model.movements) {
      const animators: Record<string, unknown> = {};
      const add = (bone: Group, channels: [string, Key[], (value: number) => Vector, string][]) => {
        const keyframes = channels.flatMap(([channel, keys, point, interpolation]) =>
          keys.map(([time, value]) => ({ channel, data_points: [Object.fromEntries(point(number(value)).map((part, axis) => ['xyz'[axis], String(part)]))], uuid: uuid(), time, color: -1, interpolation })),
        );
        animators[bone.uuid] = { name: bone.name, type: 'bone', keyframes };
      };
      const { blocks: each, lit: isLit } = tracks(movement, model.cube);
      for (const [index, { up, size }] of each.entries()) add(bones[index]!, [['position', up, (value) => [0, value, 0], 'linear'], ['scale', size, even, 'linear']]);
      for (const [index, sizeOf] of LIGHTS.entries()) add(bones.at(-1)!.children[index] as Group, [['scale', isLit, sizeOf, 'step']]);
      animations.push({ uuid: uuid(), name: movement.name, loop: 'loop', override: false, length: movement.long, snapping: 50, selected: false, anim_time_update: '', blend_weight: '', start_delay: '', loop_delay: '', animators });
    }
  }
  const png = btoa([...(await texture.png)].map((byte) => String.fromCharCode(byte)).join(''));
  return JSON.stringify({
    meta: { format_version: '4.10', model_format: 'free', box_uv: false },
    name,
    resolution: { width: texture.width, height: texture.height },
    elements,
    outliner,
    textures: [{ name: 'kobyte.png', id: '0', width: texture.width, height: texture.height, uv_width: texture.width, uv_height: texture.height, render_sides: 'front', render_mode: 'default', visible: true, internal: true, saved: true, uuid: uuid(), source: `data:image/png;base64,${png}` }],
    ...(animations.length && { animations }),
  });
}

const numbers = (...values: number[]) => Uint32Array.from(values);

/** For Blender, Windows, game engines and websites: one file with the texture in it. 16 units are a metre, like in Blockbench. */
async function glb(name: string, model: Model, shaded: boolean, light?: Light) {
  const texture = buildTexture(model, light);
  const parts: Bytes[] = [];
  const views: unknown[] = [];
  const accessors: unknown[] = [];
  const meshes: unknown[] = [];
  const nodes: Record<string, unknown>[] = [];
  const animations: { name: string; samplers: unknown[]; channels: unknown[] }[] = [];
  let length = 0;
  const add = (bytes: Bytes) => {
    const padded = new Uint8Array(Math.ceil(bytes.length / 4) * 4);
    padded.set(bytes);
    parts.push(padded);
    length += padded.length;
    return views.push({ buffer: 0, byteOffset: length - padded.length, byteLength: bytes.length }) - 1;
  };
  const accessor = (rows: number[][], type: string, hasBounds = false) => {
    const bufferView = add(new Uint8Array(Float32Array.from(rows.flat()).buffer));
    const range = (pick: (a: number, b: number) => number) => rows[0]!.map((_, axis) => Math.fround(rows.reduce((found, row) => pick(found, row[axis]!), rows[0]![axis]!)));
    return accessors.push({ bufferView, componentType: 5126, count: rows.length, type, ...(hasBounds && { min: range(Math.min), max: range(Math.max) }) }) - 1;
  };
  const node = (values: Record<string, unknown>) => nodes.push(values) - 1;
  const mesh = (shape: Shape, center: Vector = [0, 0, 0], scale?: Vector) => {
    const all = trianglesOf(shape);
    const corners = all.flat();
    const normals = all.flatMap(([a, b, c]) => {
      const normal = unit(cross(minus(b!.point, a!.point), minus(c!.point, a!.point)));
      return [normal, normal, normal];
    });
    const attributes = {
      POSITION: accessor(corners.map(({ point }) => minus(point, center)), 'VEC3', true),
      NORMAL: accessor(normals, 'VEC3'),
      TEXCOORD_0: accessor(corners.map(({ face, corner }) => texture.at(face, corner).map((value, axis) => value / (axis ? texture.height : texture.width))), 'VEC2'),
    };
    return node({ name: shape.name, mesh: meshes.push({ name: shape.name, primitives: [{ attributes, material: 0 }] }) - 1, ...(scale && { scale }) });
  };
  const children = model.groups.map(({ name: title, shapes }) => node({ name: title, children: shapes.map((shape) => mesh(shape)) }));
  if (model.cube) {
    const { middle, turn, blocks } = model.cube;
    const lights: number[] = [];
    const places = blocks.map(({ name: title, middle: center, shapes }: Block) => {
      const own = shapes.map((shape, index) => mesh(shape, center, index ? even(TINY) : undefined));
      if (own.length > 1) lights.push(...own);
      return node({ name: title, translation: center, children: own });
    });
    // the turn as a quaternion
    const real = Math.sqrt(1 + turn[0][0] + turn[1][1] + turn[2][2]) / 2;
    const rotation = [turn[2][1] - turn[1][2], turn[0][2] - turn[2][0], turn[1][0] - turn[0][1]].map((part) => part / (4 * real));
    children.push(node({ name: 'cube', translation: middle, rotation: [...rotation, real], children: places }));
    for (const movement of model.movements) {
      const animation: (typeof animations)[number] = { name: movement.name, samplers: [], channels: [] };
      const track = (target: number, path: string, keys: Key[], point: (value: number) => Vector, interpolation: string) => {
        const sampler = animation.samplers.push({ input: accessor(keys.map(([time]) => [time]), 'SCALAR', true), output: accessor(keys.map(([, value]) => point(value)), 'VEC3'), interpolation }) - 1;
        animation.channels.push({ sampler, target: { node: target, path } });
      };
      const { blocks: each, lit: isLit } = tracks(movement, model.cube);
      for (const [index, { up, size }] of each.entries()) {
        const [x, y, z] = blocks[index]!.middle;
        track(places[index]!, 'translation', up, (value) => [x, y + value, z], 'LINEAR');
        track(places[index]!, 'scale', size, even, 'LINEAR');
      }
      for (const [index, sizeOf] of LIGHTS.entries()) track(lights[index]!, 'scale', isLit, sizeOf, 'STEP');
      animations.push(animation);
    }
  }
  // other programs look from the other side
  const root = node({ name, rotation: [0, 1, 0, 0], scale: even(1 / 16), children });
  const image = add(await texture.png);
  const material = { name: 'kobyte', pbrMetallicRoughness: { baseColorTexture: { index: 0 }, metallicFactor: 0, roughnessFactor: 0.7 } };
  const text = JSON.stringify({
    asset: { version: '2.0', generator: 'Kobyte Launcher' }, scene: 0, scenes: [{ nodes: [root] }], nodes, meshes, accessors, bufferViews: views, buffers: [{ byteLength: length }],
    // no light where the shades are in the colours already
    ...(shaded || light ? { extensionsUsed: ['KHR_materials_unlit'], materials: [{ ...material, extensions: { KHR_materials_unlit: {} } }] } : { materials: [material] }),
    textures: [{ source: 0, sampler: 0 }], samplers: [{ magFilter: 9729, minFilter: light ? 9987 : 9729, wrapS: 33071, wrapT: 33071 }], images: [{ mimeType: 'image/png', bufferView: image }],
    ...(animations.length && { animations }),
  });
  const json = new TextEncoder().encode(text.padEnd(text.length + ((4 - (new TextEncoder().encode(text).length % 4)) % 4)));
  return new Blob([numbers(0x46546c67, 2, 28 + json.length + length, json.length, 0x4e4f534a), json, numbers(length, 0x004e4942), ...parts]);
}

/** All of a model that doesn't move. Other programs look from the other side, so everything turns around once. */
const stillShapes = ({ groups, cube }: Model) =>
  [...groups.flatMap(({ shapes }) => shapes), ...(cube?.still ?? [])].map((shape) => ({ ...shape, points: shape.points.map(([x, y, z]): Vector => [-x, y, -z]) }));

/** For older programs. The colours are in the corners, which Blender and others read, so there is no second file. */
function obj(name: string, model: Model) {
  const lines = [`# ${name}, https://kobyte.master3307.org/brand`];
  let count = 0;
  for (const { name: title, points, faces } of stillShapes(model)) {
    lines.push(`o ${title.replaceAll(' ', '-')}`);
    for (const { at, colour, end, shares } of faces) {
      for (const [corner, index] of at.entries()) lines.push(`v ${[...points[index]!, ...rgb(end ? mix(colour, end, shares![corner]!) : colour).map((value) => value / 255)].map((value) => Number(value.toFixed(4))).join(' ')}`);
      lines.push(`f ${at.map((_, corner) => count + corner + 1).join(' ')}`);
      count += at.length;
    }
  }
  return `${lines.join('\n')}\n`;
}

/** For 3D printing: without colours, in millimetres and never longer than 20 cm. Letters lie on their back, the rest stands. */
function stl(name: string, model: Model) {
  const stands = !model.groups.length || model.groups[0]!.name === 'ground';
  const all = stillShapes(model).flatMap((shape) => trianglesOf(shape).map((three) => three.map(({ point: [x, y, z] }): Vector => (stands ? [x, -z, y] : [x, y, z]))));
  const [low, high] = [Math.min, Math.max].map((pick) => all.flat().reduce((found, point) => found.map((value, axis) => pick(value, point[axis]!)) as Vector, all[0]![0]!)) as [Vector, Vector];
  const scale = Math.min(1, 200 / Math.max(...minus(high, low)));
  const file = new DataView(new ArrayBuffer(84 + 50 * all.length));
  for (const [index, sign] of Array.from(name.slice(0, 80)).entries()) file.setUint8(index, sign.charCodeAt(0));
  file.setUint32(80, all.length, true);
  // the empty normal lets the program work it out from the order of the corners
  for (const [index, three] of all.entries()) for (const [at, value] of three.flatMap((point) => minus(point, low)).entries()) file.setFloat32(84 + 50 * index + 12 + 4 * at, value * scale, true);
  return file;
}

export type Format = 'bbmodel' | 'glb' | 'obj' | 'stl';
/** A model as a file. `light` is the glowing surface, for models that have it. */
export async function writeModel(format: Format, name: string, model: Model, shaded: boolean, light?: Light) {
  const types = { bbmodel: 'application/json', glb: 'model/gltf-binary', obj: 'model/obj', stl: 'model/stl' };
  const content = format === 'bbmodel' ? await bbmodel(name, model, light) : format === 'glb' ? await glb(name, model, shaded, light) : format === 'obj' ? obj(name, model) : stl(name, model);
  return new Blob([content], { type: types[format] });
}
