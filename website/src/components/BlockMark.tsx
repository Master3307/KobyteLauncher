// The logo: eight blocks, one for each bit in a byte. The last one has risen out of the others.
const EDGE = 40;
const DX = EDGE * 0.866;
const DY = EDGE * 0.5;
// The rise in Home.css starts this much lower.
const LIFT = 22;

// Back to front and bottom to top, so nearer blocks are drawn over farther ones.
const blocks = [0, 1].flatMap((z) => [
  [0, 0, z],
  [1, 0, z],
  [0, 1, z],
  [1, 1, z],
]) as [number, number, number][];

const points = (...pairs: [number, number][]) =>
  pairs.map(([x, y]) => `${x.toFixed(1)},${y.toFixed(1)}`).join(' ');

/** Decorative: the name is always next to it as text. */
export function BlockMark({ className }: { className: string }) {
  return (
    <svg className={`block-mark ${className}`} viewBox="-74 -106 148 194" aria-hidden="true">
      {blocks.map(([x, y, z], index) => {
        const last = index === blocks.length - 1;
        const cx = (x - y) * DX;
        const cy = (x + y) * DY - z * EDGE - (last ? LIFT : 0);
        const faces = (
          <>
            <polygon className="top" points={points([cx, cy - EDGE], [cx + DX, cy - DY], [cx, cy], [cx - DX, cy - DY])} />
            <polygon className="left" points={points([cx - DX, cy - DY], [cx, cy], [cx, cy + EDGE], [cx - DX, cy + DY])} />
            <polygon className="right" points={points([cx + DX, cy - DY], [cx, cy], [cx, cy + EDGE], [cx + DX, cy + DY])} />
          </>
        );
        return (
          <g key={index} className={last ? 'block block-last' : 'block'}>
            <g className="edges">{faces}</g>
            {faces}
          </g>
        );
      })}
    </svg>
  );
}
