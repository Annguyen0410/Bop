'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const budget = require('../src/main/cache-budget.js');

test('cache budget has a validated 64 MiB default and bounded choices', () => {
  // 64 MiB is the working cap for a running session — Bop throws every cache away at quit, so this
  // number only bounds what a session may hold while it is open.
  assert.equal(budget.budgetBytes(undefined), 64 * budget.MB);
  assert.equal(budget.budgetBytes(128), 128 * budget.MB);
  assert.equal(budget.budgetBytes(512), 512 * budget.MB);
  assert.equal(budget.budgetBytes(999), 64 * budget.MB);
  // The menu the settings screen draws and the menu the state validates against must be one menu,
  // or a button would write a value the next read immediately rejects.
  assert.deepEqual(budget.BUDGETS_MB, require('../src/main/spaces.js').CACHE_BUDGET_MB);
  assert.equal(require('../src/main/spaces.js').DEFAULT_CACHE_BUDGET_MB, budget.DEFAULT_BUDGET_MB);
});

test('evicts least recently used disposable cache first and measures after each clear', async () => {
  const sizes = new Map([['old', 400], ['new', 400]]);
  const result = await budget.enforce([
    { id: 'new', size: 400, lastUsed: 20, clear: async () => sizes.set('new', 0), measure: async () => sizes.get('new') },
    { id: 'old', size: 400, lastUsed: 10, clear: async () => sizes.set('old', 0), measure: async () => sizes.get('old') },
  ], 500);
  assert.deepEqual(result.evicted, ['old']);
  assert.equal(result.usageBytes, 400);
  assert.equal(result.overBudget, false);
});

test('reports a cache that cannot be cleared instead of claiming the budget was met', async () => {
  const result = await budget.enforce([
    { id: 'locked', size: 600, lastUsed: 0, clear: async () => { throw new Error('busy'); }, measure: async () => 600 },
  ], 500);
  assert.equal(result.overBudget, true);
  assert.deepEqual(result.evicted, []);
  assert.equal(result.errors[0].message, 'busy');
});
