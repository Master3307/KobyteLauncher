// What the public and the admin server have in common.
import { argon2, createHash, createHmac, randomBytes, randomInt, timingSafeEqual } from 'node:crypto';
import { promisify } from 'node:util';

/** In milliseconds, like all times on the servers. */
export const DAY = 86_400_000;
/** SHA-256, for random keys and codes. Passwords need derive(), which is slow on purpose. */
export const hash = (text) => createHash('sha256').update(text).digest('hex');
/** Without I, O, 0 and 1, which look alike. */
const letters = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
/** A random code that people can read and type. */
export const code = (length) => Array.from({ length }, () => letters[randomInt(letters.length)]).join('');

const argon = promisify(argon2);
/** Passwords are only kept like this. OWASP recommends at least 19 MiB and 2 passes. */
export const derive = (password, salt) =>
  argon('argon2id', { message: Buffer.from(password.normalize()), nonce: salt, parallelism: 1, tagLength: 32, memory: 19_456, passes: 2 });

const base32 = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ234567';
/** The key an authenticator app is set up with. */
export const newSecret = () => Array.from(randomBytes(32), (byte) => base32[byte & 31]).join('');
/** The bytes behind such a key. */
function fromBase32(text) {
  const bits = [...text].map((letter) => base32.indexOf(letter).toString(2).padStart(5, '0')).join('');
  return Buffer.from(bits.match(/.{8}/g).map((byte) => Number.parseInt(byte, 2)));
}
/** The six digits an authenticator app shows in this half minute (RFC 6238). */
export function appCode(secret, step = Math.floor(Date.now() / 30_000)) {
  const counter = Buffer.alloc(8);
  counter.writeBigUInt64BE(BigInt(step));
  const mac = createHmac('sha1', fromBase32(secret)).update(counter).digest();
  return String((mac.readUInt32BE(mac.at(-1) & 15) & 0x7fffffff) % 1_000_000).padStart(6, '0');
}

/**
 * Checks a code of an authenticator app. Each works once, and whoever knows the password but not the code is stopped
 * after a few tries.
 *
 * @param state a row with secret, last_step, wrong_codes and locked_until
 * @returns if the code is right (`ok`), and the last three as they have to be saved
 */
export function checkAppCode({ secret, last_step, wrong_codes, locked_until }, given) {
  if (locked_until > Date.now()) return { ok: false, last_step, wrong_codes, locked_until };
  const now = Math.floor(Date.now() / 30_000);
  const step = [now - 1, now, now + 1].find(
    (candidate) => candidate > last_step && /^\d{6}$/.test(given ?? '') && timingSafeEqual(Buffer.from(appCode(secret, candidate)), Buffer.from(String(given))),
  );
  if (step) return { ok: true, last_step: step, wrong_codes: 0, locked_until: 0 };
  const wrong = wrong_codes + 1;
  const wait = wrong % 5 === 0 ? Math.min(15 * 2 ** (wrong / 5 - 1), 24 * 60) * 60_000 : 0;
  return { ok: false, last_step, wrong_codes: wrong, locked_until: wait && Date.now() + wait };
}

/** An answer for the person, unlike other errors, which are only written to the server's log. */
export class Refused extends Error {
  constructor(status, error, message) {
    super(message);
    this.status = status;
    this.error = error;
  }
}

/** If this name works as a file on every system and can't leave the folder it is put in. */
export function isSafePath(path) {
  return (
    path.length <= 300 &&
    !/[\p{Cc}\\:*?"<>|]/u.test(path) &&
    !path.split('/').some((part) => part === '' || part === '.' || part === '..' || /[. ]$/.test(part))
  );
}

/** Addresses stay in memory for the length of the limit and are never written down. */
export function createLimits() {
  const tries = new Map();
  const count = (key, most, minutes) => {
    const now = Date.now();
    const entry = tries.get(key);
    if (!entry || entry.until < now) tries.set(key, { count: 1, until: now + minutes * 60_000 });
    else if (++entry.count > most) throw new Refused(429, 'too-many', 'Too many tries. Please wait a while');
  };
  return {
    count,
    limit(request, action, most, minutes) {
      const address = String(request.headers['cf-connecting-ip'] ?? request.socket.remoteAddress);
      // an IPv6 customer gets a whole /64
      count(`${action} ${address.includes(':') ? address.split(':').slice(0, 4).join(':') : address}`, most, minutes);
    },
    clean() {
      const now = Date.now();
      for (const [key, { until }] of tries) if (until < now) tries.delete(key);
    },
  };
}

/** The body of a request, refused as soon as it has more than `most` bytes. */
export async function readBytes(request, most) {
  const chunks = [];
  let size = 0;
  for await (const chunk of request) {
    size += chunk.length;
    if (size > most) throw new Refused(413, 'too-large', 'This request is too large');
    chunks.push(chunk);
  }
  return Buffer.concat(chunks);
}

/** The body of a request as an object. Everything in it still has to be checked. */
export async function readJson(request, most = 10_000) {
  const text = (await readBytes(request, most)).toString();
  try {
    const data = JSON.parse(text || '{}');
    if (data && typeof data === 'object') return data;
  } catch {
    // refused below
  }
  throw new Refused(400, 'bad-json', 'This request is not valid');
}

/** Only PNG, because an SVG can contain scripts. */
export function checkPicture(data, most) {
  const isPng = data.length > 33 && data.subarray(0, 8).equals(Buffer.from([137, 80, 78, 71, 13, 10, 26, 10])) && data.toString('latin1', 12, 16) === 'IHDR';
  if (!isPng) throw new Refused(400, 'bad-picture', 'The picture has to be a PNG file');
  const [width, height] = [data.readUInt32BE(16), data.readUInt32BE(20)];
  if (!width || !height || width > most || height > most) throw new Refused(400, 'bad-picture', `The picture can be at most ${most} × ${most} pixels`);
}

/** Answers with a PNG that no browser keeps, because it can belong to a person. */
export function sendPicture(response, data) {
  response.writeHead(200, { 'Content-Type': 'image/png', 'Content-Length': data.length, 'X-Content-Type-Options': 'nosniff', 'Cache-Control': 'no-store' });
  response.end(data);
}

/** The value of a cookie, or undefined. */
export function readCookie(request, name) {
  const pairs = (request.headers.cookie ?? '').split(';').map((pair) => pair.trim());
  return pairs.find((pair) => pair.startsWith(`${name}=`))?.slice(name.length + 1);
}

/** __Host- makes the browser insist on https and on this exact address. */
export const cookie = (name, value, seconds) => `${name}=${value}; Path=/; Max-Age=${seconds}; Secure; HttpOnly; SameSite=Strict`;

/** A cookie is sent by the browser on its own, so a change also has to come from our own pages. */
export function checkOrigin(request, origin) {
  if (!['GET', 'HEAD'].includes(request.method) && request.headers.origin !== origin)
    throw new Refused(403, 'origin', 'This request came from another page');
}

/** Sends what answer() returns as JSON. If it returns undefined, it has sent something itself. */
export const listener = (answer) => async (request, response) => {
  let status = 200;
  let result;
  try {
    result = await answer(request, response);
  } catch (error) {
    if (response.headersSent) return response.destroy();
    if (error instanceof URIError) error = new Refused(400, 'bad-path', 'This address is not valid');
    if (error instanceof Refused) result = { error: error.error, message: error.message };
    else {
      if (error.code !== 'ECONNRESET' && error.code !== 'ERR_STREAM_PREMATURE_CLOSE') console.error(error);
      result = { error: 'server', message: 'Something went wrong on the server' };
    }
    status = error.status ?? 500;
  }
  if (result === undefined) return undefined;
  // The rest of a refused upload is not worth reading.
  if (!request.complete) response.setHeader('Connection', 'close');
  response.writeHead(status, {
    'Content-Type': 'application/json',
    'Cache-Control': 'no-store',
    'X-Content-Type-Options': 'nosniff',
  });
  return response.end(JSON.stringify(result));
};
