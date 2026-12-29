// The Android app: the website's manager with a bar of its own.
import './lang';
import { StrictMode, useEffect, useState } from 'react';
import { createRoot } from 'react-dom/client';
import { BlockMark } from '../../website/src/components/BlockMark';
import { siteUrl } from '../../website/src/config';
import { Manager } from '../../website/src/manager/Manager';
import { type Lang, localPath, texts } from '../../website/src/text';
import { findUpdate, start } from './android';
import '../../website/public/dropdown.js';
import '../style.css';

const lang = document.documentElement.lang as Lang;
/** A page of the website in this language. */
const site = (path: string) => siteUrl + localPath(lang, path);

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
              {texts[lang].manager.title}
            </a>
          </h1>
          <a href={site('/docs/sync')}>{texts[lang].nav.docs}</a>
          <a href={site('/privacy')}>{texts[lang].nav.privacy}</a>
        </div>
      </header>
      <main className="wrap manager phone">
        {update && (
          <p className="warn">
            {texts[lang].manager.update} <a href={site('/download')}>{texts[lang].nav.download}</a>
          </p>
        )}
        <Manager />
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
