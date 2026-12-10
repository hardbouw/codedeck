# CodeDeck

QR and barcode scanner for Android. Sideloaded only (no Play Store, no update server).
Kotlin, Jetpack Compose, Material 3, single activity, Room (KSP), DataStore.
`applicationId` `za.co.hbit.codedeck`, minSdk 26. Gradle project in `android/`.

## Rules

- One branch, `main`. Commit directly, no PRs.
- **No GitHub Actions.** Everything builds locally.
- **No keys in git.** Signing values live in the git-ignored `android/local.properties`
  (`TOOLIFY_ANDROID_KEYSTORE_FILE` / `_PASSWORD` / `TOOLIFY_ANDROID_KEY_ALIAS` /
  `TOOLIFY_ANDROID_KEY_PASSWORD`). Never print or commit them.
- Install with **adb only**: `adb install -r --user current`. Never uninstall to update (wipes history).
- No `INTERNET` permission, no analytics, no ads. Check with `aapt dump permissions` on the release APK.
- UI text goes in `res/values/` and `res/values-af/` (both complete). The shared About code is the exception.
- `about/` is shared with Hardus's other apps: only edit `AboutConfig`, the changelog, the libraries
  list and `AboutPalette`. The master copy is `Disk Space App/About Section Export` (read-only here).
- `parse/` stays pure Kotlin (no Android imports) so it is unit tested on the JVM.
- `proguard-rules.pro` keeps ML Kit's component registrars. Without it the release build crashes the
  moment the camera starts (debug builds are fine), so always test the release APK.
- The manifest also removes ML Kit's DataTransport services and receiver: without network access they
  only fail and log. Recheck the merged manifest after upgrading ML Kit.

## Build

```bash
cd android && ./gradlew testDebugUnitTest
```

```bash
scripts/build-apk.sh
```

```bash
scripts/build-apk.sh --install
```

The signed APK is copied to `releases/android/CodeDeck <version>.apk` and committed.
`versionCode` is the commit count (override with `CODEDECK_VERSION_CODE`).

## Release checklist

- [ ] `versionCode` and `versionName` bumped.
- [ ] New `Release` at the top of the changelog, with the credit line (who asked for or reported it)
      and plain-language bullets.
- [ ] Libraries list still matches the release build.
- [ ] Other-apps list matches the other apps (new app added, descriptions current).
- [ ] APK named `CodeDeck <version>.apk`.
