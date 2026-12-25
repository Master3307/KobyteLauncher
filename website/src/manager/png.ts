// Reads and writes the PNGs of skins without the browser's canvas. Browsers that protect against tracking change what
// a canvas gives back, and it forgets the colours of see-through pixels, where some mods keep their data.

/** Each pixel is 0xAARRGGBB, like in the launcher. */
export type Picture = { width: number; height: number; pixels: Uint32Array<ArrayBuffer> };
type Bytes = Uint8Array<ArrayBuffer>;

const collect = async (stream: ReadableStream<Bytes>, max: number) => {
  const reader = stream.getReader();
  const parts: Bytes[] = [];
  let size = 0;
  for (let part = await reader.read(); !part.done; part = await reader.read()) {
    size += part.value.length;
    if (size > max) throw new Error('The file is too large');
    parts.push(part.value);
  }
  return new Uint8Array(await new Blob(parts).arrayBuffer());
};
/** @param max a tiny file can claim to be gigantic, so it stops there */
export const inflate = (data: Bytes, format: 'deflate' | 'deflate-raw', max: number) =>
  collect(new Blob([data]).stream().pipeThrough(new DecompressionStream(format)), max);

const crcTable = Uint32Array.from({ length: 256 }, (_, n) => {
  let value = n;
  for (let bit = 0; bit < 8; bit++) value = value & 1 ? 0xedb88320 ^ (value >>> 1) : value >>> 1;
  return value;
});
/** The checksum of PNG and zip. */
export function crc32(data: Uint8Array) {
  let value = 0xffffffff;
  for (const byte of data) value = crcTable[(value ^ byte) & 255]! ^ (value >>> 8);
  return ~value >>> 0;
}

/** How many numbers a pixel has, by the PNG's colour type: grey, colours, palette, grey and colours with transparency. */
const CHANNELS: Record<number, number> = { 0: 1, 2: 3, 3: 1, 4: 2, 6: 4 };

/** Takes back what PNG does to each row so that it gets smaller. The rows start with the number of their filter. */
function unfilter(data: Uint8Array, rowSize: number, height: number, pixelSize: number) {
  const out = new Uint8Array(rowSize * height);
  for (let y = 0; y < height; y++) {
    const filter = data[y * (rowSize + 1)]!;
    for (let x = 0; x < rowSize; x++) {
      const at = y * rowSize + x;
      const left = x >= pixelSize ? out[at - pixelSize]! : 0;
      const up = y > 0 ? out[at - rowSize]! : 0;
      const corner = x >= pixelSize && y > 0 ? out[at - rowSize - pixelSize]! : 0;
      let guess = 0;
      if (filter === 1) guess = left;
      else if (filter === 2) guess = up;
      else if (filter === 3) guess = (left + up) >> 1;
      else if (filter === 4) {
        const [a, b, c] = [Math.abs(up - corner), Math.abs(left - corner), Math.abs(left + up - 2 * corner)];
        guess = a <= b && a <= c ? left : b <= c ? up : corner;
      }
      out[at] = data[y * (rowSize + 1) + 1 + x]! + guess;
    }
  }
  return out;
}

/** Fails if it isn't a skin that Minecraft accepts. Interlaced files aren't read, nobody saves skins like that. */
export async function readSkinPng(bytes: Bytes): Promise<Picture> {
  const view = new DataView(bytes.buffer, bytes.byteOffset, bytes.length);
  if (bytes.length > 1_048_576 || view.getUint32(0) !== 0x89504e47) throw new Error('This is no PNG');
  const [width, height] = [view.getUint32(16), view.getUint32(20)];
  const [depth, type, interlaced] = [bytes[24]!, bytes[25]!, bytes[28]!];
  const channels = CHANNELS[type];
  if (width !== 64 || (height !== 64 && height !== 32)) throw new Error('A skin has 64x64 or 64x32 pixels');
  if (!channels || ![1, 2, 4, 8, 16].includes(depth) || interlaced) throw new Error('This kind of PNG is not supported');

  let palette = new Uint8Array();
  let transparent = new Uint8Array();
  const parts: Bytes[] = [];
  for (let at = 8; at + 12 <= bytes.length; ) {
    const length = view.getUint32(at);
    const name = String.fromCharCode(...bytes.subarray(at + 4, at + 8));
    const data = bytes.slice(at + 8, at + 8 + length);
    if (name === 'PLTE') palette = data;
    else if (name === 'tRNS') transparent = data;
    else if (name === 'IDAT') parts.push(data);
    at += 12 + length;
  }
  const bits = channels * depth;
  const rowSize = Math.ceil((width * bits) / 8);
  const packed = new Uint8Array(await new Blob(parts).arrayBuffer());
  const data = await inflate(packed, 'deflate', (rowSize + 1) * height);
  if (data.length < (rowSize + 1) * height) throw new Error('The picture is cut off');
  const rows = unfilter(data, rowSize, height, Math.max(1, bits / 8));

  const pixels = new Uint32Array(width * height);
  for (let i = 0; i < pixels.length; i++) {
    const row = Math.floor(i / width) * rowSize;
    /** The number as it is in the file, but of 16 bits only the upper 8 */
    const read = (channel: number) => {
      const bit = ((i % width) * channels + channel) * depth;
      const byte = rows[row + (bit >> 3)]!;
      return depth >= 8 ? byte : (byte >> (8 - depth - (bit & 7))) & ((1 << depth) - 1);
    };
    let [r, g, b, a] = [read(0), 0, 0, 255];
    if (type === 3) {
      a = transparent[r] ?? 255;
      [r, g, b] = [palette[r * 3] ?? 0, palette[r * 3 + 1] ?? 0, palette[r * 3 + 2] ?? 0];
    } else if (channels >= 3) {
      [g, b] = [read(1), read(2)];
      if (channels === 4) a = read(3);
      // one colour can be named as the see-through one
      else if (transparent.length === 6 && depth === 8 && r === transparent[1] && g === transparent[3] && b === transparent[5]) a = 0;
    } else {
      if (channels === 2) a = read(1);
      else if (transparent.length === 2 && depth <= 8 && r === transparent[1]) a = 0;
      if (depth < 8) r *= 255 / ((1 << depth) - 1);
      g = b = r;
    }
    pixels[i] = ((a << 24) | (r << 16) | (g << 8) | b) >>> 0;
  }
  return { width, height, pixels };
}

/** One part of a PNG: its length, name, content and checksum. */
const chunk = (name: string, data: Uint8Array) => {
  const out = new Uint8Array(12 + data.length);
  const view = new DataView(out.buffer);
  view.setUint32(0, data.length);
  out.set(new TextEncoder().encode(name), 4);
  out.set(data, 8);
  view.setUint32(8 + data.length, crc32(out.subarray(4, 8 + data.length)));
  return out;
};
/** Always with all four channels. */
export async function writePng({ width, height, pixels }: Picture): Promise<Bytes> {
  const rows = new Uint8Array((width * 4 + 1) * height);
  pixels.forEach((pixel, i) => {
    const at = Math.floor(i / width) * (width * 4 + 1) + 1 + (i % width) * 4;
    rows.set([(pixel >>> 16) & 255, (pixel >>> 8) & 255, pixel & 255, pixel >>> 24], at);
  });
  const packed = await collect(new Blob([rows]).stream().pipeThrough(new CompressionStream('deflate')), Infinity);
  const head = new Uint8Array(13);
  new DataView(head.buffer).setUint32(0, width);
  new DataView(head.buffer).setUint32(4, height);
  head.set([8, 6], 8);
  const parts = [new Uint8Array([0x89, 0x50, 0x4e, 0x47, 13, 10, 26, 10]), chunk('IHDR', head), chunk('IDAT', packed), chunk('IEND', new Uint8Array())];
  return new Uint8Array(await new Blob(parts).arrayBuffer());
}
