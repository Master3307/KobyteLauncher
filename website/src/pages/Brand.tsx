import pictures from '../brand.json';
import { repoUrl } from '../config';
import { type Lang, texts } from '../text';

// The files and brand.json are made by branding/make.mjs. The switches work without JavaScript: every version is in the page,
// and Brand.css shows the chosen one. Browsers only load the pictures they show.
type Picture = Omit<(typeof pictures)[number], 'files'> & { files: Partial<Record<string, number>> };
const all: Picture[] = pictures;

const looks = ['dark', 'light'] as const;
const motions = ['still', 'float', 'build'] as const;
const styles = ['normal', 'blurred', 'plain', 'nologo', 'minimal'] as const;

const orange = ['#ffa64d', '#f57900', '#a85400'];
const colours = {
  dark: [...orange, '#6a6a6a', '#4a4a4a', '#333333', '#1c1c1c'],
  light: [...orange, '#f7f7f7', '#d2d2d2', '#b2b2b2', '#e6e6e6'],
};

/** All versions of one picture. Where a movement or style doesn't exist, the closest one stands in for it. */
function versions(item: string) {
  const own = all.filter((picture) => picture.item === item);
  const has = (key: 'motion' | 'style', value: string, like: Picture) =>
    own.some((picture) => picture[key] === value && picture.look === like.look && (key === 'style' || picture.style === like.style));
  return own.map((picture) => ({
    ...picture,
    shownFor: motions.filter((motion) => motion === picture.motion || (picture.motion === 'float' && !has('motion', motion, picture))),
    standsFor: styles.filter((style) => style === picture.style || (picture.style === 'normal' && !has('style', style, picture))),
  }));
}

const size = (bytes: number, lang: Lang) =>
  bytes < 1_000_000
    ? `${Math.max(1, Math.round(bytes / 1000))} KB`
    : `${(bytes / 1_000_000).toLocaleString(lang === 'de' ? 'de-DE' : 'en-GB', { maximumFractionDigits: 1 })} MB`;

function Figure({ lang, item }: { lang: Lang; item: string }) {
  const text = texts[lang].brand;
  const [name, use] = text.items[item as keyof typeof text.items]!;
  const own = versions(item);
  // as high as the highest version, so nothing jumps
  const ratio = Math.min(...own.map(({ width, height }) => width / height));
  // moving the big pictures is much less work for the browser as WebP than as SVG
  const isScene = own.some((picture) => picture.standsFor.length < styles.length);
  return (
    <figure className={`brand-item brand-${item}`}>
      {own.map(({ name: file, look, shownFor, standsFor, width, height, files }) => (
        <div key={file} className="version" data-look={look} data-motion={shownFor.join(' ')} data-style={standsFor.join(' ')}>
          <div className="stage" style={{ aspectRatio: ratio }}>
            <img src={`/brand/${file}.${isScene ? 'webp' : 'svg'}`} alt={name} width={width} height={height} loading="lazy" />
          </div>
          <ul className="files">
            {Object.entries(files).map(([type, bytes]) => (
              <li key={type}>
                <a href={`/brand/${file}.${type}`} download={`kobyte-${file}.${type}`} aria-label={`${name}, ${type.toUpperCase()}, ${size(bytes!, lang)}`}>
                  {type.toUpperCase()} <small>{size(bytes!, lang)}</small>
                </a>
              </li>
            ))}
          </ul>
          <p className="dimensions">
            {width} × {height}
          </p>
        </div>
      ))}
      <figcaption>
        <h3>{name}</h3>
        <p>{use}</p>
      </figcaption>
    </figure>
  );
}

function Switch<Value extends string>({ name, label, values }: { name: string; label: string; values: [Value, string][] }) {
  return (
    <fieldset className="switch">
      <legend>{label}</legend>
      <div>
        {values.map(([value, text], index) => (
          <label key={value}>
            <input type="radio" name={name} id={`${name}-${value}`} defaultChecked={index === 0} />
            {text}
          </label>
        ))}
      </div>
    </fieldset>
  );
}

export function Brand({ lang }: { lang: Lang }) {
  const text = texts[lang].brand;
  const figures = (items: string[]) => (
    <div className="brand-items">
      {items.map((item) => (
        <Figure key={item} lang={lang} item={item} />
      ))}
    </div>
  );
  return (
    <div className="wrap brand">
      <h1>{text.title}</h1>
      <p className="lead">{text.intro}</p>
      <div className="in-short">
        <p>{text.allowed}</p>
        <p>{text.notAllowed}</p>
      </div>

      <div className="switches">
        <Switch name="look" label={text.look} values={looks.map((look, index) => [look, text.looks[index]!])} />
        <Switch name="motion" label={text.motion} values={motions.map((motion, index) => [motion, text.motions[index]!])} />
      </div>

      <h2>{text.logos}</h2>
      {figures(['cube', 'logo', 'logo-stacked', 'logo-plain', 'cube-plain'])}

      <h2>{text.icons}</h2>
      {figures(['icon', 'icon-plain'])}

      <h2>{text.banners}</h2>
      {figures(['card', lang === 'de' ? 'preview-de' : 'preview', 'splash', 'installer'])}

      <section className="styled">
        <h2>{text.steam}</h2>
        <p>{text.steamIntro}</p>
        <Switch name="style" label={text.style} values={styles.map((style, index) => [style, text.styles[index]!])} />
        {figures(['hero', 'grid', 'square', 'grid-wide'])}
      </section>

      <h2>{text.colours}</h2>
      {looks.map((look) => (
        <ul key={look} className="version colours" data-look={look} data-motion={motions.join(' ')}>
          {colours[look].map((colour) => (
            <li key={colour}>
              <span style={{ background: colour }} />
              <code>{colour}</code>
            </li>
          ))}
        </ul>
      ))}

      <h2>{text.formats}</h2>
      <dl className="rows">
        {text.formatList.map(([format, description]) => (
          <div key={format}>
            <dt>{format}</dt>
            <dd>{description}</dd>
          </div>
        ))}
      </dl>
      <p>
        <a href={`${repoUrl}/tree/master/website/public/brand`}>{text.allFiles}</a>
      </p>
    </div>
  );
}
