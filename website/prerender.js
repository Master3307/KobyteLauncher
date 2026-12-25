// Writes every page as real HTML into dist/, using the built index.html as the template.
// /download becomes download.html, so the web server has to try "$uri.html" (see README.md).
import { createHash } from 'node:crypto';
import { mkdir, readFile, writeFile } from 'node:fs/promises';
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

const vite = await createServer({ server: { middlewareMode: true, ws: false }, appType: 'custom' });
try {
  const { lastChange, pages, renderPage, sitemap } = await vite.ssrLoadModule('/src/render.tsx');
  // Browsers keep theme.js for hours, so a changed one needs a new address.
  const version = createHash('sha256').update(await readFile('dist/theme.js')).digest('hex').slice(0, 8);
  const template = (await readFile('dist/index.html', 'utf8')).replace('/theme.js', `/theme.js?${version}`);
  const withoutScripts = template
    .replace(/\s*<script type="module"[^>]*><\/script>/g, '')
    .replace(/\s*<link rel="modulepreload"[^>]*>/g, '');

  const files = pages.map((page) => ({
    path: page.path,
    file: `${page.path === '/' ? 'index' : page.path.slice(1)}.html`,
    html: renderPage(page, page.needsScript ? template : withoutScripts),
  }));
  for (const { file, html } of files) {
    await mkdir(dirname(`dist/${file}`), { recursive: true });
    await writeFile(`dist/${file}`, html);
    console.log(`dist/${file}`);
  }

  let changes = {};
  try {
    const today = new Date().toISOString().slice(0, 10);
    const last = await lastVersion('sitemap.xml');
    changes = Object.fromEntries(
      await Promise.all(
        files.map(async ({ path, file, html }) => [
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
