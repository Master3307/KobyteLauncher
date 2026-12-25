import type { ReactNode } from 'react';
import { type Lang, texts } from '../text';
import { Footer } from './Footer';
import { Header } from './Header';

/** What all pages have in common. The first link lets keyboards and screen readers skip the menu. */
export function Layout({ lang, path, children }: { lang: Lang; path: string; children: ReactNode }) {
  return (
    <>
      <a className="skip-link" href="#content">
        {texts[lang].skipLink}
      </a>
      <Header lang={lang} path={path} />
      <main id="content" tabIndex={-1}>
        {children}
      </main>
      <Footer lang={lang} path={path} />
    </>
  );
}
