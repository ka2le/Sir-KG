# Training

Native Android workout preparation and training log. Android 9 or newer, Kotlin and Jetpack Compose. This folder builds independently; it does not use the parent Sir Knote project at runtime or during compilation.

Run `./build.ps1` to run focused JVM checks, build debug and optimized release APKs, and write `dist/Training.apk`. Run `./install.ps1 -Device SERIAL` to update a chosen device. The build uses JDK 21 from the local tooling folder when `JAVA_HOME` is unset. On another computer, set `JAVA_HOME`, set the Android SDK in `local.properties` or `ANDROID_HOME`, and use this folder's Gradle wrapper. Keep `.signing/debug.keystore` for update compatibility.

Workouts opens first. Add a workout, type its name and choose exercises from the catalogue. Values edit in place and save immediately, including incomplete input. The exercise catalogue stays open for consecutive additions; Done returns to the workout. Another set copies the row above and focuses the copied weight for immediate editing. Each exercise occurrence owns its own sets; the same exercise can appear more than once. Exercise menus offer Move up/down and removal. Local removal offers Undo. The catalogue includes 14 classic exercises and supports custom names and equipment tags. Equipment does not constrain entered weight; zero and decimal/comma decimal kg values are accepted.

Tap a prepared workout's body to start it. Each full-width exercise has a narrow last-value column, kg, reps and a large completion checkbox. A valid default can be recorded with one tap. The last session for this template supplies distinct set values for each matching exercise occurrence. New occurrences fall back to the exercise’s latest recorded session values, or preparation values when it has no history. Adding an exercise in preparation or live training also inherits its latest per-set values; duplicate occurrences keep independent IDs. Tap an exercise name for independently calculated heaviest, single-set volume and estimated 1RM records, followed by dated completed sets. Epley uses kg × (1 + reps/30), with a single rep using actual load. Only checked sets with valid nonnegative load and positive integer reps count. Editing history recalculates records. New records are recognized when a set is checked.

The optional rest timer counts up from the last newly completed active set. It stores a wall-clock timestamp, survives recreation and backgrounding, and never blocks continuation. Unchecking, text edits and historical checks do not reset it.

End & keep partial retains unfinished sessions. History includes running, completed and partial sessions, newest first, and opens the same editable exercise rows. Train again starts a fresh unchecked copy of that session's exact order, exercise identity/name and set values. Templates and old sessions are independent snapshots. Starting a different workout while one is active offers Continue current or Keep partial & start.

Data and drafts save atomically in the app's private `training.json`. An unreadable file is kept and editing is blocked until Retry succeeds; it is never silently replaced. Navigation, searches and scroll positions are retained locally. No account, network or cloud sync is used. Android backup is disabled; uninstalling clears local data.

Native checks use fixture data only in this app on a selected isolated emulator:

```powershell
./gradlew.bat assembleDebugAndroidTest
adb -s EMULATOR_SERIAL install -r app/build/outputs/apk/debug/app-debug.apk
adb -s EMULATOR_SERIAL install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb -s EMULATOR_SERIAL shell am instrument -w dev.kalle.training.test/dev.kalle.training.AppChecks
```

See [VERIFICATION.md](VERIFICATION.md) for checked behavior and limits. Bundled Instrument Sans and IBM Plex Mono licenses are in `app/src/main/assets/licenses`.
