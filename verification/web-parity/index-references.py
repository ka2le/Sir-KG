from pathlib import Path
import json,hashlib,shutil,struct
ROOT=Path(__file__).resolve().parents[2]
REF=Path('E:/Codex/App UI Reference/sir-kg')
BUILD=REF/'2026-12-04-0.1.0-parity'
assert REF.resolve()==Path('E:/Codex/App UI Reference/sir-kg').resolve()
for name in ['workouts','workout-editor','weight-keypad','fullscreen-keypad','exercise-chooser','exercise-menu','active-session','session-menu','reps-compact','session-desktop','history','history-menu','exercise-records']:
    dest=BUILD/'web/after'/f'{name}.png'
    if dest.exists():raise RuntimeError('Refusing to overwrite '+str(dest))
    shutil.copyfile(ROOT/'web/test-results/parity-after'/f'{name}.png',dest)
for name in ['source-provenance.json','device-provenance.txt']:
    shutil.copyfile(ROOT/'verification/web-parity'/name,BUILD/name)
manifest=[]
for p in sorted(BUILD.rglob('*.png')):
    b=p.read_bytes();w,h=struct.unpack('>II',b[16:24]);manifest.append({'file':p.relative_to(BUILD).as_posix(),'width':w,'height':h,'sha256':hashlib.sha256(b).hexdigest()})
(BUILD/'image-manifest.json').write_text(json.dumps(manifest,indent=2),encoding='utf-8')
android=[
('01-workouts','Home: card starts training, pen prepares, plus creates.'),
('02b-workout-editor-settled','Preparation: direct title and set plates, connected amber superset rail.'),
('03-weight-keypad','Actual weight tape and number pad; 42,5 entered with digits/comma; followers update.'),
('04-reps-keypad','Rep plate selected before popup paint; subsequent rep keypad entry was exercised. This is NOT a reps-popup reference.'),
('05b-exercise-menu-settled','Exercise settings: supersets, replacement, records, removal.'),
('06-superset-selection','Source and partner link controls; actual unlink/relink was exercised.'),
('07b-exercise-chooser-settled','Full-page selection catalogue with Manual sort, selected checks, Done and search.'),
('08-active-session-rest','Completed first set, personal-best medal, rest chip, progress lights, remaining set outlines.'),
('09-session-menu','Workout settings: print-friendly PDF, Rest timer and Cancel session.'),
('10-continue-session','Home with running-session continuation above the tabs.'),
('11b-history-settled','Completed/partial history, weekly starts, best sets, duration and lifted weight.'),
('12b-history-export-menu-settled','Native History options with PDF/CSV export placement.'),
('13b-exercise-catalogue-settled','Manual catalogue order, equipment glyphs and body-part metadata.'),
('14b-exercise-records-settled','Direct exercise properties, records, medals and per-set history.'),
('15-native-swipe-delete','One real horizontal set swipe; local Set removed / Undo snackbar.'),
('16-native-swipe-undo','The removed set restored by the actual Undo action.')]
lines=['# Sir KG — reusable Android UI references','',
'Current Android truth, captured **4 December 2026, 10:49–10:54 Europe/Budapest**, for matching the existing static website and future portfolio/project reuse. Web comparisons are evidence of the website, never Android truth. No Portfolio files were edited or published.','',
'## Provenance','',
'- Android source: `E:/Codex/Training App`, Git comparison `60e42f3`; its original web runtime matches deployed `82d54d4`. Android has pre-existing uncommitted changes in App.kt, Model.kt, Store.kt, Theme.kt and export/build/test files. This task did not modify those files. Relevant file hashes/timestamps are in [source provenance](2026-12-04-0.1.0-parity/source-provenance.json).',
'- Package `dev.kalle.training`, version **0.1.0 (1)**, current debug APK built after the UI sources. Installed snapshot SHA256: `042f1f02e0260d91ecf7874b967fade251bc7e4480de2cc87b8ea05513865568`. No APK is stored in this reference library or published website.',
'- Task-owned AVD `SirKgWebParity`, serial `emulator-5632`, Android 36 / Google APIs x86_64, emulator 37.2.12, WHPX and software graphics. **1080×2400 PNG originals**, density **420**, portrait, font scale **1.0**, dark theme, timezone Europe/Budapest. [Observed device settings](2026-12-04-0.1.0-parity/device-provenance.txt).',
'- Fixture: locally generated generic **Upper A**, **Bench press**, **Row**, 40/18 kg × 8, one earlier completed session. Actual interactions entered 42,5 kg and 10 reps in preparation, then completed 42,5 kg × 8 in a partial session. No account, personal training records, note content, credentials, notification contents or private device was used.',
'- Source/callers inspected: App.kt Home/WorkoutCard/WorkoutScreen/Chooser; Editors.kt ExerciseCard/Trailing/SetLine/ValueCell/ExercisePage; Ruler.kt ValueTape/NumberPad; Theme.kt Tool/PrimaryBar/Pills/TabBar; Reorder.kt, Model.kt and Store.kt.',
'- Browser: task-owned fresh Playwright Chromium contexts, 412×915 portrait, 360×800 compact and 1100×700 desktop, scale factor 1. No personal browser profile or tabs. Fullscreen screenshot shows actual Fullscreen API entry.',
'- [Image dimensions and SHA256 manifest](2026-12-04-0.1.0-parity/image-manifest.json). Original PNGs are unedited. There are no crops, contact sheets or fabricated UI images.','',
'## Android inventory','',
'Selected captures below are suitable for portfolio demonstrations of the stated state. The rep-selection image is suitable only when described accurately, not as the rep popup. App artwork belongs to this project; the bundled Instrument Sans / IBM Plex Mono fonts retain their SIL Open Font Licenses. There are no third-party photos or private content in the fixture.','',
'| Original PNG | Actual screen/state |','| --- | --- |']
for name,description in android:lines.append(f'| [{name}](2026-12-04-0.1.0-parity/android/{name}.png) | {description} |')
lines += ['', '## Acquisition frames retained for traceability','',
'The early [02-workout-editor](2026-12-04-0.1.0-parity/android/02-workout-editor.png) duplicates the home frame before the editor painted; use **02b**. Early [05-exercise-menu](2026-12-04-0.1.0-parity/android/05-exercise-menu.png) shows preparation before the menu painted; use **05b**. These two are not portfolio references for their filenames. The other first-pass frames are retained in android/; prefer the selected settled b variants when present. Do not overwrite or silently relabel originals.','',
'## Web comparison inventory','',
'Before: [workouts](2026-12-04-0.1.0-parity/web/before/workouts.png), [editor](2026-12-04-0.1.0-parity/web/before/workout-editor.png), rendered from unchanged Git `60e42f3` (same runtime as deployed `82d54d4`).','',
'| After PNG | Website state |','| --- | --- |']
for p in sorted((BUILD/'web/after').glob('*.png')):lines.append(f'| [{p.stem}](2026-12-04-0.1.0-parity/web/after/{p.name}) | {p.stem.replace("-"," ")} |')
lines += ['', '## Reproduction and checked interactions','',
'1. Acquire the shared OS FileStream lease `.emulator-capture.lock` before any boot/input. The task helper is `E:/Codex/Training App/verification/web-parity/lease.ps1`. It holds FileShare.None throughout the owned session and stops its emulator in finally. The actual session ended with `CAPTURE_LEASE_RELEASED` at 10:54. Never operate another serial or wipe another AVD.',
'2. Generate synthetic data with `node web/tests/parity-fixture.mjs verification/web-parity/fixture.json`. Install the current debug APK on the dedicated serial and place the fixture only in that task-owned app data via native.py. No Android app source edits are required.',
'3. From Workouts, pen → preparation → weight plate → digits 4,2,comma,5; select reps and enter 10; Back. Open exercise settings, choose Superset, unlink/relink Row and finish selection. Open Add exercise/Done.',
'4. Start from the workout, enter 42,5 kg in the live first set, complete it, observe rest/progress; Back to home and Continue; End & keep partial returns to History. Inspect History exports and exercise records. Exercise a horizontal set swipe and local Undo in preparation.',
'5. `capture-session.py` exercised the first flow and asserted the resulting stored native session. `capture-settled.py` waited for settled menu/editor frames and verified swipe/Undo restoration. For a future capture, use a NEW dated/versioned output directory: these scripts refuse to overwrite existing originals.',
'6. Website: `npm run serve` in web starts only the Sir KG preview on `http://127.0.0.1:47132/Sir-KG/`. Tests parity.mjs, creation.mjs, recovery.mjs, alignment.mjs, cleanup.mjs, back.mjs and layout.mjs use isolated contexts. Native/web comparison informed final shapes, rails, field proportions, number pad, glyphs, menu placement and home-only navigation.','',
'## Limits','',
'This is representative workflow evidence, not an exhaustive native audit or pixel-identity claim across OS rendering engines. Android haptics, system bars/keyboard chrome and export destination selection are platform-specific. A separate fully painted native reps-popup PNG was not retained: the real rep-pad interaction and stored values were checked, while 04 shows the selected rep plate. Physical phone/Safari behavior and physical touch hold/autoscroll boundaries were not verified. Headless Chromium verified real fullscreen entry/action exit and browser-driven API exit; native browser Escape handling was not independently device-tested. Static Pages still has browser-local storage, no automatic Android sync and no service-worker offline cache.']
(REF/'README.md').write_text('\n'.join(lines)+'\n',encoding='utf-8')
print('Saved indexed reference set:',REF/'README.md',len(manifest),'PNG originals/comparisons')
