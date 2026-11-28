#!/usr/bin/env bash
# Vérifie une IPA : binaire arm64, UIBackgroundModes contient location, versions attendues.
# Usage : scripts/verify-ipa.sh <fichier.ipa> <version attendue> <build attendu>
set -euo pipefail

IPA="${1:?ipa}"
VERSION="${2:?version}"
BUILD="${3:?build}"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT

unzip -q "$IPA" -d "$TMP"
APP="$TMP/Payload/Enregistreur.app"
fail() { echo "::error::$1"; exit 1; }

[ -f "$APP/Enregistreur" ] || fail "binaire Enregistreur absent de l'IPA"
ARCHS="$(lipo -archs "$APP/Enregistreur")"
echo "Architectures : $ARCHS"
[[ " $ARCHS " == *" arm64 "* ]] || fail "le binaire n'est pas arm64 ($ARCHS)"

PLIST="$APP/Info.plist"
MODES="$(plutil -extract UIBackgroundModes json -o - "$PLIST" || true)"
echo "UIBackgroundModes : $MODES"
[[ "$MODES" == *'"location"'* ]] || fail "UIBackgroundModes ne contient pas location"

for key in NSLocationWhenInUseUsageDescription NSMotionUsageDescription UIFileSharingEnabled; do
  plutil -extract "$key" raw -o - "$PLIST" >/dev/null || fail "$key absent de l'Info.plist"
done

GOT_VERSION="$(plutil -extract CFBundleShortVersionString raw -o - "$PLIST")"
GOT_BUILD="$(plutil -extract CFBundleVersion raw -o - "$PLIST")"
GOT_ID="$(plutil -extract CFBundleIdentifier raw -o - "$PLIST")"
echo "Version $GOT_VERSION ($GOT_BUILD), bundle id $GOT_ID"
[ "$GOT_VERSION" = "$VERSION" ] || fail "CFBundleShortVersionString $GOT_VERSION au lieu de $VERSION"
[ "$GOT_BUILD" = "$BUILD" ] || fail "CFBundleVersion $GOT_BUILD au lieu de $BUILD"
echo "IPA valide."
