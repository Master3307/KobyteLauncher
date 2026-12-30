// The glowing surface of the orange block and of the 3D letters, when it is switched on: light in clouds and soft streaks, blurred
// shapes deep in it, darker corners, white dust, and thin raised lines that make small signs, which are our own. It is only a
// brightness from 0 to 1 for each pixel, so it fits every colour.
// In moving pictures it is alive: the light flows, and the signs come, go and change.
type Rgb = [number, number, number];

/** Random numbers that are the same every time, so that a picture and its model look the same. */
function dice(seed: number) {
  let state = seed;
  return () => {
    state = (state + 0x6d2b79f5) | 0;
    let mixed = Math.imul(state ^ (state >>> 15), 1 | state);
    mixed = (mixed + Math.imul(mixed ^ (mixed >>> 7), 61 | mixed)) ^ mixed;
    return ((mixed ^ (mixed >>> 14)) >>> 0) / 4294967296;
  };
}
const limit = (value: number) => Math.min(1, Math.max(0, value));
/** 0 up to `from`, 1 at `to`, and soft in between. It also works backwards. */
const smooth = (from: number, to: number, value: number) => {
  const share = limit((value - from) / (to - from));
  return share * share * (3 - 2 * share);
};

/** Soft random hills between -1 and 1. They repeat after 1, `cells` times finer than that. */
function hills(random: () => number, cells: number) {
  const slopes = Array.from({ length: cells * cells }, () => {
    const angle = random() * 2 * Math.PI;
    return [Math.cos(angle), Math.sin(angle)] as const;
  });
  return (x: number, y: number) => {
    const [px, py] = [x * cells, y * cells];
    const [cx, cy] = [Math.floor(px), Math.floor(py)];
    const [dx, dy] = [px - cx, py - cy];
    const corner = (ox: number, oy: number) => {
      const [sx, sy] = slopes[((((cy + oy) % cells) + cells) % cells) * cells + ((((cx + ox) % cells) + cells) % cells)]!;
      return sx * (dx - ox) + sy * (dy - oy);
    };
    const [ex, ey] = [dx, dy].map((part) => part * part * part * (part * (part * 6 - 15) + 10)) as [number, number];
    const top = corner(0, 0) + (corner(1, 0) - corner(0, 0)) * ex;
    return (top + (corner(0, 1) + (corner(1, 1) - corner(0, 1)) * ex - top) * ey) * 1.45;
  };
}
/** Hills with finer ones on them. */
function clouds(random: () => number, cells: number, levels: number) {
  const all = Array.from({ length: levels }, (_, level) => hills(random, cells << level));
  return (x: number, y: number) => all.reduce((sum, hill, level) => sum + hill(x, y) / 2 ** level, 0);
}

type Line = [number, number, number, number];
/** The shapes of our signs, in a square from -1 to 1. Half of them are only a few lines, or it would look like writing. */
function drawSign(random: () => number): Line[] {
  const pick = (from: number, to: number) => from + random() * (to - from);
  const kind = random();
  if (kind < 0.16) {
    // a frame that is open on one side, with something in it
    const open = pick(-0.2, 0.7);
    const inner: Line[] = random() < 0.5 ? [[-0.25, 0, 0.35, 0]] : [[0, -0.35, 0, 0.2], [0, 0.2, 0.35, 0.2]];
    return [[-1, -1, 1, -1], [-1, -1, -1, 1], [-1, 1, open, 1], [1, -1, 1, pick(0.1, 0.8)], ...inner];
  }
  if (kind < 0.3) return [[-1, -0.5, 1, -0.5], [-1, 0, pick(0.2, 1), 0], [pick(-1, -0.3), 0.5, 1, 0.5]];
  if (kind < 0.46) return [[-1, -1, -1, 1], [-1, 1, pick(0, 1), 1], [-0.35, -0.6, -0.35, 0.35], [-0.35, 0.35, pick(0.2, 0.9), 0.35]];
  if (kind < 0.6) return [[-1, 1, -0.3, -0.7], [-0.3, -0.7, 0.9, -0.7], [0.1, 0.1, 0.8, 0.8]];
  if (kind < 0.74) return [[-1, -1, 0.4, -1], [0.4, -1, 1, -0.4], [1, -0.4, 1, 0.9], [-0.4, -0.2, 0.3, 0.5]];
  return random() < 0.5 ? [[-1, 0, 1, 0]] : [[-1, 0.3, 1, 0.3], [pick(-0.6, 0.2), -0.4, 1, -0.4]];
}
/** Lines of signs in all sizes, scattered but next to each other. `sizes` are the smallest and the biggest. */
function scatter(random: () => number, sizes: readonly [number, number], tries: number) {
  const signs: { x: number; y: number; size: number; lines: Line[] }[] = [];
  for (let count = 0; count < tries; count++) {
    const [x, y, size] = [random(), random(), sizes[0] + random() ** 2 * (sizes[1] - sizes[0])];
    const isFree = signs.every((sign) => Math.max(...[sign.x - x, sign.y - y].map((away) => Math.abs(away - Math.round(away)))) > (sign.size + size) * 1.06);
    if (!isFree) continue;
    // straight, or on its corner, and turned a little less than it seems
    const angle = (Math.floor(random() * 4) * Math.PI) / 2 + (random() < 0.15 ? Math.PI / 4 : 0);
    const [across, along] = [Math.cos(angle) * size, Math.sin(angle) * size];
    const turn = (px: number, py: number) => [x + px * across - py * along, y + px * along + py * across] as const;
    signs.push({ x, y, size, lines: drawSign(random).map(([ax, ay, bx, by]) => [...turn(ax, ay), ...turn(bx, by)]) });
  }
  return signs.flatMap(({ lines }) => lines);
}
/**
 * How far the closest line is from each pixel, up to `reach`. It can be laid next to itself. If they are varied, some lines seem a
 * little further away than they are, which makes them thinner and weaker.
 */
function distances(lines: Line[], reach: number, isVaried = false) {
  const size = SURFACE;
  const result = new Float32Array(size * size).fill(reach);
  for (const [ax, ay, bx, by] of lines) {
    const further = isVaried ? 0.004 * smooth(-0.6, 0.9, Math.sin(ax * 41 + ay * 67)) : 0;
    const [dx, dy] = [bx - ax, by - ay];
    const [left, right, top, low] = [Math.min(ax, bx) - reach, Math.max(ax, bx) + reach, Math.min(ay, by) - reach, Math.max(ay, by) + reach].map((side) => Math.round(side * size)) as Line;
    for (let row = top; row <= low; row++)
      for (let column = left; column <= right; column++) {
        const [px, py] = [(column + 0.5) / size - ax, (row + 0.5) / size - ay];
        const share = limit((px * dx + py * dy) / (dx * dx + dy * dy));
        const index = ((row + size) % size) * size + ((column + size) % size);
        result[index] = Math.min(result[index]!, Math.hypot(px - share * dx, py - share * dy) + further);
      }
  }
  return result;
}
/** White dust: single grains and small clumps. On the block, most of it is near the edges. */
function dust(random: () => number, count: number, isBlock: boolean) {
  const size = SURFACE;
  const result = new Float32Array(size * size);
  const grain = (x: number, y: number, radius: number, strength: number) => {
    const wide = Math.ceil(radius * size) + 1;
    const [column, row] = [Math.floor(x * size), Math.floor(y * size)];
    for (let dy = -wide; dy <= wide; dy++)
      for (let dx = -wide; dx <= wide; dx++) {
        const [px, py] = [column + dx, row + dy];
        if (isBlock && (px < 0 || py < 0 || px >= size || py >= size)) continue;
        const index = ((py + size) % size) * size + ((px + size) % size);
        const away = Math.hypot((px + 0.5) / size - x, (py + 0.5) / size - y);
        result[index] = Math.max(result[index]!, (1 - smooth(radius * 0.45, radius * 1.1, away)) * strength);
      }
  };
  for (let done = 0; done < count; ) {
    const [x, y] = [random(), random()];
    if (isBlock && random() > 0.12 + 0.88 * smooth(0.34, 0.03, Math.min(x, y, 1 - x, 1 - y))) continue;
    done++;
    const isClump = random() < 0.16;
    const grains = isClump ? 4 + Math.floor(random() * 6) : 1;
    for (let each = 0; each < grains; each++) {
      const [angle, away] = [random() * 2 * Math.PI, isClump ? random() ** 2 * 0.022 : 0];
      grain(x + Math.cos(angle) * away, y + Math.sin(angle) * away, 0.0016 + random() ** 3 * (isClump ? 0.0055 : 0.004), 0.35 + random() * 0.65);
    }
  }
  return result;
}

/** How far around a line its distance is known, compared to the whole surface. */
export const NEAR = 1 / 16;

/** The size of each layer in surface.webp, where they are next to each other. */
export const SURFACE = 512;
/** The same for still.bin, which has a side of the block and the letters below it. */
export const STILL = 256;
/** The ground of a side of the block, the one of letters, how far each place is from the strokes of its sign, and the light that flows. */
export const LAYERS = ['block', 'letters', 'signs', 'flow'] as const;
/** How close to the middle of a side: at its edges, the light doesn't flow. Letters have none. */
const insideOf = (x: number, y: number) => smooth(0, 0.38, Math.min(x, y, 1 - x, 1 - y)) * (1 - 0.5 * smooth(0.12, 0.68, Math.hypot(x - 0.5, y - 0.52)));
const INSIDE = 0.62;

/** Draws the layers for branding/make.mjs, which takes seconds. All but the one of the block can be laid next to themselves. */
export function energy() {
  const size = SURFACE;
  const layer = (value: (x: number, y: number, index: number) => number) => Float32Array.from({ length: size * size }, (_, index) => limit(value(((index % size) + 0.5) / size, (Math.floor(index / size) + 0.5) / size, index)));
  const ground = (seed: number, isBlock: boolean) => {
    const random = dice(seed);
    const [warpX, warpY] = [clouds(random, 3, 3), clouds(random, 3, 3)];
    const [wide, fine, grain] = [clouds(random, 2, 4), clouds(random, 5, 4), clouds(random, 48, 2)];
    const [bend, streaks, thin] = [clouds(random, 2, 2), clouds(random, 4, 2), clouds(random, 9, 2)];
    const plates = Array.from({ length: isBlock ? 5 : 0 }, () => ({ angle: random() * Math.PI, at: 0.25 + random() * 0.5, strength: 0.012 + random() * 0.014 }));
    // signs that are out of focus, as if they were deeper in it
    const deep = distances(scatter(random, [0.07, 0.13], 400), 0.05);
    const grains = dust(random, isBlock ? 230 : 70, isBlock);
    return layer((x, y, index) => {
      const [wx, wy] = [x + warpX(x, y) * 0.07, y + warpY(x, y) * 0.07];
      const edge = Math.min(x, y, 1 - x, 1 - y);
      const inside = isBlock ? insideOf(x, y) : INSIDE;
      const cloud = 0.5 + wide(wx, wy) * 0.42 + fine(wx, wy) * 0.2;
      // like feathers: the ridges of hills that are pulled long, and bent
      const [bx, by] = [x + bend(x, y) * 0.16, y + bend(y, x) * 0.16];
      const feather = (1 - Math.min(1, Math.abs(streaks(bx, by) * 1.9))) ** 5 * smooth(-0.35, 0.5, fine(wy, wx)) + (1 - Math.min(1, Math.abs(thin(by, bx) * 2))) ** 6 * 0.45;
      const blurred = (1 - smooth(0, 0.032, deep[index]!)) * smooth(-0.1, 0.55, wide(wy, wx));
      const plate = plates.reduce((sum, { angle, at, strength }) => sum + (x * Math.cos(angle) + y * Math.sin(angle) > at ? strength : -strength), 0);
      const corner = isBlock ? smooth(0.42, 0, Math.hypot(Math.min(x, 1 - x), Math.min(y, 1 - y))) * 0.03 : 0;
      const rim = isBlock ? (1 - smooth(0.003, 0.011, edge)) * 0.13 : 0;
      const light = 0.335 + 0.16 * inside + (0.21 * cloud + 0.15 * feather + 0.11 * blurred) * (0.25 + 0.75 * inside) + (grain(x, y) + grain(y * 0.5 + 0.3, x * 2)) * 0.012 + plate - corner + rim;
      return light + (1 - light) * grains[index]!;
    });
  };
  const random = dice(12);
  const [warpX, warpY, wide, spots] = [clouds(random, 3, 3), clouds(random, 3, 3), clouds(random, 2, 4), clouds(random, 5, 3)];
  const flow = layer((x, y) => {
    const [wx, wy] = [x + warpX(x, y) * 0.09, y + warpY(x, y) * 0.09];
    return 0.5 + wide(wx, wy) * 0.36 + spots(wx, wy) * 0.26;
  });
  const lines = distances(scatter(dice(6), [0.03, 0.09], 6000), NEAR, true);
  return [ground(6, true), ground(31, false), layer((_x, _y, index) => lines[index]! / NEAR), flow];
}

/** The space of the logo's picture (BlockMark.tsx). */
export const BLOCK = [-74, -106, 148, 194] as const;
/** Where the block is in there when nothing moves it. */
export const LIFT = -22;
/**
 * The corners of its three sides: where they are, where on the surface, and which corner of that is in front. The surface lies on them
 * as in the pictures of the brand page (PLACES in glow.ts).
 */
export const SIDES = [
  { front: 2, corners: [[0, -40], [34.64, -20], [0, 0], [-34.64, -20]] },
  { front: 0, corners: [[0, 0], [0, 40], [-34.64, 20], [-34.64, -20]] },
  { front: 3, corners: [[0, 40], [34.64, 20], [34.64, -20], [0, 0]] },
];

/** How big the surface is on letters, compared to their height. */
export const GLOW_SIZE = 1.6;
/** The fronts of dark letters have a rim in the accent colour, in three steps: how far in each one goes, compared to their height, and how strong the colour is there. The K is so narrow in its middle that more than 0.037 would cross itself. */
export const RIM = [[0.01, 0.58], [0.022, 0.44], [0.035, 0.25]] as const;
/** If letters are dark enough for that. On all others, it makes them look dirty. */
export const hasRim = (letters: Rgb) => Math.max(...letters) < 60;

/** After this many seconds, the surface is as it was at first. */
export const LOOP = 14;
/** How bright the surface is at a place and a moment: `block` between 0 and 1, and `letters` anywhere, because it repeats. */
export type Light = (on: 'block' | 'letters', x: number, y: number, time?: number) => number;

/** Reads the surface from the brightness of its pixels. src/brand3d/shader.ts does the same on the graphics card: change both together. */
export function lightFrom(pixels: ArrayLike<number>): Light {
  const read = (layer: (typeof LAYERS)[number], x: number, y: number) => {
    const place = (value: number) => (layer === 'block' ? Math.min(SURFACE - 1, Math.max(0, Math.floor(value * SURFACE))) : ((Math.floor(value * SURFACE) % SURFACE) + SURFACE) % SURFACE);
    return pixels[place(y) * LAYERS.length * SURFACE + LAYERS.indexOf(layer) * SURFACE + place(x)]! / 255;
  };
  return (on, x, y, time = 0) => {
    const share = time / LOOP;
    // two layers that go past each other and sway, so the shape of the light changes all the time
    const [sx, sy] = [x + 0.04 * Math.sin(2 * Math.PI * (y + 2 * share)), y + 0.04 * Math.sin(2 * Math.PI * (x + 3 * share))];
    const flow = (read('flow', sx, sy + share) + read('flow', sy + 0.37 - share, sx + 0.21)) / 2;
    const hot = smooth(0.42, 0.8, flow) * 0.2 + smooth(0.62, 0.86, flow) * 0.05;
    // two sets of signs: where the light passes, one goes dark and the other one lights up
    const phase = 2 * Math.PI * (share + 1.6 * read('flow', x, y) + 0.5 * (x + y));
    const near = on === 'block' ? 0.35 + 0.65 * insideOf(x, y) : 0.5;
    let sign = 0;
    for (const [set, px, py] of [[1, x, y], [-1, y + 0.37, x + 0.61]] as const) {
      const [line, beside] = [0, 0.007].map((by) => 1 - smooth(0.0028, 0.0074, read('signs', px - by, py - by) * NEAR)) as [number, number];
      // a shade beside the lines, as if they were raised
      sign += (line * 0.4 - beside * (1 - line) * 0.08) * smooth(-0.05, 0.85, set * Math.sin(phase));
    }
    return limit(read(on, x, y) + (on === 'block' ? insideOf(x, y) : INSIDE) * hot + sign * near);
  };
}

/** A colour with this much light in it: at 0.5 it stays, darker below, and first stronger and then almost white above. */
export function lit(colour: Rgb, brightness: number): Rgb {
  // white can't get brighter, so there the clouds are a little darker instead, but not so much that it looks dirty
  const pale = Math.min(...colour) / 255;
  const light = brightness + (0.5 - brightness) * pale * 0.55 - pale * 0.08;
  const strength = light < 0.5 ? 0.72 + 0.56 * light : 1 + (light - 0.5) * 1.7;
  const white = smooth(0.72, 1.1, light) * 0.7;
  // it gets deeper more than darker: dark orange would be brown
  const deep = 1 + Math.max(0, 0.5 - light) * 1.4;
  return colour.map((shade) => {
    const own = Math.min(255, 255 * (shade / 255) ** deep * strength + (light > 0.5 ? (light - 0.5) * 50 : 0));
    return own + (255 - own) * white;
  }) as Rgb;
}
