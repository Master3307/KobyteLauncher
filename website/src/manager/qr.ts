// Draws QR codes, for setting up an authenticator app. Made here, because the text has a key in it that no other site may
// see, and because one size is enough: version 5 with 37 × 37 squares, low error correction and always the same mask.
// Scanners read all of that from the code itself. The names are those of the standard, ISO/IEC 18004.
const SIZE = 37;
const DATA = 108;
const CORRECTION = 26;
/** The most letters that fit. */
export const longest = DATA - 2;

/** Multiplies in the field that Reed-Solomon codes use, GF(256) with the polynomial 0x11d. */
function multiply(a: number, b: number) {
  let result = 0;
  for (let bit = 7; bit >= 0; bit--) result = (result << 1) ^ ((result >> 7) * 0x11d) ^ (((b >> bit) & 1) * a);
  return result;
}

/** The bytes that let a scanner repair what it could not see. */
function correction(data: number[]) {
  let divisor = [1];
  for (let i = 0, root = 1; i < CORRECTION; i++, root = multiply(root, 2))
    divisor = [...divisor, 0].map((value, at) => value ^ multiply(divisor[at - 1] ?? 0, root));
  const rest = [...data, ...Array<number>(CORRECTION).fill(0)];
  for (let i = 0; i < data.length; i++) {
    const factor = rest[i]!;
    divisor.forEach((value, at) => (rest[i + at]! ^= multiply(value, factor)));
  }
  return rest.slice(data.length);
}

/** The dark squares, row by row. The text can only have ASCII letters. */
export function qrCode(text: string): boolean[][] {
  if (text.length > longest) throw new RangeError('This text is too long');
  const bits = [4, text.length >> 4, text.length & 15, ...[...text].flatMap((letter) => [letter.charCodeAt(0) >> 4, letter.charCodeAt(0) & 15]), 0];
  const data = Array.from({ length: bits.length / 2 }, (_, i) => bits[2 * i]! * 16 + bits[2 * i + 1]!);
  while (data.length < DATA) data.push((data.length - bits.length / 2) % 2 ? 0x11 : 0xec);
  const bytes = [...data, ...correction(data)];

  const squares = Array.from({ length: SIZE }, () => Array<boolean | undefined>(SIZE).fill(undefined));
  const set = (row: number, column: number, dark: boolean) => {
    if (squares[row] && column >= 0 && column < SIZE) squares[row][column] = dark;
  };
  for (let i = 0; i < SIZE; i++) {
    set(6, i, i % 2 === 0);
    set(i, 6, i % 2 === 0);
  }
  /** A square in a square. `rings` says which distances from the middle are dark. */
  const target = (row: number, column: number, rings: boolean[]) => {
    const reach = rings.length - 1;
    for (let y = -reach; y <= reach; y++) for (let x = -reach; x <= reach; x++) set(row + y, column + x, rings[Math.max(Math.abs(x), Math.abs(y))]!);
  };
  const corner = [true, true, false, true, false];
  target(3, 3, corner);
  target(3, SIZE - 4, corner);
  target(SIZE - 4, 3, corner);
  target(SIZE - 7, SIZE - 7, [true, false, true]);
  // says twice which error correction and mask this is
  [...'111011111000100'].forEach((bit, i) => {
    set(8, i < 6 ? i : i < 8 ? i + 1 : SIZE - 15 + i, bit === '1');
    set(i < 7 ? SIZE - 1 - i : i < 9 ? 15 - i : 14 - i, 8, bit === '1');
  });
  // the eighth of them is there twice in this row, and next to the lower corner is one that is always dark
  set(8, SIZE - 8, true);
  set(SIZE - 8, 8, true);

  // the bits go up and down in columns of two, from the right, around everything that is there already
  let next = 0;
  for (let right = SIZE - 1; right > 0; right -= 2) {
    if (right === 6) right--;
    const up = ((right + 1) & 2) === 0;
    for (let i = 0; i < SIZE; i++)
      for (const column of [right, right - 1]) {
        const row = up ? SIZE - 1 - i : i;
        if (squares[row]![column] !== undefined) continue;
        const bit = ((bytes[next >> 3] ?? 0) >> (7 - (next & 7))) & 1;
        next++;
        squares[row]![column] = Boolean(bit) !== ((row + column) % 2 === 0);
      }
  }
  return squares as boolean[][];
}
