#!/usr/bin/env bash
set -euo pipefail

# Generate update.json for GitHub Releases from built release APKs.
# Example:
#   ./scripts/generate-update-manifest.sh \
#     --tag v3.0.1 \
#     --min-supported 42165 \
#     --notes "Bug fixes and call reliability improvements."
#
# Then publish with GitHub CLI:
#   gh release create v3.0.1 update.json build/outputs/apk/conversationsFree/release/*.apk

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_ROOT="$(cd "$SCRIPT_DIR/.." && pwd)"

APK_DIR="$PROJECT_ROOT/build/outputs/apk/conversationsFree/release"
OUTPUT_FILE="$PROJECT_ROOT/update.json"
VERSION_CODE=""
VERSION_NAME=""
MIN_SUPPORTED_CODE="0"
RELEASE_NOTES=""
TAG=""
REPO=""

usage() {
    cat <<EOF
Usage: $(basename "$0") [options]

Generates an update.json manifest with SHA-256 checksums for GitHub Releases.

Options:
  --tag <tag>                GitHub release tag (e.g. v3.0.1). Default: v<versionName>
  --repo <owner/repo>        GitHub repository (auto-detected from git remote 'origin')
  --version-code <int>       Base appVersionCode (auto-read from build.gradle.kts)
  --version-name <str>       appVersionName (auto-read from build.gradle.kts)
  --min-supported <int>      Minimum required base versionCode; older clients are force-updated (default: 0)
  --notes <text>             Release notes shown in the in-app update dialog
  --apk-dir <dir>            Directory containing signed release APKs (default: build/outputs/apk/conversationsFree/release)
  -o, --output <file>        Output manifest path (default: ./update.json)
  -h, --help                 Show this help message
EOF
}

while [[ $# -gt 0 ]]; do
    case "$1" in
        --tag) TAG="$2"; shift 2 ;;
        --repo) REPO="$2"; shift 2 ;;
        --version-code) VERSION_CODE="$2"; shift 2 ;;
        --version-name) VERSION_NAME="$2"; shift 2 ;;
        --min-supported) MIN_SUPPORTED_CODE="$2"; shift 2 ;;
        --notes) RELEASE_NOTES="$2"; shift 2 ;;
        --apk-dir) APK_DIR="$2"; shift 2 ;;
        -o|--output) OUTPUT_FILE="$2"; shift 2 ;;
        -h|--help) usage; exit 0 ;;
        *) echo "Error: unknown option '$1'" >&2; usage >&2; exit 1 ;;
    esac
done

if [[ -z "$VERSION_CODE" ]]; then
    VERSION_CODE="$(sed -nE 's/^val appVersionCode = ([0-9]+).*/\1/p' "$PROJECT_ROOT/build.gradle.kts" | head -n1)"
fi
if [[ -z "$VERSION_NAME" ]]; then
    VERSION_NAME="$(sed -nE 's/^val appVersionName = "([^"]+)".*/\1/p' "$PROJECT_ROOT/build.gradle.kts" | head -n1)"
fi
if [[ -z "$TAG" ]]; then
    TAG="v${VERSION_NAME}"
fi
if [[ -z "$REPO" ]]; then
    ORIGIN_URL="$(git -C "$PROJECT_ROOT" remote get-url origin 2>/dev/null || true)"
    REPO="$(printf '%s\n' "$ORIGIN_URL" | sed -nE 's#.*github\.com[:/]([^/]+/[^/.]+)(\.git)?$#\1#p')"
fi

if [[ -z "$VERSION_CODE" || -z "$VERSION_NAME" ]]; then
    echo "Error: could not determine appVersionCode/appVersionName. Pass --version-code and --version-name." >&2
    exit 1
fi
if [[ -z "$REPO" ]]; then
    echo "Error: could not detect GitHub repo from git origin. Pass --repo owner/repo." >&2
    exit 1
fi
if [[ ! -d "$APK_DIR" ]]; then
    echo "Error: APK directory not found: $APK_DIR" >&2
    exit 1
fi

python3 - "$APK_DIR" "$OUTPUT_FILE" "$VERSION_CODE" "$VERSION_NAME" "$MIN_SUPPORTED_CODE" "$RELEASE_NOTES" "$TAG" "$REPO" <<'PY'
import glob
import hashlib
import json
import os
import sys

apk_dir, output_file, version_code, version_name, min_supported, notes, tag, repo = sys.argv[1:9]

apk_files = sorted(glob.glob(os.path.join(apk_dir, "*.apk")))
if not apk_files:
    sys.stderr.write(f"Error: no .apk files found in {apk_dir}\n")
    sys.exit(1)

known_abis = ["arm64-v8a", "armeabi-v7a", "x86_64", "x86", "universal"]
apks = {}

# When a single universal APK is built, normalize its release filename to snikket-<version>.apk
if len(apk_files) == 1:
    single_path = apk_files[0]
    short_name = f"snikket-{version_name}.apk"
    short_path = os.path.join(apk_dir, short_name)
    if os.path.basename(single_path) != short_name and not os.path.exists(short_path):
        import shutil
        shutil.copy2(single_path, short_path)
    apk_files = [short_path]

for path in apk_files:
    filename = os.path.basename(path)
    matched_abi = None
    for abi in known_abis:
        if abi in filename:
            matched_abi = abi
            break
    if matched_abi is None:
        matched_abi = "universal"

    h = hashlib.sha256()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(65536), b""):
            h.update(chunk)

    apks[matched_abi] = {
        "url": f"https://github.com/{repo}/releases/download/{tag}/{filename}",
        "sha256": h.hexdigest(),
        "sizeBytes": os.path.getsize(path),
    }

manifest = {
    "latestVersionCode": int(version_code),
    "latestVersionName": version_name,
    "minSupportedVersionCode": int(min_supported),
    "releaseNotes": notes,
    "releaseUrl": f"https://github.com/{repo}/releases/tag/{tag}",
    "apks": apks,
}

with open(output_file, "w", encoding="utf-8") as f:
    json.dump(manifest, f, indent=2)
    f.write("\n")

print(f"Wrote {output_file} ({len(apks)} APK(s): {', '.join(sorted(apks.keys()))})")
PY
