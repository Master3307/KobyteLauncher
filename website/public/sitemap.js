// Makes the addresses in /sitemap.xml clickable for people. Search engines don't need it.
const create = (tag) => document.createElementNS('http://www.w3.org/1999/xhtml', tag);

document.addEventListener('DOMContentLoaded', () => {
  for (const loc of document.querySelectorAll('loc')) {
    const { origin, pathname } = new URL(loc.textContent);
    const link = create('a');
    const site = create('span');
    site.textContent = origin;
    link.href = pathname;
    link.append(site, pathname);
    loc.replaceChildren(link);
  }
});
