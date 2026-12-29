# Changelog

All notable changes to Bop are documented here. Releases are published on
[GitHub](https://github.com/Annguyen0410/Bop/releases).

## [2.6.4] — 2026-12-29

Desktop feature locks and Desktop icon cleanup.

- Every desktop space is now locked to the desktop website. The per-space mobile-site selector in
  Edit and its IPC/preload plumbing are removed; stored `phoneLayout: true` values are repaired to
  false on read (state version 10), and the browser user agent is always desktop Chrome for non-AI
  spaces. AI spaces keep their real embedded browser identity.
- Last-page memory is locked on in real time: every space resumes its last allowed page when opened,
  woken, restored or watched. Main-frame loads plus in-page navigations (history push/replace and
  hash changes) update the saved address immediately, and there is no toggle or resume option that
  can disable it.
- Local release artifacts stay inside the build folder; the Windows Desktop keeps only the Bop app
  shortcut pointing at the installed app instead of an extra folder of files.
- Android APKs rebuilt as 2.6.4 (`versionCode` 19) with no functional changes beyond the version bump.

## [2.6.3] — 2026-12-28

Desktop last-page fix.

- Spaces now remember the page they were last showing, including in-page route changes, and return
  there when reopened, woken from sleep, reopened after the live-page budget released them, or
  restored after relaunch, instead of resetting to their home page every time you leave them.
- The remembered address is only used while it is allowed for that space's hosts; switching to
  another app, changing a custom space's address, or clearing the space drops it.
- Android APKs rebuilt as 2.6.3 (`versionCode` 18) with no functional changes beyond the version bump.

## [2.6.2] — 2026-12-28

Desktop UserTesting layout fix.

- UserTesting spaces now start on the desktop website. Its phone web page ends at a prompt to install
  the UserTesting phone app instead of showing the tester dashboard, and on the phone layout signing
  in appeared to lead back to the login page.
- Existing UserTesting spaces still stored on the old phone default are migrated to the desktop layout
  once on read; the per-space layout switch in Edit remains available and a version-9 choice is kept.
- Edit → Which website the space loads now marks the actual default for each space and uses clearer
  desktop-site wording translated in Vietnamese.
- Android APKs rebuilt as 2.6.2 (`versionCode` 17) with no functional changes beyond the version bump.

## [2.6.1] — 2026-12-28

Desktop update-notice bug-fix release.

- The update card is announced once per release version and auto-dismisses after the normal reminder
  window; it no longer stays on screen forever or reappears every six hours after being hidden or
  after restarting the old build. Settings → Updates and the tray tooltip keep showing the available
  update until the running version is current.
- When a check finds the running build is already the latest release, stale update state and a leftover
  update card are cleared.
- Launching a newer Bop executable while an older copy is still running in the tray now hands over:
  the older process flushes settings, releases the single-instance lock, starts the new executable and
  exits, instead of swallowing the launch and continuing to report the old version.
- Packaged builds show the correct Updates status from launch rather than "Development build" for the
  first 30 seconds.
- Android APKs rebuilt as 2.6.1 (`versionCode` 16) with no functional changes beyond the version bump.

## [2.6.0] — 2026-12-28

Reliability, security and cleanup release across Android, desktop and the website.

### Android

- Declared `VaultActivity` in the manifest; fixed vault encryption (Keystore-generated IV), pure-Kotlin
  Base64 for API 24 compatibility, atomic vault saves, and error reporting in the vault UI.
- Fixed `:live` multi-live routing: every web source type (TikTok, YouTube, Facebook, generic web page)
  now opens in an in-tile WebView; only HLS/DASH uses Media3 ExoPlayer. Removed hardcoded TikTok labels,
  fixed generic-tile login URL/reload, slot lookup and reload behaviour; resolved Media3 opt-in and
  warning issues.
- Fixed maximum-length app-space slug collisions and deletion ordering.
- Restricted WebView popups to the space's host allowlist.
- Isolated notification-listener event failures with crash logging.
- Tightened unread-title parsing and removed `*` markers.
- Removed Play-restricted `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`; battery guidance opens system settings.
- Removed dead code and added regression tests (1049 app + 57 live tests; lint 0 errors).

### Desktop

- Vault stores base64 `safeStorage` ciphertext and persists re-encryption on OS key rotation.
- Added local renderer navigation guards to all preload windows; locked down live panes (permission
  deny-by-default, external HTTPS links open in system browser).
- Removed all inline styles so the renderer runs under a strict CSP; added CSS classes and CSSOM accent
  painting.
- Fixed slug loop, app-space deletion ordering, saved live-slot persistence, notes-sync idle loop and
  startup cleanup, `describe()` metadata, startup single-instance race, and cache sweep across app spaces.
- Improved alert labels and grouped bubble-menu sizing; removed dead preload APIs, CSS and strings.
- Tests: 1318 passing; functional smoke, monitor smoke and perf pins green.

### Website

- Updated downloads, metadata and copy for 2.6.0; corrected license and Android signing information.

## [2.5.0] — 2026-12-02

- Android: merged LiveQuad multi-live grid as the `:live` module (TikTok, YouTube, Facebook, generic web
  pages and HLS/DASH) and added the Android Keystore-sealed email password vault.
- Desktop: four-pane multi-live grid and `safeStorage`-sealed email password vault; bilingual English /
  Vietnamese interface.
- Android: 28-service catalog expanded later to 34 entries; desktop `safeStorage` vault and live grid.

## [0.3.0] — 2026-11

- New monitoring engine, sandboxed space panes and validated external navigation.
- First merged Android build with mail spaces and the VIP bubble badge; multi-live grid and vault followed
  in 2.5.0.

## Earlier

- 0.2.8 — mail spaces and the VIP bubble badge.
- 0.2.x — portable packaging, cache budget, startup ordering and reliability fixes.
