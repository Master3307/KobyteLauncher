// The glowing surface of the orange block and of the 3D letters, when it is switched on: light in clouds, darker edges, and rows of
// small signs, which are our own. It is only a brightness from 0 to 1 for each pixel, so it fits every colour.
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

/** How many signs are in a row. */
export const SIGNS = 12;
/** Small signs from a few straight strokes on three by three points. The distance to the closest stroke, for a place in a sign. */
function signs(random: () => number) {
  const all = Array.from({ length: SIGNS * SIGNS }, () => {
    const strokes: [number, number, number, number][] = [];
    let [x, y] = [Math.floor(random() * 3), Math.floor(random() * 2) * 2];
    for (let count = 3 + Math.floor(random() * 3); count > 0; count--) {
      const isAcross = random() < 0.5;
      const [toX, toY] = isAcross ? [(x + 1 + Math.floor(random() * 2)) % 3, y] : [x, (y + 1 + Math.floor(random() * 2)) % 3];
      strokes.push([x, y, toX, toY]);
      [x, y] = [toX, toY];
    }
    return strokes.map((stroke) => stroke.map((part) => 0.22 + part * 0.28) as typeof stroke);
  });
  return (x: number, y: number) => {
    const [px, py] = [x * SIGNS, y * SIGNS];
    const strokes = all[(Math.floor(py) % SIGNS) * SIGNS + (Math.floor(px) % SIGNS)]!;
    const [dx, dy] = [px % 1, py % 1];
    // they only go straight, so the closest place of each is easy to find
    return Math.min(...strokes.map(([ax, ay, bx, by]) => Math.max(Math.abs(dx - Math.min(Math.max(dx, Math.min(ax, bx)), Math.max(ax, bx))), Math.abs(dy - Math.min(Math.max(dy, Math.min(ay, by)), Math.max(ay, by))))));
  };
}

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
  const layer = (value: (x: number, y: number) => number) => Float32Array.from({ length: size * size }, (_, index) => limit(value(((index % size) + 0.5) / size, (Math.floor(index / size) + 0.5) / size)));
  const ground = (seed: number, isBlock: boolean) => {
    const random = dice(seed);
    const [warpX, warpY] = [clouds(random, 3, 3), clouds(random, 3, 3)];
    const [wide, fine, grain] = [clouds(random, 2, 4), clouds(random, 5, 4), clouds(random, 48, 2)];
    return layer((x, y) => {
      const [wx, wy] = [x + warpX(x, y) * 0.07, y + warpY(x, y) * 0.07];
      const inside = isBlock ? insideOf(x, y) : INSIDE;
      const cloud = 0.5 + wide(wx, wy) * 0.42 + fine(wx, wy) * 0.2;
      return 0.34 + 0.15 * inside + 0.24 * cloud * (0.2 + 0.8 * inside) + (grain(x, y) + grain(y * 0.5 + 0.3, x * 2)) * 0.012 - (isBlock ? (1 - smooth(0, 0.012, Math.min(x, y, 1 - x, 1 - y))) * 0.06 : 0);
    });
  };
  const random = dice(12);
  const [warpX, warpY, wide, spots] = [clouds(random, 3, 3), clouds(random, 3, 3), clouds(random, 2, 4), clouds(random, 5, 3)];
  const flow = layer((x, y) => {
    const [wx, wy] = [x + warpX(x, y) * 0.09, y + warpY(x, y) * 0.09];
    return 0.5 + wide(wx, wy) * 0.36 + spots(wx, wy) * 0.26;
  });
  const sign = signs(dice(6));
  return [ground(6, true), ground(31, false), layer((x, y) => sign(x, y) * 2), flow];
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
const part = (value: number) => value - Math.floor(value);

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
    // each sign comes and goes at its own time, and is another one when it comes back
    const [cx, cy] = [x, y].map((value) => Math.floor(part(value) * SIGNS)) as [number, number];
    const start = part(cx * 0.618 + cy * 0.7549 + cx * cy * 0.137);
    const often = 2 + (Math.floor(start * 37) % 3);
    const turn = often * share + start;
    const which = Math.floor(turn) % often;
    const strength = Math.sin(Math.PI * part(turn)) ** 4 * (on === 'block' ? smooth(0.72, 0.1, Math.hypot((cx + 0.5) / SIGNS - 0.5, (cy + 0.5) / SIGNS - 0.5)) : 0.6);
    const [ix, iy] = [part(x * SIGNS), part(y * SIGNS)];
    const away = read('signs', (((cx * 5 + cy * 3 + which * 7) % SIGNS) + ix) / SIGNS, (((cx * 2 + cy * 7 + which * 5) % SIGNS) + iy) / SIGNS) / 2;
    const field = 1 - smooth(0.4, 0.47, Math.max(Math.abs(ix - 0.5), Math.abs(iy - 0.5)));
    // a shade beside the strokes, as if they were cut into it
    const sign = (1 - smooth(0.045, 0.085, away)) * 0.4 + field * 0.05 - (1 - smooth(0, 0.05, Math.abs(away - 0.12))) * 0.07;
    return limit(read(on, x, y) + (on === 'block' ? insideOf(x, y) : INSIDE) * hot + sign * strength);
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
