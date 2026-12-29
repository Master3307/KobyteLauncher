// The documentation as plain files, for AI tools and for the search: Markdown pages, llms.txt and the list of all texts.
import { isValidElement, type ReactElement, type ReactNode } from 'react';
import { repoUrl, siteName, siteUrl } from '../config';
import { Licence } from '../pages/Licence';
import { type Lang, localPath, texts } from '../text';
import { docs } from '.';
import type { Doc } from './types';

/** Links to our own guides lead to their Markdown, so a tool that follows them doesn't end up in HTML. */
const fullLink = (href: string) => {
  if (!href.startsWith('/')) return href;
  const [path, id] = href.split('#') as [string, string?];
  return `${siteUrl}${path}${/^(\/de)?\/docs(\/|$)/.test(path) && !path.includes('.') ? '.md' : ''}${id ? `#${id}` : ''}`;
};

/** Only knows what the guides and the licence use. Another element throws an error, so that it isn't missing in secret. */
export function toMarkdown(node: ReactNode): string {
  if (typeof node === 'string' || typeof node === 'number') return String(node);
  if (Array.isArray(node)) return node.map(toMarkdown).join('');
  if (!isValidElement(node)) return ''; // false, null and undefined
  const { type, props } = node as ReactElement<{ children?: ReactNode; href?: string; src?: string; alt?: string; className?: string }>;
  if (typeof type === 'function') return toMarkdown((type as (from: object) => ReactNode)(props));
  const inside = toMarkdown(props.children);
  if (typeof type === 'symbol') return inside; // <>
  switch (type) {
    case 'p':
      return `${inside.trim()}\n\n`;
    case 'strong':
      return `**${inside}**`;
    case 'code':
      return `\`${inside}\``;
    case 'pre':
      return `\`\`\`sh\n${inside.replace(/^`|`$/g, '')}\n\`\`\`\n\n`;
    case 'h1':
      return `# ${inside}\n\n`;
    case 'h2':
      return `## ${inside}\n\n`;
    case 'br':
      return '\\\n';
    case 'section':
      return inside;
    case 'h3':
      return `### ${inside}\n\n`;
    case 'ul':
    case 'ol': {
      const items = (Array.isArray(props.children) ? props.children : [props.children]).map(toMarkdown).filter(Boolean);
      return `${items.map((item, index) => `${type === 'ol' ? `${index + 1}.` : '-'} ${item}`).join('\n')}\n\n`;
    }
    case 'li':
      return inside.trim();
    case 'dl':
      return `${inside}\n`;
    case 'div':
      return props.className ? inside : `- ${inside}\n`; // one without a name is an entry of a <dl>
    case 'dt':
      return `**${inside}**: `;
    case 'dd':
      return inside;
    case 'a':
      // both looks of a picture are links, one is enough
      if (props.className === 'on-light') return '';
      return props.className === 'on-dark' ? inside : `[${inside}](${fullLink(props.href ?? '')})`;
    case 'img':
      return `![${props.alt}](${siteUrl}${props.src})\n\n`;
    case 'figure':
      return inside;
    default:
      throw new Error(`The Markdown of the documentation doesn't know <${String(type)}>`);
  }
}

const guidesOf = (lang: Lang) =>
  (['start', 'guides'] as const).map((group) => {
    const list = docs
      .filter((doc) => doc.group === group)
      .map((doc) => `- [${doc[lang].title}](${siteUrl}${localPath(lang, doc.path)}.md): ${doc[lang].description}`);
    return `## ${texts[lang].docs.groups[group]}\n\n${list.join('\n')}\n`;
  });

/** One guide. The address of the page is in it, so an answer can name it. */
const pageOf = (lang: Lang, doc: Doc) => {
  const { title, description, sections } = doc[lang];
  const parts = doc.group === 'overview' ? guidesOf(lang) : sections.map((section) => `## ${section.title}\n\n${toMarkdown(section.body).trim()}\n`);
  return `# ${title}\n\n> ${description}\n\n${siteUrl}${localPath(lang, doc.path)}\n\n${parts.join('\n')}`;
};

/** For the search: without the marks of Markdown. */
const plain = (body: ReactNode) =>
  toMarkdown(body)
    .replace(/!\[.*?\]\(.*?\)|```(sh)?|\*\*|`/g, '')
    .replace(/\[(.*?)\]\(.*?\)/g, '$1')
    .replace(/^- /gm, '')
    .replace(/\s+/g, ' ')
    .trim();

/** Every page and section with its text. client.ts looks through it in the browser, so no server learns what is searched. */
const searchList = (lang: Lang) =>
  docs
    .filter((doc) => doc.group !== 'overview')
    .flatMap((doc) => {
      const { title, description, sections } = doc[lang];
      const path = localPath(lang, doc.path);
      return [
        { href: path, title, heading: '', text: description },
        ...sections.map((section) => ({ href: `${path}#${section.id}`, title, heading: section.title, text: plain(section.body) })),
      ];
    });

/** What is on every other page, in the words that search engines get. */
const pagesForAi = () =>
  (
    [
      ['/', 'home'],
      ['/download', 'download'],
      ['/app', 'manager'],
      ['/support', 'support'],
      ['/licence.md', 'licence'],
      ['/privacy', 'privacy'],
      ['/terms', 'terms'],
      ['/brand', 'brand'],
    ] as const
  ).map(([path, meta]) => `- [${texts.en.meta[meta].title.split(' | ')[0]}](${siteUrl}${path}): ${texts.en.meta[meta].description}`);

/** The files by their address. prerender.js saves them, and `pnpm dev` serves them. */
export const docsFiles = (): Record<string, string> => ({
  ...Object.fromEntries((['en', 'de'] as const).flatMap((lang) => docs.map((doc) => [`${localPath(lang, doc.path)}.md`, pageOf(lang, doc)]))),
  ...Object.fromEntries((['en', 'de'] as const).map((lang) => [`${localPath(lang, '/licence')}.md`, `${toMarkdown(Licence({ lang })).trim()}\n`])),
  '/docs/search.json': JSON.stringify(searchList('en')),
  '/de/docs/search.json': JSON.stringify(searchList('de')),
  // https://llmstxt.org
  '/llms.txt': `# ${siteName}

> ${texts.en.home.about[0]}

Every guide is a Markdown file: the address of the page with .md at the end. All of them in one file: ${siteUrl}/llms-full.txt

Bold words in the guides are the launcher's own labels. ${texts.en.docs.unreleased}

${guidesOf('en').join('\n')}
## Pages of this website

${pagesForAi().join('\n')}

## More

- [Source code](${repoUrl}): the launcher, this website and its servers
- [Guides in German](${siteUrl}/de/docs.md): the same guides in German, as every page has a German one at /de
- [Every address](${siteUrl}/sitemap.xml): with the day of its last change
`,
  '/llms-full.txt': docs
    .filter((doc) => doc.group !== 'overview')
    .map((doc) => pageOf('en', doc))
    .join('\n---\n\n'),
});
