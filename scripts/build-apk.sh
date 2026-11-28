#!/usr/bin/env bash
# Construit les APK de Terminus et Recorder (signés avec la clé de debug, installables directement).
# Usage : scripts/build-apk.sh <version> <build> <dossier de sortie>
# Produit <dossier>/Terminus-<version>.apk et <dossier>/Recorder-<version>.apk, vérifiés avec apkanalyzer si présent.
set -euo pipefail

VERSION="${1:?version}"
BUILD="${2:?numéro de build}"
OUT="${3:?dossier de sortie}"
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"

export TERMINUS_VERSION="$VERSION" TERMINUS_BUILD="$BUILD"
./gradlew --no-daemon :apps:android:terminus:assembleRelease :apps:android:recorder:assembleRelease

mkdir -p "$OUT"
cp apps/android/terminus/build/outputs/apk/release/terminus-release.apk "$OUT/Terminus-$VERSION.apk"
cp apps/android/recorder/build/outputs/apk/release/recorder-release.apk "$OUT/Recorder-$VERSION.apk"

ANALYZER="${ANDROID_HOME:-}/cmdline-tools/latest/bin/apkanalyzer"
for app in Terminus Recorder; do
  APK="$OUT/$app-$VERSION.apk"
  if [ -x "$ANALYZER" ]; then
    GOT="$("$ANALYZER" manifest version-name "$APK")"
    CODE="$("$ANALYZER" manifest version-code "$APK")"
    echo "$app : $GOT ($CODE), $(du -h "$APK" | cut -f1)"
    [ "$GOT" = "$VERSION" ] || { echo "::error::$app versionName $GOT au lieu de $VERSION"; exit 1; }
    [ "$CODE" = "$BUILD" ] || { echo "::error::$app versionCode $CODE au lieu de $BUILD"; exit 1; }
  fi
done
