// The note about a language that isn't finished yet (components/TranslationNote.tsx). Whoever hides it doesn't get it back,
// for that language: the browser remembers it, and the account too if somebody is signed in. Runs before the page is drawn,
// so that a hidden note never shows. The Android app uses it as well.
// Without storage, it is only hidden until the page is left.
const readStored = (name) => {
  try {
    return localStorage.getItem(name) ?? '';
  } catch {
    return '';
  }
};
(() => {
  const root = document.documentElement;
  let hidden = readStored('hidden-notes').split(' ').filter(Boolean);
  const show = () => root.toggleAttribute('data-hide-note', hidden.includes(root.lang));
  const change = (languages) => {
    hidden = languages;
    try {
      localStorage.setItem('hidden-notes', languages.join(' '));
    } catch {
      // as above
    }
    show();
  };
  show();
  // what the account remembers (manager/Manager.tsx)
  addEventListener('hidden-notes', ({ detail }) => change(detail));

  addEventListener('click', async ({ target }) => {
    const button = target instanceof Element && target.closest('.translation-note button');
    if (!button) return;
    const isHiding = button.matches('.hide');
    const languages = hidden.filter((language) => language !== root.lang);
    if (isHiding) languages.push(root.lang);
    // Only My Kobyte knows if somebody is signed in, so nothing is sent for anybody else. The app sends it by itself.
    if (readStored('signed-in') && dispatchEvent(new CustomEvent('note-changed', { detail: languages, cancelable: true })))
      fetch('/sync/hidden-notes', { method: 'POST', keepalive: true, body: JSON.stringify({ languages }) }).catch(() => {});

    const note = button.closest('.translation-note');
    const height = note.offsetHeight;
    if (!isHiding) change(languages);
    if (!matchMedia('(prefers-reduced-motion: reduce)').matches) {
      const heights = isHiding ? [`${height}px`, '0px'] : ['0px', `${note.offsetHeight}px`];
      await note.animate({ blockSize: heights, overflow: ['clip', 'clip'] }, { duration: 180, easing: 'ease-out' }).finished;
    }
    if (isHiding) change(languages);
    note.querySelector(isHiding ? '.show' : '.hide').focus({ preventScroll: true });
  });
})();
