// The website's texts. They are in src/locales, one folder for each language, and are translated in Weblate. English is
// the original: a text that a language doesn't have yet shows in English.
import en from './locales/en/site.json';

/** A folder in src/locales. */
export type Lang = string;

/** A copy of the English texts with everything that a language has of its own. */
export function withEnglish<Texts>(english: Texts, own: unknown): Texts {
  if (typeof english === 'string') return (typeof own === 'string' && own ? own : english) as Texts;
  const given = (own ?? {}) as Record<string, unknown>;
  // given first: some languages have more plurals than English
  return { ...given, ...Object.fromEntries(Object.entries(english as object).map(([key, value]) => [key, withEnglish(value, given[key])])) } as Texts;
}

type Files = Record<string, unknown>;
// The build needs all of them, a browser only that of its page.
const files: Files = import.meta.env.SSR
  ? import.meta.glob(['./locales/*/site.json', '!./locales/en/*'], { eager: true, import: 'default' })
  : await loadOwn(import.meta.glob(['./locales/*/site.json', '!./locales/en/*'], { import: 'default' }));

/** Loads the one file for the language of the page. */
export async function loadOwn(all: Record<string, () => Promise<unknown>>): Promise<Files> {
  const path = Object.keys(all).find((file) => file.includes(`/${document.documentElement.lang}/`));
  return path ? { [path]: await all[path]!() } : {};
}

const texts = new Map(LANGUAGES.map(({ code }) => [code, withEnglish(en, files[`./locales/${code}/site.json`])]));
/** The texts of a language. In a browser there are only those of the page. */
export const textsOf = (lang: Lang) => texts.get(lang) ?? en;

/** English pages have no prefix, all others start with their language, like /de. */
export const localPath = (lang: Lang, path: string) => (lang === 'en' ? path : `/${lang}${path === '/' ? '' : path}`);

/** The languages that search engines and the sitemap get to know. The others are mostly English and would be copies. */
export const listed = LANGUAGES.filter(({ percent }) => percent >= 60);

/** Puts values into the gaps of a text, which look like {{name}}. */
export const fill = (text: string, values: Record<string, string | number>) => text.replace(/\{\{(\w+)\}\}/g, (gap, name) => String(values[name] ?? gap));
