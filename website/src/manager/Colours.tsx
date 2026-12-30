import { type CSSProperties, useEffect, useState } from 'react';
import { BlockMark } from '../components/BlockMark';
import { basics, themes } from '../colours';
import { type Lang, textsOf } from '../text';
import { saveSurface, type Surface } from './api';

/** Empty cubes stay grey. */
type Own = { block: string; cubes: string };
const kobyte: Own = { block: '#f57900', cubes: '' };
/** A colour the page has right now, set by public/theme.js. */
const own = (name: string) => document.documentElement.style.getPropertyValue(name);

const surfaces = ['detailed', 'clean'] as const;
const isSignedIn = () => {
  try {
    return localStorage.getItem('signed-in') !== null;
  } catch {
    return false; // storage is blocked
  }
};
const pickSurface = (choice: Surface) => {
  dispatchEvent(new CustomEvent('surface', { detail: choice }));
  if (isSignedIn()) saveSurface(choice).catch(() => {});
};

/** Whether the cube and the title of the home page glow. public/theme.js applies it, in the Android app phone/Cube.tsx, and the account remembers it. */
export function Surfaces({ lang }: { lang: Lang }) {
  const { surface: title, surfaces: names } = textsOf(lang).brand;
  const [surface, setSurface] = useState<Surface>(() => (document.documentElement.dataset.surface === 'clean' ? 'clean' : 'detailed'));
  useEffect(() => {
    // the account's choice comes later
    const change = (event: Event) => setSurface((event as CustomEvent<Surface>).detail);
    addEventListener('surface', change);
    return () => removeEventListener('surface', change);
  }, []);
  return (
    <>
      <fieldset className="swatches">
        <legend>{title}</legend>
        {surfaces.map((choice) => (
          <label key={choice} className="as-before">
            <input type="radio" name="surface" checked={surface === choice} onChange={() => pickSurface(choice)} />
            {names[choice]}
          </label>
        ))}
      </fieldset>
      <p>{textsOf(lang).manager.colours.surfaceHelp}</p>
    </>
  );
}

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
      <Surfaces lang={lang} />
    </section>
  );
}
