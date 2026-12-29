import { gettingStarted } from './gettingStarted';
import { guides } from './guides';
import { type Doc, guide } from './types';

/** In the order of the sidebar. A new page only has to be added to one of the two lists, and its texts to docs.json. */
export const docs: Doc[] = [guide('/docs', 'overview', {}), ...gettingStarted, ...guides];
