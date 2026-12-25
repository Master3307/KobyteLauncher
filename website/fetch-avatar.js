// Saves Master3307's Discord picture and its frame into the website, so visitors never connect to Discord.
// Uses the profile API from the HomeSite repo. If it can't be reached, the saved pictures stay as they are.
import { mkdir, writeFile } from 'node:fs/promises';

const api = 'https://discord-api.master3307.org/';

/** Only from Discord's own server and only the type we expect, because the file ends up on our website. */
async function download(address, type) {
  const url = new URL(address);
  if (url.origin !== 'https://cdn.discordapp.com') throw new Error(`unexpected address: ${address}`);
  const response = await fetch(url, { signal: AbortSignal.timeout(10_000) });
  if (!response.ok || response.headers.get('content-type') !== type) throw new Error(`no ${type} at ${address}`);
  return Buffer.from(await response.arrayBuffer());
}

try {
  const response = await fetch(api, { signal: AbortSignal.timeout(10_000) });
  if (!response.ok) throw new Error(`${api} answered ${response.status}`);
  const { avatar, avatar_decoration: frame } = await response.json();

  // The still versions: ".webp" of an animated picture, and "passthrough=false" for the frame.
  const picture = await download(avatar.replace(/\.\w+(\?.*)?$/, '.webp?size=256'), 'image/webp');
  const framePicture = frame && (await download(`${frame.split('?')[0]}?size=160&passthrough=false`, 'image/png'));

  await mkdir('public/author', { recursive: true });
  await writeFile('public/author/avatar.webp', picture);
  if (framePicture) await writeFile('public/author/frame.png', framePicture);
  await writeFile('src/author.json', `${JSON.stringify({ frame: Boolean(framePicture) })}\n`);
} catch (error) {
  console.warn(`Discord picture not updated: ${error.message}`);
}
