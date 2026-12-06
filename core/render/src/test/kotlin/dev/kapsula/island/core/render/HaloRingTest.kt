package dev.kapsula.island.core.render

import dev.kapsula.island.core.model.DualToneTheme
import dev.kapsula.island.core.model.HaloConfig
import dev.kapsula.island.core.model.HaloEffect
import dev.kapsula.island.core.model.HaloEffectKind
import dev.kapsula.island.core.model.HaloPaletteMode
import dev.kapsula.island.core.model.IslandGeometry
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class HaloRingTest {
    private fun geometry(
        cameraDiameterPx: Int = 88,
        capsuleHeight: Int = 56,
        density: Float = 2f,
        centerX: Int = 60,
        centerY: Int = 60,
    ) = IslandGeometry(
        capsuleLeft = centerX - 40,
        capsuleTop = centerY - 28,
        capsuleWidth = 80,
        capsuleHeight = capsuleHeight,
        expandDirection = dev.kapsula.island.core.model.ExpandDirection.RIGHT,
        iconInsetPx = 0,
        screenWidthPx = 1080,
        screenHeightPx = 2412,
        densityPxPerDp = density,
        hasCameraAnchor = true,
        cameraCenterX = centerX,
        cameraCenterY = centerY,
        cameraDiameterPx = cameraDiameterPx,
    )

    @Test
    fun `auto radius keeps the ring outside the camera hole`() {
        val geometry = geometry()
        val config = HaloConfig(gapDp = 4f, fitCameraContour = false)
        val thickness = 5f
        val radius = HaloRing.radiusPx(geometry, config, thickness)
        // 88/2 + 4*2 + 5/2 = 44 + 8 + 2.5
        assertEquals(54.5f, radius, 0.001f)
        assertTrue(radius - thickness / 2f >= geometry.cameraDiameterPx / 2f + config.gapDp * geometry.densityPxPerDp)
    }

    @Test
    fun `explicit radius from settings wins`() {
        val radius = HaloRing.radiusPx(
            geometry(), HaloConfig(radiusDp = 30f, fitCameraContour = false), thicknessPx = 5f,
        )
        assertEquals(60f, radius, 0.001f)
    }

    @Test
    fun `explicit radius never moves the ring into the lens`() {
        assertEquals(
            46.5f,
            HaloRing.radiusPx(geometry(), HaloConfig(radiusDp = 1f, fitCameraContour = false), thicknessPx = 5f),
            0.001f,
        )
    }

    @Test
    fun `unknown camera size falls back to the capsule height`() {
        val geometry = geometry(cameraDiameterPx = 0, capsuleHeight = 56)
        val radius = HaloRing.radiusPx(geometry, HaloConfig(gapDp = 0f, fitCameraContour = false), thicknessPx = 4f)
        // 56/2 + 0 + 4/2
        assertEquals(30f, radius, 0.001f)
    }

    @Test
    fun `default hugs calibrated capsule instead of reported cutout`() {
        val g = geometry().copy(capsuleLeft = 21, capsuleTop = 13, capsuleWidth = 56, capsuleHeight = 56)
        val config = HaloConfig(gapDp = 4f)
        for (stroke in listOf(1f, 4f, 12f)) {
            assertEquals(28f, HaloRing.radiusPx(g, config, stroke) - stroke / 2f, 0.001f)
        }
        assertEquals(49f, HaloRing.centerX(g, true))
        assertEquals(41f, HaloRing.centerY(g, true))
        assertEquals(0f, HaloConfig().gapDp)
    }

    @Test
    fun `calibrated ring follows rotated odd pixel camera footprint`() {
        val g = geometry().copy(capsuleLeft = 700, capsuleTop = 101, capsuleWidth = 53, capsuleHeight = 53,
            screenWidthPx = 2412, screenHeightPx = 1080)
        val v = HaloVisual.of(g, HaloConfig(), 0.4f, 0f)
        assertEquals(726.5f, v.centerX)
        assertEquals(127.5f, v.centerY)
        assertEquals(26.5f, v.radiusPx - v.thicknessPx / 2f, 0.001f)
    }

    @Test
    fun `ring is clamped so it always fits the screen`() {
        // Центр вплотную к краю: до края 20 px.
        val fitted = HaloRing.fitToScreen(20f, 20f, radius = 300f, screenWidthPx = 1080, screenHeightPx = 2412)
        assertEquals(20f, fitted, 0.001f)
        assertEquals(0f, HaloRing.fitToScreen(0f, 0f, 300f, 1080, 2412))
    }
}

class HaloVisualTest {
    @Test
    fun `shell rail always uses theme colors and keeps event ring untouched`() {
        val event = HaloVisual.of(geometry(), HaloConfig(paletteMode = HaloPaletteMode.WAVE_GRADIENT),
            .56f, .2f)
        for (theme in DualToneTheme.entries) {
            val style = IslandRenderStyle(runtimeColors = theme, appearance = theme.appearance)
            val shell = event.withShellPalette(style)
            val colors = style.shellRimColors()
            assertEquals(colors.first(), shell.primaryColor)
            assertEquals(colors.last(), shell.secondaryColor)
            assertEquals(colors.getOrNull(1)?.takeIf { colors.size >= 3 }, shell.middleColor)
            assertEquals(event.progress, shell.progress)
            assertEquals(event.radiusPx, shell.radiusPx)
            assertEquals(0xFF00D9FF.toInt(), event.primaryColor)
        }
    }

    private fun geometry(density: Float = 2f) =
        IslandGeometry(
            capsuleLeft = 20,
            capsuleTop = 10,
            capsuleWidth = 80,
            capsuleHeight = 56,
            expandDirection = dev.kapsula.island.core.model.ExpandDirection.RIGHT,
            iconInsetPx = 0,
            screenWidthPx = 1080,
            screenHeightPx = 2412,
            densityPxPerDp = density,
            hasCameraAnchor = true,
            cameraCenterX = 60,
            cameraCenterY = 38,
            cameraDiameterPx = 88,
        )

    @Test
    fun `studio decoration follows theme without changing measured progress`() {
        val theme = DualToneTheme.MIDNIGHT_BLOOM
        val style = HaloRingStyle(themeSpectrum = theme.rimColors.map { it.toInt() }, studio = theme.studio)
        val config = HaloConfig(paletteMode = HaloPaletteMode.THEME)
        val centered = geometry().copy(capsuleLeft = 500, capsuleTop = 72, cameraCenterX = 540, cameraCenterY = 100)
        val visual = HaloVisual.of(centered, config, progress = .42f, phase = .2f, style = style)
        assertEquals(theme.studio, visual.studio)
        assertTrue(visual.studioDecorationPx > 0f)
        assertEquals(151.2f, visual.sweepDegrees, .001f)
        val manual = HaloVisual.of(centered, config.copy(paletteMode = HaloPaletteMode.SOLID),
            progress = .42f, phase = .2f, style = style)
        assertNull(manual.studio)
        assertEquals(visual.sweepDegrees, manual.sweepDegrees, .001f)
    }

    @Test
    fun `sweep follows the measured progress and not the wave phase`() {
        val config = HaloConfig()
        val early = HaloVisual.of(geometry(), config, progress = 0.68f, phase = 0f)
        val late = HaloVisual.of(geometry(), config, progress = 0.68f, phase = 0.9f)
        assertEquals(244.8f, early.sweepDegrees, 0.001f)
        assertEquals(244.8f, late.sweepDegrees, 0.001f)
        assertTrue(late.wavePhase != early.wavePhase)
    }

    @Test
    fun `null progress becomes an indeterminate comet`() {
        val visual = HaloVisual.of(geometry(), HaloConfig(), progress = null, phase = 0.25f)
        assertTrue(visual.indeterminate)
        assertEquals(0f, visual.sweepDegrees, 0.001f)
    }

    @Test
    fun `indeterminate can be switched off by settings`() {
        val visual =
            HaloVisual.of(
                geometry(),
                HaloConfig(),
                progress = null,
                phase = 0f,
                style = HaloRingStyle.Default.copy(showIndeterminate = false),
            )
        assertEquals(false, visual.indeterminate)
    }

    /** ТЗ §4: фаза нужна любому подвижному декору — волне, дыханию, бегущим бликам. */
    @Test
    fun `phase is available to every animated effect and hidden with reduce motion`() {
        val wave = HaloVisual.of(geometry(), HaloConfig(), progress = 0.5f, phase = 0.3f)
        assertTrue(wave.wavePhase != null)
        val heartbeat =
            HaloVisual.of(
                geometry(),
                HaloConfig(),
                progress = 0.5f,
                phase = 0.3f,
                effect = HaloEffect(kind = HaloEffectKind.HEARTBEAT),
            )
        assertTrue(heartbeat.wavePhase != null)
        assertEquals(HaloEffectKind.HEARTBEAT, heartbeat.effectKind)
        val still =
            HaloVisual.of(
                geometry(),
                HaloConfig(),
                progress = 0.5f,
                phase = 0.3f,
                effect = HaloEffect(kind = HaloEffectKind.HEARTBEAT),
                style = HaloRingStyle.Default.copy(animateWave = false),
            )
        assertNull(still.wavePhase)
    }

    @Test
    fun `colors come from the effect and can be overridden by the theme`() {
        val fromEffect = HaloVisual.of(
            geometry(), HaloConfig(paletteMode = HaloPaletteMode.WAVE_GRADIENT), progress = 0.2f, phase = 0f,
        )
        assertEquals(0xFF00D9FF.toInt(), fromEffect.primaryColor)
        assertEquals(0xFF9454FF.toInt(), fromEffect.secondaryColor)
        val themed =
            HaloVisual.of(
                geometry(),
                HaloConfig(),
                progress = 0.2f,
                phase = 0f,
                style = HaloRingStyle.Default.copy(primaryColor = 0xFF112233.toInt()),
            )
        assertEquals(0xFF112233.toInt(), themed.primaryColor)
    }

    @Test
    fun `palette modes select different colors and wave keeps its blue middle stop`() {
        val effect = HaloEffect(primaryColorArgb = 0xFF112233, secondaryColorArgb = 0xFF443322)
        fun visual(mode: HaloPaletteMode) = HaloVisual.of(
            geometry(), HaloConfig(effect = effect, paletteMode = mode), 0.5f, 0f,
            style = HaloRingStyle(themeAccent = 0xFFABCD00.toInt()),
        )
        val wave = visual(HaloPaletteMode.WAVE_GRADIENT)
        assertEquals(HaloEffect.DEFAULT_MID_COLOR.toInt(), wave.middleColor)
        val coralWave = HaloVisual.of(
            geometry(), HaloConfig(paletteMode = HaloPaletteMode.WAVE_GRADIENT), 0.5f, 0f,
            style = HaloRingStyle(coralTide = true),
        )
        assertEquals(wave.primaryColor, coralWave.primaryColor)
        assertEquals(wave.secondaryColor, coralWave.secondaryColor)
        assertEquals(wave.middleColor, coralWave.middleColor)
        val solid = visual(HaloPaletteMode.SOLID)
        assertEquals(effect.primaryColorArgb.toInt(), solid.primaryColor)
        assertEquals(solid.primaryColor, solid.secondaryColor)
        val custom = visual(HaloPaletteMode.CUSTOM_GRADIENT)
        assertEquals(effect.secondaryColorArgb.toInt(), custom.secondaryColor)
        val theme = visual(HaloPaletteMode.THEME)
        assertEquals(0xFFABCD00.toInt(), theme.primaryColor)
        assertEquals(theme.primaryColor, theme.secondaryColor)
    }

    @Test
    fun `theme spectrum preserves ordered colors and measured progress`() {
        DualToneTheme.entries.forEach { theme ->
            val spectrum = theme.rimColors.map { it.toInt() }
            val visual = HaloVisual.of(
                geometry(), HaloConfig(paletteMode = HaloPaletteMode.THEME, useCurrentTheme = true),
                progress = 0.5f, phase = 0f, style = HaloRingStyle(themeSpectrum = spectrum),
            )
            assertEquals(spectrum.first(), visual.primaryColor)
            assertEquals(spectrum.last(), visual.secondaryColor)
            assertEquals(spectrum.getOrNull(1)?.takeIf { spectrum.size >= 3 }, visual.middleColor)
            assertEquals(spectrum.getOrNull(2)?.takeIf { spectrum.size == 4 }, visual.fourthColor)
            assertEquals(180f, visual.sweepDegrees, 0.001f)
        }
    }

    @Test
    fun `thickness scales with density and stays positive`() {
        val coarse = HaloVisual.of(geometry(density = 2f), HaloConfig(), progress = 0.5f, phase = 0f)
        val fine = HaloVisual.of(geometry(density = 1f), HaloConfig(), progress = 0.5f, phase = 0f)
        assertEquals(coarse.thicknessPx / 2f, fine.thicknessPx, 0.001f)
        val tiny =
            HaloVisual.of(
                geometry(),
                HaloConfig(effect = HaloEffect(thicknessDp = 0f)),
                progress = 0.5f,
                phase = 0f,
            )
        assertTrue(tiny.thicknessPx > 0f)
    }
}
