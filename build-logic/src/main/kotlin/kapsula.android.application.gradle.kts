// Public Android application: separate application ID, minSdk 33, targetSdk 36.
// Kotlin встроен в AGP 9 (built-in Kotlin); jvmTarget наследует compileOptions.
import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.artifacts.VersionCatalogsExtension

plugins {
    id("com.android.application")
    id("io.gitlab.arturbosch.detekt")
    id("com.diffplug.spotless")
}

val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")
val ktlintVersion = libs.findVersion("ktlint").get().requiredVersion

extensions.configure<ApplicationExtension> {
    // Keep the existing Kotlin namespace; the application ID identifies the installed edition.
    namespace = "dev.kapsula.island"
    compileSdk = 36
    buildToolsVersion = "36.0.0"

    defaultConfig {
        applicationId = "dev.capslux.island"
        minSdk = 33
        targetSdk = 36
        versionCode = 15
        versionName = "0.9.1"
    }

    buildTypes {
        release {
            // Сжатие кода и ресурсов R8 только для release, с правилами Android по умолчанию.
            optimization {
                enable = true
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
}

detekt {
    buildUponDefaultConfig = true
    config.setFrom(rootDir.resolve("config/detekt/detekt.yml"))
}

spotless {
    kotlin {
        ktlint(ktlintVersion)
    }
    kotlinGradle {
        ktlint(ktlintVersion)
    }
}
