import author from '../author.json';
import { BlockField } from '../components/BlockField';
import { BlockMark } from '../components/BlockMark';
import { claudeUrl, donationUrl, projectsUrl, repoUrl, siteName, translateUrl } from '../config';
import { rich } from '../longTexts';
import { type Lang, localPath, textsOf } from '../text';
import title from '../title.json';

/** The start page. Clicking the logo plays its animation again, which public/theme.js does. */
export function Home({ lang }: { lang: Lang }) {
  const { home: t, footer, translation } = textsOf(lang);
  return (
    <>
      <div className="hero">
        <div className="wrap">
          <div>
            <h1>
              <span className="unseen">{siteName}</span>
              {/* drawn by branding/make.mjs */}
              <svg viewBox={title.viewBox} aria-hidden="true" dangerouslySetInnerHTML={{ __html: title.shapes }} />
              {/* the same in blocks, which it is built from */}
              <svg className="title-blocks" viewBox={title.viewBox} aria-hidden="true" dangerouslySetInnerHTML={{ __html: title.blocks }} />
              {/* src/homeGlow.ts draws the glowing surface of the letters here, and of the block below */}
              <canvas width="212" height="73" aria-hidden="true" />
            </h1>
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
            {/* what lies in front comes first, because Firefox may show the page when only a part of it has arrived */}
            <canvas className="hero-mark block-energy" width="148" height="194" aria-hidden="true" />
            <BlockMark className="hero-mark" show />
            <BlockField className="hero-mark" />
          </div>
        </div>
      </div>

      <div className="wrap home-sections">
        <section aria-labelledby="about-title">
          <h2 id="about-title">{t.aboutTitle}</h2>
          {Object.values(t.about).map((text) => (
            <p key={text}>{text}</p>
          ))}
          <p>{rich(lang, t.doubt, { source: repoUrl, author: '#author-title' })}</p>
        </section>

        <section aria-labelledby="features-title">
          <h2 id="features-title">{t.featuresTitle}</h2>
          <dl className="rows">
            {Object.entries(t.features).map(([key, { name, text }]) => (
              <div key={key}>
                <dt>{name}</dt>
                <dd>{text}</dd>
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
            <a className="button quiet" href={translateUrl}>
              {translation.help}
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
      </div>
    </>
  );
}
