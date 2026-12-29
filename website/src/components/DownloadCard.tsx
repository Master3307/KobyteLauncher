import { type ReactNode, useEffect, useState } from 'react';
import { released, releasesUrl, repoUrl, signing } from '../config';
import { type Format, parseRelease, parseReleases, type Release, systems } from '../release';
import earlyReleases from '../releases.json';
import { localeOf } from '../locale';
import { type Lang, textsOf } from '../text';

/** The early versions on GitHub, checked when the website is built. */
const early = parseReleases(earlyReleases);

/** The newest release. Which one is decided by `released` in config.ts. */
export function DownloadCard({ lang }: { lang: Lang }) {
  return released ? <LatestRelease lang={lang} /> : <EarlyVersion lang={lang} />;
}

/** Before the first real release. Works without JavaScript, because the build puts the files into the page. */
function EarlyVersion({ lang }: { lang: Lang }) {
  const t = textsOf(lang).download;
  const [newest, ...older] = early;
  const later = systems
    .flatMap(({ formats }) => [...formats])
    .filter((format) => !newest!.files.some((file) => file.format === format));
  return (
    <>
      <ReleaseDetails lang={lang} release={newest!}>
        <p className="download-note">
          <strong>{t.early}</strong> {t.earlyText}
        </p>
      </ReleaseDetails>
      <p>
        {t.later} {later.map((format) => (t.laterFormats as Partial<typeof t.formats>)[format] ?? t.formats[format]).join(', ')}.
      </p>
      <OlderVersions lang={lang} versions={older} />
    </>
  );
}

/** Without JavaScript the first state stays on the page, so it has to link to GitHub Releases. */
function LatestRelease({ lang }: { lang: Lang }) {
  const t = textsOf(lang).download;
  const [release, setRelease] = useState<Release | 'loading' | 'failed'>('loading');

  const [versions, setVersions] = useState<Release[]>([]);

  useEffect(() => {
    getJson('/files/latest.json')
      .then((data) => setRelease(parseRelease(data)))
      .catch(() => setRelease('failed'));
    // If this fails, the link to every version on GitHub is still there.
    getJson('/files/versions.json')
      .then((data) => setVersions(parseReleases(data)))
      .catch(console.error);
  }, []);

  if (typeof release === 'string') {
    return (
      <output className="download-card">
        {release === 'loading' ? t.loading : t.failed} <a href={releasesUrl}>GitHub Releases</a>
      </output>
    );
  }
  return (
    <>
      <ReleaseDetails lang={lang} release={release} />
      <OlderVersions lang={lang} versions={versions.filter(({ version }) => version !== release.version)} />
    </>
  );
}

/** Always asks the server if there is a newer file. */
async function getJson(url: string): Promise<unknown> {
  const response = await fetch(url, { cache: 'no-cache' });
  if (!response.ok) throw new Error(`${url}: ${response.status}`);
  return response.json();
}

const formatDate = (date: string, lang: Lang) =>
  new Date(date).toLocaleDateString(localeOf(lang), { dateStyle: 'long', timeZone: 'UTC' });

/** Every release before the newest, folded up. */
export function OlderVersions({ lang, versions }: { lang: Lang; versions: Release[] }) {
  const t = textsOf(lang).download;
  if (versions.length === 0) return null;
  return (
    <section className="older-versions" aria-labelledby="older-versions">
      <h2 id="older-versions">{t.older}</h2>
      <p>{t.olderText}</p>
      {versions.map(({ version, date, files }) => (
        <details key={version}>
          <summary>
            {version} (<time dateTime={date}>{formatDate(date, lang)}</time>)
          </summary>
          <ul className="download-files">
            {files.map((file) => (
              <li key={file.format}>
                <a href={file.url} download="">
                  {t.formats[file.format]}
                </a>
                {file.signatureUrl && (
                  <>
                    {' '}
                    (<a href={file.signatureUrl}>{t.signature}</a>)
                  </>
                )}
                <br />
                SHA-256: <code>{file.sha256}</code>
              </li>
            ))}
          </ul>
        </details>
      ))}
    </section>
  );
}

/** One column per system. Formats without an item are left out, and so are systems without any. */
function FormatGrid({ lang, renderItem }: { lang: Lang; renderItem: (format: Format) => ReactNode }) {
  return (
    <div className="download-grid">
      {systems.map(({ id, formats }) => {
        const items = formats.map((format) => ({ format, content: renderItem(format) })).filter(({ content }) => content);
        return (
          items.length > 0 && (
            <section key={id} aria-labelledby={`download-${id}`}>
              <h4 id={`download-${id}`}>{textsOf(lang).download.systems[id]}</h4>
              <ul>
                {items.map(({ format, content }) => (
                  <li key={format}>{content}</li>
                ))}
              </ul>
            </section>
          )
        );
      })}
    </div>
  );
}

/** One release with its downloads and how to check them. */
export function ReleaseDetails({ lang, release, children }: { lang: Lang; release: Release; children?: ReactNode }) {
  const t = textsOf(lang).download;
  const locale = localeOf(lang);
  const tag = `v${release.version}`;
  return (
    <div className="download-card">
      <h2>
        {t.version} {release.version}
      </h2>
      <p>
        {t.released} <time dateTime={release.date}>{formatDate(release.date, lang)}</time>
      </p>
      {children}
      <h3>{t.choose}</h3>
      <FormatGrid
        lang={lang}
        renderItem={(format) => {
          const file = release.files.find((entry) => entry.format === format);
          const store = release.stores.find((entry) => entry.format === format);
          if (!file && !store) return null;
          return (
            <a className="button" href={(file ?? store)!.url} download={file ? '' : undefined}>
              {t.formats[format]}
            </a>
          );
        }}
      />
      <h3>{t.check}</h3>
      {signing && release.files.some((file) => file.signatureUrl) && (
        <p>
          {t.checkSignature} <code>{signing.command}</code>
          <br />
          <a href={signing.keyUrl}>{t.publicKey}</a>
        </p>
      )}
      <ul className="download-files">
        {release.files.map((file) => (
          <li key={file.format}>
            <strong>{file.url.split('/').pop()}</strong> (
            {(file.size / 1_000_000).toLocaleString(locale, { maximumFractionDigits: 1 })} MB)
            {file.signatureUrl && (
              <>
                , <a href={file.signatureUrl}>{t.signature}</a>
              </>
            )}
            <br />
            SHA-256: <code>{file.sha256}</code>
          </li>
        ))}
      </ul>
      <ul>
        <li>
          <a href={`${releasesUrl}/tag/${tag}`}>{t.notes}</a>
        </li>
        <li>
          <a href={`${repoUrl}/tree/${tag}`}>{t.source}</a>
        </li>
        <li>
          <a href={releasesUrl}>{t.older}</a>
        </li>
        {release.files.some((file) => file.signatureUrl) && (
          <li>
            <a href={`${releasesUrl}/tag/${tag}`}>{t.mirror}</a>
          </li>
        )}
      </ul>
    </div>
  );
}
