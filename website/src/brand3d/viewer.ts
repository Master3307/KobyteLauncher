// Shows models on the brand page: they turn slowly, and can be turned by hand. One WebGL canvas that nobody sees draws all of them,
// because browsers only allow a few, and each picture is copied into a normal canvas on the page.
import type { Vector } from './letters';
import { type Moment, rgb } from './motion';
import { type Face, type Model, type Shape, trianglesOf } from './scene';
import { createProgram, GLOWING_COLOUR } from './shader';
import { LOOP } from './surface';

/** Points with their colour, where they are on the glowing surface, and which side of the orange block they are on (1 to 3). */
const VERTEX = `#version 300 es
in vec3 place; in vec3 colour; in vec3 glow; in float side;
uniform mat4 camera; uniform vec3 middle; uniform float up; uniform float size; uniform mat3 turn; uniform vec3 sides[3]; uniform bool changes;
out vec3 inColour; out vec3 onGlow;
void main() {
  gl_Position = camera * vec4(turn * (place * size + vec3(0, up, 0)) + middle, 1);
  inColour = changes ? sides[int(side)] : colour;
  onGlow = glow;
}`;
const FRAGMENT = `#version 300 es
precision highp float;
in vec3 inColour; in vec3 onGlow;
uniform float opacity; uniform float awake;
out vec4 result;
${GLOWING_COLOUR}
void main() { result = vec4(glowing(inColour, inColour, onGlow, awake) * opacity, opacity); }`;

/** `solid` is how many of its corners are not part of a hole. Those come first. */
type Buffer = { data: WebGLVertexArrayObject; buffer: WebGLBuffer; solid: number; count: number };
export type View = { model: Model; canvas: HTMLCanvasElement; movement?: string; blurs?: boolean };
type Shown = View & {
  ground?: Buffer;
  rest: Buffer;
  blocks: Buffer[];
  /** All blocks but the orange one in one piece, so that there are no lines between them. */
  whole?: Buffer;
  distance: number;
  field: number;
  /** Turned by hand: how far around and above. Without it, the model turns by itself. */
  hand?: { yaw: number; pitch: number };
  start: number;
  isVisible: boolean;
  isOld: boolean;
};

const radians = (degrees: number) => (degrees * Math.PI) / 180;
const hasGround = ({ groups }: Model) => groups[0]?.name === 'ground';
/** How far those swing that don't turn all the way: texts, which could not be read from behind, and pictures with something behind them. */
const swingOf = (model: Model) => (model.turnsAround ? 0 : radians(hasGround(model) ? 12 : model.background ? 16 : 32));
/** A full turn, and a swing there and back. In seconds. */
const TURN = 24;
const SWING = 16;
const glowOf = ({ glow }: Face, corner: number) => (glow ? [...glow.at[corner]!, glow.on === 'block' ? 1 + (glow.front ?? 0) / 10 : 2] : [0, 0, 0]);
const calm = matchMedia('(prefers-reduced-motion: reduce)');

/** A place as the viewer sees it: right, up and towards them. */
function seen([x, y, z]: Vector, yaw: number, pitch: number): Vector {
  // things go towards lower x from left to right, and lower z is closer
  const [right, near] = [-x * Math.cos(yaw) - z * Math.sin(yaw), x * Math.sin(yaw) - z * Math.cos(yaw)];
  return [right, y * Math.cos(pitch) - near * Math.sin(pitch), y * Math.sin(pitch) + near * Math.cos(pitch)];
}

/** How far around and above the model is seen from at a moment. */
function angle({ model, hand, start }: Shown, now: number) {
  if (hand) return hand;
  const seconds = calm.matches ? 0 : (now - start) / 1000;
  const swing = swingOf(model);
  const yaw = swing ? Math.sin((seconds * 2 * Math.PI) / SWING) * swing : (seconds * 2 * Math.PI) / TURN;
  return { yaw, pitch: radians(model.pitch) };
}

/** Pictures with a background have their own shape, the others fill the place they have on the page. */
const ratioOf = (model: Model, { clientWidth, clientHeight }: HTMLCanvasElement) => (model.background || !clientHeight ? model.w / model.h : clientWidth / clientHeight);

/**
 * From how far away a model is seen, and how much of it: the same as in the flat picture, or a little more where it would stick out
 * while it turns. From far away it looks like the flat one until it turns, and none of its ends comes too close.
 */
function fit({ model, movement, canvas }: View) {
  const ratio = ratioOf(model, canvas);
  const distance = model.eye ?? Math.max(model.w, model.h) * 24;
  let field = Math.max(model.h / 2, model.w / 2 / ratio) / distance;
  if (model.background) return { distance, field };
  const swing = swingOf(model);
  const points = model.groups.flatMap(({ shapes }) => shapes.flatMap((shape) => shape.points));
  if (model.cube) {
    const { still, edge, turn } = model.cube;
    const own = still.flatMap((shape) => shape.points);
    points.push(...own);
    const played = model.movements.find(({ name }) => name === movement);
    // blocks come from above, and are see-through first
    if (played) {
      let [high, low] = [0, 0];
      for (let step = 0; step < 60; step++) {
        const { blocks, down } = played.at((step / 60) * played.long);
        for (const { y, opacity } of blocks) if (opacity > 0.4) [high, low] = [Math.max(high, -y - down), Math.min(low, -y - down)];
      }
      points.push(...own.flatMap((point) => [high, low].map((move) => point.map((value, axis) => value + turn[axis]![1] * (move / 40) * edge) as Vector)));
    }
  }
  const turns = swing ? [-1, -0.5, 0, 0.5, 1].map((share) => share * swing) : Array.from({ length: 16 }, (_, index) => (index * Math.PI) / 8);
  for (const yaw of turns)
    for (const point of points) {
      const [x, y, near] = seen(point, yaw, radians(model.pitch));
      field = Math.max(field, (1.01 * Math.abs(y)) / (distance - near), (1.01 * Math.abs(x)) / ratio / (distance - near));
    }
  return { distance, field };
}

/** The viewer, or nothing where the browser has no WebGL. `surface` has the pixels of the glowing surface. */
export function createViewer(surface: Uint8Array) {
  const canvas = document.createElement('canvas');
  const found = canvas.getContext('webgl2', { antialias: true, powerPreference: 'low-power' });
  if (!found) return;
  const gl = found;
  const names = [['place', 3], ['colour', 3], ['glow', 3], ['side', 1]] as const;
  const program = createProgram(gl, VERTEX, FRAGMENT, names.map(([name]) => name), surface);
  if (!program) return;
  const uniform = Object.fromEntries(['camera', 'middle', 'up', 'size', 'turn', 'sides', 'changes', 'awake', 'time', 'opacity'].map((name) => [name, gl.getUniformLocation(program, name)]));
  gl.enable(gl.DEPTH_TEST);
  gl.enable(gl.CULL_FACE);
  gl.enable(gl.BLEND);
  gl.blendFunc(gl.ONE, gl.ONE_MINUS_SRC_ALPHA);
  function load(shapes: Shape[], middle: Vector = [0, 0, 0]): Buffer {
    const known = new Map<string, number[]>();
    const colourOf = (colour: string) => {
      if (!known.has(colour)) known.set(colour, rgb(colour).map((part) => part / 255));
      return known.get(colour)!;
    };
    const corners = (areHoles: boolean) => shapes.flatMap((shape) => trianglesOf(shape).filter(([first]) => Boolean(first!.face.isHole) === areHoles).flatMap((three) => three.map(({ point, colour, face, corner }) => [...point.map((value, axis) => value - middle[axis]!), ...colourOf(colour), ...glowOf(face, corner), face.side ?? 0])));
    const solid = corners(false);
    const rows = [...solid, ...corners(true)];
    const data = gl.createVertexArray();
    const buffer = gl.createBuffer();
    gl.bindVertexArray(data);
    gl.bindBuffer(gl.ARRAY_BUFFER, buffer);
    gl.bufferData(gl.ARRAY_BUFFER, new Float32Array(rows.flat()), gl.STATIC_DRAW);
    let offset = 0;
    for (const [index, [, size]] of names.entries()) {
      gl.enableVertexAttribArray(index);
      gl.vertexAttribPointer(index, size, gl.FLOAT, false, 40, offset);
      offset += size * 4;
    }
    return { data, buffer, solid: solid.length, count: rows.length };
  }
  const draw = ({ data, solid, count }: Buffer) => {
    gl.bindVertexArray(data);
    gl.drawArrays(gl.TRIANGLES, 0, solid);
    if (count === solid) return;
    // holes take away what is behind them
    gl.blendFunc(gl.ZERO, gl.ONE_MINUS_SRC_ALPHA);
    gl.drawArrays(gl.TRIANGLES, solid, count - solid);
    gl.blendFunc(gl.ONE, gl.ONE_MINUS_SRC_ALPHA);
  };

  const NONE = [1, 0, 0, 0, 1, 0, 0, 0, 1];
  /** Everything that never moves, or only the ground, which is blurred in some pictures. */
  function drawStill(shown: Shown, part: 'ground' | 'rest') {
    gl.uniform3f(uniform.middle!, 0, 0, 0);
    gl.uniform1f(uniform.up!, 0);
    gl.uniform1f(uniform.size!, 1);
    gl.uniform1f(uniform.opacity!, 1);
    gl.uniform1i(uniform.changes!, 0);
    gl.uniform1f(uniform.awake!, 1);
    gl.uniformMatrix3fv(uniform.turn!, false, NONE);
    const buffer = shown[part];
    if (buffer) draw(buffer);
  }
  function drawCube({ model, blocks, whole }: Shown, moment?: Moment) {
    const { middle, turn, edge, blocks: all } = model.cube!;
    const isWhole = whole && (!moment || moment.blocks.slice(0, 7).every(({ y, opacity }) => Math.abs(y) < 0.01 && opacity > 0.99));
    if (isWhole) draw(whole);
    gl.uniform3fv(uniform.middle!, middle);
    gl.uniformMatrix3fv(uniform.turn!, true, turn.flat());
    for (const position of all.keys()) {
      const index = position + 8 - all.length;
      const isLast = index === 7;
      const { y, opacity } = moment?.blocks[index] ?? { y: 0, opacity: 1 };
      if (opacity < 0.01 || (isWhole && !isLast)) continue;
      // the buffers are around the middle of the cube, so only the height changes
      gl.uniform1f(uniform.up!, (-(y + (isLast ? (moment?.down ?? 0) : 0)) / 40) * edge);
      gl.uniform1f(uniform.opacity!, opacity);
      gl.uniform1i(uniform.changes!, Number(isLast && Boolean(moment)));
      // the block in one colour doesn't turn grey, and doesn't glow either
      gl.uniform1f(uniform.awake!, isLast && moment ? Math.max(0, (moment.strength - 0.35) / 0.65) : 1);
      if (isLast && moment) gl.uniform3fv(uniform.sides!, moment.colours.flatMap((colour) => rgb(colour).map((part) => part / 255)));
      draw(blocks[position]!);
    }
  }

  /** Draws one model into the canvas on the page, or into another one of any size. */
  function paint(shown: Shown, now: number, target = shown.canvas) {
    const { width, height } = target;
    if (!width || !height) return;
    if (canvas.width < width || canvas.height < height) Object.assign(canvas, { width: Math.max(canvas.width, width), height: Math.max(canvas.height, height) });
    gl.viewport(0, canvas.height - height, width, height);
    gl.scissor(0, canvas.height - height, width, height);
    gl.enable(gl.SCISSOR_TEST);
    const { yaw, pitch } = angle(shown, now);
    const [right, up, near] = [0, 1, 2].map((row) => [[1, 0, 0], [0, 1, 0], [0, 0, 1]].map((axis) => seen(axis as Vector, yaw, pitch)[row]!)) as [Vector, Vector, Vector];
    const [close, far] = [Math.max(1, shown.distance * 0.05), shown.distance * 4];
    const [sx, sy] = [height / width / shown.field, 1 / shown.field];
    const [a, b] = [(far + close) / (close - far), (2 * far * close) / (close - far)];
    gl.uniformMatrix4fv(uniform.camera!, false, [0, 1, 2].flatMap((axis) => [right[axis]! * sx, up[axis]! * sy, near[axis]! * a, -near[axis]!]).concat([0, 0, -shown.distance * a + b, shown.distance]));
    const { model, movement, start } = shown;
    const played = model.movements.find(({ name }) => name === movement);
    const moment = played?.at(((now - start) / 1000) % played.long);
    gl.uniform1f(uniform.time!, movement ? ((now - start) / 1000 / LOOP) % 1 : 0);
    const context = target.getContext('2d')!;
    const copy = () => context.drawImage(canvas, 0, 0, width, height, 0, 0, width, height);
    context.clearRect(0, 0, width, height);
    if (model.background) {
      context.fillStyle = model.background;
      context.fillRect(0, 0, width, height);
    }
    gl.clear(gl.COLOR_BUFFER_BIT | gl.DEPTH_BUFFER_BIT);
    drawStill(shown, 'ground');
    if (shown.blurs) {
      context.filter = `blur(${height * 0.012}px)`;
      copy();
      context.filter = 'none';
      gl.clear(gl.COLOR_BUFFER_BIT);
    }
    drawStill(shown, 'rest');
    if (model.cube) drawCube(shown, moment);
    copy();
  }

  const all = new Set<Shown>();
  let frame = 0;
  let cost = 0;
  let last = 0;
  /** Only runs while something moves that can be seen, and less often where drawing takes long. */
  function run(now: number) {
    frame = 0;
    if (now - last >= cost * 2.5) {
      const begin = performance.now();
      for (const shown of all)
        if (shown.isVisible && (shown.isOld || moves(shown))) {
          paint(shown, now);
          shown.isOld = false;
        }
      last = now;
      cost = cost * 0.8 + (performance.now() - begin) * 0.2;
    }
    wake();
  }
  const moves = ({ hand, movement }: Shown) => Boolean(movement) || (!hand && !calm.matches);
  const wake = () => {
    if (!frame && [...all].some((shown) => shown.isVisible && (shown.isOld || moves(shown)))) frame = requestAnimationFrame(run);
  };

  const owner = new WeakMap<Element, Shown>();
  const visible = new IntersectionObserver((entries) => {
    for (const { target, isIntersecting } of entries) {
      const shown = owner.get(target);
      if (shown) [shown.isVisible, shown.isOld] = [isIntersecting, true];
    }
    wake();
  });
  const sizes = new ResizeObserver((entries) => {
    for (const { target, contentRect } of entries) {
      const shown = owner.get(target);
      if (!shown) continue;
      const scale = Math.min(2, devicePixelRatio);
      Object.assign(target, { width: Math.round(contentRect.width * scale), height: Math.round(contentRect.height * scale) });
      shown.isOld = true;
    }
    wake();
  });

  function free({ ground, rest, blocks, whole }: Shown) {
    for (const each of [ground, rest, whole, ...blocks]) {
      if (!each) continue;
      gl.deleteBuffer(each.buffer);
      gl.deleteVertexArray(each.data);
    }
  }

  return {
    /** Shows a model in a canvas, instead of the one that is there. It stays as it was turned. */
    show(view: View) {
      const before = owner.get(view.canvas);
      const { groups, cube } = view.model;
      const isOnGround = hasGround(view.model);
      const shown: Shown = {
        ...view,
        ...(isOnGround && { ground: load(groups[0]!.shapes) }),
        rest: load(groups.slice(isOnGround ? 1 : 0).flatMap(({ shapes }) => shapes)),
        blocks: cube?.blocks.map(({ shapes }) => load(shapes.slice(0, 1))) ?? [],
        ...(cube && !cube.alone && { whole: load([...cube.still.slice(0, 1), ...(cube.rim ? [cube.rim] : [])]) }),
        ...fit(view),
        start: before?.start ?? performance.now(),
        isVisible: before?.isVisible ?? false,
        isOld: true,
        ...(before?.hand && { hand: before.hand }),
      };
      if (before) {
        free(before);
        all.delete(before);
      }
      all.add(shown);
      owner.set(view.canvas, shown);
      visible.observe(view.canvas);
      sizes.observe(view.canvas);
      wake();
    },
    /** Turns a model by hand. Without an angle, it goes back to turning by itself. */
    turn(target: HTMLCanvasElement, by?: { yaw: number; pitch: number }) {
      const shown = owner.get(target);
      if (!shown) return;
      if (by) {
        const { yaw, pitch } = angle(shown, performance.now());
        shown.hand = { yaw: yaw + by.yaw, pitch: Math.min(1.5, Math.max(-1.5, pitch + by.pitch)) };
      } else {
        delete shown.hand;
        shown.start = performance.now();
      }
      shown.isOld = true;
      wake();
    },
    /** A picture of what can be seen now, this many pixels wide. */
    async picture(target: HTMLCanvasElement, width: number) {
      const shown = owner.get(target)!;
      const big = document.createElement('canvas');
      const most = Math.min(width, gl.getParameter(gl.MAX_RENDERBUFFER_SIZE) as number);
      Object.assign(big, { width: most, height: Math.round(most / ratioOf(shown.model, target)) });
      paint(shown, performance.now(), big);
      // the hidden canvas doesn't have to stay that big
      Object.assign(canvas, { width: 1, height: 1 });
      return new Promise<Blob>((resolve, reject) => big.toBlob((blob) => (blob ? resolve(blob) : reject(new Error('no picture')))));
    },
    /** Stops everything, when the page is left or shown flat again. */
    clear() {
      cancelAnimationFrame(frame);
      frame = 0;
      visible.disconnect();
      sizes.disconnect();
      for (const shown of all) {
        free(shown);
        owner.delete(shown.canvas);
      }
      all.clear();
    },
  };
}
