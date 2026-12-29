// How the logo moves and how colours are mixed, for the pictures (branding/make.mjs) and the 3D view of the brand page.
// branding/make.mjs runs this without a build, so only types may be added to plain JavaScript here.

export type Rgb = [number, number, number];
/** The colours of a block's top, left and right side. */
export type Faces = [string, string, string];
type Curve = (share: number) => number;
type Key<Value> = [time: number, value: Value, how?: Curve];

export const round = (value: number, digits = 2) => Number(value.toFixed(digits));
export const rgb = (colour: string) => [1, 3, 5].map((at) => Number.parseInt(colour.slice(at, at + 2), 16)) as Rgb;
export const hex = (parts: number[]) => `#${parts.map((part) => Math.round(part).toString(16).padStart(2, '0')).join('')}`;
/** The colour between two others: 0 is the first, 1 the second. */
export const mix = (a: string, b: string, t: number) => hex(rgb(a).map((part, index) => part + (rgb(b)[index]! - part) * t));

const bezier = (t: number, a: number, b: number) => 3 * a * t * (1 - t) ** 2 + 3 * b * t * t * (1 - t) + t ** 3;

/** Like cubic-bezier() in CSS. */
const curve = (x1: number, y1: number, x2: number, y2: number): Curve => (x) => {
  let [low, high] = [0, 1];
  for (let step = 0; step < 30; step++) {
    const middle = (low + high) / 2;
    if (bezier(middle, x1, x2) < x) low = middle;
    else high = middle;
  }
  return bezier(low, y1, y2);
};
const ease = curve(0.25, 0.1, 0.25, 1);
const easeIn = curve(0.42, 0, 1, 1);
const easeOut = curve(0, 0, 0.58, 1);
/** Between [time, value, curve to the next] like @keyframes. Before the first and after the last, their value stays. */
function frames(list: Key<number>[], time: number): number;
function frames(list: Key<string>[], time: number): string;
function frames(list: Key<number | string>[], time: number) {
  const next = list.findIndex(([start]) => start > time);
  if (next === 0) return list[0]![1];
  if (next < 0) return list.at(-1)![1];
  const [start, from, how = ease] = list[next - 1]!;
  const [end, to] = list[next]!;
  const t = how((time - start) / (end - start));
  return typeof from === 'string' ? mix(from, to as string, t) : from + ((to as number) - from) * t;
}

export const FLOAT = 4.8;
export const FLOAT_HEIGHT = 3;
/** How far the block is below its highest place. */
export const floating = (time: number) => (FLOAT_HEIGHT * (1 - Math.cos((2 * Math.PI * time) / FLOAT))) / 2;

// The same movements as on the home page (website/src/components/BlockShow.css), as one loop: the block floats, its light fails,
// it sinks, the blocks fly off, and everything builds up again.
export const OFF = FLOAT;
const FLY = OFF + 1.35;
const DROP = OFF + 3;
export const BUILD = DROP + 3.76;
/** Which movement: where in the loop it starts, how long it is, and how far the block rises. */
export type Show = { start: number; long: number; lift: number; alone?: boolean; falls?: boolean };
/** The colours the blocks have on their way. */
export type BlockLook = { grey: Faces; block: Faces; hot: [[string, string], [string, string], [string, string]] };
/** One moment: how far each block is above (negative) its place, in 40ths of a block, and how far the last one is below its highest. */
export type Moment = {
  blocks: { y: number; opacity: number }[];
  down: number;
  colours: Faces;
  strength: number;
  glow: { opacity: number; scale: number };
  beam: { opacity: number; x: number; y: number };
};

/** Starts shortly before the blocks fall, when there is nothing. The block rises by "lift". */
export const WHOLE: Show = { start: DROP - 0.16, long: BUILD, lift: 22 };
/** For pictures where the ground stays: starts with the block switched off in its hole. */
export const inHole = (lift: number): Show => ({ start: DROP + 0.55, long: round(BUILD - DROP - 0.55 + OFF + 1.9), lift, alone: true });
const fall = curve(0.45, 0, 0.8, 0.7);
/** How a block falls into its place, from 0 to 1. */
const drop = (t: number) => ({
  y: frames([[0, -80, fall], [0.75, 0, easeOut], [0.87, -1.5, easeIn], [1, 0]], t),
  opacity: frames([[0, 0, fall], [0.25, 1]], t),
});

/** The loading animation: the blocks fall, the middle one rises, and all fall through the ground. */
export const FALLING: Show = { start: 0, long: 2.84, lift: 22, falls: true };
/** One moment of it. The launcher draws the same, see gui/components/LoadingIcon.java. */
function falling(time: number, look: BlockLook, { lift }: Show): Moment {
  const part = (start: number, long: number) => Math.max(0, Math.min(1, (time - start) / long));
  const t = part(0.98, 0.5);
  const rise = t * t * (3 - 2 * t);
  const blocks = Array.from({ length: 8 }, (_, index) => {
    const [into, out] = [part(index * 0.07, 0.4), part(2 + index * 0.05, 0.4)];
    return { y: -80 * (1 - into * into) + 90 * out * out, opacity: Math.min(1, into * 3) * (1 - out) };
  });
  const none = { opacity: 0, scale: 1, x: 1, y: 1 };
  return { blocks, down: lift * (1 - rise), colours: look.block.map((orange, face) => mix(look.grey[face]!, orange, rise)) as Faces, strength: 0.35 + 0.65 * rise, glow: none, beam: none };
}

/** Where everything is at one moment of the loop, and in which colour. Times are in seconds. */
export function build(played: number, look: BlockLook, show: Show): Moment {
  if (show.falls) return falling(played, look, show);
  const { start, lift, alone } = show;
  const time = (played + start) % BUILD;
  const blocks = Array.from({ length: 8 }, (_, index) => {
    if (alone) return { y: 0, opacity: 1 };
    const wait = index * 0.09;
    return time < DROP ? drop(1 - (time - FLY - 0.63 + wait) / 0.5) : drop((time - DROP - wait) / 0.5);
  });
  const down =
    time < OFF
      ? floating(time)
      : frames([[OFF, 0], [OFF + 0.45, 0, curve(0.55, 0, 0.9, 0.7)], [OFF + 0.8, lift, easeOut], [OFF + 0.9, lift - 1.5, easeIn], [OFF + 1, lift], [DROP + 1.7, lift, curve(0.55, 0, 0.1, 1)], [DROP + 3.4, 0]], time);
  const colours = look.block.map((orange, face) => {
    const grey = look.grey[face]!;
    const [hot, bright] = look.hot[face]!;
    const [on, long] = [DROP + 1.35, 1.6];
    return frames([[OFF, orange], [OFF + 0.21, mix(orange, grey, 0.65)], [OFF + 0.34, mix(orange, grey, 0.3)], [OFF + 0.75, grey], [on, grey, easeIn], [on + 0.38 * long, hot], [on + 0.52 * long, bright, easeOut], [on + long, orange]], time);
  }) as Faces;
  const [glow, beam] = [DROP + 1.35, DROP + 2];
  return {
    blocks,
    down,
    colours,
    // the block of the logo in one colour can't turn grey, so it gets weaker
    strength: frames([[OFF, 1], [OFF + 0.21, 0.55], [OFF + 0.34, 0.8], [OFF + 0.75, 0.35], [glow, 0.35, easeIn], [glow + 0.8, 1]], time),
    glow: { opacity: frames([[glow, 0], [glow + 0.96, 0.65], [glow + 2.4, 0]], time), scale: frames([[glow, 0.5], [glow + 0.96, 1.1]], time) },
    beam: {
      opacity: time < beam ? 0 : frames([[beam, 0.6, curve(0.2, 0.6, 0.3, 1)], [beam + 0.49, 0.55], [beam + 1.4, 0]], time),
      x: frames([[beam + 0.49, 1], [beam + 1.4, 0.6]], time),
      y: frames([[beam, 0.001, curve(0.2, 0.6, 0.3, 1)], [beam + 0.49, 0.85]], time),
    },
  };
}
