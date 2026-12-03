# Decisions log

Product and engineering decisions taken while working on this repository, with the reasoning and what
would change the answer. Newest last.

## 2026-11-23 — Desktop: which Electron the app runs on

The app runs **Electron 45.4.1, pinned exactly** (Chromium 156, Node 24.22.3). Chromium *is* the
security boundary here — every web account runs inside it — and the supported window is the release
train, not a version from which the window has passed. The pin is exact rather than a range because
"a new major appears" is an event a maintainer should see, not one that should arrive silently.
Choreographer, the Electron-free screenshot oracle, is version-agnostic and stays.
*Changed by:* an Electron or Chromium advisory against 156, or 45 leaving the supported window.

## 2026-11-23 — Which page titles wake the desktop

`social` and `mail` titles feed title monitoring; `ai` titles do not, because the AI tool has no
unread badge and the desktop would be woken for nothing. This matches the Android behavior
(`MessengerWebActivity` reports both kinds); before this round the desktop only looked at `social`.
*Changed by:* a mail kind that stops carrying unread state in the title, or an AI kind that starts.

## 2026-11-23 — What a watch actually reads

An empty or dead selector falls back to the whole page text, capped at 20 000 characters, and phrase
matching is case-insensitive against the title plus that text. The narrow reading ("only inside a
matching selector") is the safer theory, but changing it would silence every quiet watch that already
exists and teach people that saved filters have an expiry date. The semantics are documented in the
Edit dialog, the Guide and the README, and are pinned by tests instead.
*Changed by:* evidence that the wide read causes the false alarms it was suspected of.

## 2026-11-23 — The notes server is a local citizen

The LAN notes listener binds loopback plus this machine's private interfaces — never `0.0.0.0`, and a
public bind is refused — and accepts a bounded number of connections per peer and in total. The wire
protocol is unchanged, so the Android client needs no change. Windows may show a firewall prompt the
first time; the README and `docs/PRIVACY.md` say so rather than leaving users to meet it alone.
*Changed by:* nothing foreseeable; this is the shape the feature should have had from the start.

## 2026-11-23 — Verification tooling is not part of the product

The source tree can run smoke, monitor and retry harnesses through `--bop-*` flags; a packaged build
cannot — the flags are ignored with a log line, the harness files are not in the release set, and the
settings codec refuses to write plaintext while packaged. A build people install should not carry
test machinery that speaks to `shell` and captures windows.
*Changed by:* a product decision to ship a diagnostic mode on purpose, which would need its own
review.

## 2026-11-23 — Where `experiments/**/evidence` should live — deferred

19 MB of lab captures live in `experiments/bubble-waitroom/evidence/`, tracked in git and therefore
also in history. The plan is in `docs/proposal-evidence-storage.md`: publish the captures as a release
asset, link them from the folder, stop the next lab run from re-adding 10 MB, and leave history alone
until a coordinated rewrite is worth it. **Not done in this session** — moving or rewriting anything
here would break the audit baseline and the commit hashes quoted in the evidence.
*Changed by:* the decision to actually do step 1 of that plan.

## 2026-11-23 — Splitting `main.js` — deferred with its measured plan

`docs/proposal-mainjs-split.md`. Every region of the 3 660-line file closes over module-level state
(16 to 84 symbols, up to 15 of them mutable and reassigned behind the region's back), so the file
split cannot honestly precede the context seam. The plan is ordered so each step is provable by the
51-step smoke and the suite: seam, rest cycle, watcher runner, windows, IPC, and finally the smoke
runner out of the product file. **Not done in this session** — a rushed extraction is exactly how a
"pure refactor" stops being one.
*Changed by:* a session that can run both verifications on both sides of every step.

## 2026-11-23 — Auto-update and signing — proposal only

`docs/proposal-update-signing.md`. Signing first, then `electron-updater` on GitHub Releases, portable
users get a link not an update, and the privacy text gains the update check in the same commit as the
code. Not implemented: adding the first runtime dependency to the desktop app is a product decision.
## 2026-11-29 — Parallel app spaces, and what "parallel" means per platform

An app space is a whole Bop of its own — spaces, logins, notes, settings — beside the others, and a
plain launch goes straight into the last one used. The isolation is structural on both builds: on
desktop each app space is its own `userData` directory (the Main one *is* the existing profile, so an
upgrade keeps every login), which also makes Electron's per-`userData` single-instance lock mean
"one running instance **per app space**" — so two app spaces run side by side for free while a second
launch of the same one still hands over to the running copy. On Android the same rule is a storage
namespace (`work_messenger_a` beside `messenger_a`, per-app-space settings and index files), but the
phone *switches* between app spaces instead of running two, because a slot's WebView storage suffix is
fixed when its process starts and the manifest names each slot's process. A switch therefore closes
every web process and any open dynamic slot first — a stale slot must never serve one app space's page
out of another's cookie jar. The registry shared between app spaces carries ids, names and the active
id, and nothing else.
*Changed by:* a reason to run two whole Bops at once on a phone, which would need per-app-space process
names in the manifest and is a different app.

## 2026-11-29 — The memory and disk budgets came down, with a one-time repair

Default live pages 3 → 2 and default HTTP-cache budget 512 → 256 MiB. The measured basis is the one
already in this log and in [desktop.md](desktop.md): each sleeping page returns roughly 90 MB and one
process, and cache bytes are re-downloadable while cookies and logins are not. Both numbers stay user
choices (2/3/5/8/all; 128–1024 MiB), and both carry the old default in every settings file written
before today — a default, not a choice — so those files are repaired once to the new number and keep
whatever the owner picks from then on. The smoke harness raises the page budget for its own four
fixture pages, the same knob a user turns; the defaults are pinned in tests instead.
*Changed by:* a machine where 190 MB matters less than three pages listening, which is one Settings
click away and needs no code change.

## 2026-11-29 — A closed web space on Android gives its process back

`MessengerWebActivity.onDestroy` kills its own process when the screen is finishing and the process is
one of the slot processes. The browser lived only in that process, and leaving it behind kept tens of
MB of renderer and engine state cached until Android got around to reclaiming it. A configuration
change (`isFinishing` false) keeps the process for the rebuilt screen, dynamic slots share the hub's
process and are never in the list, and nothing is lost: the cookies and the saved login are on disk in
that slot's profile, and reopening is a page load. The desktop side of the same idea is the open pane
being marked invisible while the hub sits in the tray: it stops compositing, reports itself hidden —
which is the state a chat page notifies from — and repaints on restore.
*Changed by:* evidence that reopening a closed space costs more than the RAM it saves, which the
measurements in [desktop.md](desktop.md) would then have to show.

## 2026-11-29 — The caches that actually ate the disk, and what now bounds them

A real profile measured 1.9 GB: 1 153 MB of engine caches (V8 code cache alone 1 088 MB, 302 MB in one
space) and 771 MB of disposable page caches, of which one space held 277 MB of service-worker offline
caches. Nothing in the app could reach any of it before this round. Two bounds, both aimed at bytes
that are re-downloadable copies and nothing else:

1. **Engine caches are swept** — an allow-list of disposable directories (code cache, GPU/shader
   caches, blob store; on Android also the WebView HTTP-cache directory) with two rules per
   directory: nothing untouched for 14 days, and 64 MB at most, least-recently-used first. One sweep
   on the real profile freed 852 MB and left every cookie, note and setting in place. The
   allow-list is closed on purpose: a directory that is not named in it is never walked into, because
   guessing at engine layouts is how a sweep eats somebody's profile.
2. **The disposable-cache budget grew a second door.** It measured the HTTP cache; it now measures the
   service-worker caches with it and evicts both through the engine's own APIs until the aggregate
   fits — 256 MB by default. Deleting files under a running engine is how a cache index gets
   desynced, so the budget clears through `clearCache` / `clearStorageData({storages:['cachestorage']})`
   and the sweep only ever removes files the engine is not holding (locked files are skipped and
   retried at the next sweep).

Cookies, local storage, IndexedDB, Service Worker *registrations*, saved logins and everything Bop
writes stay outside both mechanisms, in code and in the Settings copy. The cost is stated in the same
place: a page compiles its scripts again the next time it opens.
*Changed by:* evidence that any of these bytes turn out to be load-bearing, which the measurements in
[desktop.md](desktop.md) would then have to show.

## 2026-11-29 — Spellcheck stays where words are typed

`spellcheck: false` on the hub's own surfaces — dashboard, bubble, space menu, reminder card — because
none of them is a place where prose is written and every spellcheck-enabled renderer pays for a
dictionary it never shows. Quick notes keeps it: that is the one surface with free text in it.
*Changed by:* a field in the hub where a user writes sentences and wants them checked.

## 2026-11-30 — The settings store is sealed through the async key store

Electron 45 deprecated the synchronous `safeStorage` spellings the stores were sealed with, and the
deprecation is a warning on every read and write until the API goes away in a release the project pins
exactly. The stores are now sealed with `encryptStringAsync` / `decryptStringAsync`, the OS key store is
asked once at start-up (`isAsyncEncryptionAvailable`) instead of on every operation, and a key rotation
reported by `shouldReEncrypt` is followed instead of ignored. Because sealing is async, saves are
serialised through one queue — two writes can never interleave in one file — and the quit path waits for
the last write instead of firing it and hoping: a quit must never leave the settings one save behind the
state the user just saw. Four call sites that branched on the old synchronous true/false now await the
same answer, and the note-sync server acknowledges a merged collection only after that await succeeds.
*Changed by:* Electron removing the sync API without the project moving, or evidence that a queued write
loses a save the synchronous one kept.

## 2026-11-30 — The phone's notices cross to the desktop tray

A resting desktop page learns about messages at its next check — up to seven minutes later, because
that is the retry ladder the desktop lives on. The paired phone is already looking at the account and
already decided to notify, so its notice now crosses the same encrypted notes link (`action:"mirror"`)
and becomes the desktop's alert and OS notification. What crosses is the account label and the chat
count — `normalizeMirror` refuses anything else, so message text and sender names physically cannot
reach the desktop. A repeat of the same words is silenced by the same notify log that stops the web
pages ringing twice, and a silent update or a re-post is not news, so it is not mirrored. Both ends are
switchable: the Android hub has "Mirror notices to desktop", the desktop shows what arrived as "Phone ·
Account" alerts. It rides the notes pairing, so there is no second key, no second port and no second
threat model.
*Changed by:* the desktop pages learning to receive push (they cannot today), or a measured problem
with mirroring counts across the link.

## 2026-11-30 — Updates are a link until the builds are signed

Settings → Updates exists now, and it does the honest half of `docs/proposal-update-signing.md`: it
checks the project's own GitHub release page every six hours and opens that page in the user's browser
when something is newer. It never downloads or replaces a binary. That is deliberate — an updater that
silently swaps an unsigned executable is the supply chain the security work refuses, and the proposal
itself orders signing first. The feed is input: a garbled tag is never "newer", and a release URL that is
not `https://github.com/...` is never opened (pinned in `parseRelease`, and every external link still
goes through the one validated hand-off the app has). `updatePlan` names the mode so the applying half
can slot in behind signing without changing these answers.
*Changed by:* the signing keys existing, at which point the installed build can become 'auto'.

## 2026-11-30 — One key brings the hub up; Ctrl+K jumps

A global shortcut (Ctrl+Alt+B / ⌘+Alt+B) shows or hides the hub from anywhere in the system, and Ctrl+K
inside the hub opens a typed jump list over every space. Both are the keys other tools already use for
these jobs, and both are settings: the global combo is registered only while the setting is on, and one
that another application owns is not fought over — the settings row says so instead of pretending.
*Changed by:* a conflicting use of either key showing up in practice.

## 2026-11-30 — The hub speaks Vietnamese and English

The language is a setting (`system`, `en`, `vi`), `system` following the operating system, and the
translation layer is gettext style in `src/i18n.js`: the English string is its own key, so a missing
translation is the original text and a half-done catalog cannot blank a screen. Vietnamese is complete
for the hub, the guide and the tray menus. Two lessons are pinned here because both bit during the work.
First, the catalog file runs as a plain script in the dashboard *and* as a module in the main process,
so it must be an IIFE: a top-level `function t` there collided with the renderer's own binding and the
SyntaxError silently killed `app.js` entirely — jsdom never saw it because eval isolates scope, and only
the real window did. Second, the smoke harnesses pin their language to English; a host with another
locale would otherwise change the words every assertion matches on.
*Changed by:* adding a language — which is one more object in the catalog and nothing else.

## 2026-11-30 — The smoke suites run in CI with machine-independent perf pins

The Electron smoke harnesses (54 real steps, and the monitor harness for notifications, persistence and
stop-really-stops) were commands a person had to remember to run; they are a CI job now, on Windows,
with their reports uploaded. Alongside them, `tools/perf-regression.js` enforces budgets that hold on
every machine — a message event never rewrites the note store, an idle monitor polls nothing, stopping
leaves nothing running, the settings store stays small — and deliberately does *not* pin wall-clock or
RAM, which flake on shared runners and teach nobody to trust the pin. The smoke reports print those
numbers; they are context, not verdicts.
*Changed by:* a budget in `perf-regression.js` proving wrong on a real machine, which is a test change
and a decision, not a CI tweak.

## 2026-11-30 — Nothing is kept after Bop closes, and the gauge is the disk

The user's ask was blunt: lighter on RAM, VRAM and disk, no lag, and **no cache kept at all**. What
followed was mostly measurement, and measurement kept finding the policy already written down was not
the policy on disk. On one real profile: 508 MB of engine caches, 510 MB of HTTP caches and 265 MB of
sites' offline stores — after two rounds of "bounded" caches. Three measured facts explain it:

1. **The engine's cache gauge lies.** `getCacheSize()` reported about 2 MB per space while the space's
   cache directory held hundreds, so the disk budget evicted nothing. A disk budget now measures the
   disk (`httpCacheDir` + the offline stores), with the API number only as a floor for bytes not yet
   flushed.
2. **One hung engine call froze the whole policy.** `clearStorageData({storages:['cachestorage']})` hung
   forever on that profile; the budget job awaited it and never finished, so every later check no-op'd
   behind the job that would never end. Every engine call is now bounded by a timeout — a hung call is
   one skipped step, not a frozen budget.
3. **Nothing cleared at quit.** With the two above fixed, the quit purge emptied the profile to zero
   (842 MB in one run). It runs in two doors: the engine's own APIs while the engine is up, and — at
   `will-quit`, engine stopped — the files themselves, including the HTTP cache and offline stores that
   are never file-touched while a session may run. Android's hub does the same on exit.

Around that, the defaults moved once more: live pages **2 → 1** (a watched space never sleeps, so
monitoring is untouched; the knob is 1, 2, 3, 5, 8, unlimited) and the cache budget **256 → 64 MB**,
both repaired once in old settings files exactly like every earlier default move, both pinned by tests.
The engine sweep runs hourly instead of daily. What all of this costs is said in the UI and here: a page
compiles its scripts and may fetch its bytes again the first time it opens in a new session. Cookies,
saved logins, local storage, IndexedDB, notes and settings are outside every step — and the test suite
pins the negative too: the sweep and the purge may only ever name directories that are re-creatable
accelerators.
*Changed by:* a measurement showing one of these bounds failing again, which is a test to add and a
number to re-measure, not a reason to keep a cache.

## 2026-11-30 — A verification run must leave what a real quit leaves

The smoke harnesses exit through `app.exit`, which skips `will-quit` — and they exit with their windows
open, so the engine still holds the cache files and every delete reads as "locked". The harness now
destroys its windows first (the exact state a real `will-quit` sees), purges, then exits. Verification
that leaves a different disk than the product is verification of something else.
*Changed by:* nothing; this one is a rule.

## 2026-12-02 — The phone's Bop is `com.example.twoaccmess`, debug-signed on this machine

Recorded on purpose after the first release build repeated the exact mistake its own comments warn
about: sideloading the store-id APK onto a phone that already had Bop created a **second, empty Bop**
instead of updating the one holding every signed-in web session. What the installed app actually is —
measured from the device, pinned here so no build has to guess again:

- **application id** `com.example.twoaccmess` — the debug id, kept exactly so updates land in place;
- **signature** — the debug key at `~/.android/debug.keystore` (`CN=Android Debug`, cert SHA-1
  `dfcf4e071c5c7893a99c03591708dd9cf3ed72ab`);
- **versionCode** at least the installed one (13 as of `2.2.1-bop`) — bump it per release.

Android treats id and signature as two separate gates. Same id with a different key does not update
either; it fails with a package conflict — and reinstalling to "fix" that throws the web sessions away,
which is the one thing this app exists to protect. So the recipe is fixed: build with
`-PpublishApplicationId=com.example.twoaccmess` and sign with the debug key above (the commands are in
[README](../README.md) under *Build from source*). The store build — `com.twoaccmess.hub`, signed with
`bop-release.jks` — is a different app **by design** and can never merge into the installed one; it is
for a store listing, never for the phone that already holds the sessions. CI publishes test reports and
never an APK, so no third signature is in circulation; if an install ever says "not installed" with a
conflict, the fix is a rebuild with the key above, never a reinstall.
*Changed by:* the day an app store becomes the distribution channel — then the store id and the upload
key become the installed truth and this entry is rewritten.

## 2026-12-02 — Bop 2.5.0 merges LiveQuad, and the grid is no longer TikTok-only

about: LiveQuad was its own app — a 2 × 2 grid for watching up to four TikTok lives at once. Bop 2.5.0
merges it into the Android app as the `:live` module ("Đa Live") and widens it in the same move: one grid
now mixes **TikTok, YouTube, Facebook** (official page WebView), **any other web page** (Instagram, Kick,
Twitch…) and **HLS/DASH** streams played natively with Media3. The platform is detected from the pasted
link; a manually picked type always wins afterwards. A second 2.5.0 feature stores email passwords
("két mật khẩu"): AES-256-GCM under an Android Keystore key that never leaves the phone, decrypted only on
a button press, never sent anywhere.

Decision: the merge is a **module, not a rewrite**. LiveQuad's architecture, its JVM tests and its rules
(no stream extraction, official pages only, one shared sign-in per platform) cross the boundary unchanged;
the hub reaches in through exactly one seam — the `LiveQuadActivity` intent — and `:live` depends on nothing
from `:app`. Platform knowledge that used to be TikTok-only is now a `PlatformAdapter` resolved per URL/tile,
and the pure-logic layers (validator, adapters, slot codec, view model) stay testable on the JVM. The vault
has no master key and no recovery channel by design: change phones and the entries cannot be decrypted —
that trade-off is stated in the UI and the README, not discovered later. The merged UI keeps LiveQuad's
Vietnamese strings as code literals (the `localeFilters += listOf("en")` rule only drops library
translations); the hub stays English — reconciling the two languages is a follow-up, not a 2.5.0 regression.

Verification: `:app` 986 and `:live` 54 JVM tests green (1040 total), `assembleDebug`, `assembleRelease` and
both androidTest compilations green. `Bop-2.5.0-update.apk` verified with apksigner + aapt2 as the in-place
update (id `com.example.twoaccmess`, debug cert SHA-1 `dfcf4e…`, versionCode 14) and `Bop-2.5.0-store.apk`
(id `com.twoaccmess.hub`, `CN=An Nguyen, OU=Bop`) as the store build. Real multi-live playback and the
on-device E2E suite still need a plugged-in phone.

*Changed by:* any future multi-tile or multi-platform feature — the module seam (`:live`) and the
per-URL `PlatformAdapter` are the pattern; do not move player code back into `:app`, and do not add a
master key to the vault without rewriting this entry.

## 2026-12-02 — The desktop gets the 2.5.0 twin: a four-pane live grid and the sealed vault

about: the phone's 2.5.0 gained the merged LiveQuad grid and the email password vault; the desktop build
ships the same two features under the same version instead of staying at 0.3.0. The grid is four
WebContentsViews laid over the Live page at rectangles the dashboard measures and sends — the split the
space panes already use: the dashboard owns where things are, main owns the panes. Maximising a tile is
a layout the page draws (one rectangle for the chosen tile, none for the rest), so main holds no zoom
state at all. The platform rules (detect, validate, label, sign-in page) are `live-platform.js`, a pure
port of the Android `:live` module's rules, pinned by unit tests; tiles start muted, and a saved list
comes back as slots only — nothing loads at launch until the user presses Start.

Decision: the vault seals each password with the same `safeStorage` key store that protects the settings.
The list the dashboard draws carries no password in any form; plaintext crosses the bridge only as the
answer to an explicit reveal, and when the key store is unavailable the vault refuses to save rather than
write a plaintext password. The no-cache guarantee needed no new work — live tiles are ordinary
`persist:live-*` partitions under the profile root the quit purge already walks (pinned: the sweep
descends to depth 8, the partitions sit at depth 2).

Verification: desktop 1228 tests green — 18 new on the platform rules, the grid state and the vault, plus
3 jsdom pins on the two pages — and SMOKE OK (54 steps) after the renderer changes. Both artifacts built:
`Bop-2.5.0-portable.exe` and `Bop-2.5.0-setup.exe`, still unsigned until a certificate exists (stated in
the README, not discovered at download). The jsdom bridge is what caught a real bug on the way: against a
snapshot without saved slots the add form declared all four tiles busy.

*Changed by:* any future desktop feature that draws panes — measure in the dashboard, place in main, and
keep any state both sides could hold in exactly one of them.
