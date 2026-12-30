// The keys for src/components/Dropdown.tsx, on the website and in the Android app. Opening and closing works without it.
const getOptions = (list) => [...list.querySelectorAll('a, button')];

{
  let isByKey = false;
  document.addEventListener('pointerdown', () => (isByKey = false), true);
  document.addEventListener('keydown', ({ target }) => {
    isByKey = true;
    target.closest('.dropdown-list')?.toggleAttribute('data-keys', true);
  }, true);

  // "toggle" doesn't bubble
  document.addEventListener('toggle', ({ target: list, newState }) => {
    if (!list.matches?.('.dropdown-list') || newState !== 'open') return;
    list.toggleAttribute('data-keys', isByKey);
    const button = list.previousElementSibling;
    if (!CSS.supports('position-area', 'block-end')) {
      const place = button.getBoundingClientRect();
      const isBelow = place.bottom + list.offsetHeight + 8 < innerHeight || place.top < list.offsetHeight;
      list.style.left = `${Math.max(8, Math.min(place.left, innerWidth - list.offsetWidth - 8))}px`;
      list.style.top = `${isBelow ? place.bottom : place.top - list.offsetHeight - 8}px`;
    }
    (list.querySelector('[aria-selected="true"], [aria-current]') ?? getOptions(list)[0]).focus({ preventScroll: true });
  }, true);

  document.addEventListener('click', ({ target, defaultPrevented }) => {
    // theme.js leaves the choice of the language open
    if (!defaultPrevented) target.closest('.dropdown-list > *')?.parentElement.hidePopover?.();
  });

  document.addEventListener('keydown', (event) => {
    if (event.ctrlKey || event.altKey || event.metaKey) return;
    const { key, target } = event;
    if (target.matches('.dropdown-button') && /^Arrow(Up|Down)$/.test(key)) {
      event.preventDefault();
      if (!target.nextElementSibling.matches(':popover-open')) target.click();
      return;
    }
    const list = target.closest('.dropdown-list');
    if (!list) return;
    const options = getOptions(list);
    const now = options.indexOf(target);
    // a letter goes to the next option that starts with it
    const after = [...options.slice(now + 1), ...options.slice(0, now + 1)];
    const next = { ArrowDown: options[now + 1], ArrowUp: options[now - 1], Home: options[0], End: options.at(-1) }[key]
      ?? (key.length === 1 && key !== ' ' ? after.find((option) => option.textContent.toLowerCase().startsWith(key.toLowerCase())) : null);
    if (!next && !key.startsWith('Arrow')) return;
    event.preventDefault();
    next?.focus();
  });
}
