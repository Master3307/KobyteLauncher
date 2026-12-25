// The manager's connection to the server on the website. app/phone/android.ts does the same for the Android app.
import type { Answer } from './api';

/** The key is in a cookie that scripts can't read. The header asks the server for one. */
export async function call(method: string, path: string, body?: object): Promise<Answer> {
  const response = await fetch(path, {
    method,
    headers: { 'X-Kobyte-Client': 'web' },
    ...(body && { body: JSON.stringify(body) }),
  });
  return { status: response.status, text: await response.text() };
}

/** The name in the list of connected devices. */
export const deviceName = 'Browser';

/** There is nothing to save or forget, because the server sets the cookie. */
export const connected = (_token?: string) => Promise.resolve();
export const disconnected = () => Promise.resolve();

/** The browser sends the cookie along, so the address is enough. */
export const picture = (path: string) => Promise.resolve(path);

/** A small file, to show what is in it. */
export async function load(path: string) {
  const response = await fetch(path);
  if (!response.ok) throw new Error(`${path}: ${response.status}`);
  return new Uint8Array(await response.arrayBuffer());
}

export async function upload(path: string, file: Uint8Array<ArrayBuffer>): Promise<Answer> {
  const response = await fetch(path, { method: 'PUT', body: file });
  return { status: response.status, text: await response.text() };
}

/** Large files are stored in parts. */
export async function download(paths: string[], name: string) {
  const parts: Blob[] = [];
  for (const path of paths) {
    const response = await fetch(path);
    if (!response.ok) throw new Error(`${path}: ${response.status}`);
    parts.push(await response.blob());
  }
  await save(parts, name);
}

export async function save(parts: BlobPart[], name: string) {
  const link = document.createElement('a');
  link.href = URL.createObjectURL(new Blob(parts));
  link.download = name;
  link.click();
  setTimeout(() => URL.revokeObjectURL(link.href), 60_000);
}
