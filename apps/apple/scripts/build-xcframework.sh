#!/usr/bin/env bash
set -euo pipefail

# Builds crates/vessel-ffi into an Apple Silicon Swift XCFramework:
# - iOS arm64 (aarch64-apple-ios)
# - macOS Apple Silicon (aarch64-apple-darwin)
# and generates UniFFI Swift bindings into apps/apple/Generated/{Swift,Headers}.
#
# Usage:
#   bash apps/apple/scripts/build-xcframework.sh          # builds both iOS & macOS arm64
#   bash apps/apple/scripts/build-xcframework.sh --ios    # builds iOS arm64 only
#   bash apps/apple/scripts/build-xcframework.sh --macos  # builds macOS arm64 only

MODE="${1:---all}"
BUILD_IOS=false
BUILD_MACOS=false

case "$MODE" in
  --all)
    BUILD_IOS=true
    BUILD_MACOS=true
    ;;
  --ios)
    BUILD_IOS=true
    ;;
  --macos)
    BUILD_MACOS=true
    ;;
  *)
    echo "Usage: $0 [--all|--ios|--macos]" >&2
    exit 1
    ;;
esac

ROOT_DIR="$(cd "$(dirname "$0")/../../.." && pwd)"
OUT_DIR="$ROOT_DIR/apps/apple/Generated"
SWIFT_DIR="$OUT_DIR/Swift"
HEADERS_DIR="$OUT_DIR/Headers"

rm -rf "$OUT_DIR"
mkdir -p "$SWIFT_DIR" "$HEADERS_DIR"

export MACOSX_DEPLOYMENT_TARGET=14.0
export IPHONEOS_DEPLOYMENT_TARGET=17.0

TARGETS=()
if [ "$BUILD_IOS" = true ]; then
  TARGETS+=(aarch64-apple-ios)
fi
if [ "$BUILD_MACOS" = true ]; then
  TARGETS+=(aarch64-apple-darwin)
fi

rustup target add "${TARGETS[@]}" >/dev/null 2>&1 || true

XCFRAMEWORK_ARGS=()
BINDGEN_LIB=""

if [ "$BUILD_IOS" = true ]; then
  echo "==> Building vessel-ffi for aarch64-apple-ios..."
  cargo build --manifest-path "$ROOT_DIR/Cargo.toml" -p vessel-ffi --release --target aarch64-apple-ios
  XCFRAMEWORK_ARGS+=(-library "$ROOT_DIR/target/aarch64-apple-ios/release/libvessel_ffi.a" -headers "$HEADERS_DIR")
  BINDGEN_LIB="$ROOT_DIR/target/aarch64-apple-ios/release/libvessel_ffi.a"
fi

if [ "$BUILD_MACOS" = true ]; then
  echo "==> Building vessel-ffi for aarch64-apple-darwin..."
  cargo build --manifest-path "$ROOT_DIR/Cargo.toml" -p vessel-ffi --release --target aarch64-apple-darwin
  XCFRAMEWORK_ARGS+=(-library "$ROOT_DIR/target/aarch64-apple-darwin/release/libvessel_ffi.a" -headers "$HEADERS_DIR")
  BINDGEN_LIB="$ROOT_DIR/target/aarch64-apple-darwin/release/libvessel_ffi.dylib"
fi

echo "==> Generating UniFFI Swift bindings from $BINDGEN_LIB..."
BINDGEN_TMP="$OUT_DIR/bindgen-tmp"
mkdir -p "$BINDGEN_TMP"

cargo run --manifest-path "$ROOT_DIR/Cargo.toml" -p vessel-ffi --bin uniffi-bindgen -- \
  generate --library "$BINDGEN_LIB" --crate vessel_ffi --language swift --no-format --out-dir "$BINDGEN_TMP"

cp "$BINDGEN_TMP"/*.swift "$SWIFT_DIR/"
cp "$BINDGEN_TMP"/*.h "$HEADERS_DIR/"
if [ -f "$BINDGEN_TMP/vessel_ffiFFI.modulemap" ]; then
  cp "$BINDGEN_TMP/vessel_ffiFFI.modulemap" "$HEADERS_DIR/module.modulemap"
elif ls "$BINDGEN_TMP"/*.modulemap >/dev/null 2>&1; then
  cp "$(ls "$BINDGEN_TMP"/*.modulemap | head -n 1)" "$HEADERS_DIR/module.modulemap"
fi
rm -rf "$BINDGEN_TMP"

echo "==> Packaging VesselFFI.xcframework..."
xcodebuild -create-xcframework \
  "${XCFRAMEWORK_ARGS[@]}" \
  -output "$OUT_DIR/VesselFFI.xcframework"

echo "Built VesselFFI.xcframework -> $OUT_DIR/VesselFFI.xcframework"
