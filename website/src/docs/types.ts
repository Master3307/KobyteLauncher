import type { ReactNode } from 'react';
import { longTexts, translator } from '../longTexts';
import type { Lang } from '../text';

/** A page in one language. `description` is also its first paragraph. */
type Text = { title: string; description: string; sections: { id: string; title: string; body: ReactNode }[] };

/** Gives a section its texts by their key in src/locales/en/docs.json. */
type Translate = ReturnType<typeof translator<Record<string, string>>>;

/** A page of the documentation. `group` is its place in the sidebar. */
export type Doc = { path: string; group: 'overview' | 'start' | 'guides'; in: (lang: Lang) => Text };

/**
 * A page of the documentation. The code has its order, links and pictures, and docs.json the texts, under the end of
 * `path` and the id of each section.
 */
export function guide(path: string, group: Doc['group'], sections: Record<string, (t: Translate) => ReactNode>): Doc {
  const made = new Map<Lang, Text>();
  const make = (lang: Lang): Text => {
    const { title, description, ...parts } = (longTexts(lang).docs as unknown as Record<string, { title: string; description: string } & Record<string, Record<string, string>>>)[path === '/docs' ? 'overview' : path.split('/').at(-1)!]!;
    return {
      title,
      description,
      sections: Object.entries(sections).map(([id, body]) => ({ id, title: parts[id]!.title!, body: body(translator(lang, parts[id]!)) })),
    };
  };
  return {
    path,
    group,
    in: (lang) => {
      if (!made.has(lang)) made.set(lang, make(lang));
      return made.get(lang)!;
    },
  };
}
