import type { Answer } from './api';

// The key is in a cookie that scripts can't read. The header asks the server for one.
export async function call(method: string, path: string, body?: object): Promise<Answer> {
  const response = await fetch(path, {
    method,
    headers: { 'X-Kobyte-Client': 'web' },
    ...(body && { body: JSON.stringify(body) }),
  });
  return { status: response.status, text: await response.text() };
}

export const deviceName = 'Browser';

export const connected = (_token?: string) => Promise.resolve();
export const disconnected = () => Promise.resolve();

export const picture = (path: string) => Promise.resolve(path);

/** Large files are stored in parts. */
export async function download(paths: string[], name: string) {
  const parts: Blob[] = [];
  for (const path of paths) {
    const response = await fetch(path);
    if (!response.ok) throw new Error(`${path}: ${response.status}`);
    parts.push(await response.blob());
  }
  const link = document.createElement('a');
  link.href = URL.createObjectURL(new Blob(parts));
  link.download = name;
  link.click();
  setTimeout(() => URL.revokeObjectURL(link.href), 60_000);
}
