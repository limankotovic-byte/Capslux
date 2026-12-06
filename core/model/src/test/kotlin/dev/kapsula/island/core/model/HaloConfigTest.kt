package dev.kapsula.island.core.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class HaloProgressTest {
    /** ТЗ §11: `progress 0/25/50/68/75/100` → `0°/90°/180°/244.8°/270°/360°`. */
    @Test
    fun `percent maps to the documented sweep`() {
        val expected =
            listOf(
                0f to 0f,
                0.25f to 90f,
                0.5f to 180f,
                0.68f to 244.8f,
                0.75f to 270f,
                1f to 360f,
            )
        for ((progress, degrees) in expected) {
            assertEquals(degrees, HaloProgress.sweepDegrees(progress), 0.001f, "progress=$progress")
        }
    }

    @Test
    fun `invalid progress is treated as no arc`() {
        assertEquals(0f, HaloProgress.sweepDegrees(null))
        assertEquals(0f, HaloProgress.sweepDegrees(Float.NaN))
        assertEquals(0f, HaloProgress.sweepDegrees(Float.POSITIVE_INFINITY))
        assertEquals(0f, HaloProgress.sweepDegrees(Float.NEGATIVE_INFINITY))
    }

    @Test
    fun `progress outside the range is clamped`() {
        assertEquals(0f, HaloProgress.sweepDegrees(-0.5f))
        assertEquals(360f, HaloProgress.sweepDegrees(1.5f))
    }

    /** ТЗ §7: `max <= 0`, NaN и inf — это indeterminate, а не 0 %. */
    @Test
    fun `normalize rejects unreliable input instead of faking a percent`() {
        assertNull(HaloProgress.normalize(1f, 0f))
        assertNull(HaloProgress.normalize(1f, -5f))
        assertNull(HaloProgress.normalize(Float.NaN, 100f))
        assertNull(HaloProgress.normalize(50f, Float.NaN))
        assertNull(HaloProgress.normalize(50f, Float.POSITIVE_INFINITY))
        assertEquals(0.5f, HaloProgress.normalize(50f, 100f))
    }

    @Test
    fun `normalize clamps values above the maximum`() {
        assertEquals(1f, HaloProgress.normalize(150f, 100f))
        assertEquals(0f, HaloProgress.normalize(-10f, 100f))
    }

    @Test
    fun `start angle is twelve o'clock`() {
        assertEquals(-90f, HaloProgress.START_ANGLE_DEGREES)
    }
}

class HaloEffectPeriodTest {
    @Test
    fun `скорость настраивает один период для предпросмотра и кольца`() {
        val effect = HaloEffect(durationMs = 1_400)
        assertEquals(1_400, effect.periodMillis)
        assertEquals(700, effect.copy(speedPercent = 200).periodMillis)
        assertEquals(2_800, effect.copy(speedPercent = 50).periodMillis)
        assertEquals(800, effect.copy(durationMs = 0, speedPercent = 0).periodMillis)
        assertEquals(200, effect.copy(durationMs = 0, speedPercent = 200).periodMillis)
    }
}

class HaloConfigTest {
    @Test
    fun `default palette and effect match the specification`() {
        val effect = HaloConfig().effect
        assertEquals(HaloEffectKind.WAVE_GRADIENT, effect.kind)
        assertEquals(0xFF00D9FF, effect.primaryColorArgb)
        assertEquals(0xFF9454FF, effect.secondaryColorArgb)
        assertEquals(0xFF327DFF, HaloEffect.DEFAULT_MID_COLOR)
    }

    @Test
    fun `pill duration is clamped to two eight seconds`() {
        assertEquals(HaloConfig.PILL_DURATION_MIN_MS, HaloConfig(pillDurationMs = 500).pillDurationClampedMs)
        assertEquals(HaloConfig.PILL_DURATION_MAX_MS, HaloConfig(pillDurationMs = 60_000).pillDurationClampedMs)
        assertEquals(4_000, HaloConfig().pillDurationClampedMs)
    }

    /** ТЗ §4: настройка конкретного события приложения важнее общего пресета. */
    @Test
    fun `event effect overrides the general preset`() {
        val override = HaloEffect(kind = HaloEffectKind.HEARTBEAT)
        val config = HaloConfig(eventEffects = mapOf(HaloEventSlot.CHARGING to override))
        assertEquals(HaloEffectKind.HEARTBEAT, config.effectFor(HaloEventSlot.CHARGING).kind)
        assertEquals(HaloEffectKind.WAVE_GRADIENT, config.effectFor(HaloEventSlot.DOWNLOAD).kind)
    }

    @Test
    fun `halo is enabled by default and fullscreen is opt in`() {
        val config = HaloConfig()
        assertEquals(true, config.enabled)
        assertEquals(HaloPaletteMode.THEME, config.paletteMode)
        assertEquals(true, config.useCurrentTheme)
        assertEquals(false, config.inFullscreen)
        assertEquals(HaloUnknownProgress.WAVE, config.unknownProgress)
        assertEquals(HaloFocusPolicy.LAST_ACTIVE, config.focusPolicy)
        assertNotNull(config.effect)
    }

    /** ТЗ §9: правило приложения важнее общего пресета — цвета и «показывать загрузки». */
    @Test
    fun `app rule overrides colors and download visibility`() {
        val rule =
            HaloAppSettings(
                packageName = "org.mozilla.firefox",
                showDownloads = false,
                priority = 4,
                primaryColor = 0xFF112233,
            )
        val config = HaloConfig(apps = mapOf(rule.packageName to rule))
        assertEquals(0xFF112233, config.effectFor(rule.packageName, HaloEventSlot.DOWNLOAD).primaryColorArgb)
        assertEquals(0xFF9454FF, config.effectFor(rule.packageName, HaloEventSlot.DOWNLOAD).secondaryColorArgb)
        assertEquals(4, config.priorityOf(rule.packageName))
        assertEquals(false, config.allows(rule.packageName, HaloEventKind.DOWNLOAD))
        assertEquals(true, config.allows(rule.packageName, HaloEventKind.CALL))
        assertEquals(true, config.priorityOf("com.other.app") == 0)
    }

    /** Выключенное приложение гасит кольцо целиком, а не только загрузки. */
    @Test
    fun `disabled app never lights the ring`() {
        val rule = HaloAppSettings(packageName = "com.example", enabled = false)
        val config = HaloConfig(apps = mapOf(rule.packageName to rule))
        assertEquals(false, config.allows(rule.packageName, HaloEventKind.MESSAGE))
        assertEquals(false, config.allows(rule.packageName, HaloEventKind.TRANSFER))
        assertEquals(true, config.allows(null, HaloEventKind.DOWNLOAD))
        assertEquals(true, config.allows("com.unknown", HaloEventKind.DOWNLOAD))
    }
}
