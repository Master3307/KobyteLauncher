import { basics } from '../colours';
import pictures from '../brand.json';
import { repoUrl } from '../config';
import { localeOf } from '../locale';
import { type Lang, textsOf } from '../text';

// The files and brand.json are made by branding/make.mjs. The switches work without JavaScript: every version is in the page,
// and Brand.css shows the chosen one. Only own colours need it (src/customBrand.ts). Browsers only load the pictures they show.
type Picture = Omit<(typeof pictures)[number], 'files'> & { files: Partial<Record<string, number>> };
const all: Picture[] = pictures;

const looks = ['dark', 'light'] as const;
const inks = ['orange', 'plain', 'custom'] as const;
const motions = ['still', 'float', 'build'] as const;
const styles = ['normal', 'blurred', 'nologo', 'minimal'] as const;

const formats = ['SVG', 'PNG', 'WebP', 'GIF', 'ICO', 'ICNS'] as const;

const orange = [['Amber', '#ffa64d'], ['Kobyte Orange', '#f57900'], ['Copper', '#a85400']] as const;
const colours = {
  dark: [...orange, ['Stone', '#6a6a6a'], ['Slate', '#4a4a4a'], ['Basalt', '#333333'], ['Coal', '#1c1c1c']],
  light: [...orange, ['Quartz', '#f7f7f7'], ['Marble', '#d2d2d2'], ['Granite', '#b2b2b2'], ['Chalk', '#e6e6e6']],
} as const;

const start = '#2563eb';

/** All versions of one picture. Where a style doesn't exist, the normal one stands in for it. */
function versions(item: string) {
  const own = all.filter((picture) => picture.item === item);
  const has = (style: string) => own.some((picture) => picture.style === style);
  return own.map((picture) => ({
    ...picture,
    standsFor: styles.filter((style) => style === picture.style || (picture.style === 'normal' && !has(style))),
  }));
}

/** A file size as text. */
const size = (bytes: number, lang: Lang) =>
  bytes < 1_000_000
    ? `${Math.max(1, Math.round(bytes / 1000))} KB`
    : `${(bytes / 1_000_000).toLocaleString(localeOf(lang), { maximumFractionDigits: 1 })} MB`;

/** One picture in all its versions. They are all in the page, and the switches show one of them with CSS only. */
function Figure({ lang, item }: { lang: Lang; item: string }) {
  const text = textsOf(lang).brand;
  // the link preview is another file in each language
  const { name, use } = text.items[item.replace(/^preview-.*/, 'preview') as keyof typeof text.items];
  const own = versions(item);
  // as high as the highest version, so nothing jumps
  const ratio = Math.min(...own.map(({ width, height }) => width / height));
  // moving the big pictures is much less work for the browser as WebP than as SVG
  const isScene = own.some((picture) => picture.standsFor.length < styles.length);
  return (
    <figure className={`brand-item brand-${item}`}>
      {/* the loading animation has only one movement, so it always shows */}
      {own.map(({ name: file, look, colour, motion, standsFor, width, height, files }) => (
        <div key={file} className="version" data-file={file} data-look={look} data-colour={colour} data-motion={motion === 'fall' ? motions.join(' ') : motion} data-style={standsFor.join(' ')}>
          <div className="stage" style={{ aspectRatio: ratio }}>
            <img src={`/brand/${file}.${isScene ? 'webp' : 'svg'}`} alt={name} width={width} height={height} loading="lazy" />
          </div>
          <ul className="files">
            {Object.entries(files).map(([type, bytes]) => (
              <li key={type}>
                <a data-type={type} href={`/brand/${file}.${type}`} download={`kobyte-${file}.${type}`} aria-label={`${name}, ${type.toUpperCase()}, ${size(bytes!, lang)}`}>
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

/** A row of choices. Brand.css reads which one is checked. */
function Switch<Value extends string>({ name, label, values }: { name: string; label: string; values: [Value, string][] }) {
  return (
    <div className="switch" role="radiogroup" aria-labelledby={`${name}-label`}>
      <span id={`${name}-label`}>{label}</span>
      <div>
        {values.map(([value, text], index) => (
          // customBrand.ts shows it, because it does nothing without JavaScript
          <label key={value} hidden={value === 'custom'}>
            <input type="radio" name={name} id={`${name}-${value}`} defaultChecked={index === 0} />
            {text}
          </label>
        ))}
      </div>
    </div>
  );
}

/** The colours to pick from for one part. `first` is the text of a choice that leaves the part as it is. */
function Swatches({ part, lang, first }: { part: 'block' | 'cubes' | 'one'; lang: Lang; first?: string }) {
  const text = textsOf(lang).brand.custom;
  return (
    <fieldset className="swatches" data-part={part}>
      <legend>{text.parts[part]}</legend>
      {basics.map(([name, colour]) => (
        <label key={colour} title={text.basics[name]} style={{ background: colour }}>
          <input type="radio" name={`custom-${part}`} value={colour} aria-label={text.basics[name]} defaultChecked={!first && colour === start} />
        </label>
      ))}
      {first && (
        <label className="as-before">
          <input type="radio" name={`custom-${part}`} value="" defaultChecked />
          {first}
        </label>
      )}
      <label className="any">
        <input type="color" defaultValue={start} />
        {text.any}
      </label>
    </fieldset>
  );
}

/** The window for own colours, opened by src/customBrand.ts. */
function Custom({ lang }: { lang: Lang }) {
  const text = textsOf(lang).brand.custom;
  return (
    <dialog aria-labelledby="custom-title">
      <form method="dialog" data-start={start} data-failed={text.failed}>
        <h2 id="custom-title">{text.title}</h2>
        <div className="preview">
          <img alt={text.preview} />
        </div>
        <Switch name="kind" label={text.kind} values={[['two', text.kinds.two], ['one', text.kinds.one]]} />
        <Swatches part="block" lang={lang} />
        <Swatches part="cubes" lang={lang} first={text.asBefore} />
        <Swatches part="one" lang={lang} />
        <p>{text.note}</p>
        <button type="submit" className="button">
          {text.done}
        </button>
      </form>
    </dialog>
  );
}

/** Every logo, icon and banner to look at and download. branding/make.mjs draws them. */
export function Brand({ lang }: { lang: Lang }) {
  const text = textsOf(lang).brand;
  const figures = (items: string[]) => (
    <div className="brand-items">
      {items.map((item) => (
        <Figure key={item} lang={lang} item={item} />
      ))}
    </div>
  );
  return (
    <div className="wrap brand-page">
      <h1>{text.title}</h1>
      <p className="lead">{text.intro}</p>
      <div className="in-short">
        <p>{text.allowed}</p>
        <p>{text.notAllowed}</p>
      </div>

      <div className="switches">
        <Switch name="look" label={text.look} values={looks.map((look) => [look, text.looks[look]])} />
        <Switch name="colour" label={text.ink} values={inks.map((ink) => [ink, text.inks[ink]])} />
        <Switch name="motion" label={text.motion} values={motions.map((motion) => [motion, text.motions[motion]])} />
      </div>

      <Custom lang={lang} />

      <h2>{text.logos}</h2>
      {figures(['cube', 'logo', 'logo-stacked', 'icon', 'loading'])}

      <h2>{text.banners}</h2>
      {figures(['card', all.some(({ item }) => item === `preview-${lang}`) ? `preview-${lang}` : 'preview', 'splash', 'installer'])}

      <section className="styled">
        <h2>{text.steam}</h2>
        <p>{text.steamIntro}</p>
        <Switch name="style" label={text.style} values={styles.map((style) => [style, text.styles[style]])} />
        {figures(['hero', 'grid', 'square', 'grid-wide'])}
      </section>

      <h2>{text.colours}</h2>
      {looks.map((look) => (
        <ul key={look} className="version colours" data-look={look}>
          {colours[look].map(([name, colour]) => (
            <li key={colour}>
              <span style={{ background: colour }} />
              <strong>{name}</strong>
              <code>{colour}</code>
            </li>
          ))}
        </ul>
      ))}

      <h2>{text.formats}</h2>
      <dl className="rows">
        {formats.map((format) => (
          <div key={format}>
            <dt>{format}</dt>
            <dd>{text.formatList[format.toLowerCase() as Lowercase<typeof format>]}</dd>
          </div>
        ))}
      </dl>
      <p>
        <a href={`${repoUrl}/tree/master/website/public/brand`}>{text.allFiles}</a>
      </p>
    </div>
  );
}
