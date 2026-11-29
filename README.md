# Training

Independent native Android workout planner and training log, currently scaffolded for implementation. Full requirements and implementation handoff are in [BUILD_BRIEF.md](BUILD_BRIEF.md).

Build from this folder with `./build.ps1`; the finished APK is written to `dist/Training.apk`. Set `JAVA_HOME` and Android SDK location in `local.properties` (or `ANDROID_HOME`) when moving to another machine. This folder includes its own Gradle wrapper, fonts and licenses. Retain `.signing/debug.keystore` after the first build so updates preserve installed data.
