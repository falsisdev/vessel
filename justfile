# Vessel unified developer command runner (`just <recipe>`)

default:
    @just --list

# Format, lint, and test all Rust crates
check-rust:
    cargo fmt --all -- --check
    cargo clippy --workspace --all-targets -- -D warnings
    cargo test --workspace

# Typecheck and build the Vue 3 desktop frontend
check-desktop:
    pnpm --filter @vessel/desktop build

# Cross-compile Rust JNI libraries + regenerate UniFFI Kotlin bindings
android-jni profile="release":
    bash apps/android/build-rust-jni.sh {{profile}}

# Compile Android Kotlin debug sources
check-android:
    cd apps/android && ./gradlew compileDebugKotlin

# Run full workspace verification (Rust + Desktop + Android)
verify: check-rust check-desktop check-android

# Clean heavy intermediate build caches while preserving git state
clean-caches:
    rm -rf target apps/android/app/build apps/android/.gradle apps/desktop/dist
