# Build and verification

Use JDK 17, Android SDK Platform 36 and the Gradle wrapper. Android 13 (API 33) is the minimum supported OS.

```sh
python3 tools/check-localization.py --strict --missing --kotlin-candidates
./gradlew spotlessCheck detekt test :app:assembleDebug
./gradlew :app:assembleRelease
```

An unsigned release build is expected when signing is not configured. The public application ID is `dev.capslux.island`; the Kotlin namespace intentionally remains unchanged. For an installable build, use the separate public key. See [public signing](signing.md). Never commit signing configuration or key files. Verify the signed APK with Android SDK `apksigner verify --verbose --print-certs`.

The canonical GitHub Releases repository (`limankotovic-byte/Capslux`) is set in `gradle.properties`. To disable the in-app GitHub update checker for a custom build, use `-Pkapsula.releasesRepository=`. The font preparation task uses pinned upstream sources and verifies their hashes; see [font notices](../core/render/FONTS.md).

Before release, verify installation, camera alignment in supported orientations, accessibility lifecycle, notification controls, media events, backup import/export, and the diagnostic preview on real hardware. Review the resolved runtime dependency inventory and upstream notices.

Run `python3 tools/audit-runtime-licenses.py path/to/app-release.apk` and follow the [third-party release audit](../THIRD_PARTY_LICENSES.md).

The verification workflow checks exact-version Maven metadata and collects upstream legal files into the verification artifact. Before local release packaging, run `python3 tools/collect-runtime-notices.py app/build/generated/openSource/release/assets/open-source/runtime-libraries.txt --output build/public-verification/upstream`, copy that directory's contents into `app/src/main/assets/open-source/upstream/`, and rebuild the release. Review all errors and the artwork provenance record before distribution. Public CI verification produces an unsigned APK. Use a locally signed build for device testing; no public signing key is required for verification.

See the [device verification checklist](device-verification.md).
