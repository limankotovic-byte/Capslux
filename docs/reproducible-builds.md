# Reproducible builds and distribution

Capslux targets one public application ID (`dev.capslux.island`) and one upstream signing certificate. The personal edition is separate. GitHub and F-Droid should use the same public APK, not separately compiled store-specific variants, if F-Droid can independently reproduce and verify it.

## Update routing

Direct installations can enable automatic GitHub checks; APK downloads and installation are initiated by the user. The updater accepts only APKs from the configured GitHub release path and checks package identity, a higher version code and the installed signing certificate. Android still confirms installation.

Known F-Droid clients or an installer recorded as an app store are treated as store-managed. Capslux does not schedule GitHub checks, show stale update notifications or initiate its own installation there. Unidentified installation sources fall back to optional checks. Installer metadata is a routing hint, not a security boundary. The manifest permission for user-initiated direct updates is common to the identical APK; the store path does not request it.

## Local verification

Requirements: Linux, JDK 17, Python 3, Git, Android SDK platform 36 and build-tools 36.0.0, and the committed Gradle wrapper. Record the exact JDK patch version, SDK tools, wrapper and source commit for a release. The configured release repository must be identical in both builds.

Use a clean checkout with no signing secrets:

```sh
bash tools/build-public-unsigned.sh limankotovic-byte/Capslux
bash tools/check-reproducible-apk.sh HEAD limankotovic-byte/Capslux
```

The canonical repository is also set in `gradle.properties`. Keep the explicit argument in release verification commands to document the exact configuration. The helper rebuilds the exact source twice in separate temporary directories and fresh Gradle homes, disables build caches, packages original upstream notices and compares the complete unsigned APK bytes. This is slower and requires enough disk space for two sets of dependencies. It reports differing ZIP entries and fails if the output is not identical.

The runtime notice inventory is generated from resolved dependencies and their cached archives; differences in caches or upstream metadata are a particular reproducibility risk. Resolve any reported differences rather than dropping required notices. Local equality is not proof of reproducibility on the F-Droid infrastructure.

## F-Droid submission

Follow the [F-Droid reproducible builds guide](https://f-droid.org/docs/Reproducible_Builds/) and [submission guide](https://f-droid.org/docs/Submitting_to_F-Droid_Quick_Start_Guide/).

- Publish the reviewed source commit/tag and the original upstream-signed release APK on GitHub.
- In the F-Droid metadata, request upstream binary verification using `Binaries` (or the build-specific `binary`) and `AllowedAPKSigningKeys` with the SHA-256 fingerprint of the public signing certificate. Use the real tag and asset URL; never disclose the private key.
- Agree on a build recipe that includes the exact Gradle update-source property, SDK versions and upstream license assets. The script is a starting point, not an accepted F-Droid recipe yet.
- F-Droid must independently reproduce the APK and verify the upstream signature. Test a GitHub-to-F-Droid update and a F-Droid-to-GitHub update with increasing version codes on a device.
- Do not claim cross-channel compatibility before that verification. If F-Droid requires a different build or uses its own signing key, the two installations will not be directly interchangeable.

The source, release APK, certificate fingerprint and checksums are public verification material. The public signing private key stays with the maintainer.
