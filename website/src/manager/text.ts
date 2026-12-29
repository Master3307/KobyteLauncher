// The manager's texts, apart from the website's, because the Android app has them too. They are in src/locales.
import en from '../locales/en/manager.json';
import { localeOf } from '../locale';
import { fill, loadOwn, withEnglish } from '../text';

export const { lang } = document.documentElement;
const files = await loadOwn(import.meta.glob(['../locales/*/manager.json', '!../locales/en/*'], { import: 'default' }));
export const t = withEnglish(en, Object.values(files)[0]);

type Texts = typeof t;
type Plural<Key> = Key extends `${infer Name}_other` ? Name : never;
type Single = { [Key in keyof Texts]: Texts[Key] extends string ? (Key extends `${string}_${'one' | 'other'}` ? never : Key) : never }[keyof Texts];

/** A text with gaps, like "Delete {{name}}?". */
export const say = (key: Single, values: Record<string, string>) => fill(t[key], values);

const rules = new Intl.PluralRules(localeOf(lang));
/** A text with a number. Each language has its own forms for it, whose keys end in _one, _few, _other and so on. */
export const count = (key: Plural<keyof Texts>, number: number) =>
  fill((t as unknown as Record<string, string>)[`${key}_${rules.select(number)}`] || t[`${key}_other`], { count: number });
