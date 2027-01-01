#!/bin/bash
set -euo pipefail

if [ "$#" -ne 3 ]; then
  echo "usage: $0 <ostree repo> <tag> <out dir>" >&2
  exit 1
fi

REPO="$1"
TAG="$2"
OUT="$3"
APP=io.github.nolight132.sonora
BRANCH=stable
RUNTIME_REPO=https://flathub.org/repo/flathub.flatpakrepo

SCRIPT_DIR="$(dirname "$(readlink -f "$0")")"
URL="${AUDIFY_FLATPAK_REPO_URL:-}"
GPG_KEY="${AUDIFY_FLATPAK_GPG_KEY:-}"
if [ -z "$URL" ] || [ -z "$GPG_KEY" ]; then
  echo "Set AUDIFY_FLATPAK_REPO_URL and AUDIFY_FLATPAK_GPG_KEY (base64-encoded) for the published Audify OSTree repository." >&2
  exit 1
fi
KEYRING="$(mktemp)"
trap 'rm -f "$KEYRING"' EXIT
printf '%s' "$GPG_KEY" | base64 -d > "$KEYRING"

mkdir -p "$OUT" "$REPO/tmp" "$REPO/refs/remotes" "$REPO/refs/mirrors"

ARCHES="$(ostree refs --repo="$REPO" | sed -n "s#^app/$APP/\([^/]*\)/$BRANCH\$#\1#p")"
if [ -z "$ARCHES" ]; then
  echo "no $APP refs in $REPO" >&2
  exit 1
fi

for arch in $ARCHES; do
  bundle="$OUT/audify-$TAG-$arch.flatpak"
  echo "==> $bundle"
  flatpak build-bundle \
    --arch="$arch" \
    --repo-url="$URL" \
    --runtime-repo="$RUNTIME_REPO" \
    --gpg-keys="$KEYRING" \
    "$REPO" "$bundle" "$APP" "$BRANCH"
done
