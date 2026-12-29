import type { ReactElement } from 'react';
import { renderToStaticMarkup } from 'react-dom/server';
import { Layout } from './components/Layout';
import { licenceUrl, repoUrl, responsible, siteName, siteUrl } from './config';
import { docs } from './docs';
import { DocsPage } from './docs/DocsPage';
import { docsFiles } from './docs/markdown';
import manifest from './manifest.json';
import { offlineDocs } from './docs/Offline';
import offlineStyle from './docs/Offline.css?raw';
import sitemapStyle from './sitemap.css?raw';
import { Brand } from './pages/Brand';
import { Download } from './pages/Download';
import { Home } from './pages/Home';
import { MyKobyte } from './pages/MyKobyte';
import { NotFound } from './pages/NotFound';
import { Privacy } from './pages/Privacy';
import { Sitemap } from './pages/Sitemap';
import { Support } from './pages/Support';
import { Licence } from './pages/Licence';
import { Terms } from './pages/Terms';
import { fill, type Lang, listed, localPath, textsOf } from './text';

const SitemapPage = ({ lang }: { lang: Lang }): ReactElement => <Sitemap lang={lang} pages={pages} />;

/** Every page except the documentation. `meta` is its entry in site.json. */
const contents = [
  { path: '/', meta: 'home', Content: Home },
  { path: '/download', meta: 'download', Content: Download },
  { path: '/app', meta: 'manager', Content: MyKobyte },
  { path: '/privacy', meta: 'privacy', Content: Privacy },
  { path: '/support', meta: 'support', Content: Support },
  { path: '/terms', meta: 'terms', Content: Terms },
  { path: '/licence', meta: 'licence', Content: Licence },
  { path: '/brand', meta: 'brand', Content: Brand },
  { path: '/sitemap', meta: 'sitemap', Content: SitemapPage },
  { path: '/404', meta: 'notFound', Content: NotFound },
] as const;

/** Every page in every language. `basePath` is the same in all of them, `path` has the language in it. */
export const pages = LANGUAGES.flatMap(({ code: lang }) => {
  /** Search engines get no error pages, and no languages that are mostly English. */
  const isListed = (path: string) => path !== '/404' && listed.some(({ code }) => code === lang);
  return [
    ...contents.map(({ path, meta, Content }) => ({
      lang,
      basePath: path as string,
      path: localPath(lang, path),
      isListed: isListed(path),
      ...textsOf(lang).meta[meta],
      Content,
      needsScript: path === '/app' || path === '/brand' || path === '/download',
    })),
    ...docs.map((doc) => ({
      lang,
      basePath: doc.path,
      path: localPath(lang, doc.path),
      isListed: isListed(doc.path),
      title: fill(textsOf(lang).docs.pageTitle, { title: doc.in(lang).title }),
      description: doc.in(lang).description,
      Content: () => <DocsPage lang={lang} doc={doc} />,
      needsScript: true,
    })),
  ];
});

type Page = (typeof pages)[number];

/** The page at an address, with or without a slash at the end. */
export const findPage = (path: string) =>
  pages.find((page) => page.path === (path.replace(/\/$/, '') || '/'));

const address = (lang: Lang, path: string) => siteUrl + localPath(lang, path);

/** The same page in the other languages, for search engines. */
const languages = (path: string) => [...listed.map(({ code }) => [code, address(code, path)] as const), ['x-default', address('en', path)] as const];

/** Pictures that show a language exist for these. The others get the English ones. */
const pictureLang = (lang: Lang) => (['en', 'de'].includes(lang) ? lang : 'en');

/** Like de_DE, for programs that show a link with a picture. */
const region = (lang: Lang) => (lang === 'en' ? 'en_GB' : `${lang}_${new Intl.Locale(lang).maximize().region}`);

/** Facts about a page that search engines can read. A < is written differently, so that a text can't end the script. */
const jsonLd = (data: object) =>
  `<script type="application/ld+json">${JSON.stringify({ '@context': 'https://schema.org', ...data }).replaceAll('<', '\\u003c')}</script>`;

/** What search engines get to know about a page. */
function searchTags({ lang, basePath, path, description, isListed }: Page) {
  if (!isListed) return '<meta name="robots" content="noindex" />';
  const tags = [
    '<meta name="robots" content="max-image-preview:large" />',
    `<link rel="canonical" href="${siteUrl}${path}" />`,
    ...languages(basePath).map(([code, url]) => `<link rel="alternate" hreflang="${code}" href="${url}" />`),
  ];
  if (basePath === '/') {
    const launcher = {
      '@type': 'SoftwareApplication',
      name: siteName,
      description,
      url: siteUrl + path,
      image: `${siteUrl}/hotlink-ok/social-${pictureLang(lang)}.png`,
      applicationCategory: 'GameApplication',
      operatingSystem: 'Windows, macOS, Linux',
      isAccessibleForFree: true,
      offers: { '@type': 'Offer', price: 0, priceCurrency: 'EUR' },
      license: licenceUrl,
      author: { '@type': 'Person', name: responsible },
      sameAs: repoUrl,
    };
    // Google and Bing ignore the keywords, smaller search engines may not.
    tags.push(
      `<meta name="keywords" content="${textsOf(lang).keywords}" />`,
      jsonLd(launcher),
      jsonLd({ '@type': 'WebSite', name: siteName, alternateName: 'Kobyte', url: `${siteUrl}/` }),
    );
  }
  if (basePath === '/licence' || docs.some((entry) => entry.path === basePath)) tags.push(`<link rel="alternate" type="text/markdown" href="${siteUrl}${path}.md" />`);
  const doc = docs.find((entry) => entry.path === basePath && entry.path !== '/docs');
  if (doc) {
    const steps = [
      { name: textsOf(lang).nav.docs, item: address(lang, '/docs') },
      { name: doc.in(lang).title, item: siteUrl + path },
    ];
    tags.push(
      jsonLd({
        '@type': 'BreadcrumbList',
        itemListElement: steps.map((step, index) => ({ '@type': 'ListItem', position: index + 1, ...step })),
      }),
    );
  }
  return tags.join('\n    ');
}

/** What a visitor reads on a page: a new menu, script or colour is not a change of the page. */
const readable = (html: string) =>
  [/<title>.*?<\/title>/s, /<meta name="description".*?>/s, /<main.*<\/main>/s]
    .map((part) => html.match(part)?.[0] ?? '')
    .join(' ')
    .replace(/<(?!meta)[^>]*>/g, ' ')
    .replace(/\s+/g, ' ');

/** The day of a page's last change: the one in the last sitemap, as long as its text is the same. */
export function lastChange(path: string, html: string, last: { html: string; sitemap: string }, today: string) {
  const entry = last.sitemap.split('<url>').find((url) => url.includes(`<loc>${siteUrl}${path}</loc>`));
  const day = entry?.match(/<lastmod>(.*?)<\/lastmod>/)?.[1];
  return day && readable(html) === readable(last.html) ? day : today;
}

/** From 0 to 1, compared with our other pages. Google and Bing ignore it, smaller search engines may not. */
function priority(path: string) {
  if (path === '/') return 1;
  if (path === '/download') return 0.9;
  if (path.startsWith('/docs')) return 0.7;
  return ['/privacy', '/terms', '/licence'].includes(path) ? 0.3 : 0.5;
}

/** `changes` has the day of the last change for each path. Google reports every tag it doesn't know, so no others. */
export const sitemap = (changes: Record<string, string> = {}) => `<?xml version="1.0" encoding="UTF-8"?>
<?xml-stylesheet type="text/css" href="/sitemap.css"?>
<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9" xmlns:xhtml="http://www.w3.org/1999/xhtml">
${pages
  .filter((page) => page.lang === 'en' && page.isListed)
  .flatMap(({ basePath }) => {
    const links = languages(basePath).map(([code, url]) => `<xhtml:link rel="alternate" hreflang="${code}" href="${url}"/>`);
    // sitemap.css makes a column of each language, so always in the same order
    return listed.map(({ code: lang }) => {
      const day = changes[localPath(lang, basePath)];
      const change = day ? `<lastmod>${day}</lastmod>` : '';
      return `<url><loc>${address(lang, basePath)}</loc>${change}<priority>${priority(basePath)}</priority>${links.join('')}</url>`;
    });
  })
  .join('\n')}
</urlset>
`;

/** What the website says about itself when somebody installs it as an app. */
function manifestOf(lang: Lang) {
  const { app, nav } = textsOf(lang);
  const names: Record<string, string> = { '/app': nav.manager, '/download': nav.download, '/docs': nav.docs };
  return {
    ...manifest,
    description: app.description,
    lang,
    start_url: localPath(lang, '/'),
    keywords: [...manifest.keywords, ...app.keywords.split(', ')],
    screenshots: manifest.screenshots.map((picture) => ({ ...picture, src: picture.src.replace('-en.', `-${pictureLang(lang)}.`), label: app.homePage })),
    shortcuts: manifest.shortcuts.map((shortcut) => ({ ...shortcut, name: names[shortcut.url]!, url: localPath(lang, shortcut.url) })),
  };
}

/** Every other file made from the texts, by its address. prerender.js saves them, and `pnpm dev` serves them. */
export const files = (): Record<string, string> => ({
  ...docsFiles(),
  ...Object.fromEntries(LANGUAGES.map(({ code }) => [`/manifest-${code}.json`, JSON.stringify(manifestOf(code))])),
  '/sitemap.css': `${sitemapStyle}
urlset {
  --languages: ${listed.length};
}
${listed.map(({ name }, index) => `url:nth-of-type(${index + 1})::before {\n  content: '${name}';\n}${index ? `\nurl:nth-of-type(${index + 1}) {\n  border-block-start: 4px solid #767676;\n}` : ''}\nurl:nth-of-type(${listed.length}n + ${index + 1}) {\n  --place: ${index + 1};\n}`).join('\n')}
`,
});

/** All guides for the folder of the launcher, by the name of their file. `css` are the styles of the website. */
export const offline = ({ css, ...parts }: Parameters<typeof offlineDocs>[0]) => offlineDocs({ ...parts, css: css + offlineStyle });

/** The whole HTML of a page. `template` is index.html, whose <!--marks--> are filled in here. */
export function renderPage(page: Page, template: string) {
  const { lang, basePath, path, title, description, Content } = page;
  const body = renderToStaticMarkup(
    <Layout lang={lang} path={basePath}>
      <Content lang={lang} />
    </Layout>,
  );
  // Replacer functions, so a "$" in the text is not read as a replacement pattern.
  return template
    // theme.js has to know which part of an address is a language
    .replace('<html lang="en">', () => `<html lang="${lang}" data-languages="${LANGUAGES.map(({ code }) => code).join(' ')}">`)
    .replace('<!--search-->', () => `<link rel="manifest" href="/manifest-${lang}.json" />\n    ${searchTags(page)}`)
    .replaceAll('<!--title-->', () => title)
    .replaceAll('<!--description-->', () => description)
    .replace('<!--url-->', () => siteUrl + path)
    .replace('<!--locale-->', () => region(lang))
    .replace(/ *<meta property="og:locale:alternate".*\n/, (tag) =>
      listed
        .filter(({ code }) => code !== lang)
        .map(({ code }) => tag.replace('<!--other-locale-->', region(code)))
        .join(''),
    )
    // Cloudflare lets other websites show pictures only from a folder with this name.
    .replaceAll('<!--image-->', () => `${siteUrl}/hotlink-ok/social-${pictureLang(lang)}.png`)
    .replace('<!--page-->', () => body);
}
