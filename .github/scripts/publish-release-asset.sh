#!/usr/bin/env bash
set -euo pipefail

# Idempotently ensures a GitHub Release exists for a tag (creating it immediately
# with the Download Guide + auto-generated release notes if missing) and uploads
# one or more release assets with --clobber.
#
# Usage:
#   bash .github/scripts/publish-release-asset.sh <tag> <file1> [file2 ...]
#
# Requires GH_TOKEN (or GITHUB_TOKEN) in the environment.

if [ "$#" -lt 2 ]; then
  echo "Usage: $0 <tag> <file1> [file2 ...]" >&2
  exit 1
fi

TAG="$1"
shift

FILES=()
for path in "$@"; do
  if [ -f "$path" ]; then
    FILES+=("$path")
  else
    echo "Warning: skipping missing file: $path" >&2
  fi
done

if [ "${#FILES[@]}" -eq 0 ]; then
  echo "Error: no valid files to upload for tag '$TAG'." >&2
  exit 1
fi

export GH_TOKEN="${GH_TOKEN:-${GITHUB_TOKEN:-}}"
if [ -z "$GH_TOKEN" ]; then
  echo "Error: GH_TOKEN or GITHUB_TOKEN must be set." >&2
  exit 1
fi

GUIDE_FILE=".github/release-download-guide.md"
PRERELEASE_ARGS=()
if [[ "$TAG" == *-* ]]; then
  PRERELEASE_ARGS+=(--prerelease)
fi

ensure_release() {
  local attempt
  for attempt in 1 2 3 4 5; do
    if gh release view "$TAG" >/dev/null 2>&1; then
      echo "Release '$TAG' already exists; appending assets."
      return 0
    fi

    echo "Release '$TAG' not found (attempt $attempt/5); creating it now..."
    if [ -f "$GUIDE_FILE" ]; then
      if gh release create "$TAG" \
        --title "Vessel $TAG" \
        --notes-file "$GUIDE_FILE" \
        --generate-notes \
        "${PRERELEASE_ARGS[@]}"; then
        echo "Created release '$TAG' with download guide and generated notes."
        return 0
      fi
    else
      if gh release create "$TAG" \
        --title "Vessel $TAG" \
        --generate-notes \
        "${PRERELEASE_ARGS[@]}"; then
        echo "Created release '$TAG' with generated notes."
        return 0
      fi
    fi

    # Another parallel build job may have created the release concurrently.
    sleep $((attempt * 2))
  done

  gh release view "$TAG" >/dev/null 2>&1
}

upload_assets() {
  local attempt
  for attempt in 1 2 3 4; do
    echo "Uploading ${#FILES[@]} asset(s) to release '$TAG' (attempt $attempt/4):"
    printf '  - %s\n' "${FILES[@]}"
    if gh release upload "$TAG" "${FILES[@]}" --clobber; then
      echo "Successfully uploaded assets to release '$TAG'."
      return 0
    fi
    sleep $((attempt * 3))
  done

  echo "Error: failed to upload assets to release '$TAG' after 4 attempts." >&2
  exit 1
}

ensure_release
upload_assets
