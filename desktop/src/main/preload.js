'use strict';

/**
 * The bridge for Bop's own windows only (dashboard, bubble, space menu, reminder card). Loaded from
 * local files, so it exposes the hub's whole control surface. Space pages get `space-preload.js`.
 */

const { contextBridge, ipcRenderer } = require('electron');

// A window that is told its theme up front paints the right colour on its first frame. Without it the
// small windows opened in dark mode while the snapshot was in flight, which is a white flash.
const themeArgument = process.argv.find((value) => value.startsWith('--bop-theme='));

contextBridge.exposeInMainWorld('bop', {
  initialTheme: themeArgument ? themeArgument.slice('--bop-theme='.length) : null,
  snapshot: () => ipcRenderer.invoke('bop:snapshot'),
  purgeCaches: () => ipcRenderer.invoke('bop:purge-caches'),
  openNotes: () => ipcRenderer.invoke('bop:notes-open'),
  setNotesSync: (enabled) => ipcRenderer.invoke('bop:notes-enable', enabled === true),
  copyNotesPairing: () => ipcRenderer.invoke('bop:notes-copy-pairing'),
  saveNotesPairingQr: () => ipcRenderer.invoke('bop:notes-save-pairing-qr'),

  addSpace: (request) => ipcRenderer.invoke('bop:add-space', request || {}),
  removeSpace: (id) => ipcRenderer.invoke('bop:remove-space', id),
  // Irreversible: the space and its isolated browser session are both erased.
  deleteSpace: (id) => ipcRenderer.invoke('bop:delete-space', id),
  revokeHost: (id, host) => ipcRenderer.invoke('bop:revoke-host', id, host),
  // The answer to the sign-in permission card; main resumes the held navigation when allowed.
  respondHostPermission: (requestId, allow) => ipcRenderer.invoke('bop:host-permission', requestId, allow === true),
  onHostRequest: (handler) => ipcRenderer.on('bop:host-request', (_event, request) => handler(request)),
  rename: (id, label) => ipcRenderer.invoke('bop:rename', id, label),
  selectApp: (id, appId, kind) => ipcRenderer.invoke('bop:select-app', id, appId, kind),
  setUrl: (id, url) => ipcRenderer.invoke('bop:set-url', id, url),
  setWatch: (id, patch) => ipcRenderer.invoke('bop:set-watch', id, patch),
  // Marks a mailbox/account as VIP: its waiting cards turn the bubble's badge red with white digits.
  setVip: (id, vip) => ipcRenderer.invoke('bop:set-vip', id, vip === true),
  setPhoneLayout: (id, on) => ipcRenderer.invoke('bop:set-phone-layout', id, on === true),
  // Parallel app spaces: several complete, isolated Bop profiles. See app-spaces.js in main.
  appSpaceCreate: (name) => ipcRenderer.invoke('bop:app-space-create', name),
  appSpaceRename: (id, name) => ipcRenderer.invoke('bop:app-space-rename', id, name),
  // Irreversible: the app space's whole profile — spaces, saved logins and notes — is erased.
  appSpaceDelete: (id) => ipcRenderer.invoke('bop:app-space-delete', id),
  // Switch reopens Bop in that app space; Open starts a second copy beside this one.
  appSpaceSwitch: (id) => ipcRenderer.invoke('bop:app-space-switch', id),
  appSpaceOpen: (id) => ipcRenderer.invoke('bop:app-space-open', id),
  setPreference: (key, value) => ipcRenderer.invoke('bop:set-preference', key, value),
  setBubble: (patch) => ipcRenderer.invoke('bop:set-bubble', patch || {}),
  // Opens the operating system's picture picker; the result is already decoded, cropped and small.
  chooseBubbleAvatar: () => ipcRenderer.invoke('bop:choose-bubble-avatar'),
  clearBubbleAvatar: () => ipcRenderer.invoke('bop:clear-bubble-avatar'),

  openSpace: (id) => ipcRenderer.invoke('bop:open-space', id),
  openAiInBrowser: (id) => ipcRenderer.invoke('bop:open-ai-in-browser', id),
  openSiteInBrowser: (id) => ipcRenderer.invoke('bop:open-site-in-browser', id),
  // The dashboard's dialogs are drawn by this renderer, which sits *below* the space panes in the
  // window; the main process raises it while a dialog is open so the dialog is clickable, not just
  // visible. See applyViewOrder in main.js.
  setModal: (open) => ipcRenderer.send('bop:modal', open === true),
  closeSpace: () => ipcRenderer.invoke('bop:close-space'),
  loadSpace: (id) => ipcRenderer.invoke('bop:load-space', id),
  reloadSpace: (id) => ipcRenderer.invoke('bop:reload-space', id),
  clearSpace: (id) => ipcRenderer.invoke('bop:clear-space', id),
  stopSpace: (id) => ipcRenderer.invoke('bop:stop-space', id),

  checkNow: () => ipcRenderer.invoke('bop:check-now'),
  checkUpdates: () => ipcRenderer.invoke('bop:check-updates'),
  openUpdate: () => ipcRenderer.invoke('bop:open-update'),

  // The multi-live grid ("Đa Live", 2.5.0). The dashboard measures its cells and owns the
  // buttons; main owns the panes and what they load — the split the space panes use. Only layout
  // geometry crosses this bridge, never page content.
  live: {
    layout: (geometry) => ipcRenderer.invoke('bop:live-layout', geometry),
    add: (request) => ipcRenderer.invoke('bop:live-add', request || {}),
    start: (index) => ipcRenderer.invoke('bop:live-start', index),
    stop: (index) => ipcRenderer.invoke('bop:live-stop', index),
    remove: (index) => ipcRenderer.invoke('bop:live-remove', index),
    reload: (index) => ipcRenderer.invoke('bop:live-reload', index),
    // Opens the platform's own sign-in page in the tile; Reload returns to the live link.
    login: (index) => ipcRenderer.invoke('bop:live-login', index),
    toggleMute: (index) => ipcRenderer.invoke('bop:live-mute', index),
    // Tapping the tile that is already maximised returns to the grid.
    zoom: (index) => ipcRenderer.invoke('bop:live-zoom', index == null ? null : index),
  },

  // The email password vault ("két mật khẩu", 2.5.0). The list carries no password in any form;
  // plaintext exists only as the answer to an explicit reveal.
  vault: {
    list: () => ipcRenderer.invoke('bop:vault-list'),
    add: (entry) => ipcRenderer.invoke('bop:vault-add', entry || {}),
    reveal: (id) => ipcRenderer.invoke('bop:vault-reveal', id),
    remove: (id) => ipcRenderer.invoke('bop:vault-remove', id),
  },

  acknowledge: (alertKey) => ipcRenderer.invoke('bop:ack', alertKey),
  acknowledgeAll: (id) => ipcRenderer.invoke('bop:ack-all', id || null),
  clearAlerts: () => ipcRenderer.invoke('bop:clear-alerts'),
  openExternal: (url) => ipcRenderer.invoke('bop:open-external', url),

  onChanged: (handler) => ipcRenderer.on('bop:changed', (_event, state) => handler(state)),
  onFocusSpace: (handler) => ipcRenderer.on('bop:focus-space', (_event, id) => handler(id)),

  // The reminder card. It is a surface, not a controller: it can open the account it names and hide
  // itself, and nothing else. Opening it means the user has seen that alert.
  reminder: {
    open: (spaceId, key) => ipcRenderer.send('bop:reminder-open', { spaceId, key }),
    hide: () => ipcRenderer.send('bop:reminder-hide'),
    // The card asks for its own show once the frame it drew carries the message; see [deliverReminder].
    painted: () => ipcRenderer.send('bop:reminder-painted'),
  },
  onReminder: (handler) => ipcRenderer.on('bop:reminder', (_event, card) => handler(card)),

  bubble: {
    // The bubble reports the pointer and main places the window, because the operating system's own
    // drag (`-webkit-app-region`) was measured missing the hand that dragged it, and only the thin ring
    // around the button was draggable at all. See [bubbleDragStart] in main.js.
    dragStart: (point) => ipcRenderer.send('bop:bubble-drag-start', point),
    dragMove: (point) => ipcRenderer.send('bop:bubble-drag-move', point),
    dragEnd: (point) => ipcRenderer.send('bop:bubble-drag-end', point),
    click: () => ipcRenderer.send('bop:bubble-click'),
    double: () => ipcRenderer.send('bop:bubble-double'),
    menu: () => ipcRenderer.send('bop:bubble-menu'),
    // A translucent bubble returns to full strength while the cursor is on it.
    hover: (on) => ipcRenderer.send('bop:bubble-hover', on === true),
    stop: () => ipcRenderer.send('bop:bubble-stop'),
  },
  menu: {
    openSpace: (id) => ipcRenderer.send('bop:menu-open-space', id),
    close: () => ipcRenderer.send('bop:menu-close'),
  },
});
