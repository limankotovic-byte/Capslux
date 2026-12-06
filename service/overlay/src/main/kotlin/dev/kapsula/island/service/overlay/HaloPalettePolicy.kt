package dev.kapsula.island.service.overlay

import dev.kapsula.island.core.model.HaloAppSettings
import dev.kapsula.island.core.model.HaloColorMotion
import dev.kapsula.island.core.model.HaloConfig
import dev.kapsula.island.core.model.HaloEffect
import dev.kapsula.island.core.model.HaloEventKind
import dev.kapsula.island.core.model.HaloFusionMath
import dev.kapsula.island.core.model.HaloNoticeKind
import dev.kapsula.island.core.model.HaloNoticePalette
import dev.kapsula.island.core.model.HaloPaletteMode
import dev.kapsula.island.core.model.HaloStatus
import dev.kapsula.island.core.model.HaloTask

internal object HaloPalettePolicy {
    private fun themeOnlyHalo(task: HaloTask): Boolean =
        task.kind == HaloEventKind.MEDIA || task.kind == HaloEventKind.CALL ||
            task.status == HaloStatus.FAILED || task.status == HaloStatus.SUCCEEDED

    fun paletteFor(task: HaloTask, haloConfig: HaloConfig, noticeKind: HaloNoticeKind?): HaloConfig {
        if (task.kind != HaloEventKind.MESSAGE && !themeOnlyHalo(task)) return haloConfig
        val brand = if (themeOnlyHalo(task)) null else
            HaloNoticePalette.spectrum(task.sourcePackage, noticeKind ?: HaloNoticeKind.MESSAGE)
        return haloConfig.copy(
            paletteMode = HaloPaletteMode.THEME,
            useCurrentTheme = true,
            fusionPalette = null,
            customFusionColors = brand.orEmpty(),
        )
    }

    fun sourceColors(task: HaloTask, effect: HaloEffect, haloConfig: HaloConfig): Pair<Int?, Int?> {
        if (themeOnlyHalo(task)) return null to null
        val app = haloConfig.apps[task.sourcePackage]
        val adaptive = if (task.kind != HaloEventKind.MESSAGE && effect.colorMotion == HaloColorMotion.ADAPTIVE)
            HaloFusionMath.adaptivePalette(task.kind) else null
        val primary = app?.primaryColor?.takeUnless { it == HaloAppSettings.NO_COLOR }?.toInt()
            ?: adaptive?.first?.toInt()
        val secondary = app?.secondaryColor?.takeUnless { it == HaloAppSettings.NO_COLOR }?.toInt()
            ?: adaptive?.last?.toInt()
        return primary to secondary
    }
}
