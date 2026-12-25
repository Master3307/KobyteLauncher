import { expect, test } from 'vitest';
import { toItems, toPack, readRequest } from './api';

const a = 'a'.repeat(64);
const b = 'b'.repeat(64);
const file = (path: string, changed = 1) => ({ path, size: 10, changed });

test('parts become one item, in order, and unfinished uploads are not offered', () => {
  const [world, ...others] = toItems([
    file(`worlds/My+Pack/New+World/${a}-2-2`),
    file(`worlds/My+Pack/New+World/${a}-1-2`),
    file(`worlds/My+Pack/New+World/${b}-1-3`, 9),
    file(`packs/Half/${a}-1-2`),
    file('something else'),
  ]);
  expect(others).toEqual([]);
  expect(world).toMatchObject({ kind: 'worlds', names: ['My Pack', 'New World'], size: 30, changed: 1 });
  expect(world!.paths).toEqual([`worlds/My+Pack/New+World/${a}-1-2`, `worlds/My+Pack/New+World/${a}-2-2`]);
  expect(world!.all).toHaveLength(3);
});

test('a pack list only links to Modrinth', () => {
  const pack = toPack(
    JSON.stringify({
      name: 'P',
      dependencies: { minecraft: '1.21', 'fabric-loader': '0.17' },
      files: [
        { path: 'mods/a.jar', downloads: ['https://cdn.modrinth.com/data/AANobbMI/versions/x/a.jar'] },
        { path: 'mods/b.jar', downloads: ['javascript:alert(1)'] },
      ],
    }),
  );
  expect(pack).toMatchObject({ minecraft: '1.21', loader: 'Fabric 0.17' });
  expect(pack.mods).toEqual([
    { name: 'a.jar', page: 'https://modrinth.com/mod/AANobbMI' },
    { name: 'b.jar', page: null },
  ]);
});

test('only a waiting launcher on this computer can be answered', () => {
  const challenge = 'a'.repeat(64);
  expect(readRequest(`#port=40123&challenge=${challenge}&device=My+PC`)).toEqual({ port: 40123, challenge, device: 'My PC' });
  for (const hash of ['', '#port=80&challenge=' + challenge, `#port=1.example.com&challenge=${challenge}`, `#port=40123@example.com&challenge=${challenge}`, '#port=40123&challenge=x'])
    expect(readRequest(hash)).toBeNull();
});
