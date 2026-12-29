'use strict';

/**
 * What counts as "newer", and what the app is allowed to open.
 *
 * The updater is a link, not a downloader (docs/proposal-update-signing.md: signing comes first), so
 * these two questions are the whole security surface of the feature: can a feed push a badge at the
 * user, and can it choose where their browser goes. Both answers are pinned here — a garbled version is
 * never newer, and a release URL that is not https://github.com/... is never opened.
 */

const test = require('node:test');
const assert = require('node:assert');

const updates = require('../src/main/update-check.js');

test('a release is newer only when its numbers say so', () => {
  assert.strictEqual(updates.isNewer('0.4.0', '0.3.0'), true);
  assert.strictEqual(updates.isNewer('v0.4.0', '0.3.0'), true, 'a v-prefixed tag is the same version');
  assert.strictEqual(updates.isNewer('0.3.0', '0.3.0'), false, 'a re-release of the same version is not an update');
  assert.strictEqual(updates.isNewer('0.2.9', '0.3.0'), false);
  assert.strictEqual(updates.isNewer('0.3.1-rc1', '0.3.1'), false, 'a prerelease is older than its release');
  assert.strictEqual(updates.isNewer('0.3.1', '0.3.1-rc1'), true);
  assert.strictEqual(updates.isNewer('1.0.0-rc2', '1.0.0-rc1'), true);
  assert.strictEqual(updates.isNewer('not a version', '0.3.0'), false, 'a garbled tag can never push a badge');
  assert.strictEqual(updates.isNewer('0.4.0', ''), false);
});

test('the page is pinned to the project\'s own GitHub — the feed is input', () => {
  const current = '0.3.0';
  const good = updates.parseRelease({ tag_name: 'v0.4.0', html_url: 'https://github.com/Annguyen0410/Bop/releases/tag/v0.4.0' }, current);
  assert.strictEqual(good.version, '0.4.0');
  assert.strictEqual(good.url, 'https://github.com/Annguyen0410/Bop/releases/tag/v0.4.0');
  assert.strictEqual(updates.parseRelease({ tag_name: 'v0.4.0', html_url: 'https://evil.example.com/Bop' }, current), null,
    'a feed that names another host never reaches the browser');
  assert.strictEqual(updates.parseRelease({ tag_name: 'v0.4.0', html_url: 'http://github.com/Annguyen0410/Bop' }, current), null,
    'https only');
  assert.strictEqual(updates.parseRelease({ tag_name: 'v0.3.0', html_url: 'https://github.com/Annguyen0410/Bop' }, current), null);
  assert.strictEqual(updates.parseRelease({ tag_name: 'junk', html_url: 'https://github.com/Annguyen0410/Bop' }, current), null);
  assert.strictEqual(updates.parseRelease('not an object', current), null);
});

test('an update is announced once per release version', () => {
  const release = { version: '0.4.0', url: 'https://github.com/Annguyen0410/Bop/releases/tag/v0.4.0' };
  assert.strictEqual(updates.shouldAnnounce(release, ''), true);
  assert.strictEqual(updates.shouldAnnounce(release, '0.3.0'), true, 'a newer release replaces the old note');
  assert.strictEqual(updates.shouldAnnounce(release, '0.4.0'), false, 'the same release is not announced twice');
  assert.strictEqual(updates.shouldAnnounce(null, ''), false);
  assert.strictEqual(updates.shouldAnnounce({ version: '0.4.0', url: '' }, ''), false);
});

test('a newer build launched over an older running copy hands over only to a real Bop executable', () => {
  assert.strictEqual(updates.handoffExecutable({ version: '0.4.0', execPath: 'C:\\Apps\\Bop.exe' }, '0.3.0'),
    'C:\\Apps\\Bop.exe');
  assert.strictEqual(updates.handoffExecutable({ version: '0.4.0', execPath: 'D:\\dl\\Bop-0.4.0-portable.exe' }, '0.3.0'),
    'D:\\dl\\Bop-0.4.0-portable.exe');
  assert.strictEqual(updates.handoffExecutable({ version: '0.3.0', execPath: 'C:\\Apps\\Bop.exe' }, '0.3.0'), null,
    'clicking the same build focuses the running hub');
  assert.strictEqual(updates.handoffExecutable({ version: '0.2.9', execPath: 'C:\\Apps\\Bop.exe' }, '0.3.0'), null);
  assert.strictEqual(updates.handoffExecutable({ version: '0.4.0', execPath: 'C:\\Apps\\other.exe' }, '0.3.0'), null);
  assert.strictEqual(updates.handoffExecutable({ version: '0.4.0', execPath: 'C:\\Apps\\Bop.exe --flag' }, '0.3.0'), null);
  assert.strictEqual(updates.handoffExecutable({ version: '0.4.0' }, '0.3.0'), null);
  assert.strictEqual(updates.handoffExecutable(null, '0.3.0'), null);
});

test('a development build never checks for anything, and nothing applies until the build is signed', () => {
  assert.deepStrictEqual(updates.updatePlan({ packaged: false }), { mode: 'dev', applies: false });
  assert.deepStrictEqual(updates.updatePlan({ packaged: true }), { mode: 'link', applies: false, portable: false });
  assert.deepStrictEqual(updates.updatePlan({ packaged: true, portable: true }), { mode: 'link', applies: false, portable: true },
    'the portable EXE stays a link even later: electron-updater does not update it');
});