// The glowing surface for the home page without a graphics card: it doesn't move, so it is only painted once for each colour. Its
// brightness comes as plain numbers (still.bin, made by branding/make.mjs), because some browsers don't let a page read pictures.
import address from './still.bin?url';
import { GLOW_SIZE, lit, STILL } from './surface';

type Rgb = [number, number, number];
type Point = readonly number[];
type On = 'block' | 'letters';

/** A little light on the top and shade on the right, as in glow.ts. */
const SHADES = ['fill="#fff" fill-opacity=".07"', '', 'fill-opacity=".14"'];
/** Where a side of the block is, as the numbers of a matrix that puts a square of the size 1 there. */
const placeOf = (corners: Point[]) => {
  const [start, right, , down] = corners as [Point, Point, Point, Point];
  return [right[0]! - start[0]!, right[1]! - start[1]!, down[0]! - start[0]!, down[1]! - start[1]!, start[0]!, start[1]!];
};

/** Only changes what is different, or the browser would paint it again. */
const set = (part: Element, name: string, value: string) => part.getAttribute(name) !== value && part.setAttribute(name, value);

/** An SVG as the address of a picture. */
const address64 = (width: number, height: number, view: Point, content: string) =>
  `data:image/svg+xml,${encodeURIComponent(`<svg xmlns="http://www.w3.org/2000/svg" width="${width}" height="${height}" viewBox="${view.join(' ')}">${content}</svg>`)}`;

export async function loadStill() {
  const packed = (await fetch(address)).body!.pipeThrough(new DecompressionStream('deflate-raw'));
  const pixels = new Uint8Array(await new Response(packed).arrayBuffer());
  // each number is the difference to the one before, which packs better
  for (let index = 1; index < pixels.length; index++) pixels[index]! += pixels[index - 1]!;
  if (pixels.length !== 2 * STILL * STILL) throw new Error('The surface is not complete');

  // how bright the surface of the block is near its edges
  const edge = pixels.subarray(6 * STILL, 7 * STILL).reduce((sum, brightness) => sum + brightness, 0) / STILL / 255;

  const painted = new Map<string, HTMLCanvasElement>();
  /** A piece of the surface in a colour. */
  const tile = (on: On, colour: number[]) => {
    const key = `${on} ${colour.join()}`;
    if (!painted.has(key)) {
      if (painted.size > 20) painted.clear();
      const shades = Array.from({ length: 256 }, (_, brightness) => lit(colour.map((part) => part * 255) as Rgb, brightness / 255));
      const canvas = Object.assign(document.createElement('canvas'), { width: STILL, height: STILL });
      const context = canvas.getContext('2d')!;
      const image = context.createImageData(STILL, STILL);
      const from = on === 'block' ? 0 : STILL * STILL;
      for (let index = 0; index < STILL * STILL; index++) image.data.set([...shades[pixels[from + index]!]!, 255], 4 * index);
      context.putImageData(image, 0, 0);
      painted.set(key, canvas);
    }
    return painted.get(key)!;
  };

  const written = new Map<string, string>();
  /** The same piece as the address of a picture (BMP, the only kind that needs no packing). For browsers in which a canvas can't be read. */
  const write = (on: On, colour: number[]) => {
    const key = `${on} ${colour.join()}`;
    if (!written.has(key)) {
      if (written.size > 20) written.clear();
      const start = 54 + 4 * 256;
      const bytes = new Uint8Array(start + STILL * STILL);
      const view = new DataView(bytes.buffer);
      bytes.set([66, 77]);
      for (const [at, value] of [[2, bytes.length], [10, start], [14, 40], [18, STILL], [22, -STILL], [26, 1 + (8 << 16)], [34, STILL * STILL], [46, 256]] as const) view.setInt32(at, value, true);
      for (let brightness = 0; brightness < 256; brightness++) bytes.set(lit(colour.map((part) => part * 255) as Rgb, brightness / 255).map(Math.round).toReversed(), 54 + 4 * brightness);
      const from = on === 'block' ? 0 : STILL * STILL;
      bytes.set(pixels.subarray(from, from + STILL * STILL), start);
      let text = '';
      for (let index = 0; index < bytes.length; index += 8192) text += String.fromCharCode(...bytes.subarray(index, index + 8192));
      written.set(key, `data:image/bmp;base64,${btoa(text)}`);
    }
    return written.get(key)!;
  };

  return {
    /** The block with its surface, as the address of a picture, for theme.js to show after a reload. */
    blockPicture({ width, height }: HTMLCanvasElement, view: Point, move: number, sides: { corners: Point[] }[], accent: number[], opacity: number) {
      const faces = sides.map(({ corners }, index) => {
        const shade = SHADES[index] && `<path d="M0 0h1v1H0z" ${SHADES[index]}/>`;
        return `<g transform="matrix(${placeOf(corners).join(' ')})"><use href="#side"/>${shade}</g>`;
      });
      const side = `<defs><image id="side" width="1" height="1" preserveAspectRatio="none" href="${write('block', accent)}"/></defs>`;
      return address64(width, height, view, `${side}<g opacity="${opacity}" transform="translate(0 ${move})">${faces.join('')}</g>`);
    },
    /** The same for the title, with the rims `[width, strength]` around its dark letters. */
    titlePicture({ width, height }: HTMLCanvasElement, view: Point, lines: { top: number; low: number; path: string; rims: number[][] }[], colours: number[][], rim: string) {
      const content = lines.map(({ top, low, path, rims }, line) => {
        const size = (low - top) * GLOW_SIZE;
        const shine = line ? `<path fill="url(#shine)" fill-rule="evenodd" d="${path}"/>` : '';
        const edges = rims.map(([by, strength]) => `<path fill="none" stroke="${rim}" stroke-opacity="${strength}" stroke-width="${by}" d="${path}"/>`).join('');
        return (
          `<pattern id="p${line}" patternUnits="userSpaceOnUse" y="${top}" width="${size}" height="${size}"><image width="${size}" height="${size}" href="${write('letters', colours[line]!)}"/></pattern>` +
          `<clipPath id="c${line}"><path clip-rule="evenodd" d="${path}"/></clipPath><path fill="url(#p${line})" fill-rule="evenodd" d="${path}"/>${shine}<g clip-path="url(#c${line})">${edges}</g>`
        );
      });
      return address64(width, height, view, `<linearGradient id="shine" x2="0" y2="1"><stop stop-color="#fff" stop-opacity=".22"/><stop offset="1" stop-color="#fff" stop-opacity="0"/></linearGradient>${content.join('')}`);
    },
    /**
     * Lays it onto the sides of the block, which is part of an SVG. There it moves with the block by itself: Firefox can show a canvas a
     * frame later than the SVG below it. `reached` is how far it has spread from the front corner, from 0 to 1, and `opacity` 0 hides it.
     */
    block(block: Element, move: number, sides: { corners: Point[] }[], plain: string[], accent: number[], reached: number, opacity: number) {
      let surface = block.querySelector('.block-surface');
      if (!surface) {
        if (!opacity) return;
        // outlines, because Firefox doesn't smooth the edges of a stretched square
        const covers = sides.map(({ corners }) => `<path d="M${corners.map((corner) => corner.join(' ')).join('L')}z"/>`);
        const faces = sides.map(({ corners }, index) => {
          const shade = SHADES[index] && covers[index]!.replace('/>', ` ${SHADES[index]}/>`);
          // a little smaller than the side, whose edges are smooth: those of a picture are not
          return `${covers[index]}<g transform="matrix(${placeOf(corners).join(' ')})"><image x=".012" y=".012" width=".976" height=".976" preserveAspectRatio="none"/></g>${shade}`;
        });
        // a second logo, while the page changes between light and dark, has the same names and the same wave in them
        const wave = '<radialGradient id="wave-edge" gradientUnits="userSpaceOnUse" cx="0" cy="0"><stop stop-color="#fff"/><stop offset="1" stop-color="#fff" stop-opacity="0"/></radialGradient>';
        const mask = '<mask id="wave" maskUnits="userSpaceOnUse" x="-74" y="-74" width="148" height="148"><path fill="url(#wave-edge)" d="M-74-74H74V74H-74z"/></mask>';
        surface = document.createElementNS('http://www.w3.org/2000/svg', 'g');
        surface.setAttribute('class', 'block-surface');
        surface.setAttribute('transform', `translate(0 ${move})`);
        surface.innerHTML = `${wave}${mask}<g>${covers.join('')}</g><g>${faces.join('')}</g>`;
        block.append(surface);
      }
      set(surface, 'opacity', String(opacity));
      if (!opacity) return;
      const [covers, faces] = surface.querySelectorAll(':scope > g');
      for (const image of faces!.querySelectorAll('image')) {
        set(image, 'href', write('block', accent));
        // what is left of the side has the colour of the surface there, or there would be a light line
        set(image.parentElement!.previousElementSibling!, 'fill', `rgb(${lit(accent.map((part) => part * 255) as Rgb, edge).map(Math.round).join()})`);
      }
      const isWave = reached < 1;
      set(covers!, 'visibility', isWave ? 'visible' : 'hidden');
      set(faces!, 'mask', isWave ? 'url(#wave)' : 'none');
      if (!isWave) return;
      for (const [index, cover] of covers!.querySelectorAll('path').entries()) set(cover, 'fill', plain[index]!);
      set(surface.querySelector('radialGradient')!, 'r', String(25 + reached * 55));
      const front = surface.querySelector('stop')!;
      // soft at first, or it would be a dot
      set(front, 'offset', String(reached * 0.52));
      set(front, 'stop-opacity', String(Math.min(1, reached * 3)));
    },
    /** Fills the place of each line of the title. The letters are cut out of it later. */
    title(target: HTMLCanvasElement, view: Point, lines: { top: number; low: number }[], colours: number[][]) {
      const context = target.getContext('2d')!;
      const scale = target.height / view[3]!;
      for (const [line, { top, low }] of lines.entries()) {
        const size = (low - top) * GLOW_SIZE;
        const pattern = context.createPattern(tile('letters', colours[line]!), 'repeat')!;
        pattern.setTransform(new DOMMatrix([size / STILL, 0, 0, size / STILL, 0, top]));
        context.setTransform(scale, 0, 0, scale, -view[0]! * scale, -view[1]! * scale);
        const shine = context.createLinearGradient(0, top, 0, low);
        shine.addColorStop(0, 'rgb(255 255 255 / 22%)');
        shine.addColorStop(1, 'rgb(255 255 255 / 0%)');
        for (const fill of line ? [pattern, shine] : [pattern]) {
          context.fillStyle = fill;
          context.fillRect(view[0]!, top, view[2]!, low - top);
        }
      }
      context.setTransform(1, 0, 0, 1, 0, 0);
    },
  };
}
