# Kapslux fonts

Exo 2, Comfortaa, Unbounded and JetBrains Mono are distributed under SIL Open Font License 1.1. Original copyright notices and licenses are included under `src/main/assets/kapslux-fonts/licenses/` and packaged with the APK.

Source: https://github.com/google/fonts/tree/6ebe737e44fd64ee736bbc6feed6136a6dbfd222/ofl

The `prepareKapsluxFonts` task retrieves the original variable font files from the pinned revision and verifies their Git blob SHA-1. Initial builds require network access to raw.githubusercontent.com; later builds reuse the verified generated assets until cleaned. No font downloads occur on the phone.
