# Capslux F-Droid submission dossier (draft)

Scope: official F-Droid main repository only. This folder contains a candidate recipe, not an accepted listing. The public release/tag and APK are unchanged.

## Upstream release

- App ID: dev.capslux.island
- Version: 0.9.1 (15); Android 13+; compile/target SDK 36; build-tools 36.0.0.
- Source: https://github.com/limankotovic-byte/Capslux/tree/v0.9.1
- Commit: f8946e65d8b6e49641b00bc06fbd2b21347806f2
- Release: https://github.com/limankotovic-byte/Capslux/releases/tag/v0.9.1
- APK SHA-256: 2ab0dd2b9b0ed49dc165a692fbe60db882e9ec64c33bc0a7550f101200155a98
- Expected signing certificate SHA-256 (from the release workflow): 4be1b1e40d32dd96e0bd86361cca01df2301c3d603b90c0726e57e4d700ca8e4
- License: Apache-2.0; bundled fonts SIL OFL; applicable third-party notices are retained.
- Build inputs: Gradle 9.8.2, AGP 9.5.1, Kotlin 2.4.21, JDK 17 as used in upstream CI. Confirm exact JDK patch and available toolchain with F-Droid.

## Before submission

- [ ] Check the actual signed APK with apksigner and match its certificate to the fingerprint above. Verify its published checksum.
- [ ] Review the Fastlane English listing, icon (matches the current default launcher) and all 11 screenshots. Do not imply an F-Droid listing is live.
- [ ] Run the existing reproducibility helper twice on the tagged source in clean environments. Equality locally is not proof of equality on the F-Droid builders.
- [ ] Test candidate metadata in a fork of fdroiddata using the commands below. Review the full logs, including scanner output, Gradle version selection, JDK, SDK, dependencies and source availability. No blanket scanignore.
- [ ] Review font sources: the four OFL fonts are fetched from a pinned upstream revision and checked against Git blob hashes in core/render/build.gradle.kts. If build-time fetches are rejected, agree on a source/preparation change with F-Droid and publish a new release; do not silently modify v0.9.1.
- [ ] Review the two-pass license collection. It uses cached Maven archives/POMs and sometimes fetches missing POMs; differing caches, network policy and toolchains may affect reproducibility. Keep all required legal notices, and resolve differences rather than excluding them.
- [ ] Verify that F-Droid installations do not schedule or offer GitHub APK updates, and that ambiguous installer sources do not bypass explicit, informed consent. GitHub downloads must remain user-initiated. Review REQUEST_INSTALL_PACKAGES and media artwork networking with F-Droid.
- [ ] Test installation and increasing-version cross-channel upgrades on Android only after independent binary verification passes. Never claim interchangeable signing channels before then.
- [ ] Verify automatic tag/version detection. Version fields are in build-logic, not the app module; the candidate uses explicit UpdateCheckData. Enable AutoUpdateMode: Version only when tested and agreed.
- [ ] Check public-development eligibility. The public GitHub repository was created on 2026-12-06. Current inclusion policy normally expects three months of active public development, with listed exceptions including demonstrated users. Do not claim an exception without evidence. If no exception applies and active public development continues, revisit eligibility on or after 2027-03-06.

## Candidate metadata validation

From a clean fdroiddata fork, copy dev.capslux.island.yml from this folder into metadata/ and run:

    fdroid rewritemeta dev.capslux.island
    fdroid lint dev.capslux.island
    fdroid checkupdates dev.capslux.island
    fdroid build -v -l dev.capslux.island:15

Use an isolated F-Droid build environment with the required tools. Inspect changes made by checkupdates. Confirm that the recipe actually builds the two-pass notice-bearing APK and that upstream signature verification succeeds. If the recipe fails, revise it from the logs before submission. The candidate has not yet passed these commands. Upstream CI signing success alone is not a reproducibility result.

## Request for packaging (draft, for maintainer to review)

Title: Capslux (dev.capslux.island)

Capslux is an Apache-2.0 Android 13+ app that adds a configurable camera-cutout capsule and Smart Halo for notifications, media playback, charging and other device events. It includes static and animated themes, gesture controls, settings backup and 15 interface languages.

Source: https://github.com/limankotovic-byte/Capslux
Release: https://github.com/limankotovic-byte/Capslux/releases/tag/v0.9.1
License: Apache-2.0
Package: dev.capslux.island
Privacy policy: https://github.com/limankotovic-byte/Capslux/blob/v0.9.1/PRIVACY.md
Permission rationale: https://github.com/limankotovic-byte/Capslux/blob/v0.9.1/docs/permissions.md
Reproducibility notes: https://github.com/limankotovic-byte/Capslux/blob/v0.9.1/docs/reproducible-builds.md

Accessibility enables the overlay; notification access enables notification and media cards. Settings remain on device, diagnostic sharing is user-initiated, and direct GitHub installs have optional update checks and user-initiated downloads. Detected store-managed installs leave updates to the store. We request review of reproducible upstream signing rather than a second signing channel if verification succeeds.

The public repository was created on 2026-12-06; we understand the public-development eligibility requirement and do not claim an exception at this stage. We seek guidance on packaging readiness and will provide build logs and evidence of eligibility before requesting acceptance.

## Official submission destinations

- https://f-droid.org/docs/Inclusion_Policy/
- https://f-droid.org/docs/Submitting_to_F-Droid_Quick_Start_Guide/
- https://f-droid.org/docs/Build_Metadata_Reference/
- https://gitlab.com/fdroid/rfp/-/issues
- https://gitlab.com/fdroid/fdroiddata

Prefer a tested metadata merge request once eligible. An RFP is an alternative, not an approval or a guarantee. No submission has been made. The private signing key is never shared with F-Droid.
