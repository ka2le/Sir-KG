# Sir KG web

A static browser version of the Android strength-training log, deployed at **https://ka2le.github.io/Sir-KG/**. It needs no account, backend, proxy or external API. All runtime code, fonts and assets are served from this repository's Pages path.

## Outcome contract

Create reusable workouts from the real 14-exercise catalogue or custom entries, arrange exercises and supersets, train with editable weight/rep rows, reuse previous performance, resume interrupted training, and inspect history and calculated records. The user supplies training data; a fresh installation has no sample workouts or sessions. The Android app's `Model.kt`, `App.kt`, `Editors.kt`, `Store.kt`, `Theme.kt` and `docs/usage.md` are behavioral references.

The website retains the dark dashboard, sky-blue actions, Instrument Sans text and IBM Plex Mono training values. Desktop uses adjacent exercise cards; narrow windows stack them without recreating a session. Values edit directly and offer native text/numeric input plus a draggable stepped tape and keyboard arrows. It does not reproduce Android's haptic engine or custom numeric keypad.

The tape opens beside the active set without shifting later rows. Delete set is available there with Undo. Last-time values appear when an exercise has completed history; new exercises use the available width for weight and reps. In the workout chooser, Enter creates a custom exercise and keeps its name field ready for the next entry.

## Run and check

Requires Node 22 or newer for development; hosting requires only static files.

```sh
cd web
npm ci
npm test
npm run serve
# Open http://127.0.0.1:4173/Sir-KG/
npx playwright install chromium
npm run test:browser
npm run test:cleanup
npm run test:alignment
```

`npm test` checks the data contracts with Node's built-in runner and needs no install. Playwright is a development dependency, never shipped to the browser. The browser check uses an isolated context and fixture data created through the UI. Local test outputs go in ignored `test-results/`.

## Data and recovery

- `sir-kg.web.book.v1` stores the Android-compatible Codec version 1 book in localStorage. `sir-kg.web.view.v1` stores web navigation, search and incomplete custom-entry drafts. Other Pages projects' storage is untouched.
- JSON backup/import transfers catalogue, plans, snapshots, completion/manual-value state, active session and rest timestamp. Imports are validated and previewed before explicit replacement. Malformed imports leave the current book intact. Legacy Android saves default filled rows to manual.
- JSON output omits nullable optional keys as Android's Codec does; missing optional fields normalize on import. Identifier tokens are validated before they reach rendered controls. A malformed web view preference is ignored without blocking a valid training book.
- Android's currently accessible export formats are **CSV and PDF, not an app backup**. This site can read an accessible Android `training.json`, but Android has no public backup-import/export UI. There is no automatic phone or cross-device synchronization.
- CSV uses the Android export's 14-column order, quoted cells, UTF-8 BOM, ISO timestamps with local UTC offsets, checked/unchecked and incomplete rows, superset tags, and formula neutralization. CSV is for analysis, not a restorable backup.
- Print / save PDF creates a white print layout from a snapshot. Use the browser print dialog's Save as PDF destination. Pagination is browser-managed, unlike Android's native PDF writer.
- An unreadable stored book is preserved and editing is blocked; download the original file or retry opening. Failed writes leave the current edits in memory with Retry saving and JSON download. Changes in a second tab block further editing until the latest book is reloaded, avoiding silent overwrite.

Local browser storage can be cleared or evicted. Keep JSON backups. No service worker is registered, so no worker can claim another project's Pages path. A loaded page can continue training without network; a first visit or reload requires the static host. PWA installation and offline asset caching are omitted in this pass.

## Publishing

`.github/workflows/sir-kg-pages.yml` checks the model and uploads **only** `index.html`, `app.js`, `model.js`, `style.css` and `assets/` from this directory. It excludes Android source/builds, local data, dependencies and diagnostic artifacts. GitHub Pages must use GitHub Actions as its build source. All runtime URLs are relative; navigation uses local state and hash links, so repository subpaths work without a rewrite server.

Fullscreen is a visible button with a keyboard-accessible name and explanation under App options → How entry works. State follows the Fullscreen API, Esc exit and unsupported-browser responses. iPhone browser support varies; training remains available in the ordinary browser. No screen orientation lock is imposed.

Detail navigation retains the originating view and scroll position, including nested exercise/history exploration. Replacement uses eligible catalogue choices and Undo follows the replaced occurrence after reordering. Undoing removal restores the original superset partners. Historical records remain accessible after catalogue deletion.

Fonts retain the Android app's SIL Open Font Licenses in `assets/`.

