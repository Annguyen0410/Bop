'use strict';

/**
 * Navigation policy for Bop's own windows (dashboard, bubble, space menu, reminder card, notes).
 *
 * Those windows carry `preload.js` (or `notes-preload.js`), which exposes the hub's control surface.
 * A local renderer document must therefore never be replaced by a remote page: a redirect or a link
 * that left the renderer directory would hand the bridge to whatever page it landed on. The rule is
 * one line: the main frame may only be a `file:` URL inside `desktop/src/renderer` (which includes
 * reloading the same page), and every `window.open` is denied.
 */

const path = require('node:path');
const { fileURLToPath } = require('node:url');

/** True only for a file: URL whose resolved path sits inside [rendererDir]. */
function isLocalRendererUrl(url, rendererDir) {
  try {
    const parsed = new URL(String(url));
    if (parsed.protocol !== 'file:') return false;
    const target = path.resolve(fileURLToPath(parsed));
    const root = path.resolve(rendererDir);
    const relative = path.relative(root, target);
    return !!relative && !relative.startsWith('..') && !path.isAbsolute(relative);
  } catch (_) {
    return false;
  }
}

/** Installs the main-frame navigation guards and the deny-all window-open handler on [webContents]. */
function guardLocalRenderer(webContents, rendererDir) {
  const allowed = (url) => isLocalRendererUrl(url, rendererDir);
  webContents.on('will-navigate', (event, url) => {
    if (!allowed(url)) event.preventDefault();
  });
  webContents.on('will-redirect', (event, url, _isInPlace, isMainFrame) => {
    if (isMainFrame === false) return;
    if (!allowed(url)) event.preventDefault();
  });
  webContents.setWindowOpenHandler(() => ({ action: 'deny' }));
}

module.exports = { isLocalRendererUrl, guardLocalRenderer };
