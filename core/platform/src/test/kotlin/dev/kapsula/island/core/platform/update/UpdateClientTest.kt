package dev.kapsula.island.core.platform.update

import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.net.HttpURLConnection
import java.net.URL
import java.net.UnknownHostException

/** Проверка обновлений (P-9): версии, разбор релиза и выбор APK-ассета. */
class UpdateClientTest {

    @Test
    fun `сравнение версий понимает префиксы, хвосты и разную длину`() {
        assertTrue(UpdateVersions.compare("0.2.0", "0.1.0") > 0)
        assertTrue(UpdateVersions.compare("v1.2", "1.1.9") > 0)
        assertEquals(0, UpdateVersions.compare("1.2", "1.2.0"))
        assertEquals(0, UpdateVersions.compare("v1.2.0", "1.2.0"))
        assertTrue(UpdateVersions.compare("0.2.0", "0.2") == 0)
        assertTrue(UpdateVersions.compare("2.0.0-beta", "2.0.0") < 0)
        assertTrue(UpdateVersions.compare("2.0.0", "2.0.0-rc") > 0)
        assertTrue(UpdateVersions.compare("10.0.0", "9.9.9") > 0)
        assertTrue(UpdateVersions.isNewer("1.0.1", "1.0.0"))
    }

    @Test
    fun `разбор релиза берёт версию, заметки и страницу`() {
        val info = ReleaseParser.parse(RELEASE_JSON)

        assertEquals("1.4.0", info.version)
        assertEquals("Новый остров", info.notes)
        assertEquals("2026-09-01T10:00:00Z", info.publishedAt)
        assertEquals("https://example.test/kapsula-universal.apk", info.apkUrl)
        assertEquals("https://example.test/releases/1.4.0", info.pageUrl)
    }

    @Test
    fun `без APK-ассетов остаётся только страница релиза`() {
        val info = ReleaseParser.parse(RELEASE_WITHOUT_ASSETS)

        assertNull(info.apkUrl)
        assertEquals("1.4.0", info.version)
    }

    @Test
    fun `выбор APK предпочитает универсальный, затем arm64`() {
        val chosen =
            ReleaseParser.pickApk(
                listOf(
                    ReleaseParser.ApkAsset("kapsula-arm64.apk", "arm64"),
                    ReleaseParser.ApkAsset("kapsula-universal.apk", "universal"),
                    ReleaseParser.ApkAsset("kapsula-x86.apk", "x86"),
                ),
            )

        assertEquals("universal", chosen)
    }

    @Test
    fun `битый релиз даёт понятную ошибку`() {
        assertThrows(IllegalArgumentException::class.java) { ReleaseParser.parse("""{"assets": []}""") }
        assertThrows(Exception::class.java) { ReleaseParser.parse("{не json") }
    }

    @Test
    fun `без источника обновлений нет сетевого запроса`() = runBlocking {
        val client = UpdateClient(currentVersion = "0.1.0", apiUrl = null) { error("Запрос не должен отправляться") }

        assertInstanceOf(UpdateCheck.Failed::class.java, client.check())
        Unit
    }

    @Test
    fun `недоступность сети даёт ошибку без падения и закрывает соединение`() = runBlocking {
        val url = "https://example.test/releases/latest"
        var disconnected = false
        val client =
            UpdateClient(currentVersion = "0.1.0", apiUrl = url) {
                object : HttpURLConnection(URL(url)) {
                    override fun getResponseCode(): Int = throw UnknownHostException()

                    override fun connect() = Unit

                    override fun disconnect() {
                        disconnected = true
                    }

                    override fun usingProxy(): Boolean = false
                }
            }

        assertInstanceOf(UpdateCheck.Failed::class.java, client.check())
        assertTrue(disconnected)
    }

    @Test
    fun `APK downloads must use the configured GitHub release path`() {
        val repository = "example/capslux"
        val official = "https://github.com/example/capslux/releases/download/v1.0.0/capslux-1.0.0.apk"
        assertTrue(ReleaseAssetPolicy.isOfficialApkUrl(repository, official))
        assertFalse(ReleaseAssetPolicy.isOfficialApkUrl(null, official))
        assertFalse(ReleaseAssetPolicy.isOfficialApkUrl(repository, official.replace("https:", "http:")))
        assertFalse(
            ReleaseAssetPolicy.isOfficialApkUrl(repository, official.replace("github.com", "github.com.example.net")),
        )
        assertFalse(
            ReleaseAssetPolicy.isOfficialApkUrl(repository, official.replace("example/capslux", "other/capslux")),
        )
        assertFalse(ReleaseAssetPolicy.isOfficialApkUrl(repository, official.replace(".apk", ".zip")))
        assertFalse(ReleaseAssetPolicy.isOfficialApkUrl(repository, official.replace("v1.0.0", "../other")))
        assertFalse(ReleaseAssetPolicy.isOfficialApkUrl(repository, official.replace("v1.0.0", "%2e%2e")))
    }

    private companion object {
        const val RELEASE_JSON =
            """
            {
              "tag_name": "v1.4.0",
              "name": "Kapsula 1.4.0",
              "body": "Новый остров",
              "published_at": "2026-09-01T10:00:00Z",
              "html_url": "https://example.test/releases/1.4.0",
              "assets": [
                { "name": "kapsula-arm64.apk", "browser_download_url": "https://example.test/kapsula-arm64.apk" },
                { "name": "kapsula-universal.apk", "browser_download_url": "https://example.test/kapsula-universal.apk" }
              ]
            }
            """

        const val RELEASE_WITHOUT_ASSETS =
            """
            {
              "tag_name": "v1.4.0",
              "body": "",
              "assets": []
            }
            """
    }
}
