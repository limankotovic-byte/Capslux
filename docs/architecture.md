# Architecture

Capslux is a native Android application written in Kotlin. The UI uses Jetpack Compose; the camera overlay is rendered separately using Android canvas and window APIs.

- `app`: application composition, navigation and manifest.
- `core/model`: settings, geometry, event models and backup format.
- `core/data`: persisted settings and migrations.
- `core/platform`: Android permission checks, intents and optional GitHub update client.
- `core/render` and `core/ui`: rendering, themes, preview and UI components.
- `service/accessibility`: overlay lifecycle and event coordination.
- `service/overlay`: geometry, animations and touch routing.
- `service/listener`, `service/media`, `service/sources`: notification, media and system event integration.
- `service/reliability`: foreground service, recovery and opt-in diagnostics.
- `service/actions`, `service/widget`: actions, rules and widget integration.
- `feature/*`: configuration screens.

The UI is not responsible for the overlay lifecycle. Keep device-specific behavior behind platform and service boundaries. User settings, events and diagnostic counters are processed locally. See [Privacy](../PRIVACY.md).
