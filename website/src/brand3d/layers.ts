// Loads the glowing surface (surface.webp, drawn by branding/make.mjs) in the browser.
import { LAYERS, type Light, lightFrom, SURFACE } from './surface';
import address from './surface.webp';

/**
 * Whether the browser lets a page read what is in a picture. LibreWolf and others give back random pixels, so that nobody can be
 * recognised by how their computer draws.
 */
export const canRead = () => {
  const context = Object.assign(document.createElement('canvas'), { width: 4, height: 4 }).getContext('2d')!;
  context.fillStyle = '#f57900';
  context.fillRect(0, 0, 4, 4);
  const { data } = context.getImageData(0, 0, 4, 4);
  return data.every((value, index) => Math.abs(value - [245, 121, 0, 255][index % 4]!) < 8);
};

let loading: Promise<{ pixels: Uint8Array; light: Light }> | undefined;
/** The surface, as pixels and to read. It is only loaded once. */
export const loadSurface = () =>
  (loading ??= (async () => {
    if (!canRead()) throw new Error('This browser hides what is in a picture');
    const picture = new Image();
    picture.src = address;
    await picture.decode();
    const [width, height] = [LAYERS.length * SURFACE, SURFACE];
    const context = Object.assign(document.createElement('canvas'), { width, height }).getContext('2d', { willReadFrequently: true })!;
    context.drawImage(picture, 0, 0);
    const { data } = context.getImageData(0, 0, width, height);
    const pixels = Uint8Array.from({ length: width * height }, (_, index) => data[4 * index]!);
    return { pixels, light: lightFrom(pixels) };
  })().catch((error) => {
    loading = undefined;
    throw error;
  }));
