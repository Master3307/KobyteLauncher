// The texts of the guides and the legal pages, with links and bold words in them. Only the build needs them.
import { Fragment, type ReactNode } from 'react';
import docs from './locales/en/docs.json';
import legal from './locales/en/legal.json';
import { type Lang, localPath, withEnglish } from './text';

const files = import.meta.glob(['./locales/*/docs.json', './locales/*/legal.json'], { eager: true, import: 'default' });
const all = new Map(
  LANGUAGES.map(({ code }) => [
    code,
    { docs: withEnglish(docs, files[`./locales/${code}/docs.json`]), legal: withEnglish(legal, files[`./locales/${code}/legal.json`]) },
  ]),
);
export const longTexts = (lang: Lang) => all.get(lang)!;

/** Addresses for the links in a text, and content for its gaps. */
export type Parts = Record<string, ReactNode>;

/**
 * Makes **bold**, `code`, [links](name), {{gaps}} and line breaks out of a text. The addresses are in the code and only
 * their names in the text, so a translation can't add a link or HTML. A name nobody knows leaves the words without a link.
 */
export function rich(lang: Lang, text: string, parts: Parts = {}): ReactNode {
  const pieces = [...text.matchAll(/\*\*(.+?)\*\*|`([^`]+)`|\[([^\]]+)\]\((\w+)\)|\{\{(\w+)\}\}|\n|(?:(?!\*\*|`|\[[^\]]+\]\(\w+\)|\{\{)[^\n])+|./g)];
  return pieces.map(([piece, bold, code, words, link, gap], index) => {
    if (bold) return <strong key={index}>{rich(lang, bold, parts)}</strong>;
    if (code) return <code key={index}>{code}</code>;
    if (gap) return <Fragment key={index}>{parts[gap]}</Fragment>;
    if (piece === '\n') return <br key={index} />;
    if (!words) return piece;
    const address = parts[link!];
    if (typeof address !== 'string') return words;
    return (
      <a key={index} href={address.startsWith('/') ? localPath(lang, address) : address}>
        {rich(lang, words, parts)}
      </a>
    );
  });
}

/** Gives the texts of one part of a page by their key. `plain` is for places that only take letters, like alt texts. */
export function translator<Texts extends object>(lang: Lang, texts: Texts) {
  type Key = { [Name in keyof Texts]: Texts[Name] extends string ? Name : never }[keyof Texts] & string;
  const plain = (key: Key): string => {
    const text = (texts as Record<string, unknown>)[key];
    if (typeof text !== 'string') throw new Error(`There is no text "${key}" in src/locales/en`);
    return text;
  };
  return Object.assign((key: Key, parts?: Parts) => rich(lang, plain(key), parts), { plain });
}
