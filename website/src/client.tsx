// Starts what needs JavaScript. Each part is only loaded on the page that has a place for it.
import { released } from './config';

// For browsers from before the summer of 2023. The search and My Kobyte use it.
// oxlint-disable-next-line no-extend-native
Array.prototype.toSorted ??= function toSorted(compare) {
  // oxlint-disable-next-line unicorn/no-array-sort
  return [...this].sort(compare);
};

const started = new WeakSet<Element>();
/** The place for a part, if it is on this page and still empty. */
const findPlace = (id: string) => {
  const place = document.getElementById(id);
  if (!place || started.has(place)) return null;
  started.add(place);
  return place;
};
const getLang = () => document.documentElement.lang;

const start = () => {
  const manager = findPlace('manager');
  if (manager) Promise.all([import('react-dom/client'), import('./manager/Manager')]).then(([{ createRoot }, { Manager }]) => createRoot(manager).render(<Manager />));

  const colours = findPlace('colours');
  if (colours)
    Promise.all([import('react-dom/client'), import('./manager/Colours')]).then(([{ createRoot }, { Colours }]) => createRoot(colours).render(<Colours lang={getLang()} />));

  // before the first release, everything is in the page already
  const card = released && findPlace('download-card');
  if (card)
    Promise.all([import('react-dom/client'), import('./components/DownloadCard')]).then(([{ createRoot }, { DownloadCard }]) => createRoot(card).render(<DownloadCard lang={getLang()} />));

  const docs = findPlace('docs');
  if (docs) import('./docs/client').then(({ startDocs }) => startDocs(docs));

  const downloads = findPlace('download-count');
  if (downloads) import('./downloads').then(({ showDownloads }) => showDownloads(downloads));

  if (document.querySelector('.hero-scene')) import('./homeGlow');

  if (document.querySelector('.brand-page')) import('./customBrand');
};
start();
// public/theme.js exchanges the content without loading the page again
addEventListener('page', start);
