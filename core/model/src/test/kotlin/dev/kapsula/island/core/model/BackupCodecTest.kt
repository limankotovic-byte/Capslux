package dev.kapsula.island.core.model

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Бэкап настроек: разделы, версии схемы, совместимость (05 §4.1 P-7; F-17). */
class BackupCodecTest {
    private val codec = BackupCodec()

    @Test
    fun calibrationPresetSurvivesResetAndBackup() {
        val calibrated =
            IslandSettings(
                cameraPlacement = CameraPlacement.CENTER,
                horizontalOffsetPx = -4,
                verticalOffsetPx = 12,
                widthDp = 34,
                heightDp = 30,
                hideOnKeyboard = true,
                hiddenPackages = listOf("example.app"),
            )
        val preset = IslandCalibrationPreset.capture(calibrated)
        val saved = calibrated.copy(calibrationPreset = preset)
        val reset = IslandCalibrationPreset().applyTo(saved)
        assertEquals(0, reset.verticalOffsetPx)
        assertEquals(CameraPlacement.AUTO, reset.cameraPlacement)
        assertEquals(preset, reset.calibrationPreset)
        assertTrue(reset.hideOnKeyboard)
        assertEquals(calibrated.hiddenPackages, reset.hiddenPackages)
        val plainBackup =
            Json.encodeToString(
                KapsulaSettings.serializer(),
                KapsulaSettings(island = reset),
            )
        val imported = codec.prepareImport(plainBackup)(KapsulaSettings()).island
        assertEquals(preset, imported.calibrationPreset)
        assertEquals(saved, preset.applyTo(imported))
        val sectionBackup = codec.encode(KapsulaSettings(island = reset), listOf(BackupSections.ISLAND), 0L, "test")
        assertEquals(preset, codec.prepareImport(sectionBackup)(KapsulaSettings()).island.calibrationPreset)
    }

    @Test
    fun `экспорт и импорт всех разделов восстанавливают настройки один к одному`() {
        val original = sample()

        val text = codec.encode(original, BackupSections.ALL, exportedAt = 1_700_000_000_000L, appVersion = "0.1.0")
        val document = codec.decode(text)
        val restored =
            BackupSections.merge(
                KapsulaSettings(),
                document.settings,
                document.sections.map { it.id }.toSet(),
            )

        assertEquals(
            original.synchronizeAppearance().copy(schemaVersion = SettingsSchema.CURRENT_VERSION),
            restored.copy(schemaVersion = SettingsSchema.CURRENT_VERSION),
        )
        assertEquals(5, document.sections.size)
        assertEquals("0.1.0", document.appVersion)
        assertEquals(1_700_000_000_000L, document.exportedAt)
    }

    @Test
    fun `частичный импорт меняет только выбранные разделы`() {
        val current = KapsulaSettings().synchronizeAppearance()
        val imported = sample()

        val merged =
            BackupSections.merge(
                current = current,
                imported = imported,
                selectedIds = setOf(BackupSections.ALERTS.id),
            )

        assertEquals(imported.alerts, merged.alerts)
        assertEquals(current.island, merged.island)
        assertEquals(current.ongoing, merged.ongoing)
        assertEquals(current.vpnCard, merged.vpnCard)
        assertEquals(current.style, merged.style)
        assertEquals(current.font, merged.font)
        assertEquals(current.animation, merged.animation)
        assertEquals(current.companion, merged.companion)
        assertEquals(current.gestures, merged.gestures)
        assertEquals(current.behavior, merged.behavior)
        assertEquals(current.rules, merged.rules)
        assertEquals(current.widget, merged.widget)
        assertEquals(current.theme, merged.theme)
        assertEquals(current.onboardingCompleted, merged.onboardingCompleted)
    }

    @Test
    fun `экспорт одного раздела не записывает поля остальных`() {
        val original = sample()
        val fields =
            mapOf(
                BackupSections.ALERTS to setOf("alerts"),
                BackupSections.ISLAND to
                    setOf("island", "halo", "ongoing", "vpnCard", "style", "font", "animation", "companion"),
                BackupSections.BEHAVIOR to setOf("gestures", "rules", "widget", "behavior"),
                BackupSections.APPEARANCE to setOf("theme"),
                BackupSections.APP to setOf("onboardingCompleted"),
            )
        val allKeys =
            BackupCodec.DEFAULT_JSON
                .encodeToJsonElement(original)
                .jsonObject.keys
        assertEquals(fields.values.flatten().toSet() + "schemaVersion", allKeys)

        fields.forEach { (section, keys) ->
            val text = codec.encode(original, listOf(section), 0L, "0.1.0")
            val root = Json.parseToJsonElement(text).jsonObject
            val payload = root.getValue("settings").jsonObject
            val document = codec.decode(text)

            assertEquals(keys + "schemaVersion", payload.keys, "раздел ${section.id}")
            assertEquals(listOf(section), document.sections)
            // A partial document contains raw fields; importing applies the authoritative theme mirror.
            val expected = BackupSections.merge(KapsulaSettings(), original, setOf(section.id))
            assertEquals(expected, codec.prepareImport(text)(KapsulaSettings()))
        }
    }

    @Test
    fun `экспорт без известных разделов не сохраняет все настройки`() {
        assertThrows(BackupException.NoSections::class.java) { codec.encode(sample(), emptyList(), 0L, "0.1.0") }
        assertThrows(BackupException.NoSections::class.java) {
            codec.encode(sample(), listOf(BackupSection("unknown", "")), 0L, "0.1.0")
        }
    }

    @Test
    fun `старый частичный файл с лишними настройками по-прежнему читается`() {
        val original = sample()
        val oldDocument = BackupDocument(sections = listOf(BackupSections.ALERTS), settings = original)
        val text = BackupCodec.DEFAULT_JSON.encodeToString(oldDocument)

        val decoded = codec.decode(text)

        assertEquals(listOf(BackupSections.ALERTS), decoded.sections)
        assertEquals(original.alerts, decoded.settings.alerts)
        assertEquals(KapsulaSettings().island, decoded.settings.island)
    }

    @Test
    fun `старый бэкап формы без темы использует классику и сохраняет ручные настройки`() {
        val backup =
            """
            {
                "schemaVersion": 2,
                "sections": [{"id": "island", "title": "Island"}],
                "settings": {"style": {"collapsed": {"cornerRadius": 73}}}
            }
            """.trimIndent()

        val style = codec.decode(backup).settings.style

        assertEquals(IslandAppearance.CLASSIC, style.appearance)
        assertEquals(73, style.collapsed.cornerRadius)
    }

    @Test
    fun `файл без данных заявленного раздела не сбрасывает настройки`() {
        val text = codec.encode(sample(), listOf(BackupSections.ALERTS), 0L, "0.1.0")
        val root = Json.parseToJsonElement(text).jsonObject
        val broken = JsonObject(root + ("settings" to JsonObject(mapOf("theme" to JsonPrimitive("system")))))

        assertThrows(BackupException.Broken::class.java) { codec.decode(broken.toString()) }
    }

    @Test
    fun `документ более новой версии отклоняется`() {
        val text = codec.encode(sample(), BackupSections.ALL, 0L, "9.9.9")
        val newer = text.replaceFirst("\"schemaVersion\": ${SettingsSchema.CURRENT_VERSION}", "\"schemaVersion\": 999")

        val error = assertThrows(BackupException.TooNew::class.java) { codec.decode(newer) }
        assertEquals(999, error.version)
    }

    @Test
    fun `битый файл даёт понятную ошибку`() {
        assertThrows(BackupException.Broken::class.java) { codec.decode("{не json") }
        assertThrows(BackupException.Broken::class.java) { codec.decode("") }
        assertThrows(BackupException.Broken::class.java) { codec.decode("""{"hello": 1}""") }
    }

    @Test
    fun `старый формат без обёртки читается как все разделы`() {
        val legacyJson = Json { encodeDefaults = true }
        val text = legacyJson.encodeToString(KapsulaSettings.serializer(), sample())

        val document = codec.decode(text)

        assertEquals(BackupSections.ALL.map { it.id }, document.sections.map { it.id })
        assertEquals(sample().alerts, document.settings.alerts)
    }

    @Test
    fun `неизвестные разделы игнорируются, а пустой список отклоняется`() {
        val text = codec.encode(sample(), BackupSections.ALL, 0L, "0.1.0")
        val withUnknown =
            text.replaceFirst(
                "\"sections\": [",
                "\"sections\": [ { \"id\": \"unknown\", \"title\": \"Чужой раздел\" },",
            )
        val document = codec.decode(withUnknown)
        assertFalse(document.sections.any { it.id == "unknown" })
        assertEquals(5, document.sections.size)

        val noSections =
            JsonObject(
                Json.parseToJsonElement(text).jsonObject +
                    ("sections" to JsonArray(emptyList())),
            ).toString()
        assertThrows(BackupException.NoSections::class.java) { codec.decode(noSections) }
    }

    @Test
    fun `настройки не теряются при сериализации`() {
        val original = sample()
        val text = codec.encode(original, BackupSections.ALL, 0L, "0.1.0")

        val restored = codec.decode(text).settings

        assertNotEquals(0, restored.alerts.size)
        assertEquals(original.synchronizeAppearance().theme, restored.theme)
        assertEquals(original.animation, restored.animation)
        assertEquals(original.rules, restored.rules)
        assertEquals(original.behavior, restored.behavior)
        assertEquals(original.widget, restored.widget)
    }

    @Test
    fun gestureDefaultsAndCustomBehaviorSurviveBackup() {
        val defaults = KapsulaSettings()
        val doubleTap = GestureType.DOUBLE_TAP
        val tripleTap = GestureType.TRIPLE_TAP
        assertEquals("torch", defaults.gestures.configuredGestureAction(doubleTap)?.id)
        assertEquals("quick_dock", defaults.gestures.configuredGestureAction(tripleTap)?.id)
        val original =
            defaults.copy(
                gestures =
                    listOf(
                        GestureBinding(doubleTap, ActionSpec("none")),
                        GestureBinding(tripleTap, ActionSpec("open_app", mapOf("package" to "example.app"))),
                        GestureBinding(GestureType.SWIPE_LEFT, ActionSpec("screenshot")),
                    ),
                behavior =
                    BehaviorConfig(cameraTouch = false, musicSwipes = false)
                        .withSlot(1, ActionSpec("open_app", mapOf("package" to "example.dock")))
                        .withSlot(4, ActionSpec("torch")),
            )
        val backup = codec.encode(original, listOf(BackupSections.BEHAVIOR), 0L, "test")
        val restored = codec.prepareImport(backup)(defaults)
        assertEquals(original.gestures, restored.gestures)
        assertEquals(original.behavior, restored.behavior)
        assertEquals("none", restored.gestures.configuredGestureAction(doubleTap)?.id)
        assertEquals(
            "example.app",
            restored.gestures
                .configuredGestureAction(tripleTap)
                ?.params
                ?.get("package"),
        )
        val defaultBackup = codec.encode(defaults, listOf(BackupSections.BEHAVIOR), 0L, "test")
        val reset = codec.prepareImport(defaultBackup)(original)
        assertEquals("torch", reset.gestures.configuredGestureAction(doubleTap)?.id)
        assertEquals("quick_dock", reset.gestures.configuredGestureAction(tripleTap)?.id)
        assertEquals(defaults.behavior, reset.behavior)
    }

    @Test
    fun legacyRemovedSettingsAreIgnored() {
        val legacy =
            """
            {
                "schemaVersion": 2,
                "island": {
                    "widthDp": 42,
                    "headphonesShortcutEnabled": true,
                    "budsShortcutGapDp": 12
                },
                "animation": {"accessoryMotion": false, "speedPercent": 70}
            }
            """.trimIndent()

        val imported = codec.prepareImport(legacy)(KapsulaSettings())
        assertEquals(42, imported.island.widthDp)
        assertEquals(70, imported.animation.speedPercent)
        val exported = codec.encode(imported, BackupSections.ALL, 0L, "test")
        assertFalse(exported.contains("headphonesShortcutEnabled"))
        assertFalse(exported.contains("budsShortcutGapDp"))
        assertFalse(exported.contains("accessoryMotion"))
    }

    private fun sample(): KapsulaSettings {
        val defaults = KapsulaSettings()
        return defaults
            .copy(
                alerts = defaults.alerts + AlertConfig(kind = AlertCatalog.CHARGING_STARTED.kind, enabled = false),
                island = defaults.island.copy(widthDp = 120, hideOnLauncher = true),
                style =
                    defaults.style.copy(
                        collapsed = defaults.style.collapsed.copy(cornerRadius = 80),
                        appearance = IslandAppearance.NEON,
                    ),
                font = defaults.font.copy(sizeSp = 18),
                animation = defaults.animation.copy(speedPercent = 70),
                companion = defaults.companion.copy(enabled = true, progressRing = true),
                ongoing = defaults.ongoing.copy(other = true, accentColorArgb = 0xFF74C8FF),
                gestures = defaults.gestures + GestureBinding(GestureType.DOUBLE_TAP, ActionSpec("torch")),
                rules = defaults.rules + Rule(id = "r1", title = "Дом", action = ActionSpec("nav_home")),
                widget = WidgetSettings(appWidgetId = 7),
                behavior = BehaviorConfig().withSlot(0, ActionSpec("torch")),
                theme = defaults.theme.copy(paletteId = KapsulaPalettes.CUSTOM_ID, customAccentArgb = 0xFF3366FF),
                onboardingCompleted = true,
            ).synchronizeAppearance()
    }
}
