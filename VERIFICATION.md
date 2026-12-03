# Verification — 29 November 2026

Independent implementation in this folder; parent/reference apps and real phone data were not modified. Independent cleanup is recorded below.

## Build and models

`verification/final-build-compact-fix.log` records the focused JVM tests plus debug and optimized release builds. Six JVM checks cover independent record winners/heaviest ties, single-rep 1RM, per-set defaults and duplicate occurrences, history/train-again snapshots, copied extra sets, invalid/unchecked exclusions, raw draft/timestamp JSON round-trips and refusing to replace an active session. The final APK is `dist/Training.apk`, signed with this project's own retained development key.

The build script now prefers the supplied JDK 21 over Android Studio's JBR 25, which is incompatible with this Gradle/Kotlin combination. Gradle logs include unrelated unsolicited local socket messages; task completion and test XML are the success criteria.

## Native and rendered checks

Checks run only against `emulator-5554`, verified as SDK `Medium_Phone_API_37.0` / `sdk_gphone64_x86_64` with `ro.boot.qemu=1`. The shared emulator initially accepted transports but hung on shell requests; it was restarted without wiping its disk. Fixtures affect only this app's private storage.

The first rendered/native path verified immediate workout-body start, different PB winners from different completed sets, rest timestamp preservation when unchecking, inline decimal editing and disk reload, copied extra sets, and retaining a partial session. Test scrolling was corrected to start inside the content rather than the fixed header; later runs collapse the Android notification shade before launch.

The final ordinary native run passes all 9 checks (`verification/native-final.log`), including exact-version Train again, the active-workout decision, and recreation restoring the running workout. Rendered captures are in `verification/` and include active sets, direct editing with the keyboard, history and restored progress. Screens were inspected for the object/value/checkbox relationship, touch targets, narrow previous values, long names and legibility. A 900 × 1800 emulator at 420 dpi (about 343 dp wide) and 1.3× font passed the compact inline-set check (`verification/compact-final.log`). Its initial timer-label collision was corrected with weighted/wrapping text and a named switch; the changed layout was rechecked and captured.

## Limits

No physical phone installation or live account is involved. Full OS low-memory process-kill scheduling is not automated; AtomicFile reload and activity recreation exercise retained session data, while timestamp restoration is covered by the model round-trip. Long-duration background timing, screen-reader speech and every OEM/font combination were not exhaustively tested. The rest timer uses the device wall clock, so manually changing that clock can change elapsed time. No backup/export/cloud feature is included.

## Delivered artifact

Optimized `dist/Training.apk` installed successfully on the isolated emulator and cold-launched with Status: ok (`verification/release-launch.txt`). The crash buffer was empty. APK signature verification passes; its certificate differs from Calendars (`verification/apk-signature.txt`). SHA-256: `E905B80315B761E43FA7000D4C2D077B4B078D12C05C5DB1F04AADA47520B5A6`.

Implementation-stage checks: 6 model tests, 9 ordinary native checks and 1 compact check. The APK itself starts with the classic catalogue and no fabricated training history; fixture data lives only on the emulator.

## Independent cleanup

The final cleanup keeps the exercise catalogue open for consecutive additions, with Done returning to the workout. Each selection creates an independent occurrence. Adding a set still copies its predecessor and now reveals/focuses the new weight, retaining the numeric keyboard for immediate adjustment. Empty or incomplete set entry no longer repeats a completion warning while typing; attempting to check an invalid set reveals the local requirement.

Per-exercise history now also supplies defaults when an exercise is added in preparation/live training or started in another workout. A matching occurrence in the same workout's previous session takes precedence, preserving distinct duplicate-occurrence values. The fallback uses the first matching occurrence in the latest session containing that exercise; added copies receive fresh set IDs and unchecked state. Exact-version Train again is unchanged.

`verification/cleanup-build.log` records the final debug/optimized release build and all 7 model checks, including one focused cross-workout/addition inheritance check. `verification/cleanup-native.log` passes 4 focused interactions: consecutive catalogue additions, independent per-set history defaults, copied extra set values, and focus on the appended weight. `verification/cleanup-compact.log` passes the existing compact inline edit/check at 900 × 1800 / 420 dpi and 1.3× text. The changed ordinary workflow and keyboard/compact captures (`cleanup-*.png`) were rendered and inspected. Only isolated emulator fixture data was used. A fixture harness Back action was removed because the existing-workout editor had not opened the keyboard.

Final `dist/Training.apk` matches the optimized release output, installed and cold-launched successfully (`verification/cleanup-release-launch.txt`); crash buffer empty. Signature verification passes (`verification/apk-signature.txt`), with the original Training certificate preserved. Final SHA-256: `E905B80315B761E43FA7000D4C2D077B4B078D12C05C5DB1F04AADA47520B5A6`.

This was a bounded changed-flow pass; the earlier broad native suite was not repeated. Live-session additions share the model/chooser path checked here, but the final pass exercised consecutive additions in preparation. Physical phones, long background timing, exhaustive accessibility speech and process-kill scheduling remain unverified as described above.

## Icon-led hierarchy and value editing pass — 29 November 2026 (afternoon)

Changed: the medal-icon theme (ink/charcoal surfaces, sky-blue ribbon highlight, medal-white text; plate settings glyph, medal PB mark, dumbbell add, bow-tie tab mark), a single safe-drawing inset (the earlier screen applied the status-bar inset twice), compact exercise cards with large value plates, the in-place sliding value scale (0.5 kg steps to 30 kg, then 1 kg; integer reps) with LAST/PB marks and one-tap choices, inheritance into empty sets below an edited set, set-position history across workouts, Replace exercise, hold-and-drag reorder adapted from Discgolf's `Reorder.kt` (plus edge auto-scroll and a first-visible-item pin), catalogue pick counts, debounced saving while sliding with a flush on `onStop`.

Verified in this pass: `Model.kt` and the 12 `ModelChecks` (7 existing, 5 new: weight/reps scale, inheritance into empty sets only, same set position across workouts, empty new exercises and Replace, most reps at a weight) compile with the official Kotlin 2.2.21 compiler and all pass. Because the session sandbox could not reach Maven, they ran against JSON-java 20240303 sources and a minimal JUnit stand-in rather than through Gradle's `testDebugUnitTest`.

Not verified in this pass: the Compose UI files (`App.kt`, `Editors.kt`, `Ruler.kt`, `Reorder.kt`, `Theme.kt`) were reviewed but not compiled, because Compose/AGP artifacts were unavailable in the sandbox; nothing was rendered, installed or run on an emulator. `AppChecks` was rewritten for the new interactions (ruler Increase action, Done, inheritance, Replace, accessible reorder, PB medal) but has not been run. Next step: `./build.ps1`, then the three instrumentation modes listed in README on the isolated emulator, then inspect the rendered workout screen, ruler and compact/large-font states.

## Set-column cleanup — 29 November 2026

Fixed the baseline layout that left numbers near the top of their value plates. Set values now sit vertically centred in targets at least 56 dp high, with room to grow for larger text. Both columns contain plain numbers, right-aligned below shared `kg` and `reps` headings on the exercise-name row. Accessible weight/repetition descriptions are retained. Exercise names can wrap to three lines; preparation retains its full-width value targets and exercise settings menu. The sliding scale omits its marker strip when neither last-time nor PB marks exist. Removed the redundant outline around Add exercise.

`verification/number-cleanup-build.log` records the successful full Gradle build: 12 model tests with no failures, debug APK and optimized release APK. `verification/number-cleanup-test-build.log` records the instrumentation build. This also compiles the previously unbuilt afternoon UI changes above.

Used only `emulator-5554`, verified with `ro.boot.qemu=1`. All three existing instrumentation modes passed: 14 ordinary checks (`number-cleanup-native.log`), 7 preparation/addition/replacement checks (`number-cleanup-preparation.log`) and 1 compact interaction check (`number-cleanup-compact.log`). Compact was 900 × 1800 at 420 dpi with 1.3× text. Inspected the ordinary two-exercise workout, preparation, the open ruler and the compact long-name/decimal/completion captures (`number-cleanup-*.png`). Checked consecutive additions, copied sets, editing, autosave, Undo availability, records, session restoration and ruler dismissal through those existing workflows; no new test suite was added. Physical-phone layout and screen-reader speech were not tested.

Emulator app data was backed up before fixtures and restored after testing; display overrides and font scale were restored. No physical phone was modified. The optimized `dist/Training.apk` matches the release output, passes signature verification with the original Training certificate (`number-cleanup-signature.txt`) and cold-launches successfully (`number-cleanup-release-launch.txt`). SHA-256: `20E753A9B0A62E78A66497B47FF3912DEF19D4FECE44F365399E19E2A3ADEAFE`.

## HUD redesign pass — 30 November 2026

Changed: the dashboard look (cut-corner panels, plate-shaped values, gauge rule, racing-stripe primary bar, shift lights, equipment glyphs), shorter set rows with one-line `18kg×4` last-time values that apply on tap, outline check with lit done rows, the vertical value tape over the plate (Delete set above 0, no Done; outside tap or Back closes), swipe-to-delete sets, centred add actions, Cancel session under the primary bar and in the plate menu, the Continue banner above the tabs, big plus buttons, A–Z / Body part / Manual exercise order with drag in Manual (also in the catalogue), drag-reorderable workouts, supersets (A1/A2 tags and a shared rail), per-set exercise history, History score cards with best sets, time and kilograms lifted, and a six-week plate-stack chart.

Verified in this pass: every app source and `AppChecks.kt` type-check with the Kotlin 2.2.21 compiler and Compose compiler plugin against the project's own Compose BOM 2025.10.00 jars and the Android 36 platform (offline, from the existing Gradle cache). All 17 JVM model checks pass, including 5 new ones: the `18kg×4` label, superset link/move/leave/dissolve and A1/B1 tags, score-card best set/lifted total/duration, six-week counts, and exercise order plus body-part migration of older saves.

Not yet verified in this pass: the Gradle/R8 build, `dist/Training.apk` (still the previous build), and the native checks. `AppChecks.kt` is updated for the new labels (Back closes the tape; `Complete set 8 kg, 35 reps`; `Add a set to …`) and adds checks for swipe delete with Undo, linking a superset, the Continue banner, History's chart, last-time tap, body-part grouping, Manual drag handles and Cancel session. No rendered captures exist for the new design yet. Run `./build.ps1`, then the three instrumentation modes on the isolated emulator.


## Keypad, automatic values and catalogue toggles — 30 November 2026

Added a contextual 1–9 / comma / 0 / Backspace keypad beside the existing value tape. The first digit replaces the selected value; comma and Backspace continue editing it. Choosing a neighbour or dragging resets the next digit to replacement. The tape uses discrete 18 dp drag steps, stays centred during the gesture and on release, and gives a TextHandleMove haptic per changed step. Typed off-step values stay reachable while that editor is open. The editor has an opaque shared backdrop so underlying numbers do not show between keys. Hardware digits, decimal separators, arrows, Backspace and Enter are supported; reps still require positive integers before completion.

Each set now persists manualWeight/manualReps. Automatic values use 84% text opacity and remain real saved values. Changes flow through consecutive untouched rows below; editing either field or completing a row protects that whole row and stops inheritance from above. Starting a workout, Train again, history defaults and appended sets reset their copied values to automatic. Opening an empty editor fills its starting value without making it manual. Legacy filled rows retain manual status on migration, preserving existing saved edits.

Preparation exercise settings now sit at the card's top-right. Catalogue selection toggles each exercise once, using a checkmark and checkbox semantics. Deselect/reselect within the open catalogue restores the same occurrence's draft and position. Replacing also excludes exercises already elsewhere in that workout. Existing saved occurrences are not silently deleted.

Final build: `verification/keypad-build.log` records successful debug, optimized release and instrumentation APK builds and all 19 JVM model checks. A transient Gradle test-worker socket failure was retried successfully; its log is retained separately. The three final native modes pass on isolated `emulator-5554` (SDK 37, sdk_gphone64_x86_64, ro.boot.qemu=1): 14 keypad/inheritance/settings checks (`keypad-native.log`), 11 catalogue/preparation checks (`keypad-catalogue.log`) and 1 compact edit/completion check (`keypad-compact.log`). The compact run used 900 × 1800 / 420 dpi and 1.3× text and exercised hardware Backspace plus keypad entry. The catalogue harness now scrolls back to the heading it asserts after changing sort, respecting the app's retained scroll position.

Inspected the final rendered preparation, weight and reps keypads, live automatic/manual values, selected catalogue row and compact keypad/set captures (`keypad-*.png`). These checks verify the requested 24 → Backspace → 8 = 28, first-digit replacement, comma continuation, reset after scrolling, stable drag release, lower-row inheritance, whole-row protection, disk reload and fresh-session reset. No physical phone was modified. Haptic strength/feel and screen-reader speech remain unverified on hardware.

The emulator's original training.json and shared preferences were restored and verified byte-for-byte before reinstalling the release; its size and font overrides were restored (`keypad-restoration.txt`). The signed `dist/Training.apk` matches the optimized release APK, verifies with the original Training Development certificate (`keypad-signature.txt`), and cold-launches with Status: ok (`keypad-release-launch.txt`). SHA-256: `2BD8C20C70F53D92B464D91989E71D36571D29906DB4655E1A522F6CAFACEFC5`.


## Integer reps and Book Reader scroll haptics — 30 November 2026

Reps now omit the decimal key; 0 and Backspace retain their positions. Hardware comma/period are consumed without changing the reps draft or its first-digit replacement state. Weight decimal entry is retained.

Inspected Book Reader's working `Shelf.kt` focus-change collector and its `Feel.kt` Haptics.DETENT path. Training's tape now uses the same PRIMITIVE_LOW_TICK at .32 strength, rate-limited to 38 ms, with USAGE_TOUCH on Android 13+ and CLOCK_TICK fallback on devices without the primitive. Added the normal VIBRATE manifest permission for direct vibration. The previous TextHandleMove feedback was replaced only for the value tape; unrelated app haptics are unchanged. Book Reader was read only.

`verification/rep-haptics-build.log`: successful debug/release/instrumentation build, with all 19 model tests passing. The focused keypad mode passes 17 native checks at both normal 1080 × 2400 / 420 dpi / 1.0× font and compact 900 × 1800 / 420 dpi / 1.3× font (`rep-haptics-native.log`, `rep-haptics-compact.log`). New checks confirm granted vibration permission, absent reps decimal key, retained 0/Backspace and ignored hardware separators without disrupting replacement. Existing weight decimal, Backspace, scroll, inheritance and persistence checks also pass. Inspected the new normal and compact reps captures (`rep-haptics-keypad-reps.png`, `rep-haptics-compact-reps.png`). The first native attempt was blocked by an unrelated Podcasts ANR dialog on the emulator; the dialog was dismissed and the unchanged test passed on retry. Actual physical vibration strength/feel remains unverified.

Original emulator training.json and shared preferences were restored and verified byte-for-byte, and display overrides restored (`rep-haptics-restoration.txt`). No physical phone was modified. The signed release APK passes signature verification with the retained Training certificate, matches `dist/Training.apk`, and cold-launches successfully; crash buffer empty (`rep-haptics-signature.txt`, `rep-haptics-release-launch.txt`). Final SHA-256: `E211E4BC282B10B21E83D5B32291DE7DC7E82A86FB41F94962939EC1D562CCCD`.


## Continuous tape travel with a centred dwell — 30 November 2026

Replaced the instant 18 dp value jumps with visible finger-driven tape travel. Each 46 dp row of finger distance moves the tape into its next value over the first 70%, then holds that value centred over the remaining 30%. Travel begins immediately in either direction, remains continuous across rows and reversals, clamps at the scale boundaries, and settles onto the nearest value over 120 ms on release/cancel. Interrupting a settle continues from its visible position. Neighbour taps and accessibility/keyboard steps also animate into place. Typed entry stays direct, with integer-only reps and the existing Book Reader haptic pattern retained.

`verification/tape-motion-build.log` records successful debug, optimized release and instrumentation APK builds. Gradle's separate test worker failed to connect over its local socket on two attempts (retained `tape-motion-build-socket-retry*.log`), so the actual compiled ModelChecks and TapeMotionChecks were run directly with the project's cached JUnit 4.13.2, JSON-java and Kotlin runtime: all 21 tests pass (`tape-motion-jvm.log`). The two new gesture-curve checks cover immediate travel in both directions, the centred dwell, continuous/reversible progress and resuming from fractional settling positions. No stand-in test framework or model source rewrite was used.

Native checks on isolated emulator-5554 pass 7 held-touch movement checks at normal 1080 × 2400 / 420 dpi / 1.0× font (`tape-motion-native.log`) and the same 7 at compact 900 × 1800 / 420 dpi / 1.3× font (`tape-motion-compact.log`). Real injected down/move/up events verify that the displayed text moves at the start, arrives centred early, stays centred during additional finger travel, leaves as the next interval starts, and settles to an exact centre after release. Downward initiation and short-drag recovery also pass. The 17 existing keypad/weight/reps/inheritance/persistence checks pass (`tape-motion-keypad.log`), for 31 native checks total. The new harness was adjusted to await popup readiness before measuring it. Rendered departing/dwell/release screenshots (`tape-*.png`) were inspected at normal and compact sizes; physical-device gesture feel remains unverified.

Original emulator training.json and shared preferences were restored and verified byte-for-byte; size/font overrides were restored (`tape-motion-restoration.txt`). No physical phone was modified. Signed `dist/Training.apk` matches the optimized release output, retains the Training certificate (`tape-motion-signature.txt`), and cold-launches successfully with an empty crash buffer (`tape-motion-release-launch.txt`). SHA-256: `41B5E8FB96F66B6294469A01D57DD24448E9F3C0887BE48A2E7FCD5802BEDA95`.

## GitHub release preparation — 1 December 2026

Prepared the public Sir KG README, detailed usage guide, screenshot gallery, and APK download links. `verification/github-publish-build.log` records a successful `./build.ps1`: all 21 JVM tests (19 model checks and 2 tape-motion checks), debug APK, and optimized release APK. APK signing verification passes with the retained Training Development certificate. No application behaviour changed during publication, and no new emulator or physical-device checks were run; the preceding native checks remain the runtime evidence.

The published `Sir-KG.apk` is a renamed copy of `dist/Training.apk`, byte-identical to the optimized release output. Version 0.1.0, application ID `dev.kalle.training`, minimum Android API 28. SHA-256: `41B5E8FB96F66B6294469A01D57DD24448E9F3C0887BE48A2E7FCD5802BEDA95`. Signing keys, local SDK configuration, and build outputs are excluded from the repository.

## Selected workflow improvements — 3 December 2026

### Contextual custom exercise creation

Returning from a custom editor opened through Add/Replace now attaches its final catalogue draft to the originating workout/session, once. Replacement uses the existing history/default and superset-preserving model operation and offers local Undo. Creation from Exercises remains catalogue-only. Navigation and chooser query survive interruption; incomplete drafts remain saved in the catalogue until returning from their editor. Model checks cover final body-weight defaults, repeated completion, replacement location/group, missing targets and session destinations.

### History week drilldown

The six existing week stacks now select a Monday–Sunday period and filter the score cards immediately below. All sessions restores unfiltered history (including records older than six weeks). Selection persists through session navigation and fresh activities; the existing history list state retains the return position. Counts explicitly describe session starts, and score-card status logic remains unchanged. Model checks cover local date boundaries across the Europe/Budapest autumn clock change, active/partial starts and clearing the filter.

### Operation-specific recovery

Failed reads offer Retry opening training; failed writes offer Retry saving and flush the retained dirty book. Mutation failures retain their diagnostic without an unsupported read/write recovery action. The existing atomic file protection remains in place.

### JVM and build verification

All 23 JVM checks pass (21 model, 2 tape-motion), including the two new regression checks: `verification/selected-junit.log`. The earlier Gradle build also completed JVM checks, debug app and native test APK compilation: `verification/selected-build-retry.log`. The final lower-memory build after replacement Undo and native harness changes completed both assembleDebug and assembleDebugAndroidTest successfully in 2m 2s: `verification/selected-apk-final.log`. `git diff --check` passes.

### Native and rendered verification limit

Added instrumentation mode `selected` for contextual Add/Replace, interrupted drafts, standalone catalogue creation, week selection/return, and isolated read/write failure fixtures. These new native checks have NOT executed. A dedicated TrainingSelected AVD on port 5574 remained offline with hardware acceleration, and the software-acceleration attempt exited without booting. Subsequent JVM startup reported Windows paging-file/memory exhaustion, while test workers also encountered localhost connection failures. No physical phone was modified. Current rendered ordinary/compact/keyboard workflows, accessibility selection, scroll restoration and read/write failure recovery therefore remain unverified at runtime. Historical screenshots do not validate these changes. Run the selected instrumentation mode on an isolated emulator before treating the UI work as visually verified. No optimized release or dist APK was refreshed in this pass.
