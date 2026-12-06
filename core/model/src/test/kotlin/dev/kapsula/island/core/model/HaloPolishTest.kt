package dev.kapsula.island.core.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class HaloPolishTest {
    @Test
    fun `legacy spectrum cannot appear in any general event effect`() {
        val old = HaloEffect(fusionEffect = HaloFusionEffect.SPECTRUM)
        val config = HaloConfig(effect = old, eventEffects = HaloEventSlot.entries.associateWith { old })
        HaloEventSlot.entries.forEach { assertEquals(HaloFusionEffect.PRECISION, config.effectFor(it).fusionEffect) }
        assertEquals(HaloFusionEffect.SPECTRUM, config.effect.fusionEffect)
    }

    @Test
    fun `removed event overrides inherit the common effect and old settings migrate`() {
        val legacy = HaloEffect(kind = HaloEffectKind.CIRCLE_TRACE, colorMotion = HaloColorMotion.STATIC)
        val config =
            HaloConfig(
                effect = legacy,
                eventEffects = HaloEventSlot.entries.associateWith { legacy },
                paletteMode = HaloPaletteMode.SOLID,
                useCurrentTheme = false,
                unknownProgress = HaloUnknownProgress.HIDDEN,
                orbitHandoff = false,
                coordinatedTransition = HaloCoordinatedTransition.LEGACY,
                flow = HaloFlowConfig(music = HaloMusicMode.TRACK_PROGRESS),
            ).polished()
        assertEquals(HaloEffectKind.WAVE_GRADIENT, config.effect.kind)
        assertEquals(HaloColorMotion.CHROMATIC_FLOW, config.effect.colorMotion)
        assertEquals(HaloPaletteMode.THEME, config.paletteMode)
        assertTrue(config.useCurrentTheme)
        assertEquals(HaloUnknownProgress.WAVE, config.unknownProgress)
        assertEquals(HaloCoordinatedTransition.ORBIT, config.resolvedTransition)
        assertEquals(HaloMusicMode.WAVE_ON_PROGRESS, config.flow.music)
        assertEquals(setOf(HaloEventSlot.CHARGING), config.eventEffects.keys)
        assertEquals(config.effect, config.effectFor(HaloEventSlot.MUSIC))
        assertEquals(config.effect, config.effectFor(HaloEventSlot.NOTIFICATION))
        assertEquals(config, config.polished())
    }

    @Test
    fun `notch profiles are bounded monotonic and distinct`() {
        val profiles =
            MotionStyle.selectable.map { style ->
                val samples = (0..100).map { WaterdropMotion.frame(style, it / 100f) }
                assertEquals(WaterdropMotion.Frame(0f, 0f), samples.first())
                assertEquals(1f, samples.last().along, 0.0001f)
                assertEquals(1f, samples.last().inward, 0.0001f)
                samples.zipWithNext().forEach { (a, b) ->
                    assertTrue(a.along in 0f..1f && a.inward in 0f..1f)
                    assertTrue(a.along <= b.along && a.inward <= b.inward)
                }
                samples
            }
        assertEquals(profiles.size, profiles.toSet().size)
        assertEquals(1f, WaterdropMotion.classicVisibility(0f, 0f))
        assertEquals(0f, WaterdropMotion.classicVisibility(1f, 0f))
        assertTrue(WaterdropMotion.classicVisibility(0.5f, 0f) > HaloOrbitHandoff.visibleFraction(0.5f, 0f))
    }
}
