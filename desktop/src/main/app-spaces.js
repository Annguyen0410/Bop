'use strict';

/**
 * Parallel app spaces: several complete, isolated Bop profiles on one machine.
 *
 * One *space* inside Bop is one signed-in web account. One *app space* is a whole Bop of its own —
 * its own spaces, its own settings and notes, its own cookie jars — sitting beside the others the
 * way a parallel-space tool clones an app beside the original. This module is the launcher's part of
 * that: it keeps the small registry of app spaces and decides which one this process is.
 *
 * Why a directory per app space and not a namespace inside one profile: Electron keys everything a
 * profile owns off `app.getPath('userData')` — the settings file, the `persist:` partitions that hold
 * the cookies and site storage, and the single-instance lock. Pointing `userData` at the app space's
 * own directory gives complete isolation for free, and it makes two app spaces *run side by side*:
 * the single-instance lock is taken per `userData` path (electron.d.ts: "An instance is considered a
 * second instance if it shares the same user data directory"), so each app space is one running
 * instance and a second launch of the same one hands over to it instead of starting a copy.
 *
 * The registry is deliberately the only file shared between app spaces, and it carries no account
 * data: ids, names and which one was used last. It lives in the *main* app space's directory
 * (`<userData root>/app-spaces.json`), and every other app space is a subdirectory of
 * `<userData root>/app-spaces/<id>/`. The main app space is the directory itself, which is exactly
 * where a profile created before this feature existed already lives — so upgrading keeps every
 * existing login and simply gives that profile the name "Main".
 *
 * No Electron here: the rules are unit-tested in plain Node.
 */

const fs = require('node:fs');
const path = require('node:path');

const VERSION = 1;
/** The app space a first launch, a broken registry or an unknown `--app-space` falls back to. */
const MAIN_ID = 'main';
const MAIN_NAME = 'Main';
const REGISTRY_FILE = 'app-spaces.json';
const SPACES_DIR = 'app-spaces';
const NAME_MAX = 40;
const ID_MAX = 24;

/** An id is a lowercase slug: what a directory name may safely carry. */
function isId(value) {
  return typeof value === 'string' && /^[a-z0-9][a-z0-9-]*$/.test(value) && value.length <= ID_MAX;
}

/** One-line, bounded, never empty. Returns null rather than a name nobody chose. */
function cleanName(value) {
  const name = String(value == null ? '' : value).replace(/\s+/g, ' ').trim().slice(0, NAME_MAX);
  return name.length ? name : null;
}

/** A directory-safe id taken from the name, or `space` when the name carries no usable letters. */
function slugFor(name) {
  const slug = String(name).toLowerCase().replace(/[^a-z0-9]+/g, '-').replace(/^-+|-+$/g, '').slice(0, ID_MAX);
  return slug && /^[a-z0-9]/.test(slug) ? slug : 'space';
}

function registryPath(root) {
  return path.join(root, REGISTRY_FILE);
}

/** The main app space *is* the profile directory a build from before this feature already used. */
function dirFor(root, id) {
  return id === MAIN_ID ? root : path.join(root, SPACES_DIR, id);
}

function entry(raw) {
  if (!raw || typeof raw !== 'object') return null;
  const id = typeof raw.id === 'string' && isId(raw.id) ? raw.id : null;
  const name = cleanName(raw.name);
  if (!id || !name) return null;
  return { id, name, createdAt: Number.isFinite(raw.createdAt) ? Number(raw.createdAt) : 0 };
}

function defaultRegistry() {
  return { version: VERSION, lastUsed: MAIN_ID, spaces: [{ id: MAIN_ID, name: MAIN_NAME, createdAt: 0 }] };
}

/**
 * Reads the registry. A missing, unreadable or hand-mangled file is never fatal: the main app space
 * always exists and is always the fallback, so a corrupt registry costs the extra spaces their names,
 * never the user their launch.
 */
function readRegistry(root) {
  let raw;
  try {
    raw = JSON.parse(fs.readFileSync(registryPath(root), 'utf8'));
  } catch (_) {
    return defaultRegistry();
  }
  const spaces = (Array.isArray(raw?.spaces) ? raw.spaces : []).map(entry).filter(Boolean);
  const seen = new Set();
  const unique = spaces.filter((value) => (seen.has(value.id) ? false : (seen.add(value.id), true)));
  if (!unique.some((value) => value.id === MAIN_ID)) unique.unshift({ id: MAIN_ID, name: MAIN_NAME, createdAt: 0 });
  return {
    version: VERSION,
    lastUsed: unique.some((value) => value.id === raw?.lastUsed) ? raw.lastUsed : MAIN_ID,
    spaces: unique,
  };
}

function writeRegistry(root, registry) {
  fs.mkdirSync(root, { recursive: true });
  const target = registryPath(root);
  const temporary = `${target}.tmp`;
  fs.writeFileSync(temporary, JSON.stringify(registry, null, 2));
  fs.renameSync(temporary, target);
  return registry;
}

/** The entry a caller asked for, or null. `main` is an ordinary entry like every other. */
function entryFor(registry, id) {
  return (registry?.spaces || []).find((value) => value.id === id) || null;
}

/**
 * Which app space this process is.
 *
 * `--app-space=<id>` and `BOP_APP_SPACE` name the one to enter (a shortcut or a second instance
 * launched beside the running one); without them the launch goes straight into the last one used,
 * which is the promise: opening Bop *is* opening an app space, with no picker in between. An id that
 * no longer exists falls back to the last one used rather than inventing a profile for it.
 */
function resolve(root, argv, env) {
  const registry = readRegistry(root);
  const fromArg = (Array.isArray(argv) ? argv : [])
    .find((argument) => typeof argument === 'string' && argument.startsWith('--app-space='))
    ?.slice('--app-space='.length);
  const requestedId = (fromArg || (env && env.BOP_APP_SPACE) || '').trim();
  const requested = requestedId ? entryFor(registry, requestedId) : null;
  const used = requested || entryFor(registry, registry.lastUsed) || entryFor(registry, MAIN_ID) || registry.spaces[0];
  const dir = dirFor(root, used.id);
  fs.mkdirSync(dir, { recursive: true });
  return {
    id: used.id,
    name: used.name,
    dir,
    registry,
    requestedId: requestedId || null,
    requestedMissing: !!requestedId && !requested,
  };
}

function list(root) {
  return readRegistry(root).spaces;
}

/**
 * Creates an app space and its empty profile directory. Names are unique the way a person reads
 * them ("Work" and "work" are one name), because two rows that read the same make the switcher a
 * guessing game; ids are unique the way the filesystem reads them.
 */
function create(root, name, now = Date.now()) {
  const clean = cleanName(name);
  if (!clean) return { ok: false, error: 'An app space needs a name.' };
  const registry = readRegistry(root);
  if (registry.spaces.some((value) => value.name.toLowerCase() === clean.toLowerCase())) {
    return { ok: false, error: 'An app space with that name already exists.' };
  }
  const taken = new Set(registry.spaces.map((value) => value.id));
  const base = slugFor(clean);
  let id = base;
  // The suffix has to survive the length bound: slicing the whole string after appending it turned a
  // taken 24-character slug into the same 24-character slug forever. Shorten the base instead.
  for (let suffix = 2; taken.has(id); suffix += 1) {
    const tail = `-${suffix}`;
    id = `${base.slice(0, Math.max(ID_MAX - tail.length, 0))}${tail}`;
  }
  const fresh = { id, name: clean, createdAt: now };
  registry.spaces.push(fresh);
  writeRegistry(root, registry);
  fs.mkdirSync(dirFor(root, id), { recursive: true });
  return { ok: true, entry: fresh };
}

function rename(root, id, name) {
  const clean = cleanName(name);
  if (!clean) return { ok: false, error: 'An app space needs a name.' };
  const registry = readRegistry(root);
  const target = entryFor(registry, id);
  if (!target) return { ok: false, error: 'That app space does not exist.' };
  if (registry.spaces.some((value) => value.id !== id && value.name.toLowerCase() === clean.toLowerCase())) {
    return { ok: false, error: 'An app space with that name already exists.' };
  }
  target.name = clean;
  writeRegistry(root, registry);
  return { ok: true, entry: target };
}

/**
 * Removes an app space and its whole profile — its settings, its notes and every cookie jar in it.
 * `main` is permanent (it is the profile the app has always had) and the app space the caller is
 * running in cannot be deleted from underneath itself, so `currentId` is required.
 */
function remove(root, id, currentId) {
  if (id === MAIN_ID) return { ok: false, error: 'The Main app space cannot be deleted.' };
  if (id === currentId) return { ok: false, error: 'Switch to another app space before deleting this one.' };
  const registry = readRegistry(root);
  if (!entryFor(registry, id)) return { ok: false, error: 'That app space does not exist.' };
  // Delete the profile first. Updating the registry first left a row whose directory was still on disk
  // (and a failed delete with no way to report it) — the registry is only changed once the profile is gone.
  try {
    fs.rmSync(dirFor(root, id), { recursive: true, force: true });
  } catch (failure) {
    return { ok: false, error: `The app space profile could not be deleted (${failure && failure.message ? failure.message : failure}).` };
  }
  registry.spaces = registry.spaces.filter((value) => value.id !== id);
  if (registry.lastUsed === id) registry.lastUsed = MAIN_ID;
  try {
    writeRegistry(root, registry);
  } catch (failure) {
    return { ok: false, error: `The app space profile was deleted, but its registry entry could not be updated (${failure && failure.message ? failure.message : failure}).` };
  }
  return { ok: true };
}

/** Remembers which app space the next plain launch must go straight into. */
function markUsed(root, id) {
  const registry = readRegistry(root);
  if (!entryFor(registry, id)) return readRegistry(root);
  registry.lastUsed = id;
  return writeRegistry(root, registry);
}

/** The registry's own view of itself, for the hub's switcher and for tests. */
function describe(root, currentId, options = {}) {
  const registry = readRegistry(root);
  const current = entryFor(registry, currentId);
  return {
    currentId,
    currentName: current ? current.name : MAIN_NAME,
    mainId: MAIN_ID,
    requestedMissing: options.requestedMissing === true,
    root,
    nameMax: NAME_MAX,
    spaces: registry.spaces.map((value) => ({
      ...value,
      current: value.id === currentId,
      dir: dirFor(root, value.id),
    })),
  };
}

module.exports = {
  VERSION, MAIN_ID, MAIN_NAME, REGISTRY_FILE, SPACES_DIR, NAME_MAX, ID_MAX,
  isId, cleanName, slugFor, registryPath, dirFor, defaultRegistry, readRegistry, writeRegistry,
  entryFor, resolve, list, create, rename, remove, markUsed, describe,
};