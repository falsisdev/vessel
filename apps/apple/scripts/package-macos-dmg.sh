#!/usr/bin/env bash
set -euo pipefail

# Packages Vessel.app (macOS Universal) into a clean distributable .dmg with /Applications symlink.
APP_PATH="${1:?Usage: package-macos-dmg.sh <path/to/Vessel.app> <output.dmg>}"
OUT_DMG="${2:?Usage: package-macos-dmg.sh <path/to/Vessel.app> <output.dmg>}"

if [ ! -d "$APP_PATH" ]; then
  echo "App bundle not found at: $APP_PATH" >&2
  exit 1
fi

STAGE_DIR="$(mktemp -d)"
trap 'rm -rf "$STAGE_DIR"' EXIT

cp -R "$APP_PATH" "$STAGE_DIR/Vessel Native.app"
ln -s /Applications "$STAGE_DIR/Applications"

mkdir -p "$(dirname "$OUT_DMG")"
rm -f "$OUT_DMG"

hdiutil create \
  -volname "Vessel Native" \
  -srcfolder "$STAGE_DIR" \
  -ov \
  -format UDZO \
  "$OUT_DMG"

echo "Created macOS DMG -> $OUT_DMG"
