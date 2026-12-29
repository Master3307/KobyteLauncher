import { Fragment, type ReactNode } from 'react';
import licence from '../../../LICENSE?raw';
import header from '../../../LICENSEHEADER?raw';
import { licenceUrl, siteName, upstreamUrl } from '../config';
import type { Lang } from '../text';

/** Addresses in the text are in pointed brackets, here they become links. */
const withLinks = (text: string): ReactNode[] =>
  text.split(/<(https?:[^>]+)>/).map((part, index) =>
    index % 2 ? (
      <a key={index} href={part.replace('http:', 'https:')}>
        {part}
      </a>
    ) : (
      part
    ),
  );

const END = 'END OF TERMS AND CONDITIONS';
/**
 * The terms in the words of their authors, from the file itself. Only line breaks, lists and links are ours. What follows
 * them there explains to other authors how to use the licence, with gaps to fill in: `notice` is that, filled in.
 */
const terms = `${licence.split(END)[0]}${END}`
  .split(/\n\s*\n/)
  .filter((block) => block.trim())
  .map((block) => {
    const text = block.trim().replace(/\s*\n\s*/g, ' ');
    if (/^\d+\. [A-Z][^.]*\.$/.test(text) || (/^ {6,}[A-Z]/.test(block) && text.length < 70)) return { kind: 'title', text } as const;
    return { kind: /^ {4}[a-z\d]\) /.test(block) ? 'point' : 'text', text } as const;
  });

/** The notices at the top of our files and of ATLauncher's. A test compares them with the code. */
const from = `ATLauncher - ${upstreamUrl}\nCopyright (C) 2013-2022 ATLauncher`;
const [ours, ...notice] = header.replace('$year', '2026').trim().split(/\n\n/);

const summary = {
  en: {
    title: 'Licence',
    intro: `${siteName} is free software under the GNU General Public License, version 3 (GPL-3.0) or any later version. This is what it means in plain words. It is only a summary: what counts is the full text below.`,
    parts: [
      ['You may', [
        'use the launcher for anything, also at work and to earn money',
        'read its code and learn from it',
        'change it. As long as you keep your version to yourself, you don’t have to do anything else',
        'share it, changed or not',
        'take money for a copy or for your help with it.',
      ]],
      ['If you share it, you must', [
        'keep it under the GPL-3.0, also with your changes, so that everybody gets the same rights from you',
        'give people its source code, or tell them where they get it for free',
        'include this licence, and leave the names of the authors and the notices about the licence in it',
        'say that you changed it, and when.',
      ]],
      ['You may not', [
        'share it, or something you made from its code, without the source code or under stricter rules',
        'take a fee for the rights that this licence gives',
        'remove the authors or pass a changed version off as the original',
        'stop others by law or by technical locks from using these rights',
        'keep using these rights if you break the rules. You get them back when you stop in time.',
      ]],
      ['Good to know', [
        'There is no warranty. You use it at your own risk, as far as the law allows that.',
        'The code comes from ATLauncher and its contributors, and from us. Everybody keeps the copyright of their own part.',
        'Minecraft, mods and modpacks are not part of it. They have their own rules.',
        'If you publish your own version, please give it its own name and logo, so that nobody mixes them up.',
      ]],
    ],
    notice: 'Our notice',
    full: 'The full terms',
    source: 'They are taken word for word from',
    file: 'the licence in the source code',
  },
  de: {
    title: 'Lizenz',
    intro: `${siteName} ist freie Software unter der GNU General Public License, Version 3 (GPL-3.0) oder jeder späteren Version. Hier steht in einfachen Worten, was das heißt. Das ist nur eine Zusammenfassung: Es gilt der ganze Text darunter.`,
    parts: [
      ['Du darfst', [
        'den Launcher für alles benutzen, auch bei der Arbeit und um Geld zu verdienen',
        'seinen Code lesen und daraus lernen',
        'ihn verändern. Solange du deine Version für dich behältst, musst du sonst nichts tun',
        'ihn weitergeben, verändert oder nicht',
        'für eine Kopie oder für deine Hilfe damit Geld nehmen.',
      ]],
      ['Wenn du ihn weitergibst, musst du', [
        'ihn unter der GPL-3.0 lassen, auch mit deinen Änderungen, damit alle von dir dieselben Rechte bekommen',
        'den Quellcode mitgeben oder sagen, wo man ihn kostenlos bekommt',
        'diese Lizenz beilegen und die Namen der Autoren und die Hinweise auf die Lizenz drin lassen',
        'dazusagen, dass du ihn verändert hast und wann.',
      ]],
      ['Du darfst nicht', [
        'ihn, oder etwas, das du aus seinem Code gemacht hast, ohne Quellcode oder unter strengeren Regeln weitergeben',
        'für die Rechte aus dieser Lizenz eine Gebühr verlangen',
        'die Autoren entfernen oder eine veränderte Version als das Original ausgeben',
        'andere rechtlich oder mit technischen Sperren daran hindern, diese Rechte zu nutzen',
        'die Rechte weiter nutzen, wenn du gegen die Regeln verstößt. Hörst du rechtzeitig damit auf, bekommst du sie zurück.',
      ]],
      ['Gut zu wissen', [
        'Es gibt keine Garantie. Du benutzt ihn auf eigenes Risiko, soweit das Gesetz das erlaubt.',
        'Der Code kommt von ATLauncher und allen, die daran mitgearbeitet haben, und von uns. Jeder behält das Urheberrecht an seinem Teil.',
        'Minecraft, Mods und Modpacks gehören nicht dazu. Für sie gelten eigene Regeln.',
        'Wenn du deine eigene Version veröffentlichst, gib ihr bitte einen eigenen Namen und ein eigenes Logo, damit niemand sie verwechselt.',
      ]],
    ],
    notice: 'Unser Hinweis',
    full: 'Die ganzen Bedingungen',
    source: 'Es gibt sie offiziell nur auf Englisch. Sie stehen hier Wort für Wort wie in',
    file: 'der Lizenz beim Quellcode',
  },
} as const;

/** What the licence of the launcher allows in plain words, our notice and all of its terms. Change both languages together. */
export function Licence({ lang }: { lang: Lang }) {
  const t = summary[lang];
  return (
    <div className="wrap article">
      <h1>{t.title}</h1>
      <p>{t.intro}</p>
      {t.parts.map(([title, points]) => (
        <section key={title}>
          <h2>{title}</h2>
          <ul>
            {points.map((point) => (
              <li key={point}>{point}</li>
            ))}
          </ul>
        </section>
      ))}
      <h2>{t.notice}</h2>
      <div lang="en" className="licence-notice">
        {[ours!, from].map((lines) => (
          <p key={lines}>
            {lines.split('\n').map((line, index) => (
              <Fragment key={line}>
                {index > 0 && <br />}
                {line}
              </Fragment>
            ))}
          </p>
        ))}
        {notice.map((block) => (
          <p key={block}>{withLinks(block.replaceAll('\n', ' '))}</p>
        ))}
      </div>
      <h2 id="text">{t.full}</h2>
      <p>
        {t.source} <a href={licenceUrl}>{t.file}</a>.
      </p>
      <div lang="en" className="licence">
        {terms.map(({ kind, text }, index) => {
          if (kind === 'title') return <h3 key={text}>{text}</h3>;
          if (kind === 'text') return <p key={text}>{withLinks(text)}</p>;
          if (terms[index - 1]?.kind === 'point') return null; // is in the list already
          const rest = terms.slice(index);
          const end = rest.findIndex((next) => next.kind !== 'point');
          return (
            <ul key={text}>
              {rest.slice(0, end).map((point) => (
                <li key={point.text}>{withLinks(point.text)}</li>
              ))}
            </ul>
          );
        })}
      </div>
    </div>
  );
}
