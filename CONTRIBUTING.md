# Contributing to Capslux

Open an issue for reproducible bugs or proposed changes. Keep pull requests focused and describe the problem, the change and verification performed. Use clear Conventional Commit titles, avoid unrelated formatting, and do not rewrite shared history.

Use JDK 17 and Android SDK 36. Before submitting code, run:

```sh
python3 tools/check-localization.py --strict --missing --kotlin-candidates
./gradlew spotlessCheck detekt test :app:assembleDebug
```

Add tests for new logic and describe device/Android version for UI changes. Include screenshots when useful. Respect module boundaries and preserve all supported locales. Do not commit signing keys, credentials, build artifacts, private logs or proprietary resources. Never add automatic collection of personal data.

See [Support](SUPPORT.md) and [Security](SECURITY.md).
