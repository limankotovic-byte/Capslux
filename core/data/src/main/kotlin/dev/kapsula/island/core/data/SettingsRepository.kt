package dev.kapsula.island.core.data

import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.kapsula.island.core.model.KapsulaSettings
import dev.kapsula.island.core.model.SettingsSchema
import dev.kapsula.island.core.model.synchronizeAppearance
import dev.kapsula.island.core.model.withoutRetiredActions
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject

internal val SETTINGS_JSON_KEY = stringPreferencesKey("settings_json")
internal val SCHEMA_VERSION_KEY = intPreferencesKey("schema_version")

private val DEFAULT_JSON: Json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

/**
 * Единый источник правды по настройкам (06 §4): DataStore Preferences, внутри —
 * версионированный JSON-документ [KapsulaSettings]. Миграции применяются лениво
 * при чтении, результат записывается обратно при следующем [update].
 */
class SettingsRepository(
    private val dataStore: DataStore<Preferences>,
    private val json: Json = DEFAULT_JSON,
    private val migrations: SettingsMigrations = SettingsMigrations(),
    private val targetSchemaVersion: Int = SettingsSchema.CURRENT_VERSION,
) {
    val settings: Flow<KapsulaSettings> = dataStore.data.map { prefs -> decode(prefs) }.distinctUntilChanged()

    /** Текущее значение (одиночное чтение с применением миграций). */
    suspend fun current(): KapsulaSettings = decode(dataStore.data.first())

    suspend fun update(transform: (KapsulaSettings) -> KapsulaSettings): KapsulaSettings {
        val updated = dataStore.updateData { prefs ->
            val current = decode(prefs)
            val next = transform(current)
            if (next == current && prefs[SCHEMA_VERSION_KEY] == targetSchemaVersion) prefs else encode(next)
        }
        return decode(updated)
    }

    /** Сброс к значениям по умолчанию. */
    suspend fun reset() {
        dataStore.edit { it.clear() }
    }

    private var cached: Pair<Preferences, KapsulaSettings>? = null

    @Synchronized
    private fun decode(prefs: Preferences): KapsulaSettings {
        cached?.let { if (it.first == prefs) return it.second }
        return decodeDocument(prefs).also { cached = prefs to it }
    }

    private fun decodeDocument(prefs: Preferences): KapsulaSettings {
        val raw = prefs[SETTINGS_JSON_KEY] ?: return SettingsSchema.DEFAULTS
        val storedVersion = prefs[SCHEMA_VERSION_KEY] ?: SettingsSchema.CURRENT_VERSION
        val element = json.parseToJsonElement(raw).jsonObject
        val migrated: JsonObject =
            if (storedVersion < targetSchemaVersion) {
                migrations.migrate(element, storedVersion, targetSchemaVersion)
            } else {
                element
            }
        val rawSettings = json.decodeFromJsonElement(KapsulaSettings.serializer(), migrated).synchronizeAppearance()
        val decoded = rawSettings.copy(halo = rawSettings.halo.polished()).withoutRetiredActions()
        return if (storedVersion < targetSchemaVersion) {
            // После миграции версия в документе обязана совпасть с целевой.
            decoded.copy(schemaVersion = targetSchemaVersion)
        } else {
            decoded
        }
    }

    private fun encode(settings: KapsulaSettings): Preferences {
        val payload = settings.copy(halo = settings.halo.polished()).withoutRetiredActions()
        return androidx.datastore.preferences.core.mutablePreferencesOf(
            SETTINGS_JSON_KEY to json.encodeToString(payload),
            SCHEMA_VERSION_KEY to settings.schemaVersion,
        )
    }
}
