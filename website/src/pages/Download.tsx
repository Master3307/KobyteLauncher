import { DownloadCard } from '../components/DownloadCard';
import { type Lang, textsOf } from '../text';

/** The page around the download card, which client.tsx fills with the newest release. */
export function Download({ lang }: { lang: Lang }) {
  const [before, after] = textsOf(lang).download.count.split('{{count}}');
  return (
    <div className="wrap article download-page">
      <h1>{textsOf(lang).download.title}</h1>
      <div id="download-card">
        <DownloadCard lang={lang} />
      </div>
      {/* has its place before the number is there, or the page would jump */}
      <p id="download-count" style={{ visibility: 'hidden' }}>
        {before}
        <strong />
        {after}
      </p>
    </div>
  );
}
