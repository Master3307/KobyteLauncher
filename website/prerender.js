// Writes every page as real HTML into dist/, using the built index.html as the template.
// /download becomes download.html, so the web server has to try "$uri.html" (see README.md).
import { createHash } from 'node:crypto';
import { cp, mkdir, readdir, readFile, rm, writeFile } from 'node:fs/promises';
import { dirname } from 'node:path';
import { createServer } from 'vite';

// The branch with the last published website (.github/workflows/website.yml)
const published = 'https://raw.githubusercontent.com/Master3307/KobyteLauncher/site/';
/** A file of the last published website, or nothing if it wasn't there yet. */
async function lastVersion(file) {
  const response = await fetch(published + file, { signal: AbortSignal.timeout(10_000) });
  if (!response.ok && response.status !== 404) throw new Error(`${published + file} answered ${response.status}`);
  return response.ok ? response.text() : '';
}

/** A file as an address, to put it into a page. */
const inline = async (file, type) => `data:${type};base64,${(await readFile(file)).toString('base64')}`;

const vite = await createServer({ server: { middlewareMode: true, ws: false }, appType: 'custom' });
try {
  const { files: otherFiles, lastChange, offline, pages, renderPage, sitemap } = await vite.ssrLoadModule('/src/render.tsx');
  // Browsers keep these scripts for hours, so a changed one needs a new address.
  let template = await readFile('dist/index.html', 'utf8');
  for (const script of ['/theme.js', '/note.js', '/dropdown.js']) {
    const version = createHash('sha256').update(await readFile(`dist${script}`)).digest('hex').slice(0, 8);
    template = template.replace(`"${script}"`, `"${script}?${version}"`);
  }
  const withoutScripts = template
    .replace(/\s*<script type="module"[^>]*><\/script>/g, '')
    .replace(/\s*<link rel="modulepreload"[^>]*>/g, '');

  const files = pages.map((page) => ({
    path: page.path,
    isListed: page.isListed,
    file: `${page.path === '/' ? 'index' : page.path.slice(1)}.html`,
    html: renderPage(page, page.needsScript ? template : withoutScripts),
  }));
  for (const { file, html } of files) {
    await mkdir(dirname(`dist/${file}`), { recursive: true });
    await writeFile(`dist/${file}`, html);
    console.log(`dist/${file}`);
  }

  for (const [path, text] of Object.entries(otherFiles())) await writeFile(`dist${path}`, text);

  // The guides that come with the launcher, which build.gradle packs into its jar. Everything but the pictures is in the page.
  const styles = (await readdir('dist/assets')).find((file) => file.endsWith('.css'));
  let css = await readFile(`dist/assets/${styles}`, 'utf8');
  for (const [font] of css.matchAll(/\/assets\/[\w-]+\.woff2/g)) css = css.replaceAll(font, await inline(`dist${font}`, 'font/woff2'));
  const logos = {
    dark: await inline('public/brand/logo-dark.svg', 'image/svg+xml'),
    light: await inline('public/brand/logo-light.svg', 'image/svg+xml'),
  };
  const version = (await readFile('../src/main/resources/version', 'utf8')).trim().replace('.Beta', '');
  await rm('offline', { recursive: true, force: true });
  await cp('public/docs/pictures', 'offline/pictures', { recursive: true });
  for (const [file, html] of Object.entries(offline({ css, version, logos }))) await writeFile(`offline/${file}`, html);

  let changes = {};
  try {
    const today = new Date().toISOString().slice(0, 10);
    const last = await lastVersion('sitemap.xml');
    changes = Object.fromEntries(
      await Promise.all(
        files.filter(({ isListed }) => isListed).map(async ({ path, file, html }) => [
          path,
          lastChange(path, html, { html: await lastVersion(file), sitemap: last }, today),
        ]),
      ),
    );
  } catch (error) {
    // shortcut: this sitemap has no dates then, and the next one starts again with its own day
    console.warn(`No dates in the sitemap: ${error.message}`);
  }
  await writeFile('dist/sitemap.xml', sitemap(changes));
} finally {
  await vite.close();
}
