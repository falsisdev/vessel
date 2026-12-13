#!/usr/bin/env bash
set -euo pipefail

# Builds crates/vessel-ffi into a multi-platform Swift XCFramework (iOS + macOS)
# and generates UniFFI Swift bindings into apps/apple/Generated/.
ROOT_DIR="$(cd "$(dirname "$0")/../../.." && pwd)"
OUT_DIR="$ROOT_DIR/apps/apple/Generated"
mkdir -p "$OUT_DIR"

rustup target add aarch64-apple-ios aarch64-apple-darwin x86_64-apple-darwin >/dev/null 2>&1 || true

cargo build --manifest-path "$ROOT_DIR/Cargo.toml" -p vessel-ffi --release --target aarch64-apple-ios
cargo build --manifest-path "$ROOT_DIR/Cargo.toml" -p vessel-ffi --release --target aarch64-apple-darwin

cargo run --manifest-path "$ROOT_DIR/Cargo.toml" -p vessel-ffi --bin uniffi-bindgen -- \
  generate --library "$ROOT_DIR/target/aarch64-apple-darwin/release/libvessel_ffi.dylib" \
  --language swift --out-dir "$OUT_DIR"

rm -rf "$OUT_DIR/VesselFFI.xcframework"
xcodebuild -create-xcframework \
  -library "$ROOT_DIR/target/aarch64-apple-ios/release/libvessel_ffi.a" -headers "$OUT_DIR" \
  -library "$ROOT_DIR/target/aarch64-apple-darwin/release/libvessel_ffi.a" -headers "$OUT_DIR" \
  -output "$OUT_DIR/VesselFFI.xcframework"

echo "Built VesselFFI.xcframework -> $OUT_DIR/VesselFFI.xcframework"
