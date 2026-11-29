# Training app — build brief

Build a complete native Android app in this folder. The user asked for these two apps to start inside `E:/Codex/AIChat` and later move to separate projects. This project must build independently, with its own Gradle wrapper, app ID, signing key and APK; no runtime/source dependency on its parent or sibling.

## User requirements

- The opening screen is prepared **Workouts**. A workout is an ordered collection of exercise occurrences with weight and reps per set. Show exercise names in each overview entry. Tapping a workout starts it immediately. Support creating and editing workouts.
- Running a workout is one scrollable list of full-width exercise cards. Each set is a row: a narrow previous/history column, current weight, current reps, then a large checkbox. If the default matches what the user performed, one press of the check is sufficient.
- Use last session's values as defaults when starting a prepared workout; preserve distinct per-set values. Make older exercise history easy to see and allow weight/reps to be changed directly per set.
- Adding an extra exercise during the workout must be easy. Adding another set must copy the weight/reps from the row directly above it. Exercise occurrences and sets have stable IDs; repeated exercises remain independent. Allow reordering in preparation, with accessible controls.
- An optional rest timer counts **up since the last completed set**. It is informational, never a countdown gate or something to dismiss before continuing. Survive background/recreation by saving timestamps; unchecking or editing historical sets must not reset rest time.
- Provide an **Exercises** overview/catalogue, selection from standard exercises, and creation of custom ones. Seed a useful set of classics: bicep curl, skull crusher, bench press, squat, deadlift, overhead press, row, lateral raise, pull-up, push-up, lunge, etc.
- Equipment tags: **Body weight**, **Dumbbell**, **Barbell**, **Other** (bands, machines, etc.). Body weight/Other still accept an added-weight or kg-equivalent value. Zero kg must be valid. Show units without forcing metadata entry. Permit decimal weight and preserve incomplete input while typing.
- A **History** tab shows what was trained and when, newest first. Open a session to edit it using the same exercise/set rows. From that view, **Train again** starts a fresh session of that session's exact version: order, exercise identities/names and set values. Editing a template must not rewrite old sessions. Keep completed and partial sessions distinguishable.
- Clicking an exercise while training and opening it from Exercises must expose personal bests and dated set history. Each exercise has three independently calculated PBs, potentially from different sets:
  1. Highest weight, with higher reps at the same weight breaking ties.
  2. Highest weight × reps for a single set.
  3. Estimated 1RM using a documented formula, e.g. Epley; show that it is an estimate. A single-rep set should estimate its actual load.
- Only valid completed sets contribute to records; historical edits must update them. A new PB should be recognized while completing a set. Examples: 8 kg × 35 reps may win volume while 18 kg × 4 wins heaviest; 18 kg × 5 replaces the heaviest record at that weight.
- Large, easy-to-hit controls, borrowing the practical repeated-use flow of Discgolf. Autosave edits and active progress; restore after process death. Keep search, scroll and drafts. Avoid silent loss/replacement of an active workout when starting something else.

## Design and actual reference code

The user explicitly invoked `C:/Users/kallek/.codex/skills/create-new-ui/SKILL.md` and `C:/Users/kallek/.codex/skills/kalles-ui-design-pattern/SKILL.md`. Read both. Standalone apps have no host alignment stage. Independent cleanup is required by create-new-ui; the parent agent will arrange that stage after your implementation, so do not spawn another pipeline or reviewer yourself.

Use a slight Sir Knote influence: its night-green/charcoal surfaces, restrained mint, Instrument Sans and IBM Plex Mono, hairlines and modest corner radii. Fonts and their licenses are already copied locally. Derive this app's own useful identity. The primary work is exercise content, set values and completion, not decorative dashboard panels. Keep controls legible at compact width/larger font sizes and accessible. Ordinary values edit where shown; new objects inherit their context and focus the useful next field; local edits save without Save/Cancel. Local deletion has Undo rather than confirmation.

Read the closest **working** code rather than relying on screenshots:

- `E:/Codex/Discgolf Score Keeper/README.md`
- `.../app/src/main/java/dev/kalle/discgolf/App.kt`: overview tabs, preserved list states, local deletion/Undo, active item handling.
- `.../RoundScreen.kt`: large repeated scoring controls and shared scorecard interaction; `Model.kt`: snapshot/history semantics.
- `.../ScoreStore.kt`: AtomicFile persistence, retaining unreadable data and providing recovery instead of overwriting it.
- `.../Theme.kt`: real touch/accessibility behavior; transfer interaction reasoning, not its discgolf branding.
- `E:/Codex/Book Reader/app/src/main/java/dev/kalle/leaf/BooksToGet.kt`: direct row editing, context inheritance, focus, stable IDs, reorder and local Undo.
- `E:/Codex/Book Reader/README.md`: newest collection/current-object behavior and persistent browsing state.
- `E:/Codex/AIChat/app/src/main/java/` contains Sir Knote; `README.md` describes its current UI contracts. Read only the relevant design/components.

## Skeleton and build

The scaffold has Android 9+ (minSdk 28), target/compile 36, AGP 8.13.2, Kotlin/Compose plugin 2.2.21, Compose BOM 2025.10.00, app ID `dev.kalle.training`, separate launcher glyph, copied fonts and license files, Gradle wrapper, build/install scripts. MainActivity and app implementation still need to be built. Dependencies match the existing local Android apps.

Run `./build.ps1` from this folder. It finds the existing JDK/cache, generates this app's own key, runs focused JVM checks and assembles debug/release, then writes `dist/Training.apk`. Keep that key for update compatibility. Do not reuse another app's signing identity. `./install.ps1 -Device SERIAL` installs explicitly to that device.

This computer has JDK `E:/Codex/BedtimePlayer/.tools/jdk/jdk-21.0.12.1+1`, Gradle cache `E:/Codex/BedtimePlayer/.tools/gradle-home`, SDK `C:/Users/kallek/AppData/Local/Android/Sdk`, adb under its `platform-tools`, and an available `emulator-5554`. Re-check device identity before installing. Use only an isolated emulator for fixture data; do not install/reset a physical phone unless instructed.

Use meaningful focused model tests for default inheritance, duplicate occurrence identity, history snapshots, PB ties/edits and persistence round-trips. Inspect/render the actual ordinary workflows on emulator, including compact and keyboard behavior, and test representative interactions. Do not multiply test suites just for coverage. Existing custom native instrumentation examples are in Discgolf's `app/src/androidTest/.../RoundChecks.kt` and avoid requiring extra dependencies. Record verified results and limitations in `VERIFICATION.md`, and write an accurate `README.md` with build, run and behavior instructions.

Allowed edits: this folder. Reading reference projects is allowed; do not change their apps or user data. The parent coordinates the sibling calendar app and final cleanup. Deliver changed paths, APK, checks, limitations and anything the cleanup stage needs.
