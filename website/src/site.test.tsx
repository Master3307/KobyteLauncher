import { existsSync, readdirSync, readFileSync } from 'node:fs';
import { renderToStaticMarkup } from 'react-dom/server';
import { describe, expect, it } from 'vitest';
import { OlderVersions, ReleaseDetails } from './components/DownloadCard';
import { recolour, recolourSvg } from './brandColours';
import { basics, themes } from './colours';
import { contactEmail, released, signing } from './config';
import { parseRelease, parseReleases } from './release';
import { docs } from './docs';
import { search } from './docs/search';
import pictures from './docs/pictures.json';
import earlyReleases from './releases.json';
import scenes from './brand3d/scenes.json';
import { countTranslated, getLanguages, readTexts } from './languages';
import { files as getFiles, findPage, lastChange, pages, renderPage, sitemap } from './render';
import { listed } from './text';

const template = '<html lang="en"><title><!--title--></title><meta content="<!--description-->"><body><!--page--></body>';
const guideFiles = getFiles();
const html = (path: string) => renderPage(findPage(path)!, template);

/** Without line breaks and indents. */
const words = (from: string) => from.replace(/\s+/g, ' ').trim();

describe('pages', () => {
  it.each(pages.map((page) => page.path))('%s has its text, disclaimer and links in the HTML', (path) => {
    const page = html(path);
    expect(page).not.toContain('<!--');
    expect(page.match(/<h1/g)).toHaveLength(1);
    expect(page).toContain('NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT');
    expect(page).toContain(`href="mailto:${contactEmail}"`);
    for (const [, target] of page.matchAll(/href="(\/[^"]*)"/g)) expect(findPage(target!) ?? guideFiles[target!] ?? existsSync(`public${target}`), target).toBeTruthy();
    for (const [, id] of page.matchAll(/href="#([^"]*)"/g)) expect(page).toContain(`id="${id}"`);
  });

  it('show the disclaimer once', () => {
    for (const { path } of pages)
      expect(html(path).match(/NOT AN OFFICIAL MINECRAFT PRODUCT/g), path).toHaveLength(1);
  });

  it('have unique titles and descriptions', () => {
    // error pages and languages that are mostly English are not listed
    const found = pages.filter(({ isListed }) => isListed);
    // the home page is only the name, in every language
    expect(new Set(found.map((page) => `${page.lang} ${page.title}`)).size).toBe(found.length);
    expect(new Set(found.map((page) => page.description)).size).toBe(found.length);
  });

  it('link to the same page in the other language', () => {
    expect(html('/privacy')).toContain('href="/de/privacy" hrefLang="de"');
    expect(html('/de/privacy')).toContain('href="/privacy" hrefLang="en"');
    expect(html('/de')).toContain('href="/" hrefLang="en"');
    expect(html('/404')).toContain('href="/de" hrefLang="de"');
  });

  it('draw the ground around the logo on the home page only', () => {
    // seven kinds of faces, each drawn twice
    for (const path of ['/', '/de']) expect(html(path).match(/class="(pit|floor|step|hill|peak|left|right)" d="(M-?\d+ -?\d+(l-?\d+ -?\d+)+z)+"/g)).toHaveLength(14);
    expect(html('/docs')).not.toContain('block-field');
  });

  it('offer every brand picture in all looks and movements, and show one of them for each choice', () => {
    const versions = [...html('/brand').matchAll(/<figure class="brand-item brand-([\w-]+)">(.*?)<\/figure>/gs)].map(([, item, content]) => ({
      item,
      all: [...content!.matchAll(/data-look="(.*?)" data-colour="(.*?)" data-motion="(.*?)" data-style="(.*?)" data-letters="(.*?)"/g)].map(([, ...choice]) => choice.map((values) => values!.split(' '))),
    }));
    expect(versions).toHaveLength(16);
    for (const { item, all } of versions)
      for (const look of ['dark', 'light'])
        for (const colour of ['orange', 'plain'])
          for (const motion of ['still', 'float', 'build'])
            for (const style of ['normal', 'blurred', 'nologo', 'minimal'])
              for (const letters of ['normal', '3d']) {
                const choice = [look, colour, motion, style, letters];
                expect(all.filter((version) => choice.every((value, index) => version[index]!.includes(value))), `${item} ${choice.join(' ')}`).toHaveLength(1);
              }
  });

  it('offer the font in all formats', () => {
    const files = [...html('/brand').matchAll(/href="(\/fonts\/[^"]+)"/g)].map(([, file]) => readFileSync(`public${file}`).toString('latin1', 0, 4));
    expect(files).toEqual(['\0\x01\0\0', 'OTTO', 'wOF2', 'wOFF']);
  });

  it('have a 3D scene for every brand picture', () => {
    const items = [...html('/brand').matchAll(/class="model" data-item="([^"]+)"/g)].map(([, item]) => item!);
    expect(items).toHaveLength(16);
    for (const item of items) expect(scenes.some((scene) => scene.item === item && scene.style === 'normal'), item).toBe(true);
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
    expect(html('/support')).toContain('<html lang="en" data-languages="en ');
    expect(html('/de/support')).toContain('<html lang="de" ');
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

  it('tell search engines about all languages that are translated far enough, but not about error pages', () => {
    const index = readFileSync('index.html', 'utf8');
    const map = sitemap();
    for (const page of pages) {
      const head = renderPage(page, index).split('</head>')[0]!;
      const isHidden = !page.isListed;
      expect(isHidden).toBe(page.basePath === '/404' || !listed.some(({ code }) => code === page.lang));
      expect(head.includes('content="noindex"')).toBe(isHidden);
      expect(head.includes(`rel="canonical" href="https://kobyte.master3307.org${page.path}"`)).toBe(!isHidden);
      expect(map.includes(`<loc>https://kobyte.master3307.org${page.path}</loc>`)).toBe(!isHidden);
    }
    // Google reports any other tag as an error
    const tags = new Set(sitemap({ '/': '2026-01-02' }).match(/(?<=<)[a-z][\w:]*/g));
    expect([...tags].toSorted()).toEqual(['lastmod', 'loc', 'priority', 'url', 'urlset', 'xhtml:link']);
    expect(map).toContain('"/sitemap.css"');
    expect(guideFiles['/sitemap.css']).toContain(`--languages: ${listed.length};`);
    // the menu has a link to this page in every language
    for (const page of pages.filter(({ isListed, basePath }) => isListed || basePath !== '/sitemap')) expect(html('/sitemap').includes(`<a href="${page.path}" hrefLang`), page.path).toBe(page.isListed);
    const data = renderPage(findPage('/de')!, index).match(/ld\+json">(.*?)<\/script>/)![1]!;
    expect(JSON.parse(data)).toMatchObject({ name: 'Kobyte Launcher', url: 'https://kobyte.master3307.org/de' });
    expect(readFileSync('public/robots.txt', 'utf8')).toContain('Sitemap: https://kobyte.master3307.org/sitemap.xml');
  });

  it('can be installed as an app, in every language', () => {
    for (const { code: lang } of LANGUAGES) {
      const app = JSON.parse(guideFiles[`/manifest-${lang}.json`]!);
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

  it('show the terms of the licence word for word, and our own notice', () => {
    const end = 'END OF TERMS AND CONDITIONS';
    const terms = readFileSync('../LICENSE', 'utf8').split(end)[0]!.replace(/<(http[^>]+)>/g, '$1');
    const page = html('/licence');
    const text = (part: string) => words(part.replace(/<\/(p|li|h3)>/g, ' ').replace(/<[^>]*>/g, '').replaceAll('&lt;', '<').replaceAll('&gt;', '>').replaceAll('&quot;', '"').replaceAll('&#x27;', "'").replaceAll('&amp;', '&'));
    expect(text(page.split('class="licence">')[1]!.split(end)[0]!)).toBe(words(terms));
    for (const file of ['App', 'packs/KobytePacks']) {
      const [name, copyright] = readFileSync(`../src/main/java/com/atlauncher/${file}.java`, 'utf8').split('\n').slice(1).map((line) => line.slice(3));
      expect(page).toContain(`${name}<br/>${copyright}`);
    }
    expect(guideFiles['/licence.md']).toContain('### 0. Definitions.');
    expect(guideFiles['/licence.md']).toContain('\n- a) The work must carry');
    expect(guideFiles['/licence.md']).not.toMatch(/<name of author>|<year>/);
  });

  it('say how far a language is translated, and where to help', () => {
    for (const { code, name, percent } of LANGUAGES) {
      const page = html(code === 'en' ? '/' : `/${code}`);
      expect(page).toContain(name);
      expect(page.includes('class="translation-note"'), code).toBe(percent < 100);
      if (percent < 100) expect(page).toContain(`<progress max="100" value="${percent}"`);
      expect(page).toContain('href="https://weblate.master3307.org/engage/kobyte/"');
    }
  });

  it('switch between light and dark in a way that survives the build', () => {
    expect(readFileSync('public/theme.js', 'utf8')).toContain('dataset.theme');
    for (const theme of ['light', 'dark'])
      expect(readFileSync('src/base.css', 'utf8')).toContain(`:root[data-theme='${theme}'] {\n  color-scheme: ${theme};`);
  });

  it('use files that exist', () => {
    for (const { path } of pages)
      for (const [, src] of html(path).matchAll(/src="(?!data:)([^"]*)"/g)) expect(existsSync(`public${src}`), src).toBe(true);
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
    expect([...button.matchAll(/0x([0-9A-F]{6})/g)].map(([, colour]) => `#${colour!.toLowerCase()}`)).toEqual(basics.map(([, colour]) => colour));
  });
});

/** The pictures in the guides of one language. */
const usedPictures = (lang: string) =>
  docs.flatMap((doc) => doc.in(lang).sections.flatMap(({ body }) => [...renderToStaticMarkup(body).matchAll(/pictures\/([\w-]+)-dark\.webp" (?:alt|width)/g)].map(([, name]) => name!))).toSorted();
const find = (list: string, wanted: string) => search(JSON.parse(guideFiles[list]!), wanted).map(({ href }) => href);

describe('documentation', () => {
  it('names labels as the launcher does', () => {
    const folder = '../src/main/java';
    const source = readdirSync(folder, { recursive: true, encoding: 'utf8' })
      .filter((file) => file.endsWith('.java'))
      .map((file) => readFileSync(`${folder}/${file}`, 'utf8'))
      .join('\n')
      // a label can be split over two lines
      .replace(/"\s*\+\s*"/g, '');
    // names of downloads, first words of a paragraph, and labels the launcher completes with a name
    const others = [
      'Setup', 'Portable', 'With a modpack:', 'Without a modpack:', 'Mit Modpack:', 'Ohne Modpack:', 'For all instances:', 'For one instance:', 'Für alle Instanzen:', 'Für eine Instanz:',
      'Import from ATLauncher...', 'Add Fabric', 'Change Fabric Version', 'Remove Fabric', 'Change Minecraft Version', 'Create Copy',
    ];
    const missing = docs
      .flatMap((doc) => LANGUAGES.map(({ code }) => doc.in(code)))
      .flatMap(({ sections }) => sections.flatMap(({ body }) => [...renderToStaticMarkup(body).matchAll(/<strong>(.*?)<\/strong>/g)].map(([, label]) => label!.replaceAll('&amp;', '&').replaceAll('&#x27;', "'"))))
      .filter((label) => !others.includes(label) && !source.includes(`"${label}"`));
    expect([...new Set(missing)]).toEqual([]);
  });

  it('uses every picture, in both languages, and only ones that exist', () => {
    expect(usedPictures('en')).toEqual(Object.keys(pictures).toSorted());
    expect(usedPictures('de')).toEqual(usedPictures('en'));
    for (const name of usedPictures('en')) for (const look of ['dark', 'light']) expect(existsSync(`public/docs/pictures/${name}-${look}.webp`), name).toBe(true);
  });

  it('is there as Markdown, without leftovers of HTML', () => {
    for (const doc of docs) for (const start of ['', '/de']) expect(guideFiles[`${start}${doc.path}.md`], doc.path).toMatch(/^# .+\n\n> .+/);
    expect(guideFiles['/docs/install.md']).toContain('[download page](https://kobyte.master3307.org/download)');
    expect(guideFiles['/docs/install.md']).toContain('```sh\nsudo apt install ./FILE.deb\n```');
    expect(guideFiles['/llms.txt']).toContain('/docs/install.md)');
    // every page is in it, and every page leads to it
    for (const { path, basePath } of pages) {
      expect(html(path), path).toContain('<a href="/llms.txt">');
      if (!/^\/(404|sitemap|docs)/.test(basePath)) expect(guideFiles['/llms.txt'], basePath).toMatch(new RegExp(`org${basePath}(\\.md)?\\)`));
    }
    for (const [name, text] of Object.entries(guideFiles)) expect(text, name).not.toMatch(/<\/?(p|li|strong|code|a)\b|undefined|\[object/);
  });

  it('can be searched', () => {
    expect(find('/docs/search.json', 'java memory')[0]).toBe('/docs/java');
    expect(find('/de/docs/search.json', 'arbeitsspeicher')[0]).toMatch(/^\/de\/docs\/java/);
    expect(find('/docs/search.json', 'zzzz')).toEqual([]);
    expect(find('/docs/search.json', '  ')).toEqual([]);
    // every place it can lead to exists
    for (const { href } of JSON.parse(guideFiles['/docs/search.json']!)) {
      const [path, id] = href.split('#');
      expect(html(path)).toContain(id ? `id="${id}"` : '<h1');
    }
  });
});

/** The links, gaps and marks of a text, in any order. */
const marks = (text: string) => [...text.matchAll(/\]\(\w+\)|\{\{\w+\}\}|\*\*|`[^`]*`/g)].map(([mark]) => (mark.startsWith('`') ? '``' : mark)).toSorted();

describe('translations', () => {
  const english = readTexts('en');

  it('count what is translated, but no copies of the English texts', () => {
    const german = readTexts('de');
    const [first, ...others] = [...english].filter(([place, text]) => german.get(place) !== text && place !== 'site.json/languageName');
    expect(countTranslated(german, english, german)).toBe(100);
    expect(countTranslated(new Map([...english, ['site.json/languageName', 'Italiano']]), english, german)).toBe(0);
    expect(countTranslated(new Map([...english, [first![0], 'Ciao']]), english, german)).toBeLessThan(10);
    expect(countTranslated(new Map([...english, ...others.map(([place]) => [place, 'Ciao'] as const)]), english, german)).toBe(99);
  });
  it.each(getLanguages())('$code has only texts that exist, with the links and gaps of the English ones', ({ code }) => {
    for (const [place, text] of readTexts(code)) {
      // some languages have more plurals than English
      const original = english.get(place) ?? english.get(place.replace(/_(zero|one|two|few|many)$/, '_other'));
      expect(original, place).toBeDefined();
      // "1 mod" can be written without the number
      if (!/_(zero|one|two)$/.test(place)) expect(marks(text), place).toEqual(marks(original!));
      expect(text, place).not.toMatch(/<\/?[a-z]/i);
    }
  });

  it('are all used: no leftovers of the guides and long pages', () => {
    const code = readdirSync('src', { recursive: true, encoding: 'utf8' })
      .filter((file) => file.endsWith('.tsx') && !file.includes('.test.'))
      .map((file) => readFileSync(`src/${file}`, 'utf8'))
      .join('\n');
    const unused = [...english.keys()]
      .filter((place) => /^(docs|legal)\.json/.test(place) && !/\/(services|parts)\//.test(place))
      .map((place) => place.split('/').at(-1)!)
      .filter((key) => !code.includes(`'${key}'`) && !code.includes(`texts.${key}`) && !['title', 'description'].includes(key) && !key.endsWith('-text'));
    expect(unused).toEqual([]);
  });
});

// Without it, the build leaves the script out, and what needs it is missing on the real website but not in "pnpm dev".
it('every page that needs JavaScript gets it', () => {
  const code = readFileSync('src/client.tsx', 'utf8');
  const places = [...code.matchAll(/findPlace\('([\w-]+)'\)/g)].map(([, id]) => `id="${id}"`);
  const parts = [...code.matchAll(/querySelector\('\.([\w-]+)'\)/g)].map(([, name]) => `class="${name}`);
  expect(places.length && parts.length).toBeTruthy();
  for (const page of pages) {
    const content = html(page.path);
    const needed = [...places, ...parts].filter((place) => content.includes(place));
    if (needed.length > 0) expect(page.needsScript, `${page.path} has ${needed.join()}`).toBe(true);
  }
});
