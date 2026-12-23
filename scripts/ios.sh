#!/usr/bin/env bash
# Build Anis and open it. Usage: ios.sh simulator|device
# Set ANIS_SIMULATOR to a name or an identifier to choose a simulator.
set -euo pipefail
cd "$(dirname "$0")/../ios"

build() { # destination, extra xcodebuild arguments
  local destination=$1
  shift
  xcodebuild build -quiet -project Anis.xcodeproj -scheme Anis -configuration Debug \
    -destination "$destination" -derivedDataPath build "$@"
}

bundle_id() { # path to the built app
  /usr/libexec/PlistBuddy -c 'Print :CFBundleIdentifier' "$1/Info.plist"
}

# Prints the wanted simulator, else a booted iPhone, else the newest iPhone.
pick_simulator() {
  xcrun simctl list devices available --json | python3 -c '
import json, os, sys
wanted = os.environ.get("ANIS_SIMULATOR")
phones = [device for runtime, devices in sorted(json.load(sys.stdin)["devices"].items()) if ".iOS-" in runtime
          for device in devices if "iPhone" in device.get("deviceTypeIdentifier", "")]
if wanted:
    phones = [device for device in phones if wanted in (device["name"], device["udid"])]
booted = [device for device in phones if device["state"] == "Booted"]
print((booted or phones[-1:] or [{"udid": ""}])[0]["udid"])'
}

# Prints the app that shows simulators. Xcode 27 has DeviceHub, in 27.2 beside the developer folder. Older versions
# have Simulator.
find_viewer() { # developer folder of Xcode
  local path
  for path in "$1/../Applications/DeviceHub.app" "$1/Applications/DeviceHub.app" "$1/Applications/Simulator.app"; do
    if [ -d "$path" ]; then
      echo "$path"
      return
    fi
  done
}

case "${1:-}" in
  simulator)
    simulator=$(pick_simulator)
    if [ -z "$simulator" ]; then
      echo "No iPhone simulator found. Create one: xcrun simctl create \"Anis iPhone\" \"iPhone 17\"" >&2
      exit 1
    fi
    build "id=$simulator"
    app=build/Build/Products/Debug-iphonesimulator/Anis.app
    xcrun simctl bootstatus "$simulator" -b > /dev/null
    viewer=$(find_viewer "$(xcode-select -p)")
    if [ -n "$viewer" ]; then open "$viewer"; fi
    xcrun simctl install "$simulator" "$app"
    xcrun simctl launch --terminate-running-process "$simulator" "$(bundle_id "$app")"
    ;;
  device)
    if [ ! -f Config/Local.xcconfig ]; then
      echo "Signing is not set up. Copy ios/Config/Local.example.xcconfig to ios/Config/Local.xcconfig and fill it in." >&2
      exit 1
    fi
    list=$(mktemp)
    trap 'rm -f "$list"' EXIT
    xcrun devicectl list devices --json-output "$list" > /dev/null
    phone=$(python3 -c '
import json, sys
devices = json.load(open(sys.argv[1]))["result"]["devices"]
ready = [d for d in devices if d["hardwareProperties"].get("deviceType") == "iPhone" and d["connectionProperties"].get("tunnelState") != "unavailable"]
print(ready[0]["hardwareProperties"]["udid"] if ready else "")' "$list")
    if [ -z "$phone" ]; then
      echo "No iPhone found. Connect it, unlock it, trust this Mac, and turn on Developer Mode." >&2
      exit 1
    fi
    build "id=$phone" -allowProvisioningUpdates
    app=build/Build/Products/Debug-iphoneos/Anis.app
    xcrun devicectl device install app --device "$phone" "$app"
    xcrun devicectl device process launch --terminate-existing --device "$phone" "$(bundle_id "$app")"
    ;;
  *)
    echo "usage: ios.sh simulator|device" >&2
    exit 2
    ;;
esac
