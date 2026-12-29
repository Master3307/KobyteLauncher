// The emojis of Discord (Twemoji), so they look the same on every device. They are inside of the page itself, so they never
// load later than the text. To add one, save its file from Twemoji in src/emoji.
const files = import.meta.glob<string>('../emoji/*.svg', { eager: true, import: 'default', query: '?raw' });

/** A language has the one with its code as the name. If nobody added it yet, its code is shown instead. */
export const hasEmoji = (name: string) => `../emoji/${name}.svg` in files;

/** Decorative: there is always a text next to it or in the button's label. `name` is that of the file. */
export function Emoji({ name, className = '' }: { name: string; className?: string }) {
  return <img className={`emoji ${className}`} src={`data:image/svg+xml,${encodeURIComponent(files[`../emoji/${name}.svg`]!)}`} width="20" height="20" alt="" />;
}
