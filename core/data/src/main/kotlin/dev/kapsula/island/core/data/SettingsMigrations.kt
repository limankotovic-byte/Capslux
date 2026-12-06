package dev.kapsula.island.core.data

import dev.kapsula.island.core.model.KapsulaPalettes
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Шаг миграции схемы настроек: превращает JSON-документ версии N в версию N+1.
 */
fun interface MigrationStep {
    fun apply(element: JsonObject): JsonObject
}

/**
 * Реестр миграций DataStore-схемы (09 Этап 0: «DataStore-схемы + миграции»).
 * Шаги применяются последовательно от сохранённой версии к целевой.
 */
class SettingsMigrations(
    private val steps: Map<Int, MigrationStep> = DEFAULT_STEPS,
) {
    fun migrate(
        element: JsonObject,
        fromVersion: Int,
        targetVersion: Int,
    ): JsonObject {
        var current = element
        var version = fromVersion
        while (version < targetVersion) {
            val step = steps[version]
                ?: throw IllegalStateException(
                    "Нет шага миграции схемы настроек $version → ${version + 1} " +
                        "(target=$targetVersion)",
                )
            current = step.apply(current)
            version++
        }
        return current
    }

    companion object {
        /** Старые значения формы второй капсулы → новые (S3 уточнил состав форм по 02 §4.4). */
        private val COMPANION_SHAPE_ALIASES =
            mapOf(
                "CIRCLE" to "ROUNDED_SQUARE",
                "DIAMOND" to "SHARP_BEARD",
            )

        /** v1 → v2 (S3): тема оформления, форма второй капсулы, онбординг. */
        val V1_TO_V2 =
            MigrationStep { element ->
                val source = element.toMutableMap()

                // Тема: в v1 был только id (значение «system») — переносим в палитру по умолчанию.
                val oldId = element["theme"]?.jsonObject?.get("id")?.jsonPrimitive?.content
                val paletteId = if (oldId == null || oldId == "system") KapsulaPalettes.DEFAULT_ID else oldId
                source["theme"] =
                    buildJsonObject {
                        put("paletteId", JsonPrimitive(paletteId))
                        put("darkMode", JsonPrimitive("SYSTEM"))
                        put("dynamicColor", JsonPrimitive(false))
                    }

                // Форма второй капсулы: переименованные значения.
                element["companion"]?.jsonObject?.let { companion ->
                    val mapped = COMPANION_SHAPE_ALIASES[companion["shape"]?.jsonPrimitive?.content]
                    if (mapped != null) {
                        source["companion"] =
                            JsonObject(companion.toMutableMap().apply { put("shape", JsonPrimitive(mapped)) })
                    }
                }

                // Обновление существующей установки: онбординг разрешений не показываем заново.
                source["onboardingCompleted"] = JsonPrimitive(true)

                JsonObject(source)
            }

        private val DEFAULT_STEPS: Map<Int, MigrationStep> = mapOf(1 to V1_TO_V2)
    }
}
