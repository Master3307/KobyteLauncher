// The ground of blocks around the logo on the home page. Its blocks are half as big as the logo's and lie on the same
// grid, so both fit together at any size. One unit is half a block wide (17.32) and half a block's slope high (10).
// Higher tops are lighter. The lowest have the colour of the page, so the ground runs into the next section without an edge.
// Every visible face is made of triangles between two neighbouring columns, so each column only remembers which face is
// in front.
const FROM = -116;
const TO = 98;
const BACK = -6;
/** From this row on, the ground is flat: the hero ends somewhere below it. */
const FLAT = 8;
const BOTTOM = 100;

const TOPS = ['pit', 'floor', 'step', 'hill', 'peak'] as const;
const FACES = [...TOPS, 'left', 'right'] as const;
type Face = (typeof FACES)[number];

/** A number from 0 to 1 that looks random, but is always the same for the same place. */
const random = (a: number, b: number) => Math.abs(Math.sin(a * 12.9 + b * 78.2) * 43758.5) % 1;

/** Starts and ends slowly. */
const smooth = (t: number) => t * t * (3 - 2 * t);
const mix = (from: number, to: number, t: number) => from + (to - from) * t;

/** Generated hills from 0 to 1 that never repeat: random heights every few blocks, with smooth slopes between them. */
const terrain = (a: number, b: number, size: number) => {
  const [i, j] = [Math.floor(a / size), Math.floor(b / size)];
  const [u, v] = [smooth(a / size - i), smooth(b / size - j)];
  return mix(mix(random(i, j), random(i + 1, j), u), mix(random(i, j + 1), random(i + 1, j + 1), u), v);
};

/** How many columns away from the text and the logo, which are in the middle of the page. */
const outside = (x: number, left: number, right: number) => Math.max(left - x, x - right, 0);

/** How high the ground is, in blocks, or nothing where there is none. The logo stands on -2. */
const height = (a: number, b: number) => {
  const x = a - b;
  const row = a + b;
  if (row >= FLAT || Math.max(Math.abs(a - 0.5), Math.abs(b - 0.5)) < 3) return -2;
  // the ground starts below the text and reaches farther back on both sides of it
  if (row < 3 - outside(x, -26, -9)) return undefined;
  // higher at the sides, and running out towards the front
  const sides = Math.min(outside(x, -26, 8) / 8, 1);
  const hills = Math.round(3.6 * terrain(a, b, 3.7) + 2.6 * terrain(a, b, 1.6) + sides - Math.max(row, 0) * 0.3 - 4.2);
  // never in front of the logo or behind the text
  const highest = row > 1 && Math.abs(x) < 6 ? -2 : row < 5 && !outside(x, -26, -9) ? -2 : 1;
  return Math.max(Math.min(hills, highest), -3);
};

const columns = Array.from({ length: TO - FROM }, (): Face[] => []);
/** Fills a part of a column with a face. It covers what was there. */
const paint = (column: number, from: number, to: number, face: Face) => {
  for (let y = from; y < to; y++) if (columns[column - FROM]) columns[column - FROM]![y + 100] = face;
};

// Back to front, so nearer blocks are drawn over farther ones.
for (let row = BACK; row < BOTTOM + 10; row++) {
  for (let x = FROM; x <= TO; x++) {
    if ((x + row) % 2) continue;
    const blocks = height((row + x) / 2, (row - x) / 2);
    if (blocks === undefined) continue;
    const y = row - 2 * blocks;
    paint(x - 1, y - 1, y, TOPS[blocks + 3]!);
    paint(x, y - 1, y, TOPS[blocks + 3]!);
    paint(x - 1, y, BOTTOM, 'left');
    paint(x, y, BOTTOM, 'right');
  }
}

/** Triangles point left and right in turns. */
const slope = (x: number, y: number) => ((x + y) % 2 ? 1 : -1);

type Point = [x: number, y: number];

/**
 * The outlines around all triangles of a face. An edge between two of them is there once in each direction and falls away:
 * browsers would leave a thin line there at most zoom levels.
 */
const outline = (triangles: Point[]) => {
  const edges = new Map<string, Point[]>();
  const add = (from: Point, to: Point) => {
    const back = edges.get(to.join())?.findIndex((end) => end.join() === from.join()) ?? -1;
    if (back >= 0) edges.get(to.join())!.splice(back, 1);
    else edges.set(from.join(), [...(edges.get(from.join()) ?? []), to]);
  };
  for (const [x, y] of triangles) {
    const corners: Point[] = slope(x, y) < 0 ? [[x, y], [x + 1, y - 1], [x + 1, y + 1]] : [[x, y - 1], [x + 1, y], [x, y + 1]];
    for (const [index, corner] of corners.entries()) add(corner, corners[(index + 1) % 3]!);
  }
  let path = '';
  for (const [start, ends] of edges) {
    while (ends.length) {
      let [x, y] = start.split(',').map(Number) as Point;
      path += `M${x} ${y}`;
      let [dx, dy] = [0, 0];
      for (let next = ends.pop(); next; next = next.join() === start ? undefined : edges.get(next.join())?.pop()) {
        const [nextX, nextY] = [next[0] - x, next[1] - y];
        // goes on in the same direction
        if (dx * nextY === dy * nextX && dx * nextX + dy * nextY > 0) [dx, dy] = [dx + nextX, dy + nextY];
        else {
          if (dx || dy) path += `l${dx} ${dy}`;
          [dx, dy] = [nextX, nextY];
        }
        [x, y] = next;
      }
      path += 'z';
    }
  }
  return path;
};

const triangles: Partial<Record<Face, Point[]>> = {};
let skyline = `M${FROM} ${BOTTOM}`;
columns.forEach((faces, index) => {
  const x = index + FROM;
  const highest = faces.findIndex(Boolean) - 100;
  skyline += `L${x} ${slope(x, highest) < 0 ? highest : highest - 1}l1 ${slope(x, highest)}`;
  faces.forEach((face, y) => (triangles[face] ??= []).push([x, y - 100]));
});
const paths = FACES.map((face) => ({ face, path: outline(triangles[face] ?? []) }));

/** Decorative. Put it behind the logo, at the same place and size. */
export function BlockField({ className }: { className: string }) {
  return (
    <>
      {/* The light on it. It comes first, because the ground is so long that Firefox may show the page before its end has arrived.
          BlockMark.tsx has its colours. */}
      <svg className={`block-field block-field-light ${className}`} viewBox="-74 -106 148 194" aria-hidden="true">
        <circle className="block-glow" cy="-10" r="95" fill="url(#block-glow)" />
      </svg>
      <svg className={`block-field ${className}`} viewBox="-74 -106 148 194" aria-hidden="true">
        {/* first with wider edges, which close the gaps between the faces from below, but never stick out */}
        {['ground edges', 'ground'].map((part, index) => (
          <g key={part} clipPath={index ? undefined : 'url(#ground)'}>
            <g className={part} transform="scale(17.32 10)">
              {paths.map(({ face, path }) => (
                <path key={face} className={face} d={path} />
              ))}
            </g>
          </g>
        ))}
        <clipPath id="ground">
          <path transform="scale(17.32 10)" d={`${skyline}V${BOTTOM}z`} />
        </clipPath>
        {/* gone before the ground runs into the page */}
        <linearGradient id="ground-end" gradientUnits="userSpaceOnUse" x2="0" y1="60" y2="110">
          <stop stopColor="#fff" />
          <stop offset="1" stopColor="#fff" stopOpacity="0" />
        </linearGradient>
        <mask id="ground-light" maskUnits="userSpaceOnUse" x="-2010" y="-200" width="3710" height="400">
          <path fill="url(#ground-end)" d="M-2010-200h3710v400h-3710z" />
        </mask>
        <g className="ground-wave" clipPath="url(#ground)" mask="url(#ground-light)">
          {[9, 5, 2].map((width) => (
            <path key={width} strokeWidth={width} d="M0 20 34.64 40 0 60-34.64 40z" />
          ))}
        </g>
      </svg>
    </>
  );
}
