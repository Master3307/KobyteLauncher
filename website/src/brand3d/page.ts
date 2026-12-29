// "3D" on the brand page. Loaded by src/customBrand.ts once somebody chooses it. The models are built here in the browser, in the
// chosen colours, and nothing is sent anywhere.
import type { Choice, Look } from '../brandColours';
import { type Format, writeModel } from './files';
import { loadSurface } from './layers';
import { buildModel, type Inks, type Scene } from './scene';
import list from './scenes.json';
import { createViewer } from './viewer';

const scenes = list as unknown as Scene[];

/** Starts 3D for the page. Gives a function that shows the models again after something was chosen. */
export async function start3d(page: HTMLElement, choiceFor: (colour: string) => Choice, save: (blob: Blob, name: string) => void) {
  const { pixels, light } = await loadSurface();
  const viewer = createViewer(pixels);
  if (!viewer) throw new Error('no WebGL');

  const chosen = (name: string) => page.querySelector<HTMLInputElement>(`input[name="${name}"]:checked`)!.id.slice(name.length + 1);
  /** What the switches say, and with which colours. Small icons and pictures in one colour never glow. */
  function inks(item: string): Inks {
    const colour = chosen('colour');
    const isCustom = colour === 'custom';
    const onlyOne = isCustom ? chosen('kind') === 'one' : colour === 'plain';
    return { look: chosen('look') as Look, onlyOne, shaded: chosen('shading') === 'on', glows: !onlyOne && item !== 'icon' && chosen('surface') === 'detailed', ...(isCustom && { own: choiceFor(onlyOne ? 'plain' : 'orange') }) };
  }
  /** The scene that is closest to what is chosen, like for the flat pictures. */
  function sceneFor(item: string, isStyled: boolean) {
    const style = isStyled ? chosen('style') : 'normal';
    const own = scenes.filter((scene) => scene.item === item);
    const styled = own.filter((scene) => scene.style === style);
    const some = styled.length ? styled : own.filter((scene) => scene.style === 'normal');
    return { scene: some.find((scene) => scene.letters === chosen('letters')) ?? some[0]!, blurs: style === 'blurred' };
  }
  const parts = [...page.querySelectorAll<HTMLElement>('.model')].map((part) => ({ part, item: part.dataset.item!, canvas: part.querySelector('canvas')!, isStyled: Boolean(part.closest('.styled')) }));
  const modelOf = ({ item, isStyled }: (typeof parts)[number]) => {
    const { scene, blurs } = sceneFor(item, isStyled);
    return { scene, blurs, model: buildModel(scene, inks(item)) };
  };

  const near = ({ canvas }: (typeof parts)[number]) => Math.abs(canvas.getBoundingClientRect().top - innerHeight / 2);

  let latest = 0;
  async function show() {
    const run = ++latest;
    if (chosen('view') !== '3d') return viewer!.clear();
    const motion = chosen('motion');
    // one after another, so that the page stays usable, and those on the screen first
    for (const each of parts.toSorted((a, b) => near(a) - near(b))) {
      const { model, blurs } = modelOf(each);
      const movement = each.item === 'loading' ? 'loading' : motion === 'still' ? undefined : motion;
      viewer!.show({ model, canvas: each.canvas, blurs, ...(movement && { movement }) });
      await new Promise((resolve) => setTimeout(resolve));
      if (run !== latest) return;
    }
  }

  for (const each of parts) {
    const { canvas, part, item } = each;
    canvas.addEventListener('pointerdown', (event) => {
      if (event.button) return;
      canvas.setPointerCapture(event.pointerId);
    });
    canvas.addEventListener('pointermove', (event) => {
      if (canvas.hasPointerCapture(event.pointerId)) viewer.turn(canvas, { yaw: event.movementX * 0.01, pitch: event.pointerType === 'touch' ? 0 : event.movementY * 0.01 });
    });
    canvas.addEventListener('dblclick', () => viewer.turn(canvas));
    canvas.addEventListener('keydown', (event) => {
      const ways: Record<string, [number, number]> = { ArrowLeft: [-1, 0], ArrowRight: [1, 0], ArrowUp: [0, -1], ArrowDown: [0, 1] };
      const way = ways[event.key];
      if (way) viewer.turn(canvas, { yaw: way[0] * 0.15, pitch: way[1] * 0.15 });
      else if (event.key === 'Escape' || event.key === 'Home') viewer.turn(canvas);
      else return;
      event.preventDefault();
    });
    part.addEventListener('click', async ({ target }) => {
      const button = (target as Element).closest<HTMLButtonElement>('button[data-type]');
      if (!button) return;
      const { scene, blurs } = modelOf(each);
      const now = inks(item);
      const name = ['kobyte', item, ...(blurs ? ['blurred'] : scene.style === 'normal' ? [] : [scene.style]), ...(scene.letters === '3d' ? ['blocky'] : []), '3d', ...(now.own ? Object.values(now.own).filter(Boolean).map((colour) => (colour as string).slice(1)) : now.onlyOne ? ['plain'] : []), ...(now.glows ? ['detailed'] : []), ...(now.shaded ? [] : ['unshaded']), now.look].join('-');
      const type = button.dataset.type as Format | 'png';
      button.disabled = true;
      try {
        save(type === 'png' ? await viewer.picture(canvas, scene.item === 'hero' ? 3840 : 2048) : await writeModel(type, name, buildModel(scene, { ...now, use: type === 'stl' ? 'print' : 'file' }), now.shaded, now.glows ? light : undefined), `${name}.${type}`);
      } catch {
        // oxlint-disable-next-line no-alert
        alert(page.querySelector<HTMLElement>('form[data-failed]')!.dataset.failed);
      } finally {
        button.disabled = false;
      }
    });
  }
  return show;
}
