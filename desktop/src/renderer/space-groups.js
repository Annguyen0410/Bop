'use strict';

/**
 * Automatic app lists: one app with more than two spaces folds into a single named list.
 *
 * The rule is the phone's [SpaceGroups] (app/src/main/java/com/example/twoaccmess/SpaceGroups.kt) kept
 * in step here: Messenger with three or more spaces shows as one "Messenger" list in the dashboard and
 * in the bubble's space menu, and clicking the list unfolds its spaces again. Two spaces of one app stay
 * two ordinary rows — a list of two would hide as much as it tidied. Nothing is persisted: the moment an
 * app drops below GROUP_MIN spaces the list simply stops existing.
 *
 * A plain script, not a bare CommonJS module: the renderers load it with a `<script>` tag before their
 * own code (the way `i18n.js` is loaded) and it lands on `window.bopSpaceGroups`, while the unit tests
 * `require` it.
 */
(function (root, factory) {
  const api = factory();
  if (typeof module === 'object' && module.exports) module.exports = api;
  if (root) root.bopSpaceGroups = api;
})(typeof window !== 'undefined' ? window : null, function () {
  /** "More than two spaces" is the fold rule — three of one app make a list, two do not. */
  const GROUP_MIN = 3;

  /**
   * Folds `spaces` into entries, keeping the original order wherever possible: a list sits where its
   * first space sat, and apps below the fold rule keep every row exactly where it was. `labelOf` names
   * the list after the app (never after one of its accounts).
   */
  function plan(spaces, labelOf) {
    const name = typeof labelOf === 'function' ? labelOf : (appId) => appId;
    const counts = new Map();
    for (const space of spaces) counts.set(space.appId, (counts.get(space.appId) || 0) + 1);
    const folded = new Set([...counts].filter(([, size]) => size >= GROUP_MIN).map(([appId]) => appId));
    const emitted = new Set();
    const entries = [];
    for (const space of spaces) {
      if (!folded.has(space.appId)) { entries.push({ type: 'single', appId: space.appId, space }); continue; }
      if (emitted.has(space.appId)) continue;
      emitted.add(space.appId);
      entries.push({
        type: 'group', appId: space.appId, label: name(space.appId),
        members: spaces.filter((member) => member.appId === space.appId),
      });
    }
    return entries;
  }

  return { GROUP_MIN, plan };
});
