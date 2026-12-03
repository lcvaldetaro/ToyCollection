#!/usr/bin/env bash
# Builds Toy Collection (Debug), installs it on an attached iPhone and launches it.
# Usage: ./run-on-device.sh [device-udid]
# Without a UDID it uses the first connected physical device.
set -euo pipefail

cd "$(dirname "$0")/iosApp"

read_bundle_id() {
  local f val
  for f in Configuration/Local.xcconfig Configuration/Base.xcconfig; do
    if [[ -f "$f" ]]; then
      val=$(awk -F '=' '/^[[:space:]]*TOYDB_BUNDLE_ID[[:space:]]*=/ {
        sub(/[[:space:]]*\/\/.*$/, "", $2)
        gsub(/^[[:space:]]+|[[:space:]]+$/, "", $2)
        print $2
      }' "$f" | tail -n 1)
      if [[ -n "$val" ]]; then
        echo "$val"
        return 0
      fi
    fi
  done
  echo "com.gepetto.slotcarscollection"
}

BUNDLE_ID="$(read_bundle_id)"
APP="build/dd/Build/Products/Debug-iphoneos/iosApp.app"

DEVICE="${1:-}"
if [[ -z "$DEVICE" ]]; then
  DEVICE=$(xcrun devicectl list devices 2>/dev/null \
    | awk '/connected/ && /physical/ { for (i = 1; i <= NF; i++) if ($i == "(UDID)") { print $(i-1); exit } }')
fi
if [[ -z "$DEVICE" ]]; then
  echo "No connected iPhone found. Plug it in, unlock it, or pass its UDID." >&2
  exit 1
fi
echo "Device: $DEVICE (bundle: $BUNDLE_ID)"

# project.yml changed since the Xcode project was generated: generate it again.
if [[ ! -d iosApp.xcodeproj || project.yml -nt iosApp.xcodeproj/project.pbxproj ]]; then
  echo "Generating the Xcode project (xcodegen)..."
  xcodegen --quiet
fi

mkdir -p build
LOG="build/device-build.log"
echo "Building (full log: $PWD/$LOG)."
echo "The first build for a device, or after a dependency upgrade, builds the Kotlin library caches:"
echo "the :composeApp link step can then take 10-20 minutes without printing anything."
START=$SECONDS

progress() {
  local line t step last=""
  while IFS= read -r line; do
    t=$(printf '[%2d:%02d]' $(( (SECONDS - START) / 60 )) $(( (SECONDS - START) % 60 )))
    case "$line" in
      "> Task "*UP-TO-DATE*|"> Task "*NO-SOURCE*|"> Task "*SKIPPED*|"> Task "*FROM-CACHE*) ;;
      "> Task "*) echo "$t  Kotlin ${line#> Task }" ;;
      SwiftCompile\ *|Ld\ *|CodeSign\ *|ProcessInfoPlistFile\ *|CopySwiftLibs\ *|PhaseScriptExecution\ *|CompileAssetCatalog\ *)
        line=${line%% (in target*}
        step="${line%% *} $(basename "${line##* }")"
        [[ "$step" != "$last" ]] && echo "$t  Xcode  $step"
        last=$step ;;
      *error:*|"** BUILD"*) echo "$t  $line" ;;
    esac
  done
}

if ! xcodebuild -project iosApp.xcodeproj -scheme iosApp -configuration Debug \
  -destination "id=$DEVICE" -derivedDataPath build/dd \
  -allowProvisioningUpdates -allowProvisioningDeviceRegistration build 2>&1 \
  | tee "$LOG" | progress; then
  echo "Build failed after $(( (SECONDS - START) / 60 )) min. Full log: $PWD/$LOG" >&2
  exit 1
fi
echo "Build succeeded in $(( (SECONDS - START) / 60 )) min $(( (SECONDS - START) % 60 )) s."

echo "Installing..."
xcrun devicectl device install app --device "$DEVICE" "$APP"

echo "Launching..."
xcrun devicectl device process launch --device "$DEVICE" "$BUNDLE_ID"
