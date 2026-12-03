'use strict';

/**
 * The perf budgets, and the checker that enforces them.
 *
 * The pins live in [perf-regression.js] because that is what CI runs; this file pins the pins — if a
 * "cleanup" ever weakens one of the budgets (say, lets a message event rewrite the note store), the
 * suite says so instead of the next release note. Wall-clock and RAM deliberately have no pin here:
 * they vary with the machine and flake in CI, and a flaky pin is one nobody trusts.
 */

const test = require('node:test');
const assert = require('node:assert');

const regression = require('../tools/perf-regression.js');

const cleanReport = () => ({
  ok: true,
  notesPersistence: { settingsBytes: 1_372, notesBytes: 2_134_490, settingsWrittenByOneEvent: 1_372, noteBytesWrittenByOneEvent: 0 },
  idle: { processes: 9, workingSetMiB: 787, requests: 15, requestsDuringWindow: 0 },
  stopped: { processes: 6, workingSetMiB: 533, views: 0, monitors: 0, retries: 0 },
});

test('a clean monitor report holds every pin', () => {
  assert.deepStrictEqual(regression.check(cleanReport()), []);
});

test('a background event that rewrites note bodies is a regression', () => {
  const report = cleanReport();
  report.notesPersistence.noteBytesWrittenByOneEvent = 667_000;
  const failures = regression.check(report);
  assert.strictEqual(failures.length, 1);
  assert.strictEqual(failures[0].what, 'notesPersistence.noteBytesWrittenByOneEvent');
});

test('an idle monitor that polls, or a stop that leaves something running, is a regression', () => {
  const chatty = cleanReport();
  chatty.idle.requestsDuringWindow = 3;
  assert.deepStrictEqual(regression.check(chatty).map((failure) => failure.what), ['idle.requestsDuringWindow']);

  const leak = cleanReport();
  leak.stopped.monitors = 1;
  assert.deepStrictEqual(regression.check(leak).map((failure) => failure.what), ['stopped.monitors']);
});

test('a settings store that has grown past its bound is a regression, and the pins are the real ones', () => {
  const fat = cleanReport();
  fat.notesPersistence.settingsBytes = 5_000_000;
  assert.deepStrictEqual(regression.check(fat).map((failure) => failure.what), ['notesPersistence.settingsBytes']);
  // The pin set itself is the promise: a missing pin means a silently unenforced budget.
  const names = regression.PINS.map((pin) => pin[0]);
  assert.ok(names.includes('notesPersistence.noteBytesWrittenByOneEvent'));
  assert.ok(names.includes('idle.requestsDuringWindow'));
  assert.ok(names.includes('stopped.retries'));
});