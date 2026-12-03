'use strict';

/** Bop's Chromium cache budget: HTTP caches and the sites' own offline (service-worker) caches. */
// Cookies, local storage and IndexedDB are never candidates; those hold the logins and the data, and
// everything in this budget is a re-downloadable copy. The service-worker caches joined the budget on
// 29 November 2026 after one real profile measured 270 MB of them in a single space — they are the
// same kind of bytes through a different door, and the engine clears them through its own API.
// 64 MB, down from 256: Bop keeps no cache after it closes — [purgeDisposableCaches] empties every
// one of these at quit — so this budget only bounds what a *running* session may hold, and 64 MB is
// still enough to stop a busy panel re-downloading what it just fetched. What it costs at worst is a
// re-fetch; what it returns is a disk that never grows into gigabytes. A machine with room can buy
// fewer re-fetches by hand (128–512).
const DEFAULT_BUDGET_MB = 64;
const BUDGETS_MB = [64, 128, 256, 512];
const MB = 1024 * 1024;

function budgetBytes(megabytes) {
  return (BUDGETS_MB.includes(Number(megabytes)) ? Number(megabytes) : DEFAULT_BUDGET_MB) * MB;
}

/** Evict least-recently-used disposable caches until the measured aggregate is under budget. */
async function enforce(entries, limitBytes) {
  const rows = entries.map((entry) => ({ ...entry, size: Math.max(0, Number(entry.size) || 0) }));
  let total = rows.reduce((sum, entry) => sum + entry.size, 0);
  const beforeBytes = total;
  const evicted = [];
  const errors = [];
  for (const entry of rows.sort((a, b) => (a.lastUsed || 0) - (b.lastUsed || 0))) {
    if (total <= limitBytes) break;
    try {
      await entry.clear();
      const after = Math.max(0, Number(await entry.measure()) || 0);
      total += after - entry.size;
      if (after < entry.size) evicted.push(entry.id);
      entry.size = after;
    } catch (error) {
      errors.push({ id: entry.id, message: String(error?.message || error).slice(0, 160) });
    }
  }
  return { beforeBytes, usageBytes: Math.max(0, total), budgetBytes: limitBytes,
    overBudget: total > limitBytes, evicted, errors };
}

module.exports = { DEFAULT_BUDGET_MB, BUDGETS_MB, MB, budgetBytes, enforce };
