'use strict';

/**
 * The bubble's space menu on the real panel, in a real DOM — the "bubble chat" surface where the
 * automatic app lists ([bopSpaceGroups]) must show up exactly as they do on the dashboard: one named
 * list row per folded app, unfolding on a click. Same jsdom approach as [dashboard-ui.test.js].
 */

const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const { JSDOM, VirtualConsole } = require('jsdom');

const renderer = path.join(__dirname, '..', 'src', 'renderer');
const html = fs.readFileSync(path.join(renderer, 'menu.html'), 'utf8');
const spaceGroups = fs.readFileSync(path.join(renderer, 'space-groups.js'), 'utf8');
const script = fs.readFileSync(path.join(renderer, 'menu.js'), 'utf8');

function space(id, appId, label, extra) {
  return {
    id, appId, label, kind: 'social', accent: '#5375ff', pending: 0, unread: null,
    openable: true, sleeping: false, monitoring: 'listening', loaded: true,
    browserNote: null, watch: { enabled: false }, ...extra,
  };
}

async function loadMenu(spaces) {
  const virtualConsole = new VirtualConsole();
  const errors = [];
  virtualConsole.on('jsdomError', (error) => errors.push(error));
  const dom = new JSDOM(html, { url: 'file:///menu.html', runScripts: 'outside-only', virtualConsole });
  const opened = [];
  dom.window.bop = {
    initialTheme: '',
    snapshot: async () => ({
      enabled: spaces,
      alerts: [],
      apps: [{ id: 'messenger', label: 'Messenger' }, { id: 'facebook', label: 'Facebook' }],
      theme: 'system',
    }),
    onChanged: () => {},
    menu: { openSpace: (id) => { opened.push(id); }, close: () => {} },
    checkNow: async () => {},
    bubble: { stop: () => {} },
  };
  dom.window.matchMedia = () => ({ matches: false, addEventListener: () => {}, removeEventListener: () => {} });
  // The panel loads the shared rule before its own script, exactly as menu.html does.
  dom.window.eval(spaceGroups);
  dom.window.eval(script);
  await settle();
  return { dom, opened, errors };
}

async function settle() {
  for (let tick = 0; tick < 8; tick += 1) await new Promise((resolve) => setImmediate(resolve));
}

const click = (dom, selector) => dom.window.document.querySelector(selector)
  .dispatchEvent(new dom.window.MouseEvent('click', { bubbles: true }));

test('an app with more than two spaces shows as one list row in the bubble menu', async () => {
  const { dom, errors } = await loadMenu([
    space('A', 'messenger', 'Work'), space('B', 'facebook', 'Family'),
    space('C', 'messenger', 'Side'), space('D', 'messenger', 'Fan', { pending: 2 }),
  ]);
  try {
    const doc = dom.window.document;
    const toggle = doc.querySelector('[data-toggle="messenger"]');
    assert.ok(toggle, 'the folded app list is one row in the menu');
    assert.match(toggle.textContent, /Messenger/);
    assert.match(toggle.textContent, /3 spaces/);
    assert.match(toggle.textContent, /2 cards waiting/);
    assert.deepStrictEqual([...doc.querySelectorAll('[data-open]')].map((row) => row.dataset.open), ['B'],
      'the folded spaces are held inside the list; only the lone one stays loose');
    assert.deepStrictEqual(errors, []);
  } finally {
    dom.window.close();
  }
});

test('clicking the list unfolds every space of that app, and clicking again folds it back', async () => {
  const { dom, errors } = await loadMenu([
    space('A', 'messenger', 'Work'), space('B', 'facebook', 'Family'),
    space('C', 'messenger', 'Side'), space('D', 'messenger', 'Fan'),
  ]);
  try {
    click(dom, '[data-toggle="messenger"]');
    await settle();
    assert.deepStrictEqual([...dom.window.document.querySelectorAll('[data-open]')].map((row) => row.dataset.open),
      ['A', 'C', 'D', 'B'], 'the list expands in place, in the spaces\' own order');
    click(dom, '[data-toggle="messenger"]');
    await settle();
    assert.deepStrictEqual([...dom.window.document.querySelectorAll('[data-open]')].map((row) => row.dataset.open), ['B']);
    assert.deepStrictEqual(errors, []);
  } finally {
    dom.window.close();
  }
});

test('two spaces of one app fold into a list row too', async () => {
  const { dom, opened, errors } = await loadMenu([
    space('A', 'messenger', 'Work'), space('B', 'messenger', 'Side'), space('C', 'facebook', 'Family'),
  ]);
  try {
    const doc = dom.window.document;
    assert.deepStrictEqual([...doc.querySelectorAll('[data-toggle]')].map((row) => row.dataset.toggle), ['messenger'],
      'the pair is one list, not two loose rows');
    assert.deepStrictEqual([...doc.querySelectorAll('[data-open]')].map((row) => row.dataset.open), ['C']);
    click(dom, '[data-toggle="messenger"]');
    await settle();
    assert.deepStrictEqual([...doc.querySelectorAll('[data-open]')].map((row) => row.dataset.open), ['A', 'B', 'C']);
    click(dom, '[data-open="B"]');
    assert.deepStrictEqual(opened, ['B'], 'a space inside the list still opens');
    assert.deepStrictEqual(errors, []);
  } finally {
    dom.window.close();
  }
});
