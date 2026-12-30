// Draws every picture of the brand page (website/src/pages/Brand.tsx) into website/public/brand, dark and light, still and
// moving, and lists them in website/src/brand.json. Also draws the title of the website (website/src/title.json), and writes down what is
// where in each picture (website/src/brand3d/scenes.json), from which the page builds them in 3D. Everything is made of the same few
// shapes, so a change here changes all.
//   node branding/make.mjs            all of them, takes some minutes
//   node branding/make.mjs cube grid  only these
//   node branding/make.mjs 3d         only the versions with 3D letters (website/src/brand3d/letters.ts)
//   node branding/make.mjs scenes     no pictures, only the title and the scenes
//   node branding/make.mjs scenes surface   also the glowing surface (website/src/brand3d/surface.ts), which takes a few seconds
// Needs rsvg-convert (librsvg), cwebp and webpmux (libwebp), magick (ImageMagick), ffmpeg and woff2_decompress (woff2).
import { execFile } from 'node:child_process';
import { copyFileSync, existsSync, mkdirSync, mkdtempSync, readdirSync, readFileSync, rmSync, statSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { promisify } from 'node:util';
import { deflateRawSync } from 'node:zlib';
import { CUBE, EYE, draw as drawLetters, HEIGHT, line, TITLE } from '../website/src/brand3d/letters.ts';
import { height, inOneColour, inOrange, LOOKS, wordColours } from '../website/src/brand3d/looks.ts';
import { energy, lightFrom, STILL, SURFACE } from '../website/src/brand3d/surface.ts';
import { BUILD, build, FALLING, FLOAT, FLOAT_HEIGHT, floating, hex, inHole, mix, OFF, rgb, round, WHOLE } from '../website/src/brand3d/motion.ts';

const root = join(import.meta.dirname, '..');
const out = join(root, 'website/public/brand');
const temporary = mkdtempSync(join(tmpdir(), 'kobyte-brand-'));
const exec = promisify(execFile);
/** With the lowest priority, so the computer stays usable. */
const run = (program, ...args) => exec('nice', ['-n', '19', program, ...args.map(String)], { maxBuffer: 1e8 });

// ---------------------------------------------------------------- the scenes for 3D

/** What the picture that is being drawn consists of, while it is written down. */
let scene;
/** Paths as lists of points, on a grid fine enough for the biggest pictures. "steps" is how many points a curve gets. */
function outlines(d, steps, [toX, toY] = [0, 0], k = 1) {
  const found = [];
  let [x, y] = [0, 0];
  for (const [, command, rest] of d.matchAll(/([a-z])([^a-z]*)/gi)) {
    const numbers = [...rest.matchAll(/-?\d*\.?\d+/g)].map(Number);
    const isNear = command === command.toLowerCase();
    const size = { m: 2, l: 2, h: 1, v: 1, c: 6, z: 0 }[command.toLowerCase()];
    if (size === undefined) throw new Error(`Unknown command ${command}`);
    for (let at = 0; at < numbers.length; at += size) {
      const [ox, oy] = isNear ? [x, y] : [0, 0];
      const part = numbers.slice(at, at + size);
      const from = [x, y];
      if (size === 1) [x, y] = 'hH'.includes(command) ? [part[0] + ox, y] : [x, part[0] + oy];
      else [x, y] = [part.at(-2) + ox, part.at(-1) + oy];
      if ('mM'.includes(command) && at === 0) found.push([]);
      const points = size === 6 ? [from, [part[0] + ox, part[1] + oy], [part[2] + ox, part[3] + oy], [x, y]] : undefined;
      for (let step = 1; step <= (points ? steps : 1); step++) {
        const t = step / steps;
        const shares = [(1 - t) ** 3, 3 * t * (1 - t) ** 2, 3 * t * t * (1 - t), t ** 3];
        const point = points ? [0, 1].map((axis) => points.reduce((sum, each, index) => sum + each[axis] * shares[index], 0)) : [x, y];
        const placed = [toX + point[0] * k, toY + point[1] * k].map((value) => round(value));
        if (found.at(-1).at(-1)?.join() !== placed.join()) found.at(-1).push(placed);
      }
    }
    if ('zZ'.includes(command)) {
      const last = found.at(-1);
      [x, y] = last[0].map((value, axis) => (value - [toX, toY][axis]) / k);
      if (last.length > 1 && last[0].join() === last.at(-1).join()) last.pop();
    }
  }
  return found.filter((points) => points.length > 2);
}
/**
 * Only what can be seen of outlines that overlap: the strokes of a "K" or an "e" do that in our fonts, and nothing solid can be made
 * of them. Cuts every line where it meets another, keeps those with something on one side only, and puts them together again.
 */
function unite(shape) {
  const lines = shape.flatMap((points) => points.map((from, index) => [from, points[(index + 1) % points.length]]));
  /** How often the outlines go around a point. */
  const around = ([x, y]) => lines.reduce((sum, [[ax, ay], [bx, by]]) => (ay <= y === by <= y || x >= ax + ((bx - ax) * (y - ay)) / (by - ay) ? sum : sum + Math.sign(by - ay)), 0);
  // two lines that meet have to end in the very same point, also after rounding
  const known = lines.map(([from]) => from.map((value) => round(value)));
  const place = (point) => {
    const near = known.find((other) => Math.hypot(other[0] - point[0], other[1] - point[1]) < 0.03);
    if (near) return near;
    const own = point.map((value) => round(value));
    known.push(own);
    return own;
  };
  const kept = new Map();
  for (const [from, to] of lines) {
    const [dx, dy] = [to[0] - from[0], to[1] - from[1]];
    const cuts = [0, 1];
    for (const [c, d] of lines) {
      const [ex, ey] = [d[0] - c[0], d[1] - c[1]];
      const turn = dx * ey - dy * ex;
      const long = dx * dx + dy * dy;
      // in the same direction, they can still lie on each other
      if (Math.abs(turn) < 1e-9) {
        if (Math.abs((c[0] - from[0]) * dy - (c[1] - from[1]) * dx) < 1e-6) for (const point of [c, d]) cuts.push(((point[0] - from[0]) * dx + (point[1] - from[1]) * dy) / long);
        continue;
      }
      const [t, u] = [((c[0] - from[0]) * ey - (c[1] - from[1]) * ex) / turn, ((c[0] - from[0]) * dy - (c[1] - from[1]) * dx) / turn];
      if (u > -1e-9 && u < 1 + 1e-9) cuts.push(t);
    }
    const points = cuts.filter((t) => t >= 0 && t <= 1).sort((a, b) => a - b).map((t) => place([from[0] + dx * t, from[1] + dy * t]));
    for (let index = 1; index < points.length; index++) {
      const [a, b] = [points[index - 1], points[index]];
      const long = Math.hypot(b[0] - a[0], b[1] - a[1]);
      if (!long) continue;
      const [x, y, nx, ny] = [(a[0] + b[0]) / 2, (a[1] + b[1]) / 2, ((a[1] - b[1]) / long) * 0.02, ((b[0] - a[0]) / long) * 0.02];
      const [left, right] = [around([x + nx, y + ny]), around([x - nx, y - ny])].map(Boolean);
      // always with the filled side on the same side
      if (left !== right) kept.set((left ? [a, b] : [b, a]).join('|'), left ? [a, b] : [b, a]);
    }
  }
  const rest = [...kept.values()];
  const found = [];
  while (rest.length) {
    const points = [];
    for (let line = rest.pop(); line; ) {
      points.push(line[0]);
      const next = rest.findIndex(([start]) => start.join() === line[1].join());
      if (next < 0 && points[0].join() !== line[1].join()) throw new Error('An outline is not closed');
      line = next < 0 || points[0].join() === line[1].join() ? undefined : rest.splice(next, 1)[0];
    }
    // without the points in the middle of a straight line, which the cuts left
    const corners = points.filter((point, index) => {
      const [before, after] = [points.at(index - 1), points[(index + 1) % points.length]];
      return Math.abs((point[0] - before[0]) * (after[1] - point[1]) - (point[1] - before[1]) * (after[0] - point[0])) > 0.001;
    });
    if (corners.length > 2) found.push(corners);
  }
  return found;
}
/** Writes down something flat that gets thick in 3D. "thick" is its depth, and "paint" its colour in looks.ts. */
const note = (name, paint, thick, shapes) => scene?.parts.push({ name, paint, thick: round(thick), shapes: shapes.filter((shape) => shape.length) });
/** The name of one of the look's colours. */
const paintOf = (look, colour) => ['ink', 'accent', 'link', 'soft'].find((name) => look[name] === colour);
/** A line or a frame, which is only a bit raised in 3D. */
function flat(look, colour, d) {
  note('line', paintOf(look, colour), 6, [outlines(d, 1)]);
  return `<path fill="${colour}" fill-rule="evenodd" d="${d}"/>`;
}

// ---------------------------------------------------------------- shapes, with a block edge of 40 around the middle of the cube

const logo = readFileSync(join(root, '.github/logo-dark.svg'), 'utf8');
const symbol = readFileSync(join(root, 'src/main/resources/assets/image/kobyte-launcher-symbolic.svg'), 'utf8');
const cubePaths = logo.match(/<g transform="translate\(69\.3 80\)">(.*?)<\/g>/s)[1];
const at = cubePaths.indexOf('<path fill="#f57900"');
const orangeBlock = cubePaths.slice(at);
const greyBlocks = (look) => cubePaths.slice(0, at).replace(/#6a6a6a|#4a4a4a|#333/g, (colour) => look.grey[['#6a6a6a', '#4a4a4a', '#333'].indexOf(colour)]);
// the logo in one colour: a ring and a block, whose sides are a bit see-through
const [ring, ...symbolFaces] = [...symbol.matchAll(/<path.*? d="([^"]+)"/g)].map(([, d]) => d);
const symbolBlock = (ink) => symbolFaces.map((d, face) => `<path fill="${ink}" opacity="${[1, 0.7, 0.4][face]}" d="${d}"/>`).join('');
/** Without see-through parts, for GIF. */
const solidBlock = (shades) => symbolFaces.map((d, face) => `<path fill="${shades[face]}" d="${d}"/>`).join('');
const letters = [...logo.matchAll(/<path transform="translate\(([\d.]+)\)" d="([^"]+)"\/>/g)].map(([, x, d]) => ({ x: Number(x), d }));

/** A part of the name as shapes, taken from the logo. "from" and "to" count its letters. */
function words(from, to, { x, y, size, ink, centred }) {
  const some = letters.slice(from, to);
  const xs = some.flatMap((letter) => [...letter.d.matchAll(/[ML] (-?[\d.]+) /g)].map(([, value]) => letter.x + Number(value)));
  const [left, right] = [Math.min(...xs), Math.max(...xs)];
  const start = x - (centred ? (left + right) / 2 : left) * size;
  note(from ? 'Launcher' : 'Kobyte', 'name', size * 14, some.map((letter) => (scene ? unite(outlines(letter.d, 4, [start + letter.x * size, y], size)) : [])));
  return `<g fill="${ink}" transform="translate(${round(start)} ${y}) scale(${size})">${some.map((letter) => `<path transform="translate(${letter.x})" d="${letter.d}"/>`).join('')}</g>`;
}
const twoLines = (options, gap) => words(0, 6, options) + words(6, 14, { ...options, y: options.y + gap });

// Texts in the website's fonts, as shapes, so the pictures look the same everywhere.
const fonts = join(temporary, 'fonts');
mkdirSync(fonts);
for (const font of ['Oswald-Regular', 'OpenSans-Regular']) {
  copyFileSync(join(root, `website/src/fonts/${font}.woff2`), join(fonts, `${font}.woff2`));
  await run('woff2_decompress', join(fonts, `${font}.woff2`));
  rmSync(join(fonts, `${font}.woff2`));
}
writeFileSync(join(fonts, 'fonts.conf'), `<?xml version="1.0"?><!DOCTYPE fontconfig SYSTEM "fonts.dtd"><fontconfig><dir>${fonts}</dir><cachedir>${fonts}/cache</cachedir></fontconfig>`);
/** Any other text as shapes, in a font of the website. */
async function write(text, { x, y, size, font = 'Oswald', fill, centred, paint = 'name' }) {
  const input = join(fonts, 'text.svg');
  writeFileSync(input, `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 4000 4000"><text x="${x}" y="${y}" font-family="${font}" font-size="${size}"${centred ? ' text-anchor="middle"' : ''}>${text}</text></svg>`);
  const { stdout } = await exec('rsvg-convert', ['-f', 'svg', input], { env: { ...process.env, FONTCONFIG_FILE: join(fonts, 'fonts.conf') }, maxBuffer: 1e8 });
  const paths = [...stdout.matchAll(/ d="([^"]+)"/g)].map(([, d]) => d);
  note(text, paint, size * (paint === 'name' ? 0.22 : 0.12), paths.map((d) => (scene ? unite(outlines(d, paint === 'name' ? 4 : 2)) : [])));
  return paths.map((d) => `<path fill="${fill}" d="${d.replace(/-?\d+\.\d+/g, (value) => round(Number(value), 1))}"/>`).join('');
}
const NAME = 'Kobyte Launcher';
const TAGLINES = {
  en: ['Install a modpack and play. The', 'launcher takes care of the rest.'],
  de: ['Modpack installieren und losspielen.', 'Der Rest läuft von selbst.'],
};

/** The lines of the name in 3D letters. */
function lines3d(look, first = 'KOBYTE') {
  const [one, two] = wordColours(look);
  return [{ text: first, ...one }, { text: 'LAUNCHER', ...two }];
}
/** Writes the same letters down for 3D, as they are before somebody looks at them. `at` is where their middle is in the picture. */
function noteLines(lines, rows, at, k, isStraight) {
  // where the viewer is, or the letters would lean less than in the picture
  if (!isStraight) scene.eye = round(EYE * k);
  for (const { text, second, size, bottom, thick, letters } of lines.map((each, index) => ({ ...each, ...rows[index], ...line(each.text) }))) {
    const cut = second ? text.indexOf(' ') : letters.length;
    const words = [[text.split(' ')[0].replace('*', ''), text === 'LAUNCHER' ? 'second' : 'first', letters.slice(0, cut)], ['LAUNCHER', 'second', letters.slice(cut)]];
    const place = ([x, y]) => [x * size * k, -(bottom + (HEIGHT - y) * size) * k].map((value) => round(value));
    for (const [name, paint, some] of words)
      if (some.length) {
        note(name, paint, thick * k, some.map(({ outlines: all }) => all.map((outline) => outline.map(place))));
        scene.parts.at(-1).at = at.map((value) => round(value));
      }
  }
}
/** Puts these letters into a space, as big as they fit. `side` is where they are if it is too wide: 0 left, 0.5 in the middle. */
function fit(lines, rows, space, side = 0, isStraight = true) {
  const [left, top, width, height] = space;
  const { shapes, x, y, w, h, cube } = drawLetters(lines, rows, isStraight);
  const k = Math.min(width / w, height / h);
  const [toX, toY] = [left + (width - w * k) * side - x * k, top + (height - h * k) / 2 - y * k];
  if (scene) noteLines(lines, rows, [toX, toY], k, isStraight);
  return { k, svg: `<g transform="translate(${round(toX)} ${round(toY)}) scale(${round(k, 4)})">${shapes}</g>`, cube: cube && [toX + cube[0] * k, toY + cube[1] * k] };
}
/** The name, or in 3D letters into this space. */
const nameOr = async (look, normal, space, side) => (look.is3d ? fit(lines3d(look), TITLE, space, side).svg : normal());

const DX = 34.64;
/** The three sides of a block around cx, cy: top, left, right. "down" makes it a column. */
const facePaths = (cx, cy, s = 40, down = s) => {
  const [dx, dy] = [s * 0.866, s * 0.5];
  const path = (...pairs) => `M${pairs.map(([x, y]) => `${round(x)} ${round(y)}`).join('L')}z`;
  return [
    path([cx, cy - s], [cx + dx, cy - dy], [cx, cy], [cx - dx, cy - dy]),
    path([cx - dx, cy - dy], [cx, cy], [cx, cy + down], [cx - dx, cy - dy + down]),
    path([cx + dx, cy - dy], [cx, cy], [cx, cy + down], [cx + dx, cy - dy + down]),
  ];
};
// the lines in the colour of each face close the gaps between blocks
const paintFaces = (paths, colours) =>
  paths.map((d, face) => `<path d="${d}" fill="${colours[face]}" stroke="${colours[face]}" stroke-width="1.5" stroke-linejoin="round"/>`).join('') +
  paths.map((d, face) => `<path d="${d}" fill="${colours[face]}"/>`).join('');

/** Blocks up to the edges, clearest around the one at fx, fy. That one can be missing, for the orange block above it. */
function ground(look, { w, h, s, fx, fy, reach, dim = 0, top = 0, hole = false }) {
  if (scene) scene.ground = { s, fx, fy, reach, dim, top, hole };
  const [dx, dy] = [s * 0.866, s * 0.5];
  const size = Math.trunc(w / dx + h / dy) + 6;
  let all = '';
  for (let row = -2 * size; row < 2 * size; row++)
    for (let a = Math.max(-size, row - size + 1); a < Math.min(size, row + size + 1); a++) {
      const b = row - a;
      const near = Math.max(Math.abs(a), Math.abs(b));
      const x = fx + (a - b) * dx;
      const y = fy + row * dy - (near === 1 ? 0 : height(a, b)) * s;
      if (x < -dx * 2 || x > w + dx * 2 || y - s > h + s * 2 || fy + row * dy < top) continue;
      const away = Math.min(1, Math.hypot(x - fx, (y - fy) * 1.25) / reach) ** 0.8;
      const colours = look.grey.map((colour, face) => mix(mix(colour, look.far[face], away * 0.93), look.page, dim));
      all += paintFaces(facePaths(x, near === 0 && hole ? y + s : y, s, s * 9), colours);
    }
  return all;
}
const place = (x, y, k, content) => `<g transform="translate(${round(x)} ${round(y)}) scale(${round(k, 4)})">${content}</g>`;

// ---------------------------------------------------------------- movement

const corners = [0, 1].flatMap((z) => [[0, 0, z], [1, 0, z], [0, 1, z], [1, 1, z]]).map(([x, y, z]) => facePaths((x - y) * DX, (x + y) * 20 - z * 40));
const lightDefs =
  '<defs><radialGradient id="glow"><stop stop-color="#ffa64d"/><stop offset=".45" stop-color="#f57900" stop-opacity=".45"/><stop offset="1" stop-color="#f57900" stop-opacity="0"/></radialGradient>' +
  '<linearGradient id="beam" x2="0" y1="1" y2="0"><stop stop-color="#ffe3bf"/><stop offset=".4" stop-color="#ffa64d" stop-opacity=".7"/><stop offset="1" stop-color="#f57900" stop-opacity="0"/></linearGradient></defs>';
const glowShape = '<circle r="60" fill="url(#glow)"/>';
const beamShape = `<path fill="url(#beam)" d="M-${DX}-20L0 0 ${DX}-20V-140H-${DX}z"/>`;

// what is still in the hole is behind the blocks in front of it
const holeDefs = '<defs><clipPath id="hole"><path d="M-36-300V-20.8L0 0 36-20.8V-300z"/></clipPath></defs>';
const inFront = (block, { alone }) => (alone ? `${holeDefs}<g clip-path="url(#hole)">${block}</g>` : block);
const soften = (content, { soft }) => (soft ? blur(content, 5, 'blur-block') : content);

// The ring in one colour falls in six pieces, at the places of the six blocks around the middle.
const ringPieces = (() => {
  const outside = [[0, -84], [72.7, -42], [72.7, 42], [0, 84], [-72.7, 42], [-72.7, -42]];
  const inside = [[0, -70], [48.5, -42], [48.5, 14], [0, 42], [-48.5, 14], [-48.5, -42]];
  // a bit more than half of each side, so there are no gaps
  const cut = ([x, y], [toX, toY]) => [x + (toX - x) * 0.505, y + (toY - y) * 0.505];
  return [2, 4, 3, 0, 1, 5].map((at) => {
    const [before, after] = [(at + 5) % 6, (at + 1) % 6];
    const points = [cut(outside[at], outside[before]), outside[at], cut(outside[at], outside[after]), cut(inside[at], inside[after]), inside[at], cut(inside[at], inside[before])];
    return `M${points.map(([x, y]) => `${round(x)} ${round(y)}`).join('L')}z`;
  });
})();
const windowDefs = '<defs><clipPath id="window"><path d="M-48.5-300V14L0 42 48.5 14V-300z"/></clipPath></defs>';

/** One moment of the loop. GIF has no half transparent colours, so there it goes without the light. */
function buildFrame(time, look, light, show) {
  const now = build(time, look, show);
  if (show.symbol) {
    const pieces = ringPieces.map((d, index) => `<path fill="${show.symbol}" d="${d}" opacity="${round(now.blocks[index + 1].opacity, 3)}" transform="translate(0 ${round(now.blocks[index + 1].y, 3)})"/>`);
    const { y, opacity } = now.blocks[7];
    const inner = light ? symbolBlock(show.symbol) : solidBlock(look.block.map((shade) => mix(look.page, shade, now.strength)));
    return `${pieces.join('')}${windowDefs}<g clip-path="url(#window)"><g opacity="${round(opacity * (light ? now.strength : 1), 3)}" transform="translate(0 ${round(y + now.down, 3)})">${inner}</g></g>`;
  }
  const block = (index) => `<g opacity="${round(now.blocks[index].opacity, 3)}" transform="translate(0 ${round(now.blocks[index].y + (index === 7 ? now.down - show.lift : 0), 3)})">${paintFaces(corners[index], index === 7 ? now.colours : look.grey)}</g>`;
  const rays = !light || look.onlyOne || show.falls ? '' : lightDefs + `<g opacity="${round(now.glow.opacity, 3)}" transform="translate(0 -10) scale(${round(now.glow.scale, 3)})">${glowShape}</g><g opacity="${round(now.beam.opacity, 3)}" transform="scale(${round(now.beam.x, 3)} ${round(now.beam.y, 3)})">${beamShape}</g>`;
  return soften((show.alone ? [] : [0, 1, 2, 3, 4, 5, 6]).map(block).join('') + rays + inFront(block(7), show), show);
}

/** An SVG animation of anything that depends on the time, with only as many steps as it needs. */
function animate(tag, long, value, write, tolerance) {
  const count = Math.round(long * 50);
  const samples = Array.from({ length: count + 1 }, (_, index) => value((index / count) * long - (index === count ? 1e-6 : 0)));
  const keep = [0];
  for (let from = 0; from < count; ) {
    let to = from + 1;
    const fits = (end) => {
      for (let middle = from + 1; middle < end; middle++)
        if (samples[middle].some((part, index) => Math.abs(samples[from][index] + ((samples[end][index] - samples[from][index]) * (middle - from)) / (end - from) - part) > tolerance)) return false;
      return true;
    };
    while (to < count && fits(to + 1)) to++;
    keep.push(to);
    from = to;
  }
  if (keep.every((index) => samples[index].every((part, number) => Math.abs(part - samples[0][number]) <= tolerance))) return '';
  return `<${tag} dur="${long}s" repeatCount="indefinite" keyTimes="${keep.map((index) => round(index / count, 4)).join(';')}" values="${keep.map((index) => write(samples[index])).join(';')}"/>`;
}
const move = (type) => `animateTransform attributeName="transform" type="${type}"`;
const numbers = (parts) => parts.map((part) => round(part)).join(' ');

function buildSvg(look, show) {
  const track = (tag, value, write, tolerance) => animate(tag, round(show.long), (time) => value(build(time, look, show)), write, tolerance);
  const opacity = (value) => track('animate attributeName="opacity"', (now) => [value(now)], numbers, 0.01);
  if (show.symbol) {
    const pieces = ringPieces.map((d, index) => `<path fill="${show.symbol}" d="${d}">${opacity((now) => now.blocks[index + 1].opacity)}${track(move('translate'), (now) => [0, now.blocks[index + 1].y], numbers, 0.15)}</path>`);
    return `${pieces.join('')}${windowDefs}<g clip-path="url(#window)"><g>${opacity((now) => now.blocks[7].opacity * now.strength)}${track(move('translate'), (now) => [0, now.blocks[7].y + now.down], numbers, 0.15)}${symbolBlock(show.symbol)}</g></g>`;
  }
  const block = (index) => {
    const y = (now) => [0, now.blocks[index].y + (index === 7 ? now.down - show.lift : 0)];
    const faces = [0, 1, 2].map((face) => {
      const colour = index === 7 ? look.block[face] : look.grey[face];
      const change = (name) => (index === 7 ? track(`animate attributeName="${name}"`, (now) => rgb(now.colours[face]), hex, 3) : '');
      return { line: `<path d="${corners[index][face]}" fill="${colour}" stroke="${colour}" stroke-width="1.5" stroke-linejoin="round">${change('fill')}${change('stroke')}</path>`, face: `<path d="${corners[index][face]}" fill="${colour}">${change('fill')}</path>` };
    });
    return `<g>${opacity((now) => now.blocks[index].opacity)}${track(move('translate'), y, numbers, 0.15)}${faces.map((face) => face.line).join('')}${faces.map((face) => face.face).join('')}</g>`;
  };
  const rays = look.onlyOne || show.falls ? '' :
    `${lightDefs}<g opacity="0">${opacity((now) => now.glow.opacity)}<g transform="translate(0 -10)"><g>${track(move('scale'), (now) => [now.glow.scale], numbers, 0.01)}${glowShape}</g></g></g>` +
    `<g opacity="0">${opacity((now) => now.beam.opacity)}<g>${track(move('scale'), (now) => [now.beam.x, now.beam.y], numbers, 0.01)}${beamShape}</g></g>`;
  return soften((show.alone ? [] : [0, 1, 2, 3, 4, 5, 6]).map(block).join('') + rays + inFront(block(7), show), show);
}
const floatSvg = `<animateTransform attributeName="transform" type="translate" dur="${FLOAT}s" repeatCount="indefinite" values="0 0;0 ${FLOAT_HEIGHT};0 0" keyTimes="0;.5;1" calcMode="spline" keySplines=".37 0 .63 1;.37 0 .63 1"/>`;

// ---------------------------------------------------------------- the pictures

/** x, y and k say where the cube is and how big. "back" never moves. */
const cube = (look, ink = look.plain) =>
  look.onlyOne
    ? { still: `<path fill="${ink}" fill-rule="evenodd" d="${ring}"/>`, moves: symbolBlock(ink), solid: solidBlock(look.block), symbol: ink }
    : { still: greyBlocks(look), moves: orangeBlock };
/** For pictures whose other blocks are part of the ground. */
const onlyBlock = (look) => ({ still: '', moves: look.onlyOne ? paintFaces(facePaths(0, -22), look.block) : orangeBlock });
/** The block floats at the same height above its hole in every picture. */
const aboveHole = (look, y, s, soft) => ({ y: y - 0.9 * s, k: s / 40, ...onlyBlock(look), hole: { y, lift: 58, soft } });
const textInk = (look) => (look.onlyOne ? look.plain : look.ink);
const fade = (look, y, h) => `<defs><linearGradient id="fade" x2="0" y2="1"><stop stop-color="${look.page}"/><stop offset="1" stop-color="${look.page}" stop-opacity="0"/></linearGradient></defs><rect y="${y}" width="100%" height="${h}" fill="url(#fade)"/>`;
/** The space around it is for the soft edge. */
const blur = (content, s, id = 'blur') => `<defs><filter id="${id}" x="-30%" y="-30%" width="160%" height="160%"><feGaussianBlur stdDeviation="${s}"/></filter></defs><g filter="url(#${id})">${content}</g>`;

/** The styles that SteamGridDB knows: alternate, blurred, no logo and minimal. Its "white logo" is the one colour. */
const STYLES = ['normal', 'blurred', 'nologo', 'minimal'];
/** For pictures with the name: also in 3D letters. */
const LETTERS = ['normal', '3d'];

/** A Steam cover. "land" is the ground, "logo" the cube on it and "fadeAt" where the ground runs out below the name. */
async function capsule(look, style, { w, h, land, logo, text, space, gap, fadeAt, block, minimal }) {
  if (style === 'minimal') return { w, h, page: true, back: '', x: w / 2, y: h / 2 + 5 * minimal, k: minimal, ...cube(look, look.ink) };
  if (style === 'nologo') {
    const back = ground(look, { w, h, s: block.s, fx: w / 2, fy: block.y, reach: Math.max(w, h) * 0.75, hole: true });
    return { w, h, page: true, back, x: w / 2, ...aboveHole(look, block.y, block.s) };
  }
  const blocks = ground(look, { w, h, dim: 0.45, ...land });
  const back = (style === 'blurred' ? blur(blocks, land.s * 0.17) : blocks) + fade(look, ...fadeAt) + (await nameOr(look, () => twoLines({ ...text, ink: look.ink }, gap), space, text.centred ? 0.5 : 0));
  return { w, h, page: true, back, ...logo, ...cube(look, look.ink) };
}

/** What chats show next to a link to the website. */
async function linkPreview(look, lang) {
  let back = flat(look, look.accent, 'M0 616h1200v14H0z');
  const name = async () => (await write('Kobyte', { x: 80, y: 190, size: 104, fill: look.ink })) + (await write('Launcher', { x: 80, y: 304, size: 104, fill: look.ink }));
  back += await nameOr(look, name, [80, 100, 610, 205]);
  for (const [index, line] of TAGLINES[lang].entries()) back += await write(line, { x: 80, y: 384 + index * 53, size: 38, font: 'Open Sans', fill: look.soft, paint: 'soft' });
  back += await write('kobyte.master3307.org', { x: 80, y: 514, size: 30, font: 'Open Sans', fill: look.link, paint: 'link' });
  return { w: 1200, h: 630, page: true, back, x: 930, y: 308, k: 2.06, ...cube(look, look.ink) };
}

/** A dot in a corner of the banner. */
function screw(look, x, y) {
  note('screw', 'accent', 6, [[Array.from({ length: 16 }, (_, index) => [Math.cos, Math.sin].map((way, axis) => round([x, y][axis] + 10.5 * way((index * Math.PI) / 8))))]]);
  return `<circle cx="${x}" cy="${y}" r="10.5" fill="${look.accent}"/>`;
}

const ITEMS = {
  cube: { still: 1024, moving: 512, draw: (look) => ({ left: -97, top: -97, w: 194, h: 194, room: [-119, -152, 238, 238], back: '', x: 0, y: 0, k: 1, ...cube(look) }) },
  // little empty space, so it is as big as other icons on a taskbar
  icon: { still: 1024, moving: 256, icon: true, draw: (look) => ({ left: -84, top: -84, w: 168, h: 168, back: '', x: 0, y: 0, k: 1, ...cube(look) }) },
  // only as an animation, with room for the blocks above and below
  loading: { moving: 512, motions: ['fall'], draw: (look) => ({ left: -125, top: -125, w: 250, h: 250, back: '', x: 0, y: 0, k: 1, ...cube(look) }) },
  // shortcut: with 3D letters, only the logos move, because every moving set adds some 50 MB to the repository
  title: {
    still: 2400,
    moving: 1200,
    letters: ['3d'],
    moves: true,
    draw(look) {
      const { svg: back, k, cube: [x, y] } = fit(lines3d(look, 'K*BYTE'), TITLE, [30, 30, 1140, 340], 0.5, false);
      return { w: 1200, h: 400, room: [0, -130, 1200, 530], back, x, y, k: (k * CUBE.edge * Math.sqrt(2 / 3)) / 40, ...cube(look) };
    },
  },
  // only the words, like at the top of the website
  'title-text': {
    still: 2400,
    motions: [],
    letters: ['3d'],
    draw(look) {
      const { shapes, x, y, w, h } = drawLetters(lines3d(look));
      if (scene) noteLines(lines3d(look), TITLE, [0, 0], 1, false);
      return { left: x - 5, top: y - 5, w: w + 10, h: h + 10, back: shapes, x: 0, y: 0, k: 1, still: '', moves: '' };
    },
  },
  logo: {
    still: 1944,
    moving: 972,
    letters: LETTERS,
    moves: true,
    draw(look) {
      const [first, second] = lines3d(look);
      const in3d = () => fit([{ ...first, text: 'KOBYTE LAUNCHER', second }], [TITLE[0]], [172, 10, 796, 140]).svg;
      return { left: -1, top: -1, w: 972, h: 162, room: [-1, -74, 972, 236], back: look.is3d ? in3d() : words(0, 14, { x: 169.97, y: 114.65, size: 1.35, ink: textInk(look) }), x: 69.3, y: 80, k: 1, ...cube(look) };
    },
  },
  // for small places, like the top of a page
  'logo-short': {
    still: 1200,
    moving: 600,
    letters: LETTERS,
    moves: true,
    draw(look) {
      const [w, back] = look.is3d ? [600, fit([lines3d(look)[0]], [TITLE[0]], [164, 30, 434, 104]).svg] : [500, words(0, 6, { x: 169.97, y: 114.65, size: 1.35, ink: textInk(look) })];
      return { left: -1, top: -1, w, h: 162, room: [-1, -74, w, 236], back, x: 69.3, y: 80, k: 1, ...cube(look) };
    },
  },
  'logo-stacked': { still: 1500, moving: 750, letters: LETTERS, moves: true, draw: async (look) => ({ w: 1500, h: 480, room: [0, -212, 1500, 692], back: await nameOr(look, () => twoLines({ x: 470, y: 225, size: 3.1, ink: textInk(look) }, 205), [470, 60, 1010, 360]), x: 215, y: 240, k: 2.9, ...cube(look) }) },
  card: {
    still: 1280,
    moving: 1280,
    letters: LETTERS,
    draw: async (look) => ({
      w: 1280, h: 640, page: true, x: 302, y: 320, k: 1.9, ...cube(look, look.ink),
      back: flat(look, look.accent, 'M0 0h1280v640H0zM41 41v558h1198V41z') + [[69, 66], [1211, 66], [71, 571], [1212, 571]].map(([x, y]) => screw(look, x, y)).join('') + (await nameOr(look, () => twoLines({ x: 493, y: 302, size: 1.93, ink: look.ink }, 135), [493, 180, 690, 280])),
    }),
  },
  splash: {
    still: 1152,
    moving: 576,
    letters: LETTERS,
    draw: async (look) => ({ w: 576, h: 192, page: look.panel, x: 121, y: 102, k: 0.66, ...cube(look, look.ink), back: flat(look, look.accent, 'M0 188h576v4H0z') + (await nameOr(look, () => write(NAME, { x: 206, y: 112, size: 51, fill: look.ink }), [206, 40, 340, 112])) }),
  },
  installer: {
    still: 656,
    moving: 328,
    letters: LETTERS,
    draw: async (look) => ({ w: 328, h: 604, page: look.panel, x: 164, y: 273, k: 1.18, ...cube(look, look.ink), back: flat(look, look.accent, 'M0 589h328v15H0z') + (await nameOr(look, () => write(NAME, { x: 164, y: 445, size: 39, fill: look.ink, centred: true }), [24, 395, 280, 90], 0.5)) }),
  },
  preview: { still: 1200, moving: 800, letters: LETTERS, draw: (look) => linkPreview(look, 'en') },
  'preview-de': { still: 1200, moving: 800, letters: LETTERS, draw: (look) => linkPreview(look, 'de') },
  grid: { still: 600, moving: 600, styles: STYLES, letters: LETTERS, draw: (look, style) => capsule(look, style, { w: 600, h: 900, land: { s: 62, fx: 300, fy: 700, reach: 520, top: 470 }, logo: { x: 300, y: 260, k: 2.06 }, text: { x: 300, y: 560, size: 1.48, centred: true }, space: [50, 470, 500, 200], gap: 104, fadeAt: [380, 330], block: { s: 92, y: 520 }, minimal: 2.5 }) },
  square: { still: 1024, moving: 512, styles: STYLES, letters: LETTERS, draw: (look, style) => capsule(look, style, { w: 1024, h: 1024, land: { s: 90, fx: 512, fy: 860, reach: 800, top: 560 }, logo: { x: 512, y: 300, k: 2.69 }, text: { x: 512, y: 715, size: 2.55, centred: true }, space: [100, 580, 824, 310], gap: 165, fadeAt: [460, 360], block: { s: 130, y: 590 }, minimal: 4.2 }) },
  'grid-wide': { still: 920, moving: 920, styles: STYLES, letters: LETTERS, draw: (look, style) => capsule(look, style, { w: 920, h: 430, land: { s: 62, fx: 460, fy: 330, reach: 620, top: 150 }, logo: { x: 225, y: 215, k: 1.81 }, text: { x: 400, y: 200, size: 1.42 }, space: [400, 120, 480, 190], gap: 100, fadeAt: [60, 300], block: { s: 70, y: 262 }, minimal: 1.9 }) },
  // Steam and SteamGridDB lay the logo over it, so it never has one
  hero: {
    still: 3840,
    moving: 1920,
    styles: ['normal', 'blurred', 'minimal'],
    draw(look, style) {
      // x is 18 half blocks from the left, so no thin strip is left over there
      const [w, h, s, fy] = [3840, 1240, 150, 700];
      const fx = Math.floor((18 * s * DX) / 40);
      if (style === 'minimal') return { w, h, page: true, back: '', x: fx, y: 645, k: 5, ...cube(look, look.ink) };
      const blocks = ground(look, { w, h, s, fx, fy, reach: 1750, hole: true });
      return { w, h, page: true, back: style === 'blurred' ? blur(blocks, 22) : blocks, x: fx, ...aboveHole(look, fy, s, style === 'blurred'), ...(style === 'blurred' && { moves: blur(onlyBlock(look).moves, 5, 'blur-block'), edge: 15 }) };
    },
  },
};

// ---------------------------------------------------------------- files

const svg = ([x, y, w, h], content, width) => `<svg xmlns="http://www.w3.org/2000/svg" viewBox="${[x, y, w, h].map((part) => round(part, 3)).join(' ')}"${width ? ` width="${width}"` : ''}>${content}</svg>`;
let files = 0;
/** Draws an SVG with this many pixels across. */
async function png(source, file, width) {
  const input = join(temporary, `${files++}.svg`);
  writeFileSync(input, source);
  await run('rsvg-convert', '--unlimited', '-w', width, input, '-o', file);
  rmSync(input);
}

/** Runs two at a time: this may take a while, but the computer stays usable. */
async function each(list, work) {
  const waiting = [...list.entries()];
  const one = async () => {
    for (let next; (next = waiting.shift()); ) await work(next[1], next[0]);
  };
  await Promise.all([one(), one()]);
}

const pageColour = ({ page }, look) => (page === true ? look.page : page);

/** Only the part that moves is saved again for each frame, which keeps the files small. */
async function moving(name, picture, look, motion, width, still, gif = true) {
  const isBuild = motion !== 'float';
  const view = (isBuild && picture.room) || [picture.left ?? 0, picture.top ?? 0, picture.w, picture.h];
  const scale = width / view[2];
  const height = Math.round(view[3] * scale);
  const page = picture.page ? `<rect x="${view[0]}" y="${view[1]}" width="${view[2]}" height="${view[3]}" fill="${pageColour(picture, look)}"/>` : '';
  const { x, k, hole, edge = 0 } = picture;
  const y = isBuild && hole ? hole.y : picture.y;
  const show = motion === 'fall' ? { ...FALLING, symbol: picture.symbol } : hole ? { ...inHole(hole.lift), soft: hole.soft } : { ...WHOLE, symbol: picture.symbol };
  const long = isBuild ? show.long : FLOAT;

  writeFileSync(`${name}.svg`, svg(view, page + picture.back + place(x, y, k, isBuild ? buildSvg(look, show) : `${picture.still}<g>${floatSvg}${picture.moves}</g>`)));

  const folder = mkdtempSync(join(temporary, 'frames-'));
  const back = join(folder, 'back.png');
  await png(svg(view, page + picture.back + (isBuild ? '' : place(x, y, k, picture.still))), back, width);
  const [left, right, top, bottom] = isBuild ? (hole ? [-68 - edge, 68 + edge, -122 - edge, 58 + edge] : motion === 'fall' ? [-74, 74, -168, 178] : [-74, 74, -168, 86]) : [-40 - edge, 40 + edge, -64 - edge, 34 + edge];
  const even = (value, up) => (up ? Math.ceil(value / 2) : Math.floor(value / 2)) * 2;
  const x0 = Math.max(0, even((x + left * k - view[0]) * scale));
  const y0 = Math.max(0, even((y + top * k - view[1]) * scale));
  const x1 = Math.min(width, even((x + right * k - view[0]) * scale, true));
  const y1 = Math.min(height, even((y + bottom * k - view[1]) * scale, true));
  const part = join(folder, 'part.png');
  await run('magick', back, '-crop', `${x1 - x0}x${y1 - y0}+${x0}+${y0}`, '+repage', `PNG32:${part}`);
  const behind = `data:image/png;base64,${readFileSync(part, 'base64')}`;

  const draw = (time, light) => {
    const area = [view[0] + x0 / scale, view[1] + y0 / scale, (x1 - x0) / scale, (y1 - y0) / scale];
    const content = isBuild ? buildFrame(time, look, light, show) : `<g transform="translate(0 ${round(floating(time), 3)})">${light ? picture.moves : (picture.solid ?? picture.moves)}</g>`;
    return svg(area, `<image x="${area[0]}" y="${area[1]}" width="${area[2]}" height="${area[3]}" preserveAspectRatio="none" href="${behind}"/>${place(x, y, k, content)}`);
  };
  // Floating is slow, so half as many frames are enough. Frames that look the same are one longer frame.
  const total = Math.round(long * 1000);
  const list = [];
  for (let at = 0, step; at < total; at += step) {
    step = Math.min(show.falls || (isBuild && (at / 1000 + show.start) % BUILD >= OFF) ? 40 : 80, total - at);
    const source = draw(at / 1000, true);
    if (list.at(-1)?.source === source) list.at(-1).long += step;
    else list.push({ source, long: step });
  }
  const frame = (index, type) => join(folder, `${String(index).padStart(4, '0')}.${type}`);
  await each(list, ({ source }, index) => png(source, frame(index, 'png'), x1 - x0));
  // without clear parts, a frame only needs what changed since the last one
  const onTop = Boolean(still.page);
  await each(list, async (_, index) => {
    const changed = join(folder, `changed-${index}.png`);
    if (onTop && index) await run('magick', frame(index, 'png'), frame(index - 1, 'png'), '-compose', 'ChangeMask', '-composite', `PNG32:${changed}`);
    await run('cwebp', '-quiet', '-lossless', '-near_lossless', 60, '-m', 4, onTop && index ? changed : frame(index, 'png'), '-o', frame(index, 'webp'));
  });
  // the first frame is the whole picture
  const first = join(folder, 'first.png');
  await run('magick', back, frame(0, 'png'), '-geometry', `+${x0}+${y0}`, '-compose', 'Copy', '-composite', `PNG32:${first}`);
  await run('cwebp', '-quiet', '-lossless', '-m', 6, first, '-o', frame(0, 'webp'));
  await run('webpmux', ...list.flatMap(({ long: ms }, index) => ['-frame', frame(index, 'webp'), `+${ms}+${index ? `${x0}+${y0}` : '0+0'}+0${onTop ? '+b' : '-b'}`]), '-loop', 0, '-bgcolor', '0,0,0,0', '-o', `${name}.webp`);

  if (!still.page && gif) {
    const gifs = mkdtempSync(join(temporary, 'gif-'));
    const step = isBuild ? 40 : 80;
    await each(Array.from({ length: Math.ceil(total / step) }), async (_, index) => {
      const target = join(gifs, `${String(index).padStart(4, '0')}.png`);
      const piece = join(gifs, `part-${index}.png`);
      await png(draw((index * step) / 1000, false), piece, x1 - x0);
      await run('magick', back, piece, '-geometry', `+${x0}+${y0}`, '-compose', 'Copy', '-composite', `PNG32:${target}`);
      rmSync(piece);
    });
    await run('ffmpeg', '-v', 'error', '-y', '-threads', 2, '-framerate', 1000 / step, '-i', join(gifs, '%04d.png'), '-filter_complex', 'split[a][b];[a]palettegen=reserve_transparent=1[p];[b][p]paletteuse=dither=none:alpha_threshold=128', '-loop', 0, `${name}.gif`);
    rmSync(gifs, { recursive: true });
  }
  rmSync(folder, { recursive: true });
  return { width, height, types: ['svg', 'webp', ...(still.page || !gif ? [] : ['gif'])] };
}

/** The container of macOS icons: a name, the size and a PNG for each. */
function icns(pictures) {
  const parts = pictures.map(([type, data]) => {
    const head = Buffer.alloc(8);
    head.write(type);
    head.writeUInt32BE(data.length + 8, 4);
    return Buffer.concat([head, data]);
  });
  const head = Buffer.alloc(8);
  head.write('icns');
  head.writeUInt32BE(parts.reduce((sum, part) => sum + part.length, 8), 4);
  return Buffer.concat([head, ...parts]);
}

mkdirSync(out, { recursive: true });
const only3d = process.argv.includes('3d');
const onlyScenes = process.argv.includes('scenes');
const only = process.argv.slice(2).filter((name) => !['3d', 'scenes', 'surface'].includes(name));
const listFile = join(root, 'website/src/brand.json');
const before = (only.length || only3d || onlyScenes) && existsSync(listFile) ? JSON.parse(readFileSync(listFile, 'utf8')) : [];
const listed = [];
const scenes = [];
for (const [item, { still, moving: small, styles = ['normal'], motions = ['float', 'build'], letters = ['normal'], moves, icon, draw }] of Object.entries(ITEMS)) {
  // pictures without the name look the same with both letters
  const kinds = styles.flatMap((style) => letters.filter((kind) => kind === 'normal' || ['normal', 'blurred'].includes(style)).map((kind) => [style, kind]));
  // blurred is the same in 3D, but drawn with a blur
  for (const [style, kind] of kinds.filter(([name]) => name !== 'blurred')) {
    scene = { item, style, letters: kind, parts: [] };
    const { left = 0, top = 0, w, h, x, y, k, page, still: hasCube, moves: hasBlock, hole } = await draw({ ...inOrange(LOOKS.dark), is3d: kind === '3d' }, style);
    const { parts, ground: land, eye } = scene;
    scene = undefined;
    scenes.push({
      item, style, letters: kind, left: round(left), top: round(top), w: round(w), h: round(h), page: page === true ? 'page' : page ? 'panel' : '', parts,
      ...((hasCube || hasBlock) && { cube: { x: round(x), y: round(y), k: round(k, 4), alone: Boolean(hole) } }), ...(land && { ground: land }), ...(eye && { eye }),
    });
  }
  if (onlyScenes || (only.length && !only.includes(item))) {
    listed.push(...before.filter((entry) => entry.item === item));
    continue;
  }
  for (const [style, kind] of kinds) {
    if (only3d && kind === 'normal') {
      listed.push(...before.filter((entry) => entry.item === item && entry.style === style && entry.letters === kind));
      continue;
    }
    for (const [lookName, colour] of Object.keys(LOOKS).flatMap((name) => [[name, 'orange'], [name, 'plain']])) {
      const look = { ...(colour === 'plain' ? inOneColour : inOrange)(LOOKS[lookName]), is3d: kind === '3d' };
      const picture = await draw(look, style);
      // the ring is a bit bigger than the cube
      if (picture.symbol) picture.k *= 80 / 84;
      const base = [item, ...(style === 'normal' ? [] : [style]), ...(kind === '3d' && letters.length > 1 ? [kind] : []), ...(colour === 'plain' ? [colour] : []), lookName].join('-');
      const add = (motion, name, { width, height, types }) =>
        listed.push({ item, style, letters: kind, look: lookName, colour, motion, name, width, height, files: Object.fromEntries(types.map((type) => [type, statSync(join(out, `${name}.${type}`)).size])) });
      const view = [picture.left ?? 0, picture.top ?? 0, picture.w, picture.h];
      const page = picture.page ? `<rect width="${picture.w}" height="${picture.h}" fill="${pageColour(picture, look)}"/>` : '';
      const file = join(out, base);
      if (still) {
        const source = svg(view, page + picture.back + place(picture.x, picture.y, picture.k, picture.still + picture.moves));
        writeFileSync(`${file}.svg`, source);
        await png(source, `${file}.png`, still);
        await run('magick', `${file}.png`, '-strip', '-define', 'png:compression-level=9', `${picture.page ? 'PNG24' : 'PNG32'}:${file}.png`);
        await run('cwebp', '-quiet', '-lossless', '-m', 6, `${file}.png`, '-o', `${file}.webp`);
        const types = ['svg', 'png', 'webp'];
        if (icon) {
          // everything Windows asks for, also when its display is scaled to 125 or 150 percent
          const sizes = [16, 20, 24, 32, 40, 48, 64, 96, 128, 256, 512, 1024];
          for (const size of sizes) await png(source, join(temporary, `icon-${size}.png`), size);
          await run('magick', ...sizes.filter((size) => size <= 256).map((size) => join(temporary, `icon-${size}.png`)), `${file}.ico`);
          writeFileSync(`${file}.icns`, icns([['ic07', 128], ['ic08', 256], ['ic09', 512], ['ic10', 1024]].map(([type, size]) => [type, readFileSync(join(temporary, `icon-${size}.png`))])));
          types.push('ico', 'icns');
        }
        add('still', base, { width: still, height: Math.round((still * picture.h) / picture.w), types });
      }
      if (kind === 'normal' || moves) for (const motion of motions) add(motion, `${base}-${motion}`, await moving(`${file}-${motion}`, picture, look, motion, small, picture, kind === 'normal'));
      console.log(base);
    }
  }
}
// the title at the top of the website, whose colours change with the page
const dark = (share) => `color-mix(in srgb, var(--accent-dark) ${share}%, #000000)`;
// the depth of the first line has a bit of the cubes' colour, but always stands out from the page, also with own dark colours
const depth = (side, share) => `color-mix(in srgb, var(--block-${side}) 40%, color-mix(in srgb, var(--ink) ${share}%, var(--page)))`;
const { shapes, pieces, x, y, w, h } = drawLetters([
  { text: 'KOBYTE', front: ['var(--ink)', 'var(--ink)'], sides: { up: depth('top', 48), left: depth('left', 42), right: depth('right', 24), down: depth('left', 34) } },
  { text: 'LAUNCHER', front: ['var(--accent-light)', 'var(--accent)'], sides: { up: 'var(--accent-dark)', left: dark(88), right: dark(55), down: dark(73) } },
]);
// The letters on their own: they fall into place like the blocks of the logo (Home.css). Their depth goes towards the middle, so
// those have to be drawn last, or it would lie over them.
const blocks = pieces.flatMap((letters, row) =>
  letters
    .map((shape, index) => ({ shape, index, away: Math.abs(index - (letters.length - 1) / 2) }))
    .toSorted((a, b) => b.away - a.away)
    .map(({ shape, index }) => `<g style="--at:${(row * 0.3 + index * (row ? 0.05 : 0.07)).toFixed(2)}s;--turn:${index % 2 ? 7 : -7}deg${row ? ';--high:-26px' : ''}">${shape}</g>`),
).join('');
writeFileSync(join(root, 'website/src/title.json'), `${JSON.stringify({ viewBox: [x - 1, y - 1, w + 2, h + 2].map((value) => round(value)).join(' '), shapes, blocks }, null, 1)}\n`);
// the layers of the glowing surface, next to each other
if (process.argv.includes('surface') || !(only.length || only3d || onlyScenes)) {
  const layers = energy();
  const pixels = Buffer.alloc(layers.length * SURFACE ** 2);
  for (const [place, layer] of layers.entries()) for (const [index, value] of layer.entries()) pixels[(Math.floor(index / SURFACE) * layers.length + place) * SURFACE + (index % SURFACE)] = Math.round(value * 255);
  const input = join(temporary, 'surface.pgm');
  writeFileSync(input, Buffer.concat([Buffer.from(`P5 ${layers.length * SURFACE} ${SURFACE} 255\n`), pixels]));
  await run('magick', input, `${input}.png`);
  await run('cwebp', '-quiet', '-q', 92, '-m', 6, `${input}.png`, '-o', join(root, 'website/src/brand3d/surface.webp'));

  // how it is at the start, for the home page without a graphics card (still.ts): fewer steps of brightness, and only their
  // differences, make it small
  const light = lightFrom(pixels);
  const parts = [0.25, 0.75];
  const still = ['block', 'letters'].flatMap((on) =>
    Array.from({ length: STILL ** 2 }, (_, index) => {
      const near = parts.flatMap((down) => parts.map((right) => light(on, ((index % STILL) + right) / STILL, (Math.floor(index / STILL) + down) / STILL)));
      return Math.round((near.reduce((sum, value) => sum + value) / near.length) * 63) * 4;
    }),
  );
  // the side of the block for the launcher (CubeSurface.java)
  writeFileSync(input, Buffer.concat([Buffer.from(`P5 ${STILL} ${STILL} 255\n`), Buffer.from(still.slice(0, STILL ** 2))]));
  await run('magick', input, '-strip', join(root, 'src/main/resources/assets/image/surface.png'));
  writeFileSync(join(root, 'website/src/brand3d/still.bin'), deflateRawSync(Uint8Array.from(still, (value, index) => value - (still[index - 1] ?? 0)), { level: 9 }));
}
// a line for each, so that changes can be seen
writeFileSync(join(root, 'website/src/brand3d/scenes.json'), `[\n${scenes.map((each) => JSON.stringify(each)).join(',\n')}\n]\n`);
writeFileSync(listFile, `${JSON.stringify(listed, null, 1)}\n`);
const known = new Set(listed.flatMap(({ name, files: types }) => Object.keys(types).map((type) => `${name}.${type}`)));
for (const file of readdirSync(out)) if (!known.has(file)) rmSync(join(out, file));
rmSync(temporary, { recursive: true });
