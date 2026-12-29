import { type Lang, localPath, textsOf } from '../text';

/** What nginx shows for an address that doesn't exist. */
export function NotFound({ lang }: { lang: Lang }) {
  const t = textsOf(lang).notFound;
  return (
    <div className="wrap article not-found">
      <h1>{t.title}</h1>
      <p>{t.text}</p>
      <p>
        <a href={localPath(lang, '/')}>{t.home}</a>
      </p>
    </div>
  );
}
