'use strict';

/**
 * The two 2.5.0 pages — the multi-live grid and the email vault — on the real dashboard, in a real
 * DOM (the same jsdom approach as dashboard-ui.test.js and notes-ui.test.js). What is pinned here is
 * what a user meets: the cells and the form exist, a click reaches the bridge with the right shape,
 * a vault row shows a mask and never the password, and the Vietnamese catalog actually paints.
 */

const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const { JSDOM, VirtualConsole } = require('jsdom');

const renderer = path.join(__dirname, '..', 'src', 'renderer');
const html = fs.readFileSync(path.join(renderer, 'index.html'), 'utf8');
const script = fs.readFileSync(path.join(renderer, 'app.js'), 'utf8');
const i18n = fs.readFileSync(path.join(__dirname, '..', 'src', 'i18n.js'), 'utf8');
const spaceGroups = fs.readFileSync(path.join(renderer, 'space-groups.js'), 'utf8');

function snapshot(overrides) {
  return {
    spaces: [],
    notes: [],
    slots: ['A'],
    notesSync: { enabled: false, running: false, error: null, token: '', port: 38671, addresses: [], pairingCode: '', lastSyncAt: 0, localDirty: false },
    enabled: [],
    alerts: [],
    theme: 'light',
    bubble: false,
    bubblePrefs: { size: 64, opacity: 1, doubleClick: 'menu', overFullscreen: false, avatar: '' },
    bubbleAvatar: '',
    bubbleSizes: [48, 64, 80],
    bubbleDoubleClick: ['menu', 'toggle'],
    defaultPhoneLayout: false,
    watchWhileRunning: true,
    messageSound: true,
    keepPagesAlive: true,
    globalHotkey: true,
    globalHotkeyRegistered: true,
    update: { mode: 'dev', version: '', url: '', notes: '', checkedAt: 0, error: '' },
    startAtLogin: true,
    liveLimit: 1,
    liveLimits: [1, 2, 3, 5, 8, 0],
    appSpaces: {
      currentId: 'main', currentName: 'Main', mainId: 'main', nameMax: 40, root: 'C:/tmp/Bop',
      spaces: [{ id: 'main', name: 'Main', createdAt: 0, current: true, dir: 'C:/tmp/Bop' }],
    },
    sleeping: [],
    notesUiEnabled: false,
    notesSyncRunning: false,
    autoStart: { wanted: true, supported: true, registered: true, portable: false, error: null },
    tray: true,
    dashboardVisible: true,
    startedAtLogin: false,
    packaged: true,
    diskError: null,
    encryption: true,
    apps: [],
    liveSlots: [],
    versions: { app: '2.5.0', electron: '45.0.0', chrome: '130.0.0', platform: 'win32 x64', os: '10.0', partitionPrefix: 'persist:bop-' },
    ...overrides,
  };
}

async function loadDashboard(state) {
  const virtualConsole = new VirtualConsole();
  const errors = [];
  virtualConsole.on('jsdomError', (error) => errors.push(error));
  const dom = new JSDOM(html, { url: 'file:///index.html', runScripts: 'outside-only', virtualConsole });
  const calls = { layout: [], liveAdd: [], liveStart: [], vaultList: 0, vaultAdd: [], vaultReveal: [], vaultRemove: [] };
  let vaultEntries = [{ id: 'v1', email: 'an@example.com', label: 'chinh', updatedAt: 1000 }];
  const bridge = new Proxy({}, {
    get: (_target, key) => {
      if (key === 'snapshot') return async () => state;
      if (key === 'onChanged' || key === 'onFocusSpace' || key === 'onReminder' || key === 'onHostRequest') return () => {};
      if (key === 'live') return {
        layout: async (geometry) => { calls.layout.push(geometry); return { ok: true }; },
        add: async (request) => { calls.liveAdd.push(request); return { ok: true }; },
        start: async (index) => { calls.liveStart.push(index); return { ok: true }; },
        stop: async () => ({ ok: true }),
        remove: async () => ({ ok: true }),
        reload: async () => ({ ok: true }),
        login: async () => ({ ok: true }),
        toggleMute: async () => ({ ok: true }),
      };
      if (key === 'vault') return {
        list: async () => { calls.vaultList += 1; return vaultEntries; },
        add: async (entry) => {
          calls.vaultAdd.push(entry);
          vaultEntries = [{ id: 'v2', email: String(entry.email).toLowerCase(), label: entry.label || '', updatedAt: 2000 }];
          return { ok: true };
        },
        reveal: async (id) => { calls.vaultReveal.push(id); return { password: 'mat-khau-bi-mat' }; },
        remove: async (id) => {
          calls.vaultRemove.push(id);
          vaultEntries = [];
          return { ok: true };
        },
      };
      return async () => ({ ok: true });
    },
  });
  dom.window.bop = bridge;
  dom.window.matchMedia = () => ({ matches: false, addEventListener: () => {}, removeEventListener: () => {} });
  dom.window.eval(i18n);
  dom.window.eval(spaceGroups);
  dom.window.eval(script);
  for (let tick = 0; tick < 8; tick += 1) await new Promise((resolve) => setImmediate(resolve));
  return { dom, calls, errors };
}

async function show(dom, name) {
  dom.window.document.querySelector(`button[data-page="${name}"]`)
    .dispatchEvent(new dom.window.MouseEvent('click', { bubbles: true }));
  for (let tick = 0; tick < 8; tick += 1) await new Promise((resolve) => setImmediate(resolve));
}

const click = (dom, selector) => dom.window.document.querySelector(selector)
  .dispatchEvent(new dom.window.MouseEvent('click', { bubbles: true }));

test('the live page draws four cells, the add form, and reports the cells to main', async (t) => {
  const { dom, calls, errors } = await loadDashboard(snapshot({ language: 'en' }));
  t.after(() => dom.window.close());

  await show(dom, 'live');
  const doc = dom.window.document;
  assert.equal(doc.querySelectorAll('[data-live-cell]').length, 4);
  assert.ok(doc.getElementById('live-url'));
  assert.ok(doc.getElementById('live-add'));
  // The panes are placed from these exact rectangles — the page measured them and said so.
  assert.equal(calls.layout.length >= 1, true);
  assert.equal(calls.layout[calls.layout.length - 1].cells.length, 4);

  // Pasting a link and pressing Add sends the first free tile; the platform is left for main to
  // detect from the link (the picker's "Auto").
  doc.getElementById('live-url').value = 'https://www.tiktok.com/@a/live';
  doc.getElementById('live-label').value = 'Ca si A';
  click(dom, '#live-add');
  for (let tick = 0; tick < 8; tick += 1) await new Promise((resolve) => setImmediate(resolve));
  // Field by field: the request object is a jsdom-realm object, whose prototype is not this
  // realm's — deepEqual would fail on the prototype alone and pin nothing.
  const sent = calls.liveAdd[calls.liveAdd.length - 1];
  assert.equal(sent.index, 0);
  assert.equal(sent.type, null);
  assert.equal(sent.url, 'https://www.tiktok.com/@a/live');
  assert.equal(sent.label, 'Ca si A');
  assert.deepEqual(errors, []);
});

test('the vault page masks every password and reveals one only when asked', async (t) => {
  const { dom, calls, errors } = await loadDashboard(snapshot({ language: 'en' }));
  t.after(() => dom.window.close());

  await show(dom, 'vault');
  const doc = dom.window.document;
  assert.ok(doc.getElementById('vault-email'));
  const text = () => doc.getElementById('main').textContent;
  assert.ok(text().includes('an@example.com'));
  assert.ok(text().includes('••••••••'));
  assert.ok(!text().includes('mat-khau-bi-mat')); // the list carries no password at all

  click(dom, '[data-vault-action="reveal"]');
  for (let tick = 0; tick < 8; tick += 1) await new Promise((resolve) => setImmediate(resolve));
  assert.deepEqual(calls.vaultReveal, ['v1']);
  assert.ok(text().includes('mat-khau-bi-mat')); // plaintext only after an explicit reveal

  // Saving a new account goes through the bridge with the form's values.
  doc.getElementById('vault-email').value = 'b@example.com';
  doc.getElementById('vault-password').value = 'mat-khau-2';
  click(dom, '#vault-add');
  for (let tick = 0; tick < 8; tick += 1) await new Promise((resolve) => setImmediate(resolve));
  const saved = calls.vaultAdd[calls.vaultAdd.length - 1];
  assert.equal(saved.email, 'b@example.com');
  assert.equal(saved.password, 'mat-khau-2');
  assert.equal(saved.label, '');
  assert.deepEqual(errors, []);
});

test('the Vietnamese catalog paints the two new sections', async (t) => {
  const { dom } = await loadDashboard(snapshot({ language: 'vi' }));
  t.after(() => dom.window.close());

  await show(dom, 'live');
  const doc = dom.window.document;
  const nav = doc.getElementById('nav').textContent;
  assert.ok(nav.includes('Đa Live'));
  assert.ok(nav.includes('Két mật khẩu'));
  assert.ok(doc.getElementById('main').textContent.includes('Bốn live cùng lúc.'));

  await show(dom, 'vault');
  assert.ok(doc.getElementById('main').textContent.includes('Mật khẩu email của bạn, được niêm.'));
});