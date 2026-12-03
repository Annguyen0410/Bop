'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const caches = require('../src/main/engine-caches.js');

const DAY = 24 * 60 * 60 * 1000;

function tree(root, rel, files) {
  const dir = path.join(root, rel);
  fs.mkdirSync(dir, { recursive: true });
  for (const [name, { age, size }] of Object.entries(files)) {
    const target = path.join(dir, name);
    fs.writeFileSync(target, 'x'.repeat(size));
    const when = new Date(Date.now() - age);
    fs.utimesSync(target, when, when);
  }
  return dir;
}

test('only the disposable engine caches are candidates, never a lookalike', () => {
  const root = fs.mkdtempSync(path.join(os.tmpdir(), 'bop-caches-'));
  tree(root, 'Partitions/bop-a/Code Cache/js', {});
  tree(root, 'Partitions/bop-a/Cache', {}); // the HTTP cache: budgeted elsewhere, not swept here
  tree(root, 'Partitions/bop-a/Local Storage', {});
  tree(root, 'Partitions/bop-a/IndexedDB', {});
  tree(root, 'app-spaces/work/Partitions/bop-x/GPUPersistentCache/DawnGraphiteCache', {});
  tree(root, 'Partitions/bop-b/My Cache', {});
  const found = caches.cacheDirsOf(root).map((dir) => path.relative(root, dir).replace(/\\/g, '/')).sort();
  // GPUPersistentCache counts as one directory with its own nested caches inside it: one budget per
  // top-level cache, not one per subfolder the engine happens to create.
  assert.deepStrictEqual(found, [
    'Partitions/bop-a/Code Cache',
    'app-spaces/work/Partitions/bop-x/GPUPersistentCache',
  ].sort());
});

test('age is the first bound: a page version replaced weeks ago is gone whatever its size', () => {
  const now = Date.now();
  const doomed = caches.planOf([
    { path: 'old', size: 10, mtime: now - 20 * DAY },
    { path: 'new', size: 10_000, mtime: now - 1 * DAY },
  ], { now, staleMs: 14 * DAY, budgetBytes: 100 * 1024 * 1024 });
  assert.deepStrictEqual(doomed.map((file) => file.path), ['old']);
});

test('size is the second bound: the newest bytes survive, the oldest go first', () => {
  const now = Date.now();
  const doomed = caches.planOf([
    { path: 'oldest', size: 40, mtime: now - 5 * DAY },
    { path: 'middle', size: 40, mtime: now - 3 * DAY },
    { path: 'newest', size: 40, mtime: now - 1 * DAY },
  ], { now, staleMs: 14 * DAY, budgetBytes: 60 });
  // 120 bytes in total, budget 60: the newest stays whole and the two older ones go.
  assert.deepStrictEqual(doomed.map((file) => file.path).sort(), ['middle', 'oldest']);
});

test('a directory within budget and fresh is left exactly as it is', () => {
  const now = Date.now();
  const files = [
    { path: 'a', size: 10, mtime: now - 2 * DAY },
    { path: 'b', size: 10, mtime: now - 3 * DAY },
  ];
  assert.deepStrictEqual(caches.planOf(files, { now, staleMs: 14 * DAY, budgetBytes: 1024 }), []);
});

test('a sweep frees the megabytes, reports them, and never touches anything else', () => {
  const root = fs.mkdtempSync(path.join(os.tmpdir(), 'bop-caches-'));
  tree(root, 'Partitions/bop-a/Code Cache/js', {
    'old-1.bin': { age: 20 * DAY, size: 5000 },
    'old-2.bin': { age: 30 * DAY, size: 7000 },
  });
  tree(root, 'Partitions/bop-a/Local Storage', { 'leveldb': { age: 40 * DAY, size: 9000 } });
  tree(root, 'Partitions/bop-a/Cache', { 'index': { age: 40 * DAY, size: 8000 } });
  tree(root, 'app-spaces/work/Code Cache/js', { 'fresh.bin': { age: 1 * DAY, size: 3000 } });

  const result = caches.sweep(root);
  assert.strictEqual(result.freedBytes, 12_000);
  assert.strictEqual(result.removedFiles, 2);
  assert.strictEqual(result.sweptDirs, 1);
  assert.deepStrictEqual(result.errors, []);
  // The other stores — the ones the app promises to keep — are byte-for-byte untouched.
  assert.ok(fs.existsSync(path.join(root, 'Partitions/bop-a/Local Storage/leveldb')));
  assert.ok(fs.existsSync(path.join(root, 'Partitions/bop-a/Cache/index')));
  assert.ok(fs.existsSync(path.join(root, 'app-spaces/work/Code Cache/js/fresh.bin')));

  // And the second run has nothing left to do: the sweep is idempotent, not a slow grind.
  const again = caches.sweep(root);
  assert.strictEqual(again.freedBytes, 0);
  assert.strictEqual(again.removedFiles, 0);
});

test('the size bound runs on a fresh directory too, so daily use cannot grow one forever', () => {
  const root = fs.mkdtempSync(path.join(os.tmpdir(), 'bop-caches-'));
  tree(root, 'Partitions/bop-a/Code Cache/js', {
    'a.bin': { age: 2 * DAY, size: 40_000 },
    'b.bin': { age: 1 * DAY, size: 40_000 },
    'c.bin': { age: 0.5 * DAY, size: 40_000 },
  });
  const result = caches.sweep(root, { dirBudgetMb: 0.0625 }); // 65 536 bytes of budget
  assert.strictEqual(result.removedFiles, 2); // the two oldest, 120 000 → 40 000 bytes kept
  assert.ok(fs.existsSync(path.join(root, 'Partitions/bop-a/Code Cache/js/c.bin')));
});

test('zero days and zero budget drops even fresh bytes: the "nothing kept" rule', () => {
  const root = fs.mkdtempSync(path.join(os.tmpdir(), 'bop-caches-'));
  tree(root, 'Partitions/bop-a/Code Cache/js', { 'fresh.js': { age: 0.01 * DAY, size: 4096 } });
  tree(root, 'Partitions/bop-a/GPUCache', { 'data_0': { age: 0.01 * DAY, size: 2048 } });
  tree(root, 'Partitions/bop-a/Local Storage', { 'leveldb.log': { age: 0.01 * DAY, size: 2048 } });

  // This is what [purgeDisposableCaches] asks of the engine-cache sweep — no age protects a file and
  // no budget survives — and the quit purge goes further still (see the test below).
  const result = caches.sweep(root, { staleDays: 0, dirBudgetMb: 0 });

  assert.strictEqual(result.freedBytes, 4096 + 2048);
  assert.strictEqual(caches.dirBytes(path.join(root, 'Partitions/bop-a/Code Cache')), 0);
  assert.strictEqual(caches.dirBytes(path.join(root, 'Partitions/bop-a/Local Storage')), 2048);
});

test('the quit purge reaches the HTTP cache and offline stores too — and only the quit purge', () => {
  const root = fs.mkdtempSync(path.join(os.tmpdir(), 'bop-caches-'));
  tree(root, 'Partitions/bop-a/Cache/Cache_Data', { 'data_0': { age: 0.01 * DAY, size: 4096 } });
  tree(root, 'Partitions/bop-a/Service Worker/CacheStorage/https_example/Cache', { 'index': { age: 0.01 * DAY, size: 2048 } });
  tree(root, 'Partitions/bop-a/Local Storage', { 'leveldb.log': { age: 0.01 * DAY, size: 1024 } });

  // While a session may be running, the sweep must leave those two doors alone: the HTTP cache is the
  // cache budget's door through the engine's own APIs, and deleting its files under a live engine is
  // how a cache index gets desynced.
  caches.sweep(root, { staleDays: 0, dirBudgetMb: 0 });
  assert.strictEqual(caches.dirBytes(path.join(root, 'Partitions/bop-a/Cache')), 4096);

  // The quit purge — engine stopped — empties them to zero, which is what "nothing is kept after Bop
  // closes" has to mean on disk.
  const result = caches.purgeAll(root);
  assert.strictEqual(result.freedBytes, 4096 + 2048);
  assert.strictEqual(caches.dirBytes(path.join(root, 'Partitions/bop-a/Cache')), 0);
  assert.strictEqual(caches.dirBytes(path.join(root, 'Partitions/bop-a/Service Worker/CacheStorage')), 0);
  assert.strictEqual(caches.dirBytes(path.join(root, 'Partitions/bop-a/Local Storage')), 1024);
});

test('a missing profile is not an error, and a sweep never throws', () => {
  const result = caches.sweep(path.join(os.tmpdir(), 'bop-caches-does-not-exist'));
  assert.strictEqual(result.freedBytes, 0);
  assert.deepStrictEqual(result.errors, []);
});