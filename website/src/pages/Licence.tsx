import { Fragment, type ReactNode } from 'react';
import licence from '../../../LICENSE?raw';
import header from '../../../LICENSEHEADER?raw';
import { licenceUrl, upstreamUrl } from '../config';
import { longTexts, translator } from '../longTexts';
import type { Lang } from '../text';

/** Addresses in the text are in pointed brackets, here they become links. */
const withLinks = (text: string): ReactNode[] =>
  text.split(/<(https?:[^>]+)>/).map((part, index) =>
    index % 2 ? (
      <a key={index} href={part.replace('http:', 'https:')}>
        {part}
      </a>
    ) : (
      part
    ),
  );

const END = 'END OF TERMS AND CONDITIONS';
/**
 * The terms in the words of their authors, from the file itself. Only line breaks, lists and links are ours. What follows
 * them there explains to other authors how to use the licence, with gaps to fill in: `notice` is that, filled in.
 */
const terms = `${licence.split(END)[0]}${END}`
  .split(/\n\s*\n/)
  .filter((block) => block.trim())
  .map((block) => {
    const text = block.trim().replace(/\s*\n\s*/g, ' ');
    if (/^\d+\. [A-Z][^.]*\.$/.test(text) || (/^ {6,}[A-Z]/.test(block) && text.length < 70)) return { kind: 'title', text } as const;
    return { kind: /^ {4}[a-z\d]\) /.test(block) ? 'point' : 'text', text } as const;
  });

/** The notices at the top of our files and of ATLauncher's. A test compares them with the code. */
const from = `ATLauncher - ${upstreamUrl}\nCopyright (C) 2013-2022 ATLauncher`;
const [ours, ...notice] = header.replace('$year', '2026').trim().split(/\n\n/);

/** What the licence of the launcher allows in plain words, our notice and all of its terms. The summary is in src/locales, in legal.json. */
export function Licence({ lang }: { lang: Lang }) {
  const texts = longTexts(lang).legal.licence;
  const t = translator(lang, texts);
  return (
    <div className="wrap article">
      <h1>{t('title')}</h1>
      <p>{t('intro')}</p>
      {Object.entries(texts.parts).map(([id, { title, ...points }]) => (
        <section key={id}>
          <h2>{title}</h2>
          <ul>
            {Object.entries(points).map(([key, point]) => (
              <li key={key}>{point}</li>
            ))}
          </ul>
        </section>
      ))}
      <h2>{t('notice')}</h2>
      <div lang="en" className="licence-notice">
        {[ours!, from].map((lines) => (
          <p key={lines}>
            {lines.split('\n').map((line, index) => (
              <Fragment key={line}>
                {index > 0 && <br />}
                {line}
              </Fragment>
            ))}
          </p>
        ))}
        {notice.map((block) => (
          <p key={block}>{withLinks(block.replaceAll('\n', ' '))}</p>
        ))}
      </div>
      <h2 id="text">{t('full')}</h2>
      <p>{t('source', { licence: licenceUrl })}</p>
      <div lang="en" className="licence">
        {terms.map(({ kind, text }, index) => {
          if (kind === 'title') return <h3 key={text}>{text}</h3>;
          if (kind === 'text') return <p key={text}>{withLinks(text)}</p>;
          if (terms[index - 1]?.kind === 'point') return null; // is in the list already
          const rest = terms.slice(index);
          const end = rest.findIndex((next) => next.kind !== 'point');
          return (
            <ul key={text}>
              {rest.slice(0, end).map((point) => (
                <li key={point.text}>{withLinks(point.text)}</li>
              ))}
            </ul>
          );
        })}
      </div>
    </div>
  );
}
