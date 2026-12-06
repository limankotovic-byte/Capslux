<div align="center">

<img src="fastlane/metadata/android/en-US/images/icon.png" width="112" alt="Capslux Bioluminescence icon">

# <img src="docs/capslux-wordmark.svg" width="280" alt="Capslux">

**Dynamic Island & Smart Halo for Android**

A camera-centered overlay for system events, media and notifications, with expressive themes and customizable motion.

![Android 13+](https://img.shields.io/badge/Android-13%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-native-7F52FF?logo=kotlin&logoColor=white)
[![License](https://img.shields.io/badge/license-Apache--2.0-blue)](LICENSE)
![Languages](https://img.shields.io/badge/languages-15-64748B)

<p align="center">
  <a href="https://github.com/limankotovic-byte/Capslux#top"><img src="docs/star-capslux.svg" width="320" alt="Star Capslux on GitHub"></a>
</p>

<sub>Love Capslux? Give it a star using the GitHub Star button at the top of this page.</sub>

[![GitHub stars](https://img.shields.io/github/stars/limankotovic-byte/Capslux?style=flat&color=39b980&label=Stars)](https://github.com/limankotovic-byte/Capslux/stargazers)

[Installation](#installation) · [Screenshots](#screenshots) · [Features](#features) · [Privacy](PRIVACY.md) · [Build](#build-from-source)

</div>

## Screenshots

Real interface screenshots showing visual themes and configurable controls.

<div align="center">
<p>
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/01-quantum-night.png" width="225" alt="Quantum Night">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/02-smart-halo-effects.png" width="225" alt="Smart Halo effects">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/03-minimalist.png" width="225" alt="Minimalist theme">
</p>
<p>
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/04-green-theme.png" width="225" alt="Green theme">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/05-gesture-controls.png" width="225" alt="Gesture controls">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/06-rain-veil.png" width="225" alt="Rain Veil">
</p>
<p>
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/07-rain-veil-alerts.png" width="225" alt="Rain Veil alerts">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/08-sakura-reverie.png" width="225" alt="Sakura Reverie">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/09-live-activities.png" width="225" alt="Live activities">
</p>
<p>
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/10-scarlet-alloy.png" width="225" alt="Scarlet Alloy">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/11-solar-drift.png" width="225" alt="Solar Drift">
</p>
</div>

## Features

- **Camera capsule and Smart Halo:** punch-hole and waterdrop layouts, adjustable geometry and separate event presentation.
- **At a glance:** charging, notifications, media controls, timers, connectivity and supported download events.
- **Make it yours:** static and animated themes, font selection, gestures, motion controls and Quick Dock.
- **Designed for everyday use:** notification history, settings backups, 15 interface languages and optional diagnostics.

## Installation

Android 13 (API 33) or later is required. The application ID is `dev.capslux.island`. Download the signed APK from the repository's Releases section when available. Check the release checksum before installing. Builds from different distribution channels may use different signing keys.

### Install and set up

See the [step-by-step installation and setup guide](docs/installation.md), including Play Protect prompts and the Android app-info menu for restricted settings.

<p align="center">
  <img src="docs/images/installation-guide.png" width="720" alt="Illustrated Capslux installation and setup guide showing the Google Play Protect prompt, the More details and Install anyway buttons, the app info menu, and Allow access to Settings">
</p>

This is an illustrative guide. System button names, menu positions and wording can differ depending on your Android version, device manufacturer and language.

1. Download the official signed APK from Releases and compare its SHA-256 checksum with the accompanying file.
2. Open the APK and, if Android asks, allow installation from the browser or file manager you are using. Revoke that installer permission afterward if you no longer need it.
3. Open Capslux and follow the first-launch guide. Accessibility is needed for the capsule; notification access enables music and notification cards.
4. Calibrate the camera position, choose a theme and an app icon. Other permissions are optional.

### Updates

For direct GitHub installations, Capslux offers optional background release checks and user-initiated APK downloads. The updater checks the package ID, version code and signing certificate before passing the APK to Android's installer. Installation always requires your confirmation.

For installations managed by F-Droid or another detected app store, Capslux leaves update checks to that store to avoid duplicate notifications and downloads. If the installer cannot be identified, automatic GitHub checks remain opt-in.

F-Droid distribution is planned, not yet available. The goal is to use the same upstream-signed, independently reproducible APK in both channels. Cross-channel updates require compatible signing certificates and an eligible version code; a store's own signature would not be compatible with the GitHub release. See [reproducible builds](docs/reproducible-builds.md).

### Installation FAQ

<details>
<summary><b>Why does Google Play Protect show a warning?</b></summary>

Capslux is open source under the [Apache 2.0 license](LICENSE). Its source, [permission explanations](docs/permissions.md) and [privacy policy](PRIVACY.md) are available for inspection. It is designed to display a local camera capsule, not to collect passwords or transmit notification contents to the developer.

Android may request an additional scan for APKs installed outside Google Play. Capslux uses sensitive Android capabilities, including Accessibility and notification access, for its overlay and event cards. These capabilities can also be misused by unrelated apps. A warning is not by itself proof of malware, but open source is not a guarantee that every downloaded APK is safe.

- Download only from official project releases and verify the checksum.
- If Play Protect shows **App scan recommended**, we recommend choosing **Scan app**. On some devices, **More details** expands the dialog to reveal **Install without scanning**. If you have verified the official APK and choose not to submit it for the optional additional scan, you can use that option when available. This applies to the optional scan prompt, not a confirmed harmful-app block; Play Protect stays enabled. Button labels and availability vary by Android version and device.
- If Play Protect explicitly blocks it as harmful, stop and report the exact warning, Android version and release version through [Support](SUPPORT.md). The developer can investigate and request a review if the classification is incorrect.
- Keep Play Protect enabled. Disabling it is not required by Capslux and does not resolve Android's separate Restricted settings protection.

See [Google Play Protect help](https://support.google.com/googleplay/answer/2812853).

</details>

<details>
<summary><b>Android says “Restricted settings” or the Accessibility switch is greyed out</b></summary>

Android 13 and later may restrict Accessibility and notification access for apps installed from some external sources. If you trust the verified installation:

1. Try opening Accessibility or notification access from the Capslux setup guide.
2. If Android shows a restricted-settings warning, return to Capslux and tap **Open app info**. Alternatively, go to Android Settings → Apps → Capslux.
3. Tap the **three-dot menu (⋮)** in the upper-right corner or the equivalent More menu. Select **Allow restricted settings** (shown as **Allow access to settings** on some devices) and confirm with your screen lock if prompted.
4. Return to Capslux, tap the permission shortcut in the guide and enable the corresponding service. Return to the app to refresh the status.

Allowing restricted settings does not grant the actual Accessibility or notification permissions automatically.

If the menu item is missing, try the permission normally first. Menu names vary by manufacturer. See [Android Help](https://support.google.com/android/answer/12623953) or contact [Support](SUPPORT.md). Capslux cannot grant the permission itself.

</details>

<details>
<summary><b>An individual alert says it needs permission</b></summary>

Tap the alert with the missing-access label, or enable its switch. Capslux opens the relevant Android settings (Do Not Disturb, notification access, or App info for runtime permissions). Grant only the access needed for that feature, then return to Capslux. You can also manage common access from Capslux → Settings → Permissions.

</details>

<details>
<summary><b>The capsule disappears when the app is in the background</b></summary>

Use Settings → Permissions in Capslux and check the device-specific background reliability instructions. Depending on the firmware, Android may offer a battery-optimization exception or background activity setting. Only adjust the settings needed on your device.

</details>

**IMPORTANT:** Yes, this can be pretty annoying, but I understand why these security measures exist. They help protect users from potentially harmful apps distributed through unknown sources.

Capslux is open source, so anyone can inspect the code or even review it using AI coding agents. If something malicious were hiding in there, the community would hopefully spot it sooner or later :))

Still, open source is not a guarantee of safety. Always verify that you trust the source before installing any APK from the Internet.

## Privacy

Capslux processes notification and device events on your device. Optional GitHub update checks and media artwork requests use the network; reports are previewed and shared only when you choose. See the full [privacy policy](PRIVACY.md).

## Build from source

Use JDK 17, Android SDK Platform 36 and the included Gradle wrapper.

```sh
python3 tools/check-localization.py --strict --missing --kotlin-candidates
./gradlew spotlessCheck detekt test :app:assembleDebug
```

The canonical GitHub Releases repository is `limankotovic-byte/Capslux`, configured in `gradle.properties`. Override with `-Pkapsula.releasesRepository=` to disable GitHub update checks in a custom build. See the [build and verification guide](docs/build.md) for release notices and signing.

## Documentation

[Architecture](docs/architecture.md) · [Permissions](docs/permissions.md) · [Diagnostics](docs/diagnostics.md) · [Changelog](CHANGELOG.md)

## Community

[Contributing](CONTRIBUTING.md) · [Code of conduct](CODE_OF_CONDUCT.md) · [Support](SUPPORT.md) · [Security](SECURITY.md)

If Capslux is useful to you, consider starring the repository or sharing it.

## License

Licensed under [Apache License 2.0](LICENSE). See [NOTICE](NOTICE) and [third-party licensing](THIRD_PARTY_LICENSES.md) for applicable attribution and separate font licenses.

## ☕ Support Capslux

If Capslux has found a place on your home screen and you enjoy using it, consider buying the developer a coffee. Your support helps keep independent development going, from new features and themes to bug fixes and compatibility improvements.

### Cryptocurrency donations

**Tether (USDT) · TRON (TRC20)**

```text
TFUM6qFfbi4YEzaAUYHSaRkq61hdgFFTQU
```

**Bitcoin (BTC) · Bitcoin network**

```text
bc1q2n54jf29sxurq93ewmxzl5m2rve8a7rpcsk5ya
```

**Ethereum (ETH) · Ethereum Mainnet**

```text
0xd085834F4B1E8be120743373AbcCc0DB9760FE53
```

> Please double-check the wallet address and select the exact network listed above before sending a donation. Cryptocurrency transfers are generally irreversible.

Not donating? A GitHub star ⭐, sharing Capslux, or reporting a bug is just as welcome.

Thank you for being part of the journey. Every coffee keeps the code flowing and the cats purring. 🐈
