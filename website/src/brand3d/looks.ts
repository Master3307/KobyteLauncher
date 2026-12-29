// The colours of the brand pictures, for branding/make.mjs (which runs this without a build) and their 3D view.
import type { Colours } from './letters.ts';
import { type BlockLook, type Faces, mix } from './motion.ts';

export const ORANGE: Faces = ['#ffa64d', '#f57900', '#a85400'];
/** Of blocks: top, left and right side. The orange is the same everywhere. "far" is the ground at the edges. */
export const LOOKS = {
  // plain: the one colour on a clear background, panel: behind the launcher's pictures
  dark: { page: '#1c1c1c', ink: '#ffffff', plain: '#ffffff', panel: '#2e2e2e', soft: '#cecece', link: '#ffa64d', grey: ['#6a6a6a', '#4a4a4a', '#333333'] as Faces, far: ['#242424', '#202020', '#1c1c1c'] as Faces },
  light: { page: '#e6e6e6', ink: '#1c1c1c', plain: '#000000', panel: '#ebebeb', soft: '#3b3b3b', link: '#7a3c00', grey: ['#f7f7f7', '#d2d2d2', '#b2b2b2'] as Faces, far: ['#e9e9e9', '#e0e0e0', '#d6d6d6'] as Faces },
};
type Base = (typeof LOOKS)['dark'];
export type InkedLook = Base & BlockLook & { accent: string; onlyOne?: boolean };
/** Block, lines and links are orange, or in the colour of the text for the versions in one colour. */
export const inOrange = (look: Base): InkedLook => ({ ...look, accent: ORANGE[1], block: ORANGE, hot: [['#f57900', '#ffd9a8'], ['#a85400', '#ffb566'], ['#7a2e00', '#e07a1a']] });
/** Shades of a single colour. The sides of the block are weaker instead of darker. */
export function inOneColour(look: Base): InkedLook {
  const block = [1, 0.7, 0.4].map((strength) => mix(look.page, look.ink, strength)) as Faces;
  return { ...look, onlyOne: true, accent: look.ink, link: look.ink, block, hot: block.map((shade) => [shade, shade]) as BlockLook['hot'] };
}

const sides = ([up, left, right, down]: string[]) => ({ up, left, right, down }) as Colours['sides'];

/** The colours of both words of the name in 3D letters. In one colour, their sides are only weaker. */
export function wordColours(look: InkedLook): [Colours, Colours] {
  if (look.onlyOne) {
    const one: Colours = { front: [look.ink, look.ink], sides: sides([0.65, 0.55, 0.3, 0.45].map((strength) => mix(look.page, look.ink, strength))) };
    return [one, one];
  }
  const [top, left, right] = look.grey;
  return [
    // the sides have the greys of the cube, so own colours change both
    { front: [look.ink, look.ink], sides: sides([top, mix(top, left, 0.5), right, left]) },
    { front: [ORANGE[0], ORANGE[1]], sides: sides([ORANGE[2], '#944a00', '#5c2e00', '#7a3d00']) },
  ];
}

const hill = (a: number, b: number) => Math.round(1.5 * Math.sin(a * 0.55 + 1) + 1.3 * Math.cos(b * 0.47) + 1.1 * Math.sin((a + b) * 0.31 + 0.6));
/** How many blocks the ground is higher here than in its middle. "a" goes to the right and to the viewer, "b" to the left. */
export const height = (a: number, b: number) => hill(a, b) - hill(0, 0);
