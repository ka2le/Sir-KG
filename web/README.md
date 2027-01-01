# Sir KG web

Static GitHub Pages version: **https://ka2le.github.io/Sir-KG/**.

The current Android app is the UI authority. Workouts start from their cards; the pen opens preparation. Tabs appear only at home. Add exercise opens the catalogue as its own screen. Custom creation inherits the search, edits the exercise directly, and Back attaches it to the originating workout. Set values use a local number pad and vertical stepped tape, with decimal comma/period and keyboard entry. Untouched sets follow edits; checked/manually touched rows remain protected.

## Run and verify

Node 22 or newer is sufficient. There are no runtime dependencies or services.

```sh
cd web
npm ci
npm run serve
# Task-owned preview: http://127.0.0.1:47132/Sir-KG/
npm test
npm run test:browser
node tests/creation.mjs
npm run test:recovery
npm run test:language
```

Browser checks use fresh isolated Playwright Chromium contexts, synthetic training, and the repository subpath. They never attach to a personal browser. `tests/parity-baseline.mjs` renders the unchanged Git comparison version on its own temporary port. Captures and generated artifacts stay in ignored `test-results/`.

## Native references and matching

Durable reusable references: [Sir KG reference inventory](<E:/Codex/App UI Reference/sir-kg/README.md>). This inventory separates original Android screenshots from web before/after comparisons and records APK/source provenance, device settings, fixture content and reproduction steps. Read it before using the images in a portfolio or another project. The Portfolio project is outside this task.

Working contracts come from `App.kt`, `Editors.kt`, `Ruler.kt`, `Theme.kt`, `Model.kt`, `Store.kt`, and their actual callers. Reference captures and bounded independent alignment/cleanup findings are recorded in [VERIFICATION.md](VERIFICATION.md).

The four-corners control at the top left of each screen toggles fullscreen. Hover/focus and a held pointer expose its name without entering fullscreen. Enter/tap activates it. Fullscreen state follows browser entry/exit. Unsupported/denied requests report their actual failure while preserving training. Browser security remains unchanged.

## Preferences

Choose **History → History options → App language** for English or Svenska, including when history is empty. English is the default. The separate local preference is stored in `sir-kg.web.language.v1`. It changes interface labels, dates, built-in exercise names, catalogue search and ordering, and print output. Custom exercise names, session snapshots, JSON backups and the CSV format stay intact.

During training, open **Workout options → Rest timer** to show or hide the elapsed time since the last completed set. The switch preserves the timestamp.

## Data and portability

- `sir-kg.web.book.v1` retains the Android-compatible Codec version 1 book in localStorage. `sir-kg.web.view.v1` retains navigation, search and drafts. Existing data requires no migration.
- History's existing export menu also keeps the previously supported Data & backups entry. JSON downloads preserve catalogue, workout plans, session snapshots, manual/completion state, active session and rest timestamp. Import validates and previews before explicit replacement; invalid imports leave the current book intact.
- Android currently exposes PDF/CSV, not public backup import/export. An accessible Android `training.json` can be imported here. There is no automatic phone or cross-browser sync.
- CSV follows Android's 14-column order, quoted cells, UTF-8 BOM, ISO timestamps with local UTC offsets, completion state, superset tags and formula neutralization. CSV is for analysis; JSON is the restorable backup.
- Print-friendly PDF uses the browser print dialog and its Save as PDF destination. Pagination is browser-managed.
- Unreadable stored training is preserved and blocks mutation. Failed writes retain edits in memory with Retry saving and JSON download. Changes in a second tab block overwrite until the latest book is reloaded.

Local browser storage can be cleared or evicted. Keep JSON backups. No backend, account project, proxy, daemon, paid hosting, service worker, automatic sync, or added native integration is used. A loaded page can continue training without network; a first visit/reload needs the static host. Native haptics, Android system bars, OS keyboard chrome and export destination selection remain platform-specific.

## Publishing

`.github/workflows/sir-kg-pages.yml` checks the model and publishes an explicit runtime allowlist: `index.html`, `app.js`, `model.js`, `style.css`, and `assets/`. It excludes Android source/builds, dependencies, captures, fixtures and diagnostic outputs. All URLs are relative and work below `/Sir-KG/`.

The existing repository has separate local application and sanitized publication histories. Publish only the owned web/workflow/documentation changes onto the existing Pages branch history; preserve unrelated dirty Android work. Never publish a whole dirty checkout.

Fonts retain Android's SIL Open Font Licenses in `assets/`.

## Logging sets in the browser

Choose **One set at a time** from a running workout’s menu for a compact view. The keypad switches between weight and reps on the same row. The next set follows the superset order and you can undo a check. Copying an earlier set preserves planned increases and has its own Undo. Write directly under an exercise to keep a comment with the session. The last earlier comment appears alongside your entry.
