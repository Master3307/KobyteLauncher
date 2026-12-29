// Finds words in the documentation. On its own, because client.ts only runs in a browser and this has a test.
export type Entry = { href: string; title: string; heading: string; text: string };

/** Small letters without accents, in the same length, so a place in one is the same place in the other. */
export const simple = (text: string) => [...text].map((letter) => letter.normalize('NFD')[0]!.toLowerCase()).join('');

/** The best first. Every word has to be somewhere in the entry, and counts most in the title of its page or section. */
export function search(entries: Entry[], query: string) {
  const words = simple(query).split(/\s+/).filter(Boolean);
  if (words.length === 0) return [];
  const rate = (text: string, word: string, points: number) => {
    const at = simple(text).indexOf(word);
    if (at < 0) return 0;
    return at === 0 || /[^\p{L}\p{N}]/u.test(text[at - 1]!) ? points * 2 : points;
  };
  return entries
    .map((entry) => {
      const points = words.map((word) => rate(entry.heading, word, 6) + rate(entry.title, word, entry.heading ? 2 : 8) + rate(entry.text, word, 1));
      return { entry, points: points.includes(0) ? 0 : points.reduce((sum, value) => sum + value, 0) };
    })
    .filter(({ points }) => points > 0)
    .toSorted((a, b) => b.points - a.points)
    .slice(0, 10)
    .map(({ entry }) => entry);
}
