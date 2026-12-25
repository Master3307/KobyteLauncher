import { renderToStaticMarkup } from 'react-dom/server';
import { Layout } from './components/Layout';
import { released, siteUrl } from './config';
import { docs } from './docs';
import { DocsPage } from './docs/DocsPage';
import { Brand } from './pages/Brand';
import { Download } from './pages/Download';
import { Home } from './pages/Home';
import { MyKobyte } from './pages/MyKobyte';
import { NotFound } from './pages/NotFound';
import { Privacy } from './pages/Privacy';
import { PrivacyDe } from './pages/Privacy.de';
import { Support } from './pages/Support';
import { SupportDe } from './pages/Support.de';
import { Terms } from './pages/Terms';
import { type Lang, localPath, texts } from './text';

const contents = [
  { path: '/', meta: 'home', en: Home, de: Home },
  { path: '/download', meta: 'download', en: Download, de: Download },
  { path: '/app', meta: 'manager', en: MyKobyte, de: MyKobyte },
  { path: '/privacy', meta: 'privacy', en: Privacy, de: PrivacyDe },
  { path: '/support', meta: 'support', en: Support, de: SupportDe },
  { path: '/terms', meta: 'terms', en: Terms, de: Terms },
  { path: '/brand', meta: 'brand', en: Brand, de: Brand },
  { path: '/404', meta: 'notFound', en: NotFound, de: NotFound },
] as const;

export const pages = (['en', 'de'] as const).flatMap((lang: Lang) => [
  ...contents.map(({ path, meta, [lang]: Content }) => ({
    lang,
    basePath: path as string,
    path: localPath(lang, path),
    ...texts[lang].meta[meta],
    Content,
    needsScript: path === '/app' || path === '/brand' || (released && path === '/download'),
  })),
  ...docs.map((doc) => ({
    lang,
    basePath: doc.path,
    path: localPath(lang, doc.path),
    title: `${doc[lang].title} | Kobyte Launcher`,
    description: doc[lang].description,
    Content: () => <DocsPage lang={lang} doc={doc} />,
    needsScript: false,
  })),
]);

type Page = (typeof pages)[number];

export const findPage = (path: string) =>
  pages.find((page) => page.path === (path.replace(/\/$/, '') || '/'));

export function renderPage({ lang, basePath, path, title, description, Content }: Page, template: string) {
  const body = renderToStaticMarkup(
    <Layout lang={lang} path={basePath}>
      <Content lang={lang} />
    </Layout>,
  );
  // Replacer functions, so a "$" in the text is not read as a replacement pattern.
  return template
    .replace('<html lang="en">', () => `<html lang="${lang}">`)
    .replaceAll('<!--title-->', () => title)
    .replaceAll('<!--description-->', () => description)
    .replace('<!--url-->', () => siteUrl + path)
    .replace('<!--locale-->', () => (lang === 'de' ? 'de_DE' : 'en_GB'))
    .replace('<!--other-locale-->', () => (lang === 'de' ? 'en_GB' : 'de_DE'))
    // Cloudflare lets other websites show pictures only from a folder with this name.
    .replaceAll('<!--image-->', () => `${siteUrl}/hotlink-ok/social-${lang}.png`)
    .replace('<!--page-->', () => body);
}
