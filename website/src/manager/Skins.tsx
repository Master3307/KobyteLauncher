// "Your skins": the same collection as on the launcher's Skins page, with the same ways to change it. Wearing one needs
// the Minecraft account, which only the launcher has.
import { type KeyboardEvent, type PointerEvent, type ReactNode, type RefObject, useEffect, useMemo, useRef, useState } from 'react';
import { Dropdown } from '../components/Dropdown';
import { ApiError, changeSkins, type Item, loadSkins, saveFile } from './api';
import { type Picture, writePng } from './png';
import { type Animation, animations, SkinModel } from './skinModel';
import {
  addBlinking, drawLine, fill, getBlank, getBlinking, getBoxes, getGlowing, type Pixels, type Place, removeBlinking, toggleGlow, toModern,
} from './skinPainting';
import { addSkins, type Detail, details, readSkins, replaceSkin, type Skin, toFileName, toSkin, writeSkins } from './skins';
import { count, say, t } from './text';

/** Shows a question, see Manager.tsx. */
type AskFor = (question: { title: string; text: string; action: string; wide?: boolean; fields?: ReactNode; run: (form: FormData) => Promise<unknown> }) => void;

const toOptions = (...numbers: number[]) => numbers.map((number) => ({ value: String(number), label: String(number) }));

/** Puts pixels on a canvas. Nothing is ever read from one, because some browsers change what they give back. */
function show(canvas: HTMLCanvasElement, pixels: Uint32Array, width: number, height: number) {
  canvas.width = width;
  canvas.height = height;
  const image = new ImageData(width, height);
  pixels.forEach((pixel, i) => {
    // more than 255 would become 255
    image.data[i * 4] = (pixel >>> 16) & 255;
    image.data[i * 4 + 1] = (pixel >>> 8) & 255;
    image.data[i * 4 + 2] = pixel & 255;
    image.data[i * 4 + 3] = pixel >>> 24;
  });
  canvas.getContext('2d')!.putImageData(image, 0, 0);
}
/** More than two pixels for each would only cost time. */
const sharpness = () => Math.min(2, devicePixelRatio || 1);

/** A small standing player for the list. */
function Preview({ image, slim }: { image: Picture | null; slim: boolean }) {
  const canvas = useRef<HTMLCanvasElement>(null);
  useEffect(() => {
    if (!image || !canvas.current) return;
    const model = new SkinModel();
    model.slim = slim;
    model.skin = toModern(image);
    const [width, height] = [Math.round(66 * sharpness()), Math.round(110 * sharpness())];
    show(canvas.current, model.draw(width, height), width, height);
  }, [image, slim]);
  return <canvas ref={canvas} width={66} height={110} aria-hidden="true" />;
}

const BLINK_EVERY = 4000;

/** The player to turn around. With `onPaint`, what is touched on the player is painted, and turning starts beside them. */
function SkinView({ pixels, slim, animation = 'standing', outer = true, night = false, onPaint }: {
  pixels: Pixels;
  slim: boolean;
  animation?: Animation;
  outer?: boolean;
  night?: boolean;
  onPaint?: (place: Place | null) => void;
}) {
  const canvas = useRef<HTMLCanvasElement>(null);
  const modelRef = useRef<SkinModel>(null);
  const redraw = useRef(() => {});
  const drag = useRef<{ x: number; y: number; paints: boolean } | null>(null);
  useEffect(() => {
    const blinking = matchMedia('(prefers-reduced-motion: reduce)').matches ? [] : getBlinking(pixels);
    const moves = animation !== 'standing';
    const model = (modelRef.current ??= new SkinModel());
    Object.assign(model, { slim, animation, outer, night, glowing: getGlowing(pixels) });
    redraw.current = () => {
      const place = canvas.current;
      if (!place) return;
      const now = performance.now();
      const time = now % BLINK_EVERY;
      const half = blinking.length > 1 && (time < 80 || time > 200);
      model.skin = (time <= 280 && blinking.at(half ? 0 : -1)) || pixels;
      model.time = moves ? now / 1000 : 0;
      const [width, height] = [Math.round(place.clientWidth * sharpness()), Math.round(place.clientHeight * sharpness())];
      if (width && height) show(place, model.draw(width, height), width, height);
    };
    redraw.current();
    if (!moves && !blinking.length) return undefined;
    const timer = setInterval(() => {
      if (!document.hidden) redraw.current();
    }, 40);
    return () => clearInterval(timer);
  }, [pixels, slim, animation, outer, night]);

  // in a window that opens, it has no size at first
  useEffect(() => {
    const observer = new ResizeObserver(() => redraw.current());
    observer.observe(canvas.current!);
    return () => observer.disconnect();
  }, []);

  const turn = (x: number, y: number) => {
    const model = modelRef.current!;
    model.yaw += x;
    model.pitch = Math.max(-1.4, Math.min(1.4, model.pitch + y));
    redraw.current();
  };
  const getPlace = ({ nativeEvent }: PointerEvent) => modelRef.current!.getPlace(nativeEvent.offsetX * sharpness(), nativeEvent.offsetY * sharpness());
  return (
    <canvas
      ref={canvas}
      className={onPaint ? 'player paintable' : 'player'}
      tabIndex={0}
      // oxlint-disable-next-line jsx-a11y/prefer-tag-over-role -- an <img> can't be drawn on
      role="img"
      aria-label={t.skinView}
      onPointerDown={(event) => {
        event.currentTarget.setPointerCapture(event.pointerId);
        const place = onPaint ? getPlace(event) : null;
        drag.current = { x: event.clientX, y: event.clientY, paints: place !== null };
        if (place) onPaint?.(place);
      }}
      onPointerMove={(event) => {
        const from = drag.current;
        if (!from) return;
        if (from.paints) {
          const place = getPlace(event);
          if (place) onPaint?.(place);
        } else turn((event.clientX - from.x) * 0.012, (event.clientY - from.y) * 0.012);
        drag.current = { x: event.clientX, y: event.clientY, paints: from.paints };
      }}
      onLostPointerCapture={() => {
        if (drag.current?.paints) onPaint?.(null);
        drag.current = null;
      }}
      onKeyDown={(event) => {
        const step = { ArrowLeft: [-0.15, 0], ArrowRight: [0.15, 0], ArrowUp: [0, -0.15], ArrowDown: [0, 0.15] }[event.key];
        if (!step) return;
        event.preventDefault();
        turn(step[0]!, step[1]!);
      }}
    />
  );
}

const Check = ({ label, checked, onChange }: { label: string; checked: boolean; onChange: (checked: boolean) => void }) => (
  <label className="check">
    <input type="checkbox" checked={checked} onChange={(event) => onChange(event.currentTarget.checked)} />
    {label}
  </label>
);

const tools = ['pencil', 'eraser', 'fill', 'picker', 'glow'] as const;
type Tool = (typeof tools)[number];
/** What the editor hands over when "Save" is clicked. The details are fields of the form. */
type Painting = { pixels: Pixels; changed: boolean; slim: boolean };

/** Paints on the player and on the flat skin, and asks for the details. */
function SkinEditor({ skin, start, resultRef }: { skin?: Skin; start: Pixels; resultRef: RefObject<Painting> }) {
  const [{ past, now, future }, setHistory] = useState({ past: [] as Pixels[], now: start, future: [] as Pixels[] });
  const [tool, setTool] = useState<Tool>('pencil');
  const [colour, setColour] = useState('#ff8000');
  const [slim, setSlim] = useState(skin?.slim ?? false);
  const [outer, setOuter] = useState(true);
  const [night, setNight] = useState(false);
  const [row, setRow] = useState(5);
  const [eyes, setEyes] = useState(1);
  const last = useRef<Place | null>(null);
  const flat = useRef<HTMLCanvasElement>(null);
  const boxes = useMemo(() => getBoxes(slim), [slim]);
  const blinks = useMemo(() => getBlinking(now).length > 0, [now]);
  useEffect(() => {
    resultRef.current = { pixels: now, changed: past.length > 0, slim };
  }, [resultRef, now, past, slim]);
  useEffect(() => {
    // squares where the skin is see-through, nothing where nothing belongs
    const shown = now.map((pixel, i) => {
      if (!boxes[i]) return 0;
      const square = (i + (i >> 6)) % 2 ? 0x76 : 0x8a;
      const alpha = pixel >>> 24;
      const mix = (shift: number) => Math.round((((pixel >>> shift) & 255) * alpha + square * (255 - alpha)) / 255) << shift;
      return (0xff000000 | mix(16) | mix(8) | mix(0)) >>> 0;
    });
    show(flat.current!, shown, 64, 64);
  }, [now, boxes]);

  /** Changes the skin. Everything until the pointer is lifted is undone in one step. */
  const change = (work: (pixels: Pixels) => Pixels, isNew = true) =>
    setHistory((old) => ({ past: isNew ? [...old.past.slice(-199), old.now] : old.past, now: work(old.now), future: [] }));
  const undo = () => setHistory((old) => (old.past.length ? { past: old.past.slice(0, -1), now: old.past.at(-1)!, future: [old.now, ...old.future] } : old));
  const redo = () => setHistory((old) => (old.future.length ? { past: [...old.past, old.now], now: old.future[0]!, future: old.future.slice(1) } : old));

  const use = (place: Place | null, onFlat = false) => {
    if (!place) {
      last.current = null;
      return;
    }
    const at = place.y * 64 + place.x;
    const from = last.current;
    // on the player, the next pixel can be on a quite different part, so there are no lines
    const lineStart = (onFlat && from) || place;
    if (place.x < 0 || place.y < 0 || place.x > 63 || place.y > 63) return;
    const old = now[at]!;
    if (tool === 'picker') {
      if (old >>> 24) setColour(`#${(old & 0xffffff).toString(16).padStart(6, '0')}`);
      return;
    }
    if (!boxes[at] && !from) return;
    last.current = place;
    const paint = (0xff000000 | parseInt(colour.slice(1), 16)) >>> 0;
    if (tool === 'fill') {
      if (!from) change((pixels) => fill(pixels, boxes, place, paint));
    } else if (tool === 'glow') {
      if (!from && old >>> 24) change((pixels) => toggleGlow(pixels, old));
    } else change((pixels) => drawLine(pixels, boxes, lineStart, place, tool === 'eraser' ? 0 : paint), !from);
  };
  const useFlat = ({ currentTarget, nativeEvent, buttons }: PointerEvent<HTMLCanvasElement>) => {
    if (!buttons) return;
    const { clientWidth } = currentTarget;
    use({ x: Math.floor((nativeEvent.offsetX / clientWidth) * 64), y: Math.floor((nativeEvent.offsetY / clientWidth) * 64) }, true);
  };
  const shortcuts = (event: KeyboardEvent) => {
    if (!(event.ctrlKey || event.metaKey) || (event.target as HTMLElement).matches('input:not([type=checkbox], [type=color]), textarea')) return;
    const key = event.key.toLowerCase();
    if (key !== 'z' && key !== 'y') return;
    event.preventDefault();
    if (key === 'y' || event.shiftKey) redo();
    else undo();
  };
  const toolButton = (one: Tool) => (
    <button key={one} type="button" className="quiet" aria-pressed={tool === one} title={t.toolHelp[one]} onClick={() => setTool(one)}>
      {t.tools[one]}
    </button>
  );
  return (
    // oxlint-disable-next-line jsx-a11y/no-static-element-interactions -- only catches shortcuts, there are buttons too
    <div className="skin-editor" onKeyDown={shortcuts}>
      <div className="actions tools">
        {tools.slice(0, 4).map(toolButton)}
        <label className="colour">
          <input type="color" value={colour} onChange={(event) => setColour(event.currentTarget.value)} />
          {t.colour}
        </label>
        <button type="button" className="quiet" disabled={!past.length} onClick={undo}>
          {t.undo}
        </button>
        <button type="button" className="quiet" disabled={!future.length} onClick={redo}>
          {t.redo}
        </button>
        <Check label={t.outer} checked={outer} onChange={setOuter} />
        <Check label={t.slim} checked={slim} onChange={setSlim} />
      </div>
      <div className="paint">
        <SkinView pixels={now} slim={slim} outer={outer} night={night} onPaint={use} />
        <canvas
          ref={flat}
          className="flat"
          // oxlint-disable-next-line jsx-a11y/prefer-tag-over-role -- an <img> can't be drawn on
          role="img"
          aria-label={t.flatSkin}
          onPointerDown={(event) => {
            event.currentTarget.setPointerCapture(event.pointerId);
            useFlat(event);
          }}
          onPointerMove={useFlat}
          onLostPointerCapture={() => use(null)}
        />
      </div>
      <p className="hint">{t.effects}</p>
      <div className="actions tools">
        {toolButton('glow')}
        <Check label={t.night} checked={night} onChange={setNight} />
        <button type="button" className="quiet" onClick={() => change((pixels) => (blinks ? removeBlinking(pixels) : addBlinking(pixels, row, eyes)))}>
          {blinks ? t.stopBlinking : t.blinking}
        </button>
        {!blinks && (
          <>
            <div className="number">
              {t.eyeRow}
              <Dropdown label={t.eyeRow} value={String(row)} onChange={(value) => setRow(Number(value))} options={toOptions(2, 3, 4, 5, 6, 7, 8)} />
            </div>
            <div className="number">
              {t.eyeHeight}
              <Dropdown label={t.eyeHeight} value={String(eyes)} onChange={(value) => setEyes(Number(value))} options={toOptions(1, 2)} />
            </div>
          </>
        )}
      </div>
      <div className="details">
        <label>
          {t.details.name}
          <input name="name" defaultValue={skin?.name ?? t.mySkin} maxLength={100} />
        </label>
        <label>
          {t.details.author}
          <input name="author" defaultValue={skin?.author} maxLength={100} />
        </label>
        <label>
          {t.details.tags}
          <input name="tags" defaultValue={skin?.tags.join(', ')} placeholder={t.tagExample} maxLength={300} />
        </label>
        <label>
          {t.details.notes}
          <textarea name="notes" defaultValue={skin?.notes} rows={2} maxLength={2000} />
        </label>
      </div>
    </div>
  );
}

/** Reads PNGs and files with several skins. What isn't a skin only counts. */
async function readFiles(files: File[]) {
  const found: Skin[] = [];
  let failed = 0;
  for (const file of files) {
    try {
      if (file.size > 95_000_000) throw new Error('Too large');
      const bytes = new Uint8Array(await file.arrayBuffer());
      const skins = bytes[0] === 0x50 && bytes[1] === 0x4b ? await readSkins(bytes) : [await toSkin(bytes, file.name)];
      const usable = skins.filter(({ image }) => image);
      failed += skins.length - usable.length || (skins.length ? 0 : 1);
      found.push(...usable);
    } catch {
      failed++;
    }
  }
  const added = new Date().toLocaleDateString('sv');
  return { found: found.map((skin) => ({ ...skin, added: skin.added ?? added })), failed };
}

/** `children` is the row for the whole file, `explain` turns an error into one the person can read. */
export function Skins({ item, ask, onChange, explain, children }: {
  item?: Item;
  ask: AskFor;
  onChange: () => void;
  explain: (error: unknown) => Error;
  children: ReactNode;
}) {
  const [skins, setSkins] = useState<Skin[] | null>(null);
  const [chosen, setChosen] = useState<Set<string>>(new Set());
  const [search, setSearch] = useState('');
  const [animation, setAnimation] = useState<Animation>('standing');
  const [outer, setOuter] = useState(true);
  const [night, setNight] = useState(false);
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState('');
  const [error, setError] = useState('');
  const [over, setOver] = useState(false);
  const picker = useRef<HTMLInputElement>(null);
  const painting = useRef<Painting>({ pixels: new Uint32Array(), changed: false, slim: false });
  const path = item?.paths[0];
  useEffect(() => {
    let current = true;
    const loading = path ? loadSkins(path) : Promise.resolve([]);
    loading.then((loaded) => current && setSkins(loaded), (problem) => current && setError(explain(problem).message));
    return () => {
      current = false;
    };
  }, [path, explain]);

  const words = search.trim().toLowerCase();
  const visible = skins?.filter(({ name, author, tags }) => [name, author ?? '', ...tags].some((text) => text.toLowerCase().includes(words))) ?? [];
  const picked = visible.filter(({ id }) => chosen.has(id));
  const selected = picked.length ? picked : visible.slice(0, 1);
  const [skin] = selected;
  const pixels = skin?.image && toModern(skin.image);

  const add = async (files: File[]) => {
    if (!files.length) return;
    setBusy(true);
    setError('');
    setMessage('');
    try {
      const { found, failed } = await readFiles(files);
      if (found.length) {
        await changeSkins((library) => addSkins(library, found));
        setChosen(new Set(found.map(({ id }) => id)));
        setSearch('');
        onChange();
      }
      setMessage(found.length ? count('skinsAdded', found.length) : '');
      if (failed) setError(count('noSkins', failed));
    } catch (problem) {
      setError(explain(problem).message);
    }
    setBusy(false);
  };
  const open: AskFor = (question) => {
    setMessage('');
    setError('');
    ask(question);
  };
  /** A copy is only saved once something was painted, because the collection never has the same skin twice. */
  const edit = (old?: Skin, isCopy = false) =>
    open({
      title: isCopy ? t.duplicateSkin : old ? t.editSkin : t.paintNew,
      text: '',
      action: t.save,
      wide: true,
      fields: <SkinEditor skin={isCopy ? { ...old!, name: say('copyOf', { name: old!.name }) } : old} start={old?.image ? toModern(old.image) : getBlank()} resultRef={painting} />,
      run: async (form) => {
        const { pixels: painted, changed, slim } = painting.current;
        const field = (name: string) => String(form.get(name) ?? '').trim();
        // only new details, so an old skin stays 64x32
        const fresh = old && !changed ? old : await toSkin(await writePng({ width: 64, height: 64, pixels: painted }), '');
        const edited: Skin = {
          ...old,
          ...fresh,
          slim,
          name: field('name') || 'Skin',
          author: field('author') || undefined,
          notes: field('notes') || undefined,
          tags: [...new Set(field('tags').split(',').map((tag) => tag.trim()).filter(Boolean))],
          source: old?.source,
          added: old?.added ?? new Date().toLocaleDateString('sv'),
        };
        if (isCopy) {
          if (!changed || skins!.some(({ id }) => id === edited.id)) throw new ApiError('same-skin', '');
          edited.added = new Date().toLocaleDateString('sv');
        }
        await changeSkins((library) => replaceSkin(library, isCopy ? undefined : old?.id, edited));
        setChosen(new Set([edited.id]));
      },
    });
  const share = () =>
    open({
      title: t.shareSkins,
      text: count('shareText', selected.length),
      action: t.share,
      fields: details.map((detail, i) => (
        <label key={detail} className="check">
          <input type="checkbox" name="detail" value={detail} defaultChecked={i < 3} />
          {t.details[detail]}
        </label>
      )),
      run: async (form) => {
        const shared = form.getAll('detail') as Detail[];
        const name = `${selected.length === 1 && shared.includes('name') ? toFileName(skin!.name) : 'Skins'}.kobyteskins`;
        await saveFile([await writeSkins(selected, shared)], name);
        setMessage(say('downloaded', { name }));
      },
    });
  const remove = () => {
    const ids = new Set(selected.map(({ id }) => id));
    open({
      title: selected.length === 1 ? say('deleteSkin', { name: skin!.name }) : count('deleteSkins', selected.length),
      // without any skin left there is no file, and then a computer sends its own again
      text: ids.size === skins!.length ? t.deleteItemText : t.deleteSkinText,
      action: t.delete,
      run: () => changeSkins((library) => library.filter(({ id }) => !ids.has(id))),
    });
  };
  const savePng = () => {
    const name = `${toFileName(skin!.name)}.png`;
    saveFile([skin!.file], name).then(() => setMessage(say('downloaded', { name })), (problem) => setError(explain(problem).message));
  };
  const toggle = (id: string, isChosen: boolean) =>
    setChosen(() => {
      // the first one is shown without being chosen, so it only counts when it is clicked
      const next = new Set(picked.map((one) => one.id));
      if (isChosen) next.add(id);
      else next.delete(id);
      return next;
    });

  return (
    // oxlint-disable-next-line jsx-a11y/no-noninteractive-element-interactions -- files can be dropped, there is a button too
    <section
      className={over ? 'skins-area over' : 'skins-area'}
      aria-labelledby="skins"
      onDragOver={(event) => {
        if (!event.dataTransfer.types.includes('Files')) return;
        event.preventDefault();
        setOver(true);
      }}
      onDragLeave={(event) => {
        if (!event.currentTarget.contains(event.relatedTarget as Node | null)) setOver(false);
      }}
      onDrop={(event) => {
        event.preventDefault();
        setOver(false);
        if (!busy) void add([...event.dataTransfer.files]);
      }}
    >
      <h2 id="skins">{t.skins}</h2>
      <div className="card">
        <div className="actions">
          <button type="button" className="button" disabled={busy || !skins} onClick={() => picker.current?.click()}>
            {t.addSkins}
          </button>
          <button type="button" className="quiet" disabled={busy || !skins} onClick={() => edit()}>
            {t.paintNew}
          </button>
          {skins && skins.length > 1 && (
            <input type="search" value={search} placeholder={t.searchSkins} aria-label={t.searchSkins} onChange={(event) => setSearch(event.currentTarget.value)} />
          )}
        </div>
        <input
          ref={picker}
          type="file"
          accept=".png,.zip,.kobyteskins,image/png"
          multiple
          hidden
          onChange={(event) => {
            const files = [...(event.currentTarget.files ?? [])];
            event.currentTarget.value = '';
            void add(files);
          }}
        />
        <p className="hint" aria-live="polite">
          {busy || (!skins && !error) ? t.loading : message || (skins && !skins.length ? t.skinsEmpty : '')}
        </p>
        {error && <p role="alert">{error}</p>}
        {skins && skins.length > 0 && !visible.length && <p>{t.skinNotFound}</p>}
        {skin && (
          <div className="library">
            <ul className="skins">
              {visible.map((one) => (
                <li key={one.id} className={selected.includes(one) ? 'chosen' : undefined}>
                  <button
                    type="button"
                    aria-pressed={selected.includes(one)}
                    onClick={(event) => (event.ctrlKey || event.metaKey ? toggle(one.id, !chosen.has(one.id)) : setChosen(new Set([one.id])))}
                    onDoubleClick={() => one.image && edit(one)}
                  >
                    <Preview image={one.image} slim={one.slim} />
                    {one.name}
                  </button>
                  {visible.length > 1 && (
                    <input type="checkbox" checked={chosen.has(one.id)} aria-label={say('chooseSkin', { name: one.name })} onChange={(event) => toggle(one.id, event.currentTarget.checked)} />
                  )}
                </li>
              ))}
            </ul>
            <div className="skin">
              {pixels ? (
                <>
                  <SkinView pixels={pixels} slim={skin.slim} animation={animation} outer={outer} night={night} />
                  <Dropdown label={t.animation} value={animation} onChange={(value) => setAnimation(value as Animation)} options={animations.map((one) => ({ value: one, label: t.animations[one], emoji: one }))} />
                  <div className="actions">
                    <Check label={t.outer} checked={outer} onChange={setOuter} />
                    <Check label={t.night} checked={night} onChange={setNight} />
                  </div>
                </>
              ) : (
                <p>{t.skinNotShown}</p>
              )}
              <h3>{selected.length === 1 ? skin.name : count('skinCount', selected.length)}</h3>
              {selected.length === 1 && (
                <>
                  <small>{[skin.author && say('by', { name: skin.author }), ...skin.tags].filter(Boolean).join(', ')}</small>
                  {skin.notes && <p className="notes">{skin.notes}</p>}
                </>
              )}
              <div className="actions">
                {selected.length === 1 && pixels && (
                  <button type="button" className="quiet" disabled={busy} onClick={() => edit(skin)}>
                    {t.edit}
                  </button>
                )}
                {selected.length === 1 && pixels && (
                  <button type="button" className="quiet" disabled={busy} onClick={() => edit(skin, true)}>
                    {t.duplicate}
                  </button>
                )}
                <button type="button" className="quiet" onClick={share}>
                  {t.share}
                </button>
                {selected.length === 1 && (
                  <button type="button" className="quiet" onClick={savePng}>
                    {t.savePng}
                  </button>
                )}
                <button type="button" className="quiet" disabled={busy} onClick={remove}>
                  {t.delete}
                </button>
              </div>
            </div>
          </div>
        )}
        <p className="hint">{t.wearHint}</p>
        {children}
      </div>
    </section>
  );
}
