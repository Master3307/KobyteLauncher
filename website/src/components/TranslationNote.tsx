import type { CSSProperties } from 'react';
import { translateUrl } from '../config';
import { fill, type Lang, textsOf } from '../text';

/**
 * Says how far a language is translated, on top of every page and in the Android app, until everything is. Hidden, only a
 * small link stays in its place. public/note.js does and remembers it.
 */
export function TranslationNote({ lang }: { lang: Lang }) {
  const percent = LANGUAGES.find(({ code }) => code === lang)?.percent ?? 100;
  if (percent === 100) return null;
  const { title, text, progress, help, hide, show } = textsOf(lang).translation;
  const label = fill(progress, { percent });
  return (
    <aside className="translation-note">
      <div className="wrap">
        <p>
          <strong>{title}</strong> {text}
        </p>
        <p className="translated">
          <progress max={100} value={percent} aria-label={label} style={{ '--percent': `${percent}%` } as CSSProperties} />
          <span>{label}</span>
          <a href={translateUrl}>{help}</a>
        </p>
        <button type="button" className="hide" aria-label={hide} title={hide} />
        <button type="button" className="show">
          {show}
        </button>
      </div>
    </aside>
  );
}
