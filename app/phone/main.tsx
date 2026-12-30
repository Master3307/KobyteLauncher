// The Android app: the website's manager with a bar of its own.
import './lang';
import { StrictMode, useEffect, useState } from 'react';
import { createRoot } from 'react-dom/client';
import { BlockMark } from '../../website/src/components/BlockMark';
import { TranslationNote } from '../../website/src/components/TranslationNote';
import { siteUrl } from '../../website/src/config';
import { saveNotes } from '../../website/src/manager/api';
import { Manager } from '../../website/src/manager/Manager';
import { localPath, textsOf } from '../../website/src/text';
import { findUpdate, start } from './android';
import { Cube } from './Cube';
import '../../website/public/dropdown.js';
import '../../website/public/note.js';
import '../style.css';

const lang = document.documentElement.lang;
/** A page of the website in this language. */
const site = (path: string) => siteUrl + localPath(lang, path);

// The website sends this by itself. Only the app has the key here.
addEventListener('note-changed', (event) => {
  event.preventDefault();
  saveNotes((event as CustomEvent<string[]>).detail).catch(() => {});
});

/** The page around the manager. Its links open the website. */
function Phone() {
  const [update, setUpdate] = useState(false);
  useEffect(() => void findUpdate().then(setUpdate, () => {}), []);
  return (
    <>
      <header className="bar">
        <div className="wrap">
          <h1>
            <a className="brand" href={site('/')}>
              <BlockMark className="brand-mark" />
              {textsOf(lang).manager.title}
            </a>
          </h1>
          <a href={site('/docs/sync')}>{textsOf(lang).nav.docs}</a>
          <a href={site('/privacy')}>{textsOf(lang).nav.privacy}</a>
        </div>
      </header>
      <main className="wrap manager phone">
        {update && (
          <p className="warn">
            {textsOf(lang).manager.update} <a href={site('/download')}>{textsOf(lang).nav.download}</a>
          </p>
        )}
        <TranslationNote lang={lang} />
        <Manager />
        <Cube lang={lang} />
      </main>
    </>
  );
}

start().then(() =>
  createRoot(document.getElementById('root')!).render(
    <StrictMode>
      <Phone />
    </StrictMode>,
  ),
);
