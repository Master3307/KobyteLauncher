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
    // the pictures of the brand page start in the same look
    const look = document.getElementById(isDark() ? 'look-dark' : 'look-light');
    if (look) {
      look.checked = true;
      look.dispatchEvent(new Event('change', { bubbles: true }));
    }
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

// The website's own colours, picked in My Kobyte (src/manager/Colours.tsx): the block's and maybe the other cubes'.
// base.css makes the rest from them.
(() => {
  const root = document.documentElement;
  const show = (saved) => {
    const isValid = /^#[\da-f]{6}( #[\da-f]{6})?$/.test(saved);
    for (const [index, part] of ['block', 'cubes'].entries()) {
      const colour = isValid && saved.split(' ')[index];
      root.toggleAttribute(`data-${part}`, Boolean(colour));
      root.style.setProperty(`--own-${part}`, colour || '');
    }
  };
  const showIcon = async () => {
    const icon = document.querySelector('link[rel=icon]');
    if (!root.hasAttribute('data-block')) {
      icon.href = '/favicon.svg';
      return;
    }
    const style = getComputedStyle(root);
    const names = { '#f57900': 'accent', '#ffa64d': 'accent-light', '#a85400': 'accent-dark' };
    if (root.hasAttribute('data-cubes')) Object.assign(names, { '#6a6a6a': 'block-top', '#4a4a4a': 'block-left', '#333': 'block-right' });
    const svg = await (await fetch('/favicon.svg')).text();
    const own = svg.replace(/#[\da-f]{3,6}/g, (colour) => (names[colour] ? style.getPropertyValue(`--${names[colour]}`) : colour));
    icon.href = `data:image/svg+xml,${encodeURIComponent(own)}`;
  };
  let saved = null;
  try {
    saved = localStorage.getItem('colours');
  } catch {
    // Storage is blocked: the colours then last until the page is left.
  }
  show(saved);
  document.addEventListener('DOMContentLoaded', () => saved && showIcon());
  addEventListener('colours', ({ detail }) => {
    try {
      if (detail) localStorage.setItem('colours', detail);
      else localStorage.removeItem('colours');
    } catch {
      // see above
    }
    show(detail);
    showIcon();
  });
  addEventListener('storage', (event) => {
    if (event.key !== 'colours' && event.key !== null) return;
    show(event.newValue);
    showIcon();
  });
})();

// Fast clicks count as a double click, which would select the nearest text.
document.addEventListener('mousedown', (event) => {
  if (event.target.closest('.hero-scene')) event.preventDefault();
});

// A click on the orange block of the home page switches it off, takes the logo apart and builds it up again. Another click
// before that switches it back on. Both start from wherever it is; the movements are in src/components/BlockShow.css.
let untouched;
document.addEventListener('click', async (event) => {
  const block = event.target.closest('.hero-scene .block-last');
  if (!block) return;
  const scene = block.closest('.hero-scene');
  // the blocks are falling into place or flying off
  const blocks = scene.getAnimations({ subtree: true }).filter((animation) => animation.animationName === 'drop-block');
  if (blocks.some((animation) => animation.effect.getComputedTiming().progress !== null)) return;

  // Finished animations don't start again by themselves, but those of a copy do. The copy starts as everything looks now.
  untouched ??= scene;
  const copy = scene.cloneNode(true);
  const leaving = !scene.classList.contains('leaving');
  copy.className = `hero-scene ${leaving ? 'leaving' : 'waking'}`;
  const parts = '.block-last polygon, .block-glow, .block-beam, .ground-wave path';
  const copies = copy.querySelectorAll(parts);
  for (const [index, part] of scene.querySelectorAll(parts).entries()) {
    const { fill, opacity, transform } = getComputedStyle(part);
    Object.assign(copies[index].style, { opacity, transform });
    copies[index].style.setProperty('--now', fill);
  }

  // A moving block doesn't stop dead: it slows down for 0.3 s first. 22px is the ground.
  const height = () => parseFloat(getComputedStyle(block).translate.split(' ')[1]) || 0;
  const now = height();
  const movement = block.getAnimations().find((animation) => /launch|float|sink|wake/.test(animation.animationName));
  if (movement) movement.currentTime -= 20;
  copy.style.setProperty('--height', `${now}px`);
  copy.style.setProperty('--coast', `${Math.min(22, now + ((now - height()) / 20) * 150)}px`);

  scene.replaceWith(copy);
  if (!leaving) return;
  try {
    await Promise.all(copy.getAnimations({ subtree: true }).map((animation) => animation.finished));
  } catch {
    // switched back on
    return;
  }
  setTimeout(() => copy.replaceWith(untouched), 1130);
});
