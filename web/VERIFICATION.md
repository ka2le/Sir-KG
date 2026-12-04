# Sir KG Android/web matching evidence

Checked 4 December 2026. Runtime remains static GitHub Pages at https://ka2le.github.io/Sir-KG/.

## Current Android truth

Installed the current debug APK, package `dev.kalle.training`, version 0.1.0 (1), SHA256 `042f1f02e0260d91ecf7874b967fade251bc7e4480de2cc87b8ea05513865568`. The APK was built after the relevant UI sources. Source hashes remained unchanged through capture. Pre-existing dirty Android/export work was read and preserved, never staged by this task.

The task-owned Android 36 emulator used 1080×2400, density420, portrait, font scale1.0, dark theme and Europe/Budapest. A real OS FileStream with FileShare.None serialized the entire boot/input/capture session. It was stopped and the lease released at10:54 before final web refinement.

Actual native interactions covered workout preparation, weight/comma and rep keypad entry, untouched-set propagation, superset unlink/relink, catalogue selection, live completion/rest/progress, Back/home continuation, finish-to-history, export menus, exercise records and a horizontal set swipe with Undo. Stored session and restoration assertions passed. Screenshots are actual unedited render captures, not recreated mockups.

[Durable inventory and provenance](<E:/Codex/App UI Reference/sir-kg/README.md>) contains 23 Android acquisition/settled originals plus web before/after PNGs. Two early transition frames are explicitly excluded as references for their filenames. The native rep-selection image precedes popup paint; the rep keypad interaction was exercised, but a separate fully painted native reps-popup image was not retained.

## Independent passes and owner comparison

A new alignment agent implemented hold/drag reordering, edge scrolling, native swipe deletion/Undo, chooser/editor scroll restoration, source/partner superset controls, and menu stacking. A different new cleanup agent implemented native header columns, tape lower-end indexing, LAST/PB marks, off-step retention and repeated contextual creation. Both performed focused isolated-browser checks and reported the then-pending native capture honestly. Neither operated a personal browser or started further reviewers.

The owner inspected the current emulator/reference states and final web rendering. Final corrections matched native plus plates, HUD rules, linked rails, column proportions, number pad/tape sizing, outline/filled checks, medals, equipment/clock glyphs, history notation and the local timed Undo snackbar. Browser Back now follows the existing toolbar/Android Back flow without losing drafts or scroll. Enter finishes title/search editing.

## Checks

- 12 existing model checks passed: follower protection/history position, independent snapshots, Train again, supersets, checked-only records, JSON compatibility/validation, safe IDs, and Android-compatible CSV.
- `tests/parity.mjs`: home-only tabs, tappable workout/pen flow, full-page chooser, direct keypad/decimal propagation, active rest/reload/continue, finish/history/records, CSV and JSON roundtrip, compact-to-wide state retention, no page errors.
- `tests/alignment.mjs`: source/partner toggles, short/full swipe and Undo, held-card reorder, keyboard deletion, contextual creation and independent chooser/editor scroll.
- `tests/cleanup.mjs`: long-name native columns, LAST/PB marks, off-step values, zero/rep lower end, local tape Delete/Undo, consecutive custom creation, compact/wide/reload.
- `tests/back.mjs`: browser and toolbar Back through drafts, chooser, contextual creation, keypad dismissal and reload.
- `tests/creation.mjs` and `tests/recovery.mjs`: inherited custom names/properties, repeated entry, malformed book preservation, blocked mutations, failed-write retry, held-pointer discovery and injected fullscreen denial/unsupported responses.
- `tests/layout.mjs`: keypad fits412/360/1100px with native edge inset; completion glyph remains visible.
- Fullscreen success checks assert actual `document.fullscreenElement`, action-based exit and external API exit, state labels, keyboard activation, retained open editor, data and scroll. Rejection is not counted as successful entry. Browser security was unchanged.

All browser work used task-owned fresh Playwright Chromium contexts. The preview port47132 and original-version temporary port47173 were separate from personal browsers. The Pages runtime allowlist excludes tests, fixtures, Android files/APKs, captures, dependencies and diagnostic artifacts.

## Material limits

Representative workflow evidence is not an exhaustive audit or pixel-identity claim across OS rendering engines. Android haptics, system bars/keyboard chrome and export destination selection remain platform-specific. Physical phone/Safari behavior, native browser Escape handling, and physical touch hold/autoscroll boundaries were not independently device-tested. Browser-driven API exit verified the same fullscreen state listener. Print uses the browser destination dialog and pagination.

Existing browser-local data and portable imports/exports remain intact. No backend, account project, proxy, daemon, paid hosting, automatic phone sync or service-worker offline cache was added. See the durable inventory for the final publication revision and live verification record.
