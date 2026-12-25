import { existsSync, readFileSync } from 'node:fs';
import { renderToStaticMarkup } from 'react-dom/server';
import { describe, expect, it } from 'vitest';
import { OlderVersions, ReleaseDetails } from './components/DownloadCard';
import { recolour, recolourSvg } from './brandColours';
import { basics, themes } from './colours';
import { contactEmail, released, signing } from './config';
import { parseRelease, parseReleases } from './release';
import earlyReleases from './releases.json';
import { findPage, lastChange, pages, renderPage, sitemap } from './render';

const template = '<html lang="en"><title><!--title--></title><meta content="<!--description-->"><body><!--page--></body>';
const html = (path: string) => renderPage(findPage(path)!, template);

describe('pages', () => {
  it.each(pages.map((page) => page.path))('%s has its text, disclaimer and links in the HTML', (path) => {
    const page = html(path);
    expect(page).not.toContain('<!--');
    expect(page.match(/<h1/g)).toHaveLength(1);
    expect(page).toContain('NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT');
    expect(page).toContain(`href="mailto:${contactEmail}"`);
    for (const [, target] of page.matchAll(/href="(\/[^"]*)"/g)) expect(findPage(target!) ?? existsSync(`public${target}`), target).toBeTruthy();
    for (const [, id] of page.matchAll(/href="#([^"]*)"/g)) expect(page).toContain(`id="${id}"`);
  });

  it('show the disclaimer once', () => {
    for (const { path } of pages)
      expect(html(path).match(/NOT AN OFFICIAL MINECRAFT PRODUCT/g), path).toHaveLength(1);
  });

  it('have unique titles and descriptions', () => {
    expect(new Set(pages.map((page) => page.title)).size).toBe(pages.length);
    expect(new Set(pages.map((page) => page.description)).size).toBe(pages.length);
  });

  it('link to the same page in the other language', () => {
    expect(html('/privacy')).toContain('href="/de/privacy" hrefLang="de"');
    expect(html('/de/privacy')).toContain('href="/privacy" hrefLang="en"');
    expect(html('/de')).toContain('href="/" hrefLang="en"');
    expect(html('/404')).toContain('href="/de" hrefLang="de"');
  });

  it('draw the ground around the logo on the home page only', () => {
    for (const path of ['/', '/de']) expect(html(path).match(/class="(pit|floor|step|hill|peak|left|right)" d="(M-?\d+ -?\d+l1 -?1v\d+l-1 -?1z)+"/g)).toHaveLength(7);
    expect(html('/docs')).not.toContain('block-field');
  });

  it('offer every brand picture in all looks and movements, and show one of them for each choice', () => {
    const versions = [...html('/brand').matchAll(/<figure class="brand-item brand-([\w-]+)">(.*?)<\/figure>/gs)].map(([, item, content]) => ({
      item,
      all: [...content!.matchAll(/data-look="(.*?)" data-colour="(.*?)" data-motion="(.*?)" data-style="(.*?)"/g)].map(([, ...choice]) => choice.map((values) => values!.split(' '))),
    }));
    expect(versions).toHaveLength(13);
    for (const { item, all } of versions)
      for (const look of ['dark', 'light'])
        for (const colour of ['orange', 'plain'])
          for (const motion of ['still', 'float', 'build'])
            for (const style of ['normal', 'blurred', 'nologo', 'minimal']) {
              const choice = [look, colour, motion, style];
              expect(all.filter((version) => choice.every((value, index) => version[index]!.includes(value))), `${item} ${choice.join(' ')}`).toHaveLength(1);
            }
  });

  it('get other colours on the brand page', () => {
    const own = { block: '#2563eb', cubes: '#1f9d45' };
    // orange sides become blue ones, and greys stay as they are
    expect(recolour([0xf5, 0x79, 0], 'dark', { ...own, cubes: '' })).toEqual([0x25, 0x63, 0xeb]);
    expect(recolour([0x4a, 0x4a, 0x4a], 'dark', { ...own, cubes: '' })).toEqual([0x4a, 0x4a, 0x4a]);
    // cubes change, background and text don't
    expect(recolour([0x6a, 0x6a, 0x6a], 'dark', own)).toEqual([0x1f, 0x9d, 0x45]);
    expect(recolour([0xf7, 0xf7, 0xf7], 'light', own)).toEqual([0x1f, 0x9d, 0x45]);
    for (const [grey, look] of [[0x1c, 'dark'], [0xff, 'dark'], [0xe6, 'light'], [0x1c, 'light']] as const) expect(recolour([grey, grey, grey], look, own)).toEqual([grey, grey, grey]);
    // one colour: only what was white or black
    expect(recolour([255, 255, 255], 'dark', { one: '#2563eb' })).toEqual([0x25, 0x63, 0xeb]);
    expect(recolour([0, 0, 0], 'light', { one: '#2563eb' })).toEqual([0x25, 0x63, 0xeb]);
    expect(recolour([0x6a, 0x6a, 0x6a], 'dark', { one: '#2563eb' })).toEqual([0x6a, 0x6a, 0x6a]);
    const svg = readFileSync('public/brand/logo-dark.svg', 'utf8');
    expect(recolourSvg(svg, 'dark', own)).not.toMatch(/#f57900|#6a6a6a/);
  });

  it('say which language they are in', () => {
    expect(html('/support')).toContain('<html lang="en">');
    expect(html('/de/support')).toContain('<html lang="de">');
  });

  it('offer the files of the newest version, and signature instructions after the first real release', () => {
    if (released) expect(signing).not.toBeNull();
    else for (const { files } of parseReleases(earlyReleases).slice(0, 1)) for (const { url, sha256 } of files) {
      expect(html('/download')).toContain(url);
      expect(html('/de/download')).toContain(sha256);
    }
  });

  it('have a picture and text for shared links', () => {
    const index = readFileSync('index.html', 'utf8');
    for (const page of pages) {
      const head = renderPage(page, index).split('</head>')[0]!;
      expect(head).not.toContain('<!--');
      expect(head).toContain(`property="og:title" content="${page.title}"`);
      const picture = head.match(/property="og:image" content="https:\/\/kobyte\.master3307\.org([^"]*)"/)?.[1];
      expect(existsSync(`public${picture}`), picture).toBe(true);
      expect(picture).toMatch(/^\/hotlink-ok\//);
    }
  });

  it('tell search engines about both languages, but not about the error page', () => {
    const index = readFileSync('index.html', 'utf8');
    const map = sitemap();
    for (const page of pages) {
      const head = renderPage(page, index).split('</head>')[0]!;
      const isError = page.basePath === '/404';
      expect(head.includes('content="noindex"')).toBe(isError);
      expect(head.includes(`rel="canonical" href="https://kobyte.master3307.org${page.path}"`)).toBe(!isError);
      expect(map.includes(`<loc>https://kobyte.master3307.org${page.path}</loc>`)).toBe(!isError);
    }
    // Google reports any other tag as an error
    const tags = new Set(sitemap({ '/': '2026-01-02' }).match(/(?<=<)[a-z][\w:]*/g));
    expect([...tags].toSorted()).toEqual(['lastmod', 'loc', 'priority', 'url', 'urlset', 'xhtml:link']);
    expect(map).toContain('"/sitemap.css"');
    expect(existsSync('public/sitemap.css')).toBe(true);
    for (const page of pages) expect(html('/sitemap').includes(`<a href="${page.path}" hrefLang`), page.path).toBe(page.basePath !== '/404');
    const data = renderPage(findPage('/de')!, index).match(/ld\+json">(.*?)<\/script>/)![1]!;
    expect(JSON.parse(data)).toMatchObject({ name: 'Kobyte Launcher', url: 'https://kobyte.master3307.org/de' });
    expect(readFileSync('public/robots.txt', 'utf8')).toContain('Sitemap: https://kobyte.master3307.org/sitemap.xml');
  });

  it('can be installed as an app, in both languages', () => {
    for (const lang of ['en', 'de'] as const) {
      const app = JSON.parse(readFileSync(`public/manifest-${lang}.json`, 'utf8'));
      const home = pages.find((page) => page.lang === lang && page.basePath === '/')!;
      // the launcher is "Kobyte Launcher" and the Android app "Kobyte", and all three can be on one device
      expect(app.name).toBe('Kobyte Web');
      expect(renderPage(home, readFileSync('index.html', 'utf8'))).toContain(`href="/manifest-${lang}.json"`);
      for (const url of [app.start_url, ...app.shortcuts.map((shortcut: { url: string }) => shortcut.url)])
        expect(findPage(url)?.lang, url).toBe(lang);
      for (const { src, sizes } of [...app.icons, ...app.screenshots]) {
        const png = readFileSync(`public${src}`);
        expect(`${png.readUInt32BE(16)}x${png.readUInt32BE(20)}`, src).toBe(sizes);
      }
    }
  });

  it('get a new date in the sitemap only when their text changes', () => {
    const oldPage =
      '<title>T</title><meta name="description" content="D" /><script src="menu.js"></script><main id="x"><p>Old</p></main>';
    const last = { html: oldPage, sitemap: sitemap({ '/de': '2026-01-02', '/de/terms': '2026-01-03' }) };
    expect(lastChange('/de', oldPage.replace('menu.js', 'other.js'), last, '2026-05-05')).toBe('2026-01-02');
    expect(lastChange('/de', oldPage.replace('Old', 'New'), last, '2026-05-05')).toBe('2026-05-05');
    expect(lastChange('/de', oldPage.replace('"D"', '"E"'), last, '2026-05-05')).toBe('2026-05-05');
    expect(lastChange('/support', oldPage, last, '2026-05-05')).toBe('2026-05-05');
  });

  it('only mix colours while the orange block rises, or browsers go through black', () => {
    const css = readFileSync('src/components/BlockShow.css', 'utf8');
    const rise = css.split('@keyframes colour-block {')[1]!.split('@keyframes')[0]!;
    expect(rise).toContain('100% {');
    for (const [, colour] of rise.matchAll(/(?:fill|stroke): (.*);/g)) expect(colour).toMatch(/^color-mix\(/);
  });

  it('switch between light and dark in a way that survives the build', () => {
    expect(readFileSync('public/theme.js', 'utf8')).toContain('dataset.theme');
    for (const theme of ['light', 'dark'])
      expect(readFileSync('src/base.css', 'utf8')).toContain(`:root[data-theme='${theme}'] {\n  color-scheme: ${theme};`);
  });

  it('use files that exist', () => {
    for (const { path } of pages)
      for (const [, src] of html(path).matchAll(/src="([^"]*)"/g)) expect(existsSync(`public${src}`), src).toBe(true);
    expect(existsSync('public/favicon.svg')).toBe(true);
  });
});

describe('latest.json', () => {
  const file = {
    format: 'jar',
    url: '/files/kobyte-1.0.0.jar',
    signatureUrl: '/files/kobyte-1.0.0.jar.sig',
    size: 12_300_000,
    sha256: 'a'.repeat(64),
  };
  const store = { format: 'linux-flathub', url: 'https://flathub.org/apps/org.example.App' };
  const release = { version: '1.0.0', date: '2027-01-31', files: [file], stores: [store] };

  it('is shown with version, date, size and checksum', () => {
    const card = renderToStaticMarkup(<ReleaseDetails lang="en" release={parseRelease(release)} />);
    for (const part of ['1.0.0', '31 January 2027', '12.3 MB', file.sha256, file.url, store.url]) expect(card).toContain(part);

    const german = renderToStaticMarkup(<ReleaseDetails lang="de" release={parseRelease(release)} />);
    for (const part of ['31. Januar 2027', '12,3 MB']) expect(german).toContain(part);
  });

  it('lists older versions with their downloads', () => {
    const older = parseReleases([{ ...release, version: '0.9.0' }]);
    const list = renderToStaticMarkup(<OlderVersions lang="en" versions={older} />);
    for (const part of ['0.9.0', file.url, file.sha256, file.signatureUrl]) expect(list).toContain(part);
    expect(() => parseReleases([release, null])).toThrow();
  });

  it.each([
    ['nothing', null],
    ['no files', { ...release, files: [] }],
    ['an empty file entry', { ...release, files: [null] }],
    ['a script link', { ...release, files: [{ ...file, url: 'javascript:alert(1)' }] }],
    ['a file of another project on GitHub', { ...release, files: [{ ...file, signatureUrl: undefined, url: 'https://github.com/x/y/releases/download/v1/a.jar' }] }],
    ['another website', { ...release, files: [{ ...file, url: '//example.com/x' }] }],
    ['a short checksum', { ...release, files: [{ ...file, sha256: 'abc' }] }],
    ['an unknown format', { ...release, files: [{ ...file, format: 'exe' }] }],
    ['the same format twice', { ...release, files: [file, file] }],
    ['a store page as a file', { ...release, files: [{ ...file, format: 'linux-aur' }] }],
    ['a store on another website', { ...release, stores: [{ ...store, url: 'https://example.com/apps/x' }] }],
    ['a bad date', { ...release, date: '2027-13-40' }],
  ])('is refused with %s', (_, data) => {
    expect(() => parseRelease(data)).toThrow('latest.json is not valid');
  });
});

describe('own colours', () => {
  it.each(themes)('%s has the colours of its launcher theme', (_, file, block, cubes) => {
    const theme = readFileSync(`../src/main/resources/com/atlauncher/themes/${file}.properties`, 'utf8');
    expect(theme).toContain(`Cube.block=${block}\nCube.cubes=${cubes}\n`);
  });

  it('have the same basic ones as the launcher', () => {
    const button = readFileSync('../src/main/java/com/atlauncher/gui/components/ColourButton.java', 'utf8');
    expect([...button.matchAll(/0x([0-9A-F]{6})/g)].map(([, colour]) => `#${colour!.toLowerCase()}`)).toEqual(basics);
  });
});
