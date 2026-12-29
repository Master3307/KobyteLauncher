// The glowing surface for the home page without a graphics card: it doesn't move, so it is only painted once for each colour. Its
// brightness comes as plain numbers (still.bin, made by branding/make.mjs), because some browsers don't let a page read pictures.
import address from './still.bin?url';
import { GLOW_SIZE, lit, STILL } from './surface';

type Rgb = [number, number, number];
type Point = readonly number[];
type On = 'block' | 'letters';

/** An SVG as the address of a picture. */
const address64 = (width: number, height: number, view: Point, content: string) =>
  `data:image/svg+xml,${encodeURIComponent(`<svg xmlns="http://www.w3.org/2000/svg" width="${width}" height="${height}" viewBox="${view.join(' ')}">${content}</svg>`)}`;

export async function loadStill() {
  const packed = (await fetch(address)).body!.pipeThrough(new DecompressionStream('deflate-raw'));
  const pixels = new Uint8Array(await new Response(packed).arrayBuffer());
  // each number is the difference to the one before, which packs better
  for (let index = 1; index < pixels.length; index++) pixels[index]! += pixels[index - 1]!;
  if (pixels.length !== 2 * STILL * STILL) throw new Error('The surface is not complete');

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

  const layer = document.createElement('canvas');
  return {
    /** What `block` draws, as the address of a picture, for theme.js to show after a reload. */
    blockPicture({ width, height }: HTMLCanvasElement, view: Point, move: number, sides: { corners: Point[] }[], accent: number[], opacity: number) {
      const faces = sides.map(({ corners }, index) => {
        const [start, right, , down] = corners as [Point, Point, Point, Point];
        const place = [right[0]! - start[0]!, right[1]! - start[1]!, down[0]! - start[0]!, down[1]! - start[1]!, start[0]!, start[1]!];
        const shade = ['<path fill="#fff" fill-opacity=".07" d="M0 0h1v1H0z"/>', '', '<path fill-opacity=".14" d="M0 0h1v1H0z"/>'][index]!;
        return `<g transform="matrix(${place.join(' ')})"><use href="#side"/>${shade}</g>`;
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
    /** Lays it onto the sides of the block. `reached` is how far it has spread from the front corner, from 0 to 1. */
    block(target: HTMLCanvasElement, view: Point, move: number, sides: { corners: Point[] }[], plain: string[], accent: number[], reached: number, opacity: number) {
      const { width, height } = target;
      const scale = height / view[3]!;
      const [below, above] = [target, layer].map((canvas) => canvas.getContext('2d')!) as [CanvasRenderingContext2D, CanvasRenderingContext2D];
      // this also empties it
      Object.assign(layer, { width, height });
      for (const context of [below, above]) context.setTransform(scale, 0, 0, scale, -view[0]! * scale, (move - view[1]!) * scale);
      below.globalAlpha = opacity;
      for (const [index, { corners }] of sides.entries()) {
        const [start, right, , down] = corners as [Point, Point, Point, Point];
        if (reached < 1) {
          below.fillStyle = plain[index]!;
          below.beginPath();
          for (const [x, y] of corners) below.lineTo(x!, y!);
          below.fill();
        }
        above.save();
        above.transform(right[0]! - start[0]!, right[1]! - start[1]!, down[0]! - start[0]!, down[1]! - start[1]!, start[0]!, start[1]!);
        above.drawImage(tile('block', accent), 0, 0, 1, 1);
        // a little light on the top and shade on the right, as in glow.ts
        above.fillStyle = ['rgb(255 255 255 / 7%)', 'transparent', 'rgb(0 0 0 / 14%)'][index]!;
        above.fillRect(0, 0, 1, 1);
        above.restore();
      }
      if (reached < 1) {
        // soft at first, or it would be a dot
        const spread = above.createRadialGradient(0, 0, 0, 0, 0, 25 + reached * 55);
        spread.addColorStop(reached * 0.52, `rgb(0 0 0 / ${Math.min(1, reached * 3)})`);
        spread.addColorStop(1, 'transparent');
        above.globalCompositeOperation = 'destination-in';
        above.fillStyle = spread;
        above.fillRect(view[0]!, view[1]! - move, view[2]!, view[3]!);
      }
      below.setTransform(1, 0, 0, 1, 0, 0);
      below.drawImage(layer, 0, 0);
      below.globalAlpha = 1;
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
