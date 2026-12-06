#!/usr/bin/env bash
# Install a debug build on an explicitly connected device.
set -euo pipefail
cd "$(dirname "$0")/.."
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
echo "Capslux debug build installed. Enable accessibility in Android Settings if needed."
