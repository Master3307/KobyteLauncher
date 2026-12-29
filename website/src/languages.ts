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

/** English first, then all others by their name. Those with gaps show English there and say so (TranslationNote). */
export function getLanguages(): Language[] {
  const english = [...readTexts('en').keys()];
  const others = readdirSync(folder)
    .filter((code) => code !== 'en')
    .map((code) => {
      const texts = readTexts(code);
      const done = english.filter((place) => texts.has(place)).length;
      return { code, name: nameOf(code, texts.get('site.json/languageName')), percent: Math.floor((done / english.length) * 100) };
    });
  return [{ code: 'en', name: 'English', percent: 100 }, ...others.toSorted((a, b) => a.name.localeCompare(b.name))];
}
