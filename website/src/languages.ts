// Which languages the website, My Kobyte and the Android app have. A language is a folder in src/locales, made by Weblate
// or by hand. Both vite.config.ts files write the list into the code as LANGUAGES, so no page has to load all the texts.
import { existsSync, readdirSync, readFileSync } from 'node:fs';

/** `percent` is how much of it is translated. */
export type Language = { code: string; name: string; percent: number };

const folder = new URL('./locales/', import.meta.url);

/** Every text of a language with its place. Gaps are left out. */
export function readTexts(code: string): Map<string, string> {
  const found = new Map<string, string>();
  const collect = (value: unknown, place: string) => {
    if (typeof value === 'string') {
      if (value) found.set(place, value);
    } else for (const [key, inner] of Object.entries(value ?? {})) collect(inner, `${place}/${key}`);
  };
  for (const file of readdirSync(new URL('en/', folder))) {
    const own = new URL(`${code}/${file}`, folder);
    if (existsSync(own)) collect(JSON.parse(readFileSync(own, 'utf8')), file);
  }
  return found;
}

/** How a language calls itself. Translators write it, and browsers know most of them. */
const nameOf = (code: string, own?: string) => own ?? new Intl.DisplayNames([code, 'en'], { type: 'language' }).of(code) ?? code;

/**
 * How much of a language is translated. Weblate starts a language with copies of the English texts, which don't count. Only names stay
 * as they are: the texts that are the same in German, which we write ourselves.
 */
export function countTranslated(texts: Map<string, string>, english: Map<string, string>, german: Map<string, string>) {
  const done = [...english].filter(([place, text]) => texts.has(place) && (texts.get(place) !== text || german.get(place) === text)).length;
  // English copies of names alone are not a beginning
  const isStarted = [...texts].some(([place, text]) => place !== 'site.json/languageName' && english.has(place) && english.get(place) !== text);
  return isStarted ? Math.floor((done / english.size) * 100) : 0;
}

/** English first, then all others by their name. Those with gaps show English there and say so (TranslationNote). */
export function getLanguages(): Language[] {
  const [english, german] = [readTexts('en'), readTexts('de')];
  const others = readdirSync(folder)
    .filter((code) => code !== 'en')
    .map((code) => {
      const texts = readTexts(code);
      return { code, name: nameOf(code, texts.get('site.json/languageName')), percent: countTranslated(texts, english, german) };
    });
  return [{ code: 'en', name: 'English', percent: 100 }, ...others.toSorted((a, b) => a.name.localeCompare(b.name))];
}
