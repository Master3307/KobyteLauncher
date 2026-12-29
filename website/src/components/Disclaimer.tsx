import { upstreamUrl } from '../config';
import { longTexts, translator } from '../longTexts';
import type { Lang } from '../text';

/** The only copy of the disclaimer, in the footer of every page. The texts are in src/locales, in legal.json. */
export function Disclaimer({ lang }: { lang: Lang }) {
  const texts = longTexts(lang).legal.disclaimer;
  // English wording required by https://www.minecraft.net/en-us/usage-guidelines, so all other languages show it too.
  const { required } = longTexts('en').legal.disclaimer;
  const isTranslated = texts.required !== required;
  const t = translator(lang, texts);
  return (
    <section className="disclaimer" aria-label={t.plain('title')}>
      <p>{t('required')}</p>
      {isTranslated && <p lang="en">{required}</p>}
      <p>{t('fork', { upstream: upstreamUrl })}</p>
      <p>{t('game')}</p>
    </section>
  );
}
