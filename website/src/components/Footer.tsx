import { contactEmail, donationUrl, repoUrl, siteName } from '../config';
import { type Lang, localPath, texts } from '../text';
import { Disclaimer } from './Disclaimer';

/**
 * Every page's end: our logo in one quiet colour, the disclaimer and links to all other pages in short groups. index.html
 * waits for its id before anything is drawn, so a reload doesn't flicker.
 */
export function Footer({ lang, path }: { lang: Lang; path: string }) {
  const { footer, nav, sitemap } = texts[lang];
  const page = (address: string, label: string) => ({ href: localPath(lang, address), label });
  const groups = [
    { title: footer.launcher, links: [page('/download', nav.download), page('/docs', nav.docs), page('/app', nav.manager), page('/support', nav.support)] },
    { title: footer.project, links: [{ href: repoUrl, label: footer.source }, page('/licence', footer.licence), page('/brand', footer.brand), { href: donationUrl, label: footer.donate }] },
    { title: footer.website, links: [page('/privacy', nav.privacy), page('/terms', footer.terms), page('/sitemap', sitemap.title), { href: `mailto:${contactEmail}`, label: footer.contact }] },
  ];
  return (
    <footer id="footer" className="site-footer">
      <div className="wrap">
        <div className="footer-about">
          <a className="footer-logo" href={localPath(lang, '/')} aria-label={`${siteName}: ${nav.home}`} />
          {/* the home page already shows the full disclaimer */}
          {path !== '/' && <Disclaimer lang={lang} short />}
        </div>
        <nav aria-label={footer.label}>
          {groups.map(({ title, links }) => (
            <div key={title}>
              <h2>{title}</h2>
              <ul>
                {links.map((link) => (
                  <li key={link.href}>
                    <a href={link.href}>{link.label}</a>
                  </li>
                ))}
              </ul>
            </div>
          ))}
        </nav>
      </div>
    </footer>
  );
}
