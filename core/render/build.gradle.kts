import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.MapProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction
import java.net.URI
import java.security.MessageDigest

// Рендер острова: один и тот же код рисует капсулу в оверлее (04 §1) и живое превью
// на экранах настроек (S3). Вынесен из service:overlay, чтобы UI мог его переиспользовать
// без зависимости от службы доступности.
plugins {
    id("kapsula.android.library")
}

dependencies {
    implementation(project(":core:model"))
}

/*
 * Variable fonts distributed under SIL OFL. Pin the source revision and verify
 * the Git blob hash before packaging. The app never downloads fonts at runtime.
 */
val fontRevision = "6ebe737e44fd64ee736bbc6feed6136a6dbfd222"
val fontSources =
    mapOf(
        "comfortaa" to
            listOf(
                "comfortaa/Comfortaa%5Bwght%5D.ttf",
                "8b8e5f81bf740a8154bb6cd9f4eee5ac4bda6b18",
            ),
        "exo2" to
            listOf(
                "exo2/Exo2%5Bwght%5D.ttf",
                "9cb20188a07687580312d2099e6c79ca8ecb7b58",
            ),
        "unbounded" to
            listOf(
                "unbounded/Unbounded%5Bwght%5D.ttf",
                "e3c064ddfa3acdd3af2e0f06cd2f2288cc4fcae3",
            ),
        "jetbrainsmono" to
            listOf(
                "jetbrainsmono/JetBrainsMono%5Bwght%5D.ttf",
                "aa310be8b717fe3774f9444dd89d5f4101cc6d10",
            ),
    )

abstract class PrepareKapsluxFonts : DefaultTask() {
    @get:Input
    abstract val revision: Property<String>

    @get:Input
    abstract val sources: MapProperty<String, List<String>>

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun prepare() {
        val folder =
            outputDirectory
                .get()
                .asFile
                .resolve("kapslux-fonts")
                .apply { mkdirs() }

        fun gitBlobHash(bytes: ByteArray): String {
            val digest = MessageDigest.getInstance("SHA-1")
            digest.update("blob ${bytes.size}\u0000".toByteArray(Charsets.UTF_8))
            return digest.digest(bytes).joinToString("") { "%02x".format(it) }
        }
        sources.get().forEach { (name, source) ->
            val (path, expected) = source
            val target = folder.resolve("$name.ttf")
            if (!target.isFile || gitBlobHash(target.readBytes()) != expected) {
                val connection =
                    URI("https://raw.githubusercontent.com/google/fonts/${revision.get()}/ofl/$path")
                        .toURL()
                        .openConnection()
                        .apply {
                            connectTimeout = 15_000
                            readTimeout = 30_000
                        }
                val bytes = connection.getInputStream().use { it.readBytes() }
                check(gitBlobHash(bytes) == expected) { "Font checksum mismatch: $name" }
                target.writeBytes(bytes)
            }
        }
    }
}

val prepareKapsluxFonts =
    tasks.register<PrepareKapsluxFonts>("prepareKapsluxFonts") {
        revision.set(fontRevision)
        sources.set(fontSources)
        outputDirectory.set(layout.buildDirectory.dir("generated/kapsluxFonts/assets"))
    }

// AGP 9 запрещает Provider-каталоги в SourceSet API: отдаём сгенерированные assets
// через variant API, чтобы зависимость задачи и mergeAssets создалась автоматически.
androidComponents {
    onVariants { variant ->
        variant.sources.assets?.addGeneratedSourceDirectory(prepareKapsluxFonts) { it.outputDirectory }
    }
}
