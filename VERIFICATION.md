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
