// Our own 3D letters with cut corners, for the pictures of the brand page (branding/make.mjs, which
// runs this without a build, so only types may be added to plain JavaScript here). They are
// drawn by us on purpose: Minecraft's title font belongs to Mojang, and their rules don't allow it in the logo of something else.

export type Point = [number, number];
export type Vector = [number, number, number];

const shapes = (...outlines: string[]) => outlines.map((outline) => outline.split(' ').map((point) => point.split(',').map(Number) as Point));
/** Each letter as its outline and its holes, clockwise from the top left. y goes down. */
const LETTERS: Record<string, Point[][]> = {
  K: shapes('0,0 2.6,0 2.6,3.6 5,0 8.2,0 4.9,4.8 8.4,10 5.2,10 2.6,6.1 2.6,10 0,10'),
  O: shapes('2,0 6,0 8,2 8,8 6,10 2,10 0,8 0,2', '2.6,3 2.6,7 3.2,7.6 4.8,7.6 5.4,7 5.4,3 4.8,2.4 3.2,2.4'),
  B: shapes('0,0 5.8,0 7.6,1.8 7.6,3.9 6.6,4.9 7.8,6.1 7.8,8.2 6,10 0,10', '2.6,2.3 2.6,3.9 4.6,3.9 5,3.5 5,2.7 4.6,2.3', '2.6,6 2.6,7.7 4.8,7.7 5.2,7.3 5.2,6.4 4.8,6'),
  Y: shapes('0,0 2.9,0 4.2,3.4 5.5,0 8.4,0 5.5,6.2 5.5,10 2.9,10 2.9,6.2'),
  T: shapes('0,0 7.8,0 7.8,2.4 5.2,2.4 5.2,10 2.6,10 2.6,2.4 0,2.4'),
  E: shapes('0,0 6.8,0 6.8,2.4 2.6,2.4 2.6,3.8 6.2,3.8 6.2,6.1 2.6,6.1 2.6,7.6 6.8,7.6 6.8,10 0,10'),
  L: shapes('0,0 2.6,0 2.6,7.6 6.6,7.6 6.6,10 0,10'),
  A: shapes('2.6,0 5.8,0 8.4,10 5.7,10 5.3,8.3 3.1,8.3 2.7,10 0,10', '4.2,3 3.5,6.1 4.9,6.1'),
  U: shapes('0,0 2.6,0 2.6,7 3.2,7.6 4.8,7.6 5.4,7 5.4,0 8,0 8,8 6,10 2,10 0,8'),
  N: shapes('0,0 2.5,0 5.6,5.2 5.6,0 8.2,0 8.2,10 5.7,10 2.6,4.8 2.6,10 0,10'),
  C: shapes('2,0 6,0 8,2 8,3.8 5.4,3.8 5.4,3 4.8,2.4 3.2,2.4 2.6,3 2.6,7 3.2,7.6 4.8,7.6 5.4,7 5.4,6.2 8,6.2 8,8 6,10 2,10 0,8 0,2'),
  H: shapes('0,0 2.6,0 2.6,3.8 5.4,3.8 5.4,0 8,0 8,10 5.4,10 5.4,6.2 2.6,6.2 2.6,10 0,10'),
  R: shapes('0,0 5.8,0 7.8,2 7.8,4.6 6.3,6.1 8.2,10 5.3,10 3.7,6.6 2.6,6.6 2.6,10 0,10', '2.6,2.3 2.6,4.4 4.8,4.4 5.2,4 5.2,2.7 4.8,2.3'),
};
/** How high every letter is. */
export const HEIGHT = 10;
const GAP = 0.9;
/** The place of the cube in "K*BYTE". */
const CUBE_WIDTH = 10.4;

const width = (sign: string) => (sign === ' ' ? 3.5 : sign === '*' ? CUBE_WIDTH : Math.max(...LETTERS[sign]![0]!.map(([x]) => x)));

/** Where the letters of one line are, from its middle to the right. "*" is the place of the cube. */
export function line(text: string) {
  let x = -[...text].reduce((sum, sign) => sum + width(sign) + GAP, -GAP) / 2;
  const letters: { sign: string; outlines: Point[][] }[] = [];
  let cube: number | undefined;
  for (const sign of text) {
    if (sign === '*') cube = x + CUBE_WIDTH / 2;
    else if (sign !== ' ') letters.push({ sign, outlines: LETTERS[sign]!.map((outline) => outline.map(([px, py]) => [x + px, py] as Point)) });
    x += width(sign) + GAP;
  }
  return { half: x - GAP, letters, cube };
}

type Facing = 'up' | 'left' | 'right' | 'down';
/** The colours of the front from top to bottom, and of the sides by where they face. */
export type Colours = { front: [string, string]; sides: Record<Facing, string> };
/** The sides of a letter: from one point of an outline to the next, and which of the four colours it has. */
export const sidesOf = (outlines: Point[][]) =>
  outlines.flatMap((outline) =>
    outline.map((from, index) => {
      const to = outline[(index + 1) % outline.length]!;
      const [x, y] = [to[1] - from[1], from[0] - to[0]].map((value) => value / Math.hypot(to[0] - from[0], to[1] - from[1])) as Point;
      return { from, to, normal: [x, y] as Point, facing: (y < -0.35 ? 'up' : y > 0.35 ? 'down' : x < 0 ? 'left' : 'right') as Facing };
    }),
  );

/** The lines of the title, in Blockbench's units: how big a letter's unit is, where the line stands, and how thick it is. */
export const TITLE = [
  { size: 4, bottom: 0, thick: 12 },
  { size: 2.5, bottom: -36, thick: 6 },
];
/** The cube of the logo in the title: the edge of one of its blocks, and how far the orange one floats above its hole. */
export const CUBE = { edge: 15, lift: 0.55 };
/** Where Blockbench's title plugin puts the camera. It looks at the middle, and things go towards lower x from left to right. */
const CAMERA: Vector = [0, -170, -320];
/** How far away that is. */
export const EYE = Math.hypot(...CAMERA);

export const dot = (a: Vector, b: Vector) => a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
export const minus = (a: Vector, b: Vector): Vector => [a[0] - b[0], a[1] - b[1], a[2] - b[2]];
export const unit = (a: Vector) => a.map((value) => value / Math.hypot(...a)) as Vector;
export const cross = ([a, b, c]: Vector, [x, y, z]: Vector): Vector => [b * z - c * y, c * x - a * z, a * y - b * x];
/** Right, up and towards the viewer, for somebody who looks along "towards" and calls "up" up. */
export function view(towards: Vector, up: Vector): [Vector, Vector, Vector] {
  const front = unit(towards);
  const above = unit(minus(up, front.map((value) => value * dot(up, front)) as Vector));
  return [cross(above, front), above, front];
}

/** Right, up and towards the viewer for the letters: they are seen a little from below. */
export const LETTERS_SEEN = view(CAMERA, [0, 1, 0]);

/** What is left of an outline between two points. Parts of its edge can lie on each other, which fills nothing. */
const clip = (outline: Point[], [left, top]: Point, [right, low]: Point) => {
  let points = outline;
  for (const [axis, limit, sign] of [[0, left, 1], [0, right, -1], [1, top, 1], [1, low, -1]] as const)
    points = points.flatMap((point, index) => {
      const before = points.at(index - 1)!;
      const [now, last] = [point, before].map((each) => (each[axis] - limit) * sign) as Point;
      const cut = (): Point => [0, 1].map((each) => before[each]! + ((point[each]! - before[each]!) * last) / (last - now)) as Point;
      return [...(now >= 0 !== last >= 0 ? [cut()] : []), ...(now >= 0 ? [point] : [])];
    });
  return points;
};
/** The parts of a line inside of a letter, along `axis` where the other one is `at`. */
const inside = (outlines: Point[][], axis: 0 | 1, at: number, [from, to]: Point) => {
  const crossed = outlines.flatMap((outline) => outline.flatMap((point, index) => {
    const before = outline.at(index - 1)!;
    const [a, b] = [before[1 - axis]!, point[1 - axis]!];
    return a > at === b > at ? [] : [before[axis] + ((point[axis] - before[axis]) * (at - a)) / (b - a)];
  })).toSorted((a, b) => a - b);
  return crossed.flatMap((start, index) => (index % 2 ? [] : [[Math.max(start, from), Math.min(crossed[index + 1]!, to)] as Point])).filter(([start, end]) => end - start > 0.01);
};
/** Where letters are cut into blocks: from the top, and from each side. These are the widths of most strokes, a little less so that no thin rest is left. */
const CUTS = { rows: [2.45, 5, 7.55], side: 2.55 };

/**
 * The same as the model, but as shapes for an SVG. Each line is { text, front, sides }: the colours of the front from top to
 * bottom, and of the sides by where they face. `second` are the colours of the second word. `rows` says where the lines are.
 * Gives the shapes, the space they need, and the middle of the cube's place. `isStraight` is for logos: seen from so far away that no
 * letter leans.
 */
export function draw(lines: (Colours & { text: string; second?: Colours })[], rows = TITLE, isStraight = false) {
  const laid = lines.map((each, index) => ({ ...each, ...rows[index]!, ...line(each.text) }));
  // long lines are seen from further away, or their ends would lean too much
  const far = isStraight ? 1000 : Math.max(1, ...laid.map(({ half, size }) => (half * size) / 115));
  const camera = CAMERA.map((value) => value * far) as Vector;
  const [right, up, towards] = view(camera, [0, 1, 0]);
  const [low, high]: [Point, Point] = [[Infinity, Infinity], [-Infinity, -Infinity]];
  const project = (point: Vector): Point => {
    const from = minus(point, camera);
    const scale = Math.hypot(...camera) / -dot(from, towards);
    return [dot(from, right) * scale, -dot(from, up) * scale];
  };
  const path = (points: Point[]) => `M${points.map((point) => point.map((value) => Number(value.toFixed(2))).join(' ')).join('L')}z`;
  let cube: Point | undefined;
  let gradients = '';
  let drawn = '';
  const add = (text: string, letters: ReturnType<typeof line>['letters'], colours: Colours, { size, bottom, thick }: (typeof TITLE)[number]) => {
    const place = ([x, y]: Point, back = 0): Vector => [-x * size, bottom + (HEIGHT - y) * size, (back - 0.5) * thick];
    const show = (point: Point, back?: number) => {
      const flat = project(place(point, back));
      for (const axis of [0, 1] as const) [low[axis], high[axis]] = [Math.min(low[axis], flat[axis]), Math.max(high[axis], flat[axis])];
      return flat;
    };
    const sides = letters.flatMap(({ outlines }) => sidesOf(outlines)).flatMap(({ from, to, facing }) => {
      const corners = [place(from), place(to), place(to, 1), place(from, 1)] as const;
      const normal = cross(minus(corners[1], corners[0]), minus(corners[2], corners[0]));
      if (dot(normal, minus(camera, corners[0])) <= 0) return [];
      const middle = corners[0].map((value, axis) => (value + corners[2][axis]!) / 2) as Vector;
      const colour = colours.sides[facing];
      // the line closes the gaps between the shapes
      return { distance: Math.hypot(...minus(middle, camera)), shape: `<path fill="${colour}" stroke="${colour}" stroke-width=".25" stroke-linejoin="round" d="${path([show(from), show(to), show(to, 1), show(from, 1)])}"/>` };
    });
    drawn += sides.toSorted((a, b) => b.distance - a.distance).map(({ shape }) => shape).join('');
    let fill = colours.front[0];
    if (colours.front[1] !== fill) {
      const [top, end] = [0, HEIGHT].map((y) => show([letters[0]!.outlines[0]![0]![0], y])[1].toFixed(2));
      gradients += `<linearGradient id="front-${text}" gradientUnits="userSpaceOnUse" x1="0" x2="0" y1="${top}" y2="${end}"><stop stop-color="${fill}"/><stop offset="1" stop-color="${colours.front[1]}"/></linearGradient>`;
      fill = `url(#front-${text})`;
    }
    drawn += `<path fill="${fill}" fill-rule="evenodd" d="${letters.flatMap(({ outlines }) => outlines.map((outline) => path(outline.map((point) => show(point))))).join('')}"/>`;
  };
  for (const { text, front, sides, second, letters, cube: gap, ...row } of laid) {
    if (gap !== undefined) cube = project([-gap * row.size, row.bottom + (HEIGHT / 2) * row.size, 0]);
    const first = second ? text.indexOf(' ') : letters.length;
    add(text.split(' ')[0]!.replace('*', 'O'), letters.slice(0, first), { front, sides }, row);
    if (second) add(text.split(' ')[1]!, letters.slice(first), second, row);
  }
  /** The letters as solid blocks, in the order in which they have to be drawn. `at` is where in the line each one is, from 0 to 1, and how far up. */
  const pieces = () => laid.flatMap(({ letters, size, bottom, thick, sides, half, text }, index) => {
    const place = ([x, y]: Point, back = 0): Vector => [-x * size, bottom + (HEIGHT - y) * size, (back - 0.5) * thick];
    const side = (from: Point, to: Point, facing: Facing) => {
      const corners = [place(from), place(to), place(to, 1), place(from, 1)] as const;
      const normal = cross(minus(corners[1], corners[0]), minus(corners[2], corners[0]));
      return dot(normal, minus(camera, corners[0])) > 0 ? [{ facing, colour: sides[facing], path: path(corners.map(project)) }] : [];
    };
    return letters
      .flatMap(({ outlines }) => {
        const xs = outlines[0]!.map(([x]) => x);
        const [start, end] = [Math.min(...xs), Math.max(...xs)];
        const [columns, heights] = [[-Infinity, start + CUTS.side, end - CUTS.side, Infinity], [-Infinity, ...CUTS.rows, Infinity]];
        return heights.slice(1).flatMap((below, row) => columns.slice(1).flatMap((until, column) => {
          const [left, top] = [columns[column]!, heights[row]!];
          // they reach a little into each other, or lines would be seen between them
          const front = outlines.map((outline) => clip(outline, [left - 0.06, top - 0.06], [until + 0.06, below + 0.06])).filter((outline) => outline.length > 2);
          const area = front.reduce((sum, outline) => sum + outline.reduce((part, [x, y], at) => part + x * outline.at(at - 1)![1] - outline.at(at - 1)![0] * y, 0) / 2, 0);
          if (Math.abs(area) < 0.7) return [];
          const own = sidesOf(outlines).flatMap(({ from, to, facing }) => {
            const [a, b] = clip([from, to], [left, top], [until, below]);
            if (!a || !b) return [];
            // clip() can turn it around
            const isTurned = (b[0] - a[0]) * (to[0] - from[0]) + (b[1] - a[1]) * (to[1] - from[1]) < 0;
            return isTurned ? side(b, a, facing) : side(a, b, facing);
          });
          const cut = [
            ...(Number.isFinite(until) ? inside(outlines, 1, until - 0.001, [top, below]).flatMap(([a, b]) => side([until, a], [until, b], 'right')) : []),
            ...(Number.isFinite(left) ? inside(outlines, 1, left + 0.001, [top, below]).flatMap(([a, b]) => side([left, b], [left, a], 'left')) : []),
            ...(Number.isFinite(below) ? inside(outlines, 0, below - 0.001, [left, until]).flatMap(([a, b]) => side([b, below], [a, below], 'down')) : []),
          ];
          const middle = (Math.max(left, start) + Math.min(until, end)) / 2;
          return [{ line: index, text, at: (middle + half) / (2 * half), up: 3 - row, row, middle, sides: [...cut, ...own], front: front.map((outline) => path(outline.map((point) => project(place(point))))).join('') }];
        }));
      })
      // their depth goes down and towards the middle, where the next ones cover it
      .toSorted((a, b) => a.row - b.row || Math.abs(b.middle) - Math.abs(a.middle));
  });
  return { pieces, shapes: (gradients && `<defs>${gradients}</defs>`) + drawn, x: low[0], y: low[1], w: high[0] - low[0], h: high[1] - low[1], cube };
}
