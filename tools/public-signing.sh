#!/usr/bin/env bash
# Generate or use the dedicated public signing key locally. Never uploads it.
set -euo pipefail
umask 077
key_dir="${XDG_CONFIG_HOME:-$HOME/.config}/capslux-public"
key_file="$key_dir/release.jks"
alias="capslux-public"

case "${1:-}" in
  init)
    mkdir -p "$key_dir"
    chmod 700 "$key_dir"
    if [[ -e "$key_file" ]]; then
      echo "Signing key already exists: $key_file (not overwritten)." >&2
      exit 1
    fi
    keytool -genkeypair -storetype JKS -keystore "$key_file" -alias "$alias" \
      -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=Capslux release,O=Capslux"
    chmod 600 "$key_file"
    echo "Created $key_file. Back up this key securely before signing releases."
    ;;
  sign)
    if [[ $# -ne 3 ]]; then
      echo "Usage: $0 sign unsigned.apk signed.apk" >&2
      exit 2
    fi
    test -f "$key_file" || { echo "Generate or restore the public signing key first." >&2; exit 1; }
    input="$2"
    output="$3"
    test -f "$input"
    if [[ -e "$output" || -e "$output.sha256" || -e "$output.certificate.txt" ]]; then
      echo "Output or its verification report already exists." >&2
      exit 1
    fi
    sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
    test -n "$sdk" || { echo "Set ANDROID_HOME or ANDROID_SDK_ROOT." >&2; exit 1; }
    tools="$sdk/build-tools/36.0.0"
    badging="$("$tools/aapt" dump badging "$input")"
    grep -F "package: name='dev.capslux.island' " <<< "$badging" >/dev/null
    tmp="$(mktemp -d)"
    trap 'rm -rf -- "$tmp"' EXIT
    "$tools/zipalign" -P 16 -f 4 "$input" "$tmp/aligned.apk"
    "$tools/apksigner" sign --ks "$key_file" --ks-type JKS --ks-key-alias "$alias" --out "$tmp/signed.apk" "$tmp/aligned.apk"
    "$tools/apksigner" verify --verbose --print-certs "$tmp/signed.apk" > "$tmp/certificate.txt"
    "$tools/zipalign" -c -P 16 4 "$tmp/signed.apk"
    cp "$tmp/signed.apk" "$output"
    cp "$tmp/certificate.txt" "$output.certificate.txt"
    (cd "$(dirname "$output")" && sha256sum "$(basename "$output")") > "$output.sha256"
    echo "Signed and verified: $output"
    ;;
  *)
    echo "Usage: $0 init | sign unsigned.apk signed.apk" >&2
    exit 2
    ;;
esac
