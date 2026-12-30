import{a as e,i as t}from"./layers-Sjh0PCMP.js";var n=`
uniform sampler2D block; uniform sampler2D letters; uniform sampler2D signs; uniform sampler2D flow; uniform float time;
vec3 glowing(vec3 plain, vec3 colour, vec3 at, float awake) {
  const float TURN = 6.2831853;
  // for all pixels, because the right size of a texture depends on their neighbours
  vec2 sway = at.xy + 0.04 * sin(TURN * (at.yx + vec2(2.0, 3.0) * time));
  float flowing = (texture(flow, sway + vec2(0, time)).r + texture(flow, sway.yx + vec2(0.37 - time, 0.21)).r) / 2.0;
  float ground = at.z < 1.5 ? texture(block, at.xy).r : texture(letters, at.xy).r;
  // two sets of signs, each with the place a little beside it, for a shade as if the lines were raised
  vec2 other = at.yx + vec2(0.37, 0.61);
  vec4 near = vec4(texture(signs, at.xy, -1.0).r, texture(signs, at.xy - 0.007, -1.0).r, texture(signs, other, -1.0).r, texture(signs, other - 0.007, -1.0).r) * ${e};
  // lines never get thinner than what can be seen, or they would be gone on a small block
  float pixel = 0.3 * max(length(dFdx(at.xy)), length(dFdy(at.xy)));
  float phase = TURN * (time + 1.6 * texture(flow, at.xy).r + 0.5 * (at.x + at.y));
  if (at.z < 0.5) return plain;
  float inside = 0.62;
  float strength = 0.5;
  float share = 1.0;
  float early = 0.0;
  float flash = 0.0;
  if (at.z < 1.5) {
    vec2 edge = min(at.xy, 1.0 - at.xy);
    inside = smoothstep(0.0, 0.38, min(edge.x, edge.y)) * (1.0 - 0.5 * smoothstep(0.12, 0.68, distance(at.xy, vec2(0.5, 0.52))));
    strength = 0.35 + 0.65 * inside;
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
  vec4 lines = 1.0 - smoothstep(0.0028, 0.0074 + pixel, near);
  // where the light passes, one set goes dark and the other one lights up
  vec2 shown = smoothstep(-0.05, 0.85, vec2(1, -1) * sin(phase));
  float sign = dot(lines.xz * 0.4 - lines.yw * (1.0 - lines.xz) * 0.08, shown);
  float hot = smoothstep(0.42, 0.8, flowing) * 0.2 + smoothstep(0.62, 0.86, flowing) * 0.05;
  float pale = min(colour.r, min(colour.g, colour.b));
  float light = min(1.0, ground + inside * hot + sign * strength) + share * share * (1.0 - share) * 3.0 + flash * 0.5;
  light += (0.5 - light) * pale * 0.55 - pale * 0.08;
  float power = light < 0.5 ? 0.72 + 0.56 * light : 1.0 + (light - 0.5) * 1.7;
  vec3 result = pow(colour, vec3(1.0 + max(0.0, 0.5 - light) * 1.4)) * power + max(0.0, light - 0.5) * 0.196;
  // the signs before the glow, as if they were hot
  vec3 waiting = mix(plain, mix(min(colour * 1.35 + 0.12, 1.0), vec3(1), 0.45), early * lines.x * 0.85);
  return mix(waiting, mix(min(result, 1.0), vec3(1), smoothstep(0.72, 1.1, light) * 0.7), share);
}`;function r(e,n,r,i,a){let o=e.createProgram();for(let[t,i]of[[e.VERTEX_SHADER,n],[e.FRAGMENT_SHADER,r]]){let n=e.createShader(t);e.shaderSource(n,i),e.compileShader(n),e.attachShader(o,n)}for(let[t,n]of i.entries())e.bindAttribLocation(o,t,n);if(e.linkProgram(o),e.getProgramParameter(o,e.LINK_STATUS)){e.useProgram(o);for(let[n,r]of t.entries()){let i=new Uint8Array(262144);for(let e=0;e<512;e++)i.set(a.subarray((e*t.length+n)*512,(e*t.length+n+1)*512),e*512);e.activeTexture(e.TEXTURE0+n),e.bindTexture(e.TEXTURE_2D,e.createTexture()),e.texImage2D(e.TEXTURE_2D,0,e.R8,512,512,0,e.RED,e.UNSIGNED_BYTE,i),e.generateMipmap(e.TEXTURE_2D),e.texParameteri(e.TEXTURE_2D,e.TEXTURE_MIN_FILTER,e.LINEAR_MIPMAP_LINEAR);for(let t of[e.TEXTURE_WRAP_S,e.TEXTURE_WRAP_T])e.texParameteri(e.TEXTURE_2D,t,r===`block`?e.CLAMP_TO_EDGE:e.REPEAT);e.uniform1i(e.getUniformLocation(o,r),n)}return o}}export{r as n,n as t};