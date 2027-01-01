#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
VERSION="${1:?usage: build-app.sh <version> <binary> <output-dir> [architecture]}"
BINARY="${2:?missing binary path}"
OUTPUT="${3:?missing output directory}"
ARCH="${4:-$(uname -m)}"
APP="$OUTPUT/Audify.app"

case "$ARCH" in
  arm64|aarch64) ARCH=arm64 ;;
  x86_64|amd64) ARCH=x86_64 ;;
  universal) ARCH=universal; lipo -verify_arch arm64 x86_64 "$BINARY" ;;
  *) echo "Unsupported macOS architecture: $ARCH" >&2; exit 2 ;;
esac

[[ -f "$BINARY" ]] || { echo "Missing executable: $BINARY" >&2; exit 1; }
command -v plutil >/dev/null
command -v hdiutil >/dev/null

rm -rf "$APP"
mkdir -p "$APP/Contents/MacOS" "$APP/Contents/Resources"
install -m 755 "$BINARY" "$APP/Contents/MacOS/audify"
SHORT_VERSION="${VERSION%%-*}"
BUILD_NUMBER="$(printf '%s' "$VERSION" | sed -E 's/[^0-9.]/./g; s/\.+/./g; s/\.$//')"
sed -e "s/@VERSION@/$SHORT_VERSION/g" -e "s/@BUILD_NUMBER@/$BUILD_NUMBER/g" \
  "$ROOT/assets/macos/Info.plist" > "$APP/Contents/Info.plist"
install -m 644 "$ROOT/assets/macos/sonora.icns" "$APP/Contents/Resources/sonora.icns"
install -m 644 "$ROOT/assets/macos/Assets.car" "$APP/Contents/Resources/Assets.car"
"$ROOT/scripts/install-licenses.sh" "$APP/Contents/Resources/licenses"
plutil -lint "$APP/Contents/Info.plist"

# Signing is optional for local/test artifacts. Public distribution should configure
# AUDIFY_MACOS_SIGNING_IDENTITY and the notarization credentials in GitHub Actions secrets.
if [[ -n "${AUDIFY_MACOS_SIGNING_IDENTITY:-}" ]]; then
  codesign --force --options runtime --timestamp \
    --entitlements "$ROOT/assets/macos/sonora.entitlements" \
    --sign "$AUDIFY_MACOS_SIGNING_IDENTITY" "$APP/Contents/MacOS/audify"
  codesign --force --options runtime --timestamp \
    --entitlements "$ROOT/assets/macos/sonora.entitlements" \
    --sign "$AUDIFY_MACOS_SIGNING_IDENTITY" "$APP"
  codesign --verify --deep --strict --verbose=2 "$APP"
fi

mkdir -p "$OUTPUT"
DMG="$OUTPUT/Audify-$VERSION-macos.dmg"
DMG_ROOT="$(mktemp -d)"
trap 'rm -rf "$DMG_ROOT"' EXIT
ditto "$APP" "$DMG_ROOT/Audify.app"
ln -s /Applications "$DMG_ROOT/Applications"
rm -f "$DMG"
hdiutil create -volname Audify -srcfolder "$DMG_ROOT" -ov -format UDZO "$DMG"

if [[ -n "${AUDIFY_MACOS_SIGNING_IDENTITY:-}" ]]; then
  codesign --force --timestamp --sign "$AUDIFY_MACOS_SIGNING_IDENTITY" "$DMG"
  codesign --verify --verbose=2 "$DMG"
fi

if [[ -n "${AUDIFY_NOTARY_PROFILE:-}" ]]; then
  xcrun notarytool submit "$DMG" --keychain-profile "$AUDIFY_NOTARY_PROFILE" --wait
  xcrun stapler staple "$DMG"
  xcrun stapler validate "$DMG"
fi

MOUNT="$(mktemp -d)"
trap 'hdiutil detach "$MOUNT" -quiet >/dev/null 2>&1 || true; rm -rf "$DMG_ROOT" "$MOUNT"' EXIT
hdiutil attach -quiet -nobrowse -readonly -noautoopen -mountpoint "$MOUNT" "$DMG"
test -x "$MOUNT/Audify.app/Contents/MacOS/audify"
plutil -lint "$MOUNT/Audify.app/Contents/Info.plist"
hdiutil detach -quiet "$MOUNT"

echo "Created $DMG"
