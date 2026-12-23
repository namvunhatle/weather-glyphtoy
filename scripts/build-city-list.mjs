// Writes the app's city list from GeoNames' cities15000.txt (https://download.geonames.org/export/dump/,
// CC BY 4.0). Usage: node scripts/build-city-list.mjs <path to cities15000.txt>
// Each line: name, latitude, longitude, population, separated by tabs. Nothing else is kept.
import { readFileSync, writeFileSync } from 'node:fs';

const source = process.argv[2];
if (!source) throw new Error('usage: node scripts/build-city-list.mjs <cities15000.txt>');
// Places that are abandoned, historical or destroyed are no name for where a phone is. Neither are sections
// of a city (PPLX): next to a large one, its name would stand for places outside it.
const gone = new Set(['PPLQ', 'PPLH', 'PPLW', 'PPLX']);
const rows = readFileSync(source, 'utf8').split('\n').filter(Boolean)
  .map(line => line.split('\t'))
  // The other test drops an entry that GeoNames has marked as a duplicate in its name.
  .filter(f => !gone.has(f[7]) && !f[1].includes('://'))
  .map(f => [f[1], Number(f[4]).toFixed(2), Number(f[5]).toFixed(2), f[14]])
  // By latitude, then longitude: neighbours share digits, which packs well in the APK.
  .sort((a, b) => a[1] - b[1] || a[2] - b[2]);
if (rows.length < 20000) throw new Error(`only ${rows.length} places: wrong file?`);

writeFileSync(new URL('../app/src/main/assets/cities.tsv', import.meta.url), rows.map(r => r.join('\t')).join('\n') + '\n');
console.log(`${rows.length} places`);
