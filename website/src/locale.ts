// On its own, because the dashboard needs it but none of the website's texts.
import type { Lang } from './text';

/** For dates and numbers. Browsers don't know Bavarian and Swabian, so they get the German ones. */
export const localeOf = (lang: Lang) => (lang === 'en' ? ['en-GB'] : [lang, ...(['bar', 'swg'].includes(lang) ? ['de'] : []), 'en-GB']);
