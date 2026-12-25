import { DownloadCard } from '../components/DownloadCard';
import { type Lang, texts } from '../text';

/** The page around the download card, which client.tsx fills with the newest release. */
export function Download({ lang }: { lang: Lang }) {
  return (
    <div className="wrap article download-page">
      <h1>{texts[lang].download.title}</h1>
      <div id="download-card">
        <DownloadCard lang={lang} />
      </div>
    </div>
  );
}
