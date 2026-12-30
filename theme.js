// What every page has: its colours, the way from page to page, and the logo on the home page.

const wantsStill = matchMedia('(prefers-reduced-motion: reduce)');

/**
 * As soon as all of the page is there, and before it is drawn: index.html waits for the footer. "DOMContentLoaded" comes
 * later, because it also waits for the other scripts, and the page would stand there for a moment without what is done here.
 */
const whenThere = (action) => {
  const look = () => (document.getElementById('footer') ? action() : requestAnimationFrame(look));
  requestAnimationFrame(look);
};

/** Sun and moon only. The button has another animation, which makes it smaller while the page is scrolled. */
const endTurn = (layer) => {
  for (const turn of layer.querySelector('.theme-switch').getAnimations({ subtree: true })) if (turn instanceof CSSTransition) turn.finish();
};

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
    document.documentElement.toggleAttribute('data-dark', isDark()); // sun or moon
    document.querySelector('.theme-switch')?.setAttribute('aria-checked', isDark());
    // the pictures of the brand page start in the same look
    const look = document.getElementById(isDark() ? 'look-dark' : 'look-light');
    if (look) {
      look.checked = true;
      look.dispatchEvent(new Event('change', { bubbles: true }));
    }
  };
  show();

  // The new colours spread from the button in the shape of the logo's cube, and every further click sends another wave after
  // it, so nobody has to wait. A copy of the page in the other colours lies over it for that long: a place shows the copy if
  // an odd number of waves went over it. Clicks go through to the page. The browser's own view transitions would need no
  // copy, but they swallow the clicks, and Chromium 156 crashed on them.
  // Without movement, the copy fades in instead. Where copying takes too long, the colours just change from then on.
  const waveTime = 600;
  let waves = []; // when each of them started
  let copy = null;
  let fade = null;
  let isSlow = false;
  /** A page has only one selection, so the copy shows the same texts as a highlight (base.css). Older browsers can't. */
  const showSelection = () => {
    if (!window.Highlight) return;
    CSS.highlights.delete('selected');
    const selection = getSelection();
    if (!copy || selection.isCollapsed) return;
    const { startContainer, startOffset, endContainer, endOffset } = selection.getRangeAt(0);
    const { body } = document;
    if (!body.contains(startContainer) || !body.contains(endContainer)) return;
    const getTwin = (node) => (node === body ? copy.firstChild : getTwin(node.parentNode)?.childNodes[[...node.parentNode.childNodes].indexOf(node)]);
    const range = document.createRange();
    try {
      range.setStart(getTwin(startContainer), startOffset);
      range.setEnd(getTwin(endContainer), endOffset);
    } catch {
      return; // the page is not the same as its copy any more
    }
    CSS.highlights.set('selected', new Highlight(range));
  };
  document.addEventListener('selectionchange', () => copy && showSelection());
  const endWaves = () => {
    if (!copy) return;
    copy.remove();
    copy = null;
    showSelection();
    fade = null;
    waves = [];
    show();
    endTurn(document);
  };
  /** The bars of the tabs also move in the copy, or they would jump when it goes: after the list of languages closed, for example. */
  let tabTwins = new Map();
  const moveTabs = () => {
    for (const [part, twin] of tabTwins) {
      const style = getComputedStyle(part);
      if (part.matches('.tab-bar, .tab-hint')) {
        const parent = tabTwins.get(part.parentElement);
        if (parent && parent !== twin.parentElement) parent.append(twin);
        twin.hidden = part.hidden;
        for (const side of ['left', 'right', 'transform']) twin.style[side] = style[side];
      } else for (const side of ['backgroundSize', 'backgroundPosition']) twin.style[side] = style[side];
    }
  };
  const makeCopy = (button) => {
    const { body, documentElement: root } = document;
    const look = document.createElement('div');
    look.className = 'look';
    look.inert = true;
    look.dataset.theme = isDark() ? 'dark' : 'light';
    look.toggleAttribute('data-hover', button.matches(':hover'));
    look.toggleAttribute('data-dark', !isDark()); // its button changes as soon as it is there
    for (const own of ['data-block', 'data-cubes']) look.toggleAttribute(own, root.hasAttribute(own));
    const twin = body.cloneNode(true);
    // radio buttons with the same name would switch off those of the page
    for (const field of twin.querySelectorAll('[name]')) field.removeAttribute('name');
    for (const theme of ['dark', 'light']) {
      const field = twin.querySelector(`#look-${theme}`);
      if (field) field.checked = theme === look.dataset.theme;
    }
    look.append(twin);
    root.append(look);
    look.scrollTop = scrollY;
    const [parts, twins] = [body, twin].map((element) => [...element.querySelectorAll('*')]);
    for (const [index, part] of parts.entries()) if (part.matches('canvas') && part.width && part.height) twins[index].getContext('2d').drawImage(part, 0, 0);
    tabTwins = new Map(parts.map((part, index) => [part, twins[index]]).filter(([part]) => part.matches('.site-header nav :is(li > a, .dropdown-button, .tab-bar, .tab-hint)')));
    moveTabs();
    // the logo goes on where it is, and what is over already doesn't start again
    const places = new Map(twins.map((part, index) => [part, index]));
    for (const animation of twin.getAnimations({ subtree: true })) {
      if (!animation.animationName || animation.timeline !== document.timeline) continue;
      const same = parts[places.get(animation.effect.target)]?.getAnimations().find(({ animationName }) => animationName === animation.animationName);
      if (same) animation.currentTime = same.currentTime;
      else animation.cancel();
    }
    look.toggleAttribute('data-dark', isDark());
    return look;
  };
  let clicked = 0;
  const spread = async (button) => {
    const { documentElement: root } = document;
    // Sun and moon turn with every click, on the page and in the copy. Faster clicks make them faster, so each turn is seen.
    root.style.setProperty('--turn', `${Math.min(Math.max((performance.now() - clicked) * 0.75, 90), 400)}ms`);
    clicked = performance.now();
    if (isSlow && !copy) return show();
    button.setAttribute('aria-checked', isDark());
    for (const layer of [root, copy]) {
      // a turn that is not over yet would only go back for as long as it took so far
      if (layer) endTurn(layer);
      layer?.toggleAttribute('data-dark', isDark());
    }
    if (fade) return fade.updatePlaybackRate(-fade.playbackRate); // back to the other colours
    waves.push(performance.now());
    if (copy) return;
    const own = makeCopy(button);
    copy = own;
    showSelection();
    if (wantsStill.matches) {
      own.style.clipPath = 'none';
      fade = own.animate({ opacity: [0, 1] }, { duration: 200, fill: 'both' });
      fade.onfinish = () => copy === own && endWaves();
      return;
    }
    const { left, top, width, height } = button.getBoundingClientRect();
    const [x, y] = [left + width / 2, top + height / 2];
    // the flat sides of a hexagon are nearer than its corners
    const size = Math.hypot(Math.max(x, innerWidth - x), Math.max(y, innerHeight - y)) / 0.866;
    const corners = [[0, -1], [0.866, -0.5], [0.866, 0.5], [0, 1], [-0.866, 0.5], [-0.866, -0.5]];
    const cube = (start) => {
      const time = Math.min(Math.max((performance.now() - start) / waveTime, 0), 1);
      const edge = size * time * time * (3 - 2 * time);
      return `M${corners.map(([right, down]) => `${x + right * edge} ${y + down * edge}`).join('L')}Z`;
    };
    // the first one starts when the copy is there
    await new Promise(requestAnimationFrame);
    const late = performance.now() - waves[0];
    isSlow = late > 300;
    waves = waves.map((start) => start + late);
    while (waves.length > 0 && performance.now() < waves.at(-1) + waveTime) {
      own.style.clipPath = `path(evenodd, "${waves.map(cube).join('')}")`;
      own.scrollTop = scrollY;
      moveTabs();
      await new Promise(requestAnimationFrame);
    }
    if (copy === own) endWaves();
  };

  document.addEventListener('DOMContentLoaded', () => {
    document.querySelector('.theme-switch').addEventListener('click', ({ currentTarget }) => {
      const dark = !isDark();
      // Back to what the device uses: forget the choice and follow the device again.
      choice = dark === device.matches ? null : dark ? 'dark' : 'light';
      try {
        if (choice) localStorage.setItem('theme', choice);
        else localStorage.removeItem('theme');
      } catch {
        // see above
      }
      spread(currentTarget);
    });
    show();
  });
  device.addEventListener('change', show);
  addEventListener('page', ({ detail: isNew }) => {
    endWaves();
    if (isNew) show();
  });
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

// The cube of the home page glows (src/homeGlow.ts), unless somebody wants it clean, which they say in My Kobyte.
const showSurface = (saved) => {
  if (saved === 'clean') document.documentElement.dataset.surface = saved;
  else delete document.documentElement.dataset.surface;
};
(() => {
  try {
    showSurface(localStorage.getItem('surface'));
  } catch {
    // Storage is blocked: the choice then lasts until the page is left.
  }
  addEventListener('surface', ({ detail }) => {
    try {
      localStorage.setItem('surface', detail);
    } catch {
      // see above
    }
    showSurface(detail);
  });
  addEventListener('storage', ({ key, newValue }) => {
    if (key === 'surface' || key === null) showSurface(newValue);
  });
})();

// The tabs. The orange bar stretches to the new tab and closes around it, and the grey below it runs out of the old tab and
// into the new one. Another click on the way sends the bar elsewhere from where it is. A grey bar does the same for the tab
// the mouse is on: it comes out from under the orange one and goes back there. Used by the navigation below.
const languages = (document.documentElement.dataset.languages ?? '').split(' ');
/** The language in the path of an address. English has none in it. */
const getLanguage = (path) => languages.find((code) => code !== 'en' && `${path}/`.startsWith(`/${code}/`)) ?? 'en';
const getPath = (url) => {
  const { pathname } = new URL(url);
  const language = getLanguage(pathname);
  return pathname.slice(language === 'en' ? 0 : language.length + 1).replace(/\/$/, '') || '/';
};
const getGrey = (tab) => parseFloat(getComputedStyle(tab).backgroundSize.split(' ')[1]) || 0;
/** Where a tab or bar is. Within the navigation, because the page may be scrolled. */
const getPlace = (element) => {
  const nav = element.closest('nav').getBoundingClientRect();
  const { left, right, top } = element.getBoundingClientRect();
  return { left: left - nav.left, right: right - nav.left, top: top - nav.top };
};
/** Nothing, in the middle of a place: where a bar comes from and goes if there is no tab. */
const toPoint = ({ left, right, top }) => ({ left: (left + right) / 2, right: (left + right) / 2, top });
/** Fast at first, a little too far and back. */
const spring = (part) => (part <= 0 ? 0 : part >= 1 ? 1 : 1 - Math.exp(-7 * part) * Math.cos(4.5 * part));
/** Longer ways take longer, but the bar is faster on them. */
const isStill = () => wantsStill.matches || document.documentElement.hasAttribute('data-arriving');
const getDuration = (from, to) => (isStill() ? 0 : Math.min(320 + 0.35 * Math.hypot(to.left - from.left, to.top - from.top), 600));
/** Moves a bar from place to place, front end first. It gets no wider than `most` times the place it goes to. */
const stretch = (bar, from, to, most = Infinity) => {
  const home = getPlace(bar.parentElement);
  const isRight = to.left > from.left;
  const width = to.right - to.left;
  // sent on while it was still stretched: the more it is, the sooner and faster its other end follows
  const haste = Math.max((from.right - from.left) / width, 1);
  const frames = Array.from({ length: 41 }, (_, frame) => {
    const part = frame / 40;
    const [ahead, behind] = [spring(part), spring(((part - 0.15 / haste ** 2) / 0.85) * haste)];
    let left = from.left + (to.left - from.left) * (isRight ? behind : ahead);
    let right = from.right + (to.right - from.right) * (isRight ? ahead : behind);
    const limit = Math.max(width * most, (from.right - from.left) * (1 - 5 * part));
    if (isRight) left = Math.max(left, right - limit);
    else right = Math.min(right, left + limit);
    const top = from.top + (to.top - from.top) * ahead;
    return { left: `${left - home.left}px`, right: `${home.right - right}px`, transform: `translateY(${top - home.top}px)` };
  });
  return bar.animate(frames, { duration: getDuration(from, to), fill: 'both' });
};
/** Older browsers show the choices by CSS alone (Dropdown.css), and would stop at the selector ":popover-open". */
const hasPopovers = 'popover' in HTMLElement.prototype;
const makeBar = (className) => Object.assign(document.createElement('span'), { className, hidden: true });

/**
 * Returns what moves the orange bar to the tab of an address. Some pages have no tab: the bar closes then. While the
 * dropdown for the language is open, the bar is there.
 */
function setUpTabs() {
  const nav = document.querySelector('.site-header nav');
  const tabs = [...nav.querySelectorAll('li > a')];
  const places = [...nav.querySelectorAll('li > a, .dropdown-button')];
  const bar = nav.querySelector('.tab-bar') ?? makeBar('tab-bar');
  const hint = makeBar('tab-hint');
  if (!bar.parentElement) tabs[0].append(bar);
  tabs[0].prepend(hint);
  let current = tabs.find((tab) => tab.hasAttribute('aria-current')); // of the page
  let opened = (hasPopovers && nav.querySelector(':popover-open')?.previousElementSibling) || null; // the button of the dropdown
  let shown = opened ?? current; // where the bar is, or on its way to
  let address = location.href;
  let running = [];
  let hinted;
  let hintMovement;

  /** On narrow screens, not all tabs are in view. */
  const bringIntoView = (behavior) => {
    if (!current) return;
    const { left, right } = getPlace(current);
    nav.scrollTo({ left: nav.scrollLeft + (left + right - nav.clientWidth) / 2, behavior });
  };
  bringIntoView('instant');

  /** When the bar has arrived, it belongs to its new tab. */
  const settle = () => {
    for (const tab of tabs) tab.removeAttribute('aria-current');
    current?.setAttribute('aria-current', getPath(current.href) === getPath(address) ? 'page' : 'true');
    shown?.append(bar);
    bar.hidden = !shown;
    for (const animation of running) animation.cancel();
    running = [];
  };

  /** Sends the grey bar to a tab, or back under the orange one. */
  const showHint = async (tab) => {
    if (tab === hinted) return;
    const from = hint.hidden ? (shown ? getPlace(shown) : toPoint(getPlace(tab))) : getPlace(hint);
    hinted = tab;
    hint.hidden = false;
    const goal = tab ?? shown;
    goal?.prepend(hint); // so that it stays with its tab, also while that one comes in after a reload
    const movement = goal ? stretch(hint, from, getPlace(goal), 1.4) : stretch(hint, from, toPoint(from));
    hintMovement?.cancel();
    hintMovement = movement;
    if (tab) return;
    try {
      await movement.finished;
      hint.hidden = true;
    } catch {
      // the mouse is back
    }
  };
  nav.addEventListener('pointerover', (event) => {
    const tab = event.target.closest('li > a, .dropdown-button');
    if (tab && event.pointerType === 'mouse') showHint(tab);
  });
  nav.addEventListener('pointerleave', () => showHint());

  const move = () => {
    const next = opened ?? current;
    if (next === shown) {
      if (!running.length) settle();
      return;
    }
    shown = next;
    const from = bar.hidden ? toPoint(getPlace(next)) : getPlace(bar);
    const to = next ? getPlace(next) : toPoint(from);
    const greys = places.map(getGrey);
    if (opened) opened.append(bar); // on narrow screens it lies above the tabs
    bar.hidden = false;
    const movements = [stretch(bar, from, to)];
    // the more tabs are still grey, the faster they close
    const closing = places.filter((tab, index) => tab !== next && greys[index]).length;
    for (const [index, tab] of places.entries()) {
      if (tab !== next && !greys[index]) continue;
      const timing = tab === next ? { delay: getDuration(from, to) * 0.2, duration: 220, easing: 'cubic-bezier(0.2, 0.8, 0.3, 1)' } : { duration: 140 / closing, easing: closing > 1 ? 'ease-out' : 'ease-in' };
      movements.push(tab.animate({ backgroundSize: [`100% ${greys[index]}%`, `100% ${tab === next ? 100 : 0}%`] }, { ...timing, ...(isStill() && { delay: 0, duration: 0 }), fill: 'both' }));
    }
    for (const animation of running) animation.cancel();
    running = movements;
    if (!opened) bringIntoView(isStill() ? 'instant' : 'smooth');
    Promise.all(movements.map((animation) => animation.finished)).then(settle, () => {}); // another click was faster
  };
  if (opened) settle();
  // it doesn't bubble
  nav.addEventListener('beforetoggle', ({ target, newState }) => {
    opened = newState === 'open' ? target.previousElementSibling : null;
    move();
  }, true);

  return (url) => {
    address = url;
    const path = getPath(url);
    current = tabs.find((tab) => path === getPath(tab.href) || path.startsWith(`${getPath(tab.href)}/`));
    move();
  };
}

/** Whether the content of this address can be exchanged: our own pages, in the language that is shown. */
const isPage = ({ origin, pathname }) =>
  origin === location.origin && getLanguage(pathname) === getLanguage(location.pathname) && !/\.|^\/(admin|crash|files|sync)(\/|$)/.test(pathname);
/** What is different on each page. */
const readPage = (page) => ({
  isNew: true,
  title: page.title,
  main: page.querySelector('main'),
  footer: page.querySelector('.site-footer'),
  languages: [...page.querySelectorAll('.languages a')].map((link) => link.getAttribute('href')),
  canonical: page.querySelector('link[rel=canonical]')?.href,
  scripts: [...page.querySelectorAll('script[type=module][src]')].map((script) => new URL(script.getAttribute('src'), location).href),
});
/** The names of these files change with every new version of the website. Extensions of the browser add their own, which don't count. */
const getVersion = (page) => [...page.querySelectorAll('link[rel=stylesheet][href^="/"], script[src^="/"]:not([type=module])')].map((part) => part.getAttribute('href') ?? part.getAttribute('src')).join();
const showPage = (page) => {
  document.documentElement.dataset.moved = ''; // the bar of the translation doesn't fill again (TranslationNote.css)
  // its movement stopped when its page was left
  page.main.querySelector('.hero-scene.leaving')?.replaceWith(untouched.cloneNode(true));
  document.querySelector('main').replaceWith(page.main);
  document.querySelector('.site-footer').replaceWith(page.footer);
  document.title = page.title;
  for (const [index, link] of document.querySelectorAll('.languages a').entries()) link.setAttribute('href', page.languages[index]);
  const canonical = document.querySelector('link[rel=canonical]');
  if (canonical && page.canonical) canonical.href = page.canonical;
  // what was built up before stays: CSS animations start again when their element comes back
  if (!page.isNew) for (const animation of page.main.getAnimations({ subtree: true })) if (animation.animationName) animation.currentTime = 10_000;
  dispatchEvent(new CustomEvent('page', { detail: page.isNew }));
  page.isNew = false;
  for (const script of page.scripts) import(script).then(() => dispatchEvent(new CustomEvent('page')));
  page.main.animate({ opacity: [0.4, 1] }, { duration: 140, easing: 'ease-out' });
};

// From page to page without loading everything again: only the content is fetched and exchanged. A page that was open before
// comes back as it was left, with everything in it, until the browser really reloads. Browsers without the Navigation API
// load every page, and so does everybody who changes the language, because My Kobyte and the brand page only read it once.
document.addEventListener('DOMContentLoaded', () => {
  const { navigation } = window;
  if (!navigation) return;
  const version = getVersion(document);
  const pages = new Map([[location.pathname, Promise.resolve({ ...readPage(document), isNew: false })]]);
  let shown = location.pathname;

  const fetchPage = async (path) => {
    const page = new DOMParser().parseFromString(await (await fetch(path)).text(), 'text/html');
    if (!page.querySelector('main#content') || getVersion(page) !== version) throw new Error(`${path} has to be loaded`);
    return readPage(page);
  };
  const load = (path) => {
    if (!pages.has(path)) {
      const page = fetchPage(path);
      pages.set(path, page);
      page.catch(() => pages.delete(path));
    }
    return pages.get(path);
  };

  const selectTab = setUpTabs();
  navigation.addEventListener('navigate', (event) => {
    const url = new URL(event.destination.url);
    if (byLogo || !event.canIntercept || event.hashChange || event.downloadRequest !== null || event.formData || event.navigationType === 'reload' || !isPage(url)) return;
    selectTab(url.href);
    event.intercept({
      focusReset: 'manual',
      async handler() {
        try {
          const page = await load(url.pathname);
          if (event.signal.aborted) return; // another click was faster
          if (url.pathname !== shown) showPage(page);
          shown = url.pathname;
          page.main.focus({ preventScroll: true });
        } catch {
          // no connection, or a new version of the website: the address is the new one already, so load it for real
          if (!event.signal.aborted) location.reload();
        }
      },
    });
  });

  // it is there at once when it already loads while the mouse is on its way to the click
  document.addEventListener('pointerover', (event) => {
    const link = event.target.closest?.('a[href]');
    if (link && !link.download && isPage(link)) load(link.pathname).catch(() => {});
  });
});

// Firefox can't tie an animation to scrolling yet, so there Header.css gets told how far the header is with getting smaller.
const shrinkHeader = () => {
  const rem = parseFloat(getComputedStyle(document.documentElement).fontSize);
  const share = (from, way) => Math.min(Math.max((scrollY / rem - from) / way, 0), 1);
  // also the one in the copy that is there while the colours change
  for (const header of document.querySelectorAll('.site-header')) {
    const [from, way] = ['--from', '--way'].map((name) => parseFloat(getComputedStyle(header).getPropertyValue(name)));
    header.style.setProperty('--shrunk', share(from, way));
    header.style.setProperty('--faded', share(0, 4));
  }
};
if (!CSS.supports('animation-timeline: scroll()')) {
  for (const type of ['scroll', 'resize', 'DOMContentLoaded', 'pageshow']) addEventListener(type, shrinkHeader, { passive: true });
}

// The page's own scrollbar. The browser's can't be drawn over, so it would only change its colours
// when the waves of the new ones are through. Everything still scrolls by itself, this only shows it and can be dragged.
const ownScrollbar = matchMedia('(forced-colors: none)').matches && CSS.supports('scrollbar-width', 'none');
document.documentElement.toggleAttribute('data-scrollbar', ownScrollbar);
const addScrollbar = () => {
  if (!ownScrollbar || document.querySelector('.scrollbar')) return;
  const root = document.documentElement;
  const track = Object.assign(document.createElement('div'), { className: 'scrollbar' });
  track.setAttribute('aria-hidden', 'true');
  // only for the mouse, keys scroll by themselves
  track.innerHTML = '<button type="button" tabindex="-1"></button><span></span><button type="button" tabindex="-1"></button>';
  const [up, thumb] = track.children;
  document.body.append(track);
  const getWay = () => root.scrollHeight - innerHeight;
  const update = () => {
    // also the one in the copy that is there while the colours change. base.css makes a place of these two parts.
    for (const { style, parentElement } of document.querySelectorAll('.scrollbar > span')) {
      parentElement.hidden = getWay() <= 0;
      style.setProperty('--size', innerHeight / root.scrollHeight);
      style.setProperty('--at', Math.min(Math.max(scrollY / Math.max(getWay(), 1), 0), 1));
    }
  };
  let grip = null; // where the thumb is held
  // on touch screens it is only there for a while after scrolling
  let hiding;
  const wake = () => {
    track.toggleAttribute('data-awake', true);
    clearTimeout(hiding);
    hiding = setTimeout(() => grip === null && track.removeAttribute('data-awake'), 1400);
  };
  addEventListener('scroll', () => {
    update();
    wake();
  }, { passive: true });
  addEventListener('resize', update);
  new ResizeObserver(update).observe(document.body);
  update();

  let pushing; // while a button is held
  const drag = ({ clientY }) => {
    if (grip === null) return;
    const end = up.offsetHeight;
    scrollTo({ top: ((clientY - grip - end) / (innerHeight - 2 * end - thumb.offsetHeight)) * getWay(), behavior: 'instant' });
  };
  /** One step at once, and on and on if the button is held. */
  const push = (direction) => {
    scrollBy({ top: direction * 100, behavior: wantsStill.matches ? 'instant' : 'smooth' });
    let last;
    const go = (now) => {
      scrollBy({ top: direction * (now - (last ?? now)) * 1.2, behavior: 'instant' });
      last = now;
      pushing = requestAnimationFrame(go);
    };
    pushing = setTimeout(() => (pushing = requestAnimationFrame(go)), 350);
  };
  const release = () => {
    grip = null;
    track.removeAttribute('data-held');
    clearTimeout(pushing);
    cancelAnimationFrame(pushing);
    wake();
  };
  track.addEventListener('pointerdown', (event) => {
    if (event.button) return;
    release();
    track.setPointerCapture(event.pointerId);
    // only the height counts, because the place to click is wider than what is drawn
    const { clientY: y } = event;
    if (y < up.offsetHeight) return push(-1);
    if (y > innerHeight - up.offsetHeight) return push(1);
    track.toggleAttribute('data-held', true);
    const { top, bottom } = thumb.getBoundingClientRect();
    // beside the thumb, it jumps there first
    grip = y >= top && y <= bottom ? y - top : thumb.offsetHeight / 2;
    drag(event);
  });
  track.addEventListener('pointermove', drag);
  track.addEventListener('lostpointercapture', release);
  track.addEventListener('mousedown', (event) => event.preventDefault()); // or it would select text
};
whenThere(addScrollbar);

/** How long the title of the home page takes, and the logo after it (BlockShow.css). */
const titleTime = 1400;
const logoTime = 2230;
/** What the title and the logo of the home page do. */
const getBuilding = () => [...document.querySelectorAll('.hero h1, .hero-scene')].flatMap((part) => part.getAnimations({ subtree: true })).filter(({ animationName }) => animationName);
/** How far the title is, while its letters fly in. It can be in the middle of that while the old logo still falls. */
const getTitle = () => document.querySelector('.hero h1 canvas')?.getAnimations().find(({ animationName }) => animationName === 'appear-block')?.currentTime ?? null;
/** How the logo stands. */
const getLogo = () => {
  const block = document.querySelector('.hero-scene:not(.leaving) .block-last');
  const animation = block?.getAnimations().find(({ animationName }) => /^(float|fall)-block$/.test(animationName));
  if (!animation) return null;
  const isFalling = animation.animationName === 'fall-block';
  // as if it had started together with the title
  const time = Math.max(0, Number(animation.currentTime) - animation.effect.getTiming().delay + titleTime + logoTime);
  const isBuilt = isFalling || time > titleTime + logoTime || block.closest('.waking') !== null;
  // on a page in another language it just stands there
  const now = isFalling || block.closest('.waking') ? 10_000 : time;
  return { isBuilt, now, time: isFalling || !isBuilt ? time : 0, height: getComputedStyle(block).translate.split(' ')[1] ?? '0px' };
};

// A reload shows that everything is new: what is on the screen falls out and comes in again from above, one after the other,
// like the blocks of the logo. Another language does the same in a fraction of the time, and only with what has a language:
// the old texts fall on the old page, the new ones come on the new page, which is hidden until then (Header.css).
const take = (name) => {
  try {
    const saved = JSON.parse(sessionStorage.getItem(name));
    sessionStorage.removeItem(name);
    return saved?.path === location.pathname ? saved : null;
  } catch {
    return null; // storage is blocked: the page then opens like any other
  }
};
const arrival = take('language');
/** From a click on our logo on another page, which looks like a reload of the home page. */
const logoClick = take('logo');
const cameBy = arrival ? 'language' : logoClick || performance.getEntriesByType('navigation')[0]?.type === 'reload' ? 'reload' : null;
document.documentElement.toggleAttribute('data-arriving', cameBy === 'language');
// The glowing surface of the home page is drawn a moment after the page is there (src/homeGlow.ts). Until then, a picture shows how
// it was before the reload.
const glow = (() => {
  if (!cameBy) return null;
  try {
    const saved = JSON.parse(sessionStorage.getItem('glow'));
    if (!saved) return null;
    // pictures, or how to draw them (toRecipe in src/homeGlow.ts), which needs no time to load
    const pictures = saved.pictures.map((picture) => (typeof picture === 'string' ? Object.assign(new Image(), { src: picture }) : picture));
    return { ...saved, pictures, sources: saved.pictures, isLoaded: Promise.allSettled(pictures.map((picture) => picture.decode?.())) };
  } catch {
    return null; // storage is blocked
  }
})();
const getGlow = () => ['.hero h1 canvas', '.hero-scene canvas'].map((name) => document.querySelector(name));
/** The colours it is drawn in now, as src/homeGlow.ts notes them after the size. */
const getGlowLook = () => {
  const svg = document.querySelector('.hero h1 svg');
  return [getComputedStyle(svg.querySelector('[fill-rule]')).fill, ...[...svg.querySelectorAll('stop')].map((stop) => getComputedStyle(stop).stopColor)].join();
};
/** LibreWolf and others give back random pixels when a page reads a picture (canRead in src/brand3d/layers.ts). */
const canRead = () => {
  const context = Object.assign(document.createElement('canvas'), { width: 1, height: 1 }).getContext('2d');
  context.fillStyle = '#f57900';
  context.fillRect(0, 0, 1, 1);
  return context.getImageData(0, 0, 1, 1).data.every((value, index) => Math.abs(value - [245, 121, 0, 255][index]) < 8);
};
const saveGlow = () => {
  const canvases = getGlow();
  // on other pages it stays, because our logo there leads back
  if (!canvases[0]) return;
  try {
    sessionStorage.removeItem('glow');
    if (!canvases[0].dataset.drawn) return;
    // without a graphics card, src/homeGlow.ts knows how it has drawn them, or it had no time yet since the last reload
    const isReadable = canRead();
    const pictures = canvases.map((canvas, index) => canvas.toRecipe?.() ?? (isReadable ? canvas.toDataURL('image/webp', 0.9) : (glow?.sources[index] ?? '')));
    const isOld = glow && pictures[1] === glow.sources[1];
    const height = isOld ? glow.height : parseFloat(getLogo()?.height ?? 0);
    sessionStorage.setItem('glow', JSON.stringify({ look: canvases[0].dataset.drawn.split(',').slice(2).join(), height, pictures }));
    return pictures;
  } catch {
    // no room for it, or storage is blocked
  }
};
/** Reads a BMP with 256 colours (`write` in src/brand3d/still.ts) without waiting for the browser to load it. */
const readTile = (address) => {
  const bytes = Uint8Array.from(atob(address.split(',')[1]), (letter) => letter.charCodeAt(0));
  const view = new DataView(bytes.buffer);
  const [start, size] = [view.getInt32(10, true), view.getInt32(18, true)];
  const image = new ImageData(size, size);
  const pixels = new DataView(image.data.buffer);
  // blue, green, red, nothing: turned round, with nothing as 255, it is what the canvas wants
  const colours = Array.from({ length: 256 }, (_, index) => ((view.getUint32(54 + 4 * index, true) << 8) | 255) >>> 0);
  for (let index = 0; index < size * size; index++) pixels.setUint32(4 * index, colours[bytes[start + index]]);
  const tile = Object.assign(document.createElement('canvas'), { width: size, height: size });
  tile.getContext('2d').putImageData(image, 0, 0);
  return tile;
};
/** Draws what src/homeGlow.ts has kept, `up` units higher or lower. */
const drawRecipe = (canvas, { view, move, opacity, tiles, parts }, up) => {
  const context = canvas.getContext('2d');
  const scale = canvas.height / view[3];
  context.setTransform(scale, 0, 0, scale, -view[0] * scale, (move + up - view[1]) * scale);
  const pieces = tiles.map(readTile);
  for (const { path, tile, matrix, colour, shine, alpha = 1, wide } of parts) {
    const shape = new Path2D(path);
    let style = colour;
    if (tile !== undefined) {
      style = context.createPattern(pieces[tile], 'repeat');
      style.setTransform(new DOMMatrix(matrix).scale(1 / pieces[tile].width));
    } else if (shine) {
      style = context.createLinearGradient(0, shine[0], 0, shine[1]);
      style.addColorStop(0, 'rgb(255 255 255 / 22%)');
      style.addColorStop(1, 'rgb(255 255 255 / 0%)');
    }
    context.globalAlpha = opacity * alpha;
    if (wide) {
      context.save();
      context.clip(shape, 'evenodd');
      Object.assign(context, { strokeStyle: style, lineWidth: wide }).stroke(shape);
      context.restore();
    } else {
      context.fillStyle = style;
      // oxlint-disable-next-line unicorn/no-array-fill-with-reference-type -- a canvas, not an array
      context.fill(shape, 'evenodd');
    }
  }
  context.setTransform(1, 0, 0, 1, 0, 0);
  context.globalAlpha = 1;
};
/** Whether nothing is in there yet, neither from src/homeGlow.ts nor from drawGlow. */
const isEmpty = (canvas) => canvas && !canvas.dataset.drawn && !(canvas.dataset.reached > 0) && !('old' in canvas.dataset);
/** Draws it as it was, with the block at this height. */
const drawGlow = (height = '0px') => {
  const canvases = getGlow();
  if (!glow || !canvases.some(isEmpty) || document.documentElement.dataset.surface === 'clean' || glow.look !== getGlowLook()) return;
  for (const [index, canvas] of canvases.entries()) {
    const picture = glow.pictures[index];
    const { naturalWidth: width = picture.width, naturalHeight: tall = picture.height } = picture;
    if (!width || !isEmpty(canvas)) continue;
    Object.assign(canvas, { width, height: tall });
    const up = index ? parseFloat(height) - glow.height : 0;
    if (picture.parts) drawRecipe(canvas, picture, up);
    else canvas.getContext('2d').drawImage(picture, 0, (up * tall) / 194); // the logo is 194 units high
    canvas.style.setProperty('--scale', canvas.clientHeight / 194);
    if (index) canvas.dataset.old = '';
    else canvas.dataset.drawn = `0,0,${glow.look}`; // drawn again as soon as that is possible
  }
};
/** The same as soon as the pictures are loaded. */
const showGlow = async (height) => {
  await glow?.isLoaded;
  drawGlow(height);
};
/** A part of the page in pieces, and when the turn of each is. Boxes that are large come piece by piece. */
const split = (element) => {
  // hidden, this note has no height, only the small link in it
  if (element.matches('[data-hide-note] .translation-note')) return split(element.querySelector('.show'));
  const { top, bottom, left, height, width } = element.getBoundingClientRect();
  // the list of the documentation is only scrolled later (src/docs/client.ts)
  const isOutside = (bottom < 0 || top > innerHeight) && !element.closest('.docs-side');
  if (!width || !height || isOutside || element.matches('.hero-scene, [aria-hidden]')) return [];
  const isBox = element.matches('main, header, footer, div, section, article, aside, nav, ul, ol, form') && element.children.length > 0;
  if (isBox && (height > innerHeight * 0.3 || element.matches('main, header, header *, footer'))) return [...element.children].flatMap(split);
  return [{ element, delay: (Math.min(Math.max(top, 0) / innerHeight, 1)) * 350 + (left / innerWidth) * 150 }];
};
/** What is on the screen. */
const getItems = (page = document) => [...page.querySelectorAll('body > :is(.site-header, main, .site-footer)')].flatMap(split);
// for people who want less movement, everything only fades
const [stands, below, above] = ['0 0', '0 2.5rem', '0 -2.5rem'].map((translate, index) => ({ opacity: index ? 0 : 1, translate: wantsStill.matches ? '0 0' : translate }));
const fallEasing = 'cubic-bezier(0.5, 0, 0.9, 0.5)';
const comeEasing = 'cubic-bezier(0.2, 0.9, 0.3, 1)';
/**
 * What only appears while the page comes in, like My Kobyte or the number of downloads, comes in with it.
 * `moving` is what does already, `start` when the first of it is seen, `pace` how fast one comes after the other.
 */
const takeAlong = (moving, start, pace, duration) => {
  const known = new Set(moving);
  const add = (element) => {
    if (!element.isConnected || element.closest('.hero-scene')) return;
    for (let part = element; part; part = part.parentElement) if (known.has(part)) return;
    if ([...known].some((part) => element.contains(part))) return [...element.children].forEach(add);
    for (const item of split(element)) {
      known.add(item.element);
      item.element.animate([above, stands], { duration, delay: Math.max(start + item.delay * pace - performance.now(), 0), easing: comeEasing, fill: 'backwards' });
    }
  };
  const watcher = new MutationObserver((changes) => {
    for (const { type, target, addedNodes } of changes) for (const node of type === 'attributes' ? [target] : addedNodes) if (node.nodeType === Node.ELEMENT_NODE) add(node);
  });
  watcher.observe(document.querySelector('main'), { subtree: true, childList: true, attributeFilter: ['hidden'] });
  setTimeout(() => watcher.disconnect(), 1500);
};
const getTexts = () => getItems().filter(({ element }) => !element.matches('.brand, .theme-switch, li:has(> .languages)'));
const getFlag = () => ({ element: document.querySelector('.languages .dropdown-button .emoji'), delay: 100 });

/** The texts and the headings of a page. All languages have them in the same order, and at least as many headings. */
const getMarks = () => ['h1, h2, h3, h4, p, li, dt, dd, tr, summary, label, pre', 'h1, h2, h3'].map((kinds) => [...document.querySelectorAll(`main :is(${kinds}):not(nav *, .translation-note *)`)]);
/** Where it is on the screen once nothing moves any more. */
const getTop = (element) => {
  let { top } = element.getBoundingClientRect();
  for (let part = element; part; part = part.parentElement) top -= parseFloat(getComputedStyle(part).translate.split(' ')[1]) || 0;
  return top;
};
/** Whether it stays where it is while the page scrolls, like the switches of the brand page. */
const isSticky = (element) => element.closest('main > *') !== element && (getComputedStyle(element).position === 'sticky' || isSticky(element.parentElement));
/** What My Kobyte only fills later. It gets its height at once, so that nothing jumps when it is there. */
const lateParts = ['manager', 'colours'];
/** Where the page is scrolled to: by the first text below the header, because the other language is longer or shorter. */
const getScroll = () => {
  const edge = document.querySelector('.site-header').getBoundingClientRect().bottom;
  const marks = getMarks().map((all) => {
    const index = all.findIndex((mark) => mark.getClientRects().length > 0 && getTop(mark) >= edge && !isSticky(mark));
    return { count: all.length, index, top: index < 0 ? 0 : getTop(all[index]) };
  });
  // the number of downloads (src/downloads.ts)
  const { total } = document.getElementById('download-count')?.dataset ?? {};
  return { y: scrollY, marks, total, heights: lateParts.map((id) => document.getElementById(id)?.getBoundingClientRect().height ?? 0) };
};
/** Goes there, and stays there until all of the page has come in or somebody scrolls. */
const restoreScroll = ({ y, marks, heights, total }) => {
  const downloads = document.getElementById('download-count');
  if (downloads && total) {
    downloads.querySelector('strong').textContent = Number(total).toLocaleString(document.documentElement.lang);
    downloads.style.visibility = 'visible';
  }
  const late = lateParts.map((id) => document.getElementById(id));
  for (const [index, part] of late.entries()) if (part && heights?.[index]) part.style.minBlockSize = `${heights[index]}px`;
  setTimeout(() => late.forEach((part) => part?.style.removeProperty('min-block-size')), 1500);
  if (!y) return;
  const go = () => {
    const now = getMarks();
    const same = marks.findIndex(({ count, index }, kind) => index >= 0 && now[kind].length === count);
    const top = same < 0 ? y : scrollY + getTop(now[same][marks[same].index]) - marks[same].top;
    if (Math.abs(top - scrollY) > 0.5) scrollTo({ top, behavior: 'instant' });
  };
  go();
  const growing = new ResizeObserver(go);
  growing.observe(document.body);
  const stop = () => growing.disconnect();
  for (const type of ['wheel', 'touchstart', 'pointerdown', 'keydown']) addEventListener(type, stop, { once: true, passive: true });
  window.navigation?.addEventListener('navigate', stop, { once: true });
  setTimeout(stop, 1500);
};
/** The orange behind the chosen language moves on to the other one. */
const slideChoice = (from, to) => {
  const { height, top } = from.getBoundingClientRect();
  const { accent, ink, onAccent } = Object.fromEntries(['accent', 'ink', 'on-accent'].map((name) => [name.replace('-a', 'A'), getComputedStyle(from).getPropertyValue(`--${name}`)]));
  const side = to.getBoundingClientRect().top > top ? 1 : -1;
  const fill = (part) => `inset 0 ${part * height}px ${accent}`;
  const timing = { duration: 150, easing: 'cubic-bezier(0.3, 0, 0.2, 1)', fill: 'both' };
  const backgroundColor = ['transparent', 'transparent'];
  return [
    from.animate({ backgroundColor, boxShadow: [fill(-side), fill(0)], color: [onAccent, ink] }, timing),
    to.animate({ backgroundColor, boxShadow: [fill(0), fill(side)], color: [ink, onAccent] }, timing),
  ];
};
// A new version of the website should feel like one wipe: the page as it looked before the reload falls out, and the new one comes
// in behind it. For that, a page that is left keeps a copy of itself with its styles, which only a reload with other styles shows.
const saveLook = (pictures = []) => {
  // My Kobyte has things of the user in it, so it isn't written down
  if (document.getElementById('manager')) return;
  try {
    const copy = document.documentElement.cloneNode(true);
    const [fields, twins] = [document, copy].map((page) => page.querySelectorAll('input'));
    for (const [index, field] of fields.entries()) if (twins[index]) twins[index].toggleAttribute('checked', field.checked);
    for (const part of copy.querySelectorAll('.look, .old-page, .block-surface, script, head > *')) part.remove();
    // without scripts, a canvas stays empty
    for (const [index, name] of ['.hero h1 canvas', '.hero-scene canvas'].entries()) {
      const address = pictures[index]?.toAddress?.() ?? pictures[index];
      if (address && typeof address === 'string') copy.querySelector(name).style.background = `url("${address}")`;
    }
    const styles = [...document.styleSheets].map((sheet) => [...sheet.cssRules].map((rule) => rule.cssText).join('\n')).join('\n').replaceAll('(scripting: none)', '(width < 0)').replaceAll('font-display: optional', 'font-display: block');
    copy.querySelector('head').append(Object.assign(document.createElement('style'), { textContent: styles }));
    sessionStorage.setItem('look', JSON.stringify({ path: location.pathname, version: getVersion(document), html: `<!doctype html>${copy.outerHTML}` }));
  } catch {
    // no room for it, or storage is blocked
  }
};
/** Whether the browser waits for the footer before it draws anything (index.html). Firefox doesn't. */
const canWait = 'blocking' in HTMLLinkElement.prototype;
/** Lays the old page over the new one if that looks different now. Gives its document, or nothing. */
const showOldPage = async () => {
  const saved = take('look');
  if (!saved || saved.version === getVersion(document)) return null;
  const { body } = document;
  // Until the old page is there, nothing is drawn, so the browser leaves on the screen what was there. Firefox would draw an empty
  // page, so there the new one stands until then.
  if (canWait) body.style.opacity = 0;
  const frame = Object.assign(document.createElement('iframe'), { className: 'old-page', inert: true, tabIndex: -1, srcdoc: saved.html });
  frame.setAttribute('sandbox', 'allow-same-origin'); // no scripts
  frame.setAttribute('aria-hidden', 'true');
  frame.style.cssText = 'position:fixed;inset:0;z-index:2147483647;inline-size:100%;block-size:100%;border:0;pointer-events:none;visibility:hidden';
  const load = new Promise((done) => frame.addEventListener('load', done)).then(() => Promise.allSettled([...frame.contentDocument.fonts].map((font) => font.load())));
  document.documentElement.append(frame);
  const isThere = await Promise.race([load, new Promise((done) => setTimeout(done, 1000))]);
  const page = frame.contentDocument;
  if (!isThere || !page?.body) return hideOldPage();
  frame.contentWindow.scrollTo({ top: before?.scroll?.y ?? 0, behavior: 'instant' });
  // as large as they were drawn, like object-fit in Home.css
  for (const canvas of page.querySelectorAll('.hero canvas')) Object.assign(canvas.style, { backgroundPosition: 'center', backgroundSize: 'contain', backgroundRepeat: 'no-repeat' });
  // everything had come to rest there, or stops where it was
  const currentTime = before?.logo?.isBuilt === false ? before.logo.time : 10_000;
  for (const animation of page.getAnimations()) if (animation.animationName && animation.timeline === page.timeline) Object.assign(animation, { currentTime }).pause();
  // but the block was floating, and the picture of its surface shows it at that height
  const block = page.querySelector('.block-last');
  if (block && before?.logo) {
    for (const animation of block.getAnimations()) if (animation.animationName === 'float-block') animation.cancel();
    block.style.translate = `0 ${before.logo.height}`;
  }
  // only now, because Firefox draws all steps before
  frame.style.removeProperty('visibility');
  body.style.removeProperty('opacity');
  return page;
};
/** Without it, the new page just comes in as always. */
const hideOldPage = () => {
  document.querySelector('.old-page')?.remove();
  document.body.style.removeProperty('opacity');
};
/** Takes it away from top to bottom, right behind what falls out of it. */
const wipe = async (page) => {
  const frame = page.defaultView.frameElement;
  if (!wantsStill.matches) {
    for (const { element, delay } of getItems(page)) element.animate([{ ...stands, easing: fallEasing }, below], { duration: 270, delay, fill: 'both' });
    Object.assign(frame.style, { maskImage: 'linear-gradient(168deg, transparent 38%, #000 62%)', maskSize: '100% 300%' });
  }
  const frames = wantsStill.matches ? { opacity: [1, 0] } : { maskPosition: ['0 100%', '0 0'] };
  await frame.animate(frames, { duration: wantsStill.matches ? 300 : 620, delay: wantsStill.matches ? 0 : 120, fill: 'both' }).finished;
  frame.remove();
};

/** How the page was when it was reloaded. Another reload before it is like that again must not write over it. */
const before = cameBy === 'reload' ? (logoClick ?? take('before')) : null;
// Firefox draws the page while it still comes in, so the glowing surface is drawn as soon as its places are there, or the clean block
// would flash up.
if (glow && !canWait) {
  // right before every picture the browser shows: doing it for every part that arrives holds up the rest of the page
  const drawEarly = () => {
    drawGlow((before ?? arrival)?.logo?.height);
    if (!document.getElementById('footer')) requestAnimationFrame(drawEarly);
  };
  requestAnimationFrame(drawEarly);
}
// restoreScroll does it. The browser goes by where a text is on the screen, and while they fall, the page could move by some pixels.
if (before?.scroll) {
  history.scrollRestoration = 'manual';
  addEventListener('load', () => setTimeout(() => (history.scrollRestoration = 'auto')), { once: true });
}
let isRestored = cameBy !== 'reload';
let falling = [];
/** The page as it looked before a new version of the website. */
let oldPage = null;
const isReady = new Promise((done) => whenThere(() => done(cameBy === 'reload' ? showOldPage().catch(hideOldPage) : null)));
/** When the title is there again. The logo waits for that. */
let titleDone = 0;
/** If the title and the logo were only being built, that goes on. Otherwise the old title falls too, and is built again. */
const titleBefore = before?.title ?? null;
let isBuilding = before?.logo?.isBuilt === false || titleBefore !== null;
document.documentElement.toggleAttribute('data-old-title', cameBy === 'reload' && !isBuilding && !wantsStill.matches);
const isTitle = ({ element }) => !wantsStill.matches && element.matches('.hero h1');
const land = () => document.documentElement.removeAttribute('data-old-title');
whenThere(async () => {
  if (cameBy !== 'reload') return;
  // the browser does it too, but too early for what My Kobyte loads
  if (before?.scroll) restoreScroll(before.scroll);
  else await new Promise(requestAnimationFrame); // the browser is back at the place it was scrolled to
  oldPage = await isReady;
  if (oldPage) {
    // the new page starts from the beginning
    isBuilding = false;
    document.documentElement.toggleAttribute('data-old-title', !wantsStill.matches);
  }
  const old = oldPage ? below : stands; // then the old page falls, and not this one
  const frames = [{ ...old, easing: fallEasing }, { ...below, offset: 0.38, easing: 'steps(1)' }, { ...above, offset: 0.42, easing: comeEasing }, stands];
  const items = getItems();
  falling = items.filter((item) => !isTitle(item)).map(({ element, delay }) => element.animate(frames, { duration: 700, delay, fill: oldPage ? 'backwards' : 'none' }));
  const title = isBuilding ? undefined : items.find(isTitle);
  if (title) {
    const fall = title.element.animate([{ ...old, easing: fallEasing }, below], { duration: 270, delay: title.delay, fill: 'backwards' });
    fall.finished.then(land, land);
    falling.push(fall);
    titleDone = performance.now() + title.delay + 270 - (before?.fallen ?? 0) + titleTime;
    document.querySelector('.hero-scene').style.setProperty('--after', `${titleDone - performance.now()}ms`);
  }
  else {
    land();
    if (titleBefore !== null) titleDone = performance.now() + titleTime - titleBefore;
  }
  takeAlong(items.map(({ element }) => element), performance.now() + 700 * 0.42 - (before?.fallen ?? 0), 1, 700 * 0.58);
  // reloaded in the middle of it: it goes on
  if (before?.fallen) for (const animation of falling) animation.currentTime = before.fallen;
  isRestored = true;
  if (oldPage) void wipe(oldPage);
});
if (cameBy === 'language') {
  const arrive = () => {
    addScrollbar();
    restoreScroll(arrival.scroll);
    const items = [...getTexts(), getFlag()];
    for (const { element, delay } of items) element.animate([above, stands], { duration: 220, delay: delay * 0.2, easing: comeEasing, fill: 'backwards' });
    takeAlong(items.map(({ element }) => element), performance.now(), 0.2, 220);
    // the logo goes on where it was
    const { logo } = arrival;
    if (logo) for (const animation of getBuilding()) animation.currentTime = logo.now;
    showGlow(logo.height);
    // and the choice of the language stays open, with the orange bar
    const button = document.querySelector('.languages > .dropdown-button');
    button.click();
    const bar = document.querySelector('nav .tab-bar');
    if (bar) button.append(bar);
    button.nextElementSibling.getBoundingClientRect(); // without its movement, which is off as long as this is set
    document.documentElement.removeAttribute('data-arriving');
  };
  whenThere(arrive);
}
// Our logos in the header and footer always load the home page again, from its top and with everything that belongs to a
// reload, also from another page.
let byLogo = false; // the navigation above leaves this one to the browser
addEventListener('pageshow', () => {
  byLogo = false; // the browser's "back" can bring this page back as it was left
});
document.addEventListener('click', (event) => {
  const link = event.target.closest('.brand, .footer-logo');
  if (!link || event.button || event.ctrlKey || event.metaKey || event.shiftKey || event.altKey) return;
  event.preventDefault();
  byLogo = true;
  if (getPath(link.href) === getPath(location.href)) {
    scrollTo({ top: 0, behavior: 'instant' });
    location.reload();
    return;
  }
  try {
    sessionStorage.setItem('logo', JSON.stringify({ path: link.pathname, logo: { isBuilt: true, time: 0, height: '0px' } }));
  } catch {
    // see above
  }
  location.href = link.href;
});
let again = [];
document.addEventListener('click', async (event) => {
  const link = event.target.closest('.languages a');
  if (!link || event.button || event.ctrlKey || event.metaKey || event.shiftKey || event.altKey) return;
  event.preventDefault(); // dropdown.js then leaves the choice open
  if (getLanguage(link.pathname) === getLanguage(location.pathname)) {
    // the same language again: the texts move as always, but nothing changes, so the flag stays
    if (again.some(({ playState }) => playState === 'running')) return;
    const frames = [{ ...stands, easing: fallEasing }, { ...below, offset: 0.33, easing: 'steps(1)' }, { ...above, offset: 0.34, easing: comeEasing }, stands];
    again = getTexts().map(({ element, delay }) => element.animate(frames, { duration: 330, delay: delay * 0.2 }));
    return;
  }
  const here = location.href;
  const scroll = getScroll();
  const texts = [...getTexts(), getFlag()].map(({ element, delay }) => element.animate([stands, below], { duration: 110, delay: delay * 0.1, easing: fallEasing, fill: 'both' }));
  if (!wantsStill.matches) texts.push(...slideChoice(link.parentElement.querySelector('[aria-current]'), link));
  const stand = () => {
    for (const animation of texts) animation.cancel();
  };
  // the browser's "back" can bring this page back as it was left
  addEventListener('pageshow', () => {
    stand();
    link.parentElement.hidePopover?.();
  }, { once: true });
  await Promise.allSettled(texts.map((animation) => animation.finished));
  if (location.href === here) {
    try {
      sessionStorage.setItem('language', JSON.stringify({ path: link.pathname, scroll, logo: getLogo() }));
    } catch {
      // see above
    }
    location.href = link.href;
  }
  else stand(); // another click was faster
});

/** Puts a copy of the logo in its place, whose animations start from the beginning, `after` some milliseconds. */
const startAgain = (scene, model, after) => {
  const copy = model.cloneNode(true);
  copy.style.setProperty('--after', `${after}ms`);
  for (const name of ['old', 'reached', 'grey']) delete copy.querySelector('canvas').dataset[name];
  copy.querySelector('.block-surface')?.remove();
  scene.replaceWith(copy);
};

// Reloading the home page goes on like the launcher's loading animation: the logo that stood there falls through the ground
// before it is built up again. If it was only being built, that just continues. The browser keeps how it stood.
(() => {
  const root = document.documentElement;
  const logo = before?.logo;
  if (logo?.isBuilt) {
    root.dataset.reload = '';
    root.style.setProperty('--logo-height', logo.height);
  }
  whenThere(async () => {
    if (!canWait) void showGlow(logo?.height);
    const old = await isReady;
    const scene = document.querySelector('.hero-scene');
    if (canWait && !old) void showGlow(logo?.height);
    // the old logo is on the old page
    if (!logo || !scene || old) return delete root.dataset.reload;
    const animations = scene.getAnimations({ subtree: true });
    for (const animation of getBuilding()) {
      const time = (animation.effect.target.closest('h1') && titleBefore) || logo.time;
      if (time) animation.currentTime = time;
    }
    if (!logo.isBuilt) return;
    try {
      await Promise.all(animations.map((animation) => animation.finished));
      await new Promise((done) => setTimeout(done, 90));
    } catch {
      // another page was opened
    }
    delete root.dataset.reload;
    startAgain(scene, scene, Math.max(0, titleDone - performance.now()));
  });

  addEventListener('pagehide', () => {
    if (!isRestored) return;
    saveLook(saveGlow());
    const fallen = falling.find(({ playState }) => playState === 'running')?.currentTime ?? 0;
    try {
      // not in the entry of the navigation: Firefox forgets that when somebody reloads with F5
      sessionStorage.setItem('before', JSON.stringify({ path: location.pathname, logo: getLogo(), title: getTitle(), scroll: getScroll(), fallen }));
    } catch {
      // storage is blocked: the next page then doesn't know how this one was
    }
  });
})();

// Other websites open in a new tab, so ours stays. Files don't, because their tab would only appear for a moment.
document.addEventListener('click', ({ target }) => {
  const link = target.closest('a[href^="http"]');
  if (link && link.origin !== location.origin && !link.download && !link.pathname.includes('/releases/download/')) link.target = '_blank';
});

/** Whether a text is under the mouse, and not only near it. */
const isOnText = ({ target, clientX: x, clientY: y }) =>
  [...target.childNodes].some((node) => {
    if (node.nodeType !== Node.TEXT_NODE) return false;
    const range = document.createRange();
    range.selectNodeContents(node);
    // with the room between two lines
    return [...range.getClientRects()].some(({ left, right, top, bottom }) => x >= left && x <= right && y >= top - 5 && y <= bottom + 5);
  });

// Two clicks on a text select a word and three a paragraph, as everywhere. Browsers do that on buttons and beside a text
// too, with the nearest one, and with every further click: there, clicking fast selects nothing. Dragging always does.
document.addEventListener('mousedown', (event) => {
  const { target, detail } = event;
  if (target.closest('input, textarea, pre, code')) return;
  // light and dark keep what is selected
  if (target.closest('.hero-scene, .theme-switch') || (detail > 1 && (detail > 3 || target.closest('a, button, label, summary') || !isOnText(event)))) event.preventDefault();
  if (detail > 3 && !target.closest('.theme-switch')) getSelection().removeAllRanges();
});

// A click on the orange block of the home page switches it off, takes the logo apart and builds it up again. Another click
// before that switches it back on. Both start from wherever it is; the movements are in src/components/BlockShow.css.
let untouched;
document.addEventListener('click', async (event) => {
  const block = event.target.closest('.hero-scene .block-last');
  if (!block) return;
  const scene = block.closest('.hero-scene');
  // the blocks are falling into place or flying off
  const blocks = scene.getAnimations({ subtree: true }).filter((animation) => /^(drop|fall)-block$/.test(animation.animationName));
  if (blocks.some((animation) => animation.effect.getComputedTiming().progress !== null)) return;

  // The page changes as little as possible, or fast clicks would stutter: the classes start other animations, from how everything
  // looks now. Only when all of it is over, a copy takes its place, whose animations run from the beginning.
  untouched ??= scene.cloneNode(true);
  const leaving = !scene.classList.contains('leaving');
  const lit = Number(getComputedStyle(scene.querySelector('.block-energy')).getPropertyValue('--awake') || 1);
  const looks = [];
  for (const part of scene.querySelectorAll('.block-last polygon')) looks.push([part, '--now', getComputedStyle(part).fill]);
  const isFirst = !scene.matches('.leaving, .waking');
  for (const part of scene.querySelectorAll('.block-glow, .block-shine')) {
    const look = getComputedStyle(part);
    looks.push([part, '--extra', look.opacity - look.getPropertyValue('--weak') * look.getPropertyValue('--awake')]);
    if (isFirst) looks.push([part, 'transform', look.transform]);
  }
  // the other lights only have to go out once
  for (const part of isFirst ? scene.querySelectorAll('.block-beam, .block-spark, .ground-wave path') : []) {
    const { opacity, transform } = getComputedStyle(part);
    looks.push([part, '--shown', opacity], [part, 'transform', transform]);
  }

  // A moving block doesn't stop dead: it slows down for 0.3 s first. 22px is the ground.
  const height = () => parseFloat(getComputedStyle(block).translate.split(' ')[1]) || 0;
  const now = height();
  const movement = block.getAnimations().find((animation) => /launch|float|sink|wake/.test(animation.animationName));
  if (movement) movement.currentTime -= 20;
  looks.push([scene, '--lit', lit], [scene, '--wait', lit ? '0s' : '0.15s'], [scene, '--height', `${now}px`]);
  looks.push([scene, '--coast', `${Math.min(22, now + ((now - height()) / 20) * 150)}px`]);

  for (const [part, name, value] of looks) part.style.setProperty(name, value);
  scene.className = `hero-scene ${leaving ? 'leaving' : 'waking'}`;
  if (!leaving) return;
  try {
    await Promise.all(scene.getAnimations({ subtree: true }).map((animation) => animation.finished));
  } catch {
    // switched back on
    return;
  }
  setTimeout(() => startAgain(scene, untouched, 0), 1130);
});

// Nobody sees the logo float when it is scrolled away, so it doesn't cost anything then.
const watching = new IntersectionObserver((entries) => {
  for (const { target, isIntersecting } of entries) target.toggleAttribute('data-away', !isIntersecting);
});
const watchLogo = () => {
  watching.disconnect();
  const scene = document.querySelector('.hero-scene');
  if (scene) watching.observe(scene.parentElement);
};
addEventListener('DOMContentLoaded', watchLogo);
addEventListener('page', watchLogo);
