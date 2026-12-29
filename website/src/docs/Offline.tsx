import { renderToStaticMarkup } from 'react-dom/server';
import { Disclaimer } from '../components/Disclaimer';
import { released, siteUrl } from '../config';
import { rich } from '../longTexts';
import { type Lang, listed, localPath, textsOf } from '../text';
import { docs } from '.';

const groups = ['start', 'guides'] as const;
const guides = docs.filter(({ group }) => group !== 'overview');
const idOf = (path: string) => path.slice('/docs/'.length);
const fileOf = (lang: Lang) => (lang === 'en' ? 'index.html' : `${lang}.html`);

/** All guides on one page, for the folder of the launcher. The names of the classes are the ones of DocsPage.tsx. */
function OfflinePage({ lang, version, logos }: { lang: Lang; version: string; logos: { dark: string; light: string } }) {
  const t = textsOf(lang).docs;
  const menu = groups.map((group) => (
    <section key={group}>
      <h2>{t.groups[group]}</h2>
      <ul>
        {guides
          .filter((guide) => guide.group === group)
          .map((guide) => (
            <li key={guide.path}>
              <a href={guide.path}>{guide.in(lang).title}</a>
            </li>
          ))}
      </ul>
    </section>
  ));
  return (
    <>
      <div className="docs offline" id="top">
        <div className="docs-side">
          <img className="on-dark" src={logos.dark} alt="Kobyte Launcher" width="200" />
          <img className="on-light" src={logos.light} alt="Kobyte Launcher" width="200" />
          <p>
            {listed.map(({ code, name }) => (
              <a key={code} href={fileOf(code)} lang={code} aria-current={code === lang ? 'page' : undefined}>
                {name}
              </a>
            ))}
          </p>
          <nav aria-label={t.label} className="docs-nav">
            {menu}
          </nav>
        </div>
        <main className="article">
          <h1>{docs[0]!.in(lang).title}</h1>
          <p className="docs-intro">{rich(lang, t.offline.text, { version, online: '/docs' })}</p>
          {!released && (
            <p className="docs-note">
              {t.unreleased} <a href={localPath(lang, '/download')}>{t.toDownload}</a>
            </p>
          )}
          {guides.map((guide) => {
            const { title, description, sections } = guide.in(lang);
            const id = idOf(guide.path);
            return (
              <article key={id}>
                <h2 id={id}>
                  <a href={`#${id}`}>{title}</a>
                </h2>
                <p>{description}</p>
                {sections.map((section) => (
                  <section key={section.id}>
                    <h3 id={`${id}-${section.id}`}>{section.title}</h3>
                    {section.body}
                  </section>
                ))}
              </article>
            );
          })}
          <p>
            <a href="#top">{t.offline.top}</a>
          </p>
          <Disclaimer lang={lang} />
        </main>
      </div>
    </>
  );
}

/** Guides are on this page, their pictures in the folder beside it, and everything else is only on the website. */
const relink = (html: string, lang: Lang) =>
  html.replace(/(href|src)="(\/[^"]*)"/g, (_, attribute: string, address: string) => {
    const [path, id] = (lang !== 'en' && address.startsWith(`/${lang}/`) ? address.slice(lang.length + 1) : address).split('#');
    if (path!.startsWith('/docs/pictures/')) return `${attribute}="${path!.slice('/docs/'.length)}"`;
    if (guides.some((guide) => guide.path === path)) return `${attribute}="#${idOf(path!)}${id ? `-${id}` : ''}"`;
    return `${attribute}="${siteUrl}${address}"`;
  });

/** The offline guides by the name of their file, one for each language that is translated far enough. */
export const offlineDocs = (parts: { css: string; version: string; logos: { dark: string; light: string } }) =>
  Object.fromEntries(
    listed.map(({ code: lang }) => [
      fileOf(lang),
      `<!doctype html>
<html lang="${lang}">
  <head>
    <meta charset="utf-8" />
    <meta name="viewport" content="width=device-width, initial-scale=1" />
    <meta name="color-scheme" content="light dark" />
    <title>${docs[0]!.in(lang).title} | Kobyte Launcher</title>
    <style>${parts.css}</style>
  </head>
  <body>${relink(renderToStaticMarkup(<OfflinePage lang={lang} {...parts} />), lang)}</body>
</html>
`,
    ]),
  );
