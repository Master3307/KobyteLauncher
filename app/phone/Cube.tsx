// The large cube at the end of the Android app, with the choice whether it glows.
import { useEffect, useState } from 'react';
import { loadStill } from '../../website/src/brand3d/still';
import { BLOCK, LIFT, SIDES } from '../../website/src/brand3d/surface';
import { BlockMark } from '../../website/src/components/BlockMark';
import type { Surface } from '../../website/src/manager/api';
import { Surfaces } from '../../website/src/manager/Colours';

const root = document.documentElement;
/** Kobyte's orange, because own colours are only for the website. */
const ORANGE = [0xf5, 0x79, 0].map((part) => part / 255);

// On the website, public/theme.js does this
if (localStorage.getItem('surface') === 'clean') root.dataset.surface = 'clean';
addEventListener('surface', (event) => {
  const choice = (event as CustomEvent<Surface>).detail;
  localStorage.setItem('surface', choice);
  if (choice === 'clean') root.dataset.surface = choice;
  else delete root.dataset.surface;
});

/** The glowing surface as a picture that lies on the cube. It doesn't move, so it costs no battery. */
export function Cube({ lang }: { lang: string }) {
  const [glow, setGlow] = useState('');
  useEffect(() => {
    const size = { width: 2 * BLOCK[2], height: 2 * BLOCK[3] } as HTMLCanvasElement;
    // without it, the cube stays clean
    loadStill().then((still) => setGlow(still.keepBlock(size, BLOCK, LIFT, SIDES, ORANGE, 1).toAddress()), () => {});
  }, []);
  return (
    <section className="cube">
      <div>
        <BlockMark className="" />
        {glow && <img src={glow} alt="" />}
      </div>
      <Surfaces lang={lang} />
    </section>
  );
}
