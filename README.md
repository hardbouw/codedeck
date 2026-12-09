# CodeDeck

A QR and barcode scanner for Android. It scans with the camera or from a picture, shows exactly what
a code holds before anything opens, keeps a history, scans in batches to a CSV file and makes new
codes. No internet permission, no analytics, no ads. Sideloaded only. English and Afrikaans.

Made for the Galaxy S25 Ultra; works on Android 8 (API 26) and newer, from 360 dp wide, in portrait
and landscape.

## What it does

- **Scan**: QR, EAN-13/8, UPC-A/E, Code 128/39/93, ITF, Codabar, Data Matrix, PDF417 and Aztec, with
  torch, tap to focus and pinch to zoom. White-on-black QR codes are read; white-on-black barcodes
  are not.
- **Single** mode shows each code as it is found. **Batch** mode keeps a running list with counts,
  which survives the app being closed.
- **Image**: pick a picture; every code in it is listed.
- **Actions** by content: links (never opened by themselves; look-alike site names are flagged),
  Wi-Fi networks, contacts, phone numbers, SMS, e-mail, places, product codes and text.
- **History**: search, favourites, delete, export.
- **Generate**: QR (text, link, Wi-Fi, contact), Code 128 and EAN-13, saved as PNG to
  `Pictures/CodeDeck` or shared.

## CSV files

History and batch export as CSV (RFC 4180, UTF-8 with a byte order mark, CRLF). Columns: `date`
(dd MMM yyyy), `time`, `format`, `type`, `value` and, for a batch, `count`. Dates are always en-ZA.
A value that starts with `=`, `+`, `-` or `@` gets a leading apostrophe, so a scanned code can't run
as a spreadsheet formula.

- **Excel shows long numeric codes (EAN, ITF…) in scientific notation** if you just double-click the
  file. Import it instead (Data › From Text/CSV) and set the `value` column to **Text**.
- A Wi-Fi code's value includes the network password. Take care where you send the file.

## Permissions and privacy

| Permission | Why |
| --- | --- |
| `CAMERA` | Live scanning |
| `VIBRATE` | Buzz on a scan |
| `WRITE_EXTERNAL_STORAGE` (Android 9 and older only) | Saving a made code to Pictures |

ML Kit's libraries ask for `INTERNET` and `ACCESS_NETWORK_STATE` to send usage figures; the manifest
removes both, so the app can't open a network connection. Links, web search and the About section's
buttons are handed to other apps. Android backup is off, because the history can hold Wi-Fi
passwords.

The manifest also leaves out Google's DataTransport uploader (two services and a receiver that ML Kit
brings in). With no network access it kept failing to schedule its upload and logged a warning each
time. Scanning does not need it.

(`aapt` also lists `za.co.hbit.codedeck.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`. AndroidX adds it:
it is the app's own, private permission and gives it no access to anything.)

## Build

Needs the Android SDK (API 37) and a JDK 17 or newer. The first build downloads Gradle and the
libraries. Signing uses the Toolify keystore; put these in the git-ignored `android/local.properties`:

```
sdk.dir=/Users/<you>/Library/Android/sdk
TOOLIFY_ANDROID_KEYSTORE_FILE=/Users/<you>/Documents/AndroidKeys/toolify-release.jks
TOOLIFY_ANDROID_KEYSTORE_PASSWORD=…
TOOLIFY_ANDROID_KEY_ALIAS=…
TOOLIFY_ANDROID_KEY_PASSWORD=…
```

```bash
scripts/build-apk.sh
```

The APK is written to `releases/android/CodeDeck <version>.apk`. `versionCode` is the commit count.

## Install

Turn on USB or wireless debugging on the phone, then:

```bash
scripts/build-apk.sh --install
```

Install with adb only. Don't uninstall to update: that wipes the history.

## Tests

```bash
cd android && ./gradlew testDebugUnitTest
```

JVM tests cover the content parser, the Wi-Fi and contact writers, EAN-13 check digits, CSV, batch
and repeat-scan rules, and a round trip of every generated symbology through ZXing's reader.

## Code

Gradle project in `android/`, one module, under `za/co/hbit/codedeck/`:

| Package | What |
| --- | --- |
| `scan` | Camera frame analyser, ML Kit decoder, scan gate, batch |
| `parse` | Pure Kotlin: what a value is, Wi-Fi and contact writers |
| `history` | Room database |
| `generate` | ZXing symbols, PNG rendering and saving |
| `export` | CSV and en-ZA dates |
| `about` | The About section shared with Hardus's other apps |
| `ui` | Compose screens; popups instead of pages |
| `settings` | DataStore |
