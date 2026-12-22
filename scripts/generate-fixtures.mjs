// Writes renderer fixtures by running the design's own frame(). Usage: node scripts/generate-fixtures.mjs
import { readFileSync, writeFileSync } from 'node:fs';

const root = new URL('..', import.meta.url);
const html = readFileSync(new URL('design/weather-glyph-ui-v1.html', root), 'utf8');
const start = html.indexOf('const W=[');
const end = html.indexOf('const S=new Map');
if (start < 0 || end < start) throw new Error('frame() not found in the design');
const frame = new Function(html.slice(start, end) + 'return frame;')();

const conditions = ['clear', 'night', 'partly', 'cloudy', 'rain', 'storm', 'snow', 'fog'];
const times = [0, 0.1, 0.35, 0.7, 1.05, 1.6, 2.35, 3.9, 7.77];
const rows = [];
// Row: view condition temp old time values. "-" means not used by that view.
const add = (v, c, temp, old, t) => {
  const values = [...frame({ v, c, t: temp, old }, t)].map(x => String(Math.round(x * 1e6) / 1e6));
  rows.push([v, c ?? '-', temp ?? '-', old ? 1 : 0, t, values.join(',')].join(' '));
};
for (const c of conditions) for (const t of times) add('now', c, 24, false, t);
for (const temp of [0, 1, -1, -3, -12, 11, 100, 104, 111, -100]) add('now', 'snow', temp, false, 0.35);
for (const c of conditions) add('now', c, 22, true, 0.35);
for (const t of times) add('none', undefined, undefined, false, t);
// next and hilo ignore their input in the design; the Kotlin test feeds the design's sample values.
for (const t of times) for (const v of ['next', 'hilo']) add(v, undefined, undefined, false, t);
for (const v of ['next', 'hilo']) add(v, undefined, undefined, true, 0.35);

writeFileSync(new URL('core/src/test/resources/frames.txt', root), rows.join('\n') + '\n');
console.log(`${rows.length} frames`);
