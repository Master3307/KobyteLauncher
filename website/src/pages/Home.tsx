import author from '../author.json';
import { BlockField } from '../components/BlockField';
import { BlockMark } from '../components/BlockMark';
import { Disclaimer } from '../components/Disclaimer';
import { claudeUrl, donationUrl, projectsUrl, repoUrl, siteName } from '../config';
import { type Lang, localPath, texts } from '../text';

/** The start page. Clicking the logo plays its animation again, which public/theme.js does. */
export function Home({ lang }: { lang: Lang }) {
  const { home: t, footer } = texts[lang];
  const [doubt, source, and, maker, end] = t.doubt;
  return (
    <>
      <div className="hero">
        <div className="wrap">
          <div>
            <h1>{siteName}</h1>
            <p className="tagline">{t.tagline}</p>
            <p>{t.status}</p>
            <p className="hero-links">
              <a className="button" href={localPath(lang, '/download')}>
                {t.download}
              </a>
              <a href={repoUrl}>{t.viewSource}</a>
            </p>
          </div>
          <div className="hero-scene">
            <BlockField className="hero-mark" />
            <BlockMark className="hero-mark" show />
          </div>
        </div>
      </div>

      <div className="wrap home-sections">
        <section aria-labelledby="about-title">
          <h2 id="about-title">{t.aboutTitle}</h2>
          {t.about.map((text) => (
            <p key={text}>{text}</p>
          ))}
          <p>
            {doubt}
            <a href={repoUrl}>{source}</a>
            {and}
            <a href="#author-title">{maker}</a>
            {end}
          </p>
        </section>

        <section aria-labelledby="features-title">
          <h2 id="features-title">{t.featuresTitle}</h2>
          <dl className="rows">
            {t.features.map(([name, description]) => (
              <div key={name}>
                <dt>{name}</dt>
                <dd>{description}</dd>
              </div>
            ))}
          </dl>
          <p>{t.notReady}</p>
        </section>

        <section aria-labelledby="source-title">
          <h2 id="source-title">{t.sourceTitle}</h2>
          <p>{t.sourceText}</p>
          <p className="button-row">
            <a className="button quiet" href={localPath(lang, '/licence')}>
              {t.licence}
            </a>
            <a className="button quiet" href={repoUrl}>
              {t.viewSource}
            </a>
          </p>
        </section>

        <section aria-labelledby="author-title">
          <h2 id="author-title">{t.authorTitle}</h2>
          <div className="author">
            <div className="author-picture">
              <img className="author-face" src="/author/avatar.webp" width="96" height="96" alt="" loading="lazy" />
              {author.frame && <img src="/author/frame.png" width="116" height="116" alt="" loading="lazy" />}
            </div>
            <div>
              <h3>MrKoby07</h3>
              <p>{t.authorText}</p>
              <p className="button-row">
                <a className="button quiet" href={projectsUrl}>
                  {t.projects}
                </a>
                <a className="button quiet" href={donationUrl}>
                  {footer.donate}
                </a>
              </p>
            </div>
          </div>
          <div className="author">
            <div className="author-picture">
              <img src="/author/claude.webp" width="96" height="96" alt="" loading="lazy" />
            </div>
            <div>
              <h3>Claude AI</h3>
              <p>{t.claudeText}</p>
              <p className="button-row">
                <a className="button quiet" href={claudeUrl}>
                  {t.claudeLink}
                </a>
              </p>
            </div>
          </div>
        </section>

        <Disclaimer lang={lang} />
      </div>
    </>
  );
}
