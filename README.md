# CodeDeck

A QR and barcode scanner for Android with no internet permission and no ads.

## Description
CodeDeck scans QR codes and barcodes with the camera or from a picture, and shows exactly what a code holds before anything opens. It keeps a history, scans in batches to a CSV file and makes new codes. It is a free app for anyone who scans codes on an Android phone. English and Afrikaans.

## Download
- [CodeDeck-1.1.1.apk](https://github.com/hardbouw/codedeck/releases/download/v1.1.1/CodeDeck-1.1.1.apk) (13 MB), from the [latest release](https://github.com/hardbouw/codedeck/releases/latest). Android 8 or newer; sideload it (see Deployment notes).

## Features
- **Scanning:** QR, EAN-13/8, UPC-A/E, Code 128/39/93, ITF, Codabar, Data Matrix, PDF417 and Aztec, with torch, tap to focus and pinch to zoom. White-on-black QR codes are read. A second reader (ZXing) takes over when ML Kit finds nothing.
- **Single and batch modes:** single shows each code as it is found; batch keeps a running list with counts that survives the app being closed. Repeats can be combined into one row with a count.
- **Image:** pick a picture and every code in it is listed.
- **Actions by content:** links (never opened by themselves, look-alike site names flagged), Wi-Fi networks, contacts, phone numbers, SMS, e-mail, places, product codes and ISBNs, and plain text. Hidden characters in a code are shown.
- **History:** search, favourites, delete, clear all and CSV export.
- **Generate:** QR codes (text, link, Wi-Fi, contact), Code 128 and EAN-13 (with check-digit validation), saved as PNG to `Pictures/CodeDeck` or shared.
- **CSV export:** UTF-8 with a byte order mark, CRLF, dates in dd MMM yyyy; values starting with `=`, `+`, `-` or `@` get a leading apostrophe so they cannot run as spreadsheet formulas. A Wi-Fi code's value includes the network password, so take care where the file goes.
- **Settings:** beep and vibrate on scan, default mode, combine repeats, language (system, English or Afrikaans).
- **Privacy:** `CAMERA` and `VIBRATE` only (plus `WRITE_EXTERNAL_STORAGE` on Android 9 and older). `INTERNET` and `ACCESS_NETWORK_STATE` are removed in the manifest, Android backup is off, and there is no analytics.

## Screenshots
<img src="docs/readme-images/01-scanner.png" alt="Scanner with Single and Batch modes" width="270"> <img src="docs/readme-images/02-generate.png" alt="Making a QR code for a link" width="270">

## Project structure
```
codedeck/
├── android/                 # Gradle project, one module (app)
│   └── app/
│       ├── build.gradle.kts # versions, signing, dependencies
│       ├── proguard-rules.pro # keeps ML Kit registrars (release crashes without it)
│       ├── schemas/         # Room schema exports
│       └── src/main/java/za/co/hbit/codedeck/
│           ├── scan/        # camera analyser, decoders, scan gate, batch
│           ├── parse/       # pure Kotlin: content types, Wi-Fi and contact writers
│           ├── history/     # Room database
│           ├── generate/    # ZXing symbols and PNG rendering
│           ├── export/      # CSV and en-ZA dates
│           ├── settings/    # DataStore
│           ├── about/       # About section shared with my other apps
│           └── ui/          # Compose screens and popups
├── releases/android/        # committed, signed release APKs
├── scripts/build-apk.sh     # builds the signed APK, optionally installs it
└── CLAUDE.md                # working notes
```

## Tech stack
- Kotlin 2.4.21, Android Gradle Plugin 9.5.1, Gradle 9.9.0
- Jetpack Compose (BOM 2026.09.00), Material 3, single activity
- CameraX 1.6.2
- ML Kit barcode scanning 17.3.0, with ZXing-cpp 3.2.1 and ZXing core 3.5.4 as a second reader and for generating codes
- Room 2.8.5 (KSP), DataStore Preferences 1.3.0
- minSdk 26 (Android 8), targetSdk and compileSdk 37

## Build & run locally
Prerequisites: the Android SDK (API 37), a full JDK 17 or newer (with `jlink`), and a phone with USB or wireless debugging for installing. The first build downloads Gradle and the libraries.

The release key is never in the repo. It is read from `android/local.properties` (git-ignored) or from environment variables of the same names: `TOOLIFY_ANDROID_KEYSTORE_FILE`, `TOOLIFY_ANDROID_KEYSTORE_PASSWORD`, `TOOLIFY_ANDROID_KEY_ALIAS` and `TOOLIFY_ANDROID_KEY_PASSWORD`. A release build fails with a clear message if they are missing.

Build the signed release APK (also copies it to `releases/android/CodeDeck <version>.apk`):

```bash
scripts/build-apk.sh
```

Build and install on the connected phone (`adb install -r --user current`):

```bash
scripts/build-apk.sh --install
```

The script wraps `cd android && ./gradlew assembleRelease`, which writes `android/app/build/outputs/apk/release/app-release.apk`.

Run the JVM unit tests:

```bash
cd android && ./gradlew testDebugUnitTest
```

`versionCode` is the git commit count (override with `CODEDECK_VERSION_CODE`). Always test the release APK, not only a debug build: without the ProGuard rules the release build crashes when the camera starts. Install with adb only and never uninstall to update, as that wipes the history.

## Deployment notes
Sideloaded only: there is no Play Store listing and no update server. Download the APK from `releases/android/` (or the link above), allow installing from unknown sources on the phone, and open the file; or install it with `adb install -r --user current "releases/android/CodeDeck <version>.apk"`.

## About
CodeDeck is a free app by Hardus Bouwer. If CodeDeck saved you some typing, a small gift keeps these apps free.

- **Support my work:** a small gift keeps these apps free. Pay any amount with PayShap (ShapID `0723755590@fnb`), or e-mail for bank details.
- **Get in touch:** [apps@hbit.co.za](mailto:apps@hbit.co.za) · [hbit.co.za](https://hbit.co.za). Questions, ideas or a bug? No sign-up, it goes straight to me.
- **Built with Claude:** designed and directed by Hardus Bouwer; the code was written with Claude Code by Anthropic.
- **More apps:** Free: [Disk Scout](https://github.com/hardbouw/diskscout), [DroidDeck](https://github.com/hardbouw/droiddeck), [Photo Measure](https://github.com/hardbouw/photo-measure), [ImagePrinter](https://github.com/hardbouw/ImagePrinter), [PhotoMark](https://github.com/hardbouw/photomark), [ReaderDeck](https://github.com/hardbouw/readerdeck), [Sonoff Dashboard](https://github.com/hardbouw/sonoff-dashboard), [ScanDeck](https://github.com/hardbouw/scandeck), [CodeDeck](https://github.com/hardbouw/codedeck), [SpeedDeck](https://github.com/hardbouw/speeddeck), [Keyboard Cleaner](https://github.com/hardbouw/keyboard-cleaner), WatchDesk, YoutubeDeck. For businesses: ServiceDeck, Toolify, MailDeck.
- **Need a custom app?** [E-mail me](mailto:apps@hbit.co.za?subject=I%20need%20a%20custom%20app).
- **Changelog:** latest version 1.1.1 (December 2026).
  - The About page links to my other free apps and their source code on GitHub.
  - A second code reader takes over when the first finds nothing, so worn or badly printed codes now scan.
  - Zooms in by itself when a code is too small or far away to read.
  - Choosing a picture uses both readers too.

## Licence
[MIT](LICENSE). The open-source libraries it uses keep their own licences, listed in the app's About section.

## Author
Hardus Bouwer ([hardbouw](https://github.com/hardbouw)).
