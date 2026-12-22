#!/bin/sh
# Downloads the Nothing Glyph Matrix SDK from a pinned commit and checks its SHA-256.
# The SDK is under Nothing's own licence (non-commercial, no redistribution), so it is not in git.
set -eu
COMMIT=999b1143a6bff0dd79db11d21b92c15c56a346b1
SHA256=be00ee9cd7115f6b11984c6e31fe98e298fb726940d1555063610685ef3bbf29
NAME=glyph-matrix-sdk-2.0.aar
DEST="$(cd "$(dirname "$0")/.." && pwd)/app/libs"

check() {
    if command -v sha256sum >/dev/null 2>&1; then actual=$(sha256sum "$1"); else actual=$(shasum -a 256 "$1"); fi
    [ "${actual%% *}" = "$SHA256" ]
}

mkdir -p "$DEST"
if [ -f "$DEST/$NAME" ] && check "$DEST/$NAME"; then echo "$NAME already present"; exit 0; fi
TMP=$(mktemp)
trap 'rm -f "$TMP"' EXIT
curl -fsSL -o "$TMP" "https://raw.githubusercontent.com/Nothing-Developer-Programme/GlyphMatrix-Developer-Kit/$COMMIT/$NAME"
check "$TMP" || { echo "SHA-256 mismatch for $NAME" >&2; exit 1; }
mv "$TMP" "$DEST/$NAME"
chmod 644 "$DEST/$NAME"
echo "Downloaded $DEST/$NAME"
