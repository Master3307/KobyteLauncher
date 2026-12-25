// Gives the brand pictures other colours, in the browser. See src/customBrand.ts for the page and branding/make.mjs for the pictures.

/** Which of the two backgrounds a picture is for. */
export type Look = 'dark' | 'light';
/** For the orange pictures (cubes is empty when the grey ones stay grey) or for those in one colour. */
export type Choice = { block: string; cubes: string } | { one: string };
type Rgb = [number, number, number];

/** "#f57900" as three numbers from 0 to 255. */
const parse = (colour: string) => [1, 3, 5].map((at) => Number.parseInt(colour.slice(at, at + 2), 16)) as Rgb;
/** Never below 0 or above 1. */
const limit = (share: number) => Math.min(1, Math.max(0, share));
/** The number between two others: 0 is the first, 1 the second. */
const mix = (from: number, to: number, share: number) => from + (to - from) * limit(share);

/**
 * Greys: the background, which stays, the brightest side of a cube, and how fast cubes fade into the background. In the versions
 * in one colour, that colour is ink, and everything beyond edge has some of it.
 */
const GREYS = {
  dark: { page: 28, top: 106, fade: 23, isCube: (grey: number) => grey <= 106, ink: 255, edge: 106, full: 119 },
  light: { page: 230, top: 247, fade: 17, isCube: (grey: number) => grey >= 178, ink: 28, edge: 178, full: 142 },
};

/**
 * Every colour in the pictures is a grey plus some of the logo's orange (#f57900). Both parts are replaced separately.
 * isClear: there is no background, so every grey is some of the one colour.
 */
export function recolour([red, , grey]: Rgb, look: Look, choice: Choice, isClear = false): Rgb {
  const { page, top, fade, isCube, ink, edge, full } = GREYS[look];
  if ('one' in choice) {
    const share = isClear ? 1 : (grey - edge) / (full - edge);
    return parse(choice.one).map((part) => Math.round(mix(grey, mix(page, part, (grey - page) / (ink - page)), share))) as Rgb;
  }
  const { block, cubes } = choice;
  const orange = Math.max(0, (red - grey) / 245);
  // the grey in a light orange is its brightness and not a cube
  const isGrey = cubes && isCube(grey) ? limit(Math.abs(grey - page) / fade) * limit(1 - 2 * orange) : 0;
  const other = parse(cubes || '#000000');
  return parse(block).map((part, index) => Math.min(255, Math.round(mix(grey, (other[index]! * grey) / top, isGrey) + part * orange))) as Rgb;
}

/** The same picture in other colours. Its background stays. */
export function recolourSvg(svg: string, look: Look, choice: Choice) {
  const background = /<rect [^>]*fill="(#\w{6})"/.exec(svg)?.[1];
  return svg.replace(/#[0-9a-f]{6}\b/g, (colour) =>
    colour === background ? colour : `#${recolour(parse(colour), look, choice).map((part) => part.toString(16).padStart(2, '0')).join('')}`,
  );
}

/** Our GIFs have one list of colours for all frames, right after the header. */
export function recolourGif(gif: Uint8Array<ArrayBuffer>, look: Look, choice: Choice) {
  const result = gif.slice();
  const end = 13 + 3 * (2 << (gif[10]! & 7));
  for (let at = 13; at < end; at += 3) result.set(recolour([gif[at]!, gif[at + 1]!, gif[at + 2]!], look, choice, true), at);
  return result;
}

/** The sizes Windows asks for, in pixels. */
export const ICO_SIZES = [16, 20, 24, 32, 40, 48, 64, 96, 128, 256];
/** The file for Windows: a list of the pictures, then the PNGs. */
export function ico(pngs: Uint8Array<ArrayBuffer>[]) {
  const head = new DataView(new ArrayBuffer(6 + 16 * pngs.length));
  head.setUint16(2, 1, true);
  head.setUint16(4, pngs.length, true);
  let start = head.byteLength;
  for (const [index, png] of pngs.entries()) {
    const at = 6 + 16 * index;
    // 0 stands for 256
    head.setUint8(at, ICO_SIZES[index]! % 256);
    head.setUint8(at + 1, ICO_SIZES[index]! % 256);
    head.setUint16(at + 4, 1, true);
    head.setUint16(at + 6, 32, true);
    head.setUint32(at + 8, png.length, true);
    head.setUint32(at + 12, start, true);
    start += png.length;
  }
  return new Blob([head, ...pngs], { type: 'image/x-icon' });
}

/** The sizes macOS asks for, in pixels. */
export const ICNS_SIZES = [128, 256, 512, 1024];
const icnsPart = (name: string, length: number) => {
  const head = new DataView(new ArrayBuffer(8));
  for (let index = 0; index < 4; index++) head.setUint8(index, name.charCodeAt(index));
  head.setUint32(4, length + 8);
  return head;
};
/** The file for macOS: each PNG after its name and length. */
export function icns(pngs: Uint8Array<ArrayBuffer>[]) {
  const total = pngs.reduce((sum, png) => sum + png.length + 8, 0);
  return new Blob([icnsPart('icns', total), ...pngs.flatMap((png, index) => [icnsPart(`ic${String(7 + index).padStart(2, '0')}`, png.length), png])], { type: 'image/icns' });
}
