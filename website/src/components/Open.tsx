import type { ReactNode } from 'react';
import { type Lang, textsOf } from '../text';

/** Marks a fact that is not decided yet. `pnpm check:live` fails while any are left. */
export function Open({ lang, children }: { lang: Lang; children: ReactNode }) {
  return (
    <p className="open" data-open>
      <strong>{textsOf(lang).open}</strong> {children}
    </p>
  );
}
