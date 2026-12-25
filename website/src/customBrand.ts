// "Custom" on the brand page. Nothing is sent anywhere: the browser loads our files and changes their colours itself.
import { ICNS_SIZES, ICO_SIZES, icns, ico, recolourGif, recolourSvg, type Choice, type Look } from './brandColours';

const page = document.querySelector<HTMLElement>('.brand-page')!;
const dialog = page.querySelector('dialog')!;
const form = dialog.querySelector('form')!;
const custom = page.querySelector<HTMLInputElement>('#colour-custom')!;
const preview = dialog.querySelector('img')!;

const chosen = { block: form.dataset.start!, cubes: '', one: form.dataset.start! };
/** The chosen colours for one version of a picture. "plain" are those in one colour. */
const choiceFor = (colour?: string): Choice => (colour === 'plain' ? { one: chosen.one } : { block: chosen.block, cubes: chosen.cubes });

const load = async (file: string) => {
  const answer = await fetch(`/brand/${file}`);
  if (!answer.ok) throw new Error(`${file}: ${answer.status}`);
  return answer;
};
/** SVGs that were loaded already, so trying colours is quick. */
const loaded = new Map<string, string>();
/** One of our pictures in the chosen colours, as text. */
async function svg(name: string, look: Look, choice: Choice) {
  const text = loaded.get(name) ?? (await (await load(`${name}.svg`)).text());
  loaded.set(name, text);
  return recolourSvg(text, look, choice);
}
/** A picture as an address that <img> can show. */
const address = (source: string) => `data:image/svg+xml,${encodeURIComponent(source)}`;

/** Changes the pictures that can be seen, or puts the normal ones back. */
let latest = 0;
async function show() {
  const run = ++latest;
  for (const version of page.querySelectorAll<HTMLElement>('.version[data-file]')) {
    const picture = version.querySelector('img')!;
    picture.dataset.normal ??= picture.getAttribute('src')!;
    if (!custom.checked) picture.src = picture.dataset.normal;
    else if (version.offsetParent) {
      const source = await svg(version.dataset.file!, version.dataset.look as Look, choiceFor(version.dataset.colour));
      if (run !== latest) return;
      picture.src = address(source);
    }
  }
}

/** Turns an SVG into a picture made of pixels. The last 1 is the best quality. */
async function draw(source: string, width: number, height: number, type = 'image/png') {
  const picture = new Image();
  // Firefox can't draw an SVG without a size
  picture.src = address(source.replace('<svg ', `<svg width="${width}" height="${height}" `));
  await picture.decode();
  const canvas = Object.assign(document.createElement('canvas'), { width, height });
  canvas.getContext('2d')!.drawImage(picture, 0, 0, width, height);
  return new Promise<Blob>((resolve, reject) => canvas.toBlob((blob) => (blob ? resolve(blob) : reject(new Error('no picture'))), type, 1));
}

/** The file for a download button, in the chosen colours. */
async function make(version: HTMLElement, type: string) {
  const name = version.dataset.file!;
  const look = version.dataset.look as Look;
  const choice = choiceFor(version.dataset.colour);
  if (type === 'gif') return new Blob([recolourGif(new Uint8Array(await (await load(`${name}.gif`)).arrayBuffer()), look, choice)], { type: 'image/gif' });
  const source = await svg(name, look, choice);
  if (type === 'svg') return new Blob([source], { type: 'image/svg+xml' });
  const squares = (sizes: number[]) => Promise.all(sizes.map(async (size) => new Uint8Array(await (await draw(source, size, size)).arrayBuffer())));
  if (type === 'ico') return ico(await squares(ICO_SIZES));
  if (type === 'icns') return icns(await squares(ICNS_SIZES));
  const [width, height] = ['width', 'height'].map((side) => Number(version.querySelector('img')!.getAttribute(side)));
  return draw(source, width!, height!, `image/${type}`);
}

page.addEventListener('click', async (event) => {
  const link = (event.target as Element).closest<HTMLAnchorElement>('.files a');
  if (!link || !custom.checked) return;
  event.preventDefault();
  const version = link.closest<HTMLElement>('.version')!;
  try {
    const type = link.dataset.type!;
    const blob = await make(version, type);
    // Safari can't write WebP and makes a PNG
    const ending = type === 'webp' && blob.type === 'image/png' ? 'png' : type;
    const url = URL.createObjectURL(blob);
    const colours = Object.values(choiceFor(version.dataset.colour)).filter(Boolean).map((colour) => colour.slice(1));
    Object.assign(document.createElement('a'), { href: url, download: ['kobyte', version.dataset.file, ...colours].join('-') + `.${ending}` }).click();
    setTimeout(() => URL.revokeObjectURL(url), 60_000);
  } catch {
    // oxlint-disable-next-line no-alert
    alert(form.dataset.failed);
  }
});

/** The small cube in the window with the colours. */
const showPreview = async () => {
  const look = page.querySelector<HTMLInputElement>('#look-light')!.checked ? 'light' : 'dark';
  preview.parentElement!.dataset.look = look;
  const colour = page.querySelector<HTMLInputElement>('#kind-one')!.checked ? 'plain' : 'orange';
  preview.src = address(await svg(colour === 'plain' ? `cube-plain-${look}` : `cube-${look}`, look, choiceFor(colour)));
};
form.addEventListener('input', ({ target }) => {
  const input = target as HTMLInputElement;
  const part = input.closest('fieldset');
  if (part) {
    chosen[part.dataset.part as keyof typeof chosen] = input.value;
    const any = part.querySelector<HTMLInputElement>('[type=color]')!;
    if (input === any) for (const swatch of part.querySelectorAll<HTMLInputElement>('[type=radio]')) swatch.checked = false;
    else if (input.value) any.value = input.value;
  }
  void showPreview();
});
// also when it is chosen already, to change the colours again
custom.addEventListener('click', () => {
  void showPreview();
  dialog.showModal();
});
page.addEventListener('change', () => void show());

custom.closest('label')!.hidden = false;
