'use strict';

/**
 * The language layer: English is the source, Vietnamese is the catalog, and a missing translation is
 * the original text — never a blank screen and never a key with `{placeholders}` leaking to the user.
 *
 * The coverage check at the end is the one that matters for maintenance: it walks every string the
 * renderer actually passes through t() (plus the guide essays and monitoring words, which are
 * translated at read time) and fails when the Vietnamese catalog silently stops following the UI.
 */

const test = require('node:test');
const assert = require('node:assert');
const fs = require('node:fs');
const path = require('node:path');

const i18n = require('../src/i18n.js');

test('a Vietnamese system gets Vietnamese, everything else keeps English', () => {
  assert.strictEqual(i18n.resolve('system', 'vi-VN'), 'vi');
  assert.strictEqual(i18n.resolve('system', 'en-US'), 'en');
  assert.strictEqual(i18n.resolve('system', 'fr-FR'), 'en', 'a language without a catalog is English, not broken');
  assert.strictEqual(i18n.resolve('vi', 'en-US'), 'vi', 'the explicit choice wins over the system');
  assert.strictEqual(i18n.resolve('pt', 'vi-VN'), 'en');
});

test('a missing translation is the English text, and placeholders are always filled', () => {
  i18n.setLanguage('vi', 'en-US');
  assert.strictEqual(i18n.t('Delete'), 'Xóa');
  assert.strictEqual(i18n.t('Delete {label}?', { label: 'Duplicate panel' }), 'Xóa Duplicate panel?');
  assert.strictEqual(i18n.t('brand-new string'), 'brand-new string', 'a key the catalog does not know renders as itself');
  i18n.setLanguage('en', 'en-US');
  assert.strictEqual(i18n.t('Delete {label}?', { label: 'Duplicate panel' }), 'Delete Duplicate panel?');
  assert.strictEqual(i18n.t('Delete'), 'Delete');
});

test('the Vietnamese catalog follows every string the renderer translates', () => {
  const renderer = fs.readFileSync(path.join(__dirname, '..', 'src', 'renderer', 'app.js'), 'utf8');
  const main = fs.readFileSync(path.join(__dirname, '..', 'src', 'main', 'main.js'), 'utf8');
  const unesc = (value) => value.replace(/\\'/g, "'").replace(/\\"/g, '"').replace(/\\\\/g, '\\');
  const keys = new Set();
  for (const source of [renderer, main]) {
    // The lookbehind matters: `closest('div')` ends in `t('…')` and is not a translation call.
    for (const match of source.matchAll(/(?<![A-Za-z0-9_])t\('((?:[^'\\]|\\.)*)'/g)) keys.add(unesc(match[1]));
    for (const match of source.matchAll(/(?<![A-Za-z0-9_])t\("((?:[^"\\]|\\.)*)"/g)) keys.add(unesc(match[1]));
  }
  // Translated at read time rather than at t() call sites.
  for (const match of renderer.matchAll(/'(?:not-loaded|loading|observing-auth-unknown|reauthentication-required|temporarily-unavailable|monitoring-stopped)': '([^']*)'/g)) {
    keys.add(match[1]);
  }
  const guideStart = renderer.indexOf('const GUIDE = [');
  const guideEnd = renderer.indexOf('\n];', guideStart);
  for (const match of renderer.slice(guideStart, guideEnd).matchAll(/\['((?:[^'\\]|\\.)*)', '((?:[^'\\]|\\.)*)'\]/g)) {
    keys.add(unesc(match[1]));
    keys.add(unesc(match[2]));
  }
  // Belt and braces for the one selector that still slips past the lookbehind.
  const notKeys = new Set(['div']);
  const missing = [...keys].filter((key) => !notKeys.has(key) && !(key in i18n.catalogs.vi));
  assert.deepStrictEqual(missing, [], 'every translated string has a Vietnamese entry');
  assert.ok(keys.size > 250, `the renderer really is translated (${keys.size} strings)`);
});