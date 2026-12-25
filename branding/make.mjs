// Draws every picture of the brand page (website/src/pages/Brand.tsx) into website/public/brand, dark and light, still and
// moving, and lists them in website/src/brand.json. Everything is made of the same few shapes, so a change here changes all.
//   node branding/make.mjs            all of them, takes some minutes
//   node branding/make.mjs cube grid  only these
// Needs rsvg-convert (librsvg), cwebp and webpmux (libwebp), magick (ImageMagick), ffmpeg and woff2_decompress (woff2).
import { execFile } from 'node:child_process';
import { copyFileSync, existsSync, mkdirSync, mkdtempSync, readdirSync, readFileSync, rmSync, statSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { promisify } from 'node:util';

const root = join(import.meta.dirname, '..');
const out = join(root, 'website/public/brand');
const temporary = mkdtempSync(join(tmpdir(), 'kobyte-brand-'));
const exec = promisify(execFile);
const run = (program, ...args) => exec('nice', ['-n', '19', program, ...args.map(String)], { maxBuffer: 1e8 });
const round = (value, digits = 2) => Number(value.toFixed(digits));

// ---------------------------------------------------------------- colours

const ORANGE = ['#ffa64d', '#f57900', '#a85400'];
/** Of blocks: top, left and right side. The orange is the same everywhere. "far" is the ground at the edges. */
const LOOKS = {
  // plain: for the versions in one colour, panel: behind the launcher's pictures
  dark: { page: '#1c1c1c', ink: '#ffffff', plain: '#ffffff', panel: '#2e2e2e', soft: '#cecece', link: '#ffa64d', grey: ['#6a6a6a', '#4a4a4a', '#333333'], far: ['#242424', '#202020', '#1c1c1c'] },
  light: { page: '#e6e6e6', ink: '#1c1c1c', plain: '#000000', panel: '#ebebeb', soft: '#3b3b3b', link: '#7a3c00', grey: ['#f7f7f7', '#d2d2d2', '#b2b2b2'], far: ['#e9e9e9', '#e0e0e0', '#d6d6d6'] },
};
const rgb = (colour) => [1, 3, 5].map((at) => parseInt(colour.slice(at, at + 2), 16));
const hex = (parts) => `#${parts.map((part) => Math.round(part).toString(16).padStart(2, '0')).join('')}`;
const mix = (a, b, t) => hex(rgb(a).map((part, index) => part + (rgb(b)[index] - part) * t));

// ---------------------------------------------------------------- shapes, with a block edge of 40 around the middle of the cube

const logo = readFileSync(join(root, '.github/logo-dark.svg'), 'utf8');
const symbol = readFileSync(join(root, 'src/main/resources/assets/image/kobyte-launcher-symbolic.svg'), 'utf8');
const cubePaths = logo.match(/<g transform="translate\(69\.3 80\)">(.*?)<\/g>/s)[1];
const at = cubePaths.indexOf('<path fill="#f57900"');
const orangeBlock = cubePaths.slice(at);
const greyBlocks = (look) => cubePaths.slice(0, at).replace(/#6a6a6a|#4a4a4a|#333/g, (colour) => look.grey[['#6a6a6a', '#4a4a4a', '#333'].indexOf(colour)]);
const [symbolRing, ...symbolBlock] = symbol.match(/<path.*?\/>/g).map((path) => path.replace(' opacity="1"', ''));
const letters = [...logo.matchAll(/<path transform="translate\(([\d.]+)\)" d="([^"]+)"\/>/g)].map(([, x, d]) => ({ x: Number(x), d }));

function words(from, to, { x, y, size, ink, centred }) {
  const some = letters.slice(from, to);
  const xs = some.flatMap((letter) => [...letter.d.matchAll(/[ML] (-?[\d.]+) /g)].map(([, value]) => letter.x + Number(value)));
  const [left, right] = [Math.min(...xs), Math.max(...xs)];
  const start = x - (centred ? (left + right) / 2 : left) * size;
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
async function write(text, { x, y, size, font = 'Oswald', fill, centred }) {
  const input = join(fonts, 'text.svg');
  writeFileSync(input, `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 4000 4000"><text x="${x}" y="${y}" font-family="${font}" font-size="${size}"${centred ? ' text-anchor="middle"' : ''}>${text}</text></svg>`);
  const { stdout } = await exec('rsvg-convert', ['-f', 'svg', input], { env: { ...process.env, FONTCONFIG_FILE: join(fonts, 'fonts.conf') }, maxBuffer: 1e8 });
  return [...stdout.matchAll(/ d="([^"]+)"/g)].map(([, d]) => `<path fill="${fill}" d="${d.replace(/-?\d+\.\d+/g, (value) => round(Number(value), 1))}"/>`).join('');
}
const NAME = 'Kobyte Launcher';
const TAGLINES = {
  en: ['Install a modpack and play. The', 'launcher takes care of the rest.'],
  de: ['Modpack installieren und losspielen.', 'Der Rest läuft von selbst.'],
};

const DX = 34.64;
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
  const [dx, dy] = [s * 0.866, s * 0.5];
  const size = Math.trunc(w / dx + h / dy) + 6;
  const height = (a, b) => Math.round(1.5 * Math.sin(a * 0.55 + 1) + 1.3 * Math.cos(b * 0.47) + 1.1 * Math.sin((a + b) * 0.31 + 0.6));
  let all = '';
  for (let row = -2 * size; row < 2 * size; row++)
    for (let a = Math.max(-size, row - size + 1); a < Math.min(size, row + size + 1); a++) {
      const b = row - a;
      const near = Math.max(Math.abs(a), Math.abs(b));
      const x = fx + (a - b) * dx;
      const y = fy + row * dy - (near === 1 ? 0 : height(a, b) - height(0, 0)) * s;
      if (x < -dx * 2 || x > w + dx * 2 || y - s > h + s * 2 || fy + row * dy < top) continue;
      const away = Math.min(1, Math.hypot(x - fx, (y - fy) * 1.25) / reach) ** 0.8;
      const colours = look.grey.map((colour, face) => mix(mix(colour, look.far[face], away * 0.93), look.page, dim));
      all += paintFaces(facePaths(x, near === 0 && hole ? y + s : y, s, s * 9), colours);
    }
  return all;
}
const place = (x, y, k, content) => `<g transform="translate(${round(x)} ${round(y)}) scale(${round(k, 4)})">${content}</g>`;

// ---------------------------------------------------------------- movement

/** Like cubic-bezier() in CSS. */
const curve = (x1, y1, x2, y2) => (x) => {
  const value = (t, a, b) => 3 * a * t * (1 - t) ** 2 + 3 * b * t * t * (1 - t) + t ** 3;
  let [low, high] = [0, 1];
  for (let step = 0; step < 30; step++) value((low + high) / 2, x1, x2) < x ? (low = (low + high) / 2) : (high = (low + high) / 2);
  return value(low, y1, y2);
};
const ease = curve(0.25, 0.1, 0.25, 1);
const easeIn = curve(0.42, 0, 1, 1);
const easeOut = curve(0, 0, 0.58, 1);
const linear = (t) => t;
/** Between [time, value, curve to the next] like @keyframes. Before the first and after the last, their value stays. */
function frames(list, time) {
  const next = list.findIndex(([start]) => start > time);
  if (next === 0) return list[0][1];
  if (next < 0) return list.at(-1)[1];
  const [start, from, how = ease] = list[next - 1];
  const [end, to] = list[next];
  const t = how((time - start) / (end - start));
  return typeof from === 'string' ? mix(from, to, t) : from + (to - from) * t;
}

const FLOAT = 4.8;
const FLOAT_HEIGHT = 3;
const floating = (time) => (FLOAT_HEIGHT * (1 - Math.cos((2 * Math.PI * time) / FLOAT))) / 2;

// The same movements as on the home page (website/src/components/BlockShow.css), as one loop that starts at rest: the block
// floats, its light fails, it sinks, the blocks fly off, and everything builds up again.
const OFF = FLOAT;
const FLY = OFF + 1.35;
const DROP = OFF + 3;
const BUILD = DROP + 3.76;
const fall = curve(0.45, 0, 0.8, 0.7);
const drop = (t) => ({
  y: frames([[0, -80, fall], [0.75, 0, easeOut], [0.87, -1.5, easeIn], [1, 0]], t),
  opacity: frames([[0, 0, fall], [0.25, 1]], t),
});
const HOT = [['#f57900', '#ffd9a8'], ['#a85400', '#ffb566'], ['#7a2e00', '#e07a1a']];

function build(time, look) {
  const blocks = Array.from({ length: 8 }, (_, index) => {
    const wait = index * 0.09;
    return time < DROP ? drop(1 - (time - FLY - 0.63 + wait) / 0.5) : drop((time - DROP - wait) / 0.5);
  });
  const down =
    time < OFF
      ? floating(time)
      : frames([[OFF, 0], [OFF + 0.45, 0, curve(0.55, 0, 0.9, 0.7)], [OFF + 0.8, 22, easeOut], [OFF + 0.9, 20.5, easeIn], [OFF + 1, 22], [DROP + 1.7, 22, curve(0.55, 0, 0.1, 1)], [DROP + 3.4, 0]], time);
  const colours = ORANGE.map((orange, face) => {
    const grey = look.grey[face];
    const [hot, bright] = HOT[face];
    const [on, long] = [DROP + 1.35, 1.6];
    return frames([[OFF, orange], [OFF + 0.21, mix(orange, grey, 0.65)], [OFF + 0.34, mix(orange, grey, 0.3)], [OFF + 0.75, grey], [on, grey, easeIn], [on + 0.38 * long, hot], [on + 0.52 * long, bright, easeOut], [on + long, orange]], time);
  });
  const [glow, beam] = [DROP + 1.35, DROP + 2];
  return {
    blocks,
    down,
    colours,
    glow: { opacity: frames([[glow, 0], [glow + 0.96, 0.65], [glow + 2.4, 0]], time), scale: frames([[glow, 0.5], [glow + 0.96, 1.1]], time) },
    beam: {
      opacity: time < beam ? 0 : frames([[beam, 0.6, curve(0.2, 0.6, 0.3, 1)], [beam + 0.49, 0.55], [beam + 1.4, 0]], time),
      x: frames([[beam + 0.49, 1], [beam + 1.4, 0.6]], time),
      y: frames([[beam, 0.001, curve(0.2, 0.6, 0.3, 1)], [beam + 0.49, 0.85]], time),
    },
  };
}
const corners = [0, 1].flatMap((z) => [[0, 0, z], [1, 0, z], [0, 1, z], [1, 1, z]]).map(([x, y, z]) => facePaths((x - y) * DX, (x + y) * 20 - z * 40));
const lightDefs =
  '<defs><radialGradient id="glow"><stop stop-color="#ffa64d"/><stop offset=".45" stop-color="#f57900" stop-opacity=".45"/><stop offset="1" stop-color="#f57900" stop-opacity="0"/></radialGradient>' +
  '<linearGradient id="beam" x2="0" y1="1" y2="0"><stop stop-color="#ffe3bf"/><stop offset=".4" stop-color="#ffa64d" stop-opacity=".7"/><stop offset="1" stop-color="#f57900" stop-opacity="0"/></linearGradient></defs>';
const glowShape = '<circle r="60" fill="url(#glow)"/>';
const beamShape = `<path fill="url(#beam)" d="M-${DX}-20L0 0 ${DX}-20V-140H-${DX}z"/>`;

/** One moment of the loop. GIF has no half transparent colours, so there it goes without the light. */
function buildFrame(time, look, light) {
  const now = build(time, look);
  const block = (index) => `<g opacity="${round(now.blocks[index].opacity, 3)}" transform="translate(0 ${round(now.blocks[index].y + (index === 7 ? now.down - 22 : 0), 3)})">${paintFaces(corners[index], index === 7 ? now.colours : look.grey)}</g>`;
  const rays = !light ? '' : lightDefs + `<g opacity="${round(now.glow.opacity, 3)}" transform="translate(0 -10) scale(${round(now.glow.scale, 3)})">${glowShape}</g><g opacity="${round(now.beam.opacity, 3)}" transform="scale(${round(now.beam.x, 3)} ${round(now.beam.y, 3)})">${beamShape}</g>`;
  return [0, 1, 2, 3, 4, 5, 6].map(block).join('') + rays + block(7);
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

function buildSvg(look) {
  const track = (tag, value, write, tolerance) => animate(tag, round(BUILD), (time) => value(build(time, look)), write, tolerance);
  const opacity = (value) => track('animate attributeName="opacity"', (now) => [value(now)], numbers, 0.01);
  const block = (index) => {
    const y = (now) => [0, now.blocks[index].y + (index === 7 ? now.down - 22 : 0)];
    const faces = [0, 1, 2].map((face) => {
      const colour = index === 7 ? ORANGE[face] : look.grey[face];
      const change = (name) => (index === 7 ? track(`animate attributeName="${name}"`, (now) => rgb(now.colours[face]), hex, 3) : '');
      return { line: `<path d="${corners[index][face]}" fill="${colour}" stroke="${colour}" stroke-width="1.5" stroke-linejoin="round">${change('fill')}${change('stroke')}</path>`, face: `<path d="${corners[index][face]}" fill="${colour}">${change('fill')}</path>` };
    });
    return `<g>${opacity((now) => now.blocks[index].opacity)}${track(move('translate'), y, numbers, 0.15)}${faces.map((face) => face.line).join('')}${faces.map((face) => face.face).join('')}</g>`;
  };
  const rays =
    `<g opacity="0">${opacity((now) => now.glow.opacity)}<g transform="translate(0 -10)"><g>${track(move('scale'), (now) => [now.glow.scale], numbers, 0.01)}${glowShape}</g></g></g>` +
    `<g opacity="0">${opacity((now) => now.beam.opacity)}<g>${track(move('scale'), (now) => [now.beam.x, now.beam.y], numbers, 0.01)}${beamShape}</g></g>`;
  return lightDefs + [0, 1, 2, 3, 4, 5, 6].map(block).join('') + rays + block(7);
}
const floatSvg = `<animateTransform attributeName="transform" type="translate" dur="${FLOAT}s" repeatCount="indefinite" values="0 0;0 ${FLOAT_HEIGHT};0 0" keyTimes="0;.5;1" calcMode="spline" keySplines=".37 0 .63 1;.37 0 .63 1"/>`;

// ---------------------------------------------------------------- the pictures

/** x, y and k say where the cube is and how big. "back" never moves. */
const colourCube = (look) => ({ still: greyBlocks(look), moves: orangeBlock, canBuild: true });
const plainCube = (look, ink = look.plain) => ({ still: `<g fill="${ink}">${symbolRing}</g>`, moves: `<g fill="${ink}">${symbolBlock.join('')}</g>` });
const onlyBlock = () => ({ still: '', moves: orangeBlock });
const fade = (look, y, h) => `<defs><linearGradient id="fade" x2="0" y2="1"><stop stop-color="${look.page}"/><stop offset="1" stop-color="${look.page}" stop-opacity="0"/></linearGradient></defs><rect y="${y}" width="100%" height="${h}" fill="url(#fade)"/>`;
/** The space around it is for the soft edge. */
const blur = (content, s, id = 'blur') => `<defs><filter id="${id}" x="-30%" y="-30%" width="160%" height="160%"><feGaussianBlur stdDeviation="${s}"/></filter></defs><g filter="url(#${id})">${content}</g>`;

/** The styles that SteamGridDB knows: alternate, blurred, white logo, no logo and minimal. */
const STYLES = ['normal', 'blurred', 'plain', 'nologo', 'minimal'];

function capsule(look, style, { w, h, land, cube, text, gap, fadeAt, block, minimal }) {
  if (style === 'minimal') return { w, h, page: true, back: '', x: w / 2, y: h / 2 + 5 * minimal, k: minimal, ...colourCube(look), canBuild: false };
  if (style === 'nologo') {
    const back = ground(look, { w, h, s: block.s, fx: w / 2, fy: block.y, reach: Math.max(w, h) * 0.75, hole: true });
    return { w, h, page: true, back, x: w / 2, y: block.y - 1.1 * block.s + (22 * block.s) / 40, k: block.s / 40, ...onlyBlock() };
  }
  const blocks = ground(look, { w, h, dim: 0.45, ...land });
  const back = (style === 'blurred' ? blur(blocks, land.s * 0.17) : blocks) + fade(look, ...fadeAt) + twoLines({ ...text, ink: look.ink }, gap);
  return { w, h, page: true, back, ...cube, ...(style === 'plain' ? plainCube(look, look.ink) : colourCube(look)), canBuild: style === 'normal' };
}

/** What chats show next to a link to the website. */
async function linkPreview(look, lang) {
  let back = '<path fill="#f57900" d="M0 616h1200v14H0z"/>';
  back += await write('Kobyte', { x: 80, y: 190, size: 104, fill: look.ink });
  back += await write('Launcher', { x: 80, y: 304, size: 104, fill: look.ink });
  for (const [index, line] of TAGLINES[lang].entries()) back += await write(line, { x: 80, y: 384 + index * 53, size: 38, font: 'Open Sans', fill: look.soft });
  back += await write('kobyte.master3307.org', { x: 80, y: 514, size: 30, font: 'Open Sans', fill: look.link });
  return { w: 1200, h: 630, page: true, back, x: 930, y: 308, k: 2.06, ...colourCube(look) };
}

const ITEMS = {
  cube: { still: 1024, moving: 512, draw: (look) => ({ left: -97, top: -97, w: 194, h: 194, room: [-119, -152, 238, 238], back: '', x: 0, y: 0, k: 1, ...colourCube(look) }) },
  // little empty space, so it is as big as other icons on a taskbar
  icon: { still: 1024, moving: 256, icon: true, draw: (look) => ({ left: -84, top: -84, w: 168, h: 168, back: '', x: 0, y: 0, k: 1, ...colourCube(look), canBuild: false }) },
  'icon-plain': { still: 1024, moving: 256, icon: true, draw: (look) => ({ left: -84, top: -84, w: 168, h: 168, back: '', x: 0, y: 0, k: 1, ...plainCube(look) }) },
  logo: { still: 1944, moving: 972, draw: (look) => ({ left: -1, top: -1, w: 972, h: 162, room: [-1, -74, 972, 236], back: words(0, 14, { x: 169.97, y: 114.65, size: 1.35, ink: look.ink }), x: 69.3, y: 80, k: 1, ...colourCube(look) }) },
  'logo-stacked': { still: 1500, moving: 750, draw: (look) => ({ w: 1500, h: 480, room: [0, -212, 1500, 692], back: twoLines({ x: 470, y: 225, size: 3.1, ink: look.ink }, 205), x: 215, y: 240, k: 2.9, ...colourCube(look) }) },
  'cube-plain': { still: 1024, moving: 512, draw: (look) => ({ left: -97, top: -97, w: 194, h: 194, back: '', x: 0, y: 0, k: 1, ...plainCube(look) }) },
  'logo-plain': { still: 1500, moving: 750, draw: (look) => ({ w: 1500, h: 480, back: twoLines({ x: 470, y: 225, size: 3.1, ink: look.plain }, 205), x: 215, y: 240, k: 2.76, ...plainCube(look) }) },
  card: {
    still: 1280,
    moving: 1280,
    draw: (look) => ({
      w: 1280, h: 640, page: true, x: 302, y: 320, k: 1.9, ...colourCube(look),
      back: `<path fill="#f57900" fill-rule="evenodd" d="M0 0h1280v640H0zM41 41v558h1198V41z"/>${[[69, 66], [1211, 66], [71, 571], [1212, 571]].map(([x, y]) => `<circle cx="${x}" cy="${y}" r="10.5" fill="#f57900"/>`).join('')}${twoLines({ x: 493, y: 302, size: 1.93, ink: look.ink }, 135)}`,
    }),
  },
  splash: {
    still: 1152,
    moving: 576,
    draw: async (look) => ({ w: 576, h: 192, page: look.panel, x: 121, y: 102, k: 0.66, ...colourCube(look), back: '<path fill="#f57900" d="M0 188h576v4H0z"/>' + (await write(NAME, { x: 206, y: 112, size: 51, fill: look.ink })) }),
  },
  installer: {
    still: 656,
    moving: 328,
    draw: async (look) => ({ w: 328, h: 604, page: look.panel, x: 164, y: 273, k: 1.18, ...colourCube(look), back: '<path fill="#f57900" d="M0 589h328v15H0z"/>' + (await write(NAME, { x: 164, y: 445, size: 39, fill: look.ink, centred: true })) }),
  },
  preview: { still: 1200, moving: 800, draw: (look) => linkPreview(look, 'en') },
  'preview-de': { still: 1200, moving: 800, draw: (look) => linkPreview(look, 'de') },
  grid: { still: 600, moving: 600, styles: STYLES, draw: (look, style) => capsule(look, style, { w: 600, h: 900, land: { s: 62, fx: 300, fy: 700, reach: 520, top: 470 }, cube: { x: 300, y: 260, k: 2.06 }, text: { x: 300, y: 560, size: 1.48, centred: true }, gap: 104, fadeAt: [380, 330], block: { s: 92, y: 520 }, minimal: 2.5 }) },
  square: { still: 1024, moving: 512, styles: STYLES, draw: (look, style) => capsule(look, style, { w: 1024, h: 1024, land: { s: 90, fx: 512, fy: 860, reach: 800, top: 560 }, cube: { x: 512, y: 300, k: 2.69 }, text: { x: 512, y: 715, size: 2.55, centred: true }, gap: 165, fadeAt: [460, 360], block: { s: 130, y: 590 }, minimal: 4.2 }) },
  'grid-wide': { still: 920, moving: 920, styles: STYLES, draw: (look, style) => capsule(look, style, { w: 920, h: 430, land: { s: 62, fx: 460, fy: 330, reach: 620, top: 150 }, cube: { x: 225, y: 215, k: 1.81 }, text: { x: 400, y: 200, size: 1.42 }, gap: 100, fadeAt: [60, 300], block: { s: 70, y: 262 }, minimal: 1.9 }) },
  // Steam and SteamGridDB lay the logo over it, so it never has one
  hero: {
    still: 3840,
    moving: 1920,
    styles: ['normal', 'blurred', 'minimal'],
    draw(look, style) {
      const [w, h, s, fx, fy] = [3840, 1240, 150, 2350, 700];
      if (style === 'minimal') return { w, h, page: true, back: '', x: fx, y: 645, k: 5, ...colourCube(look), canBuild: false };
      const blocks = ground(look, { w, h, s, fx, fy, reach: 1750, hole: true });
      return { w, h, page: true, back: style === 'blurred' ? blur(blocks, 22) : blocks, x: fx, y: fy - 1.45 * s + 82.5, k: s / 40, ...onlyBlock(), ...(style === 'blurred' && { moves: blur(orangeBlock, 5, 'blur-block'), edge: 15 }) };
    },
  },
};

// ---------------------------------------------------------------- files

const svg = ([x, y, w, h], content, width) => `<svg xmlns="http://www.w3.org/2000/svg" viewBox="${[x, y, w, h].map((part) => round(part, 3)).join(' ')}"${width ? ` width="${width}"` : ''}>${content}</svg>`;
let files = 0;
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
async function moving(name, picture, look, motion, width, still) {
  const isBuild = motion === 'build';
  const view = (isBuild && picture.room) || [picture.left ?? 0, picture.top ?? 0, picture.w, picture.h];
  const scale = width / view[2];
  const height = Math.round(view[3] * scale);
  const page = picture.page ? `<rect x="${view[0]}" y="${view[1]}" width="${view[2]}" height="${view[3]}" fill="${pageColour(picture, look)}"/>` : '';
  const { x, y, k, edge = 0 } = picture;
  const long = isBuild ? BUILD : FLOAT;

  writeFileSync(`${name}.svg`, svg(view, page + picture.back + place(x, y, k, isBuild ? buildSvg(look) : `${picture.still}<g>${floatSvg}${picture.moves}</g>`)));

  const folder = mkdtempSync(join(temporary, 'frames-'));
  const back = join(folder, 'back.png');
  await png(svg(view, page + picture.back + (isBuild ? '' : place(x, y, k, picture.still))), back, width);
  const [left, right, top, bottom] = isBuild ? [-72, 72, -164, 84] : [-40 - edge, 40 + edge, -64 - edge, 34 + edge];
  const even = (value, up) => (up ? Math.ceil(value / 2) : Math.floor(value / 2)) * 2;
  const x0 = Math.max(0, even((x + left * k - view[0]) * scale));
  const y0 = Math.max(0, even((y + top * k - view[1]) * scale));
  const x1 = Math.min(width, even((x + right * k - view[0]) * scale, true));
  const y1 = Math.min(height, even((y + bottom * k - view[1]) * scale, true));
  const part = join(folder, 'part.png');
  await run('magick', back, '-crop', `${x1 - x0}x${y1 - y0}+${x0}+${y0}`, '+repage', `PNG32:${part}`);
  const behind = `data:image/png;base64,${readFileSync(part, 'base64')}`;

  const STEP = 40;
  const count = Math.round((long * 1000) / STEP);
  const draw = (time, light) => {
    const area = [view[0] + x0 / scale, view[1] + y0 / scale, (x1 - x0) / scale, (y1 - y0) / scale];
    const content = isBuild ? buildFrame(time, look, light) : `<g transform="translate(0 ${round(floating(time), 3)})">${picture.moves}</g>`;
    return svg(area, `<image x="${area[0]}" y="${area[1]}" width="${area[2]}" height="${area[3]}" preserveAspectRatio="none" href="${behind}"/>${place(x, y, k, content)}`);
  };
  // frames that look the same are one longer frame
  const list = [];
  for (let index = 0; index < count; index++) {
    const source = draw((index * STEP) / 1000, true);
    if (list.at(-1)?.source === source) list.at(-1).long += STEP;
    else list.push({ source, long: STEP });
  }
  const frame = (index, type) => join(folder, `${String(index).padStart(4, '0')}.${type}`);
  await each(list, async ({ source }, index) => {
    await png(source, frame(index, 'png'), x1 - x0);
    await run('cwebp', '-quiet', '-lossless', '-near_lossless', 60, '-m', 4, frame(index, 'png'), '-o', frame(index, 'webp'));
  });
  // the first frame is the whole picture
  const first = join(folder, 'first.png');
  await run('magick', back, frame(0, 'png'), '-geometry', `+${x0}+${y0}`, '-compose', 'Copy', '-composite', `PNG32:${first}`);
  await run('cwebp', '-quiet', '-lossless', '-m', 6, first, '-o', frame(0, 'webp'));
  await run('webpmux', ...list.flatMap(({ long: ms }, index) => ['-frame', frame(index, 'webp'), `+${ms}+${index ? `${x0}+${y0}` : '0+0'}+0-b`]), '-loop', 0, '-bgcolor', '0,0,0,0', '-o', `${name}.webp`);

  if (!still.page) {
    const gifs = mkdtempSync(join(temporary, 'gif-'));
    await each(Array.from({ length: count }), async (_, index) => {
      const target = join(gifs, `${String(index).padStart(4, '0')}.png`);
      const piece = join(gifs, `part-${index}.png`);
      await png(draw((index * STEP) / 1000, false), piece, x1 - x0);
      await run('magick', back, piece, '-geometry', `+${x0}+${y0}`, '-compose', 'Copy', '-composite', `PNG32:${target}`);
      rmSync(piece);
    });
    await run('ffmpeg', '-v', 'error', '-y', '-threads', 2, '-framerate', 1000 / STEP, '-i', join(gifs, '%04d.png'), '-filter_complex', 'split[a][b];[a]palettegen=reserve_transparent=1[p];[b][p]paletteuse=dither=none:alpha_threshold=128', '-loop', 0, `${name}.gif`);
    rmSync(gifs, { recursive: true });
  }
  rmSync(folder, { recursive: true });
  return { width, height, types: ['svg', 'webp', ...(still.page ? [] : ['gif'])] };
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
const only = process.argv.slice(2);
const listFile = join(root, 'website/src/brand.json');
const before = only.length && existsSync(listFile) ? JSON.parse(readFileSync(listFile, 'utf8')) : [];
const listed = [];
for (const [item, { still, moving: small, styles = ['normal'], icon, draw }] of Object.entries(ITEMS)) {
  if (only.length && !only.includes(item)) {
    listed.push(...before.filter((entry) => entry.item === item));
    continue;
  }
  for (const style of styles)
    for (const [lookName, look] of Object.entries(LOOKS)) {
      const picture = await draw(look, style);
      const base = [item, ...(style === 'normal' ? [] : [style]), lookName].join('-');
      const add = (motion, name, { width, height, types }) =>
        listed.push({ item, style, look: lookName, motion, name, width, height, files: Object.fromEntries(types.map((type) => [type, statSync(join(out, `${name}.${type}`)).size])) });
      const view = [picture.left ?? 0, picture.top ?? 0, picture.w, picture.h];
      const page = picture.page ? `<rect width="${picture.w}" height="${picture.h}" fill="${pageColour(picture, look)}"/>` : '';
      const source = svg(view, page + picture.back + place(picture.x, picture.y, picture.k, picture.still + picture.moves));
      const file = join(out, base);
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
      for (const motion of ['float', ...(picture.canBuild ? ['build'] : [])]) add(motion, `${base}-${motion}`, await moving(`${file}-${motion}`, picture, look, motion, small, picture));
      console.log(base);
    }
}
writeFileSync(listFile, `${JSON.stringify(listed, null, 1)}\n`);
const known = new Set(listed.flatMap(({ name, files: types }) => Object.keys(types).map((type) => `${name}.${type}`)));
for (const file of readdirSync(out)) if (!known.has(file)) rmSync(join(out, file));
rmSync(temporary, { recursive: true });
