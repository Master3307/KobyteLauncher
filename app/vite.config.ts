// Builds the dashboard and the Android app, which share the website's parts and styles.
import { fileURLToPath } from 'node:url';
import { defineConfig } from 'vite';
import { getLanguages } from '../website/src/languages.ts';

const path = (name: string) => fileURLToPath(new URL(name, import.meta.url));

// Two separate builds, so nothing of the dashboard ends up in the Android app. Both use the website's parts.
export default defineConfig(({ mode }) => ({
  root: path(mode === 'admin' ? 'admin' : 'phone'),
  base: mode === 'admin' ? '/admin/' : './',
  publicDir: path('public'),
  define: { LANGUAGES: JSON.stringify(getLanguages()) },
  build: {
    outDir: path(`dist/${mode === 'admin' ? 'admin' : 'phone'}`),
    emptyOutDir: true,
    // the content policy forbids data: scripts and fonts
    assetsInlineLimit: 0,
  },
  resolve: { alias: { '#platform': path('phone/android.ts') }, dedupe: ['react', 'react-dom'] },
  server: {
    fs: { allow: [path('..')] },
    // the test server: node server/dev.mjs
    proxy: { '/admin/api': 'http://127.0.0.1:4401' },
  },
}));
