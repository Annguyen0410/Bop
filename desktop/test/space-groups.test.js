'use strict';

/**
 * The automatic app list rule the dashboard and the bubble menu share: one app with two or more
 * spaces folds into one named list, and the list unfolds again on a click. Same rule as the phone's
 * [SpaceGroupsTest]; see `space-groups.js` for why the module is both a window global and a require.
 */

const test = require('node:test');
const assert = require('node:assert/strict');
const spaceGroups = require('../src/renderer/space-groups.js');

function space(id, appId, label = `Account ${id}`) {
  return { id, appId, label };
}

function threeMessengers() {
  return [
    space('A', 'messenger', 'Work'),
    space('B', 'facebook'),
    space('C', 'messenger', 'Side'),
    space('D', 'messenger', 'Fan'),
    space('E', 'telegram'),
  ];
}

test('more than two spaces of one app fold into one list named after the app', () => {
  const entries = spaceGroups.plan(threeMessengers(), (appId) => ({ messenger: 'Messenger' })[appId] || appId);
  assert.strictEqual(entries.length, 3);
  const group = entries.filter((entry) => entry.type === 'group')[0];
  assert.strictEqual(group.appId, 'messenger');
  assert.strictEqual(group.label, 'Messenger');
  assert.deepStrictEqual(group.members.map((member) => member.label), ['Work', 'Side', 'Fan']);
  assert.strictEqual(entries.filter((entry) => entry.type === 'single').length, 2);
});

test('two spaces of one app fold into a list of two', () => {
  const entries = spaceGroups.plan([space('A', 'messenger'), space('B', 'messenger')]);
  assert.strictEqual(entries.length, 1);
  assert.strictEqual(entries[0].type, 'group');
  assert.deepStrictEqual(entries[0].members.map((member) => member.id), ['A', 'B']);
});

test('a list sits where its first space sat and other rows keep their place', () => {
  const entries = spaceGroups.plan(threeMessengers());
  assert.deepStrictEqual(entries.map((entry) => entry.appId), ['messenger', 'facebook', 'telegram']);
});

test('every app gets its own list and lone apps never join one', () => {
  const entries = spaceGroups.plan(threeMessengers().concat([
    space('F', 'telegram', 'TG 1'), space('G', 'telegram', 'TG 2'), space('H', 'telegram', 'TG 3'),
  ]));
  const groups = entries.filter((entry) => entry.type === 'group');
  assert.deepStrictEqual(groups.map((group) => group.appId), ['messenger', 'telegram']);
  assert.deepStrictEqual(groups.map((group) => group.members.length), [3, 4]);
  assert.deepStrictEqual(entries.filter((entry) => entry.type === 'single').map((entry) => entry.space.label), ['Account B']);
});

test('a list never mixes spaces of different apps', () => {
  for (const entry of spaceGroups.plan(threeMessengers())) {
    if (entry.type === 'group') assert.ok(entry.members.every((member) => member.appId === entry.appId));
  }
});
