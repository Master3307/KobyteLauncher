// Makes the font of the brand page from the title's letters (website/src/brand3d/letters.ts) and the other signs below, which are
// drawn by us in the same way:
//
//   node branding/font.mjs   writes website/public/fonts/Kobyte.ttf, .otf, .woff and .woff2. Needs woff2_compress (package woff2).
//
// Small letters look like the big ones, because the title only has those.
import { execFileSync } from 'node:child_process';
import { mkdirSync, readFileSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';
import { deflateSync } from 'node:zlib';
import { LETTERS } from '../website/src/brand3d/letters.ts';

const folder = join(import.meta.dirname, '../website/public/fonts');
const { url, version } = { url: 'https://kobyte.master3307.org', version: 1 };

// ---------------------------------------------------------------- the signs

/** As in letters.ts: a sign is 10 high, y goes down, outlines go clockwise and holes the other way. */
const shapes = (...outlines) => outlines.map((outline) => outline.split(' ').map((point) => point.split(',').map(Number)));
const box = (left, top, right, bottom) => [[left, top], [right, top], [right, bottom], [left, bottom]];
const move = (outlines, x, y = 0) => outlines.map((outline) => outline.map(([px, py]) => [px + x, py + y]));
/** Upside down, within this width. */
const turn = (outlines, width, height = 10) => outlines.map((outline) => outline.map(([x, y]) => [width - x, height - y]));
/** The other way round. Its outlines still go clockwise. */
const mirror = (outlines, width) => outlines.map((outline) => outline.map(([x, y]) => [width - x, y]).reverse());

const six = shapes('2,0 6.6,0 6.6,2.3 3.2,2.3 2.6,2.9 2.6,3.8 5.6,3.8 7.4,5.6 7.4,8.2 5.6,10 1.8,10 0,8.2 0,2', '2.6,6.1 2.6,7.3 3,7.7 4.4,7.7 4.8,7.3 4.8,6.5 4.4,6.1');
const question = shapes('2,0 5.2,0 7,1.8 7,4 4.7,5.6 4.7,6.6 2.2,6.6 2.2,4.4 4.4,3 4.4,2.7 4,2.3 3,2.3 2.6,2.7 2.6,3.4 0,3.4 0,2');
const dot = box(0, 7.6, 2.4, 10);
const comma = shapes('0,7.6 2.4,7.6 2.4,10.2 1.2,12 -0.4,12 0.4,10 0,10')[0];
const tick = shapes('0,0 2.2,0 1.9,3.6 0.3,3.6')[0];
const curl = shapes('0,0 2.4,0 2.4,2.4 1.2,4.2 -0.4,4.2 0.4,2.4 0,2.4')[0];
const less = shapes('4.6,1.4 6.4,3.1 3.6,5 6.4,6.9 4.6,8.6 0,5.6 0,4.4');
const arrow = shapes('2.3,2.6 4.4,2.6 2.9,5.2 4.4,7.8 2.3,7.8 0,5.6 0,4.8');
const round = shapes('2.4,-0.6 4.6,-0.6 2.6,2.4 2.6,7.6 4.6,10.6 2.4,10.6 0,7.8 0,2.2');
const square = shapes('0,-0.6 4.4,-0.6 4.4,1.4 2.4,1.4 2.4,8.6 4.4,8.6 4.4,10.6 0,10.6');
const curly = shapes('2.6,-0.6 5,-0.6 5,1.4 4.2,1.4 3.8,1.8 3.8,4 2.8,5 3.8,6 3.8,8.2 4.2,8.6 5,8.6 5,10.6 2.6,10.6 1.4,9.4 1.4,6.6 0,5.6 0,4.4 1.4,3.4 1.4,0.6');
const slash = shapes('3.4,-0.6 5.8,-0.6 2.4,10.6 0,10.6');
const S = shapes('1.8,0 5.8,0 7.6,1.8 7.6,3.2 5.1,3.2 5.1,2.7 4.7,2.3 2.9,2.3 2.5,2.7 2.5,3.4 2.9,3.8 5.8,3.8 7.6,5.6 7.6,8.2 5.8,10 1.8,10 0,8.2 0,6.8 2.5,6.8 2.5,7.3 2.9,7.7 4.7,7.7 5.1,7.3 5.1,6.6 4.7,6.2 1.8,6.2 0,4.4 0,1.8');
const ring = shapes('0.9,0 2.7,0 3.6,0.9 3.6,2.7 2.7,3.6 0.9,3.6 0,2.7 0,0.9', '1.3,1.3 1.3,2.3 2.3,2.3 2.3,1.3');

/** Where parts of a sign lie on each other, they are one: fonts fill everything that is inside of any outline. */
const signs = {
  ...LETTERS,
  D: shapes('0,0 5.8,0 8,2.2 8,7.8 5.8,10 0,10', '2.6,2.4 2.6,7.6 4.6,7.6 5.4,6.8 5.4,3.2 4.6,2.4'),
  F: shapes('0,0 6.8,0 6.8,2.4 2.6,2.4 2.6,4.2 6.2,4.2 6.2,6.5 2.6,6.5 2.6,10 0,10'),
  G: shapes('2,0 6,0 8,2 8,3.4 5.4,3.4 5.4,3 4.8,2.4 3.2,2.4 2.6,3 2.6,7 3.2,7.6 4.8,7.6 5.4,7 5.4,6.6 4.2,6.6 4.2,4.5 8,4.5 8,8 6,10 2,10 0,8 0,2'),
  I: shapes('0,0 2.6,0 2.6,10 0,10'),
  J: shapes('4,0 6.6,0 6.6,8 4.6,10 1.8,10 0,8.2 0,6.4 2.5,6.4 2.5,7.2 2.9,7.6 3.5,7.6 4,7.1'),
  M: shapes('0,0 2.8,0 4.9,4.1 7,0 9.8,0 9.8,10 7.2,10 7.2,4.8 5.7,7.7 4.1,7.7 2.6,4.8 2.6,10 0,10'),
  P: shapes('0,0 5.8,0 7.8,2 7.8,5 5.8,7 2.6,7 2.6,10 0,10', '2.6,2.3 2.6,4.7 4.8,4.7 5.2,4.3 5.2,2.7 4.8,2.3'),
  Q: shapes('2,0 6,0 8,2 8,7.4 7.5,8.1 8.8,9.4 7.2,11 5.9,9.7 5.4,10 2,10 0,8 0,2', '2.6,3 2.6,7 3.2,7.6 4.8,7.6 5.4,7 5.4,3 4.8,2.4 3.2,2.4'),
  S,
  V: shapes('0,0 2.8,0 4.2,6 5.6,0 8.4,0 5.6,10 2.8,10'),
  W: shapes('0,0 2.7,0 3.6,5.6 4.7,1.4 6.7,1.4 7.8,5.6 8.7,0 11.4,0 9.4,10 6.8,10 5.7,5.8 4.6,10 2,10'),
  X: shapes('0,0 2.9,0 4.2,2.6 5.5,0 8.4,0 5.8,5 8.4,10 5.5,10 4.2,7.4 2.9,10 0,10 2.6,5'),
  Z: shapes('0,0 7.4,0 7.4,2.6 3.4,7.6 7.4,7.6 7.4,10 0,10 0,7.4 4,2.4 0,2.4'),
  Æ: shapes('2.8,0 11.4,0 11.4,2.4 7.8,2.4 7.8,3.8 10.8,3.8 10.8,6.1 7.8,6.1 7.8,7.6 11.4,7.6 11.4,10 5.2,10 5.2,8.3 3.2,8.3 2.7,10 0,10', '4.4,2.6 3.6,6.1 5.2,6.1 5.2,2.6'),
  Œ: shapes('2,0 11.4,0 11.4,2.4 7.8,2.4 7.8,3.8 10.8,3.8 10.8,6.1 7.8,6.1 7.8,7.6 11.4,7.6 11.4,10 2,10 0,8 0,2', '2.6,3 2.6,7 3.2,7.6 5.2,7.6 5.2,2.4 3.2,2.4'),
  Þ: shapes('0,0 2.6,0 2.6,1.6 5.8,1.6 7.8,3.6 7.8,6.4 5.8,8.4 2.6,8.4 2.6,10 0,10', '2.6,3.9 2.6,6.1 4.8,6.1 5.2,5.7 5.2,4.3 4.8,3.9'),
  ẞ: shapes('2,0 5.8,0 7.6,1.8 7.6,3.4 6.2,4.6 7.8,6.2 7.8,8.2 6,10 3.7,10 3.7,7.7 4.8,7.7 5.2,7.3 5.2,6.8 3.5,5.2 3.5,4.1 5,2.9 4.6,2.4 3.2,2.4 2.6,3 2.6,10 0,10 0,2'),
  0: shapes('2,0 5.4,0 7.4,2 7.4,8 5.4,10 2,10 0,8 0,2', '2.6,3 2.6,7 3.2,7.6 4.2,7.6 4.8,7 4.8,3 4.2,2.4 3.2,2.4'),
  1: shapes('2.2,0 4.6,0 4.6,10 2,10 2,3.2 0,3.2 0,1.8'),
  2: shapes('1.8,0 5.6,0 7.4,1.8 7.4,4.2 3.6,7.6 7.4,7.6 7.4,10 0,10 0,7.4 4.8,3.2 4.8,2.7 4.4,2.3 3,2.3 2.6,2.7 2.6,3.4 0,3.4 0,1.8'),
  3: shapes('0,0 5.6,0 7.4,1.8 7.4,3.9 6.4,4.9 7.4,5.9 7.4,8.2 5.6,10 1.8,10 0,8.2 0,7 2.6,7 2.6,7.3 3,7.7 4.4,7.7 4.8,7.3 4.8,6.5 4.4,6.1 2.4,6.1 2.4,3.8 4.4,3.8 4.8,3.4 4.8,2.7 4.4,2.3 0,2.3'),
  4: shapes('3.6,0 6.6,0 6.6,5.7 7.8,5.7 7.8,8 6.6,8 6.6,10 4,10 4,8 0,8 0,5.7', '4,3.4 2.6,5.7 4,5.7'),
  5: shapes('0,0 7,0 7,2.3 2.5,2.3 2.5,3.6 5.6,3.6 7.4,5.4 7.4,8.2 5.6,10 1.8,10 0,8.2 0,7 2.6,7 2.6,7.3 3,7.7 4.4,7.7 4.8,7.3 4.8,6.3 4.4,5.9 0,5.9'),
  6: six,
  7: shapes('0,0 7.4,0 7.4,2.4 4.3,10 1.5,10 4.6,2.4 0,2.4'),
  8: shapes('1.8,0 5.6,0 7.4,1.8 7.4,3.9 6.4,4.9 7.4,5.9 7.4,8.2 5.6,10 1.8,10 0,8.2 0,5.9 1,4.9 0,3.9 0,1.8', '2.6,2.7 2.6,3.5 3,3.9 4.4,3.9 4.8,3.5 4.8,2.7 4.4,2.3 3,2.3', '2.6,6.5 2.6,7.3 3,7.7 4.4,7.7 4.8,7.3 4.8,6.5 4.4,6.1 3,6.1'),
  9: turn(six, 7.4),
  '.': [dot],
  ',': [comma],
  ':': [dot, ...move([dot], 0, -5)],
  ';': [comma, ...move([dot], 0, -5)],
  '…': [dot, ...move([dot], 3.4), ...move([dot], 6.8)],
  '!': [...shapes('0,0 2.6,0 2.4,6.6 0.2,6.6'), box(0.1, 7.6, 2.5, 10)],
  '¡': turn([...shapes('0,0 2.6,0 2.4,6.6 0.2,6.6'), box(0.1, 7.6, 2.5, 10)], 2.6),
  '?': [...question, box(2.25, 7.6, 4.65, 10)],
  '¿': turn([...question, box(2.25, 7.6, 4.65, 10)], 7),
  "'": [tick],
  '"': [tick, ...move([tick], 3.1)],
  '’': [curl],
  '”': [curl, ...move([curl], 3.4)],
  '‘': turn([curl], 2.4, 4.2),
  '“': turn([curl, ...move([curl], -3.4)], 2.4, 4.2),
  '‚': [comma],
  '„': [comma, ...move([comma], 3.4)],
  '`': shapes('0,-0.2 2.4,-0.2 3.6,2.2 1.7,2.2'),
  '´': shapes('1.2,-0.2 3.6,-0.2 1.9,2.2 0,2.2'),
  '-': [box(0, 4, 4, 6.2)],
  '–': [box(0, 4, 6.4, 6.2)],
  '—': [box(0, 4, 10.4, 6.2)],
  _: [box(0, 10.6, 8, 12.4)],
  '·': [box(0, 3.8, 2.4, 6.2)],
  '•': shapes('1.2,2.8 3.2,2.8 4.4,4 4.4,6 3.2,7.2 1.2,7.2 0,6 0,4'),
  '+': shapes('2.3,1.8 4.5,1.8 4.5,4 6.8,4 6.8,6.2 4.5,6.2 4.5,8.4 2.3,8.4 2.3,6.2 0,6.2 0,4 2.3,4'),
  '−': [box(0, 4, 6.8, 6.2)],
  '×': shapes('1.6,1.8 3.4,3.5 5.2,1.8 6.8,3.4 5,5.1 6.8,6.8 5.2,8.4 3.4,6.7 1.6,8.4 0,6.8 1.8,5.1 0,3.4'),
  '÷': [box(0, 4, 6.8, 6.2), box(2.3, 1, 4.5, 3.2), box(2.3, 7, 4.5, 9.2)],
  '=': [box(0, 2.4, 6.8, 4.5), box(0, 5.7, 6.8, 7.8)],
  '<': less,
  '>': mirror(less, 6.4),
  '~': shapes('0,6.4 0,4.8 1.4,3.4 2.8,3.4 5,4.6 5.4,4.2 5.4,3.4 7.4,3.4 7.4,5 6,6.4 4.6,6.4 2.4,5.2 2,5.6 2,6.4'),
  '^': shapes('2.2,0 4.2,0 6.4,3.6 4.2,3.6 3.2,2 2.2,3.6 0,3.6'),
  '/': slash,
  '\\': mirror(slash, 5.8),
  '|': [box(0, -0.6, 2.2, 10.6)],
  '(': round,
  ')': mirror(round, 4.6),
  '[': square,
  ']': mirror(square, 4.4),
  '{': curly,
  '}': mirror(curly, 5),
  '‹': arrow,
  '›': mirror(arrow, 4.4),
  '«': [...arrow, ...move(arrow, 4)],
  '»': [...mirror(arrow, 4.4), ...move(mirror(arrow, 4.4), 4)],
  '*': shapes('1.9,0 3.7,0 3.6,1.5 5,0.8 5.6,2.4 4.1,2.8 5.2,4.1 3.8,5 2.8,3.6 1.8,5 0.4,4.1 1.5,2.8 0,2.4 0.6,0.8 2,1.5'),
  '°': ring,
  '#': shapes(
    '2,0.4 4.2,0.4 3.9,2.6 5.5,2.6 5.8,0.4 8,0.4 7.7,2.6 9.2,2.6 9.2,4.4 7.4,4.4 7.2,5.8 8.8,5.8 8.8,7.6 7,7.6 6.7,9.8 4.5,9.8 4.8,7.6 3.2,7.6 2.9,9.8 0.7,9.8 1,7.6 -0.4,7.6 -0.4,5.8 1.2,5.8 1.4,4.4 0,4.4 0,2.6 1.7,2.6',
    '3.6,4.4 3.4,5.8 5,5.8 5.2,4.4',
  ),
  '%': [...ring, ...move(ring, 6, 6.4), ...shapes('6.6,0 8.6,0 3,10 1,10')],
  '&': shapes('2,0 5,0 6.6,1.6 6.6,3.4 5,4.9 6.1,6.1 6.9,5 8.6,6.2 7.6,7.7 9.4,10 6.4,10 5.9,9.4 5.2,10 1.8,10 0,8.2 0,6.2 1.6,4.7 0.4,3.4 0.4,1.6', '2.7,2.4 2.7,3 3.5,3.8 4.3,3 4.3,2.4 4,2.1 3,2.1', '3,6.1 2.4,6.7 2.4,7.4 2.8,7.8 4.2,7.8 4.4,7.6'),
  '@': shapes(
    '2.4,0 8,0 10.4,2.4 10.4,7.2 5.6,7.2 5.4,7 5,7.2 4,7.2 3,6.2 3,3.6 4,2.6 7.4,2.6 7.4,5.4 8.4,5.4 8.4,3 7.4,2 3,2 2,3 2,7.2 3,8.2 8.4,8.2 8.4,10 2.4,10 0,7.6 0,2.4',
    '4.9,4.2 4.9,5.4 5.5,5.4 5.5,4.2',
  ),
  $: [...S, box(2.8, -1.2, 4.8, 0.5), box(2.8, 9.5, 4.8, 11.2)],
  '€': [...move(LETTERS.C, 1), box(0, 3.9, 5.6, 5), box(0, 5.6, 5, 6.7)],
  '£': shapes('3,0 6,0 7.6,1.6 7.6,3.2 5,3.2 5,2.6 4.7,2.3 4.1,2.3 3.8,2.6 3.8,4.2 6,4.2 6,6 3.8,6 3.8,7.6 7.8,7.6 7.8,10 0,10 0,7.8 1.2,7 1.2,6 0,6 0,4.2 1.2,4.2 1.2,1.8'),
};
const signOf = (sign) => signs[sign] ?? signs[sign.toUpperCase()];
Object.assign(signs, {
  Đ: [...signs.D, box(-1, 3.9, 3.8, 6)],
  Ł: [...signs.L, ...shapes('-1.2,5.4 4,2.8 4,5 -1.2,7.6')],
  Ø: [...signs.O, ...shapes('-0.4,9.8 6.9,-0.6 8.4,0.2 1.1,10.6')],
});

/** Marks above and below letters, from their middle, by the Unicode numbers of the ones that join a letter. */
const square2 = (x, top = -2.9) => box(x - 0.95, top, x + 0.95, top + 1.9);
const acute = shapes('-1.1,-0.9 0,-3.1 2.2,-3.1 0.7,-0.9');
const marks = {
  0x300: mirror(acute, 0),
  0x301: acute,
  0x302: shapes('-2.6,-0.9 -1,-3.1 1,-3.1 2.6,-0.9 0.7,-0.9 0,-1.9 -0.7,-0.9'),
  0x303: shapes('-2.7,-1 -2.7,-2 -1.7,-3 -0.6,-3 0.8,-2.2 1.2,-2.2 1.2,-3 2.7,-3 2.7,-2 1.7,-1 0.6,-1 -0.8,-1.8 -1.2,-1.8 -1.2,-1'),
  0x304: [box(-2.2, -2.7, 2.2, -1)],
  0x306: shapes('-2.4,-3.1 -0.9,-3.1 -0.9,-2.6 -0.5,-2.2 0.5,-2.2 0.9,-2.6 0.9,-3.1 2.4,-3.1 2.4,-2.1 1.2,-0.9 -1.2,-0.9 -2.4,-2.1'),
  0x307: [square2(0)],
  0x308: [square2(-1.5), square2(1.5)],
  0x30a: move(ring, -1.8, -4.1).map((outline) => outline.map(([x, y]) => [x * 0.8, -0.7 + (y + 0.5) * 0.75])),
  0x30b: [...move(acute, -1.6), ...move(acute, 1.2)],
  0x30c: shapes('-2.6,-3.1 -0.7,-3.1 0,-2.1 0.7,-3.1 2.6,-3.1 1,-0.9 -1,-0.9'),
  0x326: shapes('-1.1,10.8 1.1,10.8 1.1,12 0.2,13.2 -1.2,13.2 -0.5,12.2 -1.1,12.2'),
  0x327: shapes('-0.8,9.5 0.9,9.5 0.9,10.8 1.7,11.3 1.7,12.3 0.9,13.1 -1.5,13.1 -1.5,11.8 0,11.8 0,11.6 -0.8,11.3'),
  0x328: shapes('0.6,9.5 2.4,9.5 2.4,10.2 1.7,10.9 1.7,11.5 3,11.5 3,12.9 0.8,12.9 -0.1,12 -0.1,10.7 0.6,10.1'),
};
/** Letters with a tail or hook at another place than their middle. */
const middles = { 'A\u0328': 6, 'E\u0328': 4, 'J\u0302': 5.3 };

const widthOf = (outlines) => Math.max(...outlines.flat().map(([x]) => x));
/** A letter with its marks, or nothing if a part of it is missing. */
function compose(letter) {
  const [base, ...added] = letter.normalize('NFD');
  const outlines = signOf(base);
  if (!outlines || !added.length || added.some((mark) => !marks[mark.codePointAt(0)])) return;
  const middle = middles[base.toUpperCase() + added[0]] ?? widthOf(outlines) / 2;
  // with two of them, the second one would lie on the first
  return added.length === 1 && [...outlines, ...move(marks[added[0].codePointAt(0)], middle)];
}

/** Every sign by its Unicode number. Several numbers can have the same one. */
const glyphs = [];
const numbers = new Map();
/** The distance between two letters in letters.ts, half of it on each side. */
const GAP = 0.9;
const known = new Map();
function add(codes, outlines, key) {
  if (!known.has(key)) {
    // what sticks out to the left moves in, so that it doesn't touch the letter before
    const left = Math.min(0, ...outlines.flat().map(([x]) => x));
    const moved = move(outlines, -left);
    known.set(key, glyphs.length);
    glyphs.push({ code: codes[0], outlines: moved, width: moved.length ? widthOf(moved) + GAP : 0 });
  }
  for (const code of codes) numbers.set(code, known.get(key));
}
// what is shown for a sign that is missing: an empty frame
glyphs.push({ outlines: shapes('0,0 7,0 7,10 0,10', '1.2,1.2 1.2,8.8 5.8,8.8 5.8,1.2'), width: 7 + GAP });
glyphs.push({ code: 32, outlines: [], width: 3.5 + GAP });
for (const code of [0x20, 0xa0, 0x202f]) numbers.set(code, 1);
for (const [sign, outlines] of Object.entries(signs)) {
  const small = sign.toLowerCase();
  add([...new Set([sign, small])].map((each) => each.codePointAt(0)), outlines, sign);
}
// other signs that look the same here
for (const [code, sign] of [[0x131, 'I'], [0xad, '-'], [0x2010, '-'], [0x2011, '-'], [0xd0, 'Đ'], [0xf0, 'Đ'], [0x201b, '‘']]) numbers.set(code, numbers.get(sign.codePointAt(0)));
for (let code = 0xc0; code <= 0x21b; code++) {
  const letter = String.fromCodePoint(code);
  const big = letter.toUpperCase();
  const outlines = !numbers.has(code) && big.length === 1 && compose(big);
  if (outlines) add([code], outlines, big);
}
// ẞ and its small one are in different places
for (const letter of ['Ẁ', 'Ẃ', 'Ẅ', 'Ẽ', 'Ỳ', 'ẁ', 'ẃ', 'ẅ', 'ẽ', 'ỳ']) add([letter.codePointAt(0)], compose(letter.toUpperCase()), letter.toUpperCase());

/** In the font's units, of which a line has 1000. y goes up from the line the letters stand on. */
const SCALE = 70;
const UNITS = 1000;
const [ASCENT, DESCENT] = [950, 250];
const cap = 10 * SCALE;
for (const glyph of glyphs) {
  const points = glyph.outlines.map((outline) => outline.map(([x, y]) => [Math.round((x + GAP / 2) * SCALE), Math.round(cap - y * SCALE)]));
  const all = points.flat();
  Object.assign(glyph, {
    points,
    advance: Math.round(glyph.width * SCALE),
    // empty ones have no size
    bounds: all.length ? [Math.min(...all.map(([x]) => x)), Math.min(...all.map(([, y]) => y)), Math.max(...all.map(([x]) => x)), Math.max(...all.map(([, y]) => y))] : [0, 0, 0, 0],
  });
}

// ---------------------------------------------------------------- the files

const u8 = (...values) => Buffer.from(values.map((value) => value & 0xff));
const u16 = (...values) => Buffer.concat(values.map((value) => u8(value >> 8, value)));
const u32 = (...values) => Buffer.concat(values.map((value) => u16(Math.floor(value / 65536), value & 0xffff)));
const pad = (bytes) => Buffer.concat([bytes, Buffer.alloc(-bytes.length & 3)]);
/** The two numbers with which programs find a place in a sorted list. */
const search = (count, size) => {
  const step = 2 ** Math.floor(Math.log2(count));
  return [step * size, Math.log2(step), (count - step) * size];
};
const tag = (name) => Buffer.from(name.padEnd(4), 'latin1');

/** Outlines of a TrueType font: every point as the way from the one before. */
function glyf({ points, bounds }) {
  if (!points.length) return Buffer.alloc(0);
  const all = points.flat();
  let end = -1;
  const ends = points.map((outline) => (end += outline.length));
  const ways = [0, 1].map((axis) => u16(...all.map((point, index) => point[axis] - (all[index - 1]?.[axis] ?? 0))));
  // 1: all points are corners. 0x40: outlines may lie on each other
  return pad(Buffer.concat([u16(points.length, ...bounds, ...ends, 0), u8(...all.map((_, index) => (index ? 1 : 0x41))), ...ways]));
}

/** A number in a CFF font. */
const number = (value) => (Math.abs(value) <= 107 ? u8(value + 139) : u8(28, value >> 8, value));
const index = (items) => {
  if (!items.length) return u16(0);
  let at = 1;
  const places = [at, ...items.map((item) => (at += item.length))];
  return Buffer.concat([u16(items.length), u8(4), u32(...places), ...items]);
};
const operator = (values, ...code) => Buffer.concat([...values.map((value) => (typeof value === 'number' ? Buffer.concat([u8(29), u32(value < 0 ? value + 2 ** 32 : value)]) : value)), u8(...code)]);
/** The outlines of an OpenType font. They go the other way round there. */
function cff(names) {
  const strings = ['Kobyte', ...names.slice(1)].map((name) => Buffer.from(name, 'latin1'));
  const FIRST = 391; // numbers below are for strings that every program knows
  const programs = glyphs.map(({ points, advance }) => {
    let [x, y] = [0, 0];
    const parts = [number(advance)]; // the usual width is 0, so this is the whole one
    for (const outline of points) {
      const [start, ...rest] = [outline[0], ...outline.slice(1).toReversed()];
      parts.push(number(start[0] - x), number(start[1] - y), u8(21));
      [x, y] = start;
      for (const [px, py] of rest) {
        parts.push(number(px - x), number(py - y), u8(5));
        [x, y] = [px, py];
      }
    }
    return Buffer.concat([...parts, u8(14)]);
  });
  const bounds = [0, 1, 2, 3].map((side) => Math[side < 2 ? 'min' : 'max'](...glyphs.map((glyph) => glyph.bounds[side])));
  const start = Buffer.concat([u8(1, 0, 4, 4), index([Buffer.from('Kobyte-Regular')])]);
  const [text, charset, chars] = [index(strings), Buffer.concat([u8(0), u16(...names.slice(1).map((_, place) => FIRST + 1 + place))]), index(programs)];
  // its length doesn't depend on the numbers, so it can be made twice: to know where everything is, and with that
  const top = (at) => index([Buffer.concat([operator([FIRST], 2), operator([FIRST], 3), operator(bounds, 5), operator([at], 15), operator([at + charset.length], 17), operator([0, at + charset.length + chars.length], 18)])]);
  const subroutines = index([]);
  const at = start.length + top(0).length + text.length + subroutines.length;
  return Buffer.concat([start, top(at), text, subroutines, charset, chars]);
}

/** Everything but the outlines is the same in both kinds. */
function tables(isTrueType) {
  const codes = [...numbers].toSorted(([a], [b]) => a - b);
  const names = glyphs.map(({ code }) => (code === undefined ? '.notdef' : `uni${code.toString(16).toUpperCase().padStart(4, '0')}`));
  const all = [0, 1, 2, 3].map((side) => Math[side < 2 ? 'min' : 'max'](...glyphs.map((glyph) => glyph.bounds[side])));
  // numbers that follow each other, with glyphs that do so too
  const runs = [];
  for (const [code, glyph] of codes) {
    const last = runs.at(-1);
    if (last && code === last.to + 1 && glyph - code === last.shift) last.to = code;
    else runs.push({ from: code, to: code, shift: glyph - code });
  }
  runs.push({ from: 0xffff, to: 0xffff, shift: 1 });
  const cmap4 = [runs.length * 2, ...search(runs.length, 2), ...runs.map(({ to }) => to), 0, ...runs.map(({ from }) => from), ...runs.map(({ shift }) => shift), ...runs.map(() => 0)];
  const cmap = Buffer.concat([u16(0, 2, 0, 3), u32(20), u16(3, 1), u32(20), u16(4, cmap4.length * 2 + 6, 0, ...cmap4)]);

  const year = new Date().getFullYear();
  const texts = {
    0: `© ${year} Korbinian Hirmer and Kobyte Launcher contributors`,
    1: 'Kobyte',
    2: 'Regular',
    3: `Kobyte ${version}.0`,
    4: 'Kobyte',
    5: `Version ${version}.000`,
    6: 'Kobyte-Regular',
    11: url,
    13: 'You may use this font for free and without asking. Please do not use it to make something look like it comes from Kobyte Launcher when it does not.',
    14: `${url}/brand`,
  };
  const written = Object.entries(texts).map(([id, text]) => [Number(id), Buffer.from(text, 'utf16le').swap16()]);
  let place = 0;
  const records = written.map(([id, text]) => u16(3, 1, 0x409, id, text.length, (place += text.length) - text.length));
  const name = Buffer.concat([u16(0, written.length, 6 + 12 * written.length), ...records, ...written.map(([, text]) => text)]);

  const widths = glyphs.map(({ advance }) => advance).filter(Boolean);
  const widest = Math.max(...widths);
  const outlines = glyphs.map(glyf);
  let at = 0;
  const loca = u32(0, ...outlines.map((outline) => (at += outline.length)));
  const points = Math.max(...glyphs.map((glyph) => glyph.points.flat().length));
  const contours = Math.max(...glyphs.map((glyph) => glyph.points.length));
  const created = Buffer.alloc(8); // no date, so the same signs always give the same file
  return {
    'OS/2': Buffer.concat([
      u16(4, Math.round(widths.reduce((sum, width) => sum + width) / widths.length), 400, 5, 0, 650, 600, 0, 75, 650, 600, 0, 350, 50, 250, 0),
      Buffer.alloc(10),
      u32(0b111, 0, 0, 0), // Latin with its first two extensions
      tag('KOBY'),
      u16(0x40, codes[0][0], Math.min(0xffff, codes.at(-1)[0]), ASCENT, -DESCENT, 0, ASCENT, DESCENT),
      u32(0b10010011, 0), // the languages of western, eastern and Baltic Europe, and Turkish
      u16(cap, cap, 0, 32, 1),
    ]),
    ...(isTrueType ? {} : { 'CFF ': cff(names) }),
    cmap,
    ...(isTrueType ? { glyf: Buffer.concat(outlines) } : {}),
    head: Buffer.concat([u16(1, 0, version, 0), u32(0, 0x5f0f3cf5), u16(0b1011, UNITS), created, created, u16(...all, 0, 8, 2, 1, 0)]),
    hhea: u16(1, 0, ASCENT, -DESCENT, 0, widest, Math.min(...glyphs.map(({ bounds }) => bounds[0])), Math.min(...glyphs.map(({ bounds, advance }) => advance - bounds[2])), all[2], 1, 0, 0, 0, 0, 0, 0, 0, glyphs.length),
    hmtx: u16(...glyphs.flatMap(({ advance, bounds }) => [advance, bounds[0]])),
    ...(isTrueType ? { loca } : {}),
    maxp: isTrueType ? u16(1, 0, glyphs.length, points, contours, 0, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0) : u16(0, 0x5000, glyphs.length),
    name,
    post: Buffer.concat([u16(3, 0, 0, 0, -150, 100), u32(0, 0, 0, 0, 0)]),
  };
}

const sum = (bytes) => {
  let total = 0;
  for (let at = 0; at < bytes.length; at += 4) total = (total + bytes.readUInt32BE(at)) % 2 ** 32;
  return total;
};
/** Puts the tables behind each other, with a list of them in front. */
function font(kind, parts) {
  const list = Object.entries(parts).toSorted(([a], [b]) => (a < b ? -1 : 1));
  let at = 12 + 16 * list.length;
  const head = [kind, u16(list.length, ...search(list.length, 16))];
  for (const [name, bytes] of list) {
    head.push(tag(name), u32(sum(pad(bytes)), at, bytes.length));
    at += pad(bytes).length;
  }
  const whole = Buffer.concat([...head, ...list.map(([, bytes]) => pad(bytes))]);
  // a number that makes the sum of the whole file always the same
  const place = 12 + 16 * list.findIndex(([name]) => name === 'head');
  whole.writeUInt32BE((0xb1b0afba - sum(whole) + 2 ** 32) % 2 ** 32, whole.readUInt32BE(place + 8) + 8);
  return whole;
}
/** The same font for websites: each table is packed on its own. */
function woff(whole) {
  const count = whole.readUInt16BE(4);
  let at = 44 + 20 * count;
  const [list, packed] = [[], []];
  for (let place = 12; place < 12 + 16 * count; place += 16) {
    const [checked, from, length] = [4, 8, 12].map((offset) => whole.readUInt32BE(place + offset));
    const bytes = whole.subarray(from, from + length);
    const small = deflateSync(bytes, { level: 9 });
    const best = small.length < length ? small : bytes;
    list.push(whole.subarray(place, place + 4), u32(at, best.length, length, checked));
    packed.push(pad(best));
    at += pad(best).length;
  }
  return Buffer.concat([tag('wOFF'), whole.subarray(0, 4), u32(at), u16(count, 0), u32(whole.length), u16(version, 0), u32(0, 0, 0, 0, 0), ...list, ...packed]);
}

mkdirSync(folder, { recursive: true });
const file = (type) => join(folder, `Kobyte.${type}`);
const trueType = font(u32(0x00010000), tables(true));
writeFileSync(file('ttf'), trueType);
writeFileSync(file('otf'), font(tag('OTTO'), tables(false)));
writeFileSync(file('woff'), woff(trueType));
execFileSync('woff2_compress', [file('ttf')], { stdio: 'ignore' });
console.log(`${glyphs.length} signs for ${numbers.size} characters:`, ['ttf', 'otf', 'woff', 'woff2'].map((type) => `${type} ${(readFileSync(file(type)).length / 1024).toFixed(1)} KB`).join(', '));
