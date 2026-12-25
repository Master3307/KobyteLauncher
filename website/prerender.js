// Writes every page as real HTML into dist/, using the built index.html as the template.
// /download becomes download.html, so the web server has to try "$uri.html" (see README.md).
import { createHash } from 'node:crypto';
import { mkdir, readFile, writeFile } from 'node:fs/promises';
import { dirname } from 'node:path';
import { createServer } from 'vite';

const vite = await createServer({ server: { middlewareMode: true, ws: false }, appType: 'custom' });
try {
  const { pages, renderPage, sitemap } = await vite.ssrLoadModule('/src/render.tsx');
  // Browsers keep theme.js for hours, so a changed one needs a new address.
  const version = createHash('sha256').update(await readFile('dist/theme.js')).digest('hex').slice(0, 8);
  const template = (await readFile('dist/index.html', 'utf8')).replace('/theme.js', `/theme.js?${version}`);
  const withoutScripts = template
    .replace(/\s*<script type="module"[^>]*><\/script>/g, '')
    .replace(/\s*<link rel="modulepreload"[^>]*>/g, '');

  for (const page of pages) {
    const file = `dist${page.path === '/' ? '/index' : page.path}.html`;
    await mkdir(dirname(file), { recursive: true });
    await writeFile(file, renderPage(page, page.needsScript ? template : withoutScripts));
    console.log(file);
  }
  await writeFile('dist/sitemap.xml', sitemap());
} finally {
  await vite.close();
}
