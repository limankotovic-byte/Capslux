// Точка входа: DI-контейнер, навигация Compose, MainActivity (06 §2).
import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.DefaultTask
import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import org.gradle.api.artifacts.result.UnresolvedDependencyResult
import org.gradle.api.attributes.Category
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import java.util.Properties

plugins {
    id("kapsula.android.application.compose")
}

val releaseSigningEnvironment =
    mapOf(
        "storeFile" to "CAPSLUX_PUBLIC_RELEASE_STORE_FILE",
        "storePassword" to "CAPSLUX_PUBLIC_RELEASE_STORE_PASSWORD",
        "keyAlias" to "CAPSLUX_PUBLIC_RELEASE_KEY_ALIAS",
        "keyPassword" to "CAPSLUX_PUBLIC_RELEASE_KEY_PASSWORD",
    ).mapValues { (_, name) -> providers.environmentVariable(name).orNull }

val releaseSigning =
    if (releaseSigningEnvironment.values.any { it != null }) {
        releaseSigningEnvironment
    } else {
        val propertiesFile = rootProject.layout.projectDirectory.file("public-keystore.properties")
        providers.fileContents(propertiesFile).asText.orNull?.let { contents ->
            val properties = Properties()
            contents.reader().use { properties.load(it) }
            releaseSigningEnvironment.keys.associateWith { properties.getProperty(it) }
        }
    }

extensions.configure<ApplicationExtension> {
    defaultConfig.testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    val releaseConfig =
        releaseSigning?.let { values ->
            val missing = values.filterValues { it.isNullOrBlank() }.keys
            require(missing.isEmpty()) { "Incomplete public release signing configuration: ${missing.joinToString()}" }
            val keystore = rootProject.file(checkNotNull(values.getValue("storeFile")))
            require(keystore.isFile && keystore.canRead()) { "Public release keystore is unavailable" }

            signingConfigs.create("release") {
                storeType = "JKS"
                storeFile = keystore
                storePassword = values.getValue("storePassword")
                keyAlias = values.getValue("keyAlias")
                keyPassword = values.getValue("keyPassword")
            }
        }

    buildTypes.named("release") {
        signingConfig = releaseConfig
    }
}

dependencies {
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    implementation(project(":core:common"))
    implementation(project(":core:data"))
    implementation(project(":core:model"))
    implementation(project(":core:ui"))
    implementation(project(":core:render"))
    implementation(project(":core:platform"))
    implementation(project(":service:accessibility"))
    implementation(project(":service:listener"))
    implementation(project(":service:widget"))
    implementation(project(":service:reliability"))

    // Экраны настроек (09 Этап 3).
    implementation(project(":feature:home"))
    implementation(project(":feature:island"))
    implementation(project(":feature:behavior"))
    implementation(project(":feature:rules"))
    implementation(project(":feature:settings"))
    implementation(project(":feature:backup"))
    implementation(project(":feature:onboarding"))
    implementation(project(":feature:about"))
    implementation(project(":feature:support"))

    // Класс DataStore появляется в публичной сигнатуре SettingsRepository,
    // которую собирает composition root (AppContainer).
    implementation(libs.androidx.datastore.preferences)
    // FileProvider в манифесте приложения (P-9) и утилиты платформы.
    implementation(libs.androidx.core.ktx)
}

/** Inventory of resolved external runtime artifacts for each APK variant (before R8). */
abstract class GenerateRuntimeNotices : DefaultTask() {
    @get:Input
    abstract val coordinates: ListProperty<String>

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val apacheLicense: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val projectNotice: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val protobufLicense: RegularFileProperty

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun generate() {
        val directory =
            outputDirectory
                .get()
                .asFile
                .resolve("open-source")
                .apply { mkdirs() }
        directory.resolve("runtime-libraries.txt").writeText(
            coordinates
                .get()
                .distinct()
                .sorted()
                .joinToString("\n", postfix = "\n"),
        )
        apacheLicense.get().asFile.copyTo(directory.resolve("Apache-2.0.txt"), overwrite = true)
        projectNotice.get().asFile.copyTo(directory.resolve("NOTICE.txt"), overwrite = true)
        protobufLicense.get().asFile.copyTo(directory.resolve("Protobuf-BSD-3-Clause.txt"), overwrite = true)
    }
}

androidComponents {
    onVariants { variant ->
        // Резолвим граф (resolutionResult), а не артефакты: в AGP 9.5 artifact selection
        // для releaseRuntimeClasspath неоднозначен (десятки variant'ов по artifactType)
        // и падает при вычислении зависимостей таска.
        val runtimeClasspath = configurations.named("${variant.name}RuntimeClasspath")
        val generate =
            tasks.register<GenerateRuntimeNotices>(
                "generate${variant.name.replaceFirstChar { it.uppercaseChar() }}RuntimeNotices",
            ) {
                coordinates.set(
                    providers.provider {
                        val graph = runtimeClasspath.get().incoming.resolutionResult
                        // Gradle's graph API is lenient: check for incomplete resolution before writing the notices.
                        val unresolved =
                            graph.allDependencies
                                .filterIsInstance<UnresolvedDependencyResult>()
                                .firstOrNull()
                        if (unresolved != null) {
                            throw GradleException(
                                "Cannot resolve runtime dependency ${unresolved.attempted.displayName}",
                                unresolved.failure,
                            )
                        }
                        graph.allComponents.mapNotNull { component ->
                            val id = component.id as? ModuleComponentIdentifier ?: return@mapNotNull null
                            val hasRuntimeVariant =
                                component.variants.any { variant ->
                                    val category = variant.attributes.getAttribute(Category.CATEGORY_ATTRIBUTE)?.name
                                    category != Category.REGULAR_PLATFORM && category != Category.ENFORCED_PLATFORM
                                }
                            if (hasRuntimeVariant) "${id.group}:${id.module}:${id.version}" else null
                        }
                    },
                )
                apacheLicense.set(rootProject.layout.projectDirectory.file("licenses/Apache-2.0.txt"))
                projectNotice.set(rootProject.layout.projectDirectory.file("NOTICE"))
                protobufLicense.set(rootProject.layout.projectDirectory.file("licenses/Protobuf-BSD-3-Clause.txt"))
                outputDirectory.set(layout.buildDirectory.dir("generated/openSource/${variant.name}/assets"))
            }
        variant.sources.assets?.addGeneratedSourceDirectory(generate) { it.outputDirectory }
    }
}
