# Zetta Clipper — Android project

A native Kotlin/Jetpack Compose Android starter built from scratch using the uploaded ClipIt Studio APK as a functional reference. It does not copy ClipIt Studio's proprietary application code or remotely loaded website.

## Current implementation
- Native Android Compose interface.
- Video selection through Android's system document picker.
- Video duration reading.
- Configurable clip length and number of output clips.
- Local MP4 segment rendering with Android MediaExtractor/MediaMuxer.
- Draft clip list and Android share sheet.
- Offline-first project structure; video segments are processed locally.

## Important current limitations
- The current Generate Clips action creates evenly spaced draft segments. It is **not yet AI highlight detection**.
- Whisper.cpp / Parakeet inference runtimes and model weights are not bundled. They must be integrated and licensed/downloaded separately.
- Face tracking, scene understanding, caption rendering, templates, timeline editing, FFmpeg filters, and cloud AI provider integration are planned next phases.
- The optional online AI switch is currently a UI preference only; no cloud provider is connected.
- Android's MediaMuxer segment export is a first-stage native implementation and may start at the nearest preceding keyframe; exact frame-accurate trimming and broad codec compatibility need further work.

## Build
Open this folder in Android Studio (Hedgehog or newer), install Android SDK 35, then Build > Build Bundle(s) / APK(s) > Build APK(s).

Or run:
```bash
./gradlew assembleDebug
```

The APK output is:
`app/build/outputs/apk/debug/app-debug.apk`

## GitHub Actions
The included workflow `.github/workflows/android.yml` builds a debug APK and uploads it as an artifact on every push.

## APK location for mobile testing
After a successful build, the APK is copied to:
`src/Zetta-Clipper-debug.apk`

GitHub Actions also uploads this exact file as the `Zetta-Clipper-debug` workflow artifact. On your phone, open the successful workflow run in GitHub Actions, download the artifact ZIP, extract it, then tap `Zetta-Clipper-debug.apk` to install. Android may ask you to allow installation from that browser or file manager.
