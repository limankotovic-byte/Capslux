package dev.kapsula.island.core.model

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Ошибка чтения файла настроек: всегда с текстом, который можно показать человеку. */
sealed class BackupException(
    message: String,
) : Exception(message) {
    /** Файл не является документом настроек или повреждён. */
    data class Broken(
        val reason: String,
    ) : BackupException(reason)

    /** Файл создан более новой версией приложения. */
    data class TooNew(
        val version: Int,
    ) : BackupException("Файл создан более новой версией приложения (схема $version)")

    /** В документе нет ни одного знакомого раздела. */
    data object NoSections : BackupException("В файле нет разделов настроек Kapsula")
}

/**
 * Кодек бэкапа (06 §4, F-17): один JSON-документ, версионируемая схема, совместимость
 * с первой версией файла (когда сохранялись просто настройки без обёртки).
 */
class BackupCodec(
    private val json: Json = DEFAULT_JSON,
) {
    private val exportJson = Json(json) { encodeDefaults = true }

    /** Сохранить выбранные разделы. */
    fun encode(
        settings: KapsulaSettings,
        selected: List<BackupSection>,
        exportedAt: Long,
        appVersion: String,
    ): String {
        val sections = knownSections(selected)
        val document =
            BackupDocument(
                schemaVersion = SettingsSchema.CURRENT_VERSION,
                exportedAt = exportedAt,
                appVersion = appVersion,
                sections = sections,
                settings = settings.synchronizeAppearance().copy(schemaVersion = SettingsSchema.CURRENT_VERSION),
            )
        val encoded = exportJson.encodeToJsonElement(document).jsonObject
        val payload = encoded.getValue(KEY_SETTINGS).jsonObject.selectedFields(sections)
        return exportJson.encodeToString(JsonObject(encoded + (KEY_SETTINGS to payload)))
    }

    /** Прочитать документ. Плоский файл настроек представляется как документ со всеми разделами. */
    fun decode(text: String): BackupDocument = decode(parseObject(text))

    /**
     * Подготовить атомарное восстановление: секционный файл меняет только заявленные
     * разделы, а плоский файл целиком заменяет настройки без повторного онбординга.
     */
    fun prepareImport(text: String): (KapsulaSettings) -> KapsulaSettings {
        val root = parseObject(text)
        val document = decode(root)
        if (KEY_SETTINGS !in root) {
            val replacement = document.settings.copy(onboardingCompleted = true).synchronizeAppearance()
            return { replacement }
        }
        val selectedIds = document.sections.map(BackupSection::id).toSet()
        return { current -> BackupSections.merge(current, document.settings, selectedIds).withoutRetiredActions() }
    }

    private fun decode(root: JsonObject): BackupDocument {
        if (KEY_SETTINGS in root) return decodeWrapped(root)
        if (root.keys.none { it in LEGACY_KEYS }) broken("Файл не похож на настройки Kapsula")
        return BackupDocument(settings = readSettings(root))
    }

    private fun parseObject(text: String): JsonObject {
        if (text.isBlank()) broken("Файл пустой")
        val root =
            runCatching { json.parseToJsonElement(text).jsonObject }
                .getOrElse { broken("Файл повреждён: это не JSON-документ") }
        rejectNewerSchema(root)
        return root
    }

    private fun rejectNewerSchema(root: JsonObject) {
        val version =
            runCatching { root[KEY_SCHEMA_VERSION]?.jsonPrimitive?.intOrNull }.getOrNull() ?: return
        if (version > SettingsSchema.CURRENT_VERSION) throw BackupException.TooNew(version)
    }

    private fun decodeWrapped(root: JsonObject): BackupDocument {
        val payload = root[KEY_SETTINGS] as? JsonObject ?: broken("В файле нет объекта настроек")
        rejectNewerSchema(payload)
        // Старый частичный экспорт мог включать лишние поля. Читаем только заявленные разделы.
        val metadata = readJson<BackupDocument>(JsonObject(root - KEY_SETTINGS))
        val sections = knownSections(metadata.sections)
        if (sections.any { section -> BackupSections.fieldsById.getValue(section.id).none { it in payload } }) {
            broken("В файле нет данных одного из указанных разделов")
        }
        return metadata.copy(
            schemaVersion = SettingsSchema.CURRENT_VERSION,
            sections = sections,
            settings = readSettings(payload.selectedFields(sections)),
        )
    }

    private fun readSettings(payload: JsonObject): KapsulaSettings =
        readJson<KapsulaSettings>(payload).copy(schemaVersion = SettingsSchema.CURRENT_VERSION).withoutRetiredActions()

    private inline fun <reified T> readJson(element: JsonObject): T =
        try {
            json.decodeFromJsonElement<T>(element)
        } catch (_: SerializationException) {
            broken("Не удалось прочитать документ настроек")
        }

    private fun JsonObject.selectedFields(sections: List<BackupSection>): JsonObject {
        val fields = sections.flatMap { BackupSections.fieldsById.getValue(it.id) }.toSet() + KEY_SCHEMA_VERSION
        return JsonObject(filterKeys { it in fields })
    }

    companion object {
        private const val KEY_SCHEMA_VERSION = "schemaVersion"
        private const val KEY_SETTINGS = "settings"

        /** Признаки документа настроек в старом формате (без обёртки). */
        private val LEGACY_KEYS =
            BackupSections.fieldsById.values
                .flatten()
                .toSet()

        val DEFAULT_JSON: Json =
            Json {
                prettyPrint = true
                encodeDefaults = true
                ignoreUnknownKeys = true
            }
    }
}

private fun broken(reason: String): Nothing = throw BackupException.Broken(reason)

private fun knownSections(sections: List<BackupSection>): List<BackupSection> =
    sections
        .mapNotNull { BackupSections.byId(it.id) }
        .distinctBy(BackupSection::id)
        .ifEmpty { throw BackupException.NoSections }
