#!/usr/bin/env bash
# Construit l'IPA non signée de l'Enregistreur (macOS + Xcode uniquement).
# Usage : scripts/build-ipa.sh <CFBundleShortVersionString> <CFBundleVersion> <nom-du-fichier.ipa>
set -euo pipefail

VERSION="${1:?version}"
BUILD="${2:?numéro de build}"
IPA_NAME="${3:?nom du fichier IPA}"
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"

echo "::group::XCFramework Kotlin"
./gradlew --no-daemon :shared:assembleSharedReleaseXCFramework
echo "::endgroup::"

echo "::group::XcodeGen"
(cd iosApp && xcodegen generate)
echo "::endgroup::"

echo "::group::xcodebuild"
xcodebuild -project iosApp/Enregistreur.xcodeproj -scheme Enregistreur -configuration Release \
  -sdk iphoneos -destination 'generic/platform=iOS' -derivedDataPath build/ios \
  CODE_SIGNING_ALLOWED=NO CODE_SIGNING_REQUIRED=NO CODE_SIGN_IDENTITY="" \
  MARKETING_VERSION="$VERSION" CURRENT_PROJECT_VERSION="$BUILD" \
  build
echo "::endgroup::"

APP="build/ios/Build/Products/Release-iphoneos/Enregistreur.app"
rm -rf build/ipa && mkdir -p build/ipa/Payload
cp -R "$APP" build/ipa/Payload/
(cd build/ipa && zip -qry "$IPA_NAME" Payload)
echo "IPA : build/ipa/$IPA_NAME"
