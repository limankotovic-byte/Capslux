# Third-party licensing

The application license is separate from the licenses of its dependencies.
The following records describe the upstream projects reviewed. The exact
resolved coordinates are recorded in [runtime-dependencies.md](docs/runtime-dependencies.md). See the release audit below.

## Application libraries

| Component | SPDX | Upstream source |
| --- | --- | --- |
| AndroidX / Jetpack (including Compose, Material 3, DataStore, Activity, Lifecycle, WorkManager and Material Icons Extended) | Apache-2.0 | https://github.com/androidx/androidx |
| DataStore repackaged Protobuf (`datastore-preferences-external-protobuf`) | BSD-3-Clause | https://android.googlesource.com/platform/frameworks/support/+/androidx-main/datastore/datastore-preferences-external-protobuf/build.gradle |
| Kotlin standard library | Apache-2.0 | https://github.com/JetBrains/kotlin |
| KotlinX Coroutines | Apache-2.0 | https://github.com/Kotlin/kotlinx.coroutines |
| KotlinX Serialization | Apache-2.0 | https://github.com/Kotlin/kotlinx.serialization |
| Guava ListenableFuture | Apache-2.0 | https://github.com/google/guava |
| Okio | Apache-2.0 | https://github.com/square/okio |
| JetBrains JVM annotations | Apache-2.0 | https://github.com/JetBrains/java-annotations |
| JSpecify | Apache-2.0 | https://github.com/jspecify/jspecify |
| KotlinX AtomicFU (atomicfu and atomicfu-jvm 0.28.0) | Apache-2.0 | https://central.sonatype.com/artifact/org.jetbrains.kotlinx/atomicfu-jvm/0.28.0 |

## Fonts bundled with the application

All four fonts use OFL-1.1. The original copyright notices, reserved font
names where applicable, and license texts are stored in
`core/render/src/main/assets/kapslux-fonts/licenses/`. Font sources are
pinned to Google Fonts revision `6ebe737e44fd64ee736bbc6feed6136a6dbfd222`.

| Font | SPDX | Original notice |
| --- | --- | --- |
| Comfortaa | OFL-1.1 | [OFL](core/render/src/main/assets/kapslux-fonts/licenses/comfortaa-OFL.txt) |
| Exo 2 | OFL-1.1 | [OFL](core/render/src/main/assets/kapslux-fonts/licenses/exo2-OFL.txt) |
| JetBrains Mono | OFL-1.1 | [OFL](core/render/src/main/assets/kapslux-fonts/licenses/jetbrainsmono-OFL.txt) |
| Unbounded | OFL-1.1 | [OFL](core/render/src/main/assets/kapslux-fonts/licenses/unbounded-OFL.txt) |

## Development dependencies (not shipped in the APK)

| Component | SPDX | Upstream source |
| --- | --- | --- |
| detekt | Apache-2.0 | https://github.com/detekt/detekt |
| Spotless | Apache-2.0 | https://github.com/diffplug/spotless |
| ktlint | MIT | https://github.com/ktlint/ktlint |
| JUnit Jupiter / Platform | EPL-2.0 | https://github.com/junit-team/junit-framework |

## Release audit

The release APK includes `assets/open-source/runtime-libraries.txt` with the
resolved external runtime coordinates before R8. The list may conservatively
include dependencies eliminated during optimization. It excludes BOMs and
test-only dependencies.

Run `python3 tools/audit-runtime-licenses.py path/to/app-release.apk` to
produce a review report for every resolved coordinate and check the packaged
license and font notices. The audit reports unmapped components as errors;
a known project mapping is not proof of an individual artifact's license.

Run `tools/collect-runtime-notices.py` after resolving the release artifacts.
It reviews exact-version Maven metadata, including inherited parent POM licenses, and collects original license and
notice files from cached runtime archives, including nested JARs. Missing or
unexpected license metadata is reported as an error rather than guessed.
Before publishing, review the resulting evidence and artwork provenance. Preserve applicable notices
from the original distributions and include them with the APK and release
assets. Do not silently assign Apache-2.0 to unfamiliar libraries.
