import type { ReactNode } from 'react';

/** A page in one language. */
type Text = {
  title: string;
  /** Also the first paragraph of the page. */
  description: string;
  sections: { id: string; title: string; body: ReactNode }[];
};

/**
 * A page of the documentation. `group` is its place in the sidebar. The ids of sections are the same in both languages.
 */
export type Doc = { path: string; group: 'overview' | 'start' | 'guides'; en: Text; de: Text };
