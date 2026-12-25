import type { ReactNode } from 'react';

type Text = {
  title: string;
  /** Also the first paragraph of the page. */
  description: string;
  sections: { id: string; title: string; body: ReactNode }[];
};

export type Doc = { path: string; group: 'overview' | 'start' | 'guides'; en: Text; de: Text };
