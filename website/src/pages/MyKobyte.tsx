import { type Lang, texts } from '../text';

/** src/manager fills both parts in the browser. */
export function MyKobyte({ lang }: { lang: Lang }) {
  const text = texts[lang].manager;
  return (
    <div className="wrap manager-page">
      <h1>{text.title}</h1>
      <p>
        {text.intro} <a href={text.guide[1]}>{text.guide[0]}</a>
      </p>
      <div id="manager" className="manager">
        <noscript>{text.noScript}</noscript>
      </div>
      <div id="colours" />
    </div>
  );
}
