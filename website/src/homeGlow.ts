// Lays the glowing surface over the orange block and the title of the home page. BlockShow.css moves the block and says how much of the
// surface is there; this reads both for every frame and draws the same block on the graphics card. Without one, the surface doesn't move
// (brand3d/still.ts).
import { createProgram, GLOWING_COLOUR } from './brand3d/shader';
import { loadSurface } from './brand3d/layers';
import { loadStill } from './brand3d/still';
import { GLOW_SIZE, hasRim, LOOP, RIM } from './brand3d/surface';
import title from './title.json';

/** The space of the logo's picture (BlockMark.tsx). */
const BLOCK = [-74, -106, 148, 194] as const;
/** Where the block is in there when nothing moves it. */
const LIFT = -22;
/**
 * The corners of its three sides: where they are, where on the surface, and which corner of that is in front. The surface lies on them
 * as in the pictures of the brand page (PLACES in glow.ts).
 */
const SIDES = [
  { front: 2, corners: [[0, -40], [34.64, -20], [0, 0], [-34.64, -20]] },
  { front: 0, corners: [[0, 0], [0, 40], [-34.64, 20], [-34.64, -20]] },
  { front: 3, corners: [[0, 40], [34.64, 20], [34.64, -20], [0, 0]] },
];
const SQUARE = [[0, 0], [1, 0], [1, 1], [0, 1]];

/** The space of the title. */
const TITLE = title.viewBox.split(' ').map(Number);
/** The fronts of its two lines, "KOBYTE" and "LAUNCHER", which only have straight lines (make.mjs), and how high up they start and end. */
const LINES = [...title.shapes.matchAll(/fill-rule="evenodd" d="([^"]+)"/g)].map(([, shape]) => {
  const heights = [...shape!.matchAll(/[ML]-?[\d.]+ (-?[\d.]+)/g)].map(([, y]) => Number(y));
  return { path: shape!, shape: new Path2D(shape), top: Math.min(...heights), low: Math.max(...heights) };
});
/** A rectangle for each line. The surface lies on it as on the pictures of the brand page (addGlow in glow.ts). */
const LINE_ROWS = LINES.flatMap(({ top, low }, line) =>
  [0, 1, 2, 0, 2, 3].flatMap((corner) => {
    const [right, down] = SQUARE[corner]!;
    const [x, y] = [TITLE[0]! + right! * TITLE[2]!, down ? low : top];
    const size = (low - top) * GLOW_SIZE;
    // the second one has two colours, one at the top and one at the bottom
    return [x, y, x / size, (y - top) / size, 2, line && line + down!];
  }),
);

const VERTEX = `#version 300 es
in vec2 place; in vec3 glow; in float side;
uniform vec4 view; uniform vec2 move; uniform vec3 plain[3]; uniform vec3 colours[3];
out vec3 inPlain; out vec3 inColour; out vec3 onGlow;
void main() {
  vec2 share = (place + move - view.xy) / view.zw;
  gl_Position = vec4(share.x * 2.0 - 1.0, 1.0 - share.y * 2.0, 0, 1);
  inPlain = plain[int(side)]; inColour = colours[int(side)]; onGlow = glow;
}`;
const FRAGMENT = `#version 300 es
precision highp float;
in vec3 inPlain; in vec3 inColour; in vec3 onGlow;
uniform float opacity; uniform float awake;
out vec4 result;
${GLOWING_COLOUR}
void main() { result = vec4(glowing(inPlain, inColour, onGlow, awake) * opacity, opacity); }`;

const calm = matchMedia('(prefers-reduced-motion: reduce)');
const root = document.documentElement;
/** The user can switch it off in My Kobyte, and public/theme.js remembers that. */
const isWanted = () => root.dataset.surface !== 'clean';

/** Reads a colour as getComputedStyle gives it, "rgb(…)" or "color(srgb …)", as red, green and blue between 0 and 1. */
const readColour = (colour: string) => (colour.match(/-?[\d.]+(e-?\d+)?/g) ?? []).slice(0, 3).map((part) => Number(part) / (colour.startsWith('color') ? 1 : 255));
/** The sides of the glowing block, like GLOWING in scene.ts but in the colours of the page. */
const sidesOf = (accent: number[]) => [accent.map((part) => part + (1 - part) * 0.08), accent, accent.map((part) => part * 0.86)];

/** Makes a canvas as big as it is on the screen, and empties it. */
function clear(target: HTMLCanvasElement, share: number) {
  const height = Math.round(target.clientHeight * Math.min(2, devicePixelRatio));
  const width = Math.round(height * share);
  if (target.height !== height) Object.assign(target, { width, height });
  else target.getContext('2d')!.clearRect(0, 0, width, height);
  return [width, height] as const;
}

/** The canvases, with a way to get what is in them as a picture where a page can't read it. public/theme.js keeps that for a reload. */
type Drawn = HTMLCanvasElement & { toPicture?: (() => string) | undefined };

const inksOf = (colours: number[][]) => colours.map((colour) => colour.map((part) => Math.round(part * 255)) as [number, number, number]);
/** The colour of the rims, from that of the second line. */
const rimColour = (colours: number[][]) => `rgb(${inksOf(colours)[1]!.map((part) => part * 0.86).join(' ')})`;
/** How wide and how strong the lines are that make the rim of one line of the title. They lie on top of each other, so each one only adds what is missing. */
const rimsOf = (line: number, colours: number[][]) =>
  (hasRim(inksOf(colours)[line]!) ? RIM.toReversed() : []).map(([by, strength], index, all) => [2 * by * (LINES[line]!.low - LINES[line]!.top), 1 - (1 - strength) / (1 - (all[index - 1]?.[1] ?? 0))]);

/** The letters as a stencil, and the rim of dark ones, as in glow.ts. */
function drawLetters(width: number, height: number, colours: number[][]) {
  const [stencil, rims] = [document.createElement('canvas'), document.createElement('canvas')];
  const scale = height / TITLE[3]!;
  const [filled, stroked] = [stencil, rims].map((layer) => {
    const context = Object.assign(layer, { width, height }).getContext('2d')!;
    context.setTransform(scale, 0, 0, scale, -TITLE[0]! * scale, -TITLE[1]! * scale);
    return context;
  });
  stroked!.strokeStyle = rimColour(colours);
  for (const [line, { shape }] of LINES.entries()) {
    filled!.fill(shape, 'evenodd');
    for (const [wide, strength] of rimsOf(line, colours)) {
      stroked!.globalAlpha = strength!;
      stroked!.lineWidth = wide!;
      stroked!.stroke(shape);
    }
  }
  return { stencil, rims };
}

/** The part of the graphics card, or nothing if there is none, or if the browser hides what is in the picture of the surface. */
async function openCard() {
  // drawing this without a graphics card would make the page slow
  const canvas = document.createElement('canvas');
  const gl = canvas.getContext('webgl2', { antialias: true, powerPreference: 'low-power', failIfMajorPerformanceCaveat: true });
  const surface = gl && (await loadSurface().catch(() => null));
  const program = surface && createProgram(gl, VERTEX, FRAGMENT, ['place', 'glow', 'side'], surface.pixels);
  if (!program) return null;
  const uniform = Object.fromEntries(['view', 'move', 'plain', 'colours', 'opacity', 'awake', 'time'].map((name) => [name, gl.getUniformLocation(program, name)]));
  gl.bindBuffer(gl.ARRAY_BUFFER, gl.createBuffer());
  const rows = SIDES.flatMap(({ front, corners }, side) => [0, 1, 2, 0, 2, 3].flatMap((corner) => [...corners[corner]!, ...SQUARE[corner]!, 1 + front / 10, side]));
  gl.bufferData(gl.ARRAY_BUFFER, new Float32Array([...rows, ...LINE_ROWS]), gl.STATIC_DRAW);
  for (const [index, [size, offset]] of ([[2, 0], [3, 8], [1, 20]] as const).entries()) {
    gl.enableVertexAttribArray(index);
    gl.vertexAttribPointer(index, size, gl.FLOAT, false, 24, offset);
  }

  return { canvas, gl, uniform, titleFrom: rows.length / 6 };
}

async function start() {
  const card = await openCard();
  const still = card ? null : await loadStill();
  const begin = performance.now();
  let isLost = false;
  card?.canvas.addEventListener('webglcontextlost', () => (isLost = true));
  let frame = 0;
  /** How it was last time, to see if it only floats. */
  let last = '';
  let isSteady = false;
  let isSkipped = false;
  /** The canvases that have something in them. A copy of the logo comes without it. */
  const painted = new WeakSet<HTMLCanvasElement>();

  /** Draws some of the triangles on the graphics card, which `target` then takes over. */
  function draw(target: HTMLCanvasElement, view: readonly number[], move: number, plain: string[], colours: number[][], awake: number, opacity: number, time: number, from: number, count: number) {
    const { canvas, gl, uniform } = card!;
    const { width, height } = target;
    if (canvas.width < width || canvas.height < height) Object.assign(canvas, { width: Math.max(canvas.width, width), height: Math.max(canvas.height, height) });
    gl.viewport(0, canvas.height - height, width, height);
    gl.clear(gl.COLOR_BUFFER_BIT);
    gl.uniform4fv(uniform.view!, view);
    gl.uniform2f(uniform.move!, 0, move);
    gl.uniform3fv(uniform.plain!, plain.flatMap(readColour));
    gl.uniform3fv(uniform.colours!, colours.flat());
    gl.uniform1f(uniform.opacity!, opacity);
    gl.uniform1f(uniform.awake!, awake);
    gl.uniform1f(uniform.time!, (time / LOOP) % 1);
    gl.drawArrays(gl.TRIANGLES, from, count);
    target.getContext('2d')!.drawImage(canvas, 0, 0, width, height, 0, 0, width, height);
  }

  /** Draws the block of one logo. There are two while the page changes between light and dark. */
  function paintBlock(target: Drawn, time: number, ready: number) {
    painted.add(target);
    target.toPicture = undefined;
    const block = target.parentElement!.querySelector('.block-last');
    const [, height] = clear(target, BLOCK[2] / BLOCK[3]);
    if (!block || !height) return '';
    const { translate, transform, opacity } = getComputedStyle(block);
    const awake = Number(getComputedStyle(target).getPropertyValue('--awake') || 1) * ready;
    const up = (parseFloat(translate.split(' ')[1] ?? '') || 0) + (transform === 'none' ? 0 : new DOMMatrix(transform).m42);
    // It comes as a wave, but all of it goes out at once: how far the wave was is kept until then, also for a copy of the logo.
    const reached = awake > 0 ? Math.max(awake, Number(target.dataset.reached ?? 0)) : 0;
    if (Number(target.dataset.reached) !== reached) target.dataset.reached = String(reached);
    // It is grey until the wave gets there. If the surface was only loaded after that, the block already has its colour.
    if (awake <= 0 && ready) target.dataset.grey = '';
    if (awake <= 0 || Number(opacity) <= 0 || !isWanted()) return `${up} 0`;
    const sides = [...block.querySelectorAll('polygon')].slice(1).map((side) => getComputedStyle(side)).map((style) => ('grey' in target.dataset ? style.stopColor : style.fill));
    const accent = readColour(getComputedStyle(target).color);
    const strength = (Number(opacity) * awake) / reached;
    if (still) {
      still.block(target, BLOCK, LIFT + up, SIDES, sides, accent, reached, strength);
      target.toPicture = () => still.blockPicture(target, BLOCK, LIFT + up, SIDES, accent, Number(opacity) * awake);
    } else draw(target, BLOCK, LIFT + up, sides, sidesOf(accent), reached, strength, time, 0, card!.titleFrom);
    return `${up.toFixed(1)} ${awake}`;
  }

  /** Draws the title when something about it has changed. It doesn't move: together with the block, that would be too much to look at. */
  function paintTitle(target: Drawn) {
    const svg = target.parentElement!.querySelector('svg')!;
    const ink = getComputedStyle(svg.querySelector('[fill-rule]')!).fill;
    const [light, accent] = [...svg.querySelectorAll('stop')].map((stop) => getComputedStyle(stop).stopColor);
    const look = isWanted() ? [target.clientHeight, devicePixelRatio, ink, light, accent].join() : '';
    if ((target.dataset.drawn ?? '') === look) return;
    if (look) target.dataset.drawn = look;
    else delete target.dataset.drawn;
    const [width, height] = clear(target, TITLE[2]! / TITLE[3]!);
    if (!look || !height) return;
    // the second line stays lighter at the top
    const colours = [ink, light!, accent!].map(readColour);
    const inks = [colours[0]!, colours[2]!];
    if (still) {
      still.title(target, TITLE, LINES, inks);
      const lines = LINES.map((each, line) => ({ ...each, rims: rimsOf(line, inks) }));
      target.toPicture = () => still.titlePicture(target, TITLE, lines, inks, rimColour(inks));
    } else draw(target, TITLE, 0, [ink, light!, accent!], colours, 1, 1, 0, card!.titleFrom, LINE_ROWS.length / 6);
    const { stencil, rims } = drawLetters(width, height, inks);
    const context = target.getContext('2d')!;
    context.drawImage(rims, 0, 0);
    // only what is in the letters stays
    context.globalCompositeOperation = 'destination-in';
    context.drawImage(stencil, 0, 0);
    context.globalCompositeOperation = 'source-over';
  }

  function run(now: number) {
    frame = 0;
    const targets = document.querySelectorAll<HTMLCanvasElement>('.hero-scene canvas');
    if (isLost || !targets.length) {
      if (isLost) for (const target of document.querySelectorAll<HTMLCanvasElement>('.hero canvas')) target.getContext('2d')!.clearRect(0, 0, target.width, target.height);
      return;
    }
    // after a reload, a picture of how it was falls first (theme.js)
    if ('reload' in root.dataset) return next();
    if (!isSteady) for (const target of document.querySelectorAll<HTMLCanvasElement>('.hero h1 canvas')) paintTitle(target);
    // while the block only floats, every second frame is enough
    isSkipped = isSteady && !isSkipped && [...targets].every((target) => painted.has(target));
    if (!isSkipped) {
      const seconds = calm.matches ? 0 : (now - begin) / 1000;
      const ready = calm.matches || [...targets].some((target) => 'old' in target.dataset) ? 1 : Math.min(1, (seconds + 0.001) / 0.9);
      const states = [...targets].map((target) => paintBlock(target, seconds, ready));
      const state = states.join();
      isSteady = state === last && !calm.matches;
      last = state;
    }
    if (!calm.matches && isWanted()) next();
  }
  /** Nobody sees it when it is scrolled away. */
  const next = () => {
    if (!frame && !document.querySelector('[data-away] > .hero-scene')) frame = requestAnimationFrame(run);
  };
  /** Something else than the animation has changed. */
  const wake = () => {
    isSteady = false;
    next();
  };
  // also when it stands still: another size, other colours, light and dark, back on the page
  addEventListener('page', wake);
  addEventListener('resize', wake);
  new MutationObserver(wake).observe(root, { attributes: true, attributeFilter: ['data-theme', 'data-block', 'data-surface', 'style'] });
  document.addEventListener('scroll', wake, { passive: true });
  calm.addEventListener('change', wake);
  wake();
}

let isStarted = false;
/** Starts it once, when the page has a logo and nothing more important to do. */
export function startHomeGlow() {
  if (isStarted || !isWanted()) return;
  isStarted = true;
  // the surface could not be loaded: the block is clean then, and gets its colour while it rises (BlockShow.css)
  void start().catch(() => (root.dataset.plain = ''));
}
addEventListener('surface', startHomeGlow);
startHomeGlow();
