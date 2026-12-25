// What a skin has where, and what can be changed on it. The same rules as in the launcher: SkinImage.java,
// SkinPainting.java and SkinEffects.java. Nothing here changes the pixels it gets, it returns new ones.
import type { Picture } from './png';

export type Pixels = Uint32Array<ArrayBuffer>;
export type Place = { x: number; y: number };
const SIZE = 64;
const at = (x: number, y: number) => y * SIZE + x;

/** Old skins only have a right leg and arm, which the game mirrors, part by part: from x, y, to x, y, width, height. */
const MIRRORED = [
  [4, 16, 20, 48, 4, 4], [8, 16, 24, 48, 4, 4], [0, 20, 24, 52, 4, 12], [4, 20, 20, 52, 4, 12],
  [8, 20, 16, 52, 4, 12], [12, 20, 28, 52, 4, 12], [44, 16, 36, 48, 4, 4], [48, 16, 40, 48, 4, 4],
  [40, 20, 40, 52, 4, 12], [44, 20, 36, 52, 4, 12], [48, 20, 32, 52, 4, 12], [52, 20, 44, 52, 4, 12],
] as const;

/** 64x64 with a left arm and leg, as the game shows it. */
export function toModern({ height, pixels }: Picture): Pixels {
  if (height === SIZE) return pixels;
  const modern = new Uint32Array(SIZE * SIZE);
  modern.set(pixels);
  for (const [fromX, fromY, toX, toY, w, h] of MIRRORED)
    for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) modern[at(toX + w - 1 - x, toY + y)] = pixels[at(fromX + x, fromY + y)]!;
  // old skins without a hat often have one solid colour there, which the game leaves away
  const hat = Array.from({ length: 16 * 32 }, (_, i) => at(32 + (i % 32), i >> 5));
  if (hat.every((i) => pixels[i]! >>> 24 >= 128)) for (const i of hat) modern[i] = 0;
  return modern;
}

/** Skins for slim arms leave the fourth column of the arm's back empty. */
export const isSlim = ({ height, pixels }: Picture) =>
  height === SIZE && Array.from({ length: 24 }, (_, i) => at(54 + (i % 2), 20 + (i >> 1))).every((i) => pixels[i]! >>> 24 === 0);

/** The boxes on a skin: u, v, width, height, depth. The first six are the inner layer, the third and fourth the arms. */
const BOXES = [
  [0, 0, 8, 8, 8], [16, 16, 8, 12, 4], [40, 16, 4, 12, 4], [32, 48, 4, 12, 4], [0, 16, 4, 12, 4], [16, 48, 4, 12, 4],
  [32, 0, 8, 8, 8], [16, 32, 8, 12, 4], [40, 32, 4, 12, 4], [48, 48, 4, 12, 4], [0, 32, 4, 12, 4], [0, 48, 4, 12, 4],
] as const;

/** For each pixel the number of its box, from 1. The game doesn't show those with 0, and mods keep data there. */
export function getBoxes(slim: boolean) {
  const boxes = new Uint8Array(SIZE * SIZE);
  BOXES.forEach(([u, v, width, h, d], i) => {
    const w = slim && (i % 6 === 2 || i % 6 === 3) ? 3 : width;
    for (let y = 0; y < d; y++) boxes.fill(i + 1, at(u + d, v + y), at(u + d + 2 * w, v + y));
    for (let y = d; y < d + h; y++) boxes.fill(i + 1, at(u, v + y), at(u + 2 * w + 2 * d, v + y));
  });
  return boxes;
}

/** A new skin starts with one grey player, a little darker from part to part. */
export function getBlank(): Pixels {
  const boxes = getBoxes(false);
  const greys = [0, 0xffc4c4c4, 0xff9a9a9a, 0xffb0b0b0, 0xffb0b0b0, 0xff868686, 0xff868686];
  return Uint32Array.from(boxes, (box) => greys[box] ?? 0);
}

/** Without gaps, also when the mouse was faster than its events. */
export function drawLine(pixels: Pixels, boxes: Uint8Array, from: Place, to: Place, colour: number) {
  const next = pixels.slice();
  const steps = Math.max(1, Math.abs(to.x - from.x), Math.abs(to.y - from.y));
  for (let i = 0; i <= steps; i++) {
    const place = at(from.x + Math.round(((to.x - from.x) * i) / steps), from.y + Math.round(((to.y - from.y) * i) / steps));
    if (boxes[place]) next[place] = colour;
  }
  return next;
}

/** Changes everything of the same colour around it, on the same part of the body. */
export function fill(pixels: Pixels, boxes: Uint8Array, { x, y }: Place, colour: number) {
  const next = pixels.slice();
  const old = pixels[at(x, y)];
  const box = boxes[at(x, y)];
  if (old === colour) return next;
  const open = [at(x, y)];
  for (let place = open.pop(); place !== undefined; place = open.pop())
    if (boxes[place] === box && next[place] === old) {
      next[place] = colour;
      if (place % SIZE < SIZE - 1) open.push(place + 1);
      if (place % SIZE > 0) open.push(place - 1);
      open.push(place + SIZE, place - SIZE);
    }
  return next;
}

// Blinking eyes and glowing pixels, as the mod Entity Texture Features reads them from unused places of a skin:
// https://github.com/Traben-0/Entity_Texture_Features/blob/master/.github/README-assets/SKIN_GUIDE.md

/** The numbers 1 to 8 are written as pixels in these colours. */
const NUMBERS = [0xffff00ff, 0xff00ffff, 0xffff0000, 0xff00ff00, 0xff7f4000, 0xff0000ff, 0xffff7f00, 0xffffff22];
/** The mod only looks at skins with this pattern: x, y, colour. */
const MARKER = [
  [1, 16, 0xffff0000], [0, 16, 0xff7f0000], [0, 17, 0xffff0000], [2, 16, 0xff00ff00], [3, 16, 0xff007f00], [3, 17, 0xff00ff00],
  [0, 18, 0xff0000ff], [0, 19, 0xff00007f], [1, 19, 0xff0000ff], [3, 18, 0xffffffff], [2, 19, 0xffffffff], [3, 19, 0xffffffff],
] as const;
/** The four pixels in the pattern. If one has the number 1, the box with its place has the glowing colours. */
const CHOICES = [at(1, 17), at(1, 18), at(2, 17), at(2, 18)];
const glowBox = (choice: number) => Array.from({ length: 64 }, (_, i) => at(56 + (i % 8), 16 + choice * 8 + (i >> 3)));
/** Where the closed eyes are, below the head's place. */
const EYES = { x: 12, y: 16 };

const getNumber = (colour: number) => NUMBERS.indexOf(colour) + 1;
/** The last pixel is only looked at by nobody. */
const hasEffects = (pixels: Pixels) => MARKER.slice(0, -1).every(([x, y, colour]) => pixels[at(x, y)] === colour);

function withMarker(pixels: Pixels) {
  const next = pixels.slice();
  if (!hasEffects(pixels)) {
    // what is at the places of the choices could otherwise be taken for some
    for (let y = 16; y < 20; y++) next.fill(0, at(52, y), at(56, y));
    for (const choice of CHOICES) next[choice] = 0;
  }
  for (const [x, y, colour] of MARKER) next[at(x, y)] = colour;
  return next;
}

/** Every pixel in one of these colours glows. */
export function getGlowing(pixels: Pixels) {
  const choice = hasEffects(pixels) ? CHOICES.findIndex((place) => getNumber(pixels[place]!) === 1) : -1;
  return new Set(choice < 0 ? [] : glowBox(choice).map((place) => pixels[place]!).filter((colour) => colour >>> 24));
}

/** Makes all pixels of this colour glow, or stop glowing. */
export function toggleGlow(pixels: Pixels, colour: number) {
  const colours = getGlowing(pixels);
  if (!colours.delete(colour)) colours.add(colour);
  const next = withMarker(pixels);
  const box = Math.max(0, CHOICES.findIndex((place) => getNumber(next[place]!) === 1));
  next[CHOICES[box]!] = colours.size ? NUMBERS[0]! : 0;
  const all = [...colours];
  glowBox(box).forEach((place, i) => (next[place] = all[i] ?? 0));
  return next;
}

/** The skin with closing and with closed eyes, or nothing if it doesn't blink. */
export function getBlinking(pixels: Pixels): Pixels[] {
  if (!hasEffects(pixels)) return [];
  const row = Math.max(1, getNumber(pixels[at(52, 19)]!));
  /** `hatX` is where the outer layer for it is */
  const withEyes = (x: number, y: number, height: number, first: number, hatX?: number) => {
    const frame = pixels.slice();
    for (let dy = 0; dy < height && first - 1 + dy < 8; dy++)
      for (let dx = 0; dx < 8; dx++) {
        frame[at(8 + dx, 7 + first + dy)] = pixels[at(x + dx, y + dy)]!;
        if (hatX !== undefined) frame[at(40 + dx, 7 + first + dy)] = pixels[at(hatX + dx, y + dy)]!;
      }
    return frame;
  };
  const closed = withEyes(0, 0, 8, 1, 32);
  switch (getNumber(pixels[at(52, 16)]!)) {
    case 1: return [closed];
    case 2: return [withEyes(24, 0, 8, 1, 56), closed];
    case 3: return [withEyes(EYES.x, EYES.y, 1, row)];
    case 4: return [withEyes(EYES.x, EYES.y + 2, 2, row), withEyes(EYES.x, EYES.y, 2, row)];
    case 5: return [withEyes(36, EYES.y, 4, row), withEyes(EYES.x, EYES.y, 4, row)];
    default: return [];
  }
}

/**
 * Makes the skin blink. The closed eyes get the colours of the line above them, like a lid.
 *
 * @param row the line of the face where the eyes start, from 2 to 8
 * @param height of the eyes, 1 or 2
 */
export function addBlinking(pixels: Pixels, row: number, height: number) {
  const next = withMarker(pixels);
  next[at(52, 16)] = NUMBERS[height === 1 ? 2 : 3]!;
  next[at(52, 19)] = NUMBERS[row - 1]!;
  for (let x = 0; x < 8; x++) {
    const lid = pixels[at(8 + x, 6 + row)]!;
    for (let y = 0; y < height; y++) next[at(EYES.x + x, EYES.y + y)] = lid;
    if (height === 2) {
      // half closed: the lid above, the lower half of the eyes below
      next[at(EYES.x + x, EYES.y + 2)] = lid;
      next[at(EYES.x + x, EYES.y + 3)] = pixels[at(8 + x, 8 + row)]!;
    }
  }
  return next;
}
export function removeBlinking(pixels: Pixels) {
  const next = pixels.slice();
  next[at(52, 16)] = next[at(52, 19)] = 0;
  return next;
}
