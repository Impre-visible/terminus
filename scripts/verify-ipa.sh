#!/usr/bin/env bash
# Checks an IPA: arm64 binary, UIBackgroundModes contains location, expected versions.
# Usage: scripts/verify-ipa.sh <file.ipa> <app name> <expected version> <expected build> [background]
# With "background", also requires UIBackgroundModes = location.
set -euo pipefail

IPA="${1:?ipa}"
APP_NAME="${2:?app name}"
VERSION="${3:?version}"
BUILD="${4:?build}"
NEEDS_BG="${5:-}"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT

unzip -q "$IPA" -d "$TMP"
APP="$TMP/Payload/$APP_NAME.app"
fail() { echo "::error::$1"; exit 1; }

[ -f "$APP/$APP_NAME" ] || fail "binary $APP_NAME missing from the IPA"
ARCHS="$(lipo -archs "$APP/$APP_NAME")"
echo "Architectures: $ARCHS"
[[ " $ARCHS " == *" arm64 "* ]] || fail "the binary is not arm64 ($ARCHS)"

PLIST="$APP/Info.plist"
if [ "$NEEDS_BG" = "background" ]; then
  MODES="$(plutil -extract UIBackgroundModes json -o - "$PLIST" || true)"
  echo "UIBackgroundModes: $MODES"
  [[ "$MODES" == *'"location"'* ]] || fail "UIBackgroundModes does not contain location"
  plutil -extract NSLocationWhenInUseUsageDescription raw -o - "$PLIST" >/dev/null || fail "NSLocationWhenInUseUsageDescription missing"
fi

GOT_VERSION="$(plutil -extract CFBundleShortVersionString raw -o - "$PLIST")"
GOT_BUILD="$(plutil -extract CFBundleVersion raw -o - "$PLIST")"
GOT_ID="$(plutil -extract CFBundleIdentifier raw -o - "$PLIST")"
echo "Version $GOT_VERSION ($GOT_BUILD), bundle id $GOT_ID"
[ "$GOT_VERSION" = "$VERSION" ] || fail "CFBundleShortVersionString $GOT_VERSION instead of $VERSION"
[ "$GOT_BUILD" = "$BUILD" ] || fail "CFBundleVersion $GOT_BUILD instead of $BUILD"
echo "IPA is valid."
