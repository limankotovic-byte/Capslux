// Платформенные проверки разрешений и переходы в системные экраны (07 §4–5).
// Не зависит от служебных модулей: имена компонентов известны строками.
import com.android.build.api.dsl.LibraryExtension

plugins {
    id("kapsula.android.library")
}

val releasesRepository =
    providers
        .gradleProperty("kapsula.releasesRepository")
        .orElse("")
        .get()
        .trim()
require(releasesRepository.isEmpty() || releasesRepository.matches(Regex("[A-Za-z0-9-]+/[A-Za-z0-9_.-]+"))) {
    "kapsula.releasesRepository должен быть в формате OWNER/REPO"
}

extensions.configure<LibraryExtension> {
    buildFeatures.buildConfig = true
    defaultConfig {
        buildConfigField("String", "RELEASES_REPOSITORY", "\"$releasesRepository\"")
    }
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:common"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.core)
    // Разбор ответа GitHub Releases (P-9): без сетевых библиотек.
    implementation(libs.kotlinx.serialization.json)
}
