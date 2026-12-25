import { Fragment } from 'react';

// The logo: eight blocks, one for each bit in a byte. The last one has risen out of the others.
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

/** Corners in the form SVG wants them. */
const points = (...pairs: [number, number][]) =>
  pairs.map(([x, y]) => `${x.toFixed(1)},${y.toFixed(1)}`).join(' ');

/** Decorative: the name is always next to it as text. With `show`, BlockShow.css builds it up block by block. */
export function BlockMark({ className, show }: { className: string; show?: boolean }) {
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
          <Fragment key={index}>
            {last && show && (
              <g className="block-light">
                <linearGradient id="block-beam" x2="0" y1="1" y2="0">
                  <stop stopColor="color-mix(in srgb, var(--accent-light) 35%, #ffffff)" />
                  <stop offset="0.4" stopColor="var(--accent-light)" stopOpacity="0.7" />
                  <stop offset="1" stopColor="var(--accent)" stopOpacity="0" />
                </linearGradient>
                <circle className="block-glow" cy="-10" r="60" fill="url(#block-glow)" />
                <path className="block-beam" fill="url(#block-beam)" d={`M${-DX}-${DY}L0 0 ${DX}-${DY}V-140H${-DX}z`} />
              </g>
            )}
            <g className={last ? 'block block-last' : 'block'}>
              <g className="edges">{faces}</g>
              {faces}
            </g>
          </Fragment>
        );
      })}
    </svg>
  );
}
