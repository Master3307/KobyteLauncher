import { siteName } from '../config';
import { type Lang, localPath, texts } from '../text';
import { BlockMark } from './BlockMark';
import { Dropdown } from './Dropdown';
import { Emoji } from './Emoji';

/** The links at the top of every page. */
const navLinks = (lang: Lang) =>
  [
    { path: '/', label: texts[lang].nav.home },
    { path: '/download', label: texts[lang].nav.download },
    { path: '/docs', label: texts[lang].nav.docs },
    { path: '/app', label: texts[lang].nav.manager },
    { path: '/privacy', label: texts[lang].nav.privacy },
    { path: '/support', label: texts[lang].nav.support },
  ].map((link) => ({ ...link, href: localPath(lang, link.path) }));

/** `path` is the page's address in English, which marks its link and finds the other languages. */
export function Header({ lang, path }: { lang: Lang; path: string }) {
  // the same page in each language; an unknown address leads to the home page
  const page = path === '/404' ? '/' : path;
  return (
    <header className="site-header">
      <div className="wrap">
        <a className="brand" href={localPath(lang, '/')}>
          <BlockMark className="brand-mark" />
          {siteName}
        </a>
        <nav aria-label={texts[lang].nav.label}>
          <ul>
            {navLinks(lang).map((link) => (
              <li key={link.path}>
                <a href={link.href} aria-current={link.path === path ? 'page' : path.startsWith(`${link.path}/`) ? 'true' : undefined}>
                  {link.label}
                  {(link.path === path || path.startsWith(`${link.path}/`)) && <span className="tab-bar" />}
                </a>
              </li>
            ))}
            <li>
              <Dropdown
                className="languages"
                label={texts[lang].language}
                icon={<Emoji name={lang === 'de' ? 'german' : 'english'} />}
                value={lang}
                options={[
                  { value: 'en', label: 'English', emoji: 'english', href: localPath('en', page), lang: 'en' },
                  { value: 'de', label: 'Deutsch', emoji: 'german', href: localPath('de', page), lang: 'de' },
                ]}
              />
            </li>
          </ul>
        </nav>
        {/* public/theme.js makes it work. Without JavaScript it is hidden, and the page follows the device. */}
        <button type="button" className="theme-switch" role="switch" aria-checked="false" aria-label={texts[lang].dark} title={texts[lang].dark}>
          <svg viewBox="0 0 24 24" width="22" height="22" aria-hidden="true">
            <g className="sun" stroke="currentColor" strokeWidth="2" strokeLinecap="round">
              <circle cx="12" cy="12" r="4.5" fill="currentColor" stroke="none" />
              <path d="M12 2v2M12 20v2M2 12h2M20 12h2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4" />
            </g>
            <path className="moon" fill="currentColor" d="M20 14.6A8.5 8.5 0 0 1 9.4 4a8.5 8.5 0 1 0 10.6 10.6Z" />
          </svg>
        </button>
      </div>
    </header>
  );
}
