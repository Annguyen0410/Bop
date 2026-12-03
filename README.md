<p align="center">
  <img src="assets/bop-icon.png" alt="Bop" width="120">
</p>

<h1 align="center">Bop</h1>

<p align="center">
  <strong>Many yous. One Bop.</strong><br>
  An independent hub that keeps several messaging accounts apart on one device — a Windows desktop app
  and an Android app, each giving every account its own separate browser session.
</p>

<p align="center">
  <a href="https://annguyen0410.github.io/Bop/"><img alt="Website" src="https://img.shields.io/badge/website-annguyen0410.github.io%2FBop-84cc16?style=flat-square"></a>
  <a href="https://github.com/Annguyen0410/Bop/releases/latest"><img alt="Latest release" src="https://img.shields.io/github/v/release/Annguyen0410/Bop?style=flat-square&label=release&color=84cc16"></a>
  <a href="LICENSE"><img alt="MIT licence" src="https://img.shields.io/github/license/Annguyen0410/Bop?style=flat-square&color=84cc16"></a>
  <img alt="Platforms: Windows and Android" src="https://img.shields.io/badge/platforms-Windows%20%7C%20Android-7c3aed?style=flat-square">
  <a href="https://github.com/Annguyen0410/Bop/actions/workflows/ci.yml"><img alt="CI" src="https://github.com/Annguyen0410/Bop/actions/workflows/ci.yml/badge.svg"></a>
</p>

<p align="center">
  <a href="https://github.com/Annguyen0410/Bop/releases/latest"><b>Download</b></a> ·
  <a href="https://annguyen0410.github.io/Bop/"><b>Website</b></a> ·
  <a href="docs/verification.md">Verification log</a> ·
  <a href="docs/PRIVACY.md">Privacy</a> ·
  <a href="docs/">Docs</a>
</p>

One window, four spaces, no logging out of anything: Messenger in A, Facebook in B, a paid-study board
watching itself in C, and a tray icon plus a small floating bubble telling you which one moved.

<table>
  <tr>
    <td width="50%"><img src="docs/evidence/desktop-portable/dashboard-wide-019.png" alt="The desktop hub with four spaces"><br><sub><b>Desktop hub</b> — one window, four separate sessions</sub></td>
    <td width="50%"><img src="docs/screenshots/bop-spaces-dark.png" alt="Spaces on Android, dark theme"><br><sub><b>Android</b> — one space per account, one badge per account</sub></td>
  </tr>
</table>

Bop was previously called TwoAccMess. Application IDs and the existing browser profile directories are
unchanged, so upgrading does not deliberately reset your logins — **within one application ID**. The
debug build installs as `com.example.twoaccmess` and the release build as `com.twoaccmess.hub`, and
Android treats those as two different apps: they install side by side and neither carries the other's
sessions, spaces or logins. Installing the debug APK over an existing debug install keeps you signed in;
moving from one ID to the other is a fresh start by design, and the IDs are not changed to hide that.

## Download and run

Every file is an asset of the latest release, **[Bop 0.3.0](https://github.com/Annguyen0410/Bop/releases/latest)**.

| Platform | Download | Notes |
| --- | --- | --- |
| **Windows 10/11 x64 — portable** | [`Bop-0.3.0-portable.exe`](https://github.com/Annguyen0410/Bop/releases/download/v0.3.0/Bop-0.3.0-portable.exe) | One self-contained file. No installer, nothing added to Program Files. Your spaces and logins live in `%APPDATA%\Bop` and survive an upgrade. |
| **Windows 10/11 x64 — installer** | [`Bop-0.3.0-setup.exe`](https://github.com/Annguyen0410/Bop/releases/download/v0.3.0/Bop-0.3.0-setup.exe) | Per-user installer. Choose this one if you start Bop often. Uninstall from Settings → Apps. |
| **Android — 7.0 (API 24) or newer, debug** | [`Bop-2.2.0-android-debug.apk`](https://github.com/Annguyen0410/Bop/releases/download/v0.3.0/Bop-2.2.0-android-debug.apk) | Debug APK, installable for testing. Installs and runs on Android 7+, but **a web space needs Android 9 (API 28)**: `WebSessionPolicy.MIN_ANDROID` refuses below it, because separate browser storage needs it. On Android 7–8 you get the app catalog and notification cards only, and a web slot says why instead of opening. |
| **Android — 7.0 (API 24) or newer, unsigned** | [`Bop-2.2.0-android-release-unsigned.apk`](https://github.com/Annguyen0410/Bop/releases/download/v0.3.0/Bop-2.2.0-android-release-unsigned.apk) | Release APK is **unsigned**: sign it with your own key before installing it or handing it to anyone. Same Android 7+ install / Android 9+ web-space rule as the debug APK. |

**First launch on Windows will warn you.** Neither file is code-signed, so SmartScreen shows *“Windows
protected your PC”* — choose **More info → Run anyway**, or sign the build with your own certificate. Bop
is an independent project; it is not affiliated with, endorsed by, or shipped by any of the services it can
sign into.

Check the download before you run it:

```bash
sha256sum Bop-0.3.0-portable.exe
sha256sum Bop-0.3.0-setup.exe
```

## The first five minutes (desktop)

1. **Launch the file.** The hub opens and the round bubble appears in the corner. Closing the hub hides it
   to the tray — it keeps listening. Quit is the only thing that stops it, from the tray menu.
2. **＋ New space → Social account** (a messaging account), **AI account** (ChatGPT, Claude or Gemini),
   or **Task / earning panel** (a work, study or survey board), then pick an app or *Any other site* and
   paste its address. One AI space is one login; add the same assistant twice for two accounts.
3. **Open the space once and sign in.** Each space has its own cookies, storage and cache, so two Facebook
   accounts never see each other. Leave it whenever you like: the space keeps running in the background
   pane, and clicking **Spaces / Alerts / Settings / Guide** switches section without closing it.
4. **Set up a watch on a task panel.** `Watch` on the card, optionally a CSS selector (`#jobs, .studies`)
   and a phrase such as `available`. The first reading is only a baseline; after that you get a card the
   moment the page really changes. Pages are read, never reloaded, so a chat you are in the middle of is
   left alone. What a watch sees is exactly the page title plus the selector's matches — or the whole page
   when the selector is empty or matches nothing — at most the first 20 000 characters, and the phrases
   match against that same text. So one ignored word anywhere on an unscoped page keeps that watch quiet,
   and a change past the 20 000-character horizon is invisible to Bop.
5. **Make the bubble yours.** Settings → *Floating bubble*: 48, 56, 64, 72 or 80 px, transparency, what a
   double-click does, **a picture of your own** (any PNG, JPEG, WebP, BMP, GIF or SVG), and whether it
   floats over full-screen apps. Press it anywhere and drag — it stays exactly where you let go.
6. **Settings → Startup, tray & background pages** keeps Bop running from sign-in, so it is already
   listening before the first message arrives, and sets **how many pages stay running at once** (2, 3, 5,
   8 or all of them — **two by default**, the budget that measured about 660 MB across eight processes on
   this machine; three measured 992–1004 MB and each extra page returns roughly 90 MB and one process).
   The panes above that limit go to sleep instead of piling up: the space keeps its sign-in, its
   cookies and its place in the list, its card stays quiet only if its watch is off, and opening it again
   wakes it. A sleeping space is labelled *asleep* on its card rather than looking like one that was never
   opened, and choosing a bigger number in Settings wakes the pages it can now afford.
7. **Settings → App spaces** makes a second, parallel Bop — see *Parallel app spaces* below.

![Bop's own reminder card](docs/evidence/desktop-portable/reminder-019.png)

Android, briefly: add a space per account, grant notification access (Bop's own notification listener turns
the phone's notifications into Bop cards), and the floating bubble gets a badge per account. **Settings → Runs on every
phone** has six live checks with a repair button each, plus the auto-start steps for the phone brands that
kill background apps.

**Messenger and Instagram start on the desktop layout on Android, on purpose.** Their phone web layouts have
no usable messages view inside an embedded browser: measured on 12 November 2026, a phone user agent is
redirected away from `www.facebook.com/messages/` to the retired `m.facebook.com` route, and Instagram's phone
web build hands off to the phone app instead of showing the direct inbox. The desktop layout is where the chat
list exists, so it is the default for those two spaces; **Options → Use mobile website** switches any space
back, the choice is remembered per space, and **Fit the page to this screen** rescues a wide dialog that
overflows. Signing in can still be refused by the provider inside an embedded browser — the app says so and
offers **Open Messenger app** and **Open outside Bop** rather than pretending it worked.

<table>
  <tr>
    <td width="33%"><img src="docs/screenshots/bop-spaces-dark.png" alt="Spaces on Android, dark theme"><br><sub>Spaces, one per account</sub></td>
    <td width="33%"><img src="docs/screenshots/bop-everyphone-checks.png" alt="Runs on every phone: six live checks with a repair button each"><br><sub>Runs on every phone: six live checks</sub></td>
    <td width="33%"><img src="docs/screenshots/bop-bubble-menu.png" alt="The Android bubble menu"><br><sub>The bubble menu</sub></td>
  </tr>
</table>

## Parallel app spaces — many Bops, one install

A *space* is one signed-in account. An **app space** is a whole Bop of its own: its own spaces, its own
saved logins, its own notes, pictures and settings. It is the parallel-space idea applied to Bop itself —
a second copy of the app beside the first, with nothing shared between them but the launcher's little
registry of names.

- **Opening Bop is opening an app space.** There is no picker in between: a plain launch goes straight
  into the one you used last.
- **Nothing crosses.** No cookie, login, note, picture or watch moves between app spaces. The *Main* app
  space is the profile this install has always had, so upgrading keeps every login you had — and it is
  permanent, because it is that profile.
- **Desktop: two Bops run side by side.** *Open beside* starts a second, independent Bop next to the one
  you have — its own tray icon, its own bubble, its own windows, its own single-instance handshake — while
  *Switch* closes this copy and reopens in the other app space. Two parallel copies were measured running
  at once on this machine, each with its own Chromium profile on disk (`%APPDATA%\Bop\app-spaces\<name>`).
- **Android: one at a time, switched from Settings.** *Switch* closes this app space's open pages and
  reopens the hub inside the other one; the phone keeps each app space's web logins in its own WebView
  storage (`work_messenger_a` beside `messenger_a`). Deleting an app space erases its whole profile and
  nothing else.

Settings → *App spaces* creates, renames, switches and deletes them; a shortcut or `--app-space=<name>`
launches straight into a named one.

## Đa Live and the email vault — Bop 2.5.0

Since **2.5.0** the Android app carries the merged **LiveQuad** feature as the `:live` module: a 2 × 2 grid
that plays up to four livestreams at once — and it is no longer TikTok-only. One grid can mix platforms:

- **TikTok / YouTube / Facebook** in the official page's own WebView (desktop layout by default). Paste the
  live link, a share link, or a whole share sentence — the dialog detects the platform for you.
- **Any other web page** (Instagram, Kick, Twitch, …) in a WebView tile. The tile reports "page loaded" and
  never guesses a live status it cannot verify.
- **HLS / DASH** streams you have access to, played natively with Media3 ExoPlayer.

One sign-in per platform, shared by every tile of that platform; sessions live in WebView storage and Bop
never reads cookies or passwords. Every tile has its own mute, reload, zoom and close.

**Két mật khẩu (email vault)** is new in 2.5.0 too. Store an email's password in the hub: it is sealed with
AES-256-GCM under a key held in the phone's Android Keystore that never leaves it. Nothing is sent anywhere,
and a stolen vault file is useless without that exact phone. That is also the trade-off, stated plainly:
change phones and the entries cannot be decrypted — by design.

**The desktop got the same two features in the same version.** Its grid is four panes laid over the Live
page at rectangles the dashboard measures (one WebView profile per platform, sound off until you turn a
tile's on, nothing loaded until you press Start), and its vault seals each password with `safeStorage`,
Windows' own key store — the same trade-off in the same words: the key never leaves the PC and there is
no recovery. The desktop build is `Bop-2.5.0-portable.exe` (run it anywhere) or `Bop-2.5.0-setup.exe`
(installs it) — both **unsigned** until a code-signing certificate is in place, so SmartScreen will warn
on first run (see [docs/proposal-update-signing.md](docs/proposal-update-signing.md)).

Install it on the phone that already has Bop as an **update** — `Bop-2.5.0-update.apk`, same application id
and the same debug signature as the installed copy, versionCode 14. Never uninstall first: that is what
destroys the web sessions, and rebuilding with the right key is the fix for any install conflict.

## Every day

- **Ctrl+Alt+B** shows or hides the hub from anywhere; **Ctrl+K** jumps to any space by name.
- **Tiếng Việt / English** — Settings → Appearance → Language, `System` follows your OS. The hub, the
  guide and the tray menus are fully Vietnamese; the pages you open speak their own site's language.
- **Phone notices on the desktop** — pair the phone with LAN sync and the desktop tray says "Account B ·
  3 unread" the moment the phone does, instead of at its next check. Only a label and a count cross.
- **Updates** — Settings → Updates notices a newer release and opens the release page in your browser.
  Nothing is downloaded or replaced by itself: the builds are unsigned yet.
- **Quiet by design** — one page runs at a time (watched spaces never sleep), caches are capped while it
  runs and **thrown away entirely when it closes**; every knob (live pages, cache budget, hotkey,
  language) is in Settings.

## What Bop is, and what it is not

Read this part before installing. Everything below is measured, not promised.

- **Bop is a notification assistant, not a replacement client.** It shows you that something happened and
  lets you open the real conversation. It does not host a chat UI of its own.
- **Bop cannot recover a notification that was never posted.** If Android or the source app decides not to
  notify — a muted chat, an already-open chat, a session Android suspended — there is nothing to observe
  through notification access. The Android Guide says so in the app, on purpose.
- **An unread marker is a count, not a message.** A tab title or a badge is an aggregate: a dot marker or
  an unchanged count cannot say *which* message is new. Cards are partial, never a full inbox.
- **Bop bounds its own disk, and keeps nothing after it closes.** The disposable bytes — page caches,
  the engine's compiled-script caches, the sites' own offline caches — are capped while Bop runs
  (64 MB per profile by default, 64 MB per engine cache directory, swept hourly) and **emptied to zero
  at every quit**. Cookies, saved logins, notes and website data are never candidates. Measured on one
  real profile: 1.9 GB of caches before these bounds; the sweep freed 852 MB and the quit purge took
  the rest to zero (842 MB in one run).
- **Background delivery is best effort on both platforms.** Desktop keeps loaded spaces alive while it is
  hidden in the tray. Android may suspend or kill an off-screen web session, and cannot push for a web
  session at all. Doze suspends timers. No amount of storage or settings changes that.
- **No account details ever leave the device.** There is no Bop server, no Bop account, no analytics —
  with one opt-in exception: the **Quick notes LAN sync**. When you turn it on, Bop's desktop app opens a
  TCP listener on your local network (port 38671, private-range addresses only) and your phone pairs with
  it with a code, after which note text and note images do move phone ↔ desktop over your own Wi-Fi,
  encrypted with AES-256-GCM. It is off until you enable it, it never reaches the internet, and turning it
  off stops the listener. The desktop listener is bound to your own local-network addresses and loopback
  only and refuses a public bind, so the port is not reachable from outside your network; Windows may show
  you a firewall prompt the first time you turn it on, which is the operating system asking about that
  local listener. Nothing else in Bop opens a port or makes a connection of its own.

## Two apps, two jobs

They share the design language, the space identity rules (`A..Z, AA..`, no fixed ceiling) and the bubble
geometry, and nothing else.

| | Android — [`app/`](app) | Desktop — [`desktop/`](desktop) |
| --- | --- | --- |
| Job | Phone notifications + parallel web logins | Parallel web logins + **watching work/task panels** |
| Space kinds | Social accounts and AI accounts | `social`, `ai` (ChatGPT, Claude, Gemini) **and** `tasks` (user-testing and earning panels) |
| How it learns about a page | Installed-app notifications + native WebView title events (off-screen best effort) | Native tab-title events + website alerts; opt-in task page checks |
| Bubble | Always-on-top overlay window | Floating window with size, transparency, double-click action and a saved spot |
| Catalog | **28 services**, each with an HTTPS host allowlist: 19 social (Messenger, Facebook, Instagram, WhatsApp, TikTok, Telegram, Zalo, X, Threads, Reddit, Discord, Snapchat, LinkedIn, Viber, Skype, Google Chat, VK, Bluesky, WeChat), 6 mail (Gmail, Outlook, Yahoo Mail, iCloud Mail, Proton Mail, Zoho Mail), 3 AI (ChatGPT, Claude, Gemini) — counted from `HubApps.kt` | any site you paste, one host per space, plus explicit one-time sign-in grants |

They are deliberately different, not a port. A phone that re-read a study board would burn battery for
something the notification listener already covers; a desktop that only mirrored phone notifications would
miss the one thing that matters there — a test that opens and fills while you are in another window. The
Android app is unaffected by the desktop one and gains none of its task features. A catalog entry is not a
promise that a service still supports WebView login or chat.

## Privacy

- **Nothing leaves the device** — except the opt-in Quick notes LAN sync described above, which moves
  note text and images between your own phone and your own desktop on your own network. No account, no
  telemetry, no crash reporting, no Bop server to call.
- **Settings are encrypted** with the operating system's own key store when one is available; Settings →
  Diagnostics says plainly when it is not.
- **Cookies and logins** stay in each space's own browser profile. *Clear* removes cookies, site storage
  and cache for one space only — the others stay signed in. **Hide** removes a space from the list but
  keeps its local login and its picture. **Delete** removes the space and its data from Bop: on desktop it
  also erases that space's Chromium profile, on Android "Delete + clear login" does, and plain Delete on
  Android keeps the login so you can add the same site again signed in. No other space's session is ever
  touched by any of these.
  A task panel's sign-in that continues on another domain asks once for that one host, per space, and the
  grant is listed and revocable in Edit.
- **What Bop reads from a page:** the tab title (an unread marker) and, for a space you asked to watch,
  the page's own text so it can tell you it changed — the watched selector's matches, or the whole page
  body when there is no selector or it matches nothing, capped at the first 20 000 characters. No message
  bodies, senders or credentials are
  extracted, and notification previews are not written to disk. Alerts live in memory and are gone when
  Bop closes.
- **Screenshots and screen recording can expose whatever is on screen** — that is the operating system's
  behaviour, not something Bop adds or hides.

## What is verified, and what is not

Every number below was produced against the files in this repository, and the raw output is linked. The
full history lives in [docs/desktop.md](docs/desktop.md) and [docs/verification.md](docs/verification.md).

| Check | Result | Evidence |
| --- | --- | --- |
| Android — Messenger and Instagram reach a messages view again (12 Nov) | A phone user agent is redirected off `www.facebook.com/messages/` to the legacy `m.facebook.com` route, which answers `login.php?…&refsrc=deprecated`; the desktop agent is not redirected. Both apps now start on the desktop layout, the layout migration can no longer discard a switch the owner flipped, and the oldest per-activity switch carries its value across | [reliability-2026-11.md](docs/reliability-2026-11.md) |
| Android JVM tests (12 Nov) | **146 passed**, 0 failed / errors / skipped | `./gradlew :app:testDebugUnitTest` |
| Android debug build + lint (12 Nov) | APK built (11 748 101 bytes), lint **0 errors**, 51 pre-existing warnings | `./gradlew :app:assembleDebug :app:lintDebug` |
| Desktop unit tests (12 Nov) | **136 passed**, 0 failed | `cd desktop && npm test` |
| Desktop integration harness, real Electron (12 Nov) | **21/21 checks, exit 0**, no extra flags: isolated sessions, tray/minimized delivery, title+notification pairing, sign-in card raised once and cleared, crash backoff, reconnect, mute, split note stores, stop releasing every view | [monitor-smoke.json](docs/evidence/reliability-2026-11/monitor-smoke.json) |
| Desktop unit tests | **136 passed**, 0 failed (23 Oct) | `cd desktop && npm test` |
| Desktop integration, real Electron, 3 accounts (23 Oct) | **ok: true**, 10/10 steps: isolated same-origin sessions, minimized/tray, a sign-in route raising exactly one card for its own account and clearing on recovery, renderer crash with the real 30 s backoff, offline/online, mute, split note stores, stop releasing every view. 19 OS notification requests, 0 failed | [monitor-smoke.json](docs/evidence/major-update/monitor-smoke.json) |
| Desktop background cost (23 Oct) | one save of a full note collection: **27.04 ms → 0.36 ms**, **5,334,711 → 285 bytes** written; a message event now rewrites **0** note bytes | [perf-notes.json](docs/evidence/major-update/perf-notes.json), `npx electron tools/perf-notes.js` |
| Desktop retry ladder, end to end (23 Oct) | **ok: true**: six real failed navigations at the production 30/60/120/240/480 s backoff, "stopped being monitored" at **930.9 s** with one card and one OS notification, and a working load clears it silently | [retry-smoke.json](docs/evidence/major-update/retry-smoke.json), `npx electron . --bop-retry-smoke` |
| Android JVM tests (23 Oct) | **142 passed**, 0 failed, including listener-reconnect isolation | `./gradlew :app:testDebugUnitTest` |
| Android on an emulator (23 Oct, Android 17 / API 37) | 10 checks, 0 failed: a real `MessagingStyle` notification from a bound slot became one card, a dismissal survived a listener revoke/re-grant, forced deep idle still ingested a message, `am kill` and a full reboot restored 3 spaces, and revoking then granting `POST_NOTIFICATIONS` now brings the pending alert back (it did not before) | [android-device.json](docs/evidence/major-update/android-device.json), fixture in [tools/notifier-fixture](tools/notifier-fixture) |
| CI | [`.github/workflows/ci.yml`](.github/workflows/ci.yml) runs desktop `npm ci` + syntax + `npm test` on Windows, Android `testDebugUnitTest` + `assembleDebug` on Linux, and the website build + tests. The Android job failed on GitHub until 14 Nov: the wrapper was committed without its executable bit, so `./gradlew` exited 126 at 0 s. The job now sets the bit, installs compileSdk 37 when the image lacks it, and uploads test reports on every run | `.github/workflows/ci.yml` |
| Desktop functional smoke, real Electron (23 Oct) | **ok: true**, 51 steps: window/tray, panes, dialogs above panes, theme, reminder card, bubble drag by real gesture, both accounts notifying while the hub is hidden, `[1,1]` same-origin sessions, sign-in grant, delete space, settings UI | [source-smoke.json](docs/evidence/major-update/source-smoke.json) |
| Desktop **source tree 0.2.1**, 48-step smoke | **ok: true**, 48 steps, `missingFiles: []` | [source-smoke-022.json](docs/evidence/desktop-portable/source-smoke-022.json) |
| Desktop **source tree 0.2.1**, 19-step live check | **19/19**, 0 failed | [live-check-022.json](docs/evidence/desktop-portable/live-check-022.json) |
| Desktop **portable EXE 0.2.1**, 19-step live check on the delivered file | **19/19**, 0 failed, including the real-pointer drag: +220,+130 → +220,+130, **offBy 0**, spot persisted | [live-check-022-exe.json](docs/evidence/desktop-portable/live-check-022-exe.json) |
| Desktop **portable EXE 0.2.1**, 48-step smoke run by the EXE itself | **ok: true**, 48 steps, 4 alerts, `packaged: true`, `missingFiles: []` | [packaged-smoke-022.json](docs/evidence/desktop-portable/packaged-smoke-022.json) |
| 0.2.1 startup: the hub is loaded before any page is fetched, 4 remembered spaces | app's own clock: hub document loaded **520 ms** after the process started (source tree) and **1236 ms** on the portable EXE, where the launcher unpacks first; the first page is fetched **420 ms** / **419 ms** after that, one at a time: +420/+823/+1214 ms (spread 794 ms) source, +419/+1195 ms EXE | [live-check-022.json](docs/evidence/desktop-portable/live-check-022.json), [live-check-022-exe.json](docs/evidence/desktop-portable/live-check-022-exe.json) |
| 0.2.1 **default page budget is three pages** | a fresh profile with four remembered spaces keeps three and sleeps the oldest with no setting touched (`budget: 3`, `waking: [D,C,B]`, `asleep: [A]`), and every page the launch fetched is one of the three it said it would fetch | [live-check-022.json](docs/evidence/desktop-portable/live-check-022.json), [live-check-022-exe.json](docs/evidence/desktop-portable/live-check-022-exe.json) |
| 0.2.1 live-page budget on the running app | limit 3 → 1 page asleep, one renderer gone; asking for 5 through the settings IPC fetched its page again (4 live, 11 processes); back at 3, waking a space by opening it put another to sleep instead, 3 live pages again | [live-check-022.json](docs/evidence/desktop-portable/live-check-022.json) |
| 0.2.1 RAM, measured inside those runs | 4 live pages **1094 MB / 11 processes** → 3 live pages **1002–1015 MB / 10 processes** (source tree), **1039 → 952–962 MB** (portable EXE): one sleeping page returns about **90 MB** and one process | [live-check-022.json](docs/evidence/desktop-portable/live-check-022.json), [live-check-022-exe.json](docs/evidence/desktop-portable/live-check-022-exe.json) |
| 0.2.1 **hub minimized and brought back** (15 Oct, same session) | the window the reported bug left minimized (`160x28` at `-32000,-32000` while actually minimized) now comes back whole: `showDashboard` restores before it shows, `layout()` refuses to size panes from a minimized window, and every transition back into a visible window re-applies the open pane's bounds and repaints it. Measured with the open pane's own viewport across the whole cycle: **944×781 before → 944×781 while minimized → 944×781 after**, `minimized: false, visible: true` — source tree and the packaged EXE alike | [source-smoke-022.json](docs/evidence/desktop-portable/source-smoke-022.json), [packaged-smoke-022.json](docs/evidence/desktop-portable/packaged-smoke-022.json) |
| 0.2.1 **only a real arrival rings** (15 Oct, same session) | three rules, each unit-tested: a route change inside a page re-renders its badge against the account's own state, so the next title reading is a baseline rather than four messages (`navigate()`); a bare dot or bullet cannot say *how many*, so one space rings on a marker at most once a minute while a number that grew always rings; and a title rise and the page's own notification for the same message are one arrival within 2.5 s instead of two cards. The bubble's panel now also lists every account with **that page's own unread count**, the last thing it really said, and what it is doing (listening, asleep, needs sign-in, unreachable) | `cd desktop && npm test` (104 passed) |
| 0.2.1 **the bubble's panel follows the accounts while it is open** (15 Oct, same session) | with the panel open, acknowledging one account's cards from the dashboard cleared that row's badge without the panel being closed and reopened: `Live board — Other site · reading this page · watching — Live board changed — 1`, then the same row with no badge. Asserted by the 19-step live check on the source tree **and** on the delivered EXE | [live-check-022.json](docs/evidence/desktop-portable/live-check-022.json), [live-check-022-exe.json](docs/evidence/desktop-portable/live-check-022-exe.json) |
| 0.2.1 launch time | portable file **10.6–31.0 s** to a usable hub over five launches (four of them 22.7–31.0 s: the launcher unpacks 190 MB into `%TEMP%` first, every time), installed copy **1.1–1.5 s** | [`desktop/tools/startup-check.ps1`](desktop/tools/startup-check.ps1) on this machine |
| 0.2.1 payload trim (English-only locale packs) | download 85 221 386 → **77 995 196 bytes** (portable) and 85 759 684 → **78 224 122 bytes** (installer), unpacked payload 213 → **190 MB**; launch time unchanged (the ranges overlap), so this buys download and disk, not speed | build logs above |
| 0.2.1 rebuilt with the verification-profile fix (15 Oct) | same features, same version; a `--bop-smoke` run from the shipped EXE now keeps its own profile — verified on the delivered file: 47-step smoke `ok` with the real `%APPDATA%\Bop\bop-settings.bin` **byte-identical** before and after | [packaged-smoke-021.json](docs/evidence/desktop-portable/packaged-smoke-021.json) |
| 0.2.1 rebuilt with the startup-ordering fixes (15 Oct, same session) | Three ways a page could be fetched too early, each found by running the delivered EXE rather than the source tree, where a fast hub hides them: (1) a snapshot "is the hub up yet?" answered yes ~200 ms early, because `loadFile` sets the URL synchronously while Chromium has not yet reported a load in progress — the first page was fetched **207 ms** after the hub mark; (2) the watcher's own one-second timer read a watched space by loading its page **1311 ms before** the hub document had loaded; (3) that same timer, landing just after the hub, fetched a page **237 ms** after it. Now the hub's own load handler releases both background fetchers and they keep one shared settle window (`HUB_SETTLE_MS`), so the hold is true by construction. Verified on the delivered file: 18/18 live check on the portable EXE **and** on the source tree (420 / 410 ms; the source run's hub happened to take 1508 ms that time, which is the slow case that exposed (3)), 47-step smoke `ok`, profile byte-identical | [live-check-021-exe.json](docs/evidence/desktop-portable/live-check-021-exe.json), [live-check-021.json](docs/evidence/desktop-portable/live-check-021.json), [packaged-smoke-021.json](docs/evidence/desktop-portable/packaged-smoke-021.json) |
| Desktop **packaged 0.1.9**, 45-step smoke from the portable EXE | **ok: true**, 45 steps, `missingFiles: []` | [packaged-smoke-019.json](docs/evidence/desktop-portable/packaged-smoke-019.json) |
| Desktop **portable EXE 0.1.9**, 15-step live check | **15/15**, 0 failed | [live-check-019.json](docs/evidence/desktop-portable/live-check-019.json) |
| Real OS-pointer drag of the bubble | +220,+130 → moved +220,+130, **offBy 0** | [release-019.txt](docs/evidence/desktop-portable/release-019.txt) |
| Both APKs searched for Vietnamese, `aapt2 dump configurations` | no Vietnamese string, **no locale configuration at all** | [release-019.txt](docs/evidence/desktop-portable/release-019.txt) |
| Android JVM unit tests | **124 passed**, 0 failed / skipped | `./gradlew :app:testDebugUnitTest` |
| Theme contrast audit, six surfaces × dark/light | **0 elements below 4.5:1** | [ui-017.txt](docs/evidence/desktop-portable/ui-017.txt) |
| Android device tests on an API 37 emulator | 8 passed, 0 failed | [docs/verification.md](docs/verification.md) |

**The real-pointer drag needed a second look, and got one.** It failed in five earlier 0.2.1 runs on this
machine, each time with the same reading — the window did not move at all across three injected gestures —
and the receiver was not captured then. The same file passes that step today, twice, source tree and EXE, so
those readings were the machine's and not the file's. What is measured about that class of failure: with two
Bop copies holding the same 64px spot the machine handed a +120,+90 drag to exactly one of them and the
other read exactly that zero
([bubble-spot-contention-021.json](docs/evidence/desktop-portable/bubble-spot-contention-021.json)); a copy
this run did not start is now named before the drag runs (see `ok other-bops` in
[live-check-021-other-copy.json](docs/evidence/desktop-portable/live-check-021-other-copy.json)); and a drag
that does not move reports the class, title, rectangle, PID and process of the window that owns the point
along with a picture of the desktop ([`desktop/tools/window-at.ps1`](desktop/tools/window-at.ps1)). A leftover
copy is what an interrupted run leaves behind: killing a portable EXE's launcher does not stop the unpacked
app, which is why the check now kills its own app by DevTools port — through
[`desktop/tools/bop-processes.ps1`](desktop/tools/bop-processes.ps1) — and reports `cleanup` in its result.

**Not verified anywhere, and not claimed:** a real signed-in service account in either app, real incoming
provider messages, per-service DOM selectors (every space is still driven by the tab title, which cannot
tell a muted chat from an active one), screen-off or Doze delivery on a real phone, OEM-specific
auto-start behaviour, audible sound, and multi-monitor or scaled-display dragging. The desktop and Android
artifacts are unsigned. Both desktop downloads are unsigned and neither is code-signed; the installer is
built from the same source as the portable file.

## Build from source

Needs Node.js and, for the Android app, a JDK and the Android SDK.

```bash
# Desktop (Electron) — Windows x64
cd desktop
npm ci
npm test                                       # the unit suite (1167 subtests at 0.3.0)
npm run smoke                                  # the functional smoke against the source (51 steps at 0.3.0)
npm run dist:portable                          # -> dist-portable-final/Bop-<version>-portable.exe, one file
npm run dist                                   # -> dist/Bop-<version>-portable.exe and Bop-<version>-setup.exe
npm run smoke:live                             # live check against the source tree
```

A **release** build ignores every verification flag (`--bop-smoke`, `--bop-monitor-smoke`,
`--bop-retry-smoke`, `--bop-live-check`, `--bop-out`) on purpose and ships no harness, so the
EXE-driven checks (`npm run smoke:live:exe`, `tools/startup-check.ps1`) only work against the source
tree. What is checked on a release build instead: it launches, its packaged file list contains no
harness, and its settings stay sealed — see [docs/verification.md](docs/verification.md).

```bash
# Android
export JAVA_HOME='/c/Program Files/Android/Android Studio/jbr'   # Git Bash / Android Studio JBR
./gradlew :app:assembleDebug :app:assembleRelease :app:testDebugUnitTest :live:testDebugUnitTest --console=plain
```

```bash
# Website — static HTML/CSS/JS, no framework
cd website
npm ci
npm run dev                                        # http://127.0.0.1:4173
npm run build                                      # -> website/dist, validated
npm test                                           # build, badge rules, budgets
npm run check:browser                              # real Chrome: layout, demo, dialog, contrast
SITE_URL=https://your.domain npm run build         # canonical URL, absolute og:image, sitemap
```

The site explains the product rather than restating the README: the switching problem, what a space
is, an interactive model of the bubble's badge rules (labelled a simulation), the app's real
limitations, and links to the four `v0.3.0` release assets. Every screenshot is a real capture from
`docs/`; no store link, licence or signed build is invented. See [website/README.md](website/README.md).

For release signing, copy [keystore.properties.example](keystore.properties.example) to the ignored
`keystore.properties` and fill in your upload-key settings. The release build publishes under
`com.twoaccmess.hub` by default; override `publishApplicationId` with your own reverse-domain ID before a
first store publication. The Android build ships **English only** on purpose
(`androidResources { localeFilters += listOf("en") }`), which also drops 130 KB of library translations.

**Updating an installed copy instead of installing a second app** takes two things Android checks
separately: the same application id *and* the same signature. A release signed with `keystore.properties`
has neither — it is a different app by design (store-safe id, upload key). To sideload an update over an
existing install built from this machine, build with the original id and sign with the debug key the
install was made with:

```bash
./gradlew :app:assembleRelease -PpublishApplicationId=com.example.twoaccmess
apksigner sign --ks ~/.android/debug.keystore --ks-pass pass:android \
  --ks-key-alias androiddebugkey --key-pass pass:android \
  --out app/build/outputs/apk/release/Bop-update.apk app/build/outputs/apk/release/app-release.apk
```

Installing that one upgrades the app in place and keeps every signed-in web session; installing the
store-id build alongside it just creates a second, empty Bop. The identity the installed copy actually
uses (id, debug-key certificate fingerprint, versionCode rule) is recorded in
[docs/decisions.md](docs/decisions.md); the installer must say "Update", never "Install".

## Repository layout

| Path | What is in it |
| --- | --- |
| [`desktop/`](desktop) | The Electron app: main process, renderer, its 136 unit tests and the check tools |
| [`app/`](app) | The Android app (Kotlin, Compose) |
| [`docs/`](docs) | Behaviour, limits and the verification log — including [PRIVACY.md](docs/PRIVACY.md) |
| [`docs/evidence/`](docs/evidence) | Raw output behind every claim: smoke reports, live-check reports, captures |
| [`website/`](website) | The product site: one static page, a zero-dependency build, site tests and Chrome checks |
| [`experiments/`](experiments) | Standalone probes and lab rooms, none of them part of either app |
| [`tools/notifier-fixture/`](tools/notifier-fixture) | A standalone verification app that installs as `com.whatsapp` so the Android alert path can be exercised on an emulator without a real account. Not part of any release |
| [`assets/`](assets) | Icon and avatar |

## Documentation

- [Desktop behaviour, releases and limits](docs/desktop.md)
- [November 2026 reliability round: findings, fixes, evidence and limits](docs/reliability-2026-11.md)
- [October 2026 audit: findings, fixes, measurements and remaining limits](docs/major-update-audit.md)
- [What was verified, and what was not](docs/verification.md)
- [Privacy policy](docs/PRIVACY.md)
- [Monitoring mechanisms and measured limits](docs/monitoring.md)
- [The unread scan core](docs/scanning.md)
- [Setup and acceptance](docs/mvp-setup.md)
- [Launch and upload copy](docs/launch/README.md)
- Machine-readable release checks: [docs/desktop-release-verification.json](docs/desktop-release-verification.json)

## Licence

**MIT** — see [LICENSE](LICENSE). Copyright (c) 2026 Huynh Thien An Nguyen. That covers this source tree
and the builds made from it; it does not cover the names, content or services of the platforms Bop can
sign into. Before publishing a build of your own, still review the Play Store / SmartScreen requirements,
signing and policy notes above.
