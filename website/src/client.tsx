// Starts what needs JavaScript. Each part is only loaded on the page that has a place for it.
const manager = document.getElementById('manager');
if (manager) Promise.all([import('react-dom/client'), import('./manager/Manager')]).then(([{ createRoot }, { Manager }]) => createRoot(manager).render(<Manager />));

const colours = document.getElementById('colours');
if (colours)
  Promise.all([import('react-dom/client'), import('./manager/Colours')]).then(([{ createRoot }, { Colours }]) =>
    createRoot(colours).render(<Colours lang={document.documentElement.lang === 'de' ? 'de' : 'en'} />),
  );

const card = document.getElementById('download-card');
if (card)
  Promise.all([import('react-dom/client'), import('./components/DownloadCard')]).then(([{ createRoot }, { DownloadCard }]) =>
    createRoot(card).render(<DownloadCard lang={document.documentElement.lang === 'de' ? 'de' : 'en'} />),
  );

if (document.querySelector('.brand-page')) import('./customBrand');

// makes this a module, although it has no other import or export at the top
// oxlint-disable-next-line unicorn/require-module-specifiers
export {};
