// What the documentation can do with JavaScript: search, copy, show where you are and enlarge pictures. The search runs
// here in the browser, so nobody learns what somebody looks for.
import { type Entry, search, simple } from './search';

const lists = new Map<string, Promise<Entry[]>>();
const load = (address: string) => {
  let list = lists.get(address);
  if (!list) {
    list = fetch(address).then((response) => {
      if (!response.ok) throw new Error(`${address} answered ${response.status}`);
      return response.json() as Promise<Entry[]>;
    });
    lists.set(address, list);
    list.catch(() => lists.delete(address));
  }
  return list;
};

/** The text with the found words marked. If it is long, only the part around the first one. */
const mark = (text: string, query: string, isLong = false) => {
  const words = simple(query).split(/\s+/).filter(Boolean);
  const first = Math.min(...words.map((word) => simple(text).indexOf(word)).filter((at) => at >= 0));
  // words at the ends stay whole
  const from = isLong && first > 60 && first !== Infinity ? text.indexOf(' ', first - 50) + 1 : 0;
  const part = isLong && text.length > from + 150 ? text.slice(from, text.lastIndexOf(' ', from + 150)) : text.slice(from);
  const line = document.createElement('span');
  if (from > 0) line.append('… ');
  let at = 0;
  const small = simple(part);
  while (at < part.length) {
    const next = words.map((word) => ({ word, at: small.indexOf(word, at) })).filter((found) => found.at >= 0).toSorted((a, b) => a.at - b.at || b.word.length - a.word.length)[0];
    if (!next) break;
    line.append(part.slice(at, next.at), Object.assign(document.createElement('mark'), { textContent: part.slice(next.at, next.at + next.word.length) }));
    at = next.at + next.word.length;
  }
  line.append(part.slice(at));
  if (from + part.length < text.length) line.append(' …');
  return line;
};

const getSearch = () => document.querySelector<HTMLDialogElement>('main .docs-search');
const openSearch = () => {
  const dialog = getSearch();
  if (!dialog || dialog.open) return;
  dialog.showModal();
  dialog.querySelector('input')!.select();
  load(dialog.dataset.list!).catch(() => {});
};

const setUpSearch = (dialog: HTMLDialogElement) => {
  const input = dialog.querySelector('input')!;
  const found = dialog.querySelector<HTMLElement>('#docs-found')!;
  const status = dialog.querySelector<HTMLElement>('output')!;
  const choose = (option?: Element | null) => {
    if (!option) return;
    found.querySelector('[aria-selected=true]')?.setAttribute('aria-selected', 'false');
    option.setAttribute('aria-selected', 'true');
    input.setAttribute('aria-activedescendant', option.id);
    option.scrollIntoView({ block: 'nearest' });
  };
  input.addEventListener('input', async () => {
    const query = input.value;
    let results: Entry[] = [];
    let message = '';
    try {
      results = search(await load(dialog.dataset.list!), query);
      if (query.trim() && results.length === 0) message = status.dataset.empty!;
    } catch {
      message = status.dataset.failed!;
    }
    if (query !== input.value) return; // more was typed meanwhile
    status.textContent = message;
    found.replaceChildren(
      ...results.map(({ href, title, heading, text }, index) => {
        const option = Object.assign(document.createElement('a'), { href, id: `docs-found-${index}`, tabIndex: -1 });
        option.setAttribute('role', 'option');
        option.setAttribute('aria-selected', 'false');
        const name = document.createElement('strong');
        name.append(mark(heading || title, query));
        const place = Object.assign(document.createElement('small'), { textContent: heading ? title : '' });
        option.append(name, place, mark(text, query, true));
        return option;
      }),
    );
    input.setAttribute('aria-expanded', String(results.length > 0));
    input.removeAttribute('aria-activedescendant');
    choose(found.firstElementChild);
  });
  input.addEventListener('keydown', (event) => {
    const chosen = found.querySelector<HTMLAnchorElement>('[aria-selected=true]');
    if (event.key === 'ArrowDown') choose(chosen?.nextElementSibling ?? found.firstElementChild);
    else if (event.key === 'ArrowUp') choose(chosen?.previousElementSibling ?? found.lastElementChild);
    else if (event.key === 'Enter') chosen?.click();
    else return;
    event.preventDefault();
  });
  dialog.addEventListener('click', ({ target }) => {
    // beside the window, or on a result
    if (target === dialog || (target as Element).closest('a')) dialog.close();
  });
};

/** Says for a moment that it worked. */
const showDone = (button: HTMLButtonElement, done: string) => {
  const label = button.dataset.label ?? button.textContent!;
  button.dataset.label = label;
  button.textContent = done;
  setTimeout(() => (button.textContent = label), 1600);
};

const setUpCopy = (docs: Element, { copy, copied }: DOMStringMap) => {
  for (const code of docs.querySelectorAll('pre')) {
    const text = code.textContent!;
    const button = Object.assign(document.createElement('button'), { type: 'button', className: 'docs-copy', textContent: copy! });
    button.addEventListener('click', () => navigator.clipboard.writeText(text).then(() => showDone(button, copied!)));
    // beside the code and not in it, so it stays in its corner while long lines are moved
    const box = Object.assign(document.createElement('div'), { className: 'docs-code' });
    code.replaceWith(box);
    box.append(code, button);
  }
  const page = docs.querySelector<HTMLButtonElement>('.docs-copy-page')!;
  page.addEventListener('click', async () => {
    const text = fetch(page.dataset.file!).then(async (response) => new Blob([await response.text()], { type: 'text/plain' }));
    // given at once, because Safari only lets us copy right after the click
    await navigator.clipboard.write([new ClipboardItem({ 'text/plain': text })]);
    showDone(page, page.dataset.done!);
  });
};

/** Marks the section that is read right now. */
const showPlace = () => {
  const links = [...document.querySelectorAll<HTMLAnchorElement>('main .docs-beside a')];
  if (links.length === 0) return;
  const edge = Number.parseFloat(getComputedStyle(document.documentElement).scrollPaddingTop) + 24;
  const isAtEnd = scrollY > 0 && scrollY + innerHeight >= document.documentElement.scrollHeight - 2;
  const passed = links.filter(({ hash }) => (document.getElementById(hash.slice(1))?.getBoundingClientRect().top ?? 0) <= edge);
  const current = isAtEnd ? links.at(-1) : (passed.at(-1) ?? links[0]);
  for (const link of links) link.toggleAttribute('data-here', link === current);
};
addEventListener('scroll', showPlace, { passive: true });
addEventListener('page', showPlace);

addEventListener('keydown', (event) => {
  const isTyping = (event.target as Element).closest?.('input, textarea, [contenteditable]');
  if ((event.key.toLowerCase() === 'k' && (event.ctrlKey || event.metaKey)) || (event.key === '/' && !isTyping)) {
    if (!getSearch()) return;
    event.preventDefault();
    openSearch();
  }
});

/** The picture in the size of the window. Another click or Escape closes it. */
const enlarge = (link: HTMLAnchorElement) => {
  const dialog = Object.assign(document.createElement('dialog'), { className: 'docs-enlarged' });
  const picture = Object.assign(new Image(), { src: link.href, alt: link.querySelector('img')!.alt });
  dialog.append(picture);
  dialog.addEventListener('click', () => dialog.close());
  dialog.addEventListener('close', () => dialog.remove());
  document.body.append(dialog);
  dialog.showModal();
};
addEventListener('click', (event) => {
  const link = (event.target as Element).closest?.<HTMLAnchorElement>('.docs-picture a');
  if (!link || event.ctrlKey || event.metaKey || event.shiftKey) return;
  event.preventDefault();
  enlarge(link);
});
// the pictures in the other colours are there when the waves of the switch begin
addEventListener('pointerover', (event) => {
  if (!(event.target as Element).closest?.('.theme-switch')) return;
  for (const picture of document.querySelectorAll<HTMLImageElement>('.docs-picture img')) picture.loading = 'eager';
});

type Place = { top: number; bottom: number };
// How the bar of the tabs moves. public/theme.js is no module, so everybody can use what is in it.
declare const spring: (part: number) => number;
declare const getDuration: (from: { left: number; top: number }, to: { left: number; top: number }) => number;

// The orange bar of the list moves like the one of the tabs: it stretches to the new page and closes around it. There is one
// for all pages. It is in the link of the page that is open, so it goes with it when a reload moves everything.
const bar = Object.assign(document.createElement('span'), { className: 'docs-bar' });
let way: { from: Place; to: Place; movement: Animation } | null = null;
const getPlaceAt = (from: Place, to: Place, part: number): Place => {
  const [ahead, behind] = [spring(part), spring((part - 0.15) / 0.85)];
  const isDown = to.top > from.top;
  return { top: from.top + (to.top - from.top) * (isDown ? behind : ahead), bottom: from.bottom + (to.bottom - from.bottom) * (isDown ? ahead : behind) };
};
const moveBar = (link: HTMLElement | null) => {
  if (link && bar.parentElement === link && link.isConnected) return;
  // small screens have another list, and other pages none
  if (!link?.offsetParent) {
    way?.movement.cancel();
    way = null;
    bar.remove();
    return;
  }
  const list = link.closest('nav')!.getBoundingClientRect();
  const { top, bottom } = link.getBoundingClientRect();
  const to = { top: top - list.top, bottom: bottom - list.top };
  // from where it is right now, also when it was still on its way
  const from = way ? getPlaceAt(way.from, way.to, way.movement.effect?.getComputedTiming().progress ?? 1) : to;
  way?.movement.cancel();
  link.append(bar);
  const frames = Array.from({ length: 41 }, (_, frame) => {
    const place = getPlaceAt(from, to, frame / 40);
    return { top: `${place.top - to.top}px`, bottom: `${to.bottom - place.bottom}px` };
  });
  way = { from, to, movement: bar.animate(frames, getDuration({ left: 0, top: from.top }, { left: 0, top: to.top })) };
};

// every page has its own list of pages, but it stays where it was scrolled to
let listScroll = 0;
addEventListener('scroll', ({ target }) => (target as Element).matches?.('main .docs-side') && (listScroll = (target as Element).scrollTop), { capture: true, passive: true });
const showList = () => {
  const list = document.querySelector('main .docs-side');
  if (!list) return moveBar(null);
  list.scrollTop = listScroll;
  const current = list.querySelector<HTMLElement>('.docs-wide [aria-current]');
  if (current && current.offsetTop + current.offsetHeight > list.scrollTop + list.clientHeight) list.scrollTop = current.offsetTop - list.clientHeight / 2;
  moveBar(current);
};
addEventListener('page', showList);

/** Once for each page, client.tsx calls it. */
export function startDocs(docs: Element) {
  const dialog = docs.querySelector<HTMLDialogElement>('.docs-search')!;
  setUpSearch(dialog);
  setUpCopy(docs, dialog.dataset);
  docs.querySelector('.docs-search-button')!.addEventListener('click', openSearch);
  // a link of the folded list was chosen
  for (const list of docs.querySelectorAll<HTMLDetailsElement>('details.docs-small')) list.addEventListener('click', ({ target }) => (target as Element).closest('a') && (list.open = false));
  showPlace();
  showList();
}
