// The glowing surface on the graphics card, for the models of the brand page (viewer.ts) and the block on the home page
// (src/homeGlow.ts).
import { LAYERS, SIGNS, SURFACE } from './surface';

/**
 * Like lightFrom() and lit() in surface.ts: change both together. `at.z` is 1 on the block, 2 on letters and 0 where nothing glows,
 * and on the block a tenth more for each corner until the one that is in front. `awake` goes from 0 to 1 while the block is switched
 * on, and before that it is clean: from the front corner, all signs light up one after the other, the glow floods the sides behind
 * them, and at the end the edges flash once.
 */
export const GLOWING_COLOUR = `
uniform sampler2D block; uniform sampler2D letters; uniform sampler2D signs; uniform sampler2D flow; uniform float time;
vec3 glowing(vec3 plain, vec3 colour, vec3 at, float awake) {
  const float SIGNS = ${SIGNS}.0;
  const float TURN = 6.2831853;
  // for all pixels, because the right size of a texture depends on their neighbours
  vec2 sway = at.xy + 0.04 * sin(TURN * (at.yx + vec2(2.0, 3.0) * time));
  float flowing = (texture(flow, sway + vec2(0, time)).r + texture(flow, sway.yx + vec2(0.37 - time, 0.21)).r) / 2.0;
  float ground = at.z < 1.5 ? texture(block, at.xy).r : texture(letters, at.xy).r;
  vec2 wide = dFdx(at.xy);
  vec2 high = dFdy(at.xy);
  if (at.z < 0.5) return plain;
  float inside = 0.62;
  vec2 cell = floor(fract(at.xy) * SIGNS);
  float near = 0.6;
  float share = 1.0;
  float early = 0.0;
  float flash = 0.0;
  if (at.z < 1.5) {
    vec2 edge = min(at.xy, 1.0 - at.xy);
    inside = smoothstep(0.0, 0.38, min(edge.x, edge.y)) * (1.0 - 0.5 * smoothstep(0.12, 0.68, distance(at.xy, vec2(0.5, 0.52))));
    near = 1.0 - smoothstep(0.1, 0.72, distance((cell + 0.5) / SIGNS, vec2(0.5)));
    if (awake < 0.999) {
      float corner = floor((at.z - 1.0) * 10.0 + 0.5);
      vec2 front = vec2(corner == 1.0 || corner == 2.0, corner > 1.5);
      float away = distance(at.xy, front) / 1.414 + (flowing - 0.5) * 0.3;
      float reach = awake * 1.45;
      share = smoothstep(0.0, 0.16, reach - 0.28 - away);
      early = smoothstep(0.0, 0.1, reach - away) * (1.0 - share);
      flash = exp(-pow((awake - 0.84) / 0.075, 2.0)) * (1.0 - smoothstep(0.0, 0.07, min(edge.x, edge.y)));
    }
  }
  float start = fract(cell.x * 0.618 + cell.y * 0.7549 + cell.x * cell.y * 0.137);
  float often = 2.0 + mod(floor(start * 37.0), 3.0);
  float turn = often * time + start;
  float which = mod(floor(turn), often);
  float strength = pow(sin(TURN / 2.0 * fract(turn)), 4.0) * near;
  vec2 place = fract(at.xy * SIGNS);
  vec2 other = mod(vec2(cell.x * 5.0 + cell.y * 3.0 + which * 7.0, cell.x * 2.0 + cell.y * 7.0 + which * 5.0), SIGNS);
  float stroke = textureGrad(signs, (other + place) / SIGNS, wide, high).r / 2.0;
  vec2 middle = abs(place - 0.5);
  float sign = (1.0 - smoothstep(0.045, 0.085, stroke)) * 0.4 + (1.0 - smoothstep(0.4, 0.47, max(middle.x, middle.y))) * 0.05 - (1.0 - smoothstep(0.0, 0.05, abs(stroke - 0.12))) * 0.07;
  float hot = smoothstep(0.42, 0.8, flowing) * 0.2 + smoothstep(0.62, 0.86, flowing) * 0.05;
  float pale = min(colour.r, min(colour.g, colour.b));
  float light = min(1.0, ground + inside * hot + sign * strength) + share * share * (1.0 - share) * 3.0 + flash * 0.5;
  light += (0.5 - light) * pale * 0.55 - pale * 0.08;
  float power = light < 0.5 ? 0.72 + 0.56 * light : 1.0 + (light - 0.5) * 1.7;
  vec3 result = pow(colour, vec3(1.0 + max(0.0, 0.5 - light) * 1.4)) * power + max(0.0, light - 0.5) * 0.196;
  // the signs before the glow, as if they were hot
  vec3 waiting = mix(plain, mix(min(colour * 1.35 + 0.12, 1.0), vec3(1), 0.45), early * (1.0 - smoothstep(0.045, 0.085, stroke)) * 0.85);
  return mix(waiting, mix(min(result, 1.0), vec3(1), smoothstep(0.72, 1.1, light) * 0.7), share);
}`;

/** Makes a program that uses it, with its textures. `names` are the inputs in the order of their numbers. */
export function createProgram(gl: WebGL2RenderingContext, vertex: string, fragment: string, names: string[], pixels: Uint8Array) {
  const program = gl.createProgram();
  for (const [type, source] of [[gl.VERTEX_SHADER, vertex], [gl.FRAGMENT_SHADER, fragment]] as const) {
    const shader = gl.createShader(type)!;
    gl.shaderSource(shader, source);
    gl.compileShader(shader);
    gl.attachShader(program, shader);
  }
  for (const [index, name] of names.entries()) gl.bindAttribLocation(program, index, name);
  gl.linkProgram(program);
  if (!gl.getProgramParameter(program, gl.LINK_STATUS)) return;
  gl.useProgram(program);
  for (const [layer, name] of LAYERS.entries()) {
    const own = new Uint8Array(SURFACE * SURFACE);
    for (let row = 0; row < SURFACE; row++) own.set(pixels.subarray((row * LAYERS.length + layer) * SURFACE, (row * LAYERS.length + layer + 1) * SURFACE), row * SURFACE);
    gl.activeTexture(gl.TEXTURE0 + layer);
    gl.bindTexture(gl.TEXTURE_2D, gl.createTexture());
    gl.texImage2D(gl.TEXTURE_2D, 0, gl.R8, SURFACE, SURFACE, 0, gl.RED, gl.UNSIGNED_BYTE, own);
    gl.generateMipmap(gl.TEXTURE_2D);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, gl.LINEAR_MIPMAP_LINEAR);
    for (const side of [gl.TEXTURE_WRAP_S, gl.TEXTURE_WRAP_T]) gl.texParameteri(gl.TEXTURE_2D, side, name === 'block' ? gl.CLAMP_TO_EDGE : gl.REPEAT);
    gl.uniform1i(gl.getUniformLocation(program, name), layer);
  }
  return program;
}
