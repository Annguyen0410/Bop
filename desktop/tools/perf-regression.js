'use strict';

/**
 * The smoke reports, checked against budgets that do not move with the machine.
 *
 * Wall-clock time and RAM are what "perf regression" usually means, and both flake on a shared CI
 * runner — so this reports them and never pins them. What is pinned is what must hold on *every*
 * machine: a background event writes only the small settings store and never the note bodies, an idle
 * monitor polls no pages, and stopping a space really leaves nothing running behind it. Those are the
 * invariants whose silent regression would cost every user disk, bandwidth and battery, and which no
 * wall-clock number would catch reliably.
 *
 * Usage: node tools/perf-regression.js [report-directory]
 *   The directory holding `monitor-smoke.json` from `npx electron . --bop-monitor-smoke`. Defaults to
 *   the standard smoke output (%APPDATA%/Bop/smoke or $BOP_OUT).
 */

const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');

const PINS = [
  ['notesPersistence.settingsBytes', 'atMost', 100_000, 'the settings store stays small'],
  ['notesPersistence.noteBytesWrittenByOneEvent', 'exactly', 0, 'a message event never rewrites note bodies'],
  ['idle.requestsDuringWindow', 'exactly', 0, 'an idle monitor polls no pages'],
  ['stopped.views', 'exactly', 0, 'stop closes every pane'],
  ['stopped.monitors', 'exactly', 0, 'stop leaves no watcher'],
  ['stopped.retries', 'exactly', 0, 'stop cancels every retry'],
];

function readAt(report, dotted) {
  return dotted.split('.').reduce((value, key) => (value == null ? undefined : value[key]), report);
}

/** Every pin that does not hold, as `{ what, pin, actual, why }`. Empty means no regression. */
function check(report, pins = PINS) {
  const failures = [];
  for (const [what, kind, bound, why] of pins) {
    const actual = readAt(report, what);
    const held = kind === 'exactly' ? actual === bound
      : kind === 'atMost' ? typeof actual === 'number' && actual <= bound
        : false;
    if (!held) failures.push({ what, pin: `${kind} ${bound}`, actual, why });
  }
  return failures;
}

function defaultReportDir() {
  return process.env.BOP_OUT || path.join(process.env.APPDATA || os.homedir(), 'Bop', 'smoke');
}

function main() {
  const dir = process.argv[2] || defaultReportDir();
  const file = path.join(dir, 'monitor-smoke.json');
  let report;
  try {
    report = JSON.parse(fs.readFileSync(file, 'utf8'));
  } catch (failure) {
    process.stderr.write(`perf-regression: no report at ${file} — run "npx electron . --bop-monitor-smoke" first (${failure.message})\n`);
    process.exit(2);
  }
  // Context only: RAM and process counts move with the runner, so they are printed, never judged.
  for (const phase of ['idle', 'active', 'stopped']) {
    const sample = report[phase];
    if (sample) process.stdout.write(`${phase}: ${sample.processes} processes, ${sample.workingSetMiB} MiB working set, ${sample.requests} requests\n`);
  }
  const failures = check(report);
  for (const failure of failures) {
    process.stderr.write(`REGRESSION ${failure.what} is ${JSON.stringify(failure.actual)} — pinned ${failure.pin} (${failure.why})\n`);
  }
  if (failures.length) process.exit(1);
  process.stdout.write(`perf-regression: ${PINS.length} pins hold\n`);
}

module.exports = { PINS, check, defaultReportDir };

if (require.main === module) main();