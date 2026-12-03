'use strict';

/**
 * Bop's disposable engine caches, and the bounds that keep them from eating a disk.
 *
 * Everything Chromium writes for *itself* — the V8 code cache (the compiled bytecode of the pages'
 * JavaScript), the GPU and shader caches, the blob store — is a re-creatable accelerator and nothing
 * else. Measured on a real profile on 29 November 2026: 1 153 MB across the space partitions, of which
 * the code cache alone was 1 088 MB (302 MB in one partition), while the HTTP cache the app already
 * budgets held 552 KB. Nobody's login, note or setting lives in any of it; the worst a sweep costs is
 * the engine compiling a page's scripts again the next time that page is opened.
 *
 * What is *never* a candidate, and never walked: cookies, local storage, IndexedDB, Service Worker
 * storage, the HTTP cache (that one has its own budget in cache-budget.js) and anything Bop writes.
 * The allow-list below is the whole policy — a directory that is not named in it is left alone even if
 * it looks like a cache, because guessing at engine layouts is how a sweep eats somebody's profile.
 *
 * Two bounds, least-recently-used first inside each directory:
 *
 * 1. **Age** — a file older than [STALE_DAYS] belongs to a page version that has long been replaced.
 * 2. **Size** — a directory over [DIR_BUDGET_MB] keeps its newest bytes and drops the rest, so a
 *    space that is used every day can never accumulate a gigabyte of bytecode either.
 *
 * Locked files are skipped without complaint: a running engine holds some of them, and the next sweep
 * gets them.
 */

const fs = require('node:fs');
const path = require('node:path');

/** The only directories this sweep may ever touch. Matched by exact name at any depth. */
const CACHE_DIRS = [
  'Code Cache', // V8's compiled script cache — the measured megabytes
  'GPUCache',
  'GPUPersistentCache',
  'GrShaderCache',
  'ShaderCache',
  'DawnGraphiteCache',
  'DawnWebGPUCache',
  'DawnWebGPUPersistentCache',
  'blob_storage',
];
const STALE_DAYS = 14;
const DIR_BUDGET_MB = 64;
/**
 * What may be emptied to zero bytes **only when the engine is stopped for that profile** — the quit
 * purge's list. The HTTP cache (`Cache`) and the sites' offline stores (`CacheStorage`) are the cache
 * budget's door, not a sweep candidate while a session runs: deleting those files under a live engine
 * is how a cache index gets desynced. At quit the engine is gone, the budget's own clearing API has
 * proved unreliable (measured on 2026-11-30: `clearStorageData({storages:['cachestorage']})` hung
 * forever on a real profile), and the promise to the user is that nothing is kept. That is the one
 * moment files at this level are the honest answer.
 */
const QUIT_PURGE_DIRS = ['Cache', 'CacheStorage'];
/** How deep a cache directory's own files may live. Bounded so the walk can never run away. */
const MAX_DEPTH = 8;

function isCacheDir(name) {
  return CACHE_DIRS.includes(name);
}

/** Every file inside [dir], bounded by depth, with its size and mtime. */
function filesOf(dir, depth = 0) {
  const out = [];
  if (depth > MAX_DEPTH) return out;
  let entries;
  try {
    entries = fs.readdirSync(dir, { withFileTypes: true });
  } catch (_) {
    return out;
  }
  for (const entry of entries) {
    const target = path.join(dir, entry.name);
    if (entry.isDirectory()) {
      out.push(...filesOf(target, depth + 1));
      continue;
    }
    if (!entry.isFile()) continue;
    try {
      const stat = fs.statSync(target);
      out.push({ path: target, size: stat.size, mtime: stat.mtimeMs });
    } catch (_) {
      // Vanished or locked between listing and stat; the next sweep sees what is really there.
    }
  }
  return out;
}

/** The cache directories under [root]: a profile root, a partition or another app space's profile. */
function cacheDirsOf(root, depth = 0) {
  const out = [];
  if (depth > MAX_DEPTH) return out;
  let entries;
  try {
    entries = fs.readdirSync(root, { withFileTypes: true });
  } catch (_) {
    return out;
  }
  for (const entry of entries) {
    if (!entry.isDirectory()) continue;
    const target = path.join(root, entry.name);
    if (isCacheDir(entry.name)) out.push(target);
    else out.push(...cacheDirsOf(target, depth + 1));
  }
  return out;
}

/**
 * What a sweep would remove from one cache directory: stale files first, then the oldest files past
 * the directory's budget. Pure — the removal itself is [sweep]'s job, so the policy is unit-tested
 * without touching a disk.
 */
function planOf(files, { now, staleMs, budgetBytes }) {
  const stale = files.filter((file) => now - file.mtime >= staleMs);
  const fresh = files.filter((file) => now - file.mtime < staleMs)
    .sort((left, right) => right.mtime - left.mtime); // newest first: the survivors are at the front
  const doomed = new Set(stale);
  let kept = fresh.reduce((sum, file) => (doomed.has(file) ? sum : sum + file.size), 0);
  for (const file of fresh.slice().reverse()) { // then oldest first over budget
    if (kept <= budgetBytes) break;
    doomed.add(file);
    kept -= file.size;
  }
  return files.filter((file) => doomed.has(file));
}

/**
 * Sweeps every disposable engine cache under [root]. Returns what happened, and never throws: a sweep
 * that fails halfway has still handed back whatever it removed before that.
 */
function sweep(root, options = {}) {
  const now = Number.isFinite(options.now) ? options.now : Date.now();
  const staleMs = (Number.isFinite(options.staleDays) ? options.staleDays : STALE_DAYS) * 24 * 60 * 60 * 1000;
  const budgetBytes = (Number.isFinite(options.dirBudgetMb) ? options.dirBudgetMb : DIR_BUDGET_MB) * 1024 * 1024;
  const result = { freedBytes: 0, removedFiles: 0, sweptDirs: 0, skippedFiles: 0, errors: [], at: now };
  for (const dir of cacheDirsOf(root)) {
    const files = filesOf(dir);
    const doomed = planOf(files, { now, staleMs, budgetBytes });
    if (!doomed.length) continue;
    result.sweptDirs += 1;
    for (const file of doomed) {
      try {
        fs.rmSync(file.path, { force: true });
        result.freedBytes += file.size;
        result.removedFiles += 1;
      } catch (error) {
        // Locked by a running engine: the file is not removed and the sweep carries on.
        result.skippedFiles += 1;
        result.errors.push({ path: path.relative(root, file.path), message: String(error?.message || error).slice(0, 120) });
      }
    }
  }
  return result;
}

/** The bytes a directory holds right now, bounded by the same depth rule. 0 when it is not there. */
function dirBytes(dir) {
  return filesOf(dir).reduce((sum, file) => sum + file.size, 0);
}

/**
 * The quit purge: every disposable cache under [root] — the sweep's list and [QUIT_PURGE_DIRS] — down
 * to zero bytes. Call it only where the engine is stopped for this profile (the desktop does it in
 * `will-quit`); inside a running session this is not a safe thing to do, and the cache budget is the
 * mechanism there instead.
 */
function purgeAll(root, options = {}) {
  const now = Number.isFinite(options.now) ? options.now : Date.now();
  const result = { freedBytes: 0, removedFiles: 0, sweptDirs: 0, skippedFiles: 0, errors: [], at: now };
  // The sweep's walker only ever returns the running-session list; the quit list needs its own walk,
  // matched by the same exact-name rule at any depth.
  const names = [...CACHE_DIRS, ...QUIT_PURGE_DIRS];
  const found = [];
  (function walk(dir, depth) {
    if (depth > MAX_DEPTH) return;
    let entries;
    try { entries = fs.readdirSync(dir, { withFileTypes: true }); } catch (_) { return; }
    for (const entry of entries) {
      if (!entry.isDirectory()) continue;
      const target = path.join(dir, entry.name);
      if (names.includes(entry.name)) found.push(target);
      else walk(target, depth + 1);
    }
  })(root, 0);
  for (const dir of found) {
    const files = filesOf(dir);
    if (!files.length) continue;
    result.sweptDirs += 1;
    for (const file of files) {
      try {
        fs.rmSync(file.path, { force: true });
        result.freedBytes += file.size;
        result.removedFiles += 1;
      } catch (_) {
        result.skippedFiles += 1;
      }
    }
  }
  return result;
}

module.exports = {
  CACHE_DIRS, QUIT_PURGE_DIRS, STALE_DAYS, DIR_BUDGET_MB, MAX_DEPTH,
  isCacheDir, filesOf, cacheDirsOf, planOf, sweep, purgeAll, dirBytes,
};