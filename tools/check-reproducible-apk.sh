#!/usr/bin/env bash
# Rebuild the same committed public source twice, in independent trees and Gradle homes.
# Exact unsigned APK equality is a local prerequisite, not F-Droid certification.
set -euo pipefail
if (( $# > 2 )); then
  echo "Usage: bash tools/check-reproducible-apk.sh [ref] [OWNER/REPO]" >&2
  exit 2
fi
root="$(git rev-parse --show-toplevel)"
ref="$(git -C "$root" rev-parse "${1:-HEAD}^{commit}")"
work="$(mktemp -d)"
trap 'rm -rf -- "$work"' EXIT
export TZ=UTC LC_ALL=C.UTF-8
java -version
printf 'Source: %s\n' "$ref"
for name in first second; do
  mkdir -p "$work/$name"
  git -C "$root" archive "$ref" | tar -xf - -C "$work/$name"
  (
    cd "$work/$name"
    export GRADLE_USER_HOME="$work/$name-gradle"
    if (( $# == 2 )); then
      bash tools/build-public-unsigned.sh "$2"
    else
      bash tools/build-public-unsigned.sh
    fi
  )
done
first="$work/first/app/build/outputs/apk/release/app-release-unsigned.apk"
second="$work/second/app/build/outputs/apk/release/app-release-unsigned.apk"
sha256sum "$first" "$second"
if cmp -s "$first" "$second"; then
  echo "PASS: independent unsigned APKs are byte-for-byte identical."
else
  python3 - "$first" "$second" <<'PY'
from zipfile import ZipFile
import hashlib
import sys

with ZipFile(sys.argv[1]) as a, ZipFile(sys.argv[2]) as b:
    left = {i.filename: i for i in a.infolist()}
    right = {i.filename: i for i in b.infolist()}
    for name in sorted(left.keys() | right.keys()):
        if name not in left or name not in right:
            print("Different entry set:", name)
        elif hashlib.sha256(a.read(name)).digest() != hashlib.sha256(b.read(name)).digest():
            print("Different content:", name)
        elif (left[name].date_time, left[name].compress_type, left[name].extra) != (
            right[name].date_time, right[name].compress_type, right[name].extra
        ):
            print("Different ZIP metadata:", name)
    if list(left) != list(right):
        print("Different ZIP entry order.")
PY
  echo "FAIL: APKs differ. Investigate before requesting reproducible F-Droid distribution." >&2
  exit 1
fi
