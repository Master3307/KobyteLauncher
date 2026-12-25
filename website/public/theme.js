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
