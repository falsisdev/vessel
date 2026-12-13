# Vessel for Apple Platforms (`apps/apple` — iOS, iPadOS & macOS)

Native SwiftUI application sharing the Rust `crates/vessel-ffi` (UniFFI) core engine across **iOS 17+**, **iPadOS 17+**, and **macOS 14+**.

## Free Distribution (Zero Cost — \$0)

Vessel iOS/iPadOS is distributed **100% free** without a paid Apple Developer account via **SideStore** / **AltStore Classic** and direct GitHub Releases `.ipa`:

- **AltStore / SideStore Source URL:**
  `https://raw.githubusercontent.com/falsisdev/vessel/main/altstore-source.json`
- Add this URL inside **SideStore** (recommended: auto-refreshes over Wi-Fi with no PC needed) or **AltStore Classic** to install and receive one-tap updates straight from GitHub Releases.
- Direct unsigned `.ipa` builds are also attached to every GitHub Release for **TrollStore** and custom signing tools.

## Local Development

```bash
brew install xcodegen
./apps/apple/scripts/build-xcframework.sh
cd apps/apple && xcodegen generate
open Vessel.xcodeproj
```
