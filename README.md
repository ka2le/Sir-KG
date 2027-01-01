# Sir KG

## Android 0.1.4

Add exercise comments, use the floating workout controls and copy a previous set without overwriting planned progressions. Completed workouts can appear in Calendars.

[Download the latest release](https://github.com/ka2le/Sir-KG/releases/latest)

### Earlier release — 8 December 2026

PDF/CSV history export and print-friendly workout/session PDFs, with the current export controls and their tests included in public source. See [verified 0.1.2 source and APK notes](RELEASE-2026-12-08.md).

**Plan your workout. Log every set. Pick up where you left off.**

A native Android strength-training log with reusable workouts, supersets, personal records, and quick weight and rep entry. Built with Kotlin and Jetpack Compose, with a dark dashboard, sky-blue highlights, and large, readable training numbers.

[![Download APK](https://img.shields.io/badge/Download-Android_APK-8CC4FF?style=for-the-badge&logo=android&logoColor=101720)](https://github.com/ka2le/Sir-KG/releases/latest/download/Sir-KG.apk)
[![Latest release](https://img.shields.io/github/v/release/ka2le/Sir-KG?style=flat-square&color=8CC4FF)](https://github.com/ka2le/Sir-KG/releases/latest)
![Android 9+](https://img.shields.io/badge/Android-9%2B-8CC4FF?style=flat-square)
![Offline](https://img.shields.io/badge/Works-offline-8CC4FF?style=flat-square)

## Get the app

1. **[Download Sir-KG.apk](https://github.com/ka2le/Sir-KG/releases/latest/download/Sir-KG.apk)** on an Android phone running Android 9 or newer.
2. Open the downloaded file. If Android asks, allow your browser or file manager to install apps from this source, then install.
3. Open **Sir Kg**, create a workout, and start logging.

All APKs and release notes are on the **[Releases page](https://github.com/ka2le/Sir-KG/releases)**. Each release includes a SHA-256 checksum. Install updates over the existing app to keep your data; uninstalling clears it.

## A look inside

<p>
  <img src="docs/screenshots/workout.png" width="260" alt="Preparing a workout with exercises, weights and reps">
  <img src="docs/screenshots/session.png" width="260" alt="An active workout with individual set completion controls">
  <img src="docs/screenshots/weight-entry.png" width="260" alt="The sliding weight tape and numeric keypad">
</p>

*Emulator screenshots with example workout data. The app starts with an exercise catalogue and no training history.*

## Made for the next set

- **Reusable workouts.** Build a routine from the exercise catalogue or add your own exercises. Reorder workouts and exercises with a long press and drag.
- **Supersets.** Link exercises into A1/A2 groups with a shared colour rail, carried through training and history.
- **Fast entry.** Drag the weight or rep tape, tap a neighbouring number, or use the keypad. Weights support decimals; reps stay whole numbers.
- **Less repeated typing.** Previous performance follows the exercise across workouts. Tap a last-time value to reuse it; changes flow into untouched sets below.
- **Clear progress.** Check off each set, watch the session's progress lights, and use the optional rest timer. Return to an active session from the Continue banner.
- **Records and history.** Track heaviest sets, single-set volume, and estimated one-rep max. Review weekly activity and past sessions, edit history, or Train again.
- **Room to change your mind.** Undo removals, replace exercises, keep a partial workout, and resume saved progress.

Read the **[detailed guide](docs/usage.md)** for entry behaviour, history defaults, supersets, and records.

## Your training stays on your phone

Sir KG works offline and needs no account. It has no network permission or cloud sync. Workouts, history, and drafts save locally in the app's private storage. The vibration permission provides feedback while adjusting values and setting records.

**Android backup is disabled, and there is currently no export or backup feature. Uninstalling the app or clearing its storage deletes your training data.**

## Build it yourself

Requirements: **JDK 17 or 21**, an Android SDK with **platform 36**, and internet access for the first dependency download. The Gradle wrapper is included.

```powershell
git clone https://github.com/ka2le/Sir-KG.git
cd Sir-KG
$env:JAVA_HOME = 'C:\path\to\jdk-21'
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
./build.ps1
```

The PowerShell build script creates a local development signing key, runs the JVM checks, and builds debug and optimized release APKs. The release copy is written to `dist/Training.apk`. Keep `.signing/debug.keystore` between builds so your locally built app can be updated in place. Signing keys, SDK paths, and build outputs are excluded from Git.

On macOS or Linux, configure `JAVA_HOME` and `ANDROID_HOME`, then:

```sh
mkdir -p .signing
# Run keytool only on the first build; keep this key for future updates.
keytool -genkeypair -keystore .signing/debug.keystore \
  -storepass android -alias androiddebugkey -keypass android \
  -keyalg RSA -keysize 2048 -validity 10000 \
  -dname 'CN=Training Development'
sh ./gradlew testDebugUnitTest assembleDebug assembleRelease
```

The release output is `app/build/outputs/apk/release/app-release.apk`. Release APKs currently use the project's retained development signing certificate. A local build uses your own key and cannot update an installed GitHub release signed with a different key. The application ID is `dev.kalle.training`.

To install a local build on a selected device:

```powershell
./install.ps1 -Device DEVICE_SERIAL
```

## Development and verification

| Area | Implementation |
| --- | --- |
| UI | Kotlin, Jetpack Compose, Material 3 |
| Android | Minimum API 28 · target/compile API 36 |
| Persistence | Atomic local JSON saves |
| Typography | Instrument Sans and IBM Plex Mono |
| Checks | JVM model/gesture tests and native emulator interactions |

See **[VERIFICATION.md](VERIFICATION.md)** for recorded checks, release hashes, and test limits. Native checks use fixture data and should run only on an isolated emulator; the commands are in the [detailed guide](docs/usage.md#development-checks).

Found a problem? [Open an issue](https://github.com/ka2le/Sir-KG/issues) with your Android version, what you were doing, and what happened.

## Credits

Bundled fonts are distributed under the SIL Open Font License: [Instrument Sans](app/src/main/assets/licenses/instrument-sans-OFL-1.1.txt) and [IBM Plex Mono](app/src/main/assets/licenses/ibm-plex-mono-OFL-1.1.txt).

## Latest update — 3 December 2026

Contextual custom exercises attach once to their originating workout or replacement slot; history weeks filter their sessions; storage recovery distinguishes reads and writes.

[Download the latest APK](https://github.com/ka2le/Sir-KG/releases/latest/download/Sir-KG.apk) · [Changes and verification](docs/RELEASE-2026-12-03.md)
