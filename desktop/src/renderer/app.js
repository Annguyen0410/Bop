'use strict';

/**
 * The dashboard. Deliberately a small hand-written renderer: no framework, no build step, instant
 * start. Everything it draws comes from the main process, and it never guesses at state — it redraws
 * from the snapshot the main process sends after every change.
 */

// The user's language. Every string below goes through t(); the English string is its own key, so a
// missing translation renders the original text instead of a blank screen (see src/i18n.js).
const t = (text, vars) => {
  if (window.bopI18n) return window.bopI18n.t(text, vars);
  // No catalog loaded (a broken load): fill the placeholders anyway so a key can never leak as UI.
  let out = text;
  if (vars) for (const [key, value] of Object.entries(vars)) out = out.split(`{${key}}`).join(String(value));
  return out;
};

const el = (id) => document.getElementById(id);
let state = null;
let page = 'spaces';
let modal = null;
// The reason the last picture pick was refused, shown in the bubble card until the next attempt: a
// dialog that silently does nothing is the one outcome a picker must never have.
let avatarError = '';
// The same rule for the app-space switcher: a refused create/rename/delete says why on the card.
let appSpaceError = '';

// Sidebar section names come from the same catalog as everything else; the ids stay English.
const PAGE_LABEL = { spaces: 'Spaces', live: 'Live', alerts: 'Alerts', notes: 'Notes', vault: 'Vault', settings: 'Settings', guide: 'Guide' };

const esc = (value) => String(value == null ? '' : value)
  .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
  .replace(/"/g, '&quot;').replace(/'/g, '&#39;');

/**
 * Monitoring states in words a user can act on. The raw status is an implementation word ("observing-auth-
 * unknown"), and the two states that mean an account has gone quiet have to read as a request, not as code.
 * Anything unknown keeps its raw value so a new state is never hidden.
 */
const MONITORING_WORD = {
  'not-loaded': 'Not watched yet · press Open',
  loading: 'Loading…',
  'observing-auth-unknown': 'Watching · sign-in state not verified',
  'reauthentication-required': 'Sign-in required · press Open',
  'temporarily-unavailable': 'Connection lost · retrying',
  'monitoring-stopped': 'Monitoring stopped · press Open to resume',
};
const monitoringWord = (space) => (MONITORING_WORD[space.monitoring] ? t(MONITORING_WORD[space.monitoring]) : space.monitoring);

const ago = (at) => {
  const seconds = Math.max(0, Math.round((Date.now() - at) / 1000));
  if (seconds < 60) return t('{n}s ago', { n: seconds });
  if (seconds < 3600) return t('{n}m ago', { n: Math.round(seconds / 60) });
  if (seconds < 86400) return t('{n}h ago', { n: Math.round(seconds / 3600) });
  return t('{n}d ago', { n: Math.round(seconds / 86400) });
};

async function refresh() {
  state = await window.bop.snapshot();
  render();
}

function applyTheme() {
  if (!state) return;
  const prefersDark = window.matchMedia('(prefers-color-scheme: dark)').matches;
  const resolved = state.theme === 'system' ? (prefersDark ? 'dark' : 'light') : state.theme;
  document.documentElement.dataset.theme = resolved;
}

function render() {
  if (!state) return;
  if (window.bopI18n) window.bopI18n.setLanguage(state.language || 'system', navigator.language);
  applyTheme();
  document.body.classList.toggle('space-open', state.enabled.some((space) => space.open));
  el('close-space').hidden = !state.enabled.some((space) => space.open);
  const unread = state.alerts.filter((alert) => !alert.acknowledged).length;
  el('brand-sub').textContent = unread ? t('{n} new', { n: unread }) : t('{n} spaces', { n: state.enabled.length });
  el('new-space').disabled = false;
  renderNav();
  renderSpaceList();
  renderPage();
  paintAccents(document);
}

/**
 * Accent colours are data, not styles: the page CSP is `style-src 'self'` (no inline `style` attribute),
 * so a dot carries its colour in `data-accent` and is painted through CSSOM once it is in the DOM.
 */
function paintAccents(root = document) {
  for (const node of root.querySelectorAll('[data-accent]')) node.style.background = node.dataset.accent;
}

function renderNav() {
  const unread = state.alerts.filter((alert) => !alert.acknowledged).length;
  for (const button of el('nav').querySelectorAll('button')) {
    button.setAttribute('aria-current', String(button.dataset.page === page));
    button.textContent = button.dataset.page === 'alerts' && unread
      ? t('Alerts · {n}', { n: unread })
      : t(PAGE_LABEL[button.dataset.page] || button.dataset.page);
  }
}

function renderSpaceList() {
  const target = el('space-list');
  const groups = [
    ['social', 'Social accounts'],
    ['mail', 'Mail accounts'],
    ['ai', 'AI accounts'],
    ['tasks', 'Work & task panels'],
  ];
  let html = '';
  for (const [kind, title] of groups) {
    const list = state.enabled.filter((space) => space.kind === kind);
    if (!list.length) continue;
    html += `<div class="group-title">${t(title)} · ${list.length}</div>`;
    for (const space of list) {
      const needsAddress = space.openable === false;
    html += `
        <button class="space-row" data-open="${esc(space.id)}" aria-current="${space.open}">
          <span class="space-dot" data-accent="${esc(space.accent)}"></span>
          <span class="space-meta">
            <span class="space-label">${esc(space.label)}</span>
            <span class="space-app">${esc(space.appId)} · ${esc(space.id)}${needsAddress ? t(' · needs an address') : ''}${space.browserNote ? t(' · refused by the page') : ''}${space.watch && space.watch.enabled ? t(' · watching') : ''}</span>
          </span>
          ${needsAddress ? `<span class="badge" title="${t('Open asks for the address first')}">!</span>` : ''}
          ${space.watch && space.watch.enabled ? `<span class="watch-dot" title="${t('Watched')}">◉</span>` : ''}
          ${space.pending ? `<span class="badge">${space.pending}</span>` : ''}
        </button>`;
    }
  }
  target.innerHTML = html || `<div class="group-title">${t('No spaces yet')}</div>`;
  paintAccents(target);
}

function card(space) {
  const pending = space.pending ? `<span class="badge">${space.pending}</span>` : '';
  // The flag is shown on the card because it only ever shows up in the bubble's colour; without a
  // label here the user has no way to tell which space is turning it red.
  const vip = space.vip
    ? `<span class="row-status vip" title="${t('VIP: a waiting card in this space turns the bubble\'s badge red with white digits')}">★ VIP</span>`
    : '';
  const broken = space.openable === false
    ? `<span class="row-status bad" title="${esc(space.openError || '')}">${t('needs an address')}</span>`
    : '';
  const layout = space.phoneLayout === false
    ? `<span class="row-status" title="${t('This space loads the desktop website')}">▭ ${t('desktop site')}</span>`
    : `<span class="row-status" title="${t('This space loads the mobile website, which fits this window')}">▯ ${t('mobile site')}</span>`;
  const filter = space.watch && space.watch.require ? t(' · needs “{word}”', { word: esc(space.watch.require) }) : '';
  const watching = space.watch && space.watch.enabled
    ? `<span class="row-status ok" title="${t('Watched every {n} min', { n: space.watch.minutes })}${space.watch.require ? t('; only alerts when the page says “{word}”', { word: esc(space.watch.require) }) : ''}">◉ ${t('watching')}${filter}</span>` : '';
  const checked = space.watch && space.watch.lastCheckAt ? t('checked {ago}', { ago: ago(space.watch.lastCheckAt) }) : t('never checked');
  // The two starter spaces are permanent on both builds, so only extra spaces (task, social or AI)
  // offer deletion. Deleting is different from hiding: the caller erases the session too.
  const deletable = space.id !== 'A' && space.id !== 'B';
  return `
    <div class="card" data-card="${esc(space.id)}">
      <div class="card-head">
        <span class="space-dot card-dot" data-accent="${esc(space.accent)}"></span>
        <div class="grow-min">
          <h3>${esc(space.label)} ${pending} ${vip} ${broken}</h3>
          <p>${esc(space.hosts[0] || t('no address set'))} · ${t('slot')} ${esc(space.id)}</p>
        </div>
      </div>
      <p class="space-app">${esc(monitoringWord(space))}${space.unread == null ? '' : t(' · {n} title unread', { n: space.unread })}</p>
      ${space.sleeping ? `<p class="space-app">${t('Asleep: its sign-in and cookies are kept, the page itself was released to keep memory flat. Open wakes it.')}</p>` : ''}
      <p class="space-app">${space.loaded ? t('Tab-title events + website alerts; authentication and live delivery are not validated.') : t('Open once to resume monitoring with saved session cookies.')}</p>
      ${space.browserNote ? `<p class="space-app warn">${esc(space.browserNote)}</p>` : ''}
      ${space.notificationStatus ? `<p class="space-app">${esc(space.notificationStatus)}</p>` : ''}
      <p class="card-meta">${layout} ${watching} ${space.watch && space.watch.enabled ? `<span class="space-app">· ${esc(checked)}</span>` : ''}</p>
      <div class="card-actions">
        <button class="primary" data-open="${esc(space.id)}">${t('Open')}</button>
        <button class="ghost" data-watch="${esc(space.id)}">${t('Watch')}</button>
        <button class="ghost" data-edit="${esc(space.id)}">${t('Edit')}</button>
        ${space.loaded ? `<button class="ghost" data-stop="${esc(space.id)}">${t('Stop monitoring')}</button>` : ''}
        ${deletable ? `<button class="ghost" data-delete="${esc(space.id)}" title="${t('Delete this space and its saved login')}">${t('Delete')}</button>` : ''}
      </div>
    </div>`;
}

function renderPage() {
  if (page === 'spaces') return renderSpaces();
  if (page === 'live') return renderLive();
  if (page === 'alerts') return renderAlerts();
  if (page === 'notes') return renderNotes();
  if (page === 'vault') {
    // The vault's rows live outside the shared snapshot on purpose (no password ever rides along),
    // so they are fetched once and redrawn after every action.
    if (vaultEntries === null) void refreshVault();
    return renderVault();
  }
  if (page === 'settings') return renderSettings();
  // Every other page leaves the live panes behind: they belong to the Live page's rectangles only.
  liveLayoutOff();
  return renderGuide();
}

/** App lists ([bopSpaceGroups]) the user unfolded on this page. Module state: the dashboard re-renders on every change. */
const expandedLists = new Set();

/**
 * The kind sections' card grids, with one fold per app ([bopSpaceGroups], shared with the bubble menu
 * and the phone): an app with two or more spaces shows as one named list row until the user unfolds
 * it. A list sits where its first space sat; everything else keeps its place.
 */
function spaceBlocks(list) {
  const labelOf = (appId) => {
    const app = (state.apps || []).find((value) => value.id === appId);
    return app ? app.label : appId;
  };
  const plan = window.bopSpaceGroups
    ? window.bopSpaceGroups.plan(list, labelOf)
    : list.map((space) => ({ type: 'single', appId: space.appId, space }));
  const blocks = [];
  const singles = [];
  const flush = () => {
    if (singles.length) blocks.push(`<div class="grid">${singles.splice(0).map(card).join('')}</div>`);
  };
  for (const entry of plan) {
    if (entry.type === 'single') { singles.push(entry.space); continue; }
    flush();
    const open = expandedLists.has(entry.appId);
    const waiting = entry.members.reduce((total, space) => total + (space.pending || 0), 0);
    blocks.push(`
      <div class="app-list">
        <button class="app-list-title" data-list-toggle="${esc(entry.appId)}" aria-expanded="${open}">
          <span class="chevron">${open ? '▾' : '▸'}</span>
          <span class="app-list-name">${esc(entry.label)}</span>
          <span class="app-list-count">${t('{n} spaces', { n: entry.members.length })}${waiting ? ` · ${t('{n} waiting', { n: waiting })}` : ''}</span>
        </button>
        ${open ? `<div class="grid">${entry.members.map(card).join('')}</div>` : ''}
      </div>`);
  }
  flush();
  return blocks.join('');
}

function renderSpaces() {
  const social = state.enabled.filter((space) => space.kind === 'social');
  const mail = state.enabled.filter((space) => space.kind === 'mail');
  const ai = state.enabled.filter((space) => space.kind === 'ai');
  const tasks = state.enabled.filter((space) => space.kind === 'tasks');
  const watched = state.enabled.filter((space) => space.watch && space.watch.enabled).length;
  el('main').innerHTML = `
    <section class="hero">
      <div class="eyebrow">${t('YOUR LITTLE INTERNET')}</div>
      <h1>${t('All your people.')}<br />${t('One happy place.')}</h1>
      <div class="hero-row">
        <span class="count">${t('{n} spaces · {social} social · {mail} mail · {ai} AI · {tasks} task · {watched} watched', { n: state.enabled.length, social: social.length, mail: mail.length, ai: ai.length, tasks: tasks.length, watched })}</span>
        <button class="pill" id="hero-add">${t('＋ Add')}</button>
      </div>
    </section>
    ${social.length ? `<div class="section-title"><h2>${t('Social')}</h2><span>${social.length}</span></div>${spaceBlocks(social)}` : ''}
    ${mail.length ? `<div class="section-title"><h2>${t('Mail')}</h2><span>${mail.length}</span></div>${spaceBlocks(mail)}` : ''}
    ${ai.length ? `<div class="section-title"><h2>${t('AI accounts')}</h2><span>${ai.length}</span></div>${spaceBlocks(ai)}` : ''}
    ${tasks.length ? `<div class="section-title"><h2>${t('Tasks &amp; earnings')}</h2><span>${tasks.length}</span></div>${spaceBlocks(tasks)}` : ''}
    ${state.enabled.length ? '' : `<div class="empty empty-spaced">${t('No spaces yet. Add one — a message account, an AI account or a task panel.')}</div>`}
    <div class="note">
      ${t('<b>Desktop-only:</b> a watched space is re-read every {n} minutes (its own interval when set) and cards you when the page changes. This is the part the Android build cannot do, because a closed WebView gets no push. Watching compares the page title and body text (or your selector); readings and notification previews are not written to disk. Settings and opened-space ids are saved.', { n: state.enabled.find((s) => s.watch && s.watch.enabled)?.watch?.minutes || 10 })}
    </div>`;
  paintAccents(el('main'));
  el('hero-add').addEventListener('click', () => openPicker());
  for (const button of el('main').querySelectorAll('[data-list-toggle]')) {
    button.addEventListener('click', () => {
      const appId = button.dataset.listToggle;
      if (expandedLists.has(appId)) expandedLists.delete(appId); else expandedLists.add(appId);
      renderSpaces();
    });
  }
}

function renderNotes() {
  const sync = state.notesSync;
  el('main').innerHTML = `
    <div class="section-title"><h2>${t('Quick notes')}</h2><span>${t('Text and images · shared over your private Wi‑Fi')}</span></div>
    <div class="card"><p>${t('Open a small chat-like notepad and write a note or attach an image. Android and desktop merge notes while both are online on the same private network.')}</p>
      <div class="card-actions"><button class="primary" id="open-notes">${t('Open quick notes')}</button><button class="${sync.enabled ? 'primary' : 'ghost'}" id="toggle-notes-sync">${sync.enabled ? t('Stop LAN sync') : t('Start LAN sync')}</button></div>
      ${sync.enabled ? `<div class="note">${sync.running ? t('Listening only on your private Wi‑Fi.') : esc(sync.error || t('Starting LAN listener…'))}<br/>${t('Pair code:')} <code>${esc(sync.pairingCode || t('No private Wi‑Fi address found; connect to Wi‑Fi then refresh.'))}</code><br/>${t('<b>Encrypted end-to-end.</b> Keep the code private; turn sync off to revoke it.')}</div>` : `<div class="note">${t('LAN sync is off until you enable it. Notes stay on this computer.')}</div>`}
    </div>
    <div class="section-title"><h2>${t('Recent notes')}</h2><span>${state.notes.length}</span></div>
    ${state.notes.length ? [...state.notes].slice(-20).reverse().map(note => `<div class="alert"><div class="grow-min"><div class="row-title">${t('{sender} · {when}', { sender: esc(note.sender), when: esc(new Date(note.timestamp).toLocaleString()) })}</div>${note.text ? `<div class="body">${esc(note.text)}</div>` : ''}${note.image ? `<div class="body">${t('▧ Image attached')}</div>` : ''}</div></div>`).join('') : `<div class="empty">${t('No notes yet. Open Quick notes to add one.')}</div>`}`;
  el('open-notes').addEventListener('click', () => window.bop.openNotes());
  el('toggle-notes-sync').addEventListener('click', async () => { await window.bop.setNotesSync(!state.notesSync.enabled); await refresh(); });
}

function renderAlerts() {
  const sorted = [...state.alerts].sort((left, right) => right.at - left.at);
  const unread = sorted.filter((alert) => !alert.acknowledged).length;
  el('main').innerHTML = `
    <div class="section-title"><h2>${t('Catch up.')}</h2><span>${t('{unread} unread · {total} total', { unread, total: sorted.length })}</span></div>
    <div class="alert-tools">
      <button class="primary" id="check-now">${t('Check watched pages now')}</button>
      <button class="ghost" id="ack-all" ${unread ? '' : 'disabled'}>${t('Mark all read')}</button>
      <button class="ghost" id="clear-alerts" ${sorted.length ? '' : 'disabled'}>${t('Clear')}</button>
    </div>
    ${sorted.length ? sorted.map(alertCard).join('') : `<div class="empty">${t('Nothing yet. Watched pages and web notifications land here.')}</div>`}`;
  el('check-now').addEventListener('click', async () => { await window.bop.checkNow(); await refresh(); });
  el('ack-all').addEventListener('click', async () => { await window.bop.acknowledgeAll(); await refresh(); });
  el('clear-alerts').addEventListener('click', async () => { await window.bop.clearAlerts(); await refresh(); });
}

function alertCard(alert) {
  const kind = alert.kind === 'watch' ? 'watch' : alert.kind === 'error' ? 'error' : 'web';
  const space = state.enabled.find((value) => value.id === alert.spaceId);
  return `
    <div class="alert kind-${kind} ${alert.acknowledged ? '' : 'unread'}">
      <div class="grow-min">
        <div class="row-title">${esc(alert.title)}</div>
        <div class="body">${esc(alert.body)}</div>
        <div class="card-actions">
          ${space ? `<button class="primary" data-open="${esc(space.id)}">${t('Open {label}', { label: esc(space.label) })}</button>` : ''}
          ${alert.acknowledged ? '' : `<button class="ghost" data-ack="${esc(alert.spaceId)}:${esc(alert.tag)}">${t('Mark read')}</button>`}
        </div>
      </div>
      <div class="when">${esc(ago(alert.at))}</div>
    </div>`;
}

function renderSettings() {
  const v = state.versions;
  const cacheBudgets = Array.isArray(state.cacheBudgets) ? state.cacheBudgets : [64, 128, 256, 512];
  const cacheBudgetMb = cacheBudgets.includes(state.cacheBudgetMb) ? state.cacheBudgetMb : 64;
  el('main').innerHTML = `
    <div class="section-title"><h2>${t('Settings')}</h2><span>${t('Small tweaks')}</span></div>

    <div class="card">
      <h3>${t('Appearance')}</h3>
      <p>${t('Matches the Android palette.')}</p>
      <div class="card-actions">
        ${['system', 'light', 'dark'].map((choice) => `<button class="${state.theme === choice ? 'primary' : 'ghost'}" data-theme="${choice}">${t(choice[0].toUpperCase() + choice.slice(1))}</button>`).join('')}
      </div>
      <div class="field"><label>${t('Language')}</label>
        <div class="card-actions">
          ${[['system', 'System'], ['en', 'English'], ['vi', 'Tiếng Việt']].map(([value, label]) => `<button class="${(state.language || 'system') === value ? 'primary' : 'ghost'}" data-language="${value}">${label}</button>`).join('')}
        </div>
      </div>
    </div>

    <div class="card card-gap">
      <h3>${t('Floating bubble')}</h3>
      <p>${t('One round bubble that stays exactly where you drop it, with its own centred space menu.')}</p>
      <div class="card-actions">
        <button class="${state.bubble ? 'ghost' : 'primary'}" id="toggle-bubble">${state.bubble ? t('Stop bubble') : t('Start bubble')}</button>
      </div>
      ${state.bubble ? `
      <div class="field"><label>${t('Size')}</label>
        <div class="card-actions">
          ${state.bubbleSizes.map((size) => `<button class="${state.bubblePrefs.size === size ? 'primary' : 'ghost'}" data-bubble-size="${size}">${size}px</button>`).join('')}
        </div>
      </div>
      <div class="field"><label for="bubble-opacity">${t('Transparency · {n}% see-through', { n: 100 - state.bubblePrefs.opacity })}</label>
        <input id="bubble-opacity" type="range" min="${45}" max="100" value="${state.bubblePrefs.opacity}" />
      </div>
      <div class="field"><label for="bubble-double">${t('Double-click the bubble')}</label>
        <select id="bubble-double">
          ${[['menu', 'Open the space menu'], ['last-space', 'Open the last space I used'], ['dashboard', 'Open the dashboard']]
            .map(([value, text]) => `<option value="${value}" ${state.bubblePrefs.doubleClick === value ? 'selected' : ''}>${t(text)}</option>`).join('')}
        </select>
      </div>
      <div class="field"><label>${t('Bubble picture')}</label>
        <div class="bubble-face">
          <span class="face-preview">${state.bubbleAvatar
            ? `<img src="${esc(state.bubbleAvatar)}" alt="${t('The picture the bubble wears')}" />`
            : `<span class="face-drawn" aria-hidden="true">☺</span>`}</span>
          <span class="face-actions">
            <button class="ghost" id="bubble-picture">${t('Choose a picture…')}</button>
            ${state.bubbleAvatar ? `<button class="ghost" id="bubble-picture-clear">${t('Use the drawn face')}</button>` : ''}
          </span>
        </div>
        ${avatarError ? `<div class="note warn">${esc(avatarError)}</div>` : ''}
        <div class="note">${t("Cropped to a square and kept inside Bop's own settings file, so moving the original cannot break it. PNG, JPEG, WebP, BMP, GIF and SVG work.")}</div>
      </div>
      <div class="field"><label for="bubble-fullscreen"><input type="checkbox" id="bubble-fullscreen" ${state.bubblePrefs.overFullscreen ? 'checked' : ''} /> ${t('Show the bubble over full-screen apps')}</label></div>
      <div class="note">${t('Press the bubble anywhere and drag: it follows the pointer and stays exactly where you let go — any spot on the screen, including the middle of it, and only the screen edge moves it back. A press that does not travel is a click, so the space menu is as easy to open as before: one click opens it, a double-click does what the setting above says, and a right-click opens a quick menu.')}</div>` : ''}
    </div>

    <div class="card card-gap">
      <h3>${t('Startup, tray &amp; background pages')}</h3>
      <p>${t('Bop is a monitor: it should already be listening before the first message arrives, and it should live in the tray instead of in your way.')}</p>
      <div class="card-actions">
        <button class="${state.startAtLogin ? 'primary' : 'ghost'}" id="toggle-autostart" ${state.autoStart.supported ? '' : 'disabled'}>${state.startAtLogin ? t('Starts with the computer') : t('Does not start with the computer')}</button>
        <button class="${state.keepPagesAlive ? 'primary' : 'ghost'}" id="toggle-keepalive">${state.keepPagesAlive ? t('Pages run at full speed') : t('Pages are throttled')}</button>
        <button class="${state.globalHotkey ? 'primary' : 'ghost'}" id="toggle-hotkey">${state.globalHotkey ? t('Quick hotkey is on') : t('Quick hotkey is off')}</button>
      </div>
      <div class="note">${state.globalHotkey ? 'Ctrl+Alt+B (⌘+Alt+B)' : t('The hotkey')} ${t('shows or hides Bop from anywhere in Windows, macOS or Linux')}${state.globalHotkey && state.globalHotkeyRegistered === false ? t(' — ⚠ another application already owns that key, so it is not registered') : ''}. ${t('Press Ctrl+K (⌘+K) inside Bop to jump straight to any space by name.')}</div>
      <div class="field"><label for="live-limit">${t('Pages kept running at once')}</label>
        <div class="card-actions">
          ${state.liveLimits.map((limit) => `<button class="${state.liveLimit === limit ? 'primary' : 'ghost'}" data-live-limit="${limit}">${limit === 0 ? t('All of them') : (limit === 1 ? t('{n} page', { n: limit }) : t('{n} pages', { n: limit }))}</button>`).join('')}
        </div>
      </div>
      <div class="field"><label>${t('Disposable browser-cache budget')}</label>
        <div class="card-actions">
          ${cacheBudgets.map((limit) => `<button class="${cacheBudgetMb === limit ? 'primary' : 'ghost'}" data-cache-budget="${limit}">${limit} MB</button>`).join('')}
        </div>
        <div class="card-actions">
          <button class="ghost" id="purge-caches">${t('Clear caches now')}</button>
        </div>
      </div>
      <dl class="kv">
        <dt>${t('Start-up entry')}</dt><dd>${state.autoStart.registered ? t('registered with Windows') : (state.autoStart.supported ? t('not registered') : t('installed build only'))}${state.autoStart.portable ? t(' · portable copy') : ''}</dd>
        <dt>${t('Tray')}</dt><dd>${state.tray ? t('running — left-click shows or hides this window') : t('not available on this system')}</dd>
        <dt>${t('Dashboard')}</dt><dd>${state.dashboardVisible ? t('visible') : t('hidden; every space keeps listening')}</dd>
        <dt>${t('Live pages')}</dt><dd>${state.liveLimit === 0 ? t('every opened space ({n} asleep)', { n: state.sleeping.length }) : t('{n} at a time · {list}', { n: state.liveLimit, list: state.sleeping.length ? t('{list} asleep', { list: esc(state.sleeping.join(', ')) }) : t('nothing asleep') })}</dd>
        <dt>${t('Browser cache')}</dt><dd>${state.cacheUsageMb || 0} MB / ${cacheBudgetMb} MB${state.cacheBudgetOver ? t(' · cleanup could not meet the budget') : ''}</dd>
        <dt>${t('Engine caches')}</dt><dd>${state.engineCaches && state.engineCaches.runs
          ? (state.engineCaches.runs === 1 ? t('{mb} MB reclaimed in {runs} sweep', { mb: Math.max(0, Math.round((state.engineCaches.freedBytes || 0) / 1048576)), runs: state.engineCaches.runs }) : t('{mb} MB reclaimed in {runs} sweeps', { mb: Math.max(0, Math.round((state.engineCaches.freedBytes || 0) / 1048576)), runs: state.engineCaches.runs })) + (state.engineCaches.error ? ` · ${esc(state.engineCaches.error)}` : '')
          : t('first sweep runs shortly after start-up')}</dd>
        <dt>${t('Nothing kept')}</dt><dd>${state.purge ? t('{mb} MB cleared just now', { mb: Math.max(0, Math.round((state.purge.freedBytes || 0) / 1048576)) }) : t('every cache is thrown away when Bop closes')}</dd>
      </dl>
      ${state.autoStart.error ? `<div class="note warn">${esc(state.autoStart.error)}</div>` : ''}
      <div class="note">${t('Left-click the tray icon to bring the hub forward, or to put it away when it is already in front; right-click it for the bubble, the spaces, the start-up switch and Quit. Closing this window hides it and keeps every space listening — Quit is the only thing that stops them. A sign-in launch starts with the tray and the bubble only, so nothing opens over what you are doing.')}</div>
      <div class="note">${t('A page that is open but not looked at is the only part of Bop whose cost grows with use, so the pages above the limit go to sleep: the pane is closed, the space\'s own cookies, logins and watch readings stay on disk, and a watched space does not count against the limit at all — it is never put to sleep, because a sleeping page cannot be read. Opening a sleeping space — here, from the tray or from the bubble — wakes it, and the next launch starts with the pages you had open, first the hub and then one page at a time.')}</div>
      <div class="note">${t('Full speed keeps each page\'s own timers and connections running while it sits in a background pane, which is what lets a chat page notice a message at all. A page that then believes it is on screen may show its own badge instead of a notification, so the tab title stays the primary source Bop reads. Switching it off restores the system default for a background tab: timers clamped to about one per second while the page is not being looked at.')}</div>
      <div class="note">${t("Bop keeps no cache after it closes. On the way out it empties every disposable cache — the Chromium HTTP cache and the sites' own offline (service-worker) caches through the engine's own APIs, and the engine's files on disk: the compiled bytecode of the pages' scripts, GPU and shader caches — for this app space and the others beside it. While Bop runs, those same caches are working memory and stay capped: the budget chosen above per space, 64 MB per engine directory, and anything untouched for 14 days goes. Cookies, sign-ins, local storage and website data are preserved in every one of these steps. The one cost is stated plainly: the first time a page opens in a new session it compiles its scripts again, and a cleared site page may fetch its bytes again. Portable launch files are separately kept to one fixed unpack folder; abandoned old copies are swept.")}</div>
    </div>

    <div class="card card-gap">
      <h3>${t('Updates')}</h3>
      <p>Bop ${esc(state.versions.app)} · ${updateLine()}</p>
      <div class="card-actions">
        <button class="ghost" id="check-updates">${t('Check for updates')}</button>
        ${state.update && state.update.url ? `<button class="primary" id="open-update">${t('Open download page')}</button>` : ''}
      </div>
      <div class="note">${t('Bop checks the project\'s own release page and opens it in your browser. It never downloads or replaces a binary by itself — the builds are not code-signed yet, and an updater is how unsigned software usually gets replaced by something else.')}</div>
    </div>

    <div class="card card-gap">
      <h3>${t('Message sound')}</h3>
      <p>${t('Bop requests the operating system\'s short notification sound for each new detected signal. OS permissions, Focus Assist and mute still apply; a portable installation may have no working OS toast/sound.')}</p>
      <button class="${state.messageSound ? 'primary' : 'ghost'}" id="toggle-message-sound">${state.messageSound ? t('On') : t('Muted')}</button>
    </div>

    <div class="card card-gap">
      <h3>${t('Linked notes')}</h3>
      <p>${t('A private, end-to-end encrypted connection lets your Android and desktop notes meet on the same Wi‑Fi. Images are supported. No cloud account or relay.')}</p>
      <div class="card-actions"><button class="primary" id="settings-notes-open">${t('Open quick notes')}</button><button class="${state.notesSync.enabled ? 'primary' : 'ghost'}" id="settings-notes-toggle">${state.notesSync.enabled ? t('Stop LAN sync') : t('Start LAN sync')}</button></div>
      ${state.notesSync.enabled ? `<div class="note">${state.notesSync.running ? t('Listening') : esc(state.notesSync.error || t('Starting'))} · ${esc(state.notesSync.addresses[0] || t('No private IPv4 address found'))}:${state.notesSync.port}<br/>${t('Pairing token:')} <code>${esc(state.notesSync.token)}</code><br/>${t('LAN only · encrypted. Keep the token private.')}</div>` : ''}
    </div>

    <div class="card card-gap">
      <h3>${t('Watching')}</h3>
      <p>${t('Re-read watched pages while Bop is running.')}</p>
      <div class="card-actions">
        <button class="${state.watchWhileRunning ? 'primary' : 'ghost'}" id="toggle-watch">${state.watchWhileRunning ? t('On') : t('Off')}</button>
        <button class="ghost" id="check-now-2">${t('Check now')}</button>
      </div>
      <div class="note">${t('Pages are read, never reloaded, so a chat you are in the middle of is left alone. A read that fails (offline, logged out) is never reported as a change. Consecutive failures stretch the interval so a broken page is not hammered.')}</div>
    </div>

    <div class="card card-gap">
      <h3>${t('Sessions')}</h3>
      <p>${t('Each space is a separate Chromium session — separate cookies, storage and cache.')}</p>
      <div class="card-actions">
        ${state.enabled.map((space) => `<button class="ghost" data-clear="${esc(space.id)}">${t('Clear {label}', { label: esc(space.label) })}</button>`).join('')}
      </div>
      <div class="note">${t('Clearing removes cookies and site storage for that space only. Other spaces stay signed in.')}</div>
    </div>

    <div class="card card-gap">
      <h3>${t('App spaces · parallel copies of Bop')}</h3>
      <p>${t('Every app space is a whole Bop of its own — its own spaces, saved logins, notes and settings — and two of them can run side by side, the way a parallel-space tool runs a second copy of an app next to the first. Opening Bop always lands straight inside the last app space you used.')}</p>
      <dl class="kv">
        <dt>${t('This window')}</dt><dd>${esc(state.appSpaces.currentName)}${state.appSpaces.currentId === state.appSpaces.mainId ? t(' · the original profile, with everything it already had') : ''}</dd>
      </dl>
      ${state.appSpaces.requestedMissing ? `<div class="note warn">${t('The shortcut that opened Bop names an app space that no longer exists, so the last one used was opened instead.')}</div>` : ''}
      <div class="field"><label>${t('Your app spaces')}</label>
        ${state.appSpaces.spaces.map((space) => `
          <div class="card-actions">
            <b>${esc(space.name)}</b>${space.current ? ` <span class="row-status ok">${t('this window')}</span>` : ''}
            ${space.current ? '' : `<button class="ghost" data-space-switch="${esc(space.id)}">${t('Switch')}</button>
            <button class="ghost" data-space-open="${esc(space.id)}">${t('Open beside')}</button>`}
            <button class="ghost" data-space-rename="${esc(space.id)}">${t('Rename')}</button>
            ${space.id === state.appSpaces.mainId ? '' : `<button class="ghost" data-space-delete="${esc(space.id)}" ${space.current ? 'disabled' : ''}>${t('Delete')}</button>`}
          </div>`).join('')}
      </div>
      <div class="field"><label for="space-new">${t('Another app space')}</label>
        <input id="space-new" placeholder="${t('Work, Study, Side project…')}" maxlength="${state.appSpaces.nameMax || 40}" />
      </div>
      <div class="card-actions"><button class="primary" id="space-create">${t('＋ New app space')}</button></div>
      ${appSpaceError ? `<div class="note warn">${esc(appSpaceError)}</div>` : ''}
      <div class="note">${t('Switch closes this copy and reopens Bop inside the chosen app space; Open beside starts a second, independent Bop next to this one — its own tray icon, its own bubble, its own windows. Nothing crosses between app spaces: no cookie, no login, no note, no watch. Deleting an app space erases its whole profile and nothing else, and the Main app space is permanent because it is the profile this install has always had.')}</div>
    </div>

    <div class="card card-gap">
      <h3>${t('Diagnostics')}</h3>
      <dl class="kv">
        <dt>${t('Bop')}</dt><dd>${esc(v.app)}</dd>
        <dt>${t('Electron / Chromium')}</dt><dd>${esc(v.electron)} / ${esc(v.chrome)}</dd>
        <dt>${t('Platform')}</dt><dd>${esc(v.platform)} · ${t('kernel')} ${esc(v.os)}</dd>
        <dt>${t('Session prefix')}</dt><dd>${esc(v.partitionPrefix)}&lt;space&gt;</dd>
        <dt>${t('Settings file')}</dt><dd>${state.encryption ? t('encrypted with the OS key store') : t('NOT encrypted — this system offered no key')}</dd>
        <dt>${t('Spaces on disk')}</dt><dd>${state.spaces.length}</dd>
      </dl>
      ${state.diskError ? `<div class="note warn">${esc(state.diskError)}</div>` : ''}
    </div>`;    el('settings-notes-open').addEventListener('click', () => window.bop.openNotes());
  el('settings-notes-toggle').addEventListener('click', async () => { await window.bop.setNotesSync(!state.notesSync.enabled); await refresh(); });
  el('space-create').addEventListener('click', async () => {
    try {
      const name = el('space-new').value;
      const result = await window.bop.appSpaceCreate(name);
      appSpaceError = result && result.error ? result.error : '';
    } catch (failure) {
      appSpaceError = failure && failure.message ? failure.message : 'The app space could not be created.';
    }
    await refresh();
  });
  for (const button of el('main').querySelectorAll('[data-space-switch]')) {
    button.addEventListener('click', async () => {
      appSpaceError = '';
      try { await window.bop.appSpaceSwitch(button.dataset.spaceSwitch); }
      catch (failure) { appSpaceError = failure && failure.message ? failure.message : 'The app space could not be switched.'; await refresh(); }
    });
  }
  for (const button of el('main').querySelectorAll('[data-space-open]')) {
    button.addEventListener('click', async () => {
      try {
        const result = await window.bop.appSpaceOpen(button.dataset.spaceOpen);
        appSpaceError = result && result.error ? result.error : '';
      } catch (failure) {
        appSpaceError = failure && failure.message ? failure.message : 'The app space could not be opened.';
      }
      await refresh();
    });
  }
  for (const button of el('main').querySelectorAll('[data-space-rename]')) {
    button.addEventListener('click', () => renameAppSpace(button.dataset.spaceRename));
  }
  for (const button of el('main').querySelectorAll('[data-space-delete]')) {
    button.addEventListener('click', () => confirmAppSpaceDelete(button.dataset.spaceDelete));
  }
  for (const button of el('main').querySelectorAll('[data-language]')) {
    button.addEventListener('click', async () => { await window.bop.setPreference('language', button.dataset.language); await refresh(); });
  }
  for (const button of el('main').querySelectorAll('[data-theme]')) {
    button.addEventListener('click', async () => { await window.bop.setPreference('theme', button.dataset.theme); await refresh(); });
  }
  el('toggle-bubble').addEventListener('click', async () => { await window.bop.setPreference('bubble', !state.bubble); await refresh(); });
  for (const button of el('main').querySelectorAll('[data-bubble-size]')) {
    button.addEventListener('click', async () => { await window.bop.setBubble({ size: Number(button.dataset.bubbleSize) }); await refresh(); });
  }
  if (el('bubble-opacity')) {
    el('bubble-opacity').addEventListener('change', async () => { await window.bop.setBubble({ opacity: Number(el('bubble-opacity').value) }); await refresh(); });
    el('bubble-double').addEventListener('change', async () => { await window.bop.setBubble({ doubleClick: el('bubble-double').value }); await refresh(); });
    el('bubble-fullscreen').addEventListener('change', async () => { await window.bop.setBubble({ overFullscreen: el('bubble-fullscreen').checked }); await refresh(); });
    el('bubble-picture').addEventListener('click', async () => {
      const result = await window.bop.chooseBubbleAvatar();
      avatarError = result && result.error ? result.error : '';
      await refresh();
    });
    if (el('bubble-picture-clear')) {
      el('bubble-picture-clear').addEventListener('click', async () => { await window.bop.clearBubbleAvatar(); avatarError = ''; await refresh(); });
    }
  }
  el('toggle-autostart').addEventListener('click', async () => { await window.bop.setPreference('startAtLogin', !state.startAtLogin); await refresh(); });
  el('toggle-keepalive').addEventListener('click', async () => { await window.bop.setPreference('keepPagesAlive', !state.keepPagesAlive); await refresh(); });
  const hotkeyToggle = el('toggle-hotkey');
  if (hotkeyToggle) hotkeyToggle.addEventListener('click', async () => { await window.bop.setPreference('globalHotkey', !state.globalHotkey); await refresh(); });
  if (el('check-updates')) el('check-updates').addEventListener('click', async () => { await window.bop.checkUpdates(); await refresh(); });
  if (el('open-update')) el('open-update').addEventListener('click', async () => { await window.bop.openUpdate(); });
  for (const button of el('main').querySelectorAll('[data-live-limit]')) {
    button.addEventListener('click', async () => { await window.bop.setPreference('liveLimit', Number(button.dataset.liveLimit)); await refresh(); });
  }
  for (const button of el('main').querySelectorAll('[data-cache-budget]')) {
    button.addEventListener('click', async () => { await window.bop.setPreference('cacheBudgetMb', Number(button.dataset.cacheBudget)); await refresh(); });
  }
  const purgeButton = el('main').querySelector('#purge-caches');
  if (purgeButton) purgeButton.addEventListener('click', async () => { await window.bop.purgeCaches(); await refresh(); });
  el('toggle-message-sound').addEventListener('click', async () => { await window.bop.setPreference('messageSound', !state.messageSound); await refresh(); });
  el('toggle-watch').addEventListener('click', async () => { await window.bop.setPreference('watchWhileRunning', !state.watchWhileRunning); await refresh(); });
  el('check-now-2').addEventListener('click', async () => { await window.bop.checkNow(); await refresh(); });
  for (const button of el('main').querySelectorAll('[data-clear]')) {
    button.addEventListener('click', async () => { await window.bop.clearSpace(button.dataset.clear); await refresh(); });
  }
}

const GUIDE = [
  ['01 / Three kinds of space', 'A social space is a messaging account. An AI space is one login to ChatGPT, Claude or Gemini. A task space is a work or earning panel. They behave the same way — separate cookies, separate logins — but a task space is usually worth watching, because a study that opens while you are away can be gone in minutes.'],
  ['02 / Why watching works here', 'On the desktop a page keeps a live connection and its own notifications work, so Bop can also read a page again after you have walked away. The Android build cannot do this: a closed WebView receives no push, which is why it only reacts to notifications the phone already received.'],
  ['03 / What a watch card means', 'The first reading of a page never creates a card — otherwise every newly watched page would fire one. After that, a card appears only when the page text actually changes. Whitespace-only differences are ignored, and a failed read (offline, signed out) is never reported as a change. Only the first 20 000 characters of the watched text are compared, so a change further down a long page is invisible to Bop.'],
  ['04 / Point the watch at the right part', 'By default the whole page body is compared, which works but is noisy on a busy page. Put a CSS selector in the watch settings — for example #jobs, .studies, main — and only that part is compared. If the selector matches nothing, Bop quietly falls back to the whole body.'],
  ['05 / Filter the noise with a phrase', 'A selector decides *where* Bop looks; a phrase decides *whether* a change is worth a card. Set “only card me when the page contains” to available and a board that reshuffles its own widgets stays silent until a study actually opens. Set “stay quiet when the page contains” to mute something that churns on its own. Both are plain, case-insensitive text, and both are optional. Both match against the page title and the watched text together — the selector’s matches, or the whole page when the selector is empty or matches nothing — and only the first 20 000 characters of it. So on a whole-page watch, one ignored word in a footer keeps the entire watch quiet; put a selector on the watch if you want the phrase to decide only about the part you care about.'],
  ['06 / Notifications from each account', 'Open each space once. Bop listens to native tab-title updates independently of website notifications, and mirrors successful window.Notification events as a supplementary source. Only unread increases after the initial baseline alert; identical readings do not repeat. Titles expose an aggregate count or dot, not message IDs: unchanged counts, capped badges, already-read messages and per-conversation details cannot be reconstructed. Closing the interface keeps loaded sessions in the tray; Quit exits. Stop monitoring releases that space and keeps its cookies. OS notifications and sound obey OS permissions and Bop mute; portable Windows builds may lack working OS sound.'],
  ['07 / The tray, the bubble and starting with the computer', 'Bop asks Windows to launch it at sign-in, so it is already listening when the first message arrives; Settings and the tray menu both switch that off, and a start-up launch opens only the tray icon and the bubble — nothing appears over your work. The tray is the way back in: left-click brings the hub forward or puts it away again, right-click offers the spaces, the bubble, the start-up switch and Quit. The bubble is on by default, wears a drawn smile until you give it a picture of your own in Settings, and moves with a press anywhere on it — it follows the pointer and stays exactly where you let go, with the screen edge as the only limit. A press that does not travel is a click, so one click opens the space menu, a double-click does whatever the setting says and a right-click opens a quick menu. Exactly one Bop runs per profile, so clicking the app again while it is already running simply shows the hub it already has.'],
  ['08 / Fitting the screen', 'Bop gives every space a narrow pane on purpose, and a desktop website is designed for a wider one — which is where a page ends up with its own dialog half off the edge, close button included, and no way to dismiss it. So a *task panel* asks for the mobile website by default: the same dashboard, laid out for an arbitrary width — except UserTesting, whose mobile site only asks you to download its phone app, so it starts on the desktop site. A *messaging* space does the opposite, because the mobile site of these services is not their messages page: measured with the phone layout, tiktok.com/messages becomes the For You feed, web.whatsapp.com answers with a landing page, and so do Snapchat and Skype. Those pages cannot raise a message alert, so a social space loads the desktop site. Edit switches either way by hand, and switching reloads the page because the site picks its layout while serving it.'],
  ['09 / Staying on the right site', 'A space only stays on the hosts listed in its card. A link that leaves them is handed to your normal browser instead of being opened inside the space, and a card tells you when that happened. Plain http is refused except on localhost.'],
  ['10 / What is stored', 'Space ids, labels, app choices, opened-space ids and watch settings, encrypted with the operating system’s own key store when one is available — Settings says so if it is not. Cookies and logged-in sessions live in Chromium’s profile for each space. Alerts are kept in memory only and are gone when Bop closes.'],
  ['11 / Linked notes', 'Desktop and Android can share quick notes and images over the same private Wi‑Fi. Turn LAN sync on in Desktop Settings, keep both apps open on that network, and pair Android with the shown private address and token. Sync is end-to-end encrypted with a one-time random token, with no Internet relay or cloud storage. Anyone on your private network who gets the token can read the notes, so keep it private and stop sync to revoke it.'],
  ['12 / Moving between sections and external bubbles', 'Spaces, Alerts, Notes, Settings and Guide in the sidebar always switch, including while a space is open: the space steps aside and keeps running in the background pane, session and monitoring intact, so leaving it never needs the ✕. The Bop bubble opens Bop spaces and shows their pending alerts. It cannot accept or embed chat bubbles or windows owned by another application. There is no drag-in feature for external bubbles.'],
  ['13 / Honest limits', 'A watched space is only read while Bop is running — there is no background service that survives quitting the app. Reading a page cannot see a change that happened and reverted between two checks. Panels can change their layout, which can cause one noisy card; fix it by setting a narrower selector. And no site is scraped: only title and body text are compared, and no credentials or messages are extracted.'],
  ['14 / AI accounts, side by side', 'Add ChatGPT, Claude or Gemini once per account. Each AI space has its own cookies and storage, so accounts remain separate when the site supports sign-in inside an embedded browser. Google blocks OAuth in embedded browsers. Edit an AI space and choose Open AI site in browser to use the official site there; that browser session does not sync back into Bop. Bop does not spoof browser identity or copy authentication cookies.'],
];

function renderGuide() {
  el('main').innerHTML = `
    <div class="section-title"><h2>${t('The tiny manual.')}</h2><span>${t('Everything useful, nothing in the way')}</span></div>
    ${GUIDE.map(([title, body]) => `<div class="card card-gap-bottom"><h3>${esc(t(title))}</h3><p>${esc(t(body))}</p></div>`).join('')}
    <div class="note">${t('Bop is an independent hub, not an official client. A loaded page is not proof of authentication or message delivery. No tab-title marker or website event means no supported detection source; Bop does not invent one.')}</div>`;
}

// --- modals ----------------------------------------------------------------------------------
/**
 * Builds a dialog as a fixed header, a scrolling body and a fixed footer. The last `.card-actions` of the
 * given markup becomes the footer, so Save/Cancel stay on screen and never sit on top of the last field
 * when the form is taller than the window.
 */
function openModal(html) {
  modal = el('modal-root');
  modal.innerHTML = `<div class="modal-backdrop"><div class="modal" role="dialog" aria-modal="true"><div class="modal-body"></div></div></div>`;
  const dialog = modal.querySelector('.modal');
  const body = dialog.querySelector('.modal-body');
  const holder = document.createElement('div');
  holder.innerHTML = html;
  const nodes = Array.from(holder.children);
  const last = nodes[nodes.length - 1];
  const footer = last && last.classList.contains('card-actions') ? last : null;
  for (const node of nodes) if (node !== footer) body.append(node);
  if (footer) dialog.append(footer);
  // A dialog has to be clickable, not only visible: the space panes are drawn on top of this renderer,
  // so the main process lifts this view while a dialog is open (see setModal in preload.js).
  window.bop.setModal(true);
  modal.querySelector('.modal-backdrop').addEventListener('mousedown', (event) => {
    if (event.target.classList.contains('modal-backdrop')) closeModal();
  });
}

function closeModal() {
  modal = null;
  el('modal-root').innerHTML = '';
  window.bop.setModal(false);
}

function openPicker() {
  let kind = 'social';
  const render = () => {
    const apps = state.apps.filter((app) => app.kind === kind);
    openModal(`
      <h2>${t('A new little space')}</h2>
      <p class="hint">${t('Pick what this space is for. Social accounts, mailboxes, AI accounts and task panels are kept in separate groups.')}</p>
      <div class="card-actions">
        <button class="${kind === 'social' ? 'primary' : 'ghost'}" data-kind="social">${t('Social account')}</button>
        <button class="${kind === 'mail' ? 'primary' : 'ghost'}" data-kind="mail">${t('Mail account')}</button>
        <button class="${kind === 'ai' ? 'primary' : 'ghost'}" data-kind="ai">${t('AI account')}</button>
        <button class="${kind === 'tasks' ? 'primary' : 'ghost'}" data-kind="tasks">${t('Task / earning panel')}</button>
      </div>
      ${kind === 'mail' ? `<div class="note">${t('One space is one mailbox. Add Gmail twice and sign in with a different Google account in each; every space keeps its own cookies, so the two mailboxes never share a session. Providers own their sign-in and may refuse an embedded browser — the space says so on its card and offers Open site in browser.')}</div>` : ''}
      ${kind === 'ai' ? `<div class="note">${t('One space is one AI login. Add ChatGPT, Claude or Gemini twice and sign in with a different account in each — then switch by opening the space you want.')}</div>` : ''}
      <div class="app-grid">
        ${apps.map((app) => `<button class="app-choice" data-app="${esc(app.id)}"><div class="app-name">${esc(app.label)}</div><div class="app-kind">${esc(app.kind === 'ai' ? t('AI account') : app.kind)}</div></button>`).join('')}
      </div>
      <div class="card-actions"><button class="ghost" id="cancel">${t('Cancel')}</button></div>`);
    for (const button of modal.querySelectorAll('[data-kind]')) {
      button.addEventListener('click', () => { kind = button.dataset.kind; render(); });
    }
    for (const button of modal.querySelectorAll('[data-app]')) {
      button.addEventListener('click', () => chooseApp(button.dataset.app, kind));
    }
    el('cancel').addEventListener('click', closeModal);
  };
  render();
}

async function chooseApp(appId, kind) {
  const app = state.apps.find((value) => value.id === appId);
  if (appId === 'custom') return customSpace(kind);
  const created = await window.bop.addSpace({ appId, kind });
  closeModal();
  await refresh();
  if (created && created.ok) await window.bop.openSpace(created.id);
  await refresh();
}

function customSpace(kind) {
  openModal(`
    <h2>${t('Any other site')}</h2>
    <p class="hint">${t('Paste the exact page you want this space to open. Its host — and only that host — is allowed inside the space.')}</p>
    <div class="field"><label for="custom-url">${t('Address')}</label>
      <input id="custom-url" type="url" placeholder="https://app.example.com/studies" /></div>
    <div class="field"><label for="custom-label">${t('Name')}</label>
      <input id="custom-label" maxlength="60" placeholder="${t('My panel')}" /></div>
    <div class="card-actions">
      <button class="primary" id="ok">${t('Create')}</button>
      <button class="ghost" id="cancel">${t('Cancel')}</button>
    </div>
    <div class="note" id="err" hidden></div>`);
  el('cancel').addEventListener('click', closeModal);
  el('ok').addEventListener('click', async () => {
    const url = el('custom-url').value.trim();
    const label = el('custom-label').value.trim();
    let hostname = '';
    try { hostname = new URL(url).hostname; } catch (_) { hostname = ''; }
    const crypt = url.startsWith('https://');
    const loopback = /^http:\/\/(localhost|127\.0\.0\.1)(:|\/|$)/.test(url);
    if (!hostname || (!crypt && !loopback)) {
      const err = el('err');
      err.hidden = false;
      err.className = 'note warn';
      err.textContent = t('Use a full https address (http is only accepted for localhost).');
      return;
    }
    const created = await window.bop.addSpace({ appId: 'custom', kind, url, label: label || hostname });
    if (created && created.ok) await window.bop.setUrl(created.id, url);
    closeModal();
    await refresh();
    if (created && created.ok) { await window.bop.loadSpace(created.id); await refresh(); }
  });
}

function openEdit(id, note = null) {
  const space = state.spaces.find((value) => value.id === id);
  if (!space) return;
  const app = state.apps.find((value) => value.id === space.appId);
  const phoneByDefault = space.defaultPhoneLayout === undefined ? space.kind === 'tasks' : space.defaultPhoneLayout === true;
  openModal(`
    <h2>${esc(space.label)}</h2>
    <p class="hint">${t('Slot')} ${esc(space.id)} · ${esc(app ? app.label : space.appId)}</p>
    ${note ? `<div class="note warn">${esc(note)}</div>` : ''}
    <div class="field"><label for="edit-label">${t('Name')}</label><input id="edit-label" maxlength="60" value="${esc(space.label)}" /></div>
    <div class="field"><label for="edit-app">${t('Service')}</label>
      <select id="edit-app">${state.apps.map((value) => `<option value="${esc(value.id)}" ${value.id === space.appId ? 'selected' : ''}>${esc(value.label)} (${esc(value.kind)})</option>`).join('')}</select>
    </div>
    <div class="field"><label for="edit-kind">${t('Group')}</label>
      <select id="edit-kind">
        <option value="social" ${space.kind === 'social' ? 'selected' : ''}>${t('Social account')}</option>
        <option value="mail" ${space.kind === 'mail' ? 'selected' : ''}>${t('Mail account')}</option>
        <option value="ai" ${space.kind === 'ai' ? 'selected' : ''}>${t('AI account')}</option>
        <option value="tasks" ${space.kind === 'tasks' ? 'selected' : ''}>${t('Task / earning panel')}</option>
      </select>
    </div>
    <div class="field"><label for="edit-vip"><input type="checkbox" id="edit-vip" ${space.vip ? 'checked' : ''} /> ${t("VIP — a waiting card here turns the bubble's badge red with white digits")}</label></div>
    <div class="field"><label for="edit-layout">${t('Which website the space loads')}</label>
      <select id="edit-layout">
        <option value="desktop" ${space.phoneLayout ? '' : 'selected'}>${t('Desktop site — the full website')}${phoneByDefault ? '' : ` ${t('(default)')}`}</option>
        <option value="phone" ${space.phoneLayout ? 'selected' : ''}>${t('Mobile site — fits this window')}${phoneByDefault ? ` ${t('(default)')}` : ''}</option>
      </select>
    </div>
    ${space.appId === 'custom' ? `<div class="field"><label for="edit-url">${t('Address')}</label><input id="edit-url" value="${esc(space.url)}" /></div>` : ''}
    ${space.extraHosts && space.extraHosts.length ? `
    <div class="field"><label>${t('Sign-in sites you allowed')}</label>
      <div class="card-actions">${space.extraHosts.map((host) => `<button class="ghost" data-revoke-host="${esc(host)}" title="${t('Block this host again')}">${esc(host)} ✕</button>`).join('')}</div>
      <div class="note">${t('These were granted one at a time when a sign-in page tried to open. Removing one blocks that host again; the next sign-in asks you instead of opening it.')}</div>
    </div>` : ''}
    <h3 class="subhead">${t('Watching')}</h3>
    <div class="field"><label for="edit-watch"><input type="checkbox" id="edit-watch" ${space.watch.enabled ? 'checked' : ''} /> ${t('Watch this page for changes')}</label></div>
    <div class="field"><label for="edit-minutes">${t('Minutes between checks')}</label>
      <input id="edit-minutes" type="number" min="1" max="720" value="${esc(space.watch.minutes)}" /></div>
    <div class="field"><label for="edit-selector">${t('CSS selector (optional)')}</label>
      <input id="edit-selector" placeholder="#jobs, .studies, main" value="${esc(space.watch.selector)}" /></div>
    <div class="field"><label for="edit-require">${t('Only card me when the page contains (optional)')}</label>
      <input id="edit-require" placeholder="${t('available')}" value="${esc(space.watch.require)}" /></div>
    <div class="field"><label for="edit-ignore">${t('Stay quiet when the page contains (optional)')}</label>
      <input id="edit-ignore" placeholder="${t('ads, sponsored')}" value="${esc(space.watch.ignore)}" /></div>
    <div class="note">${t("Both phrases look at the page title and the watched text — your selector's matches, or the whole page if the selector is empty or matches nothing — and only the first 20 000 characters of it. On a whole-page watch, one ignored word anywhere on the page keeps the whole watch quiet.")}</div>
    <div class="note">${esc(app ? app.login : '')} ${t('If a sign-in page lives on another domain, Bop now asks before opening it and remembers your answer for this space only.')}</div>
    ${space.browserNote && space.kind !== 'ai' ? `<div class="note">${esc(space.browserNote)}</div>` : ''}
    ${space.kind === 'ai' ? `<div class="note">${t('Google and some identity providers block sign-in inside embedded browsers. Open the official home page in your system browser and start a fresh sign-in there; do not retry an old Google callback URL. That browser session will not sync into this Bop space.')}</div>` : ''}
    <div class="card-actions">
      <button class="primary" id="save">${t('Save')}</button>
      <button class="ghost" id="reload">${t('Reload page')}</button>
      ${space.kind === 'ai' ? `<button class="ghost" id="open-ai-browser">${t('Open AI site in browser')}</button>` : ''}
      ${space.browserNote && space.kind !== 'ai' ? `<button class="ghost" id="open-site-browser">${t('Open site in browser')}</button>` : ''}
      <button class="ghost" id="clear">${t('Clear session')}</button>
      <button class="ghost" id="remove">${t('Hide space')}</button>
      ${space.id !== 'A' && space.id !== 'B' ? `<button class="danger" id="delete">${t('Delete space')}</button>` : ''}
      <button class="ghost" id="cancel">${t('Cancel')}</button>
    </div>`);
  // The reason this dialog opened is usually a missing or refused address, so the field that fixes it
  // is the one that gets the cursor.
  if (note && el('edit-url')) el('edit-url').focus();
  el('cancel').addEventListener('click', closeModal);
  el('reload').addEventListener('click', async () => { await window.bop.reloadSpace(id); });
  if (el('open-ai-browser')) el('open-ai-browser').addEventListener('click', async () => {
    const result = await window.bop.openAiInBrowser(id);
    if (!result?.ok) alert(result?.error || t('The site could not be opened in your browser.'));
  });
  if (el('open-site-browser')) el('open-site-browser').addEventListener('click', async () => {
    const result = await window.bop.openSiteInBrowser(id);
    if (!result?.ok) alert(result?.error || t('The site could not be opened in your browser.'));
  });
  el('clear').addEventListener('click', async () => { await window.bop.clearSpace(id); });
  el('remove').addEventListener('click', async () => { await window.bop.removeSpace(id); closeModal(); await refresh(); });
  if (el('delete')) el('delete').addEventListener('click', () => { closeModal(); confirmDelete(id); });
  for (const button of modal.querySelectorAll('[data-revoke-host]')) {
    button.addEventListener('click', async () => {
      await window.bop.revokeHost(id, button.dataset.revokeHost);
      await refresh();
      closeModal();
      openEdit(id);
    });
  }
  el('save').addEventListener('click', async () => {
    await window.bop.rename(id, el('edit-label').value);
    await window.bop.selectApp(id, el('edit-app').value, el('edit-kind').value);
    await window.bop.setVip(id, el('edit-vip').checked);
    // Changing the layout reloads the page, which is the point: the site picks a layout per request.
    await window.bop.setPhoneLayout(id, el('edit-layout').value === 'phone');
    if (space.appId === 'custom' && el('edit-url')) await window.bop.setUrl(id, el('edit-url').value);
    await window.bop.setWatch(id, {
      enabled: el('edit-watch').checked,
      minutes: Number(el('edit-minutes').value),
      selector: el('edit-selector').value,
      require: el('edit-require').value,
      ignore: el('edit-ignore').value,
    });
    closeModal();
    await refresh();
  });
}

/**
 * The sign-in permission card. A task panel's login usually continues on another domain, and the old
 * rule silently handed that page to the system browser — so the space never received the cookie that
 * proves the login. This asks once per host, per space, and the answer is written into that space.
 */
function askHostPermission(request) {
  if (!request || !request.requestId) return;
  // A page can start a sign-in while another dialog is open. The permission card is the one question
  // that must not be missed, so it replaces that dialog rather than hiding behind it.
  if (modal) closeModal();
  openModal(`
    <h2>${t('Allow {host}?', { host: esc(request.host) })}</h2>
    <p class="hint">${t('{label} is trying to open its {reason} on another site.', { label: esc(request.label), reason: esc(request.reason || t('sign-in page')) })}</p>
    <div class="note">${t('Panels often sign in through Google, Microsoft or their own login domain. Allowing <b>{host}</b> lets this one space finish that sign-in with its saved cookies. It does not open that site for any other space, and you can remove the grant later in Edit.', { host: esc(request.host) })}</div>
    <div class="field"><label>${t('Page that asked')}</label><code>${esc(request.url)}</code></div>
    <div class="card-actions">
      <button class="primary" id="host-allow">${t('Allow {host}', { host: esc(request.host) })}</button>
      <button class="ghost" id="host-deny">${t("Don't allow")}</button>
    </div>`);
  el('host-allow').addEventListener('click', async () => {
    closeModal();
    await window.bop.respondHostPermission(request.requestId, true);
    await refresh();
  });
  el('host-deny').addEventListener('click', async () => {
    closeModal();
    await window.bop.respondHostPermission(request.requestId, false);
    await refresh();
  });
}

/** Renaming an app space is a name in the launcher's registry; nothing inside the profile moves. */
function renameAppSpace(id) {
  const space = state.appSpaces.spaces.find((value) => value.id === id);
  if (!space) return;
  openModal(`
    <h2>${t('Rename {name}', { name: esc(space.name) })}</h2>
    <p class="hint">${t('The name is what the tray, the window title and the switcher show. Two app spaces never share a name.')}</p>
    <div class="field"><label for="space-name">${t('Name')}</label>
      <input id="space-name" maxlength="${state.appSpaces.nameMax || 40}" value="${esc(space.name)}" /></div>
    <div class="card-actions">
      <button class="primary" id="space-name-save">${t('Save')}</button>
      <button class="ghost" id="space-name-cancel">${t('Cancel')}</button>
    </div>`);
  el('space-name-cancel').addEventListener('click', closeModal);
  el('space-name-save').addEventListener('click', async () => {
    try {
      const result = await window.bop.appSpaceRename(id, el('space-name').value);
      appSpaceError = result && result.error ? result.error : '';
    } catch (failure) {
      appSpaceError = failure && failure.message ? failure.message : 'The app space could not be renamed.';
    } finally {
      closeModal();
      await refresh();
    }
  });
}

/** Erases one app space's whole profile: its spaces, every saved login inside them and its notes. */
function confirmAppSpaceDelete(id) {
  const space = state.appSpaces.spaces.find((value) => value.id === id);
  if (!space) return;
  openModal(`
    <h2>${t('Delete the {name} app space?', { name: esc(space.name) })}</h2>
    <p class="hint">${t('Its whole profile goes: every space inside it, every saved login, its notes and its settings.')}</p>
    <div class="note">${t('Nothing else is touched. The app space you are in right now, and every other one, keeps its own profile exactly as it is.')}</div>
    <div class="card-actions">
      <button class="danger" id="space-delete-confirm">${t('Delete for good')}</button>
      <button class="ghost" id="space-delete-cancel">${t('Cancel')}</button>
    </div>`);
  el('space-delete-cancel').addEventListener('click', closeModal);
  el('space-delete-confirm').addEventListener('click', async () => {
    try {
      const result = await window.bop.appSpaceDelete(id);
      appSpaceError = result && result.error ? result.error : '';
    } catch (failure) {
      appSpaceError = failure && failure.message ? failure.message : 'The app space could not be deleted.';
    } finally {
      closeModal();
      await refresh();
    }
  });
}

/** Deleting is for a duplicate task panel or an account that is really gone; it erases the login too. */
function confirmDelete(id) {
  const space = state.spaces.find((value) => value.id === id) || state.enabled.find((value) => value.id === id);
  if (!space) return;
  openModal(`
    <h2>${t('Delete {label}?', { label: esc(space.label) })}</h2>
    <p class="hint">${t('The space is removed for good, and its own browser session — cookies, cache and saved login — is erased.')}</p>
    <div class="note">${t('Only this space is touched. Use <b>Hide space</b> instead if you want it out of the list but keep its login for later.')}</div>
    <div class="card-actions">
      <button class="danger" id="delete-confirm">${t('Delete for good')}</button>
      <button class="ghost" id="delete-cancel">${t('Cancel')}</button>
    </div>`);
  el('delete-cancel').addEventListener('click', closeModal);
  el('delete-confirm').addEventListener('click', async () => {
    await window.bop.deleteSpace(id);
    closeModal();
    await refresh();
  });
}

function openWatch(id) {
  const space = state.spaces.find((value) => value.id === id);
  if (!space) return;
  openModal(`
    <h2>${t('Watch {label}', { label: esc(space.label) })}</h2>
    <p class="hint">${t('Bop re-reads this page and cards you when its text changes.')}</p>
    <div class="field"><label for="w-on"><input type="checkbox" id="w-on" ${space.watch.enabled ? 'checked' : ''} /> ${t('Watch this page')}</label></div>
    <div class="field"><label for="w-min">${t('Minutes between checks')}</label>
      <input id="w-min" type="number" min="1" max="720" value="${esc(space.watch.minutes)}" /></div>
    <div class="field"><label for="w-sel">${t('CSS selector (optional)')}</label>
      <input id="w-sel" placeholder="#jobs, .studies, main" value="${esc(space.watch.selector)}" /></div>
    <div class="field"><label for="w-req">${t('Only card me when the page contains (optional)')}</label>
      <input id="w-req" placeholder="${t('available')}" value="${esc(space.watch.require)}" /></div>
    <div class="field"><label for="w-ign">${t('Stay quiet when the page contains (optional)')}</label>
      <input id="w-ign" placeholder="${t('ads, sponsored')}" value="${esc(space.watch.ignore)}" /></div>
    <div class="note">${space.watch.lastCheckAt ? t('Last checked {ago}.', { ago: esc(ago(space.watch.lastCheckAt)) }) : t('Not checked yet — the first reading never raises a card.')}
      ${space.watch.lastChangeAt ? t(' Last change {ago}.', { ago: esc(ago(space.watch.lastChangeAt)) }) : ''}
      ${space.watch.failures ? t(' {n} failed read(s) in a row; the interval is stretched.', { n: space.watch.failures }) : ''}</div>
    <div class="card-actions">
      <button class="primary" id="ok">${t('Save')}</button>
      <button class="ghost" id="cancel">${t('Cancel')}</button>
    </div>`);
  el('cancel').addEventListener('click', closeModal);
  el('ok').addEventListener('click', async () => {
    await window.bop.setWatch(id, {
      enabled: el('w-on').checked,
      minutes: Number(el('w-min').value),
      selector: el('w-sel').value,
      require: el('w-req').value,
      ignore: el('w-ign').value,
    });
    closeModal();
    await refresh();
  });
}

// --- multi-live grid ("Đa Live") and the email vault — Bop 2.5.0 ---------------------------
//
// The live cells drawn here are placeholders: the tiles themselves are native panes laid over
// these rectangles by the main process, exactly the way an open space pane covers the main pane.
// measureLiveGrid reports where the rectangles are and nothing else crosses — no page content,
// ever. The vault's rows come from their own bridge call and carry no password in any form.

let liveZoomed = null;      // which tile is maximised; null is the 2 × 2 grid
let liveDraftType = null;   // the picker's manual choice; null means "detect from the link"
let liveLayoutSent = false; // only tell main when the answer actually changes
let vaultEntries = null;
let vaultRevealed = null;   // {id, password}, shown only until the next render hides it

function liveStatusWord(slot) {
  if (!slot.started) return t('Stopped · press Start to load the page');
  if (slot.status === 'loading') return t('Loading…');
  if (slot.status === 'login') return t('Sign-in needed · press Sign in');
  if (slot.status === 'error') return slot.error || t('The page failed to load.');
  if (slot.status === 'live-page') return t('Live page loaded · playback not verified');
  return t('Page loaded · live status not verified');
}

function liveCell(slot) {
  const big = liveZoomed === slot.index;
  const hidden = liveZoomed != null && !big;
  const has = !!slot.url;
  return `
    <div class="card live-card${hidden ? ' is-hidden' : ''}">
      <div data-live-cell="${slot.index}" class="live-cell${big ? ' is-big' : ''}">
        ${slot.started ? '' : `<span class="count">${has ? esc(liveStatusWord(slot)) : t('Empty tile · paste a link below')}</span>`}
      </div>
      <div class="live-row">
        <strong class="push-right">${esc(slot.label || t('Tile {n}', { n: slot.index + 1 }))}</strong>
        <span class="count">${esc(liveStatusWord(slot))}</span>
      </div>
      <div class="live-actions">
        ${has && !slot.started ? `<button class="pill" data-live-action="start" data-live-index="${slot.index}">${t('Start')}</button>` : ''}
        ${has && slot.started ? `<button class="pill" data-live-action="stop" data-live-index="${slot.index}">${t('Stop')}</button>` : ''}
        ${has && slot.started ? `<button class="ghost" data-live-action="reload" data-live-index="${slot.index}">${t('Reload')}</button>` : ''}
        ${has && slot.started && slot.status === 'login' ? `<button class="pill" data-live-action="login" data-live-index="${slot.index}">${t('Sign in')}</button>` : ''}
        ${has && slot.started ? `<button class="ghost" data-live-action="mute" data-live-index="${slot.index}">${slot.muted ? t('Muted · press for sound') : t('Sound on · press to mute')}</button>` : ''}
        ${has ? `<button class="ghost" data-live-action="zoom" data-live-index="${slot.index}">${big ? t('Back to grid') : t('Maximise')}</button>` : ''}
        ${has ? `<button class="ghost" data-live-action="remove" data-live-index="${slot.index}">${t('Remove')}</button>` : ''}
      </div>
    </div>`;
}

function renderLive() {
  // Always four cells, even against a snapshot that predates the feature: an empty grid must look
  // like an empty grid, not like a missing page.
  const slots = [0, 1, 2, 3].map((index) => (state.liveSlots || [])[index]
    || { index, type: null, url: '', label: '', muted: true, started: false, status: 'idle', error: null });
  el('main').innerHTML = `
    <section class="hero">
      <div class="eyebrow">${t('MULTI-LIVE · BOP 2.6.3')}</div>
      <h1>${t('Four lives at once.')}</h1>
      <div class="hero-row">
        <span class="count">${t('TikTok · YouTube · Facebook · any page · HLS/DASH. Each tile plays the official page itself — no stream is ever extracted.')}</span>
      </div>
    </section>
    <div class="card pad-card top-card">
      <div class="row-wrap">
        <select id="live-type" class="field-pill">
          <option value="">${t('Auto (from link)')}</option>
          <option value="TIKTOK_WEB">TikTok</option>
          <option value="YOUTUBE_WEB">YouTube</option>
          <option value="FACEBOOK_WEB">Facebook</option>
          <option value="WEB">${t('Any web page')}</option>
          <option value="HLS">HLS</option>
          <option value="DASH">DASH</option>
        </select>
        <input id="live-url" class="field-pill live-url-input" placeholder="${t('Live link or share link')}" />
        <input id="live-label" class="field-pill live-label-input" placeholder="${t('Label (optional)')}" />
        <button class="pill" id="live-add">${t('＋ Add & start')}</button>
      </div>
      <div class="count hint-gap" id="live-hint">${t('Pasting a link picks its platform; a choice you make here wins from then on.')}</div>
    </div>
    <div class="live-cells${liveZoomed != null ? ' is-zoomed' : ''}">
      ${slots.map((slot) => liveCell(slot)).join('')}
    </div>
    <div class="note">${t('Saved tiles come back after a restart as slots only — nothing loads until you press Start. Sound stays off per tile until you turn it on.')}</div>`;

  const typeSelect = el('live-type');
  typeSelect.value = liveDraftType || '';
  typeSelect.addEventListener('change', () => { liveDraftType = typeSelect.value || null; });
  liveMeasure();
}

function vaultRow(entry) {
  const open = vaultRevealed && vaultRevealed.id === entry.id;
  const shown = open ? vaultRevealed.password : '••••••••';
  return `
    <div class="card pad-card">
      <div class="row-wrap">
        <strong class="push-right">${esc(entry.email)}</strong>
        ${entry.label ? `<span class="count">${esc(entry.label)}</span>` : ''}
      </div>
      <div class="vault-secret">${esc(shown)}</div>
      <div class="live-actions">
        <button class="pill" data-vault-action="${open ? 'hide' : 'reveal'}" data-vault-id="${esc(entry.id)}">${open ? t('Hide') : t('Reveal')}</button>
        <button class="ghost" data-vault-action="copy" data-vault-id="${esc(entry.id)}">${t('Copy password')}</button>
        <button class="ghost" data-vault-action="remove" data-vault-id="${esc(entry.id)}">${t('Remove')}</button>
      </div>
    </div>`;
}

function renderVault() {
  const entries = vaultEntries || [];
  el('main').innerHTML = `
    <section class="hero">
      <div class="eyebrow">${t('THE VAULT · BOP 2.6.3')}</div>
      <h1>${t('Your email passwords, sealed.')}</h1>
      <div class="hero-row">
        <span class="count">${t('Sealed with this PC’s own key store before the disk ever sees them. Nothing is sent anywhere.')}</span>
      </div>
    </section>
    <div class="card pad-card top-card">
      <div class="row-wrap">
        <input id="vault-email" class="field-pill vault-email-input" placeholder="${t('Email')}" />
        <input id="vault-password" class="field-pill vault-password-input" type="password" placeholder="${t('Password')}" />
        <input id="vault-label" class="field-pill vault-label-input" placeholder="${t('Note (optional)')}" />
        <button class="pill" id="vault-add">${t('Save')}</button>
      </div>
      <div class="count hint-gap" id="vault-error"></div>
    </div>
    ${entries.length ? entries.map(vaultRow).join('') : `<div class="empty empty-gap">${t('Nothing here yet. Save an email and its password above.')}</div>`}
    <div class="note">${t('The trade-off, stated plainly: the key never leaves this PC and there is no recovery. Change PC or Windows account and these entries cannot be decrypted — you re-enter them instead of anyone being able to open them for you.')}</div>`;
}

async function refreshVault() {
  if (!window.bop.vault) return;
  vaultEntries = await window.bop.vault.list();
  if (page === 'vault') render();
}

// --- wiring ----------------------------------------------------------------------------------
function onClick(event) {
  const target = event.target.closest('[data-open],[data-edit],[data-watch],[data-ack],[data-stop],[data-delete],#close-space,#new-space');
  if (!target) return;
  if (target.id === 'new-space') return openPicker();
  if (target.id === 'close-space') return void window.bop.closeSpace().then(refresh);
  const open = target.getAttribute('data-open');
  if (open) return void window.bop.openSpace(open).then(async (result) => {
    await refresh();
    // A space with no usable address must not be a dead end: say why and put the cursor in the field
    // that fixes it instead of leaving the user with an empty pane. See openTarget in spaces.js.
    if (result && result.ok === false) openEdit(open, result.error);
  });
  const stop = target.getAttribute('data-stop');
  if (stop) return void window.bop.stopSpace(stop).then(refresh);
  const edit = target.getAttribute('data-edit');
  if (edit) return openEdit(edit);
  const watch = target.getAttribute('data-watch');
  if (watch) return openWatch(watch);
  const remove = target.getAttribute('data-delete');
  if (remove) return confirmDelete(remove);
  const ack = target.getAttribute('data-ack');
  if (ack) return void window.bop.acknowledge(ack).then(refresh);
}

el('nav').addEventListener('click', async (event) => {
  const button = event.target.closest('button[data-page]');
  if (!button) return;
  page = button.dataset.page;
  // A space covers the main pane, and the pane is what this button is asking to look at: measured on
  // 0.1.7, Settings and the Guide switched the page *behind* the open space, so the section looked
  // broken until the space was closed with the ✕. Switching a section now leaves the space — the page
  // keeps running in the background pane with its session and its monitor, which is the state it is
  // already in while it is not the visible one.
  if (state && state.enabled.some((space) => space.open)) {
    await window.bop.closeSpace();
    state = await window.bop.snapshot();
  }
  render();
});

/**
 * Ctrl+K: a jump list over every space, from wherever the user is in the hub.
 *
 * The dashboard is a list to click, but the hub carries enough spaces that typing three letters beats
 * finding the right card. This draws the list the dashboard already has, filtered; choosing a row is the
 * ordinary `openSpace`, so nothing here can open a space the list could not.
 */
/** One sentence for the Updates card, straight from the last check. */
function updateLine() {
  const update = state.update || {};
  if (update.mode === 'dev') return t('Development build — releases are checked in packaged builds only.');
  if (update.error) return t('Could not check: {error}', { error: esc(update.error) });
  if (update.url) return t('A newer version is ready: {version}. The download is on the release page.', { version: esc(update.version) });
  if (update.checkedAt) return t('This is the latest release.');
  return t('Not checked yet.');
}

function openQuickSwitcher() {
  const rows = () => state.enabled.map((space) => {
    const app = state.apps.find((value) => value.id === space.appId);
    return {
      id: space.id,
      label: space.label,
      detail: `${app ? app.label : t('Site')} · ${t('slot')} ${space.id}`,
      haystack: `${space.label} ${space.id} ${app ? app.label : ''}`.toLowerCase(),
    };
  });
  let matches = rows();
  let chosen = 0;
  const pick = (id) => { closeModal(); void window.bop.openSpace(id); };
  const draw = () => {
    const list = el('quick-list');
    if (!list) return;
    list.innerHTML = matches.length
      ? matches.map((row, index) => `<button class="app-choice${index === chosen ? ' primary' : ' ghost'}" data-pick="${esc(row.id)}"><div class="app-name">${esc(row.label)}</div><div class="app-kind">${esc(row.detail)}</div></button>`).join('')
      : `<p class="hint">${t('No space matches that.')}</p>`;
    for (const button of list.querySelectorAll('[data-pick]')) {
      button.addEventListener('click', () => pick(button.dataset.pick));
    }
  };
  openModal(`
    <h2>${t('Jump to a space')}</h2>
    <p class="hint">${t('Type a name, a slot letter or an app. ↑ ↓ choose, Enter opens it.')}</p>
    <div class="field"><label for="quick-input">${t('Find')}</label>
      <input id="quick-input" placeholder="${t('Account B, ChatGPT, mail…')}" autocomplete="off" /></div>
    <div class="app-grid" id="quick-list"></div>
    <div class="card-actions"><button class="ghost" id="quick-cancel">${t('Cancel')}</button></div>`);
  draw();
  const input = el('quick-input');
  input.focus();
  input.addEventListener('input', () => {
    const query = input.value.trim().toLowerCase();
    matches = query ? rows().filter((row) => row.haystack.includes(query)) : rows();
    chosen = 0;
    draw();
  });
  input.addEventListener('keydown', (event) => {
    if (event.key === 'ArrowDown') { event.preventDefault(); chosen = Math.min(chosen + 1, Math.max(matches.length - 1, 0)); draw(); }
    if (event.key === 'ArrowUp') { event.preventDefault(); chosen = Math.max(chosen - 1, 0); draw(); }
    if (event.key === 'Enter') { event.preventDefault(); if (matches[chosen]) pick(matches[chosen].id); }
  });
  el('quick-cancel').addEventListener('click', closeModal);
}

document.addEventListener('click', onClick);
document.addEventListener('keydown', (event) => {
  if (event.key === 'Escape') { closeModal(); return; }
  // The jump list is the hub's one chord: Ctrl+K / ⌘+K, the key every other tool with a palette uses.
  if ((event.ctrlKey || event.metaKey) && !event.shiftKey && !event.altKey && (event.key === 'k' || event.key === 'K')) {
    event.preventDefault();
    openQuickSwitcher();
  }
});
window.matchMedia('(prefers-color-scheme: dark)').addEventListener('change', () => { if (state && state.theme === 'system') applyTheme(); });

window.bop.onChanged((next) => { state = next; render(); });
window.bop.onFocusSpace((id) => { page = 'alerts'; render(); });
window.bop.onHostRequest(askHostPermission);

// --- multi-live and vault (2.5.0) -----------------------------------------------------------

/** Where the four live panes belong, straight from the DOM that owns the layout. */
function liveMeasure() {
  if (page !== 'live' || !window.bop.live) return;
  const cells = [0, 1, 2, 3].map((index) => {
    const node = document.querySelector(`[data-live-cell="${index}"]`);
    if (!node) return null;
    const rect = node.getBoundingClientRect();
    return rect.width > 1 ? { x: rect.x, y: rect.y, width: rect.width, height: rect.height } : null;
  });
  window.bop.live.layout({ active: true, cells });
  liveLayoutSent = true;
}

/** The panes step out when the Live page is not what the window is showing. */
function liveLayoutOff() {
  if (!liveLayoutSent || !window.bop.live) return;
  liveLayoutSent = false;
  window.bop.live.layout({ active: false, cells: [] });
}

async function onLiveAction(button) {
  if (!window.bop.live) return;
  const index = Number(button.dataset.liveIndex);
  const action = button.dataset.liveAction;
  if (action === 'zoom') {
    // Maximising is a layout this page draws: one big rectangle for the chosen tile and none for
    // the rest, which is exactly what main parks the other panes on.
    liveZoomed = liveZoomed === index ? null : index;
    render();
    return;
  }
  if (action === 'start') await window.bop.live.start(index);
  else if (action === 'stop') await window.bop.live.stop(index);
  else if (action === 'reload') await window.bop.live.reload(index);
  else if (action === 'login') await window.bop.live.login(index);
  else if (action === 'mute') await window.bop.live.toggleMute(index);
  else if (action === 'remove') {
    await window.bop.live.remove(index);
    if (liveZoomed === index) liveZoomed = null;
  }
  await refresh();
}

async function onLiveAdd() {
  const hint = el('live-hint');
  const url = el('live-url').value;
  const label = el('live-label').value;
  // The same four slots renderLive draws — a snapshot that predates the feature still has four
  // free tiles, not "all in use".
  const slots = [0, 1, 2, 3].map((index) => (state.liveSlots || [])[index] || { url: '' });
  const index = slots.findIndex((slot) => !slot.url);
  if (index === -1) {
    hint.textContent = t('All four tiles are in use. Remove one first.');
    return;
  }
  const result = await window.bop.live.add({ index, type: liveDraftType || null, url, label });
  if (result && result.error) {
    hint.textContent = result.error;
    return;
  }
  liveDraftType = null;
  await refresh();
}

async function onVaultAction(button) {
  if (!window.bop.vault) return;
  const id = button.dataset.vaultId;
  const action = button.dataset.vaultAction;
  if (action === 'hide') { vaultRevealed = null; render(); return; }
  if (action === 'reveal' || action === 'copy') {
    const result = await window.bop.vault.reveal(id);
    if (!result || result.error || typeof result.password !== 'string') return;
    // A copy always shows what it copied — a clipboard that silently holds a password is how
    // passwords end up pasted into the wrong box.
    vaultRevealed = { id, password: result.password };
    if (action === 'copy') {
      try { await navigator.clipboard.writeText(result.password); } catch (_) { /* showing it is the fallback */ }
    }
    render();
    return;
  }
  if (action === 'remove') {
    await window.bop.vault.remove(id);
    vaultRevealed = null;
    vaultEntries = await window.bop.vault.list();
    render();
  }
}

async function onVaultAdd() {
  const error = el('vault-error');
  const result = await window.bop.vault.add({
    email: el('vault-email').value,
    password: el('vault-password').value,
    label: el('vault-label').value,
  });
  if (result && result.error) {
    error.textContent = result.error;
    return;
  }
  vaultRevealed = null;
  vaultEntries = await window.bop.vault.list();
  render();
}

document.addEventListener('click', (event) => {
  const liveButton = event.target.closest('[data-live-action]');
  if (liveButton) return void onLiveAction(liveButton);
  const vaultButton = event.target.closest('[data-vault-action]');
  if (vaultButton) return void onVaultAction(vaultButton);
  if (event.target.closest('#live-add')) return void onLiveAdd();
  if (event.target.closest('#vault-add')) return void onVaultAdd();
});
// The panes follow the cells, so every move of the cells re-measures: a window resize, the main
// pane scrolling, or the maximise layout swapping one rectangle for four.
window.addEventListener('resize', () => { if (page === 'live') liveMeasure(); });
document.addEventListener('scroll', () => { if (page === 'live') liveMeasure(); }, true);

refresh().then(() => setInterval(() => { if (page === 'alerts') render(); }, 30_000));
