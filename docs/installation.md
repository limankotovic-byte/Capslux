# Capslux installation and setup guide

Android 13 or later is required. Use only the official signed APK from the project's Releases section and verify its SHA-256 checksum.

![Illustrated Capslux installation and setup guide showing the Google Play Protect prompt, the More details and Install anyway buttons, the app info menu, and Allow access to Settings](images/installation-guide.png)

This is an illustrative guide. System button names, menu positions and wording can differ depending on your Android version, device manufacturer and language.

## Install and set up

1. Download the official signed APK from Releases and compare its SHA-256 checksum with the accompanying file.
2. Open the APK and, if Android asks, allow installation from the browser or file manager you are using. Revoke that installer permission afterward if you no longer need it.
3. Open Capslux and follow the first-launch guide. Accessibility is needed for the capsule; notification access enables music and notification cards.
4. Calibrate the camera position, choose a theme and an app icon. Other permissions are optional.

## Installation troubleshooting

<details>
<summary><b>Why does Google Play Protect show a warning?</b></summary>

Capslux is open source under the [Apache 2.0 license](../LICENSE). Its source, [permission explanations](permissions.md) and [privacy policy](../PRIVACY.md) are available for inspection. It is designed to display a local camera capsule, not to collect passwords or transmit notification contents to the developer.

Android may request an additional scan for APKs installed outside Google Play. Capslux uses sensitive Android capabilities, including Accessibility and notification access, for its overlay and event cards. These capabilities can also be misused by unrelated apps. A warning is not by itself proof of malware, but open source is not a guarantee that every downloaded APK is safe.

- Download only from official project releases and verify the checksum.
- If Play Protect shows **App scan recommended**, we recommend choosing **Scan app**. On some devices, **More details** expands the dialog to reveal **Install without scanning**. If you have verified the official APK and choose not to submit it for the optional additional scan, you can use that option when available. This applies to the optional scan prompt, not a confirmed harmful-app block; Play Protect stays enabled. Button labels and availability vary by Android version and device.
- If Play Protect explicitly blocks it as harmful, stop and report the exact warning, Android version and release version through [Support](../SUPPORT.md). The developer can investigate and request a review if the classification is incorrect.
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

Allowing restricted settings only unlocks the relevant settings; it does not enable Accessibility or notification access automatically.

If the menu item is missing, try the permission normally first. Menu names vary by manufacturer. See [Android Help](https://support.google.com/android/answer/12623953) or contact [Support](../SUPPORT.md). Capslux cannot grant the permission itself.

</details>
