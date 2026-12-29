import { type CSSProperties, useState } from 'react';
import { BlockMark } from '../components/BlockMark';
import { basics, themes } from '../colours';
import { type Lang, textsOf } from '../text';

/** Empty cubes stay grey. */
type Own = { block: string; cubes: string };
const kobyte: Own = { block: '#f57900', cubes: '' };
/** A colour the page has right now, set by public/theme.js. */
const own = (name: string) => document.documentElement.style.getPropertyValue(name);

/** Saves the website's colours in this browser. public/theme.js does the work, as it also shows them on every page. */
export function Colours({ lang }: { lang: Lang }) {
  const [colours, setColours] = useState<Own>(() => ({ block: own('--own-block') || kobyte.block, cubes: own('--own-cubes') }));
  const text = textsOf(lang).manager.colours;
  const { basics: names, any, asBefore } = textsOf(lang).brand.custom;
  const pick = (choice: Own) => {
    setColours(choice);
    const isKobyte = choice.block === kobyte.block && !choice.cubes;
    dispatchEvent(new CustomEvent('colours', { detail: isKobyte ? '' : `${choice.block} ${choice.cubes}`.trim() }));
  };
  return (
    <section>
      <h2>{text.title}</h2>
      <p>{text.intro}</p>
      <ul className="colour-sets">
        {[['Kobyte', '', kobyte.block, ''] as const, ...themes].map(([name, , block, cubes]) => (
          <li key={name}>
            <button type="button" aria-pressed={colours.block === block && colours.cubes === cubes} onClick={() => pick({ block, cubes })}>
              <span data-block="" data-cubes="" style={{ '--own-block': block, '--own-cubes': cubes || 'light-dark(#f0f0f0, #6a6a6a)' } as CSSProperties}>
                <BlockMark className="" />
              </span>
              {name}
            </button>
          </li>
        ))}
      </ul>
      {(['block', 'cubes'] as const).map((part) => (
        <fieldset key={part} className="swatches">
          <legend>{text[part]}</legend>
          {basics.map(([name, colour]) => (
            <label key={colour} title={names[name]} style={{ background: colour }}>
              <input type="radio" name={part} aria-label={names[name]} checked={colours[part] === colour} onChange={() => pick({ ...colours, [part]: colour })} />
            </label>
          ))}
          {part === 'cubes' && (
            <label className="as-before">
              <input type="radio" name={part} checked={!colours.cubes} onChange={() => pick({ ...colours, cubes: '' })} />
              {asBefore}
            </label>
          )}
          <label className="any">
            <input type="color" value={colours[part] || '#6a6a6a'} onChange={(event) => pick({ ...colours, [part]: event.target.value })} />
            {any}
          </label>
        </fieldset>
      ))}
    </section>
  );
}
