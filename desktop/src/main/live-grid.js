'use strict';

/**
 * The 2 × 2 multi-live grid: four tiles, each an independent web page (or a native HLS/DASH
 * stream) the user has pointed at. This is the state and action layer; it never touches
 * Electron directly — the view behind a tile arrives from an injected `createView` factory,
 * which is what makes every rule here testable with fakes and what keeps the Electron wiring
 * in main.js to one thin shell.
 *
 * Behaviour kept from the Android `:live` module: tiles start muted (four live audios at once
 * is noise), one sign-in per platform is shared by the tiles of that platform, and a tile only
 * ever loads what the user asked it to — nothing is fetched at startup to "restore" a grid.
 */

const livePlatform = require('./live-platform');

const SLOT_COUNT = 4;
const STATUSES = ['idle', 'loading', 'live-page', 'other-page', 'login', 'error'];

function createLiveGrid({ createView, onChange, persist } = {}) {
  /** @type {Array<null | {index:number, type:string, url:string, label:string, muted:boolean,
   *   status:string, error:string|null, view:any}>} */
  const tiles = Array(SLOT_COUNT).fill(null);
  let layoutState = { active: false, cells: [] };

  const emitChange = () => { if (onChange) onChange(slots()); };
  const save = () => {
    if (persist) {
      persist(tiles.map((tile) => (tile
        ? { type: tile.type, url: tile.url, label: tile.label, muted: tile.muted }
        : null)));
    }
  };

  /** What the dashboard draws. No secrets here — labels, statuses and controls only. */
  function slots() {
    return tiles.map((tile, index) => (tile
      ? {
        index,
        type: tile.type,
        url: tile.url,
        label: tile.label,
        muted: tile.muted,
        started: !!tile.view,
        status: tile.status,
        error: tile.error,
      }
      : { index, type: null, url: '', label: '', muted: true, started: false, status: 'idle', error: null }));
  }

  function applyLayout() {
    const { active, cells } = layoutState;
    for (let index = 0; index < SLOT_COUNT; index += 1) {
      const tile = tiles[index];
      if (!tile || !tile.view) continue;
      // The dashboard decides where every tile belongs — a grid cell, the whole area while one
      // tile is maximised, or nothing at all. A slot given no real rectangle parks its pane
      // offscreen rather than hiding it only: an unseen tile keeps loading but must not compose.
      const rect = active && cells && cells[index] ? cells[index] : null;
      if (rect && rect.width > 1 && rect.height > 1) {
        tile.view.setBounds(rect);
        tile.view.setVisible(true);
      } else {
        tile.view.setBounds({ x: -20000, y: -20000, width: 1, height: 1 });
        tile.view.setVisible(false);
      }
    }
  }

  function setStatus(index, status, error = null) {
    const tile = tiles[index];
    if (!tile) return;
    tile.status = STATUSES.includes(status) ? status : 'other-page';
    tile.error = error;
    emitChange();
  }

  /**
   * Point a tile at a source and load it now. The URL passes the same platform rules as the
   * Android grid; a rejected link changes nothing.
   */
  function add(index, { type, url, label } = {}) {
    if (index < 0 || index >= SLOT_COUNT) return { error: 'No such tile.' };
    const sourceType = type || livePlatform.detect(url);
    const check = livePlatform.validate(sourceType, url);
    if (check.error) return { error: check.error };
    const tile = {
      index,
      type: sourceType,
      url: check.url,
      label: (label || '').trim() || livePlatform.defaultLabel(sourceType, check.url),
      muted: true,
      status: 'idle',
      error: null,
      view: null,
    };
    stop(index);
    tiles[index] = tile;
    start(index);
    save();
    emitChange();
    return { ok: true };
  }

  /**
   * Bring a saved slot back as a *stopped* slot: the link, label and mute state are the user's,
   * the page is not fetched until they press Start. Launch must never fetch a page behind the
   * user's back — the startup pin in the smoke run measures exactly that.
   */
  function restore(index, { type, url, label, muted } = {}) {
    if (index < 0 || index >= SLOT_COUNT || !url) return;
    tiles[index] = {
      index,
      type: type || livePlatform.detect(url) || livePlatform.TYPES.WEB,
      url: String(url),
      label: String(label || ''),
      muted: muted !== false,
      status: 'idle',
      error: null,
      view: null,
    };
    emitChange();
  }

  /** (Re)create the tile's page. Silent at startup on purpose: the user presses Start. */
  function start(index) {
    const tile = tiles[index];
    if (!tile || tile.view) return;
    const view = createView({
      index,
      type: tile.type,
      url: tile.url,
      partition: livePlatform.partitionFor(tile.type),
      emit: (status, error) => setStatus(index, status, error),
    });
    tile.view = view;
    tile.status = 'loading';
    tile.error = null;
    if (view.setMuted) view.setMuted(tile.muted);
    if (view.load) view.load(tile.url);
    applyLayout();
    emitChange();
  }

  /** Stop the tile's page but keep its slot (the link stays for a later Start). */
  function stop(index) {
    const tile = tiles[index];
    if (!tile || !tile.view) return;
    if (tile.view.destroy) tile.view.destroy();
    tile.view = null;
    tile.status = 'idle';
    emitChange();
  }

  /** Stop the tile and forget its slot — the grid's Close. */
  function remove(index) {
    const tile = tiles[index];
    if (!tile) return;
    stop(index);
    tiles[index] = null;
    save();
    emitChange();
  }

  /** Open the platform's own sign-in page in the tile; Reload returns to the live link after. */
  function login(index) {
    const tile = tiles[index];
    if (!tile || !tile.view) return;
    tile.status = 'loading';
    if (tile.view.load) tile.view.load(livePlatform.loginUrl(tile.type));
    emitChange();
  }

  function reload(index) {
    const tile = tiles[index];
    if (!tile) return;
    if (!tile.view) { start(index); return; }
    tile.status = 'loading';
    tile.error = null;
    if (tile.view.reload) tile.view.reload();
    emitChange();
  }

  function toggleMute(index) {
    const tile = tiles[index];
    if (!tile) return;
    tile.muted = !tile.muted;
    if (tile.view && tile.view.setMuted) tile.view.setMuted(tile.muted);
    save();
    emitChange();
  }

  /** Where the tiles belong, measured by the dashboard and sent here on every layout change. */
  function setLayout({ active, cells } = {}) {
    layoutState = { active: active === true, cells: cells || [] };
    applyLayout();
  }

  /** Everything off screen and silent — leaving the live page, a modal above it, or quitting. */
  function hideAll() {
    setLayout({ active: false, cells: [] });
  }

  /** Everything off and silent — quitting or leaving for good. The saved list survives. */
  function stopAll() {
    for (let index = 0; index < SLOT_COUNT; index += 1) stop(index);
    save();
    emitChange();
  }

  return {
    SLOT_COUNT,
    slots,
    add,
    restore,
    start,
    stop,
    remove,
    reload,
    login,
    toggleMute,
    setLayout,
    hideAll,
    stopAll,
    setStatus,
  };
}

module.exports = { createLiveGrid, SLOT_COUNT };