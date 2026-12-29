import sizes from './pictures.json';

/**
 * A picture of the launcher in the colours of the page. docs-pictures.js makes them. The link opens it in full size, in a
 * window of the page if JavaScript is there (client.ts).
 */
export function Picture({ name, alt }: { name: keyof typeof sizes; alt: string }) {
  const [width, height] = sizes[name];
  return (
    <figure className="docs-picture" style={{ maxInlineSize: width }}>
      {(['dark', 'light'] as const).map((look) => (
        <a key={look} className={`on-${look}`} href={`/docs/pictures/${name}-${look}.webp`}>
          <img src={`/docs/pictures/${name}-${look}.webp`} width={width} height={height} alt={alt} loading="lazy" decoding="async" />
        </a>
      ))}
    </figure>
  );
}
