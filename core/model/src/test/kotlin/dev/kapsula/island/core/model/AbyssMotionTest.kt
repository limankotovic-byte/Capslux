package dev.kapsula.island.core.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AbyssMotionTest {
    @Test
    fun `abyss is a separate thematic preset sharing bio geometry`() {
        val preset = ThemePreset.ABYSSAL_BLOOM
        val abyss = DualToneTheme.ABYSSAL_BLOOM
        val bio = DualToneTheme.BIOLUMINESCENCE
        assertEquals(ThemeCollection.THEMATIC, ThemeCollection.forPreset(preset))
        assertEquals(bio.studio?.cardRadiusDp, abyss.studio?.cardRadiusDp)
        assertEquals(bio.studio?.pillRoundness, abyss.studio?.pillRoundness)
        assertEquals(StudioMaterial.ABYSS, abyss.studio)
        assertTrue(StudioMaterial.ABYSS.livingScene)
        assertEquals(preset, SettingsSchema.DEFAULTS.withThemePreset(preset).resolvedPreset())
        assertEquals(ThemePreset.BIOLUMINESCENCE, SettingsSchema.DEFAULTS.resolvedPreset())
    }

    @Test
    fun `tentacle roots stay attached and motion loops smoothly`() {
        for (i in 0..8) {
            for (j in 0..20) {
                val u = j / 20f
                assertEquals(0f, AbyssMotion.tentacleOffset(u, 0f, i))
                assertEquals(
                    AbyssMotion.tentacleOffset(0f, u, i),
                    AbyssMotion.tentacleOffset(1f, u, i),
                    .00001f,
                )
                assertTrue(AbyssMotion.sparkle(u) in .24f..1f)
            }
        }
        assertTrue(AbyssMotion.surfacePlanktonCount(SceneMotion.FULL, true, 1600f) <= 7)
        assertTrue(AbyssMotion.surfacePlanktonCount(SceneMotion.FULL, false, 1e8f) <= 34)
    }

    @Test
    fun `batched tentacle samples match scalar geometry exactly`() {
        val samples = 7
        val offsets = FloatArray(9 * samples)
        for (frame in 0..1000) {
            val phase = frame / 1000f
            AbyssMotion.fillTentacleOffsets(phase, samples, offsets)
            for (i in 0..8) {
                for (j in 0 until samples) {
                    assertEquals(
                        AbyssMotion.tentacleOffset(phase, j / 6f, i).toRawBits(),
                        offsets[i * samples + j].toRawBits(),
                    )
                }
            }
        }
    }

    @Test
    fun `scene budgets and phases remain bounded`() {
        assertEquals(2, AbyssMotion.jellyCount(SceneMotion.STATIC))
        assertEquals(2, AbyssMotion.jellyCount(SceneMotion.ECO))
        assertEquals(3, AbyssMotion.jellyCount(SceneMotion.FULL))
        assertTrue(AbyssMotion.planktonCount(SceneMotion.ECO) < AbyssMotion.planktonCount(SceneMotion.FULL))
        for (time in listOf(-1L, 0L, 32000L, Long.MAX_VALUE)) {
            val phase = AbyssMotion.phase(time, 3, 32000L)
            assertTrue(phase >= 0f && phase < 1f)
            assertTrue(AbyssMotion.pulse(phase) in 0f..1f)
        }
    }
}
