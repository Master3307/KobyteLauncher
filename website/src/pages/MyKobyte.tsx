import { type Lang, localPath, textsOf } from '../text';

/** src/manager fills both parts in the browser. */
export function MyKobyte({ lang }: { lang: Lang }) {
  const text = textsOf(lang).manager;
  return (
    <div className="wrap manager-page">
      <h1>{text.title}</h1>
      <p>
        {text.intro} <a href={localPath(lang, '/docs/sync')}>{text.guide}</a>
      </p>
      <div id="manager" className="manager">
        <noscript>{text.noScript}</noscript>
      </div>
      <div id="colours" />
    </div>
  );
}
