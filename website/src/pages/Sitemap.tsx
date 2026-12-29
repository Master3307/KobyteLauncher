import { type Lang, listed, textsOf } from '../text';

type Entry = { lang: Lang; basePath: string; path: string; title: string };

/** The clickable list for people. Search engines read sitemap.xml, where Google allows no links or scripts. */
export function Sitemap({ lang, pages }: { lang: Lang; pages: Entry[] }) {
  const t = textsOf(lang).sitemap;
  return (
    <div className="wrap article sitemap">
      <h1>{t.title}</h1>
      <p>{t.text}</p>
      <div>
        {listed.map(({ code, name }) => (
          <section key={code} lang={code}>
            <h2>{name}</h2>
            <ul>
              {pages
                .filter((page) => page.lang === code && page.basePath !== '/404')
                .map((page) => (
                  <li key={page.path}>
                    <a href={page.path} hrefLang={code}>
                      {page.title.split(' | ')[0]}
                    </a>
                  </li>
                ))}
            </ul>
          </section>
        ))}
      </div>
    </div>
  );
}
