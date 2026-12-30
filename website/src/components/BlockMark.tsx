// The logo: eight blocks, one for each bit in a byte. The last one has risen out of the others.
import type { CSSProperties } from 'react';

const EDGE = 40;
const DX = EDGE * 0.866;
const DY = EDGE * 0.5;
// The rise in BlockShow.css starts this much lower.
const LIFT = 22;

// Back to front and bottom to top, so nearer blocks are drawn over farther ones.
const blocks = [0, 1].flatMap((z) => [
  [0, 0, z],
  [1, 0, z],
  [0, 1, z],
  [1, 1, z],
]) as [number, number, number][];

/** Small blocks of light that fly up around the last block when it rises: from where, when, how big and how high. */
const SPARKS = [[-27, 1.32, 0.9, 62], [22, 1.4, 1.1, 78], [-12, 1.5, 0.6, 88], [31, 1.62, 0.7, 54], [-32, 1.74, 0.6, 72], [9, 1.8, 0.8, 92]] as const;

/** From the front corner of the closed cube's top, in blocks: back to the left, back to the right and down. */
type Corner = [left: number, right: number, down: number];

/** Corners in the form SVG wants them. */
const points = (corners: Corner[]) => corners.map(([left, right, down]) => `${((right - left) * DX).toFixed(2)},${(down * EDGE - (left + right) * DY).toFixed(2)}`).join(' ');

/**
 * What lies below the faces: browsers leave a thin line where two shapes only touch, and this shows through it. It ends a
 * little inside of the outer edge, which would be heavier in some places otherwise.
 */
const base = (size: number): Corner[] => {
  const end = size - 0.03;
  return [[0.03, end, 0.03], [end, end, 0], [end, 0.03, 0.03], [end, 0.03, end], [0, 0, end], [0.03, end, end]];
};

/** The three faces of the block that rises, where it lies closed. The other blocks are the same ones, moved. */
const blockFaces = (left = 1, right = 1, down = 1, from = 0): [string, Corner[]][] => [
  ['top', [[from, from, 0], [left, from, 0], [left, right, 0], [from, right, 0]]],
  ['left', [[from, 0, from], [left, 0, from], [left, 0, down], [from, 0, down]]],
  ['right', [[0, from, from], [0, right, from], [0, right, down], [0, from, down]]],
];

/**
 * The same a little over the block's neighbours, so that nothing shows between them. Only faces on the outside have any.
 * Blocks that move are only a little larger, or it would stick out beside them.
 */
const joint = (x: number, y: number, z: number, over = 0.015) =>
  blockFaces(...([x, y, z].map((hasNeighbour) => (hasNeighbour ? 1 + over : 0.97)) as Corner), 0.03).filter(([face]) => (face === 'top' ? true : face === 'left' ? y : x));

/** The cube without that block: its three sides, and the three faces in the gap. */
const bodyFaces: [string, Corner[]][] = [
  ['top', [[0, 0, 1], [1, 0, 1], [1, 1, 1], [0, 1, 1]]],
  ['left', [[0, 1, 0], [1, 1, 0], [1, 1, 1], [0, 1, 1]]],
  ['right', [[1, 0, 0], [1, 1, 0], [1, 1, 1], [1, 0, 1]]],
  ['top', [[1, 0, 0], [2, 0, 0], [2, 2, 0], [0, 2, 0], [0, 1, 0], [1, 1, 0]]],
  ['left', [[1, 0, 0], [2, 0, 0], [2, 0, 2], [0, 0, 2], [0, 0, 1], [1, 0, 1]]],
  ['right', [[0, 1, 0], [0, 2, 0], [0, 2, 2], [0, 0, 2], [0, 0, 1], [0, 1, 1]]],
];

const Faces = ({ faces }: { faces: [string, Corner[]][] }) => faces.map(([face, corners], index) => <polygon key={index} className={face} points={points(corners)} />);

/**
 * Decorative: the name is always next to it as text. The cube is one piece, so there is nothing between its blocks at any
 * zoom level. With `show`, BlockShow.css builds it up from single blocks first.
 */
export function BlockMark({ className, show }: { className: string; show?: boolean }) {
  return (
    <svg className={`block-mark ${className}`} viewBox="-74 -106 148 194" aria-hidden="true">
      {show &&
        blocks.slice(0, -1).map(([x, y, z], index) => (
          <g key={index} className="block">
            <g transform={`translate(${((x - y) * DX).toFixed(2)} ${(x + y - 2) * DY - (z - 1) * EDGE})`}>
              <Faces faces={[...joint(x, y, z), ['left', base(1)], ...blockFaces()]} />
            </g>
          </g>
        ))}
      <g className="block-body">
        <Faces faces={[['left', base(2)], ...bodyFaces]} />
      </g>
      {show && (
        <g className="block-light">
          <linearGradient id="block-beam" x2="0" y1="1" y2="0">
            <stop stopColor="color-mix(in srgb, var(--accent-light) 35%, #ffffff)" />
            <stop offset="0.4" stopColor="var(--accent-light)" stopOpacity="0.7" />
            <stop offset="1" stopColor="var(--accent)" stopOpacity="0" />
          </linearGradient>
          <linearGradient id="block-beam-sides">
            <stop stopColor="#fff" stopOpacity="0" />
            <stop offset="0.3" stopColor="#fff" />
            <stop offset="0.7" stopColor="#fff" />
            <stop offset="1" stopColor="#fff" stopOpacity="0" />
          </linearGradient>
          <mask id="block-beam-soft" maskUnits="userSpaceOnUse" x={-DX} y="-170" width={2 * DX} height="180">
            <path fill="url(#block-beam-sides)" d={`M${-DX}-170H${DX}V10H${-DX}z`} />
          </mask>
          {/* also for the light on the ground, but here, because the logo comes first in the page */}
          <radialGradient id="block-glow">
            <stop stopColor="var(--accent-light)" />
            <stop offset="0.45" stopColor="var(--accent)" stopOpacity="0.45" />
            <stop offset="1" stopColor="var(--accent)" stopOpacity="0" />
          </radialGradient>
          <circle className="block-glow" cy="-10" r="60" fill="url(#block-glow)" />
          {/* the light of the block on the faces of its gap */}
          <g className="block-shine">
            <Faces faces={bodyFaces.slice(0, 3)} />
          </g>
          <g mask="url(#block-beam-soft)">
            <path className="block-beam" fill="url(#block-beam)" d={`M${-DX}-${DY}L0 0 ${DX}-${DY}V-160H${-DX}z`} />
          </g>
          {SPARKS.map(([x, at, size, up], index) => (
            <g key={index} transform={`translate(${x} ${-8 - Math.abs(x) * 0.4}) scale(${size})`}>
              <path className="block-spark" style={{ '--at': `${at}s`, '--up': `${-up / size}px` } as CSSProperties} d="M0-2 1.73-1V1L0 2-1.73 1V-1z" />
            </g>
          ))}
        </g>
      )}
      {show && (
        <g className="block-joint">
          <Faces faces={joint(1, 1, 1, 0.03)} />
        </g>
      )}
      <g className="block block-last">
        <g transform={`translate(0 ${-LIFT})`}>
          <Faces faces={[['left', base(1)], ...blockFaces()]} />
        </g>
      </g>
    </svg>
  );
}
