'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const appSpaces = require('../src/main/app-spaces.js');

function root() {
  return fs.mkdtempSync(path.join(os.tmpdir(), 'bop-app-spaces-'));
}

test('a first launch lands straight in Main, which is the profile the app has always had', () => {
  const dir = root();
  const resolved = appSpaces.resolve(dir, [], {});
  assert.strictEqual(resolved.id, 'main');
  assert.strictEqual(resolved.name, 'Main');
  // Main *is* the profile directory itself: a build from before this feature keeps every login there.
  assert.strictEqual(resolved.dir, dir);
  assert.strictEqual(appSpaces.dirFor(dir, 'main'), dir);
  assert.strictEqual(resolved.requestedMissing, false);
});

test('--app-space names the app space to enter, and BOP_APP_SPACE is the same thing', () => {
  const dir = root();
  assert.strictEqual(appSpaces.create(dir, 'Work').ok, true);
  const byArg = appSpaces.resolve(dir, ['electron', '.', '--app-space=work'], {});
  assert.strictEqual(byArg.id, 'work');
  assert.strictEqual(byArg.dir, path.join(dir, 'app-spaces', 'work'));
  assert.strictEqual(appSpaces.resolve(dir, [], { BOP_APP_SPACE: 'work' }).id, 'work');
  // The argument wins: a launcher must be able to name the space even where the environment says another.
  assert.strictEqual(appSpaces.resolve(dir, ['--app-space=work'], { BOP_APP_SPACE: 'other' }).id, 'work');
});

test('an app space named by a shortcut that no longer exists falls back, and says it did', () => {
  const dir = root();
  const resolved = appSpaces.resolve(dir, ['--app-space=gone'], {});
  assert.strictEqual(resolved.id, 'main');
  assert.strictEqual(resolved.requestedMissing, true);
  assert.strictEqual(resolved.requestedId, 'gone');
});

test('the last app space used is where the next plain launch goes straight into', () => {
  const dir = root();
  appSpaces.create(dir, 'Work');
  appSpaces.markUsed(dir, 'work');
  const resolved = appSpaces.resolve(dir, [], {});
  assert.strictEqual(resolved.id, 'work');
  assert.strictEqual(resolved.dir, path.join(dir, 'app-spaces', 'work'));
  appSpaces.markUsed(dir, 'main');
  assert.strictEqual(appSpaces.resolve(dir, [], {}).id, 'main');
});

test('names are unique the way a person reads them, ids the way the filesystem does', () => {
  const dir = root();
  assert.strictEqual(appSpaces.create(dir, '  Work   things ').ok, true);
  const duplicate = appSpaces.create(dir, 'work things');
  assert.strictEqual(duplicate.ok, false);
  assert.match(duplicate.error, /already exists/);
  // Two names that slugify the same still get two different directories.
  const second = appSpaces.create(dir, 'Work/things');
  assert.strictEqual(second.ok, true);
  assert.notStrictEqual(second.entry.id, 'work-things');
  assert.ok(fs.existsSync(path.join(dir, 'app-spaces', second.entry.id)));
  // A name that carries no usable letters still gets a space, with a slug that is a legal id.
  const emoji = appSpaces.create(dir, '🌸🌸');
  assert.strictEqual(emoji.ok, true);
  assert.strictEqual(emoji.entry.id, 'space');
  assert.strictEqual(appSpaces.create(dir, '').ok, false);
  assert.strictEqual(appSpaces.create(dir, '   ').ok, false);
});

test('renaming keeps the directory, refuses a twin name and can rename Main', () => {
  const dir = root();
  appSpaces.create(dir, 'Work');
  const renamed = appSpaces.rename(dir, 'work', 'Client A');
  assert.strictEqual(renamed.ok, true);
  assert.strictEqual(renamed.entry.name, 'Client A');
  assert.ok(fs.existsSync(path.join(dir, 'app-spaces', 'work')), 'a rename must not move the profile');
  assert.strictEqual(appSpaces.rename(dir, 'work', 'main').ok, false);
  assert.strictEqual(appSpaces.rename(dir, 'work', '  ').ok, false);
  assert.strictEqual(appSpaces.rename(dir, 'main', 'Home').ok, true);
  assert.strictEqual(appSpaces.readRegistry(dir).spaces[0].name, 'Home');
});

test('deleting erases one whole profile and nothing else, and never Main or the running one', () => {
  const dir = root();
  appSpaces.create(dir, 'Work');
  appSpaces.create(dir, 'Study');
  fs.writeFileSync(path.join(dir, 'app-spaces', 'study', 'bop-settings.bin'), 'profile of its own');
  assert.strictEqual(appSpaces.remove(dir, 'main', 'work').ok, false);
  assert.strictEqual(appSpaces.remove(dir, 'work', 'work').ok, false, 'a running app space cannot delete itself');
  const removed = appSpaces.remove(dir, 'study', 'work');
  assert.strictEqual(removed.ok, true);
  assert.ok(!fs.existsSync(path.join(dir, 'app-spaces', 'study')));
  assert.ok(fs.existsSync(path.join(dir, 'app-spaces', 'work')), 'the other profile is untouched');
  assert.strictEqual(appSpaces.readRegistry(dir).spaces.some((value) => value.id === 'study'), false);
});

test('deleting the app space that was used last hands the next launch back to Main', () => {
  const dir = root();
  appSpaces.create(dir, 'Work');
  appSpaces.markUsed(dir, 'work');
  assert.strictEqual(appSpaces.remove(dir, 'work', 'main').ok, true);
  assert.strictEqual(appSpaces.readRegistry(dir).lastUsed, 'main');
  assert.strictEqual(appSpaces.resolve(dir, [], {}).id, 'main');
});

test('a corrupt or hand-edited registry costs the extra spaces their names, never the launch', () => {
  const dir = root();
  fs.writeFileSync(appSpaces.registryPath(dir), '{not json at all');
  const resolved = appSpaces.resolve(dir, [], {});
  assert.strictEqual(resolved.id, 'main');
  assert.strictEqual(resolved.dir, dir);
  fs.writeFileSync(appSpaces.registryPath(dir), JSON.stringify({ spaces: [{ id: 'main', name: 'Main' }, { id: 'MAIN' }, { id: 'ok', name: '' }], lastUsed: 'nonsense' }));
  const registry = appSpaces.readRegistry(dir);
  assert.deepStrictEqual(registry.spaces.map((value) => value.id), ['main']);
  assert.strictEqual(registry.lastUsed, 'main');
});

test('the registry describes what the switcher draws and never carries account data', () => {
  const dir = root();
  appSpaces.create(dir, 'Work');
  appSpaces.markUsed(dir, 'work');
  const described = appSpaces.describe(dir, 'work');
  assert.strictEqual(described.currentId, 'work');
  assert.strictEqual(described.currentName, 'Work');
  assert.strictEqual(described.mainId, 'main');
  assert.strictEqual(described.requestedMissing, false);
  assert.strictEqual(described.nameMax, appSpaces.NAME_MAX);
  assert.deepStrictEqual(described.spaces.map((value) => [value.id, value.current]), [['main', false], ['work', true]]);
  const keys = Object.keys(described.spaces[0]).sort();
  assert.deepStrictEqual(keys, ['createdAt', 'current', 'dir', 'id', 'name'].sort());
  assert.strictEqual(appSpaces.describe(dir, 'main', { requestedMissing: true }).requestedMissing, true);
  assert.strictEqual(appSpaces.describe(dir, 'main').currentName, 'Main');
});

test('two long names with the same 24-character prefix get distinct, bounded ids', () => {
  const dir = root();
  const first = appSpaces.create(dir, `${'a'.repeat(24)} first`);
  const second = appSpaces.create(dir, `${'a'.repeat(24)} second`);
  assert.strictEqual(first.ok, true);
  assert.strictEqual(second.ok, true);
  assert.strictEqual(first.entry.id, 'a'.repeat(appSpaces.ID_MAX));
  assert.notStrictEqual(second.entry.id, first.entry.id);
  assert.ok(appSpaces.isId(second.entry.id));
  assert.ok(second.entry.id.length <= appSpaces.ID_MAX);
  assert.ok(fs.existsSync(path.join(dir, 'app-spaces', second.entry.id)));
});

test('deleting a profile that cannot be removed reports the failure and keeps its registry row', () => {
  const dir = root();
  appSpaces.create(dir, 'Work');
  const profile = path.join(dir, 'app-spaces', 'work');
  const previousCwd = process.cwd();
  process.chdir(profile); // Windows refuses to delete a process's current directory (EPERM).
  let result;
  try {
    result = appSpaces.remove(dir, 'work', 'main');
  } finally {
    process.chdir(previousCwd);
  }
  assert.strictEqual(result.ok, false);
  assert.match(result.error, /could not be deleted/i);
  assert.ok(appSpaces.readRegistry(dir).spaces.some((value) => value.id === 'work'),
    'the registry only drops a row once the profile is gone');
});

test('ids and names are validated on the way in, not only on the way out', () => {
  assert.strictEqual(appSpaces.isId('work-2'), true);
  assert.strictEqual(appSpaces.isId('Work'), false);
  assert.strictEqual(appSpaces.isId('-work'), false);
  assert.strictEqual(appSpaces.isId(''), false);
  assert.strictEqual(appSpaces.isId('x'.repeat(appSpaces.ID_MAX + 1)), false);
  assert.strictEqual(appSpaces.cleanName('a'.repeat(999)).length, appSpaces.NAME_MAX);
  assert.strictEqual(appSpaces.cleanName('  two \n words '), 'two words');
  assert.strictEqual(appSpaces.slugFor('!!!'), 'space');
});