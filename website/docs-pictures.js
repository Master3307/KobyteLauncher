// Turns the pictures that `./gradlew docsPictures` took of the launcher into the ones of the documentation. Needs cwebp.
// Run it after the launcher's look changed: node docs-pictures.js
import { execFileSync } from 'node:child_process';
import { mkdirSync, readdirSync, readFileSync, writeFileSync } from 'node:fs';

const from = '../build/docsPictures/';
const to = 'public/docs/pictures/';
/** How much of a picture is shown, from the top. The rest of these pages is empty. */
const heights = { instances: 1080, servers: 640, 'settings-backups': 640, 'edit-mods': 560, commands: 1100, 'settings-sync': 640, 'other-launchers': 640 };

mkdirSync(to, { recursive: true });
const sizes = {};
for (const file of readdirSync(from).filter((name) => name.endsWith('.png')).toSorted()) {
  const name = file.replace(/-(dark|light)\.png$/, '');
  const png = readFileSync(from + file);
  const width = png.readUInt32BE(16);
  const height = Math.min(png.readUInt32BE(20), heights[name] ?? Infinity);
  execFileSync('cwebp', ['-quiet', '-q', '82', '-m', '6', '-crop', '0', '0', width, height, from + file, '-o', `${to}${file.replace('.png', '.webp')}`].map(String));
  // they have twice as many pixels as the launcher's window
  sizes[name] = [width / 2, height / 2];
}
writeFileSync('src/docs/pictures.json', `${JSON.stringify(sizes, null, 2)}\n`);
console.log(sizes);
