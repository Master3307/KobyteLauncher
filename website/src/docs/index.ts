import { gettingStarted } from './gettingStarted';
import { guides } from './guides';
import type { Doc } from './types';

const overview: Doc = {
  path: '/docs',
  group: 'overview',
  en: {
    title: 'Documentation',
    description: 'Step by step guides for Kobyte Launcher, from installing it to running your own server.',
    sections: [],
  },
  de: {
    title: 'Anleitung',
    description: 'Schritt für Schritt durch Kobyte Launcher, von der Installation bis zum eigenen Server.',
    sections: [],
  },
};

/** In the order of the sidebar. A new page only has to be added to one of the two lists. */
export const docs: Doc[] = [overview, ...gettingStarted, ...guides];
