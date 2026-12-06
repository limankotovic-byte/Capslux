package dev.kapsula.island.service.listener

import dev.kapsula.island.core.model.TransferDirection
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class TransferTrackerTest {
    @Test
    fun `каналы KDE Connect различают отправку, приём и завершение`() {
        val kde = "org.kde.kdeconnect_tp"
        assertEquals(TransferDirection.UP, transferDirection(kde, "filetransfer_upload"))
        assertEquals(TransferDirection.DOWN, transferDirection(kde, "filetransfer"))
        assertNull(transferDirection(kde, "filetransfer_complete"))
        assertNull(transferDirection(kde, "filetransfer_error"))
        assertNull(transferDirection(kde, "default"))
    }

    @Test
    fun `Bluetooth и загрузки принимаются, несвязанный прогресс не принимается`() {
        assertEquals(TransferDirection.BLUETOOTH, transferDirection("com.android.bluetooth", "opp"))
        assertEquals(TransferDirection.DOWN, transferDirection("org.mozilla.firefox", "downloads"))
        assertEquals(TransferDirection.DOWN, transferDirection("com.android.providers.downloads", "active"))
        assertNull(transferDirection("org.example", "sync"))
    }

    @Test
    fun `known store channels and unknown progress`() {
        listOf("com.android.vending", "zed.rainxch.githubstore", "org.fdroid.fdroid",
            "com.aurora.store", "com.huawei.appmarket", "ru.vk.store", "com.xiaomi.mipicks",
            "com.sec.android.app.samsungapps").forEach {
            assertEquals(TransferDirection.DOWN, transferDirection(it, "opaque_channel"))
        }
        assertNull(StoreCatalog.find("org.example.store"))
        assertNull(storeProgress("recommendations", "New apps"))
        assertEquals(0.68f, storeProgress("opaque", "Downloading 68%")?.fraction)
        assertEquals(true, storeProgress("installing", "Installing")?.indeterminate)
        assertEquals(true, storeProgress("opaque", "Осталось 5 минут", "Скачивается")?.indeterminate)
        assertEquals(true, storeProgress("opaque", "Remaining 5 minutes")?.indeterminate)
        assertEquals(true, storeProgress("app_downloads", "v1.9.3")?.indeterminate)
        assertNull(storeProgress("app_downloads", "Download failed"))
    }

    @Test
    fun `download completion is separate from installation and unknown ends`() {
        assertEquals(true, downloadEndEvidence(TransferProgress(100, 100, false), null))
        assertEquals(false, downloadEndEvidence(TransferProgress(99, 100, false), null))
        assertEquals(false, downloadEndEvidence(TransferProgress(100, 100, true), null))
        assertEquals(true, isExplicitDownloadSuccess("Скачивание завершено"))
        assertEquals(false, isExplicitDownloadSuccess("Download failed"))
        assertEquals(true, isInstallingStatus("Installing"))
        assertEquals(false, isInstallingStatus("Installing failed"))
    }

    @Test
    fun `размер из текста загрузки переводится в байты`() {
        assertEquals(TransferSizes(12_400_000, 48_000_000), parseSizes("Song.flac · 12,4 МБ из 48,0 МБ"))
        assertEquals(TransferSizes(1_500_000, 2_000_000), parseSizes("1.5 MB of 2.0 MB"))
        assertEquals(TransferSizes(1_048_576, 2_097_152), parseSizes("1 MiB / 2 MiB"))
        assertNull(parseSizes("12,4 МБ"), "без второго размера неизвестен объём файла")
        assertNull(parseSizes("50 % из 100 %"))
        assertNull(parseSizes("48 МБ из 12 МБ"), "остаток больше файла — это не прогресс")
    }

    @Test
    fun `текстовый процент читается только как ограниченный запасной вариант`() {
        assertEquals(0.68f, requireNotNull(parsePercent("Загрузка 68 %")), 0.001f)
        assertEquals(0.68f, requireNotNull(parsePercent("Downloading 68%")), 0.001f)
        assertEquals(0.685f, requireNotNull(parsePercent("Передача 68,5 %")), 0.001f)
        assertNull(parsePercent("50 % из 100 %"), "два процента — это не доля одного этапа")
        assertNull(parsePercent("Скачивание файла"))
        assertNull(parsePercent("Скидка 150 %"), "значение вне диапазона не принимается")
        assertNull(parsePercent("Скачивание 1000%"), "последние цифры нельзя принимать как 0 %")
        assertNull(parsePercent("Скачивание −5%"))
    }

    @Test
    fun `скорость считается только по приросту байтов и сбрасывается на новом файле`() {
        val rate = TransferRate()
        assertNull(rate.observe(doneBytes = null, now = 0L))
        assertNull(rate.observe(doneBytes = 1_000_000, now = 1_000L))
        assertNull(rate.observe(doneBytes = 1_000_000, now = 1_700L), "без прироста скорость неизвестна")
        assertEquals(2_500_000f, rate.observe(doneBytes = 3_000_000, now = 2_500L)!!, 1f)
        assertNull(rate.observe(doneBytes = 500_000, now = 3_600L), "новый файл начинает счёт заново")
        assertEquals(1_000_000f, rate.observe(doneBytes = 1_500_000, now = 4_600L)!!, 1f)
    }

    @Test
    fun `шкала 100 процентов не считается размером файла`() {
        val percent = TransferProgress(progress = 30, maximum = 100, indeterminate = false)
        val bytes = TransferProgress(progress = 500, maximum = 1_000_000, indeterminate = false)

        assertNull(percent.scaleBytes)
        assertEquals(1_000_000L, bytes.scaleBytes)
        assertEquals(0.3f, percent.fraction!!, 0.0001f)
    }
}
