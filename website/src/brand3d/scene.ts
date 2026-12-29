// Builds the brand pictures in 3D, from what branding/make.mjs wrote down in scenes.json. Space is like in Blockbench, which looks
// from the north: things go towards lower x from left to right, y goes up, and lower z is closer to the viewer.
import { recolour, type Choice, type Look } from '../brandColours';
import { type Colours, dot, LETTERS_SEEN, type Point, sidesOf, type Vector } from './letters';
import { height, inOneColour, inOrange, LOOKS, ORANGE, wordColours } from './looks';
import { build, type Faces, FALLING, FLOAT, floating, hex, inHole, mix, type Moment, rgb, type Show, WHOLE } from './motion';
import { GLOW_SIZE, hasRim, RIM } from './surface';

type Paint = 'name' | 'first' | 'second' | 'soft' | 'link' | 'accent';
/** One picture: its size, the flat parts that get thick, where the cube is (`k` is its size, `alone` only the orange block), and the ground. */
export type Scene = {
  item: string;
  style: string;
  letters: string;
  left: number;
  top: number;
  w: number;
  h: number;
  page: '' | 'page' | 'panel';
  /** 3D letters have `at`: where the middle of their outlines is in the picture. */
  parts: { name: string; paint: Paint; thick: number; shapes: Point[][][]; at?: Point }[];
  cube?: { x: number; y: number; k: number; alone: boolean };
  ground?: { s: number; fx: number; fy: number; reach: number; dim: number; top: number; hole: boolean };
  /** How far away the viewer is, for pictures where that can be seen. */
  eye?: number;
};
/**
 * Which colours to use. Without `shaded`, every part has one plain colour, so that other programs can light it. With `glows`, the
 * orange block and the 3D letters have the surface from surface.ts. For files, a
 * cube next to a text looks straight ahead and not towards a viewer, and for printers nothing leans, so it can lie on its back.
 */
export type Inks = { look: Look; onlyOne: boolean; own?: Choice; shaded: boolean; glows: boolean; use?: 'file' | 'print' };

/**
 * Where a face is on the glowing surface: which of the two, and the place of each corner. Faces with the same `piece` lie side by side
 * there. `front` is the corner of a block's side that is in front, where the glow starts: 0 is at 0 0, 1 at 1 0, 2 at 1 1, 3 at 0 1.
 * The rim of a letter is so narrow that files give it only a plain colour.
 */
export type Glow = { on: 'block' | 'letters'; at: Point[]; piece: string; front?: number; isRim?: boolean };
/**
 * A flat piece of a surface: its corners, against the clock seen from outside, and its colour or the two it goes between. What is
 * behind an `isHole` can't be seen, which draws the lines in the logo that has only one colour. In files it has the colour of the page.
 */
export type Face = { at: number[]; colour: string; end?: string; shares?: number[]; side?: number; glow?: Glow; isHole?: boolean };
export type Shape = { name: string; points: Vector[]; faces: Face[] };
/** A block that can move, around its middle. The last one also has a grey twin inside, for when its light is off. It is a little smaller, so that it can't be seen in programs that show both. */
export type Block = { name: string; middle: Vector; shapes: Shape[] };
export type Movement = { name: string; long: number; at: (time: number) => Moment };
export type Model = {
  groups: { name: string; shapes: Shape[] }[];
  /** `turn` has a row for each direction of space. `still` is the cube in one piece, which printers need, and `rim` what else its gap needs. */
  cube?: { middle: Vector; turn: [Vector, Vector, Vector]; edge: number; blocks: Block[]; still: Shape[]; rim?: Shape; alone: boolean };
  movements: Movement[];
  /** The space of the picture around the middle, and what is behind it. */
  w: number;
  h: number;
  background: string;
  /** How far above the viewer looks from, in degrees, and from how far away if that matters. */
  pitch: number;
  eye?: number;
  /** If it still looks like something from behind. */
  turnsAround: boolean;
};

/** The angle of the pictures, from which a cube looks like a hexagon. */
const ANGLE = Math.atan(Math.SQRT1_2);
/** How far the orange block floats above its hole, in blocks. */
const LIFT = 0.55;
/** The same for the logo in one colour, and how much bigger its block is: the numbers of its flat picture. */
const ONE_COLOUR = { lift: 1 / 3, scale: 44 / 42 };
/** The sides of the glowing block. */
export const GLOWING: Faces = ['#ff8a12', ORANGE[1], mix(ORANGE[1], '#000000', 0.14)];

// ---------------------------------------------------------------- colours

type SideColours = (normal: Point, facing: keyof Colours['sides']) => string;
const darker = (colour: string): Colours => ({ front: [colour, colour], sides: { up: mix(colour, '#000000', 0.25), left: mix(colour, '#000000', 0.35), right: mix(colour, '#000000', 0.55), down: mix(colour, '#000000', 0.45) } });
/** Everything in the chosen colours. */
function palette({ look: name, onlyOne, own, shaded, glows }: Inks, page: Scene['page'], alone = false) {
  const look = (onlyOne ? inOneColour : inOrange)(LOOKS[name]);
  const tint = (colour: string) => (own ? hex(recolour(rgb(colour), name, own)) : colour);
  const faces = (colours: Faces, main = 0) => colours.map((colour) => tint(shaded ? colour : colours[main]!)) as Faces;
  const [first, second] = wordColours(look);
  const paints: Record<Paint, Colours> = { name: first, first, second, soft: darker(look.soft), link: darker(look.link), accent: darker(look.accent) };
  const behind = look[page || 'page'];
  // the logo in one colour has no greys: only its block has shades, which are the same colour a little see-through
  const isLogo = onlyOne && !alone;
  const cubes: Faces = isLogo ? [look.ink, look.ink, look.ink] : look.grey;
  const plain = isLogo ? ([1, 0.7, 0.4].map((strength) => mix(behind, look.ink, strength)) as Faces) : look.block;
  // the light brings its own shades, so the sides are closer to each other and stronger
  const block = glows && !onlyOne ? GLOWING : plain;
  return {
    page: look.page,
    panel: look.panel,
    /** The board behind the parts, which keeps its colour. */
    board: (kind: 'page' | 'panel') => ({ front: look[kind], side: mix(look[kind], look.ink, shaded ? 0.12 : 0) }),
    cubes: faces(cubes),
    /** The block before its light goes on. */
    off: isLogo ? (faces(plain, 0).map((colour) => mix(behind, colour, 0.4)) as Faces) : faces(cubes),
    ...(isLogo && { hole: behind }),
    block: faces(block, onlyOne ? 0 : 1),
    hot: look.hot.map((pair, face) => (onlyOne ? [block[face]!, block[face]!] : pair).map(tint)) as typeof look.hot,
    /** The rim of glowing letters. */
    rim: (kind: 'first' | 'second') => (kind === 'first' && hasRim(rgb(tint(first.front[0]))) ? { rim: tint(GLOWING[2]) } : {}),
    /** The front of a part from top to bottom, and its sides. Round letters get shades in between. */
    paint(kind: Paint): { front: [string, string]; side: SideColours; hole?: string } {
      const { front, sides } = paints[kind];
      const plainFront = kind === 'second' && !onlyOne ? ORANGE[1] : front[0];
      return {
        // the sides of flat letters would be a second colour
        ...(onlyOne && kind !== 'first' && kind !== 'second' && { hole: behind }),
        front: (shaded ? front : [plainFront, plainFront]).map(tint) as [string, string],
        side([x, y], facing) {
          if (!shaded) return tint(sides.up);
          if (kind === 'first' || kind === 'second') return tint(sides[facing]);
          // in 16 steps around, or there would be too many colours
          const angle = (Math.round((Math.atan2(y, x) * 8) / Math.PI) * Math.PI) / 8;
          return tint(mix(x < 0 ? sides.left : sides.right, y < 0 ? sides.up : sides.down, Math.sin(angle) ** 2));
        },
      };
    },
    /** The ground gets weaker towards the edges, in 12 steps. */
    ground(away: number, dim: number) {
      const step = Math.round(Math.min(1, away) ** 0.8 * 12) / 12;
      return faces(look.grey.map((grey, face) => mix(mix(grey, look.far[face]!, step * 0.93), look.page, dim)) as Faces);
    },
  };
}

// ---------------------------------------------------------------- shapes

const area = (a: Point, b: Point, c: Point) => (b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0]);
const next = <Item>(list: Item[], index: number) => list[(index + 1) % list.length]!;
/** Positive for an outline and negative for a hole, once they are in order. */
const size = (outline: Point[]) => outline.reduce((sum, [x, y], index) => sum + x * next(outline, index)[1] - next(outline, index)[0] * y, 0) / 2;
const isInside = ([x, y]: Point, outline: Point[]) =>
  outline.reduce((inside, [ax, ay], index) => {
    const [bx, by] = next(outline, index);
    return ay > y !== by > y && x < ((bx - ax) * (y - ay)) / (by - ay) + ax ? !inside : inside;
  }, false);

const inOrder = (outline: Point[], isHole: boolean) => (size(outline) > 0 === isHole ? outline.toReversed() : outline);

/** Puts outlines in order: each with its own holes, all in the direction that sidesOf() needs. */
export function sortOutlines(outlines: Point[][]) {
  const depth = (outline: Point[]) => outlines.filter((other) => other !== outline && isInside(outline[0]!, other)).length;
  const holes = outlines.filter((outline) => depth(outline) % 2);
  return outlines.filter((outline) => !holes.includes(outline)).map((outline) => [inOrder(outline, false), ...holes.filter((hole) => isInside(hole[0]!, outline) && depth(hole) === depth(outline) + 1).map((hole) => inOrder(hole, true))]);
}

const crosses = (a: Point, b: Point, c: Point, d: Point) => area(a, b, c) * area(a, b, d) < 0 && area(c, d, a) * area(c, d, b) < 0;
/** If the way from a corner to a point starts inside. After the first cut, two corners can be at the same place. */
const startsInside = (points: Point[], at: number, to: Point) => {
  const [before, point, after] = [points.at(at - 1)!, points[at]!, next(points, at)];
  const sides = [area(before, point, to) > 0, area(point, after, to) > 0];
  return area(before, point, after) > 0 ? sides.every(Boolean) : sides.some(Boolean);
};

/** Triangles that fill an outline with holes. */
export function triangles([outline, ...holes]: Point[][]) {
  let rest = outline!;
  // a cut to each hole makes it a part of the outline
  for (const hole of holes) {
    const edges = [rest, ...holes].flatMap((each) => each.map((point, index) => [point, next(each, index)] as const));
    const cuts = rest.flatMap((from, at) => hole.map((to, start) => ({ from, to, at, start, length: Math.hypot(from[0] - to[0], from[1] - to[1]) })));
    const { at, start } = cuts.toSorted((a, b) => a.length - b.length).find((cut) => startsInside(rest, cut.at, cut.to) && !edges.some((edge) => crosses(cut.from, cut.to, ...edge)))!;
    rest = [...rest.slice(0, at + 1), ...hole.slice(start), ...hole.slice(0, start + 1), ...rest.slice(at)];
  }
  const found: [Point, Point, Point][] = [];
  while (rest.length > 2) {
    const ear = rest.findIndex((point, index) => {
      const [before, after] = [rest.at(index - 1)!, next(rest, index)];
      if (area(before, point, after) <= 0) return false;
      const isCorner = (other: Point) => [before, point, after].some((corner) => corner[0] === other[0] && corner[1] === other[1]);
      return !rest.some((other) => !isCorner(other) && area(before, point, other) >= 0 && area(point, after, other) >= 0 && area(after, before, other) >= 0);
    });
    // what is left can be flat, where corners were in one line
    if (ear < 0) {
      if (Math.abs(size(rest)) > 0.05) throw new Error('This shape cannot be filled');
      break;
    }
    found.push([rest.at(ear - 1)!, rest[ear]!, next(rest, ear)]);
    rest = rest.filter((_, index) => index !== ear);
  }
  return found;
}

/** Outlines that are this much further in, and holes that much bigger. They have to be in order. */
const shrink = (outlines: Point[][], by: number) =>
  outlines.map((outline) =>
    outline.map(([x, y], index): Point => {
      const [before, after] = [[outline.at(index - 1)!, outline[index]!], [outline[index]!, next(outline, index)]].map(([from, to]) => {
        const [dx, dy] = [to![0] - from![0], to![1] - from![1]];
        return [-dy / Math.hypot(dx, dy), dx / Math.hypot(dx, dy)];
      }) as [Point, Point];
      const far = by / (1 + before[0] * after[0] + before[1] * after[1]);
      return [x + (before[0] + after[0]) * far, y + (before[1] + after[1]) * far];
    }),
  );

/** Makes a flat shape thick. `place` gives a point's place in space, on the front (0) or the back (1). */
function thicken(name: string, outlines: Point[][], place: (point: Point, back: number) => Vector, { front, side, hole }: { front: [string, string]; side: SideColours; hole?: string }, [top, low]: [number, number], glow?: { thick: number; rim?: string }): Shape {
  // from the outside to where the rim ends
  const steps = [outlines, ...(glow?.rim ? RIM.map(([by]) => shrink(outlines, by * (low - top))) : [])];
  const corners = steps.flat(2);
  const points = [0, 1].flatMap((back) => corners.map((point) => place(point, back)));
  const at = ([x, y]: Point, back: number) => back * corners.length + corners.findIndex((point) => point[0] === x && point[1] === y);
  const faces: Face[] = [];
  const unitSize = (low - top) * GLOW_SIZE;
  const fill = (shape: Point[], [start, end]: [string, string], isRim: boolean) => {
    // the back is like the front, so that it also looks good from behind
    for (const back of [0, 1]) {
      const order = back ? shape : shape.toReversed();
      faces.push({ at: order.map((point) => at(point, back)), colour: start, ...(end !== start && { end, shares: order.map(([, y]) => (y - top) / (low - top)) }),
        ...(glow && { glow: { on: 'letters', at: order.map(([x, y]): Point => [x / unitSize, y / unitSize]), piece: `${name} ${back}`, isRim } }) });
    }
  };
  for (const three of triangles(steps.at(-1)!)) fill(three, front, false);
  for (const [step, inner] of steps.slice(1).entries())
    for (const [index, outline] of steps[step]!.entries())
      for (const [corner, point] of outline.entries())
        fill([point, next(outline, corner), next(inner[index]!, corner), inner[index]![corner]!], front.map((colour) => mix(colour, glow!.rim!, RIM[step]![1])) as [string, string], true);
  let along = 0;
  for (const [index, { from, to, normal, facing }] of sidesOf(outlines).entries()) {
    const start = along;
    along += Math.hypot(to[0] - from[0], to[1] - from[1]) / unitSize;
    faces.push({
      at: [at(from, 0), at(to, 0), at(to, 1), at(from, 1)],
      ...(hole ? { colour: hole, isHole: true } : { colour: side(normal, facing) }),
      ...(glow && { glow: { on: 'letters', at: [[start, 0], [along, 0], [along, glow.thick / unitSize], [start, glow.thick / unitSize]], piece: `${name} side ${index}` } }),
    });
  }
  return { name, points, faces };
}

/** Blocks as one shape, without the faces between them. A block is at its lowest corner. Its sides towards the `hole` are empty, and those that are `isOpen` left out. */
function solid(name: string, blocks: Vector[], colours: (block: Vector) => Faces, place: (point: Vector) => Vector, glows = false, hole?: { has: (block: Vector) => boolean; isOpen: (block: Vector) => boolean; colour: string }): Shape {
  const known = new Map<string, number>();
  const points: Vector[] = [];
  const faces: Face[] = [];
  const all = new Set(blocks.map((block) => block.join()));
  for (const block of blocks) {
    const [top, left, right] = colours(block);
    for (const axis of [0, 1, 2]) for (const side of [0, 1]) {
      const neighbour = block.map((value, index) => value + (index === axis ? side * 2 - 1 : 0)) as Vector;
      if (all.has(neighbour.join()) || hole?.isOpen(neighbour)) continue;
      const isHole = hole?.has(neighbour) ?? false;
      const [a, b] = [(axis + 1) % 3, (axis + 2) % 3];
      const at = [[0, 0], [1, 0], [1, 1], [0, 1]].map(([da, db]) => {
        const corner = block.map((value, index) => value + (index === axis ? side : index === a ? da! : index === b ? db! : 0)) as Vector;
        const key = corner.join();
        if (!known.has(key)) known.set(key, points.push(place(corner)) - 1);
        return known.get(key)!;
      });
      const face = axis === 1 ? (side ? 0 : 2) : axis === 0 ? 2 : 1;
      // turned differently on each side, or they would all look the same
      const corners: Point[] = [[0, 0], [1, 0], [1, 1], [0, 1]].map((_, corner, square) => square[(corner + axis) % 4]!).map(([x, y]) => (side ? [x!, 1 - y!] : [1 - x!, y!]));
      // the front corner of the cube has the lowest x and z and the highest y
      const far = [[0, 0], [1, 0], [1, 1], [0, 1]].map(([da, db]) => [0, 1, 2].reduce((sum, index) => sum + Math.abs((index === axis ? side : index === a ? da! : db!) - Number(index === 1)), 0));
      const [u, v] = corners[far.indexOf(Math.min(...far))]!;
      faces.push({ at: side ? at : at.toReversed(), colour: isHole ? hole!.colour : [top, left, right][face]!, side: face, ...(isHole && { isHole }), ...(glows && { glow: { on: 'block', at: side ? corners : corners.toReversed(), piece: `${name} ${axis}${side}`, front: v ? 3 - u : u } }) });
    }
  }
  return { name, points, faces };
}

// ---------------------------------------------------------------- the picture

/** The gap around the block of the logo in one colour, in thirds of a block. It goes on above the cube, or the block would touch it there. */
const inGap = ([x, y, z]: Vector) => x <= 0 && y >= 0 && z <= 0;
/** Blocks without that gap, and walls behind the part of it that is above them, which can only be seen from the front. */
function cutOut(blocks: Vector[], colours: Faces, hole: string, place: (point: Vector) => Vector) {
  const thirds = blocks.flatMap((block) => Array.from({ length: 27 }, (_, index) => [index % 3, Math.floor(index / 3) % 3, Math.floor(index / 9)].map((value, axis) => value + block[axis]! * 3) as Vector)).filter((third) => !inGap(third));
  const small = (point: Vector) => place(point.map((value) => value / 3) as Vector);
  const rim: Shape = { name: 'gap', points: [], faces: [] };
  // they start a little lower and in front, or a line of the cube could be seen in between
  for (const [x, y, z] of thirds)
    for (const [dx, dz] of [[-1, 0], [0, -1]] as const) {
      if (y !== 2 || !inGap([x + dx, y, z + dz])) continue;
      const ends: [Vector, Vector] = dx ? [[x - 0.03, 2, z], [x - 0.03, 2, z + 1]] : [[x + 1, 2, z - 0.03], [x, 2, z - 0.03]];
      const start = rim.points.push(...ends.map(small), ...ends.toReversed().map(([a, b, c]) => small([a, b + 2, c]))) - 4;
      rim.faces.push({ at: [0, 1, 2, 3].map((corner) => start + corner), colour: hole, isHole: true });
    }
  // where single blocks meet at the gap, or the colour of these sides would show in the line between them
  const isOpen = ([x, y, z]: Vector) => blocks.length === 1 && x >= -3 && x <= 1 && y >= -1 && y <= 2 && z >= -3 && z <= 1;
  return { cube: solid('cube', thirds, () => colours, small, false, { has: inGap, isOpen: (third) => isOpen(third) && !inGap(third), colour: hole }), rim };
}

/** Turns blocks so that an edge is in front, like in the logo. */
const HALF = Math.SQRT1_2;
const TURN: [Vector, Vector, Vector] = [[HALF, 0, -HALF], [0, 1, 0], [HALF, 0, HALF]];
/** The same, but also leaning forwards, so that it looks like the logo next to a text that is seen from the front. */
const LEANING = (([right, up, back]: typeof TURN): typeof TURN => {
  const [cos, sin] = [Math.cos(ANGLE), Math.sin(ANGLE)];
  return [right, up.map((value, axis) => value * cos + back[axis]! * sin) as Vector, up.map((value, axis) => back[axis]! * cos - value * sin) as Vector];
})(TURN);
/** Turns something that is not in the middle towards a viewer who is close, as every block in the flat picture is seen from the front. */
function towards(turn: typeof TURN, [x, y, z]: Vector, eye: number): typeof TURN {
  const way = Math.hypot(x, y, eye + z);
  const [a, b, c] = [-x / way, -y / way, (eye + z) / way];
  // the shortest turn from straight ahead to there
  const rows: typeof TURN = [[1 - (a * a) / (1 + c), (-a * b) / (1 + c), -a], [(-a * b) / (1 + c), 1 - (b * b) / (1 + c), -b], [a, b, c]];
  return rows.map((row) => [0, 1, 2].map((axis) => row.reduce((sum, value, index) => sum + value * turn[index]![axis]!, 0))) as typeof TURN;
}
const turned = (point: Vector, turn = TURN) => turn.map((row) => row[0] * point[0] + row[1] * point[1] + row[2] * point[2]) as Vector;
/** The blocks from back to front, in the order in which they fall. The last one is orange. */
const BLOCKS = [-1, 0].flatMap((y) => [0, -1].flatMap((z) => [0, -1].map((x): Vector => [x, y, z])));

/** A block with its part of the walls. */
const join = ({ cube, rim }: { cube: Shape; rim?: Shape }): Shape =>
  rim ? { ...cube, points: [...cube.points, ...rim.points], faces: [...cube.faces, ...rim.faces.map((face) => ({ ...face, at: face.at.map((at) => at + cube.points.length) }))] } : cube;

function buildCube({ cubes, off, block: orange, hole }: ReturnType<typeof palette>, middle: Vector, edge: number, alone: boolean, glows: boolean, turn: typeof TURN): NonNullable<Model['cube']> {
  const last = BLOCKS[7]!;
  const { lift, scale } = hole ? ONE_COLOUR : { lift: LIFT, scale: 1 };
  /** `grown` is around the middle of the last block. */
  const scaled = (raised: number, grown = 1) => (point: Vector) => point.map((value, axis) => (last[axis]! + 0.5 + (value - last[axis]! - 0.5) * grown + (axis === 1 ? raised : 0)) * edge) as Vector;
  const placed = (raised: number, grown = 1) => (point: Vector) => turned(scaled(raised, grown)(point), turn).map((value, axis) => value + middle[axis]!) as Vector;
  const grey = (some: Vector[], place: (point: Vector) => Vector): { cube: Shape; rim?: Shape } => (hole ? cutOut(some, cubes, hole, place) : { cube: solid('cube', some, () => cubes, place) });
  const blocks = BLOCKS.map((each, index): Block => {
    const isLast = index === 7;
    const raised = isLast ? lift : 0;
    return {
      name: isLast ? 'block' : `cube${index + 1}`,
      middle: scaled(raised)(each.map((value) => value + 0.5) as Vector),
      shapes: isLast
        ? [solid('on', [each], () => orange, scaled(raised, scale), glows), solid('off', [each], () => off, scaled(raised, scale * 0.99))]
        : [join(grey([each], scaled(raised)))],
    };
  });
  const still = [solid('block', [last], () => orange, placed(lift, scale))];
  const whole = grey(BLOCKS.slice(0, 7), placed(0));
  if (!alone) still.unshift(whole.cube);
  return { middle, turn, edge, alone, blocks: alone ? blocks.slice(7) : blocks, still, ...(whole.rim && { rim: whole.rim }) };
}

/**
 * The ground as one piece. It is a bit bigger than the picture, and lower where it would hide the text from the front.
 * `low` is the lower end of the text there.
 */
function buildGround({ ground: land, left, top, w, h }: Scene, colours: ReturnType<typeof palette>, world: (x: number, y: number) => Vector, unit: number, low?: number) {
  const { s, fx, fy, reach, dim, top: start, hole } = land!;
  const edge = (s * unit) / Math.cos(ANGLE);
  const origin = world(fx, fy);
  const [dx, dy] = [s * Math.cos(Math.PI / 6), s / 2];
  const room = 2 * s;
  const columns: { a: number; b: number; up: number; faces: Faces }[] = [];
  const count = Math.ceil(w / dx + h / dy) + 6;
  for (let a = -count; a <= count; a++)
    for (let b = -count; b <= count; b++) {
      const [x, y] = [fx + (a - b) * dx, fy + (a + b) * dy];
      if (x < left - room || x > left + w + room || y < Math.max(top - room, start) || y > top + h + room) continue;
      const near = Math.max(Math.abs(a), Math.abs(b));
      let up = near === 0 && hole ? 0 : 1 + (near <= 1 ? 0 : height(a, b));
      if (low !== undefined) {
        const front = ((a + b) * edge) / Math.SQRT2;
        if (front > -edge) up = Math.min(up, Math.floor((low - origin[1] + Math.max(0, front) * Math.tan(ANGLE)) / edge - 0.2));
      }
      columns.push({ a, b, up, faces: colours.ground(Math.hypot(x - fx, (y - (up - 1) * s - fy) * 1.25) / reach, dim) });
    }
  const bottom = Math.min(...columns.map(({ up }) => up)) - 1;
  const known = new Map(columns.map((column) => [`${-1 - column.a},${-1 - column.b}`, column.faces]));
  const blocks = columns.flatMap(({ a, b, up }) => Array.from({ length: up - bottom }, (_, index): Vector => [-1 - a, bottom + index, -1 - b]));
  return solid('ground', blocks, ([x, , z]) => known.get(`${x},${z}`)!, (point) => turned(point).map((value, axis) => value * edge + origin[axis]!) as Vector);
}

const inPlace = BLOCKS.map(() => ({ y: 0, opacity: 1 }));

/** One picture as a model. A block of its cube is 15 units, like in the first title made for Blockbench. */
export function buildModel(scene: Scene, inks: Inks): Model {
  const { left, top, w, h, page, parts, cube, ground, letters, eye } = scene;
  const colours = palette(inks, page, cube?.alone);
  const real = cube && (cube.k * 40) / Math.cos(ANGLE);
  const unit = real ? 15 / real : 1;
  // the ground is seen from above in the picture, so what stands on it must be higher to look the same
  const stretch = ground ? 1 / Math.cos(ANGLE) : 1;
  const world = (x: number, y: number, z = 0): Vector => [-(x - left - w / 2) * unit, -(y - top - h / 2) * unit * stretch, z];
  const groups: Model['groups'] = [];

  // pictures with a background stand in front of a board, with enough room for the cube to turn
  const hasBoard = page !== '' && !ground && parts.length > 0;
  const board = real ? real * unit * 1.9 : 0;
  let low: number | undefined;
  // the turning point is between the board and what is in front of it
  const pivot = hasBoard ? board * 0.75 : 0;
  const pitch = ground || !parts.length ? ANGLE : 0;
  /** A place as the viewer sees it, from the middle of the picture in its units: right, down and away from them. */
  const inView = (right: number, down: number, away: number): Vector => {
    const [up, near] = [-down * unit, -away * unit];
    return [-right * unit, up * Math.cos(pitch) + near * Math.sin(pitch), up * Math.sin(pitch) - near * Math.cos(pitch) - pivot];
  };
  for (const { name, paint, thick, shapes, at } of parts) {
    const all = shapes.flatMap(sortOutlines);
    const ys = all.flat(2).map(([, y]) => y);
    const [high, end] = [Math.min(...ys), Math.max(...ys)];
    const isFlat = name === 'line' || name === 'screw';
    const front = isFlat ? board / unit - thick : -thick / 2;
    const place = ([x, y]: Point, back: number): Vector => {
      if (!at) return inView(x - left - w / 2, y - top - h / 2, front + back * thick);
      const point: Vector = [-x, -y, (back - 0.5) * thick];
      const [right, up, near] = inks.use === 'print' ? [x, -y, -point[2]] : (LETTERS_SEEN.map((axis) => dot(point, axis)) as Vector);
      return inView(at[0] - left - w / 2 + right, at[1] - top - h / 2 - up, -near);
    };
    if (ground) low = Math.min(low ?? Infinity, world(0, (at?.[1] ?? 0) + end + (at ? thick / 2 : 0))[1]);
    groups.push({ name, shapes: all.map((outlines, index) => thicken(all.length > 1 ? `${name}${index + 1}` : name, outlines, place, colours.paint(paint), [high, end], inks.glows && letters === '3d' && (paint === 'first' || paint === 'second') ? { thick, ...colours.rim(paint) } : undefined)) });
  }
  if (hasBoard) {
    const { front, side } = colours.board(page);
    const corners: Point[] = [[left, top], [left + w, top], [left + w, top + h], [left, top + h]];
    const thick = Math.max(w, h) * 0.02 * unit;
    groups.unshift({ name: 'board', shapes: [thicken('board', [corners], ([x, y], back) => world(x, y, board - pivot + back * thick), { front: [front, front], side: () => side }, [top, top + h])] });
  }
  if (ground) groups.unshift({ name: 'ground', shapes: [buildGround(scene, colours, world, unit, low)] });

  const movements: Movement[] = [];
  const middle = cube && world(cube.x, cube.y, -pivot);
  if (cube) {
    const look = { grey: colours.off, block: colours.block, hot: colours.hot };
    const play = (show: Show) => (time: number) => build(time, look, show);
    const still = build(0.01, look, { ...WHOLE, start: 0 });
    movements.push({ name: 'float', long: FLOAT, at: (time) => ({ ...still, blocks: inPlace, down: floating(time), colours: colours.block }) });
    const show = cube.alone ? inHole((LIFT + 0.9) * 40) : WHOLE;
    movements.push({ name: 'build', long: show.long, at: play(show) });
    if (parts.length === 0 && !cube.alone) movements.push({ name: 'loading', long: FALLING.long, at: play(FALLING) });
  }
  return {
    groups,
    ...(cube && { cube: buildCube(colours, middle!, 15, cube.alone, inks.glows, pitch || inks.use === 'print' ? TURN : eye && !inks.use ? towards(LEANING, middle!, eye * unit) : LEANING) }),
    turnsAround: !parts.length && !ground && !inks.onlyOne,
    movements,
    w: w * unit,
    h: h * unit,
    background: page ? colours[page] : '',
    pitch: (pitch * 180) / Math.PI,
    ...(eye && { eye: eye * unit }),
  };
}

/** Faces with more corners as triangles, each corner with its place and colour. */
export const trianglesOf = ({ points, faces }: Shape) =>
  faces.flatMap((face) =>
    face.at.slice(2).map((_, index) => [0, index + 1, index + 2].map((corner) => ({ point: points[face.at[corner]!]!, colour: face.end ? mix(face.colour, face.end, face.shares![corner]!) : face.colour, face, corner }))),
  );
