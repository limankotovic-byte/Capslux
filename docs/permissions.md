# Permissions

Capslux uses the accessibility service to present the capsule and respond to configured actions. Notification access enables event and media cards. Optional permissions support Bluetooth connection events, network state, phone state, Wi-Fi information, screenshots, Do Not Disturb, and foreground reliability.

Android may restrict access depending on firmware and installation source. Grant only the permissions needed for features you use. The system notification settings can hide the persistent status notification separately from recovery alerts. See [Privacy](../PRIVACY.md) for data handling.

## Restricted settings on Android 13+

If Android refuses to enable Accessibility or notification access, use the built-in first-launch guide or the Permissions screen. First try opening the permission normally. If the system shows a restricted-settings warning, and you trust the verified installation, open Capslux app info using the guide, choose the three-dot More menu → Allow restricted settings, and return to the guide to enable the service. Confirm with your screen lock if requested. Menu labels vary by device. See [Android Help](https://support.google.com/android/answer/12623953).

Play Protect is a separate safety check. Keep it enabled and report suspected false positives to the project rather than disabling protection. See [Play Protect help](https://support.google.com/googleplay/answer/2812853).

## Individual alerts

Tap an alert that needs access or enable its switch to open the corresponding Android settings. Bluetooth access is only needed for ordinary Bluetooth connection alerts; no dedicated headphone integration is included in the public edition. You can grant Nearby devices access from App info if you use those alerts.
