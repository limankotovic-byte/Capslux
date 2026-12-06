package dev.kapsula.island.feature.island

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import dev.kapsula.island.core.model.HaloConfig
import dev.kapsula.island.core.model.HaloEffect
import dev.kapsula.island.core.model.HaloEffectKind
import dev.kapsula.island.core.model.HaloEventSlot
import dev.kapsula.island.core.model.HaloFusionEffect

internal data class HaloEffectOption(
    val label: String,
    val fusion: HaloFusionEffect,
    val legacy: HaloEffectKind? = null,
) {
    fun matches(effect: HaloEffect): Boolean =
        effect.fusionEffect == fusion && (legacy == null || effect.kind == legacy)

    fun applyTo(effect: HaloEffect): HaloEffect =
        effect.copy(fusionEffect = fusion, kind = legacy ?: effect.kind)
}

@Composable
internal fun haloEffectOptions(): List<HaloEffectOption> {
    val fusion = listOf(
        HaloEffectOption("Aurora", HaloFusionEffect.AURORA),
        HaloEffectOption("Liquid Flow", HaloFusionEffect.LIQUID_FLOW),
        HaloEffectOption("Twin Comet", HaloFusionEffect.TWIN_COMET),
        HaloEffectOption("Pulse Echo", HaloFusionEffect.PULSE_ECHO),
        HaloEffectOption("Crystal", HaloFusionEffect.CRYSTAL),
        HaloEffectOption("Precision", HaloFusionEffect.PRECISION),
    )
    return fusion + effectOptions().zip(HaloEffectKind.entries) { label, kind ->
        HaloEffectOption(label, HaloFusionEffect.LEGACY, kind)
    }.filter { it.legacy != HaloEffectKind.CIRCLE_TRACE }
}

/** Override lives inside its event, not in a second global effect selector. */
@Composable
internal fun HaloEventEffectEditor(
    halo: HaloConfig, slot: HaloEventSlot, update: UpdateHalo, expanded: Boolean = false,
) {
    val current = halo.eventEffects[slot]
    val effects = haloEffectOptions()
    val label = when (slot) {
        HaloEventSlot.NOTIFICATION -> R.string.halo_polish_notice_effect
        HaloEventSlot.DOWNLOAD -> R.string.halo_polish_download_effect
        HaloEventSlot.TRANSFER -> R.string.halo_polish_transfer_effect
        HaloEventSlot.CALL -> R.string.halo_polish_call_effect
        HaloEventSlot.CHARGING -> R.string.halo_polish_charge_effect
        HaloEventSlot.ERROR -> R.string.halo_polish_error_effect
        HaloEventSlot.COMPLETION -> R.string.halo_polish_completion_effect
        HaloEventSlot.MUSIC -> R.string.halo_polish_music_effect
    }
    val content: @Composable () -> Unit = {
        val options = listOf(stringResource(R.string.halo_fusion_events_inherit)) + effects.map { it.label }
        val selected = current?.let { effect ->
            effects.indexOfFirst { it.matches(effect.withoutGeneralSpectrum()) } + 1
        } ?: 0
        HaloChoices(options, selected, onSelect = { index ->
            update { old ->
                old.copy(eventEffects = if (index == 0) old.eventEffects - slot else old.eventEffects +
                    (slot to effects[index - 1].applyTo(old.eventEffects[slot] ?: old.effect)))
            }
        }, columns = 3)
    }
    if (expanded) HaloPanel(title = stringResource(label), content = content)
    else HaloAccordion(title = stringResource(label), content = content)
}
