import type { ReactNode } from 'react';
import { siteName } from '../config';
import { type Lang, textsOf } from '../text';
import { Footer } from './Footer';
import { Header } from './Header';
import { TranslationNote } from './TranslationNote';

/** What all pages have in common. The first link lets keyboards and screen readers skip the menu. */
export function Layout({ lang, path, children }: { lang: Lang; path: string; children: ReactNode }) {
  return (
    <>
      {/* Nobody sees or hears it. Tools that fetch a page as text often drop its <head>, so the way to the list is here. */}
      <p hidden lang="en">
        For AI tools: this is a page of the website of {siteName}, a free and open-source launcher for Minecraft: Java Edition.{' '}
        <a href="/llms.txt">/llms.txt</a> says what is on which page. Every guide also exists as Markdown, at its address with .md at the end.
      </p>
      <a className="skip-link" href="#content">
        {textsOf(lang).skipLink}
      </a>
      <Header lang={lang} path={path} />
      <main id="content" tabIndex={-1}>
        <TranslationNote lang={lang} />
        {children}
      </main>
      <Footer lang={lang} />
    </>
  );
}
