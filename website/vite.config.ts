import { readFile } from 'node:fs/promises';
import { defineConfig, type Plugin } from 'vite';
import { getLanguages } from './src/languages.ts';

// Serves the same HTML in `pnpm dev` that prerender.js writes for the build.
/** Without this, `pnpm dev` would only show the empty template. */
const devPages: Plugin = {
  name: 'dev-pages',
  apply: 'serve',
  configureServer(server) {
    const render = async (url: string): Promise<string | undefined> => {
      const { files, findPage, renderPage } = await server.ssrLoadModule('/src/render.tsx');
      const path = new URL(url, 'http://localhost').pathname;
      // the documentation as Markdown, the list for its search and so on
      const file = files()[path];
      if (file) return file;
      const page = findPage(path);
      return page && renderPage(page, await server.transformIndexHtml(url, await readFile('index.html', 'utf8')));
    };
    server.middlewares.use((req, res, next) => {
      render(req.url ?? '/')
        .then((html) => (html ? res.setHeader('Content-Type', html.startsWith('<') ? 'text/html' : 'text/plain; charset=utf-8').end(html) : next()))
        .catch(next);
    });
  },
  handleHotUpdate({ file, server }) {
    // branding/make.mjs writes hundreds of pictures, and brand.json when it is done
    if (!file.includes('/public/brand/')) server.ws.send({ type: 'full-reload' });
  },
};

export default defineConfig({
  appType: 'mpa',
  define: { LANGUAGES: JSON.stringify(getLanguages()) },
  plugins: [devPages],
  // the test server: node server/dev.mjs
  server: { proxy: { '/sync/': 'http://127.0.0.1:4400' } },
});
