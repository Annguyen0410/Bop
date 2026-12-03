'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const { createLiveGrid, SLOT_COUNT } = require('../src/main/live-grid.js');

/** A fake tile view that records every call — the grid must never need a real engine to test. */
function fakeHarness() {
  const created = [];
  const persisted = [];
  const grid = createLiveGrid({
    createView(spec) {
      const calls = [];
      const handle = {
        spec,
        calls,
        bounds: null,
        visible: null,
        muted: null,
        destroyed: false,
        load(url) { calls.push(['load', url]); },
        reload() { calls.push(['reload']); },
        setMuted(on) { this.muted = on; calls.push(['setMuted', on]); },
        setBounds(rect) { this.bounds = rect; },
        setVisible(on) { this.visible = on; },
        destroy() { this.destroyed = true; calls.push(['destroy']); },
      };
      created.push(handle);
      return handle;
    },
    persist(slots) { persisted.push(slots); },
  });
  return { grid, created, persisted };
}

test('a grid holds exactly four slots and starts them muted', () => {
  const { grid, created } = fakeHarness();
  assert.equal(grid.slots().length, SLOT_COUNT);
  assert.ok(grid.slots().every((slot) => slot.status === 'idle' && !slot.started));

  const result = grid.add(0, { url: 'https://www.tiktok.com/@a/live' });
  assert.deepEqual(result, { ok: true });
  assert.equal(created.length, 1);
  // Detected as TikTok from the URL alone, labelled with the channel.
  assert.equal(grid.slots()[0].type, 'TIKTOK_WEB');
  assert.equal(grid.slots()[0].label, '@a · LIVE');
  // Four live audios at once is noise: a tile begins silent until the user says otherwise.
  assert.equal(grid.slots()[0].muted, true);
  assert.equal(created[0].muted, true);
  // Silent before the first byte: the tile is muted, then told what to load.
  assert.deepEqual(created[0].calls.slice(0, 2), [
    ['setMuted', true],
    ['load', 'https://www.tiktok.com/@a/live'],
  ]);
});

test('a rejected link changes nothing on the grid', () => {
  const { grid, created } = fakeHarness();
  const result = grid.add(1, { type: 'TIKTOK_WEB', url: 'https://example.com/not-live' });
  assert.ok(result.error);
  assert.equal(grid.slots()[1].started, false);
  assert.equal(created.length, 0);
});

test('the persisted list carries the link and never anything else', () => {
  const { grid, persisted } = fakeHarness();
  grid.add(0, { type: 'YOUTUBE_WEB', url: 'https://www.youtube.com/@kenh/live' });
  grid.toggleMute(0);
  const saved = persisted[persisted.length - 1];
  assert.equal(saved.length, SLOT_COUNT);
  assert.equal(saved[0].url, 'https://www.youtube.com/@kenh/live');
  assert.equal(saved[0].muted, false);
  assert.deepEqual(Object.keys(saved[0]).sort(), ['label', 'muted', 'type', 'url']);
});

test('the dashboard decides the geometry: a tile without a real rectangle parks its pane', () => {
  const { grid, created } = fakeHarness();
  const cells = [0, 1, 2, 3].map((i) => ({ x: (i % 2) * 300, y: Math.floor(i / 2) * 200, width: 290, height: 190 }));

  grid.add(0, { type: 'WEB', url: 'https://kick.com/a' });
  grid.add(3, { type: 'WEB', url: 'https://kick.com/b' });
  grid.setLayout({ active: true, cells });

  assert.deepEqual(created[0].bounds, cells[0]);
  assert.equal(created[0].visible, true);
  assert.deepEqual(created[1].bounds, cells[3]);

  // Maximising tile 3 is a layout the dashboard draws: the big rectangle for that slot and no
  // real one for the rest — which is exactly what parks the other panes.
  grid.setLayout({ active: true, cells: [null, null, null, { x: 0, y: 0, width: 590, height: 390 }] });
  assert.equal(created[0].visible, false);
  assert.equal(created[0].bounds.x, -20000);
  assert.deepEqual(created[1].bounds, { x: 0, y: 0, width: 590, height: 390 });

  grid.setLayout({ active: false });
  assert.equal(created[0].visible, false);
  assert.equal(created[1].visible, false);
});

test('stop keeps the link, remove forgets it', () => {
  const { grid, created, persisted } = fakeHarness();
  grid.add(2, { type: 'WEB', url: 'https://kick.com/c' });
  grid.stop(2);
  assert.equal(created[0].destroyed, true);
  assert.equal(grid.slots()[2].started, false);
  assert.equal(grid.slots()[2].url, 'https://kick.com/c'); // the link stays for a later Start

  grid.remove(2);
  assert.equal(grid.slots()[2].url, '');
  assert.equal(persisted[persisted.length - 1][2], null);
});

test('status reports flow through to the dashboard list', () => {
  const { grid } = fakeHarness();
  grid.add(0, { type: 'WEB', url: 'https://kick.com/x' });
  grid.setStatus(0, 'live-page');
  assert.equal(grid.slots()[0].status, 'live-page');
  grid.setStatus(0, 'error', 'Page failed to load.');
  assert.equal(grid.slots()[0].status, 'error');
  assert.equal(grid.slots()[0].error, 'Page failed to load.');
});