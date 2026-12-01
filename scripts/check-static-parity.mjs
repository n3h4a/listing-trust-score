// Checks that the browser engine (demo-engine.js) prices cars exactly like the Java PriceModel.
// Usage: node scripts/check-static-parity.mjs <site-dir>   (after StaticDemoExporter has written <site-dir>/data)
import { readFileSync } from 'node:fs';
import { join, resolve } from 'node:path';
import vm from 'node:vm';

const site = resolve(process.argv[2] || 'target/site');
const context = {
  window: { TRUST_STATIC: true },
  fetch: async (url) => ({ ok: true, json: async () => JSON.parse(readFileSync(join(site, url), 'utf8')) }),
  URL, Intl, console,
};
vm.createContext(context);
vm.runInContext(readFileSync(join(site, 'demo-engine.js'), 'utf8'), context);
const demo = context.window.TrustDemo;

const cases = JSON.parse(readFileSync(join(site, 'data', 'parity.json'), 'utf8'));
let failures = 0;
for (const { spec, expected } of cases) {
  const actual = await demo.estimate(spec, 2026, 1.0);
  const same = expected === null ? actual === null
    : actual !== null && ['fairPrice', 'lowerBound', 'upperBound', 'match', 'comparableCount']
      .every((k) => actual[k] === expected[k]);
  if (!same) {
    failures++;
    if (failures <= 5) console.error('MISMATCH', JSON.stringify(spec), '\n  java:', JSON.stringify(expected), '\n  js:  ', JSON.stringify(actual));
  }
}
console.log(`${cases.length - failures}/${cases.length} estimates identical to the Java price model`);
process.exit(failures ? 1 : 0);
