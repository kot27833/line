# Neuro Android

Native Android shell for Neuro. The UI is bundled locally in the APK at
`app/src/main/assets/app/index.html`; it does not open GitHub Pages or a browser website.
The Android WebView uses WebViewAssetLoader with the stable HTTPS app-assets origin,
so DOM storage/localStorage can persist between launches.

## Build

GitHub Actions workflow: `.github/workflows/build-neuro-apk.yml`.
Run it manually from Actions or push a change under `android/`. Download the
`neuro-android-debug` artifact and install the APK on Android.

## Update model

The base app and native Android capabilities are shipped in the APK. Future
feature modules can be distributed as versioned, integrity-checked files and
loaded into the local app. Native permissions, Java/Kotlin code, and platform
components still require a newly signed APK. Before distributing updates to
other people, configure a persistent private release-signing key; ephemeral
CI debug signing is only suitable for the first test install.


Current CI installs Android API 35 and Build Tools 35.0.0 explicitly before Gradle compilation.

Build workflow now uses finite license acceptance input to avoid early pipe closure.
