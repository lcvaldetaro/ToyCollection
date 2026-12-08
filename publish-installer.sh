#!/usr/bin/env bash
#
# Publishes one Gepetto Toy Database Manager installer to its GitHub release.
# The download link stays the same, so the website does not change.
#
# Usage:
#   ./publish-installer.sh mac-m1      uploads the Apple silicon DMG
#   ./publish-installer.sh mac-intel   uploads the Intel DMG
#   ./publish-installer.sh windows     uploads the MSI (on Windows, use publish-installer.bat)
#
# Build the installer first. This script uploads the file from
# composeApp/build/outputs/dmg or composeApp/build/outputs/msi.
#
# Needs the GitHub CLI (gh), signed in with "gh auth login".

set -euo pipefail

APP_NAME="Gepetto Toy Database Manager"
REPO="lcvaldetaro/ToyCollection"
TAG="toydatabase-current"
FILE_BASE="toydatabasemanager"

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
OUTPUTS="$SCRIPT_DIR/composeApp/build/outputs"

usage() {
    echo "Usage: $(basename "$0") mac-m1 | mac-intel | windows"
    echo "Publishes one $APP_NAME installer to https://github.com/$REPO/releases/tag/$TAG"
}

fail() {
    echo "ERROR: $*" >&2
    exit 1
}

case "${1:-}" in
    mac-m1)
        FILE_NAME="$FILE_BASE-m1.dmg"
        FILE="$OUTPUTS/dmg/$FILE_NAME"
        EXPECTED_ARCH="arm64"
        PLATFORM="macOS, Apple silicon"
        ;;
    mac-intel)
        FILE_NAME="$FILE_BASE-intel.dmg"
        FILE="$OUTPUTS/dmg/$FILE_NAME"
        EXPECTED_ARCH="x86_64"
        PLATFORM="macOS, Intel"
        ;;
    windows)
        FILE_NAME="$FILE_BASE.msi"
        FILE="$OUTPUTS/msi/$FILE_NAME"
        EXPECTED_ARCH=""
        PLATFORM="Windows"
        ;;
    -h|--help)
        usage
        exit 0
        ;;
    *)
        usage >&2
        exit 1
        ;;
esac

command -v gh >/dev/null 2>&1 || fail "The GitHub CLI (gh) is not installed. Install it with: brew install gh"
gh auth status >/dev/null 2>&1 || fail "The GitHub CLI is not signed in. Run: gh auth login"
[ -f "$FILE" ] || fail "Installer not found: $FILE (build it first)"
if ! gh release view "$TAG" --repo "$REPO" >/dev/null 2>&1; then
    echo "Release $TAG does not exist in $REPO. Creating it..."
    gh release create "$TAG" --repo "$REPO" \
        --title "$APP_NAME (current version)" \
        --notes "Current desktop installers for $APP_NAME. The download links stay the same for each new version." \
        || fail "Cannot create release $TAG in $REPO"
fi

# For a DMG, make sure it holds the correct architecture before it replaces the published file.
VERSION="unknown"
if [ -n "$EXPECTED_ARCH" ]; then
    command -v hdiutil >/dev/null 2>&1 || fail "A DMG can only be checked and published on macOS"
    MOUNT_DIR="$(mktemp -d)"
    cleanup() {
        hdiutil detach "$MOUNT_DIR" -quiet >/dev/null 2>&1 || true
        rmdir "$MOUNT_DIR" >/dev/null 2>&1 || true
    }
    trap cleanup EXIT
    hdiutil attach -readonly -nobrowse -noautoopen -mountpoint "$MOUNT_DIR" "$FILE" >/dev/null \
        || fail "Cannot open $FILE"
    APP_BUNDLE="$(find "$MOUNT_DIR" -maxdepth 1 -name '*.app' | head -n 1)"
    [ -n "$APP_BUNDLE" ] || fail "No .app found in $FILE"
    PLIST="$APP_BUNDLE/Contents/Info.plist"
    VERSION="$(/usr/libexec/PlistBuddy -c 'Print :CFBundleShortVersionString' "$PLIST" 2>/dev/null || echo unknown)"
    EXECUTABLE="$(/usr/libexec/PlistBuddy -c 'Print :CFBundleExecutable' "$PLIST" 2>/dev/null || true)"
    ARCHS="$(lipo -archs "$APP_BUNDLE/Contents/MacOS/$EXECUTABLE" 2>/dev/null || true)"
    cleanup
    trap - EXIT
    case " $ARCHS " in
        *" $EXPECTED_ARCH "*) ;;
        *) fail "$FILE_NAME contains architecture '$ARCHS', expected '$EXPECTED_ARCH'. Check that you built the correct target." ;;
    esac
fi

LOCAL_SIZE="$(wc -c < "$FILE" | tr -d ' ')"
if command -v shasum >/dev/null 2>&1; then
    LOCAL_SHA="$(shasum -a 256 "$FILE" | cut -d ' ' -f 1)"
else
    LOCAL_SHA="$(sha256sum "$FILE" | cut -d ' ' -f 1)"
fi

echo "App:      $APP_NAME"
echo "File:     $FILE_NAME ($((LOCAL_SIZE / 1048576)) MB, version $VERSION)"
echo "Release:  https://github.com/$REPO/releases/tag/$TAG"
echo "Uploading..."

gh release upload "$TAG" "$FILE" --repo "$REPO" --clobber

# Make sure GitHub has exactly the file that was uploaded.
REMOTE="$(gh api "repos/$REPO/releases/tags/$TAG" --jq ".assets[] | select(.name == \"$FILE_NAME\") | \"\(.size) \(.digest)\"")"
REMOTE_SIZE="${REMOTE%% *}"
REMOTE_SHA="${REMOTE#* }"
REMOTE_SHA="${REMOTE_SHA#sha256:}"

[ "$REMOTE_SIZE" = "$LOCAL_SIZE" ] || fail "Upload check failed: GitHub has $REMOTE_SIZE bytes, local file has $LOCAL_SIZE bytes"
if [ -n "$REMOTE_SHA" ] && [ "$REMOTE_SHA" != "null" ]; then
    [ "$REMOTE_SHA" = "$LOCAL_SHA" ] || fail "Upload check failed: SHA-256 on GitHub does not match the local file"
fi

# Rewrite the release description, so that it shows the version and upload date of each file.
# The lines of the files that were not uploaded now stay as they are.
update_release_notes() {
    local body today line name label existing notes_file
    body="$(gh api "repos/$REPO/releases/tags/$TAG" --jq '.body // ""' | tr -d '\r')" || return 1
    today="$(date -u +%Y-%m-%d)"
    notes_file="$(mktemp)"
    {
        echo "Current $APP_NAME installers. Each file is replaced when a new version for its platform is published."
        echo
        for line in "$FILE_BASE-m1.dmg|macOS, Apple silicon" "$FILE_BASE-intel.dmg|macOS, Intel" "$FILE_BASE.msi|Windows"; do
            name="${line%%|*}"
            label="${line#*|}"
            if [ "$name" = "$FILE_NAME" ]; then
                if [ "$VERSION" = "unknown" ]; then
                    echo "- $name: $label. Version not recorded, uploaded $today."
                else
                    echo "- $name: $label. Version $VERSION, uploaded $today."
                fi
            else
                existing="$(printf '%s\n' "$body" | awk -v p="- $name:" 'index($0, p) == 1 { print; exit }')"
                echo "${existing:-- $name: $label. Not published yet.}"
            fi
        done
    } > "$notes_file"
    gh release edit "$TAG" --repo "$REPO" --notes-file "$notes_file" >/dev/null
    local status=$?
    rm -f "$notes_file"
    return $status
}

if update_release_notes; then
    echo "Release description updated."
else
    echo "WARNING: The installer is published, but the release description was not updated." >&2
fi

echo
echo "=================================================================="
echo "SUCCESS: $FILE_NAME is published."
echo "Download link (open it in a browser to test):"
echo
echo "  https://github.com/$REPO/releases/download/$TAG/$FILE_NAME"
echo "=================================================================="
echo
echo "When all installers are published, update versionName, versionCodeMac and"
echo "versionCodeWindows in the website's version.json, then push the website."
