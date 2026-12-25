// The ground of blocks around the logo on the home page. Its blocks are half as big as the logo's and lie on the same
// grid, so both fit together at any size. One unit is half a block wide (17.32) and half a block's slope high (10).
// Every visible face is made of triangles between two neighbouring columns, so each column only remembers which face is
// in front.
const FROM = -50;
const TO = 50;
const BACK = -6;
const BOTTOM = 34;

type Face = 'top' | 'left' | 'right';

/** How high the ground is, in blocks. The logo stands on -2. */
const height = (a: number, b: number) => {
  const hills = Math.round(1.5 * Math.sin(a * 0.55 + 1) + 1.3 * Math.cos(b * 0.47) + 1.1 * Math.sin((a + b) * 0.31 + 0.6)) - 2;
  // level under the logo and never in front of it
  if (Math.max(Math.abs(a - 0.5), Math.abs(b - 0.5)) < 3) return -2;
  return a + b > 1 && Math.abs(a - b) < 6 ? Math.min(hills, -2) : hills;
};

const columns = Array.from({ length: TO - FROM }, (): Face[] => []);
const paint = (column: number, from: number, to: number, face: Face) => {
  for (let y = from; y < to; y++) if (columns[column - FROM]) columns[column - FROM]![y + 100] = face;
};

// Back to front, so nearer blocks are drawn over farther ones.
for (let row = BACK; row < BOTTOM + 10; row++) {
  for (let x = FROM; x <= TO; x++) {
    if ((x + row) % 2) continue;
    const y = row - 2 * height((row + x) / 2, (row - x) / 2);
    paint(x - 1, y - 1, y, 'top');
    paint(x, y - 1, y, 'top');
    paint(x - 1, y, BOTTOM, 'left');
    paint(x, y, BOTTOM, 'right');
  }
}

const paths: Record<Face, string> = { top: '', left: '', right: '' };
columns.forEach((faces, index) => {
  const x = index + FROM;
  // Triangles point left and right in turns.
  const slope = (y: number) => ((x + y) % 2 ? 1 : -1);
  for (let from = 0; from < faces.length; ) {
    const face = faces[from];
    let to = from + 1;
    while (to < faces.length && faces[to] === face) to++;
    if (face) {
      const first = from - 100;
      const last = to - 101;
      const top = slope(first) < 0 ? first : first - 1;
      const right = top + slope(first);
      const bottomRight = slope(last) < 0 ? last + 1 : last;
      paths[face] += `M${x} ${top}l1 ${slope(first)}v${bottomRight - right}l-1 ${slope(last)}z`;
    }
    from = to;
  }
});

/** Decorative. Put it behind the logo, at the same place and size. */
export function BlockField({ className }: { className: string }) {
  return (
    <svg className={`block-field ${className}`} viewBox="-74 -106 148 194" aria-hidden="true">
      <g transform="scale(17.32 10)">
        {(['top', 'left', 'right'] as const).map((face) => (
          <path key={face} className={face} d={paths[face]} />
        ))}
      </g>
    </svg>
  );
}
