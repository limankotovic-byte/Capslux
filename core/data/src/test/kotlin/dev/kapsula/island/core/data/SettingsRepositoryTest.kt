package dev.kapsula.island.core.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.kapsula.island.core.model.BackupCodec
import dev.kapsula.island.core.model.BackupDocument
import dev.kapsula.island.core.model.BackupException
import dev.kapsula.island.core.model.BackupSections
import dev.kapsula.island.core.model.CompanionShape
import dev.kapsula.island.core.model.DarkMode
import dev.kapsula.island.core.model.IslandAppearance
import dev.kapsula.island.core.model.IslandSettings
import dev.kapsula.island.core.model.IslandSide
import dev.kapsula.island.core.model.KapsulaPalettes
import dev.kapsula.island.core.model.KapsulaSettings
import dev.kapsula.island.core.model.SettingsSchema
import dev.kapsula.island.core.model.synchronizeAppearance
import dev.kapsula.island.core.model.ThemeConfig
import dev.kapsula.island.core.model.ThemePreset
import dev.kapsula.island.core.model.withThemePreset
import dev.kapsula.island.core.model.WidgetSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

class SettingsRepositoryTest {

    @TempDir
    lateinit var tempDir: Path

    private var scope: CoroutineScope? = null

    @AfterEach
    fun tearDown() {
        scope?.cancel()
        scope = null
    }

    private fun newDataStore(): DataStore<Preferences> {
        val file = tempDir.resolve("settings-${System.nanoTime()}.preferences_pb").toFile()
        scope = CoroutineScope(Dispatchers.IO + Job())
        return PreferenceDataStoreFactory.create(scope = scope!!, produceFile = { file })
    }

    @Test
    fun `пустой store отдаёт значения по умолчанию`() = runTest {
        val repository = SettingsRepository(newDataStore())

        val settings = repository.current()

        assertEquals(SettingsSchema.DEFAULTS, settings)
        assertEquals(ThemePreset.BIOLUMINESCENCE, settings.theme.preset)
        assertEquals(SettingsSchema.CURRENT_VERSION, settings.schemaVersion)
    }

    @Test
    fun `обновление настроек персистится для нового репозитория на том же store`() = runTest {
        val dataStore = newDataStore()
        SettingsRepository(dataStore).update {
            it.withThemePreset(ThemePreset.QUANTUM_NIGHT).copy(
                island = it.island.copy(side = IslandSide.LEFT, widthDp = 220),
            )
        }

        val reread = SettingsRepository(dataStore).current()

        assertEquals(IslandSide.LEFT, reread.island.side)
        assertEquals(220, reread.island.widthDp)
        assertEquals(IslandAppearance.NEON, reread.style.appearance)
        assertEquals(ThemePreset.QUANTUM_NIGHT, reread.theme.preset)
        assertEquals(SettingsSchema.CURRENT_VERSION, reread.schemaVersion)
    }

    @Test
    fun `секционный импорт S5 заменяет только объявленные разделы в текущих настройках`() = runTest {
        val repository = SettingsRepository(newDataStore())
        val codec = BackupCodec()
        val imported =
            KapsulaSettings(
                island = IslandSettings(widthDp = 120),
                theme = ThemeConfig(darkMode = DarkMode.DARK),
                onboardingCompleted = true,
            )
        val sections = listOf(BackupSections.APPEARANCE)
        val files =
            listOf(
                BackupCodec.DEFAULT_JSON.encodeToString(BackupDocument(sections = sections, settings = imported)),
                codec.encode(imported, sections, exportedAt = 0L, appVersion = "0.1.0"),
            )

        for (file in files) {
            repository.update { KapsulaSettings(widget = WidgetSettings(appWidgetId = 9)) }
            val transform = codec.prepareImport(file)
            // Слияние должно видеть правку, сделанную после разбора файла.
            val current = repository.update { it.copy(island = it.island.copy(widthDp = 220)) }

            repository.update(transform)

            assertEquals(current.copy(theme = imported.theme).synchronizeAppearance(), repository.current())
        }
    }

    @Test
    fun `импорт плоской копии S6 заменяет настройки целиком и не запускает онбординг`() = runTest {
        val repository = SettingsRepository(newDataStore())
        repository.update { it.copy(island = it.island.copy(widthDp = 220), widget = WidgetSettings(appWidgetId = 9)) }
        val imported = KapsulaSettings(theme = ThemeConfig(darkMode = DarkMode.DARK))
        val file = Json.encodeToString(imported)

        repository.update(BackupCodec().prepareImport(file))

        assertEquals(imported.copy(onboardingCompleted = true).synchronizeAppearance(), repository.current())
    }

    @Test
    fun `секционная копия без данных объявленного раздела не применяется`() = runTest {
        val repository = SettingsRepository(newDataStore())
        val current = repository.update { it.copy(theme = it.theme.copy(darkMode = DarkMode.DARK)) }
        val file = """{"sections":[{"id":"appearance","title":"Оформление"}],"settings":{}}"""

        val attempt = runCatching { repository.update(BackupCodec().prepareImport(file)) }

        assertInstanceOf(BackupException.Broken::class.java, attempt.exceptionOrNull())
        assertEquals(current, repository.current())
    }

    @Test
    fun `миграция v1 в v2 применяется при чтении`() = runTest {
        val dataStore = newDataStore()
        // Документ «старой схемы»: тема хранилась полем id, онбординга ещё не было.
        val legacy =
            """
            {
              "schemaVersion": 1,
              "theme": { "id": "system" },
              "companion": { "enabled": true, "shape": "DIAMOND" }
            }
            """.trimIndent()
        dataStore.edit { prefs ->
            prefs[stringPreferencesKey("settings_json")] = legacy
            prefs[intPreferencesKey("schema_version")] = 1
        }
        val repository = SettingsRepository(dataStore, migrations = SettingsMigrations())

        val migrated = repository.current()

        assertEquals(2, migrated.schemaVersion)
        assertEquals(KapsulaPalettes.DEFAULT_ID, migrated.theme.paletteId)
        assertEquals(DarkMode.SYSTEM, migrated.theme.darkMode)
        assertEquals(CompanionShape.SHARP_BEARD, migrated.companion.shape)
        assertTrue(migrated.onboardingCompleted, "обновлённая установка не показывает онбординг заново")
        // Повторное чтение даёт тот же результат.
        assertEquals(migrated.copy(schemaVersion = 1), repository.current().copy(schemaVersion = 1))
    }

    @Test
    fun `отсутствующий шаг миграции даёт внятную ошибку`() = runTest {
        val dataStore = newDataStore()
        dataStore.edit { prefs ->
            prefs[stringPreferencesKey("settings_json")] =
                Json.encodeToString(KapsulaSettings(schemaVersion = 2))
            prefs[intPreferencesKey("schema_version")] = 2
        }
        val repository = SettingsRepository(dataStore, targetSchemaVersion = 3)

        var thrown: IllegalStateException? = null
        try {
            repository.current()
        } catch (e: IllegalStateException) {
            thrown = e
        }

        assertTrue(thrown != null, "ожидался IllegalStateException")
        assertTrue(thrown!!.message!!.contains("2 → 3"))
    }
}
