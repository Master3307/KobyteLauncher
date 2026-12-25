import { released } from '../config';
import { type Lang, localPath, texts } from '../text';
import { docs } from '.';
import type { Doc } from './types';

const groups = ['start', 'guides'] as const;

/** One page of the documentation, or the overview with a list of them all. */
export function DocsPage({ lang, doc }: { lang: Lang; doc: Doc }) {
  const t = texts[lang].docs;
  const { title, description, sections } = doc[lang];
  return (
    <div className="wrap docs">
      <article className="article">
        <h1>{title}</h1>
        <p>{description}</p>
        {!released && <p className="docs-note">{t.unreleased}</p>}
        {doc.group === 'overview' &&
          groups.map((group) => (
            <section key={group}>
              <h2>{t.groups[group]}</h2>
              <dl className="rows">
                {docs
                  .filter((entry) => entry.group === group)
                  .map((entry) => (
                    <div key={entry.path}>
                      <dt>
                        <a href={localPath(lang, entry.path)}>{entry[lang].title}</a>
                      </dt>
                      <dd>{entry[lang].description}</dd>
                    </div>
                  ))}
              </dl>
            </section>
          ))}
        {sections.length > 2 && (
          <nav aria-label={t.onThisPage} className="docs-contents">
            <p>{t.onThisPage}</p>
            <ul>
              {sections.map((section) => (
                <li key={section.id}>
                  <a href={`#${section.id}`}>{section.title}</a>
                </li>
              ))}
            </ul>
          </nav>
        )}
        {sections.map((section) => (
          <section key={section.id}>
            <h2 id={section.id}>{section.title}</h2>
            {section.body}
          </section>
        ))}
      </article>
      {doc.group !== 'overview' && (
        <nav aria-label={t.label} className="docs-nav">
          {groups.map((group) => (
            <section key={group}>
              <h2>{t.groups[group]}</h2>
              <ul>
                {docs
                  .filter((entry) => entry.group === group)
                  .map((entry) => (
                    <li key={entry.path}>
                      <a href={localPath(lang, entry.path)} aria-current={entry === doc ? 'page' : undefined}>
                        {entry[lang].title}
                      </a>
                    </li>
                  ))}
              </ul>
            </section>
          ))}
        </nav>
      )}
    </div>
  );
}
