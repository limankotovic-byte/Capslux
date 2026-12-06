# Public release signing

Capslux uses the application ID `dev.capslux.island`. Sign all releases from
the project's GitHub distribution channel with the same dedicated key.
Generate it on a trusted local machine. Keep encrypted backups in at least
two independent locations, and keep the passwords in a password manager.
Never send the keystore or passwords in an issue, chat, source commit or
public artifact.

## Generate a key once

```sh
bash tools/public-signing.sh init
```

The script creates a JKS in `~/.config/capslux-public/release.jks` (or the
equivalent XDG configuration directory). It refuses to overwrite an existing
file. Java prompts interactively for the password. The key alias is
`capslux-public`. Do not reuse a key from another edition.

## Sign a verified unsigned APK

Install Android SDK Build Tools 36.0.0 and set `ANDROID_HOME` or
`ANDROID_SDK_ROOT` to your SDK location.

```sh
bash tools/public-signing.sh sign /path/to/app-release-unsigned.apk /path/to/capslux-0.9.1.apk
```

The script verifies the application ID, aligns the APK, prompts for the key
password, verifies the resulting signature, and writes SHA-256 and certificate
reports next to the APK. Retain the public certificate fingerprint as the
reference for subsequent releases. It does not publish or upload anything.

Alternatively, Gradle supports an ignored `public-keystore.properties`
file with `storeFile`, `storePassword`, `keyAlias`, and `keyPassword`, or the
environment variables `CAPSLUX_PUBLIC_RELEASE_STORE_FILE`,
`CAPSLUX_PUBLIC_RELEASE_STORE_PASSWORD`, `CAPSLUX_PUBLIC_RELEASE_KEY_ALIAS`,
and `CAPSLUX_PUBLIC_RELEASE_KEY_PASSWORD`. Prefer the interactive local
signing script to avoid plaintext password files.

F-Droid and other distribution channels may sign their own builds with
different certificates. Android does not permit an ordinary in-place update
between differently signed APKs with the same application ID. Back up settings
before changing signing channels.

## Automated GitHub releases

Use Actions → Public edition verification → Run workflow on main with publish enabled. The workflow verifies and builds the unsigned APK, signs it in an isolated job, then publishes the stable release automatically. Ordinary pushes and pull requests never sign or publish.

Before the first run, configure the `release-public-signing` environment with access restricted to main. Add the existing dedicated public key as environment secrets `CAPSLUX_PUBLIC_RELEASE_KEYSTORE_BASE64`, `CAPSLUX_PUBLIC_RELEASE_STORE_PASSWORD`, `CAPSLUX_PUBLIC_RELEASE_KEY_ALIAS`, and `CAPSLUX_PUBLIC_RELEASE_KEY_PASSWORD`. The signer enforces the established public certificate SHA-256 fingerprint. Do not generate a new key for an existing installation.

Set the new versionName and increasing versionCode in the application build convention and add a matching CHANGELOG.md section before each release. Existing tags/releases are not overwritten. Review changes to the release workflow before merging; never grant signing secrets to untrusted pull requests.
