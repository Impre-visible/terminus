#!/usr/bin/env bash
# Vérifie une IPA : binaire arm64, UIBackgroundModes contient location, versions attendues.
# Usage : scripts/verify-ipa.sh <fichier.ipa> <nom de l'app> <version attendue> <build attendu> [background]
# Avec « background », exige aussi UIBackgroundModes = location.
set -euo pipefail

IPA="${1:?ipa}"
APP_NAME="${2:?nom de l app}"
VERSION="${3:?version}"
BUILD="${4:?build}"
NEEDS_BG="${5:-}"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT

unzip -q "$IPA" -d "$TMP"
APP="$TMP/Payload/$APP_NAME.app"
fail() { echo "::error::$1"; exit 1; }

[ -f "$APP/$APP_NAME" ] || fail "binaire $APP_NAME absent de l'IPA"
ARCHS="$(lipo -archs "$APP/$APP_NAME")"
echo "Architectures : $ARCHS"
[[ " $ARCHS " == *" arm64 "* ]] || fail "le binaire n'est pas arm64 ($ARCHS)"

PLIST="$APP/Info.plist"
if [ "$NEEDS_BG" = "background" ]; then
  MODES="$(plutil -extract UIBackgroundModes json -o - "$PLIST" || true)"
  echo "UIBackgroundModes : $MODES"
  [[ "$MODES" == *'"location"'* ]] || fail "UIBackgroundModes ne contient pas location"
  plutil -extract NSLocationWhenInUseUsageDescription raw -o - "$PLIST" >/dev/null || fail "NSLocationWhenInUseUsageDescription absent"
fi

GOT_VERSION="$(plutil -extract CFBundleShortVersionString raw -o - "$PLIST")"
GOT_BUILD="$(plutil -extract CFBundleVersion raw -o - "$PLIST")"
GOT_ID="$(plutil -extract CFBundleIdentifier raw -o - "$PLIST")"
echo "Version $GOT_VERSION ($GOT_BUILD), bundle id $GOT_ID"
[ "$GOT_VERSION" = "$VERSION" ] || fail "CFBundleShortVersionString $GOT_VERSION au lieu de $VERSION"
[ "$GOT_BUILD" = "$BUILD" ] || fail "CFBundleVersion $GOT_BUILD au lieu de $BUILD"
echo "IPA valide."
