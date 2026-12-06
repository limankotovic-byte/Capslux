package dev.kapsula.island.core.platform.update

import dev.kapsula.island.core.platform.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL

/** Источник обновлений (05 §4.1, P-9) задаётся при сборке. Без него сеть не используется. */
object UpdateConfig {

    private val repository = BuildConfig.RELEASES_REPOSITORY.takeIf(String::isNotEmpty)
    val isConfigured: Boolean get() = repository != null
    val repositoryPage: String? get() = repository?.let { "https://github.com/$it" }

    internal val apiUrl: String? = repository?.let { "https://api.github.com/repos/$it/releases/latest" }
    internal val releasesPage = repository?.let { "https://github.com/$it/releases" }.orEmpty()

    /** Only release APKs served by the configured official repository are accepted. */
    fun isOfficialApkUrl(url: String): Boolean = ReleaseAssetPolicy.isOfficialApkUrl(repository, url)

    const val USER_AGENT_PREFIX: String = "Capslux"

    const val CONNECT_TIMEOUT_MS: Int = 10_000

    const val READ_TIMEOUT_MS: Int = 10_000
}

/** Pure URL policy, tested independently of build configuration. */
internal object ReleaseAssetPolicy {
    private const val HTTPS_PORT = 443

    fun isOfficialApkUrl(repository: String?, url: String): Boolean {
        if (repository.isNullOrBlank()) return false
        return runCatching {
            val uri = URI(url)
            val path = uri.normalize().path.orEmpty()
            uri.scheme == "https" && uri.host == "github.com" &&
                uri.userInfo == null && (uri.port == -1 || uri.port == HTTPS_PORT) &&
                path.startsWith("/$repository/releases/download/") &&
                path.endsWith(".apk", ignoreCase = true) && path == uri.path &&
                path.split('/').none { it == "." || it == ".." } &&
                uri.fragment == null
        }.getOrDefault(false)
    }
}

/** Доступное обновление: версия, заметки, ссылка на APK и страница релиза. */
data class UpdateInfo(
    val version: String,
    val notes: String,
    val publishedAt: String,
    val apkUrl: String?,
    val pageUrl: String,
)

/** Результат проверки обновлений. */
sealed interface UpdateCheck {
    data object UpToDate : UpdateCheck

    data class Available(
        val info: UpdateInfo,
    ) : UpdateCheck

    data class Failed(
        val reason: String,
    ) : UpdateCheck
}

/** Сравнение версий без внешних библиотек: `1.2`, `v1.2.0`, `2.0.0-beta`. */
object UpdateVersions {

    fun compare(
        first: String,
        second: String,
    ): Int {
        val (firstNumbers, firstTag) = split(first)
        val (secondNumbers, secondTag) = split(second)
        val numeric = compareNumbers(firstNumbers, secondNumbers)
        if (numeric != 0) return numeric
        return when {
            firstTag == null && secondTag == null -> 0
            firstTag == null -> 1
            secondTag == null -> -1
            else -> firstTag.compareTo(secondTag)
        }
    }

    fun isNewer(
        candidate: String,
        current: String,
    ): Boolean = compare(candidate, current) > 0

    private fun split(raw: String): Pair<List<Int>, String?> {
        val cleaned =
            raw
                .trim()
                .removePrefix("v")
                .removePrefix("V")
                .substringBefore('+')
                .substringBefore(' ')
        val main = cleaned.substringBefore('-')
        val tag = cleaned.substringAfter('-', missingDelimiterValue = "").ifEmpty { null }
        val numbers =
            main
                .split('.')
                .map { part -> part.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
                .ifEmpty { listOf(0) }
        return numbers to tag
    }

    private fun compareNumbers(
        first: List<Int>,
        second: List<Int>,
    ): Int {
        val size = maxOf(first.size, second.size)
        for (index in 0 until size) {
            val left = first.getOrElse(index) { 0 }
            val right = second.getOrElse(index) { 0 }
            if (left != right) return left.compareTo(right)
        }
        return 0
    }
}

/** Разбор ответа GitHub Releases: только поля, которые нужны экрану. */
object ReleaseParser {

    private const val MAX_NOTES_CHARS = 2_000

    fun parse(json: String): UpdateInfo {
        val root = Json.parseToJsonElement(json).jsonObject
        val tag = root.string("tag_name").ifEmpty { root.string("name") }
        val version = tag.removePrefix("v").removePrefix("V")
        require(version.isNotEmpty()) { "В релизе нет версии" }
        val notes = root.string("body").take(MAX_NOTES_CHARS)
        val assets = root["assets"] as? JsonArray ?: JsonArray(emptyList())
        val apk = pickApk(assets.mapNotNull { it.apkAsset() })
        return UpdateInfo(
            version = version,
            notes = notes,
            publishedAt = root.string("published_at"),
            apkUrl = apk,
            pageUrl = root.string("html_url").ifEmpty { UpdateConfig.releasesPage },
        )
    }

    /** Сначала универсальный APK, затем arm64, затем любой. */
    fun pickApk(assets: List<ApkAsset>): String? =
        assets
            .sortedWith(
                compareBy(
                    { asset -> asset.priority() },
                    { asset -> asset.name },
                ),
            ).firstOrNull()
            ?.url

    private fun ApkAsset.priority(): Int =
        when {
            name.contains("universal", ignoreCase = true) -> 0
            name.contains("arm64", ignoreCase = true) -> 1
            else -> 2
        }

    private fun JsonObject.string(key: String): String =
        runCatching { this[key]?.jsonPrimitive?.contentOrNull.orEmpty() }.getOrDefault("")

    private fun kotlinx.serialization.json.JsonElement.apkAsset(): ApkAsset? =
        runCatching { jsonObject }.getOrNull()?.let { asset ->
            val name = asset.string("name")
            val url = asset.string("browser_download_url")
            if (name.endsWith(".apk", ignoreCase = true) && url.isNotEmpty()) ApkAsset(name, url) else null
        }

    /** Имя и ссылка на APK-ассет релиза. */
    data class ApkAsset(
        val name: String,
        val url: String,
    )
}

/**
 * Проверка обновлений через GitHub Releases (P-9). Никаких сетевых библиотек:
 * один GET-запрос и разбор JSON. Ничего не отправляется на сервер (T-05).
 */
class UpdateClient(
    private val currentVersion: String,
    private val apiUrl: String? = UpdateConfig.apiUrl,
    private val openConnection: (String) -> HttpURLConnection = { URL(it).openConnection() as HttpURLConnection },
) {
    suspend fun check(): UpdateCheck = withContext(Dispatchers.IO) {
        val url = apiUrl ?: return@withContext UpdateCheck.Failed("Источник обновлений для этой сборки не настроен")
        val connection =
            try {
                openConnection(url)
            } catch (_: IOException) {
                return@withContext UpdateCheck.Failed(NETWORK_ERROR)
            }
        try {
            withConnection(connection)
        } catch (_: IOException) {
            UpdateCheck.Failed(NETWORK_ERROR)
        } finally {
            connection.disconnect()
        }
    }

    private fun withConnection(connection: HttpURLConnection): UpdateCheck {
        connection.requestMethod = "GET"
        connection.connectTimeout = UpdateConfig.CONNECT_TIMEOUT_MS
        connection.readTimeout = UpdateConfig.READ_TIMEOUT_MS
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        connection.setRequestProperty("User-Agent", "${UpdateConfig.USER_AGENT_PREFIX}/$currentVersion")
        val code = connection.responseCode
        return when {
            code == HTTP_FORBIDDEN || code == HTTP_TOO_MANY_REQUESTS ->
                UpdateCheck.Failed("GitHub ограничил число проверок — попробуйте позже")

            code != HTTP_OK -> UpdateCheck.Failed("Сервер ответил кодом $code")
            else -> evaluate(connection)
        }
    }

    private fun evaluate(connection: HttpURLConnection): UpdateCheck {
        val body = connection.inputStream.bufferedReader().use { it.readText() }
        val info =
            runCatching { ReleaseParser.parse(body) }.getOrNull()
                ?: return UpdateCheck.Failed("Не удалось прочитать ответ сервера")
        return if (UpdateVersions.isNewer(info.version, currentVersion)) {
            UpdateCheck.Available(info)
        } else {
            UpdateCheck.UpToDate
        }
    }

    private companion object {
        const val NETWORK_ERROR = "Не удалось связаться с GitHub — проверьте подключение к сети"
        const val HTTP_OK = 200
        const val HTTP_FORBIDDEN = 403
        const val HTTP_TOO_MANY_REQUESTS = 429
    }
}
