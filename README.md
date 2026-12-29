<div align="center">

<img src="assets/bop-icon.png" alt="Bop app icon" width="112">

# Bop

**Many yous. One Bop.**

An independent desktop and Android hub that keeps several messaging and web accounts apart on one device — every account gets its own browser session, its own login, and its own unread badge.

[![Website](https://img.shields.io/badge/website-annguyen0410.github.io%2FBop-84cc16?style=flat-square)](https://annguyen0410.github.io/Bop/)
[![Latest release](https://img.shields.io/github/v/release/Annguyen0410/Bop?style=flat-square&label=release&color=84cc16)](https://github.com/Annguyen0410/Bop/releases/latest)
[![CI](https://img.shields.io/github/actions/workflow/status/Annguyen0410/Bop/ci.yml?style=flat-square&label=CI)](https://github.com/Annguyen0410/Bop/actions/workflows/ci.yml)
[![License: MIT](https://img.shields.io/github/license/Annguyen0410/Bop?style=flat-square&color=84cc16)](LICENSE)
![Platforms](https://img.shields.io/badge/platforms-Windows%20%7C%20Android-7c3aed?style=flat-square)

[Download](#download) · [Features](#features) · [Build from source](#build-from-source) · [Verification](#verification) · [Docs](docs/) · [Privacy](docs/PRIVACY.md)

</div>

---

Bop keeps Messenger in space A, Facebook in space B, a work board you are watching in space C, and an AI assistant in space D — all at once, without logging out of anything. Each space has its own cookies, storage and cache, and a floating bubble tells you which one moved.

| Desktop hub | Android spaces |
| --- | --- |
| ![Bop desktop hub with four spaces](docs/evidence/desktop-portable/dashboard-wide-019.png) | ![Bop spaces on Android, dark theme](docs/screenshots/bop-spaces-dark.png) |

> **About the name.** Bop was previously called **TwoAccMess**. Application IDs, profile directories and backup rules are unchanged, so upgrading within the same application ID keeps your signed-in web sessions.

## Contents

- [Download](#download)
- [What's new in 2.6.4](#whats-new-in-264)
- [What's new in 2.6.3](#whats-new-in-263)
- [What's new in 2.6.2](#whats-new-in-262)
- [What's new in 2.6.1](#whats-new-in-261)
- [What's new in 2.6.0](#whats-new-in-260)
- [Features](#features)
- [Install and first run](#install-and-first-run)
- [Build from source](#build-from-source)
- [Repository layout](#repository-layout)
- [Verification](#verification)
- [Limitations and non-goals](#limitations-and-non-goals)
- [Privacy and security](#privacy-and-security)
- [Documentation](#documentation)
- [Contributing](#contributing)
- [License](#license)

## Download

All files below are assets of release **[v2.6.4](https://github.com/Annguyen0410/Bop/releases/tag/v2.6.4)**.

| Platform | File | Size | Notes |
| --- | --- | --- | --- |
| **Windows 10/11 x64** — portable | [`Bop-2.6.4-portable.exe`](https://github.com/Annguyen0410/Bop/releases/download/v2.6.4/Bop-2.6.4-portable.exe) | 138.8 MB | One self-contained file. Run it from anywhere; spaces and logins live in `%APPDATA%\Bop`. |
| **Windows 10/11 x64** — installer | [`Bop-2.6.4-setup.exe`](https://github.com/Annguyen0410/Bop/releases/download/v2.6.4/Bop-2.6.4-setup.exe) | 98.9 MB | Per-user installer with a Start-menu shortcut and the Bop app shortcut on the Desktop. Uninstall from Settings → Apps. |
| **Android 7.0+** — in-place update | [`Bop-2.6.4-update.apk`](https://github.com/Annguyen0410/Bop/releases/download/v2.6.4/Bop-2.6.4-update.apk) | 2.25 MB | Application ID `com.example.twoaccmess`, debug-key signature, `versionCode` 19. Upgrades an existing Bop install in place and keeps its sessions and spaces. |
| **Android 7.0+** — store build | [`Bop-2.6.4-store.apk`](https://github.com/Annguyen0410/Bop/releases/download/v2.6.4/Bop-2.6.4-store.apk) | 2.25 MB | Application ID `com.twoaccmess.hub`, signed with the release key. A separate app by design — fresh install, cannot overwrite the update build. |

### Checksums

Verify your download before running it:

| File | SHA-256 |
| --- | --- |
| `Bop-2.6.4-portable.exe` | `65f85933b433701cae066c86179d76bd9cf2d149dcba6eba12ac6b24a861a8e7` |
| `Bop-2.6.4-setup.exe` | `9aecee8d27ff42d80a88448228ed875d3c5055e2cc93f2afd27059eb41496c9d` |
| `Bop-2.6.4-store.apk` | `5e8ae884baff223e34bb354365e3184980b69bb1295683d9382fd5e4906319a2` |
| `Bop-2.6.4-update.apk` | `1cf051cc35c0df3c9fbfd0bee56db3d6e219c4fd4bcef4ce3589eda394976fd6` |

```powershell
Get-FileHash .\Bop-2.6.4-portable.exe -Algorithm SHA256
```

**Windows first-run warning.** Both desktop builds are unsigned, so SmartScreen may show *"Windows protected your PC"*. Choose **More info → Run anyway**, or sign the build with your own code-signing certificate (see [`docs/proposal-update-signing.md`](docs/proposal-update-signing.md)).

**Android signing.** `Bop-2.6.4-update.apk` is signed with the same debug certificate (`SHA-1 DF:CF:4E:07:…`) and application ID as earlier sideloaded Bop builds, so Android accepts it as an in-place update. `Bop-2.6.4-store.apk` is signed with the release key (`CN=An Nguyen, OU=Bop`) under `com.twoaccmess.hub`; Android treats it as a separate app, so it cannot update the debug-ID install.

Bop is an independent project. It is not affiliated with, endorsed by, or shipped by any of the services it can sign into.

## What's new in 2.6.4

Version **2.6.4** locks the desktop website on for every space, locks last-page memory on in real time, and keeps release files inside their build folder instead of a folder on the Desktop.

- **Desktop website locked for every space.** Edit no longer offers a mobile-site selector and Bop no longer sends a phone user agent: every desktop space requests the desktop Chrome layout. Existing settings that saved a mobile layout are repaired to desktop automatically.
- **Last-page memory locked on in real time.** Every space returns to the last page it was showing when reopened, woken from sleep, restored after relaunch, or watched — including single-page in-page route and hash changes. There is no toggle or resume option that can turn it off.
- **Only the app icon goes on the Desktop.** Release artifacts stay in their folder; the Desktop keeps the Bop shortcut pointing directly at the installed app rather than an extra folder of installer files.
- Android downloads are rebuilt as **2.6.4** (`versionCode` 19) with no behavioural changes beyond the version bump.

## What's new in 2.6.3

Version **2.6.3** fixes spaces resetting to their home page every time you leave them.

- **Reopening a space returns to the page you were on.** Bop now remembers each space's last page — including in-page route changes — and restores it when you reopen the pane, wake a space from sleep, reopen it after the live-page budget released it, or relaunch Bop. Switching away from a space (or closing its pane) no longer sends you back to its home page.
- **Only pages this space may load are remembered.** The saved address is restricted to the space's allowed hosts; switching to another app, changing a custom space's address, or clearing the space forgets it and starts fresh.
- Android downloads are rebuilt as **2.6.3** (`versionCode` 18) with no behavioural changes beyond the version bump.

## What's new in 2.6.2

Version **2.6.2** fixes UserTesting spaces on desktop loading the phone web page instead of the tester dashboard.

- **UserTesting now opens the desktop website by default.** With the mobile user agent, UserTesting's site ends at a page telling you to download the UserTesting phone app after sign-in instead of showing the tester dashboard — which made every visit look like it was stuck at the login page. UserTesting spaces now send a desktop Chrome identity and load the desktop site, where sign-in reaches the real dashboard and stays signed in.
- **Existing UserTesting spaces are repaired automatically.** A UserTesting space saved on the old phone default is moved to the desktop layout once when the new build reads your settings; the per-space layout switch in **Edit** still lets you choose either layout by hand, and a choice saved from 2.6.2 onward is respected.
- **Clearer layout controls.** **Edit → Which website the space loads** now marks the real default for that space (including UserTesting) and uses clearer desktop-site wording, translated in Vietnamese.
- **Guide updated** to explain the UserTesting exception alongside messaging and mailbox spaces.
- Android downloads are rebuilt as **2.6.2** (`versionCode` 17) with no behavioural changes beyond the version bump.

## What's new in 2.6.1

Version **2.6.1** fixes the desktop update notice that could keep showing after installing an update.

- **No repeated update card.** The "new version ready" card is announced once per release version. Hiding it, letting it time out, or restarting the old build no longer brings it back every six hours; Settings → Updates and the tray tooltip keep reporting the available update until the running version is actually current.
- **The update card dismisses itself.** It no longer stays on screen forever — it auto-hides after the same nine seconds as other reminder cards.
- **Stale notices clear automatically.** When a check finds the running build is already the latest release, the update state and any leftover update card are removed.
- **Opening the new build replaces the old one.** If an older copy is still sitting in the tray when the newer executable is launched (typical after installing or starting a new portable file without quitting first), the older process now hands over to the new executable and exits instead of swallowing the launch through single-instance and continuing to report the old version.
- **Correct Settings status from launch.** Packaged builds no longer show "Development build" in Settings → Updates for the first 30 seconds before the first check completes.
- Android downloads are rebuilt as **2.6.1** (`versionCode` 16) with no behavioural changes beyond the version bump.

## What's new in 2.6.0

Version **2.6.0** is a reliability, security and cleanup release on top of 2.5.0, across Android, desktop and the website.

### Android

- **Sealed email vault fixes.** `VaultActivity` is now declared in the manifest (no more launch crash); encryption lets Android Keystore generate the IV (`seal` no longer passes a caller IV); Base64 is pure Kotlin, so it works on Android 7 (API 24) without `java.util.Base64`; vault writes are atomic (temp file + `fsync` + rename); save/reveal/copy/remove failures show an error card instead of crashing or returning an empty password.
- **Multi-live (`:live`) fixes.** Every web source type — TikTok, YouTube, Facebook and generic web pages — now opens in an in-tile WebView; only HLS/DASH uses Media3 ExoPlayer. Generic labels replace hardcoded "TikTok" text; login uses the tile's own URL for generic web tiles; post-login reload applies to all web tiles; reload and view-model state follow the correct slot; Media3 `UnstableApi` opt-ins and Kotlin warnings are resolved.
- **App spaces.** Slug collisions on maximum-length names no longer loop forever; deleting an app space removes its profile before updating the registry.
- **Web popups.** Login popups are restricted to the space's host allowlist.
- **Notification pipeline.** A single malformed event can no longer tear down the notification listener; failures are logged to `CrashLog`.
- **Unread detection.** Tab-title parsing only accepts numeric badges in leading/trailing/infix parentheses and no longer treats `*` as an unread marker.
- **Android 7+ catalog & policy.** Removed the Play-restricted `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` permission; battery guidance opens the system optimization list directly.
- **Cleanup.** Dead methods, strings and unused previews removed; new unit tests cover vault crypto/storage, app-space IDs, unread parsing and live web-source routing.

### Desktop

- **Sealed vault format and rotation.** Passwords are stored as base64 of the `safeStorage` ciphertext; `shouldReEncrypt` results are persisted back to `vault.json`.
- **Local renderer navigation guard.** Dashboard, bubble, menu, reminder and notes windows only navigate to local renderer files; redirects and popups are denied. Live panes deny all permissions and open approved HTTPS links in the system browser.
- **CSP without inline styles.** All inline `style=` attributes were replaced with stylesheet classes and CSSOM accent painting.
- **Reliability.** Fixed max-length slug loop, app-space removal ordering, saved multi-live slots lost on restart, notes-sync busy loop on empty diffs and listener leaks on failed startup, stale `describe()` fields, startup `second-instance` race, and engine cache sweep across all app-space roots.
- **UI polish.** Alert labels for health, blocked and error notices; corrected bubble-menu height for grouped rows; updated smoke coverage.
- **Cleanup.** Removed dead preload APIs, unused CSS and unused strings; added tests for the new guards and fixes.

### Website

- Download links and metadata updated for the **2.6.0** release; MIT license copy corrected; download cards now describe the signed Android builds and the unsigned desktop builds accurately.

## Features

### Parallel app spaces — many Bops, one install

An **app space** is a complete Bop of its own: its own spaces, logins, notes, pictures and settings. A plain launch opens the app space you used last; nothing crosses between app spaces — no cookie, login, note, picture or watch.

- **Desktop:** open two app spaces side by side, each with its own tray icon, bubble, windows and single-instance handshake (`%APPDATA%\Bop\app-spaces\<name>`). *Switch* reopens in another app space.
- **Android:** switch from Settings; each app space keeps its own WebView storage. Deleting an app space erases its profile and nothing else.
- Manage them in **Settings → App spaces**; launch directly with `--app-space=<name>` or a shortcut.

### One space per account, one browser session per space

- **Desktop** starts with spaces for messaging, AI assistants (ChatGPT, Claude, Gemini) and task/earning panels, plus any site you paste. Each space is an isolated Chromium profile with its own cookies and storage.
- **Android** ships **34 curated apps** across three groups, plus **Any other site** with its own HTTPS host allowlist:
  - **25 social/messaging:** Messenger, Facebook, Instagram, WhatsApp, TikTok, Telegram, Zalo, X, Threads, Reddit, Discord, Snapchat, LinkedIn, Viber, Skype, Google Chat, VK, Bluesky, WeChat, Slack, Microsoft Teams, Google Messages, Pinterest, Tumblr, Weibo.
  - **6 mail:** Gmail, Outlook, Yahoo Mail, iCloud Mail, Proton Mail, Zoho Mail.
  - **3 AI:** ChatGPT, Claude, Gemini.
- Messenger and Instagram start on the desktop layout on Android because their mobile web builds do not expose a usable inbox; **Options → Use mobile website** overrides this per space. Providers that refuse embedded-browser sign-in get an **Open outside Bop** option instead of a dead end.

### Notifications and the floating bubble

- **Android** reads notifications through its own Notification Access listener, turns them into per-account alert cards, and mirrors the unread total in the always-on-top floating bubble. Web spaces also badge from their own tab titles while open. **Settings → Runs on every phone** provides six live health checks with repair actions and OEM auto-start guidance.
- **Desktop** learns from tab-title events and website notifications, watches task panels for real page changes (title + optional CSS selector/phrase, first 20,000 characters), and shows alerts in the hub, a reminder card, the tray and the floating bubble. The bubble supports size, transparency, double-click action, custom picture and saved position. **Ctrl+Alt+B** toggles the hub; **Ctrl+K** jumps to a space.
- **Phone-to-desktop notes sync (opt-in).** Pair Bop on Android with Bop on the desktop over your own LAN with a code; note text and images move phone ↔ desktop encrypted with AES-256-GCM. The listener binds only private-range/loopback addresses on port 38671 and stops when disabled. Only a label and unread count cross for notifications; no message content is sent.

### Đa Live — multi-live grid

Watch up to four livestreams at once, on Android and desktop:

- **TikTok, YouTube, Facebook** open in the official page inside an isolated WebView (desktop layout by default).
- **Any other web page** (Instagram, Kick, Twitch, …) opens in a WebView tile with an explicit "page loaded" status rather than a guessed live state.
- **HLS/DASH** streams that you have access to play natively with Media3 ExoPlayer on Android.
- One grid can mix platforms; the pasted link selects the platform and a manual type choice wins afterwards. One shared sign-in per platform; each tile has mute, reload, zoom and close controls. Nothing loads until you press Start; the desktop tiles start muted and deny all web permissions.

### Sealed email password vault

Store email passwords in the hub:

- **Android:** AES-256-GCM with a key held in Android Keystore that never leaves the phone.
- **Desktop:** sealed with Electron `safeStorage` (Windows' own key store).
- Passwords never appear in any list; plaintext is shown only on an explicit **Reveal** action. Vault writes are atomic, and the desktop vault re-encrypts when the OS key rotates.
- There is no master key and **no recovery**: move to another phone or PC and the entries cannot be decrypted. This trade-off is stated in the UI by design.

### Privacy and resource discipline by design

- **No Bop account, no Bop server, no analytics, no crash reporting.** Desktop's update check only asks GitHub's public release feed for a newer version and opens the release page in your browser; it does not download binaries. The only other connection Bop makes itself is the opt-in LAN notes sync described above. Spaces load the websites you open.
- **Bounded disk use.** Page caches and engine caches are capped while Bop runs and disposable caches are swept/emptied when it quits; cookies, saved logins, notes and website data are kept.
- **Settings encryption.** Settings are protected with the OS key store when available; Desktop diagnostics says plainly when it is not.
- **Per-space data control.** Clear removes cookies/site storage/cache for one space only. Delete removes the space; desktop and Android's *Delete + clear login* also erase that space's profile. Hiding keeps the login.
- **Bilingual desktop UI.** The desktop hub, guide and tray menus are fully English and Vietnamese (follow System or choose in Settings → Appearance). Android's hub UI is English; the merged live grid keeps its original Vietnamese labels.

### Desktop vs Android

| | Android — `app/` + `live/` | Desktop — `desktop/` |
| --- | --- | --- |
| Job | Phone notifications, parallel web logins, multi-live, vault | Parallel web logins, task-panel watching, multi-live, vault |
| Space kinds | Social, mail, AI, custom site | Social, AI, tasks, custom site |
| Alerts from | Notification listener + WebView title events | Tab titles, website notifications, watched-page checks |
| Bubble | Always-on-top overlay with per-account badge and menu | Floating window with size, opacity, custom picture, double-click action, saved spot |
| Platform | Android 7.0+ (web spaces need Android 9+) | Windows 10/11 x64 |

## Install and first run

### Windows

1. Download `Bop-2.6.4-setup.exe` (or the portable EXE) and verify its SHA-256 checksum above.
2. Run it; on SmartScreen choose **More info → Run anyway**.
3. The hub opens and the bubble appears in a corner. Closing the hub hides it to the tray and keeps monitoring; **Quit** from the tray menu stops it.
4. **＋ New space** → pick a social account, AI account, task panel or *Any other site*, then open it and sign in. Each space keeps its own session.
5. Optional: **Settings → Startup, tray & background pages** to start with Windows and choose how many pages stay live; **Settings → App spaces** to run a second parallel Bop; **Settings → Floating bubble** to customise the bubble.

Requires Windows 10/11 x64 (Node.js 22+ only if building from source).

### Android

1. Download `Bop-2.6.4-update.apk` to upgrade a copy that already has Bop installed (same `com.example.twoaccmess` ID and debug signature), or `Bop-2.6.4-store.apk` for a fresh install under `com.twoaccmess.hub`.
2. Allow installation from the file manager/browser when Android asks.
3. Add a space per account, grant **Notification access** to Bop, and optionally enable the floating bubble overlay.
4. **Settings → Runs on every phone** checks and repairs the background permissions your phone brand may block (battery optimization, auto-start, notification access).
5. For multi-live, open **Đa Live**, paste a live/share URL (or choose HLS/DASH and enter the stream URL), and press Start.

**Updating from 2.6.3 or older:** install `Bop-2.6.4-update.apk` over the existing app — never uninstall first, because uninstalling erases the app's web sessions, spaces and vault. Android's package manager must offer **Update**, not **Install**; both check the application ID and signing certificate. The store ID build (`com.twoaccmess.hub`) is a separate app and never carries sessions across from the debug ID.

## Build from source

### Prerequisites

- **Desktop:** Node.js 22+ on Windows x64 (packaging uses `electron-builder`).
- **Android:** JDK 21 and Android SDK with Platform 37 / Build Tools 37.
- **Website:** Node.js 22+ (no runtime dependencies).

### Desktop (Electron)

```powershell
cd desktop
npm ci
npm test
npm run smoke          # real Electron functional smoke
npm run dist           # -> dist/Bop-<version>-portable.exe and dist/Bop-<version>-setup.exe
```

Other checks:

```powershell
npx electron . --bop-monitor-smoke
node tools/perf-regression.js
Remove-Item Env:ELECTRON_RUN_AS_NODE -ErrorAction SilentlyContinue  # if your shell sets it
```

Release builds ignore hidden verification flags; the harness is not shipped in packaged EXEs.

### Android

```bash
./gradlew :app:testDebugUnitTest :live:testDebugUnitTest :app:lintDebug :live:lintDebug
./gradlew :app:assembleDebug            # debug APK (com.example.twoaccmess)
./gradlew :app:assembleRelease          # shrunk release APK
```

**Release signing.** Copy `keystore.properties.example` to the git-ignored `keystore.properties` in the repository root and point `storeFile` at your keystore (resolved relative to the `app/` module, e.g. `../bop-release.jks`). `:app:assembleRelease` then builds the signed store APK for `com.twoaccmess.hub` (override with `-PpublishApplicationId=com.your.domain`). Never commit a keystore or its passwords.

**Building the in-place update APK.** The update variant shares the original application ID and the debug signing key of an existing install, so build it as an unsigned shrunk release and sign with the Android debug key:

```bash
# Temporarily move keystore.properties out of the repository root first.
./gradlew :app:clean :app:assembleRelease '-PpublishApplicationId=com.example.twoaccmess'
zipalign -f -p 4 app/build/outputs/apk/release/app-release-unsigned.apk aligned.apk
apksigner sign --ks ~/.android/debug.keystore --ks-pass pass:android \
  --ks-key-alias androiddebugkey --key-pass pass:android \
  --out Bop-2.6.4-update.apk aligned.apk
```

The Android build ships **English only** on purpose (`localeFilters`), dropping library translations.

### Website

```bash
cd website
npm ci
npm run build          # -> website/dist, validated
npm test               # build, validator, badge rules, payload budgets
npm run check:browser  # optional: real Chrome layout/a11y checks
```

The site deploys automatically to GitHub Pages from `main` via [`.github/workflows/pages.yml`](.github/workflows/pages.yml).

## Repository layout

| Path | Contents |
| --- | --- |
| [`app/`](app) | Android app (Kotlin, Compose): hub UI, spaces, WebView sessions, notification listener, alert cards, vault |
| [`live/`](live) | `:live` library module: Đa Live 2×2 grid, WebView tiles, Media3 HLS/DASH players, platform adapters |
| [`desktop/`](desktop) | Electron desktop app: main-process modules, renderer pages, preload bridges, tests and verification tools |
| [`website/`](website) | Static product site: HTML/CSS/JS, self-hosted font, zero-dependency build and tests |
| [`docs/`](docs) | Design decisions, privacy policy, monitoring, scanning, reliability and verification notes |
| [`assets/`](assets) | App icon and avatar |
| [`tools/notifier-fixture/`](tools/notifier-fixture) | Standalone test fixture app for exercising the Android notification path |
| [`.github/workflows/`](.github/workflows) | CI (desktop tests/smoke, Android JVM tests/build, website build/tests) and GitHub Pages deployment |

## Verification

Results on the 2.6.4 tree:

| Check | Command | Result |
| --- | --- | --- |
| Android unit tests | `./gradlew :app:testDebugUnitTest :live:testDebugUnitTest` | **1106 passed** (1049 app + 57 live), 0 failures |
| Android lint | `./gradlew :app:lintDebug :live:lintDebug` | **0 errors** |
| Android builds | `./gradlew :app:assembleDebug :app:assembleRelease` | Debug APK and shrunk signed release APK built; R8/lintVital passed |
| Android APK identity | `apksigner verify --print-certs`, `aapt2 dump badging` | Store: `com.twoaccmess.hub`, versionCode 19, release cert `CN=An Nguyen, OU=Bop`; Update: `com.example.twoaccmess`, versionCode 19, debug cert SHA-1 `dfcf4e07…` |
| Desktop unit/integration tests | `cd desktop && npm test` | **1322 passed**, 0 failures (includes locked desktop-site and last-page restore tests) |
| Desktop functional smoke | `npm run smoke` | **SMOKE OK** (real Electron UI, bubble, panes, spaces, dashboard) |
| Desktop monitor smoke | `npx electron . --bop-monitor-smoke` | All checks passed, exit 0 |
| Desktop performance pins | `node tools/perf-regression.js` | **6 pins hold** |
| Website | `cd website && npm run build && npm test` | **7 passed**, validated build |

Historical evidence and detailed measurements live in [`docs/verification.md`](docs/verification.md), [`docs/desktop.md`](docs/desktop.md) and [`docs/reliability-2026-11.md`](docs/reliability-2026-11.md).

## Limitations and non-goals

Bop is a notification and session hub, not a replacement messaging client. Read this before installing:

- **Bop cannot recover a notification that was never posted.** Muted chats, already-open chats, or sessions suspended by the OS have nothing for the notification listener to observe.
- **An unread marker is a count, not a message.** Tab titles and app badges are aggregates; Bop does not know which specific message is new. Spaces are title-driven and do not ship per-service DOM scrapers.
- **Background delivery is best effort.** Desktop keeps live spaces in the tray; Android may suspend or kill off-screen web sessions, and Doze suspends timers. OEM auto-start/battery controls can affect delivery.
- **Embedded-browser sign-in can be refused by providers.** When that happens Bop says so and offers **Open outside Bop** rather than pretending it worked.
- **Watch scope is bounded:** page title + selector matches (or whole body when unscoped), capped at the first 20,000 characters; changes beyond that are invisible.
- **Vault has no recovery.** Keys stay with the device's key store; changing device or wiping the key store makes existing entries unreadable.
- **Multi-live playback against live signed-in services** and full on-device E2E instrumentation tests still require a physical phone/account; automated checks here cover JVM logic, builds, signatures and desktop Electron flows.
- **Desktop binaries are unsigned.** Windows SmartScreen warns until signed with a code-signing certificate. The installer and portable file are built from the same source.
- **Android web spaces need Android 9 (API 28)+** for separate WebView profiles even though the app installs on Android 7.0+ (API 24); on 7–8 only notification cards/catalog are available.

## Privacy and security

- No telemetry, analytics, accounts or Bop backend. See [`docs/PRIVACY.md`](docs/PRIVACY.md) for the full policy.
- The only network endpoints Bop itself contacts are GitHub's public release feed (desktop update check), the opt-in LAN notes listener on private-range addresses, and the sites you open in spaces.
- Cookies and sessions stay in each space's isolated browser profile; screenshots/screen recording can capture on-screen content, as with any app.
- Release signing keys and `keystore.properties` are never committed (`.gitignore` excludes `*.jks`, `*.keystore`, `keystore.properties`).

## Documentation

- [Privacy policy](docs/PRIVACY.md)
- [Desktop behaviour, releases and limits](docs/desktop.md)
- [Architecture and release decisions](docs/decisions.md)
- [Verification log](docs/verification.md)
- [Reliability round: findings, fixes, evidence and limits](docs/reliability-2026-11.md)
- [Monitoring mechanisms and measured limits](docs/monitoring.md)
- [The unread scan core](docs/scanning.md)
- [Setup and acceptance](docs/mvp-setup.md)
- [Update signing proposal](docs/proposal-update-signing.md)
- [Website notes](website/README.md)

## Contributing

Bop is an independent project maintained by [An Nguyen](https://github.com/Annguyen0410). Issues and pull requests are welcome via [GitHub Issues](https://github.com/Annguyen0410/Bop/issues). Before opening a PR, run the relevant test suites above and keep the web pages CSP-clean (no inline styles or event handlers).

Please do **not** report security vulnerabilities in public issues; use GitHub's private vulnerability reporting / Security Advisories on this repository instead. Never attach passwords, cookies, vault files or signing keys to an issue.

## License

**MIT** — see [`LICENSE`](LICENSE). Copyright © 2026 Huynh Thien An Nguyen.

This license covers the source tree and builds made from it. It does not cover the names, content, or services of the third-party platforms Bop can sign into.
