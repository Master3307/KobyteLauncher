import type { ReactElement } from 'react';
import { renderToStaticMarkup } from 'react-dom/server';
import { Layout } from './components/Layout';
import { licenceUrl, repoUrl, responsible, siteName, siteUrl } from './config';
import { docs } from './docs';
import { DocsPage } from './docs/DocsPage';
export { docsFiles } from './docs/markdown';
import { Brand } from './pages/Brand';
import { Download } from './pages/Download';
import { Home } from './pages/Home';
import { MyKobyte } from './pages/MyKobyte';
import { NotFound } from './pages/NotFound';
import { Privacy } from './pages/Privacy';
import { PrivacyDe } from './pages/Privacy.de';
import { Sitemap } from './pages/Sitemap';
import { Support } from './pages/Support';
import { SupportDe } from './pages/Support.de';
import { Licence } from './pages/Licence';
import { Terms } from './pages/Terms';
import { type Lang, localPath, texts } from './text';

const SitemapPage = ({ lang }: { lang: Lang }): ReactElement => <Sitemap lang={lang} pages={pages} />;

/** Every page except the documentation. `meta` is its entry in text.ts. */
const contents = [
  { path: '/', meta: 'home', en: Home, de: Home },
  { path: '/download', meta: 'download', en: Download, de: Download },
  { path: '/app', meta: 'manager', en: MyKobyte, de: MyKobyte },
  { path: '/privacy', meta: 'privacy', en: Privacy, de: PrivacyDe },
  { path: '/support', meta: 'support', en: Support, de: SupportDe },
  { path: '/terms', meta: 'terms', en: Terms, de: Terms },
  { path: '/licence', meta: 'licence', en: Licence, de: Licence },
  { path: '/brand', meta: 'brand', en: Brand, de: Brand },
  { path: '/sitemap', meta: 'sitemap', en: SitemapPage, de: SitemapPage },
  { path: '/404', meta: 'notFound', en: NotFound, de: NotFound },
] as const;

/** Every page in both languages. `basePath` is the same in both, `path` has the language in it. */
export const pages = (['en', 'de'] as const).flatMap((lang: Lang) => [
  ...contents.map(({ path, meta, [lang]: Content }) => ({
    lang,
    basePath: path as string,
    path: localPath(lang, path),
    ...texts[lang].meta[meta],
    Content,
    needsScript: path === '/app' || path === '/brand' || path === '/download',
  })),
  ...docs.map((doc) => ({
    lang,
    basePath: doc.path,
    path: localPath(lang, doc.path),
    title: `${doc[lang].title} | Kobyte Launcher ${lang === 'de' ? 'für' : 'for'} Minecraft`,
    description: doc[lang].description,
    Content: () => <DocsPage lang={lang} doc={doc} />,
    needsScript: true,
  })),
]);

type Page = (typeof pages)[number];

/** The page at an address, with or without a slash at the end. */
export const findPage = (path: string) =>
  pages.find((page) => page.path === (path.replace(/\/$/, '') || '/'));

const address = (lang: Lang, path: string) => siteUrl + localPath(lang, path);

/** The same page in both languages, for search engines. */
const languages = (path: string) =>
  [['en', address('en', path)], ['de', address('de', path)], ['x-default', address('en', path)]] as const;

/** Facts about a page that search engines can read. A < is written differently, so that a text can't end the script. */
const jsonLd = (data: object) =>
  `<script type="application/ld+json">${JSON.stringify({ '@context': 'https://schema.org', ...data }).replaceAll('<', '\\u003c')}</script>`;

/** What search engines get to know about a page. */
function searchTags({ lang, basePath, path, description }: Page) {
  if (basePath === '/404') return '<meta name="robots" content="noindex" />';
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
      image: `${siteUrl}/hotlink-ok/social-${lang}.png`,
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
      `<meta name="keywords" content="${texts[lang].keywords}" />`,
      jsonLd(launcher),
      jsonLd({ '@type': 'WebSite', name: siteName, alternateName: 'Kobyte', url: `${siteUrl}/` }),
    );
  }
  if (basePath === '/licence' || docs.some((entry) => entry.path === basePath)) tags.push(`<link rel="alternate" type="text/markdown" href="${siteUrl}${path}.md" />`);
  const doc = docs.find((entry) => entry.path === basePath && entry.path !== '/docs');
  if (doc) {
    const steps = [
      { name: texts[lang].nav.docs, item: address(lang, '/docs') },
      { name: doc[lang].title, item: siteUrl + path },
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
  .filter((page) => page.lang === 'en' && page.basePath !== '/404')
  .flatMap(({ basePath }) => {
    const links = languages(basePath).map(([code, url]) => `<xhtml:link rel="alternate" hreflang="${code}" href="${url}"/>`);
    // sitemap.css makes a column of each language, so always English, then German
    return (['en', 'de'] as const).map((lang) => {
      const day = changes[localPath(lang, basePath)];
      const change = day ? `<lastmod>${day}</lastmod>` : '';
      return `<url><loc>${address(lang, basePath)}</loc>${change}<priority>${priority(basePath)}</priority>${links.join('')}</url>`;
    });
  })
  .join('\n')}
</urlset>
`;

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
    .replace('<html lang="en">', () => `<html lang="${lang}">`)
    .replace('<!--search-->', () => `<link rel="manifest" href="/manifest-${lang}.json" />\n    ${searchTags(page)}`)
    .replaceAll('<!--title-->', () => title)
    .replaceAll('<!--description-->', () => description)
    .replace('<!--url-->', () => siteUrl + path)
    .replace('<!--locale-->', () => (lang === 'de' ? 'de_DE' : 'en_GB'))
    .replace('<!--other-locale-->', () => (lang === 'de' ? 'en_GB' : 'de_DE'))
    // Cloudflare lets other websites show pictures only from a folder with this name.
    .replaceAll('<!--image-->', () => `${siteUrl}/hotlink-ok/social-${lang}.png`)
    .replace('<!--page-->', () => body);
}
