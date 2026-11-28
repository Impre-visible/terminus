#!/usr/bin/env bash
# Construit les IPA non signées des applis iOS (macOS + Xcode uniquement).
# Usage : scripts/build-ipa.sh <version> <build> <dossier de sortie> <Scheme>...
# Produit <dossier>/<Scheme>-<version>.ipa pour chaque scheme.
set -euo pipefail

VERSION="${1:?version}"
BUILD="${2:?numéro de build}"
OUT="${3:?dossier de sortie}"
shift 3
[ "$#" -gt 0 ] || { echo "au moins un scheme attendu"; exit 2; }
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"

echo "::group::XCFramework Kotlin"
./gradlew --no-daemon :shared:assembleSharedReleaseXCFramework
echo "::endgroup::"

echo "::group::XcodeGen"
(cd apps/ios && xcodegen generate)
echo "::endgroup::"

mkdir -p "$OUT"
for SCHEME in "$@"; do
  echo "::group::xcodebuild $SCHEME"
  xcodebuild -project apps/ios/Terminus.xcodeproj -scheme "$SCHEME" -configuration Release \
    -sdk iphoneos -destination 'generic/platform=iOS' -derivedDataPath build/ios \
    CODE_SIGNING_ALLOWED=NO CODE_SIGNING_REQUIRED=NO CODE_SIGN_IDENTITY="" \
    MARKETING_VERSION="$VERSION" CURRENT_PROJECT_VERSION="$BUILD" \
    build
  echo "::endgroup::"

  STAGE="build/ipa-stage/$SCHEME"
  rm -rf "$STAGE" && mkdir -p "$STAGE/Payload"
  cp -R "build/ios/Build/Products/Release-iphoneos/$SCHEME.app" "$STAGE/Payload/"
  (cd "$STAGE" && zip -qry "$ROOT/$OUT/$SCHEME-$VERSION.ipa" Payload)
  echo "IPA : $OUT/$SCHEME-$VERSION.ipa"
done
