#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
VERSION="${1:?usage: package.sh <version> <binary> <output-dir> <arch>}"
BINARY="${2:?missing binary path}"
OUTPUT="${3:?missing output directory}"
ARCH="${4:?missing architecture}"
STAGE="$(mktemp -d)"
trap 'rm -rf "$STAGE"' EXIT

case "$ARCH" in
  x86_64|amd64) DEB_ARCH=amd64; RPM_ARCH=x86_64 ;;
  aarch64|arm64) DEB_ARCH=arm64; RPM_ARCH=aarch64 ;;
  *) echo "Unsupported Linux architecture: $ARCH" >&2; exit 2 ;;
esac
DEB_VERSION="${VERSION/-/~}"
RPM_VERSION="${VERSION//-/.}"
[[ -f "$BINARY" ]] || { echo "Missing executable: $BINARY" >&2; exit 1; }
mkdir -p "$OUTPUT" "$STAGE/usr/bin" "$STAGE/usr/share/applications" \
  "$STAGE/usr/share/icons/hicolor/512x512/apps" "$STAGE/usr/share/metainfo" \
  "$STAGE/usr/share/doc/audify"
install -m 755 "$BINARY" "$STAGE/usr/bin/audify"
install -m 644 "$ROOT/assets/linux/icons/hicolor/512x512/apps/audify.png" "$STAGE/usr/share/icons/hicolor/512x512/apps/audify.png"
sed 's/^Icon=audify$/Icon=audify/' "$ROOT/assets/linux/audify.desktop" > "$STAGE/usr/share/applications/audify.desktop"
sed -e "s/@VERSION@/$VERSION/g" -e "s/@DATE@/$(date -I)/g" \
  "$ROOT/packaging/flatpak/io.github.nolight132.sonora.metainfo.xml" \
  > "$STAGE/usr/share/metainfo/io.github.nolight132.sonora.metainfo.xml"
"$ROOT/scripts/install-licenses.sh" "$STAGE/usr/share/doc/audify"

if command -v fpm >/dev/null 2>&1; then
  fpm -s dir -t deb -n audify -v "$DEB_VERSION" -a "$DEB_ARCH" \
    --description "Audify native music streaming client" --license "GPL-3.0-or-later" \
    --url "https://github.com/sachit1751-art/Audify" \
    --depends "libasound2 | libasound2t64" --depends libfontconfig1 --depends libfreetype6 \
    --depends "libglib2.0-0 | libglib2.0-0t64" --depends "libgtk-3-0 | libgtk-3-0t64" --depends libx11-6 \
    --depends libxkbcommon0 --depends libwayland-client0 --depends libvulkan1 \
    --depends libdbus-1-3 \
    -C "$STAGE" -p "$OUTPUT/audify_${VERSION}_${DEB_ARCH}.deb" .
  fpm -s dir -t rpm -n audify -v "$RPM_VERSION" -a "$RPM_ARCH" \
    --description "Audify native music streaming client" --license "GPL-3.0-or-later" \
    --url "https://github.com/sachit1751-art/Audify" \
    --depends alsa-lib --depends fontconfig --depends freetype \
    --depends glib2 --depends gtk3 --depends libX11 --depends libxkbcommon \
    --depends wayland --depends vulkan-loader --depends dbus-libs \
    -C "$STAGE" -p "$OUTPUT/audify-${VERSION}.${RPM_ARCH}.rpm" .
else
  echo "fpm is required to create .deb and .rpm packages" >&2
  exit 1
fi

if [[ "$ARCH" == x86_64 || "$ARCH" == amd64 || "$ARCH" == aarch64 || "$ARCH" == arm64 ]]; then
  APPDIR="$STAGE/AppDir"
  mkdir -p "$APPDIR/usr/bin" "$APPDIR/usr/share/icons/hicolor/512x512/apps"
  cp "$STAGE/usr/bin/audify" "$APPDIR/usr/bin/audify"
  cp "$STAGE/usr/share/icons/hicolor/512x512/apps/audify.png" "$APPDIR/audify.png"
  cp "$STAGE/usr/share/applications/audify.desktop" "$APPDIR/audify.desktop"
  cp -R "$STAGE/usr/share" "$APPDIR/usr/"
  cat > "$APPDIR/AppRun" <<'APPRUN'
#!/bin/sh
HERE="$(dirname "$(readlink -f "$0")")"
exec "$HERE/usr/bin/audify" "$@"
APPRUN
  chmod +x "$APPDIR/AppRun"
  if [[ -x "${APPIMAGETOOL:-}" ]]; then
    APPIMAGE_EXTRACT_AND_RUN=1 "$APPIMAGETOOL" "$APPDIR" "$OUTPUT/Audify-$VERSION-$ARCH.AppImage"
  else
    echo "APPIMAGETOOL must point to the downloaded appimagetool executable" >&2
    exit 1
  fi
fi

echo "Linux packages written to $OUTPUT"
