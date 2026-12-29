// The glowing surface for the flat pictures of the brand page, in the browser: it puts small pictures of the light onto the orange
// block and the 3D letters of an SVG. Our files all draw these with the same paths, which is how they are found.
import { recolour, type Choice, type Look } from '../brandColours';
import { hex, rgb } from './motion';
import { GLOWING } from './scene';
import { loadSurface } from './layers';
import { GLOW_SIZE, hasRim, type Light, lit, LOOP, RIM, SURFACE } from './surface';

/** How many pictures of the living surface a moving SVG has. Each one fades into the next. */
const FRAMES = 28;
/**
 * The surface as images. In a moving picture, each one comes in over the one before, which goes away once it can't be seen anymore,
 * and the last one is the first again. `write` makes an image from an address.
 */
function images(light: Light, on: 'block' | 'letters', colour: string, isAlive: boolean, write: (href: string) => string) {
  if (!isAlive) return write(tile(light, on, colour));
  const share = (step: number) => (step / FRAMES).toFixed(4);
  const steps = Array.from({ length: FRAMES }, (_, index) => {
    const step = index + 1;
    const [times, values] = step === FRAMES ? [[0, share(step - 1), 1], [0, 0, 1]] : [[0, share(step - 1), share(step), share(step + 1), share(step + 1), 1], [0, 0, 1, 1, 0, 0]];
    return `<g opacity="0"><animate attributeName="opacity" dur="${LOOP}s" repeatCount="indefinite" keyTimes="${times.join(';')}" values="${values.join(';')}"/>${write(tile(light, on, colour, ((step % FRAMES) / FRAMES) * LOOP, SURFACE / 2))}</g>`;
  });
  return write(tile(light, on, colour, 0, SURFACE / 2)) + steps.join('');
}

const drawn = new Map<string, string>();
/** The surface in one colour at a moment, as the address of a picture. */
function tile(light: Light, on: 'block' | 'letters', colour: string, time = 0, size = SURFACE) {
  const key = `${on} ${colour} ${time} ${size}`;
  if (!drawn.has(key)) {
    const shades = Array.from({ length: 256 }, (_, strength) => lit(rgb(colour), strength / 255));
    const canvas = Object.assign(document.createElement('canvas'), { width: size, height: size });
    const context = canvas.getContext('2d')!;
    const image = context.createImageData(size, size);
    for (let y = 0; y < size; y++) for (let x = 0; x < size; x++) image.data.set([...shades[Math.round(light(on, (x + 0.5) / size, (y + 0.5) / size, time) * 255)]!, 255], 4 * (y * size + x));
    context.putImageData(image, 0, 0);
    drawn.set(key, canvas.toDataURL('image/jpeg', size < SURFACE ? 0.8 : 0.92));
  }
  return drawn.get(key)!;
}

/** The last side of the orange block in our files: where it floats, and in the pictures in which it is built up. */
const SIDES = ['M34.64-42 0-22V18L34.64-2z', 'M34.64 -20L0 0L0 40L34.64 20z'];
/** Lays a square onto the top, the left and the right side of a block, turned differently, or they would all look the same. */
const PLACES = ['34.64 20 -34.64 20 0 -40', '34.64 20 0 40 -34.64 -20) matrix(0 1 -1 0 1 0', '-34.64 20 0 40 34.64 -20) matrix(-1 0 0 -1 1 1'];

/** A picture with the glowing surface. `original` is the same one in our colours, `source` in the chosen ones. */
export async function addGlow(original: string, source: string, look: Look, own?: Choice) {
  const { light } = await loadSurface();
  const tint = (colour: string) => (own ? hex(recolour(rgb(colour), look, own)) : colour);
  const isAlive = original.includes('<animate');
  let result = source;
  for (const [index, side] of SIDES.entries()) {
    const at = result.lastIndexOf(`d="${side}"`);
    if (at < 0) continue;
    // the path can have animations in it
    const isOpen = result.slice(at, result.indexOf('>', at) + 1).endsWith('/>');
    const end = isOpen ? result.indexOf('/>', at) + 2 : result.indexOf('</path>', at) + 7;
    // while the block is grey, it is clean, and then the glow spreads from its middle
    const change = isOpen ? '' : original.slice(original.lastIndexOf(`d="${side}"`)).match(/<animate attributeName="fill"([^>]*) values="([^"]*)"\/>/);
    const reach = change && change[2]!.split(';').map((colour) => (Math.min(1, Math.max(0, (rgb(colour)[0] - rgb(colour)[2]) / 168)) * 75).toFixed(1)).join(';');
    const mask = change ? `<radialGradient id="glow-soft"><stop offset=".55" stop-color="#fff"/><stop offset="1" stop-color="#fff" stop-opacity="0"/></radialGradient><mask id="glow-awake" maskUnits="userSpaceOnUse" x="-40" y="-45" width="80" height="90"><circle r="0" fill="url(#glow-soft)"><animate attributeName="r"${change[1]} values="${reach}"/></circle></mask>` : '';
    const surface = images(light, 'block', tint(GLOWING[1]!), isAlive, (href) => `<image width="1" height="1" preserveAspectRatio="none" href="${href}"/>`);
    // one picture for all three sides, with a little light and shade on top
    const faces = PLACES.map((place, face) => `<g transform="matrix(${place})"><use href="#glow-side"/>${face === 1 ? '' : `<path fill="${face ? '#000' : '#fff'}" fill-opacity="${face ? 0.14 : 0.07}" d="M0 0h1v1H0z"/>`}</g>`).join('');
    result = `${result.slice(0, end)}<defs><g id="glow-side">${surface}</g>${mask}</defs><g transform="translate(0 ${index ? 0 : -22})"${mask && ' mask="url(#glow-awake)"'}>${faces}</g>${result.slice(end)}`;
  }
  // the fronts of our 3D letters only have straight lines, unlike everything else that is drawn like this
  let count = 0;
  return result.replace(/<path fill="([^"]+)" fill-rule="evenodd" d="([^"HVhv]+)"\/>/g, (path, fill: string, d: string) => {
    const name = `glow-${++count}`;
    const ys = [...d.matchAll(/[ML]-?[\d.]+ (-?[\d.]+)/g)].map(([, y]) => Number(y));
    const [top, low] = [Math.min(...ys), Math.max(...ys)];
    const size = (low - top) * GLOW_SIZE;
    const colour = fill.startsWith('url') ? tint(GLOWING[1]!) : fill;
    // the lines lie on top of each other, so each one only adds what is missing
    const edge = (hasRim(rgb(colour)) ? RIM.toReversed() : []).map(([by, strength], index, all) => `<path fill="none" stroke="${tint(GLOWING[2]!)}" stroke-opacity="${(1 - (1 - strength) / (1 - (all[index - 1]?.[1] ?? 0))).toFixed(2)}" stroke-width="${(2 * by * (low - top)).toFixed(2)}" d="${d}"/>`).join('');
    // still a little lighter at the top
    const shine = fill.startsWith('url') ? `<linearGradient id="${name}-shine" x2="0" y2="1"><stop stop-color="#fff" stop-opacity=".22"/><stop offset="1" stop-color="#fff" stop-opacity="0"/></linearGradient>` : '';
    return (
      `<defs><pattern id="${name}" patternUnits="userSpaceOnUse" y="${top}" width="${size}" height="${size}">${images(light, 'letters', colour, isAlive, (href) => `<image width="${size}" height="${size}" href="${href}"/>`)}</pattern><clipPath id="${name}-in"><path clip-rule="evenodd" d="${d}"/></clipPath>${shine}</defs>` +
      `${path}<path fill="url(#${name})" fill-rule="evenodd" d="${d}"/>${shine && `<path fill="url(#${name}-shine)" fill-rule="evenodd" d="${d}"/>`}<g clip-path="url(#${name}-in)">${edge}</g>`
    );
  });
}
