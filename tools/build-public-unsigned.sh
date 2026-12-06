#!/usr/bin/env bash
# Build the unsigned public APK, including the exact upstream notices used in release CI.
# Run only in a clean checkout, without a signing key.
set -euo pipefail
if (( $# > 1 )); then
  echo "Usage: bash tools/build-public-unsigned.sh [OWNER/REPO]" >&2
  exit 2
fi
cd "$(dirname "$0")/.."
unset CAPSLUX_PUBLIC_RELEASE_STORE_FILE CAPSLUX_PUBLIC_RELEASE_STORE_PASSWORD
unset CAPSLUX_PUBLIC_RELEASE_KEY_ALIAS CAPSLUX_PUBLIC_RELEASE_KEY_PASSWORD
test ! -e public-keystore.properties || { echo "Use a checkout without signing properties." >&2; exit 1; }
upstream="app/src/main/assets/open-source/upstream"
test ! -e "$upstream" || { echo "Use a clean checkout (upstream notices already exist)." >&2; exit 1; }
work="$(mktemp -d)"
created=0
cleanup() {
  if [[ "$created" == 1 ]]; then rm -rf -- "$upstream"; fi
  rm -rf -- "$work"
}
trap cleanup EXIT
args=(--no-daemon --no-build-cache --no-configuration-cache)
if (( $# == 1 )); then args+=("-Pkapsula.releasesRepository=$1"); fi
./gradlew "${args[@]}" :app:assembleRelease
inventory="app/build/generated/openSource/release/assets/open-source/runtime-libraries.txt"
test -s "$inventory"
python3 tools/collect-runtime-notices.py "$inventory" --output "$work/notices"
mkdir -p "$upstream"
created=1
cp -a "$work/notices/." "$upstream/"
./gradlew "${args[@]}" :app:assembleRelease
apk="app/build/outputs/apk/release/app-release-unsigned.apk"
test -s "$apk"
python3 tools/audit-runtime-licenses.py "$apk"
sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
test -n "$sdk"
"$sdk/build-tools/36.0.0/aapt" dump badging "$apk" | sed -n '1p'
sha256sum "$apk"
