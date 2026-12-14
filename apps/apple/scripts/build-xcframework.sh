#!/usr/bin/env bash
set -euo pipefail

# Builds crates/vessel-ffi into a multi-platform Swift XCFramework:
# - iOS arm64 (aarch64-apple-ios)
# - macOS Universal (aarch64-apple-darwin + x86_64-apple-darwin via lipo)
# and generates UniFFI Swift bindings into apps/apple/Generated/{Swift,Headers}.

ROOT_DIR="$(cd "$(dirname "$0")/../../.." && pwd)"
OUT_DIR="$ROOT_DIR/apps/apple/Generated"
SWIFT_DIR="$OUT_DIR/Swift"
HEADERS_DIR="$OUT_DIR/Headers"
MACOS_UNIVERSAL_DIR="$OUT_DIR/macos-universal"

rm -rf "$OUT_DIR"
mkdir -p "$SWIFT_DIR" "$HEADERS_DIR" "$MACOS_UNIVERSAL_DIR"

rustup target add aarch64-apple-ios aarch64-apple-darwin x86_64-apple-darwin >/dev/null 2>&1 || true

export MACOSX_DEPLOYMENT_TARGET=14.0
export IPHONEOS_DEPLOYMENT_TARGET=17.0

echo "==> Building vessel-ffi for aarch64-apple-ios..."
cargo build --manifest-path "$ROOT_DIR/Cargo.toml" -p vessel-ffi --release --target aarch64-apple-ios

echo "==> Building vessel-ffi for aarch64-apple-darwin..."
cargo build --manifest-path "$ROOT_DIR/Cargo.toml" -p vessel-ffi --release --target aarch64-apple-darwin

echo "==> Building vessel-ffi for x86_64-apple-darwin..."
cargo build --manifest-path "$ROOT_DIR/Cargo.toml" -p vessel-ffi --release --target x86_64-apple-darwin

echo "==> Creating Universal macOS static library via lipo..."
lipo -create \
  "$ROOT_DIR/target/aarch64-apple-darwin/release/libvessel_ffi.a" \
  "$ROOT_DIR/target/x86_64-apple-darwin/release/libvessel_ffi.a" \
  -output "$MACOS_UNIVERSAL_DIR/libvessel_ffi.a"

echo "==> Generating UniFFI Swift bindings..."
BINDGEN_TMP="$OUT_DIR/bindgen-tmp"
mkdir -p "$BINDGEN_TMP"
HOST_ARCH="$(uname -m)"
if [ "$HOST_ARCH" = "arm64" ]; then
  HOST_DYLIB="$ROOT_DIR/target/aarch64-apple-darwin/release/libvessel_ffi.dylib"
else
  HOST_DYLIB="$ROOT_DIR/target/x86_64-apple-darwin/release/libvessel_ffi.dylib"
fi

cargo run --manifest-path "$ROOT_DIR/Cargo.toml" -p vessel-ffi --bin uniffi-bindgen -- \
  generate --library "$HOST_DYLIB" --crate vessel_ffi --language swift --no-format --out-dir "$BINDGEN_TMP"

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
  -library "$ROOT_DIR/target/aarch64-apple-ios/release/libvessel_ffi.a" -headers "$HEADERS_DIR" \
  -library "$MACOS_UNIVERSAL_DIR/libvessel_ffi.a" -headers "$HEADERS_DIR" \
  -output "$OUT_DIR/VesselFFI.xcframework"

rm -rf "$MACOS_UNIVERSAL_DIR"
echo "Built VesselFFI.xcframework -> $OUT_DIR/VesselFFI.xcframework"
