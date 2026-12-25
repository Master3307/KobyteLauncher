// Light or dark, chosen with the button in the header. Runs before the page is drawn, so the wrong colours never flash.
(() => {
  const device = matchMedia('(prefers-color-scheme: dark)');
  let choice = null;
  try {
    choice = localStorage.getItem('theme');
  } catch {
    // Storage is blocked: the choice then lasts until the page is left.
  }
  const isDark = () => (choice ? choice === 'dark' : device.matches);
  const show = () => {
    // The colours follow in base.css. Setting color-scheme here would not reach them: the build rewrites light-dark().
    if (choice) document.documentElement.dataset.theme = isDark() ? 'dark' : 'light';
    else delete document.documentElement.dataset.theme;
    document.querySelector('.theme-switch')?.setAttribute('aria-checked', isDark());
  };
  show();

  document.addEventListener('DOMContentLoaded', () => {
    const button = document.querySelector('.theme-switch');
    button.hidden = false;
    button.addEventListener('click', () => {
      const dark = !isDark();
      // Back to what the device uses: forget the choice and follow the device again.
      choice = dark === device.matches ? null : dark ? 'dark' : 'light';
      try {
        if (choice) localStorage.setItem('theme', choice);
        else localStorage.removeItem('theme');
      } catch {
        // see above
      }
      show();
    });
    show();
  });
  device.addEventListener('change', show);
  addEventListener('storage', (event) => {
    if (event.key === 'theme' || event.key === null) {
      choice = event.newValue;
      show();
    }
  });
})();

// A click on the orange block of the home page takes the logo apart, from wherever it is, and builds it up again. The
// movements are in src/components/BlockShow.css.
document.addEventListener('click', async (event) => {
  const block = event.target.closest('.hero-scene .block-last');
  if (!block) return;
  const scene = block.closest('.hero-scene');
  // the blocks are still falling into place, or already leaving
  if (scene.getAnimations({ subtree: true }).some((animation) => animation.animationName === 'drop-block')) return;

  // Finished animations don't start again by themselves, but those of a copy do. The copy starts as everything looks now.
  const leaving = scene.cloneNode(true);
  const moving = '.block-last, .block-last polygon, .block-glow, .block-beam, .ground-wave path';
  const copies = leaving.querySelectorAll(moving);
  for (const [index, part] of scene.querySelectorAll(moving).entries()) {
    const { fill, opacity, transform, translate } = getComputedStyle(part);
    Object.assign(copies[index].style, { opacity, transform, translate });
    copies[index].style.setProperty('--now', fill);
  }

  // A block that is rising or floating doesn't stop dead: it slows down for 0.3 s first.
  const height = () => parseFloat(getComputedStyle(block).translate.split(' ')[1]) || 0;
  const now = height();
  const movement = block.getAnimations().find((animation) => /launch|float/.test(animation.animationName));
  if (movement) movement.currentTime -= 20;
  leaving.style.setProperty('--coast', `${now + ((now - height()) / 20) * 150}px`);

  leaving.classList.add('leaving');
  scene.replaceWith(leaving);
  await Promise.all(leaving.getAnimations({ subtree: true }).map((animation) => animation.finished));
  setTimeout(() => leaving.replaceWith(scene), 1300);
});
