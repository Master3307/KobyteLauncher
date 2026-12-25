// The player in 3D, drawn pixel by pixel without the graphics card. The same as SkinModel.java in the launcher, without
// capes. The measures are those of Minecraft: the head is 8 wide, the player 32 high. X goes right, Y down and Z to the
// viewer.
import type { Pixels } from './skinPainting';

export const animations = ['standing', 'walking', 'running', 'waving', 'crouching', 'sitting', 'flying'] as const;
export type Animation = (typeof animations)[number];
type Vector = [number, number, number];

const [HEAD, BODY, RIGHT_ARM, LEFT_ARM, RIGHT_LEG, LEFT_LEG] = [0, 1, 2, 3, 4, 5] as const;
/** Where the parts turn. */
const JOINTS: Vector[] = [[0, 8, 0], [0, 20, 0], [-5, 10, 0], [5, 10, 0], [-2, 20, 0], [2, 20, 0]];
/** Where each part is on the skin: u and v of the inner layer, then of the outer one. */
const TEXTURES = [[0, 0, 32, 0], [16, 16, 16, 32], [40, 16, 40, 32], [32, 48, 48, 48], [0, 16, 0, 32], [16, 48, 0, 48]] as const;

export class SkinModel {
  yaw = 0.5;
  pitch = 0.15;
  animation: Animation = 'standing';
  /** Seconds since the animation started. */
  time = 0;
  slim = false;
  outer = true;
  /** At night only the glowing pixels are bright. */
  night = false;
  skin: Pixels = new Uint32Array(64 * 64);
  glowing = new Set<number>();
  private width = 0;
  private height = 0;
  private pixels = new Uint32Array();
  private depths = new Float32Array();
  /** For each pixel, which one of the skin it shows, or -1. */
  private places = new Int16Array();
  private angles: Vector[] = [];
  private lift = 0;

  /** The player in the middle, everything else see-through. Each pixel is 0xAARRGGBB. */
  draw(width: number, height: number) {
    this.width = width;
    this.height = height;
    this.pixels = new Uint32Array(width * height);
    this.depths = new Float32Array(width * height).fill(-Infinity);
    this.places = new Int16Array(width * height).fill(-1);
    this.move();
    const arm = this.slim ? 3 : 4;
    // what can be looked through comes last, on top of what is behind it
    for (const solid of [true, false]) {
      this.drawPart(HEAD, -4, 0, -4, 8, 8, 8, 0.5, solid);
      this.drawPart(BODY, -4, 8, -2, 8, 12, 4, 0.25, solid);
      this.drawPart(RIGHT_ARM, -4 - arm, 8, -2, arm, 12, 4, 0.25, solid);
      this.drawPart(LEFT_ARM, 4, 8, -2, arm, 12, 4, 0.25, solid);
      this.drawPart(RIGHT_LEG, -4, 20, -2, 4, 12, 4, 0.25, solid);
      this.drawPart(LEFT_LEG, 0, 20, -2, 4, 12, 4, 0.25, solid);
    }
    return this.pixels;
  }

  /** The place on the skin that was drawn there, or null. */
  getPlace(x: number, y: number) {
    const place = x < 0 || y < 0 || x >= this.width || y >= this.height ? -1 : this.places[Math.floor(y) * this.width + Math.floor(x)]!;
    return place < 0 ? null : { x: place % 64, y: place >> 6 };
  }

  /** Bends the parts for this moment. The angles are around X, Y and Z. */
  private move() {
    const { time } = this;
    const { sin, cos, abs } = Math;
    const breath = sin(time * 1.7) * 0.03;
    const angles: Vector[] = [[0, 0, 0], [0, 0, 0], [0, 0, 0.05 + breath], [0, 0, -0.05 - breath], [0, 0, 0], [0, 0, 0]];
    this.lift = 0;
    switch (this.animation) {
      case 'walking':
      case 'running': {
        const runs = this.animation === 'running';
        const step = cos(time * (runs ? 11 : 6.5)) * (runs ? 1.1 : 0.6);
        angles[RIGHT_ARM]![0] = angles[LEFT_LEG]![0] = step;
        angles[LEFT_ARM]![0] = angles[RIGHT_LEG]![0] = -step;
        if (runs) this.lift = abs(sin(time * 11));
        break;
      }
      case 'waving':
        angles[LEFT_ARM]![2] = -2.7 + sin(time * 9) * 0.3;
        angles[HEAD]![2] = sin(time * 4.5) * 0.06;
        break;
      case 'crouching':
        angles[BODY]![0] = -0.4;
        break;
      case 'sitting':
        angles[RIGHT_LEG] = [1.4, -0.2, 0];
        angles[LEFT_LEG] = [1.4, 0.2, 0];
        angles[RIGHT_ARM]![0] = angles[LEFT_ARM]![0] = 0.6;
        this.lift = -9;
        break;
      case 'flying':
        angles[RIGHT_LEG]![0] = sin(time * 2.5) * 0.12 - 0.1;
        angles[LEFT_LEG]![0] = -sin(time * 2.5) * 0.12 - 0.1;
        angles[RIGHT_ARM]![2] = 0.35 + sin(time * 2) * 0.08;
        angles[LEFT_ARM]![2] = -0.35 - sin(time * 2) * 0.08;
        this.lift = 0.5 + sin(time * 2) * 1.2;
        break;
      default:
    }
    this.angles = angles;
  }

  private drawPart(part: number, x: number, y: number, z: number, w: number, h: number, d: number, bigger: number, solid: boolean) {
    const [u, v, outerU, outerV] = TEXTURES[part]!;
    this.drawBox(part, x, y, z, w, h, d, 0, u, v, solid);
    if (this.outer) this.drawBox(part, x, y, z, w, h, d, bigger, outerU, outerV, solid);
  }

  /** All six sides, laid out like every box in Minecraft: right, front, left and back in a row, top and bottom above. */
  private drawBox(part: number, x: number, y: number, z: number, w: number, h: number, d: number, b: number, u: number, v: number, solid: boolean) {
    const [x1, y1, z1, x2, y2, z2] = [x - b, y - b, z - b, x + w + b, y + h + b, z + d + b];
    this.drawSide(part, [x1, y1, z1], [x1, y1, z2], [x1, y2, z1], u, v + d, d, h, false, solid);
    this.drawSide(part, [x1, y1, z2], [x2, y1, z2], [x1, y2, z2], u + d, v + d, w, h, false, solid);
    this.drawSide(part, [x2, y1, z2], [x2, y1, z1], [x2, y2, z2], u + d + w, v + d, d, h, false, solid);
    this.drawSide(part, [x2, y1, z1], [x1, y1, z1], [x2, y2, z1], u + 2 * d + w, v + d, w, h, false, solid);
    this.drawSide(part, [x1, y1, z1], [x2, y1, z1], [x1, y1, z2], u + d, v, w, d, false, solid);
    this.drawSide(part, [x1, y2, z1], [x2, y2, z1], [x1, y2, z2], u + d + w, v, w, d, true, solid);
  }

  /**
   * Goes through the pixels of the picture and looks up which one of the skin is there.
   *
   * @param flipped the texture is seen from behind, like at the bottom of each box
   */
  private drawSide(part: number, corner: Vector, right: Vector, down: Vector, u: number, v: number, w: number, h: number, flipped: boolean, solid: boolean) {
    const o = this.turn(part, corner);
    const a = this.turn(part, right).map((value, i) => value - o[i]!) as Vector;
    const b = this.turn(part, down).map((value, i) => value - o[i]!) as Vector;
    const size = a[0] * b[1] - a[1] * b[0];
    // turned away, or seen exactly from the side
    if (flipped ? size > -1e-6 : size < 1e-6) return;
    const range = (axis: 0 | 1, end: number) => [
      Math.max(0, Math.floor(o[axis] + Math.min(0, a[axis]) + Math.min(0, b[axis]))),
      Math.min(end - 1, Math.ceil(o[axis] + Math.max(0, a[axis]) + Math.max(0, b[axis]))),
    ] as const;
    const [left, last] = range(0, this.width);
    const [top, bottom] = range(1, this.height);
    const light = this.night ? 0.22 : getLight(a, b, flipped);
    for (let y = top; y <= bottom; y++)
      for (let x = left; x <= last; x++) {
        const [px, py] = [x + 0.5 - o[0], y + 0.5 - o[1]];
        const s = (px * b[1] - py * b[0]) / size;
        const t = (py * a[0] - px * a[1]) / size;
        if (s < 0 || t < 0 || s >= 1 || t >= 1) continue;
        const place = (v + Math.floor(t * h)) * 64 + u + Math.floor(s * w);
        const colour = this.skin[place]!;
        const alpha = colour >>> 24;
        // the inner layer is never see-through in the game, but empty pixels are easier to find here
        if (alpha === 0 || (alpha === 255) !== solid) continue;
        const depth = o[2] + s * a[2] + t * b[2];
        const i = y * this.width + x;
        if (depth < this.depths[i]!) continue;
        const shown = this.glowing.has(colour) ? colour : shade(colour, light);
        this.depths[i] = depth;
        this.pixels[i] = solid ? shown : blend(shown, this.pixels[i]!);
        this.places[i] = place;
      }
  }

  /** From the model to the picture. The third number is how near it is. */
  private turn(part: number, point: Vector): Vector {
    let [x, y, z] = this.bend(part, point);
    if (this.animation === 'crouching' && (part === HEAD || part === RIGHT_ARM || part === LEFT_ARM)) {
      // they hang on the body, which leans forward
      const joint = JOINTS[part]!;
      const moved = this.bend(BODY, joint);
      [x, y, z] = [x + moved[0] - joint[0], y + moved[1] - joint[1], z + moved[2] - joint[2]];
    }
    y -= 16 + this.lift;
    [x, z] = rotate(x, z, this.yaw);
    const [ry, rz] = rotate(y, z, this.pitch);
    // 40 high leaves space for a jump and a lifted arm
    const scale = Math.min(this.width / 24, this.height / 40);
    return [this.width / 2 + x * scale, this.height / 2 + ry * scale, rz];
  }

  private bend(part: number, point: Vector): Vector {
    const angle = this.angles[part]!;
    const joint = JOINTS[part]!;
    let [x, y, z] = [point[0] - joint[0], point[1] - joint[1], point[2] - joint[2]];
    [x, y] = rotate(x, y, -angle[2]);
    [x, z] = rotate(x, z, angle[1]);
    // forward means that what hangs down comes to the viewer
    [y, z] = rotate(y, z, -angle[0]);
    return [x + joint[0], y + joint[1], z + joint[2]];
  }
}

const rotate = (a: number, b: number, angle: number) =>
  [a * Math.cos(angle) + b * Math.sin(angle), b * Math.cos(angle) - a * Math.sin(angle)] as const;

/** It comes from the top left, in front of the player. */
function getLight(a: Vector, b: Vector, flipped: boolean) {
  // in the picture's directions, but the depth isn't scaled like the rest, so it is only an estimate
  const scale = Math.max(1, Math.sqrt(Math.max(a[0] ** 2 + a[1] ** 2, b[0] ** 2 + b[1] ** 2)) / 8);
  const nx = (a[1] * b[2] - a[2] * b[1]) * scale;
  const ny = (a[2] * b[0] - a[0] * b[2]) * scale;
  const nz = a[0] * b[1] - a[1] * b[0];
  const amount = (nx * 0.35 + ny * 0.6 + nz * 0.7) / (Math.hypot(nx, ny, nz) * (flipped ? -1 : 1));
  return 0.6 + 0.4 * Math.max(0, Math.min(1, amount));
}

const shade = (colour: number, light: number) =>
  ((colour & 0xff000000) | ((((colour >> 16) & 255) * light) << 16) | ((((colour >> 8) & 255) * light) << 8) | ((colour & 255) * light)) >>> 0;

function blend(top: number, below: number) {
  const alpha = top >>> 24;
  const belowAlpha = ((below >>> 24) * (255 - alpha)) / 255;
  const all = alpha + belowAlpha;
  if (!all) return 0;
  const mix = (shift: number) => Math.min(255, (((top >> shift) & 255) * alpha + ((below >> shift) & 255) * belowAlpha) / all) << shift;
  return ((all << 24) | mix(16) | mix(8) | mix(0)) >>> 0;
}
