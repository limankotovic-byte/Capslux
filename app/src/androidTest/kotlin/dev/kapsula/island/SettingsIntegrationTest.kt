package dev.kapsula.island

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.kapsula.island.core.data.di.settingsRepository
import dev.kapsula.island.core.model.AlertCatalog
import dev.kapsula.island.core.model.AlertConfig
import dev.kapsula.island.core.model.AlertResolver
import dev.kapsula.island.core.model.BackupCodec
import dev.kapsula.island.core.model.BackupSections
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsIntegrationTest {
    @Test
    fun importCommitsAndRejectsBrokenDocuments() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as KapsulaApplication
        val repository = app.settingsRepository
        val updater = app.container.settingsUpdater
        val codec = BackupCodec()
        runBlocking {
            val original = repository.current()
            try {
                val kind = AlertCatalog.MEDIA.kind
                val disabled = original.copy(alerts = listOf(AlertConfig(kind = kind, enabled = false)))
                val text = codec.encode(disabled, listOf(BackupSections.ALERTS), 0L, "test")
                val saved = updater.commit(codec.prepareImport(text))
                assertEquals(false, AlertResolver.resolve(kind, repository.current())?.enabled)
                assertEquals(original.island, saved.island)
                assertTrue(runCatching { updater.commit(codec.prepareImport("{")) }.isFailure)
                assertTrue(runCatching { updater.commit { error("abort") } }.isFailure)
                assertEquals(saved, repository.current())
            } finally {
                updater.commit { original }
            }
        }
    }
}
