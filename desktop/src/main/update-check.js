'use strict';

/**
 * What is new, and how it reaches the user.
 *
 * The builds are not code-signed yet (docs/proposal-update-signing.md), so this deliberately stops
 * short of `electron-updater` for now: an updater that silently replaces a binary nobody signed is the
 * supply chain the security review refuses, and the proposal itself orders signing first. What every
 * build gets today is the honest half of the feature — Bop notices a newer release and opens that
 * release's own page in the user's browser, where the download has been all along.
 *
 * The shape is what the proposal describes, so signing can add the applying half later without
 * changing this module's answers: [updatePlan] names the mode, [parseRelease] is the feed parser, and
 * both are pure so the pinned tests below can pin them.
 *
 * The feed is GitHub's "latest release" for this repository over HTTPS. The URL that is opened is
 * pinned to github.com in [parseRelease], so a compromised feed cannot send the user's browser
 * somewhere else.
 */

const https = require('node:https');

const REPO = 'Annguyen0410/Bop';
const FEED_URL = `https://api.github.com/repos/${REPO}/releases/latest`;
const RELEASE_HOST = 'github.com';
/** Six hours is the proposal's cadence: new enough to notice a release, rare enough to ignore. */
const CHECK_EVERY_MS = 6 * 60 * 60 * 1000;
const REQUEST_TIMEOUT_MS = 10_000;

/**
 * How updates reach this build. A development build never phones home and never offers to replace
 * itself; a packaged build is 'link' until it is signed, at which point the installed (NSIS) build
 * becomes 'auto' and applies what electron-updater verifies. 'portable' is informational for the copy
 * in Settings — the portable EXE stays 'link' even after signing, because electron-updater does not
 * update it.
 */
function updatePlan({ packaged = false, portable = false } = {}) {
  if (!packaged) return { mode: 'dev', applies: false };
  return { mode: 'link', applies: false, portable: portable === true };
}

/**
 * "Is `latest` newer than `current`?" — strict: a re-release of the same version is not an update, and
 * a prerelease is older than its release (`0.4.0-rc1` < `0.4.0`). Junk is never newer, so a garbled tag
 * can never push a "update available" badge at the user.
 */
function isNewer(latest, current) {
  const parse = (value) => {
    const match = /^v?(\d+)\.(\d+)\.(\d+)(?:-([0-9A-Za-z.-]+))?$/.exec(String(value || '').trim());
    return match ? { parts: [+match[1], +match[2], +match[3]], tag: match[4] || '' } : null;
  };
  const a = parse(latest);
  const b = parse(current);
  if (!a || !b) return false;
  for (let i = 0; i < 3; i += 1) {
    if (a.parts[i] !== b.parts[i]) return a.parts[i] > b.parts[i];
  }
  if (a.tag === b.tag) return false;
  // A release outranks any of its prereleases; two prereleases compare by name, which is good enough
  // for rc1 < rc2 and wrong only for exotic tags that never ship here.
  if (!a.tag) return true;
  if (!b.tag) return false;
  return a.tag > b.tag;
}

/**
 * The one release worth showing, or null. The page is pinned to https://github.com/... — the feed is
 * input, and this is the only place a URL from it can become something the app opens.
 */
function parseRelease(json, currentVersion) {
  if (!json || typeof json !== 'object' || Array.isArray(json)) return null;
  const version = typeof json.tag_name === 'string' ? json.tag_name.trim().replace(/^v/i, '') : '';
  const url = typeof json.html_url === 'string' ? json.html_url.trim() : '';
  if (!isNewer(version, currentVersion)) return null;
  let parsed;
  try {
    parsed = new URL(url);
  } catch (_) {
    return null;
  }
  if (parsed.protocol !== 'https:' || parsed.hostname.toLowerCase() !== RELEASE_HOST) return null;
  return { version, url: parsed.toString(), notes: typeof json.body === 'string' ? json.body.slice(0, 2000) : '' };
}

/**
 * Whether a newer release still deserves its on-screen card. The card is announced once per release
 * version: dismissing it, letting it expire, or restarting the old build must not bring it back every
 * six hours, while Settings and the tray tooltip keep telling the truth until the app is updated.
 */
function shouldAnnounce(release, notifiedVersion) {
  if (!release || typeof release !== 'object' || !release.version || !release.url) return false;
  return release.version !== String(notifiedVersion || '').trim();
}

/**
 * A newer build launched while an older copy is still in the tray (the ordinary result of installing an
 * update and opening it without quitting first). Returns the executable to hand over to, or null for a
 * same-version launch or a missing / unexpected path. The caller still verifies the file exists.
 */
function handoffExecutable(data, currentVersion) {
  if (!data || typeof data !== 'object') return null;
  const version = typeof data.version === 'string' ? data.version.trim() : '';
  const executable = typeof data.execPath === 'string' ? data.execPath.trim() : '';
  if (!isNewer(version, currentVersion)) return null;
  const base = executable.split(/[\\/]/).pop() || '';
  if (!/^Bop[^\\/]*\.exe$/i.test(base)) return null;
  return executable;
}

function fetchLatestRelease() {
  return new Promise((resolve, reject) => {
    const request = https.get(FEED_URL, {
      headers: { 'User-Agent': 'Bop', Accept: 'application/vnd.github+json' },
      timeout: REQUEST_TIMEOUT_MS,
    }, (response) => {
      if (response.statusCode !== 200) { response.resume(); reject(new Error(`the release feed answered ${response.statusCode}`)); return; }
      let body = '';
      response.setEncoding('utf8');
      response.on('data', (chunk) => {
        body += chunk;
        if (body.length > 1_000_000) { request.destroy(); reject(new Error('the release feed is too large')); }
      });
      response.on('end', () => {
        try { resolve(JSON.parse(body)); } catch (_) { reject(new Error('the release feed is not JSON')); }
      });
    });
    request.on('timeout', () => { request.destroy(); reject(new Error('the release feed timed out')); });
    request.on('error', reject);
  });
}

module.exports = { REPO, FEED_URL, CHECK_EVERY_MS, updatePlan, isNewer, parseRelease, shouldAnnounce, handoffExecutable, fetchLatestRelease };