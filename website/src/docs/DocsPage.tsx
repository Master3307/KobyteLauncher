import { Dropdown } from '../components/Dropdown';
import { released, repoUrl, siteUrl } from '../config';
import { type Lang, localPath, texts } from '../text';
import { docs } from '.';
import type { Doc } from './types';

const groups = ['start', 'guides'] as const;

/** One page of the documentation, or the overview with all of them. client.ts adds the search and the copying. */
export function DocsPage({ lang, doc }: { lang: Lang; doc: Doc }) {
  const t = texts[lang].docs;
  const { title, description, sections } = doc[lang];
  const isOverview = doc.group === 'overview';
  const address = localPath(lang, doc.path);
  const question = encodeURIComponent(t.ai.question.replace('{0}', `${siteUrl}${isOverview ? '/llms.txt' : `${address}.md`}`));
  const pages = docs.filter((entry) => entry.group !== 'overview');
  const place = pages.indexOf(doc);

  const menu = groups.map((group) => (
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
  ));
  const contents = sections.length > 1 && (
    <ul>
      {sections.map((section) => (
        <li key={section.id}>
          <a href={`#${section.id}`}>{section.title}</a>
        </li>
      ))}
    </ul>
  );

  return (
    <div className="docs" id="docs">
      <div className="docs-side">
        <button type="button" className="docs-search-button">
          {t.search.label}
          <kbd>{t.search.keys}</kbd>
        </button>
        <nav aria-label={t.label} className="docs-nav docs-wide">
          {menu}
        </nav>
        {/* the same for small screens. Only one of the two is ever shown. */}
        <details className="docs-nav docs-small">
          <summary>{t.label}</summary>
          <nav aria-label={t.label}>{menu}</nav>
        </details>
      </div>

      <article className="article">
        <div className="docs-head">
          <p className="docs-place">
            {isOverview ? 'Kobyte Launcher' : <a href={localPath(lang, '/docs')}>{texts[lang].nav.docs}</a>}
            {doc.group !== 'overview' && <span>{t.groups[doc.group]}</span>}
          </p>
          <div className="docs-ai">
            <button type="button" className="docs-copy-page" data-file={`${address}.md`} data-done={t.copied}>
              {t.ai.copy}
            </button>
            <Dropdown
              label={t.ai.label}
              icon={t.ai.label}
              options={[
                { value: 'markdown', label: t.ai.view, href: `${address}.md` },
                { value: 'claude', label: t.ai.claude, href: `https://claude.ai/new?q=${question}` },
                { value: 'chatgpt', label: t.ai.chatgpt, href: `https://chatgpt.com/?q=${question}` },
                { value: 'all', label: t.ai.all, href: '/llms-full.txt' },
              ]}
            />
          </div>
        </div>
        <h1>{title}</h1>
        <p className="docs-intro">{description}</p>
        {!released && (
          <p className="docs-note">
            {t.unreleased} <a href={localPath(lang, '/download')}>{t.toDownload}</a>
          </p>
        )}
        {contents && (
          <details className="docs-contents docs-small">
            <summary>{t.onThisPage}</summary>
            <nav aria-label={t.onThisPage}>{contents}</nav>
          </details>
        )}
        {isOverview &&
          groups.map((group) => (
            <section key={group}>
              <h2>{t.groups[group]}</h2>
              <ul className="docs-cards">
                {docs
                  .filter((entry) => entry.group === group)
                  .map((entry) => (
                    <li key={entry.path}>
                      <a href={localPath(lang, entry.path)}>
                        <strong>{entry[lang].title}</strong>
                        <span>{entry[lang].description}</span>
                      </a>
                    </li>
                  ))}
              </ul>
            </section>
          ))}
        {sections.map((section) => (
          <section key={section.id}>
            <h2 id={section.id}>
              <a href={`#${section.id}`}>{section.title}</a>
            </h2>
            {section.body}
          </section>
        ))}
        {!isOverview && (
          <>
            <p className="docs-edit">
              <a href={`${repoUrl}/blob/master/website/src/docs/${doc.group === 'start' ? 'gettingStarted' : 'guides'}.tsx`}>{t.edit}</a>
            </p>
            <nav aria-label={`${t.previous}, ${t.next}`} className="docs-turn">
              {([['previous', pages[place - 1]], ['next', pages[place + 1]]] as const).map(
                ([way, entry]) =>
                  entry && (
                    <a key={way} className={way} rel={way === 'next' ? 'next' : 'prev'} href={localPath(lang, entry.path)}>
                      <span>{t[way]}</span>
                      {entry[lang].title}
                    </a>
                  ),
              )}
            </nav>
          </>
        )}
      </article>

      {contents && (
        <nav aria-label={t.onThisPage} className="docs-contents docs-beside">
          <p>{t.onThisPage}</p>
          {contents}
        </nav>
      )}

      <dialog className="docs-search" aria-label={t.search.label} data-list={localPath(lang, '/docs/search.json')} data-copy={t.copy} data-copied={t.copied}>
        <input type="search" placeholder={t.search.placeholder} aria-label={t.search.label} autoComplete="off" spellCheck={false} role="combobox" aria-expanded="false" aria-controls="docs-found" />
        {/* <datalist> can't show texts of several lines */}
        {/* oxlint-disable-next-line jsx-a11y/prefer-tag-over-role */}
        <div id="docs-found" role="listbox" aria-label={t.search.label} />
        <output data-empty={t.search.empty} data-failed={t.search.failed} />
      </dialog>
    </div>
  );
}
