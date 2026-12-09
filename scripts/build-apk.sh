#!/usr/bin/env bash
# Build the signed release APK of CodeDeck, copy it to releases/android/ and (optionally)
# install it with `adb install -r --user current`.
#
#   scripts/build-apk.sh            build "releases/android/CodeDeck <version>.apk"
#   scripts/build-apk.sh --install  …and install it on the connected phone
#
# Signing uses the Toolify keystore, exactly like Toolify and DroidDeck: put these in the
# git-ignored android/local.properties (or the environment):
#   TOOLIFY_ANDROID_KEYSTORE_FILE=/Users/<you>/Documents/AndroidKeys/toolify-release.jks
#   TOOLIFY_ANDROID_KEYSTORE_PASSWORD=…
#   TOOLIFY_ANDROID_KEY_ALIAS=…
#   TOOLIFY_ANDROID_KEY_PASSWORD=…
# The keystore never goes in this repo.
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT/android"

# Gradle needs a full JDK 17 or newer (with jlink).
if [[ -z "${JAVA_HOME:-}" || ! -x "${JAVA_HOME}/bin/jlink" ]]; then
  for c in /Library/Java/JavaVirtualMachines/temurin-21.jdk/Contents/Home \
    /opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home /usr/lib/jvm/java-21-openjdk; do
    if [[ -x "$c/bin/jlink" ]]; then export JAVA_HOME="$c"; break; fi
  done
fi
[[ -x "${JAVA_HOME:-/nonexistent}/bin/jlink" ]] || { echo "Need a JDK 17 or newer with jlink" >&2; exit 1; }

SDK="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
[[ -d "$SDK" ]] || SDK="$HOME/Android/Sdk"
if [[ ! -f local.properties ]] || ! grep -q '^sdk.dir=' local.properties; then
  echo "sdk.dir=$SDK" >> local.properties
fi
if ! grep -q '^TOOLIFY_ANDROID_KEYSTORE_FILE=' local.properties && [[ -z "${TOOLIFY_ANDROID_KEYSTORE_FILE:-}" ]]; then
  echo "Signing not configured: add TOOLIFY_ANDROID_KEYSTORE_FILE/PASSWORD/KEY_ALIAS/KEY_PASSWORD to android/local.properties" >&2
  exit 1
fi

# Version code = commit count.
export CODEDECK_VERSION_CODE="${CODEDECK_VERSION_CODE:-$(git -C "$ROOT" rev-list --count HEAD)}"

./gradlew assembleRelease

APK="$ROOT/android/app/build/outputs/apk/release/app-release.apk"
BUILD_TOOLS="$SDK/build-tools/$(ls "$SDK/build-tools" | sort -V | tail -1)"
"$BUILD_TOOLS/apksigner" verify --print-certs "$APK" | grep -E 'certificate (DN|SHA-256)' || true

VERSION="$(sed -n 's/^ *versionName = "\(.*\)"$/\1/p' app/build.gradle.kts | head -1)"
mkdir -p "$ROOT/releases/android"
OUT="$ROOT/releases/android/CodeDeck $VERSION.apk"
cp "$APK" "$OUT"
echo "Built $OUT (versionCode $CODEDECK_VERSION_CODE)"

if [[ "${1:-}" == "--install" ]]; then
  ADB=("$SDK/platform-tools/adb")
  [[ -x "${ADB[0]}" ]] || ADB=(adb)
  # While DroidDeck is running its own adb server holds the USB interface, so no device
  # shows on the usual one. Use DroidDeck's adb and port then.
  if ! "${ADB[@]}" devices | awk 'NR>1 && $2=="device"' | grep -q .; then
    DROIDDECK_ADB="$HOME/Documents/Coding Projects/DroidDeck/vendor/platform-tools/adb"
    if pgrep -xq DroidDeck && [[ -x "$DROIDDECK_ADB" ]]; then ADB=("$DROIDDECK_ADB" -P 5038); fi
  fi
  # `--user current` keeps Samsung's Dual Messenger profile from getting a copy.
  "${ADB[@]}" install -r --user current "$OUT"
fi
