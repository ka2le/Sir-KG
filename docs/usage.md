# Sir KG — detailed guide

Native Android workout preparation and training log. Android 9 or newer, Kotlin and Jetpack Compose. This folder builds independently; it does not use the parent Sir Knote project at runtime or during compilation.

Run `./build.ps1` to run focused JVM checks, build debug and optimized release APKs, and write `dist/Training.apk`. Run `./install.ps1 -Device SERIAL` to update a chosen device. The build uses JDK 21 from the local tooling folder when `JAVA_HOME` is unset. On another computer, set `JAVA_HOME`, set the Android SDK in `local.properties` or `ANDROID_HOME`, and use this folder's Gradle wrapper. Keep `.signing/debug.keystore` for update compatibility.

## Look

The launcher medal sets the details, read like a sports-car dashboard. The page is the icon's ink, panels step up towards its charcoal lapels, primary text is the medal's white and the single highlight is the sky-blue ribbon: the value window, completed sets, shift lights and primary actions. Panels have two cut corners like a dashboard bezel; value plates are the gently rounded rectangles of a weight plate seen side-on. Its medal marks personal bests, a tri-grip weight plate is every settings control, the medal's dumbbell adds exercises, the bow tie marks the chosen tab, equipment shows as a barbell, dumbbell, figure or kettlebell, a knurled grip marks drag handles and a stopwatch the rest timer. Screen titles sit on a gauge-needle rule. The primary bar carries two racing stripes. Words are Instrument Sans; every training figure is IBM Plex Mono. Every set is written the same way everywhere: `18kg×4`. Long-press any icon button to see its name.

## Workouts

Workouts opens first; Workouts, Exercises and History sit in a bar at the bottom. While a workout is running, a sky banner above the tabs reads Continue and the workout's name with its running time; tap it to return. The big plus adds a workout: type its name and choose exercises from the catalogue. The catalogue stays open for consecutive selections, shows a check beside selected exercises; tap again to deselect, and reselecting while the catalogue is open restores its values and position and uses the same A–Z, Body part or Manual order as the Exercises tab; Done returns. Each exercise owns its own sets and can be selected once per workout. Tap a prepared workout's card to start it; its pen edits it. Each card shows its exercises (superset partners joined with +), when it was last trained and its set count. Hold a card and drag to reorder workouts.

Exercises lists the catalogue: search, then order it A–Z, grouped by body part, or in your own Manual order. In Manual order each row shows a knurled grip; hold a row and drag it, exactly like reordering a workout. The big plus creates an exercise; its page sets the name, equipment and body part. The catalogue includes 14 classic exercises with body parts.

Custom exercise from Add or Replace keeps the workout and replacement target. Edit its name and equipment, then Back returns directly to that workout with the final exercise attached once. Interrupted drafts reopen in the editor. Creating from the Exercises tab only adds to the catalogue.

An exercise card has a name row (tap the name for records and history) and a top-right plate for its settings: Superset with…, Leave superset, Replace exercise, Records & history, Remove from workout. Replace swaps in another exercise at the same place with that exercise's own history; removal and replacement offer Undo. Hold a card and drag it to reorder; the list scrolls under a held card near the edges. Cards also offer Move up/down accessibility actions. + Set and Add exercise sit centred under their lists.

## Supersets

Superset with… on an exercise's plate starts linking: the other cards show a link toggle, and each tap adds or removes that exercise. A linked exercise moves directly under its partners. Supersets are labelled the gym way, A1, A2, then B1, B2, each with its own colour, and partners share a coloured rail in the left margin that runs across the gap between their cards. Done or Back ends linking; Leave superset takes one exercise out, and a superset of one dissolves. Supersets carry into sessions, Train again and history.

## Sets

Each set row is last time, weight, reps and, while training, the check. Last time reads `18kg×4` on one line; tap it to put those values in the set (untouched rows underneath follow). The check is an outline until the set is done; then it fills and the whole row lights up, so what is done and what is left is clear at a glance. A set holding a personal best wears the medal over its weight plate's corner.

Tap a value to open its tape on top of it, like a speed tape on a head-up display: nothing underneath moves, and the value in the sky window sits exactly over the plate. Drag to move the numbers continuously into the next value, with a centred pause at each step and a settle to the nearest value on release. Scrolling uses the same haptic tick as Book Reader’s bookshelf (32% low tick, rate-limited to 38 ms, with a clock-tick fallback). Tap a neighbour to choose it directly; tapping anywhere outside the tape, or Back, closes it with the current value. Values grow downwards: the tape stops at 0 kg (1 rep) at the top, with Delete set just above it. Weight moves in 0.5 kg steps up to 30 kg and whole kilograms above that; reps are whole numbers. Last time's value is marked LAST beside its number and the personal best carries the medal (heaviest weight; for reps, the most reps at the set's current weight). Swipe a set row sideways to reveal a red Delete; swipe far enough and let go to delete it, with Undo.

A numeric keypad sits beside the tape (1–9, 0 and Backspace; weights also have a decimal comma). The first digit replaces the selected/scrolled value; comma continues it, and Backspace edits the value already there: 24 → Backspace → 8 becomes 28, while typing 8 first becomes 8. After dragging or choosing a neighbour, the next digit replaces again. Hardware digits, Backspace, arrows and Enter work too; comma/period work only for weights. Reps use whole numbers only.

Automatic values are slightly dimmer than manually entered values. Editing weight or reps carries that column into the untouched rows directly underneath; editing either value protects the entire row and stops changes from above at that row. Completed rows are protected too. Copied sets, exercise-history defaults and every newly started workout (including Train again) begin as automatic values. They are real values that save and count normally if left alone. Manual/automatic status survives reload; older saves preserve their existing filled rows as manual until a fresh session starts.

A new exercise without history starts with empty sets (body weight starts at 0 kg added). Tapping an empty value starts from last time's value at that set, then the set above, then a plain default (20 kg for barbells, 10 kg otherwise, 8 reps). Opening the tape alone keeps those starting values automatic. Tapping the check of a set that is missing a value opens that value. + Set copies the row above and opens its weight. Values save as they change, after a short pause while adjusting and when the app goes to the background.

## History by set position

The same exercise's nth set is the same set in every workout: set 2 of Bench press in Push follows set 2 of Bench press in Upper. A repeated occurrence in one workout (a second Bench press block) follows the matching second block elsewhere, falling back to the last block. Starting a workout keeps the set count of that workout's last session (or of the exercise's latest training, or the plan) and fills each set with what was last completed at that position in any workout, then the latest planned value, then the plan. Train again starts a fresh unchecked copy of that session's exact order, names and values. Templates and old sessions are independent snapshots.

## Records

Tap an exercise name for three independently calculated records, then its history: one card per session, one completed set per row as `18kg×4`, with the medal on record-holding sets. The records are heaviest (higher reps break ties at the same weight), single-set volume, and estimated 1RM using Epley, kg × (1 + reps/30), with a single rep counting its actual load. Only checked sets with valid nonnegative load and positive integer reps count. Editing history recalculates records. Completing a set that sets a new record gives a haptic tick.

## Training

While training, shift lights under the title show one slanted segment per set, lit once done, with wider gaps between exercises, beside the done/total count. The optional rest timer counts up from the last newly completed active set and appears beside the workout name; the workout's plate menu turns it on or off and cancels the session. It stores a wall-clock timestamp, survives recreation and backgrounding, and never blocks continuation. Unchecking, edits and historical checks do not reset it. End & keep partial (Finish workout once every set is done) retains the session; Cancel session under it, like the plate menu's Cancel session, removes it with Undo. Starting a different workout while one is active offers Continue current or Keep partial & start.

History opens with the last six weeks: one plate stack per week, one plate per session start, this week lit. Starts include active, partial and completed sessions. Select a week to see its matching cards below; All sessions clears the filter, including older records outside the chart. Returning from a session retains the selected period and list position. Below, each session is a score card, newest first: one row per exercise with its best set as `18kg×4` (a record-holding set, with the medal, when there is one), and a footer with the time it took and the total kilograms lifted. Cards open the same editable exercise cards, with Train again. Prepared workouts and past sessions keep Delete in their plate menu.

Data and drafts save atomically in the app's private `training.json`. An unreadable file is kept and editing is blocked until Retry succeeds; it is never silently replaced. Navigation, searches, the exercise order choice and scroll positions are retained locally. No account, network or cloud sync is used. Android backup is disabled; uninstalling clears local data.

Read failures offer Retry opening training; failed writes retain pending edits and offer Retry saving. A failed mutation keeps its diagnostic without claiming that reopening or saving can repair it.

## Development checks

Native checks use fixture data only in this app on a selected isolated emulator:

```powershell
./gradlew.bat assembleDebugAndroidTest
adb -s EMULATOR_SERIAL install -r app/build/outputs/apk/debug/app-debug.apk
adb -s EMULATOR_SERIAL install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb -s EMULATOR_SERIAL shell am instrument -w dev.kalle.training.test/dev.kalle.training.AppChecks
adb -s EMULATOR_SERIAL shell am instrument -w -e mode cleanup dev.kalle.training.test/dev.kalle.training.AppChecks
adb -s EMULATOR_SERIAL shell am instrument -w -e mode compact dev.kalle.training.test/dev.kalle.training.AppChecks
```

See [VERIFICATION.md](../VERIFICATION.md) for checked behavior and limits. Bundled Instrument Sans and IBM Plex Mono licenses are in `app/src/main/assets/licenses`.
