import { contactEmail, licenceUrl, repoUrl } from '../config';
import { type Lang, localPath, texts } from '../text';
import { Disclaimer } from './Disclaimer';
import { navLinks } from './Header';

/** Every page's end: the disclaimer and links to all other pages. */
export function Footer({ lang, path }: { lang: Lang; path: string }) {
  const text = texts[lang];
  const links = [
    ...navLinks(lang),
    { href: localPath(lang, '/terms'), label: text.footer.terms },
    { href: localPath(lang, '/brand'), label: text.footer.brand },
    { href: localPath(lang, '/sitemap'), label: text.sitemap.title },
    { href: repoUrl, label: text.footer.source },
    { href: licenceUrl, label: text.footer.licence },
    { href: `mailto:${contactEmail}`, label: contactEmail },
  ];
  return (
    <footer className="site-footer">
      <div className="wrap">
        {/* the home page already shows the full disclaimer */}
        {path !== '/' && <Disclaimer lang={lang} short />}
        <nav aria-label={text.footer.label}>
          <ul>
            {links.map((link) => (
              <li key={link.href}>
                <a href={link.href}>{link.label}</a>
              </li>
            ))}
          </ul>
        </nav>
      </div>
    </footer>
  );
}
