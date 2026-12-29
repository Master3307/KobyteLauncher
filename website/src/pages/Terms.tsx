import { contactEmail, termsUpdated } from '../config';
import { longTexts, translator } from '../longTexts';
import { localeOf } from '../locale';
import type { Lang } from '../text';

const mail = <a href={`mailto:${contactEmail}`}>{contactEmail}</a>;
const eula = 'https://www.minecraft.net/en-us/eula';
const twemoji = 'https://github.com/jdecked/twemoji';
const ccBy = 'https://creativecommons.org/licenses/by/4.0/';

/** The texts are in src/locales, in legal.json. If they change, update `termsUpdated` in config.ts. */
export function Terms({ lang }: { lang: Lang }) {
  const t = translator(lang, longTexts(lang).legal.terms);
  const day = lang === 'en' ? termsUpdated : new Date(termsUpdated).toLocaleDateString(localeOf(lang), { dateStyle: 'medium', timeZone: 'UTC' });
  const date = <time dateTime={termsUpdated}>{day}</time>;
  return (
    <div className="wrap article">
      <h1>{t('terms')}</h1>
      <p>{t('last-updated-date', { date })}</p>
      <p>{t('this-is-what-you-should-know')}</p>
      <h2>{t('the-launcher-is-free-software')}</h2>
      <p>{t('you-may-use-it-for-anything', { licence: '/licence' })}</p>
      <h2>{t('you-need-your-own-minecraft')}</h2>
      <p>{t('the-game-is-not-included-mojangs', { eula })}</p>
      <h2>{t('mods-and-modpacks-belong-to-their')}</h2>
      <p>{t('the-launcher-downloads-them-from')}</p>
      <h2>{t('what-i-cant-promise')}</h2>
      <p>{t('the-launcher-and-the-website-are')}</p>
      <p>{t('the-licence-limits-my-liability-for')}</p>
      <h2>{t('play-fair')}</h2>
      <p>{t('please-dont-attack-or-overload-the', { mail })}</p>
      <h2>{t('ideas-and-code')}</h2>
      <p>{t('what-you-write-on-github-is')}</p>
      <h2>{t('emojis')}</h2>
      <p>{t('the-emojis-on-this-website-are', { twemoji, ccBy })}</p>
      <h2>{t('questions-and-complaints')}</h2>
      <p>{t('do-you-have-a-question-or', { mail })}</p>
    </div>
  );
}
