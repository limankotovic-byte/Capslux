package dev.kapsula.island.feature.island

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import dev.kapsula.island.core.ui.components.previewStageBackground
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.kapsula.island.core.model.HaloConfig
import dev.kapsula.island.core.model.HaloEventSlot
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.runtime.remember
import dev.kapsula.island.core.model.WaterdropGeometry
import dev.kapsula.island.core.render.WaterdropContour
import dev.kapsula.island.core.model.HaloEnergyMode
import dev.kapsula.island.core.model.HaloFlowConfig
import dev.kapsula.island.core.model.HaloFusionTransition
import dev.kapsula.island.core.model.HaloMorphStyle
import dev.kapsula.island.core.model.HaloMusicRing
import dev.kapsula.island.core.model.HaloSpectrumStyle
import dev.kapsula.island.core.model.HaloMusicMode
import dev.kapsula.island.core.model.HaloNoticeKind
import dev.kapsula.island.core.model.HaloNoticeMotion
import dev.kapsula.island.core.model.HaloNoticePalette
import dev.kapsula.island.core.model.HaloUnknownProgress
import dev.kapsula.island.core.ui.components.SectionHint
import dev.kapsula.island.core.ui.components.SliderRow
import dev.kapsula.island.core.ui.components.SwitchRow
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
internal fun HaloFlowSettings(
    halo: HaloConfig,
    accent: Int,
    group: HaloFlowGroup = HaloFlowGroup.ALL,
    update: ((HaloFlowConfig) -> HaloFlowConfig) -> Unit,
    waterdrop: Boolean = false,
    updateHalo: UpdateHalo? = null,
) {
    val flow = halo.flow
    val allEvents = group == HaloFlowGroup.ALL || group == HaloFlowGroup.EVENTS
    val showToggle = allEvents || (!flow.enabled && group != HaloFlowGroup.MERGE)
    if (showToggle) HaloPanel(title = stringResource(R.string.halo_flow_title)) {
        SwitchRow(
            title = stringResource(R.string.halo_flow_enabled),
            subtitle = stringResource(R.string.halo_flow_priority),
            checked = flow.enabled,
            onCheckedChange = { value -> update { it.copy(enabled = value) } },
        )
    }
    if (!flow.enabled) return

    if (allEvents || group == HaloFlowGroup.NOTICES) {
        HaloPanel(title = stringResource(R.string.halo_notice_section)) {
        SwitchRow(
            title = stringResource(R.string.halo_flow_notice),
            subtitle = stringResource(R.string.halo_notice_explainer),
            checked = flow.notificationAccent,
            onCheckedChange = { value -> update { it.copy(notificationAccent = value) } },
        )
        AnimatedVisibility(
            visible = flow.notificationAccent,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Column(Modifier.fillMaxWidth()) {
                SliderRow(
                    label = stringResource(R.string.halo_notice_duration),
                    value = flow.notificationMinutes.toFloat(),
                    valueText = stringResource(R.string.halo_notice_minutes, flow.notificationMinutes),
                    valueRange = 5f..60f,
                    onValueChange = { v -> update { it.copy(notificationMinutes = v.roundToInt()) } },
                    onDecrement = {
                        update { it.copy(notificationMinutes = (it.notificationMinutes - 1).coerceAtLeast(5)) }
                    },
                    onIncrement = {
                        update { it.copy(notificationMinutes = (it.notificationMinutes + 1).coerceAtMost(60)) }
                    },
                )
                SliderRow(
                    label = stringResource(R.string.halo_notice_interval),
                    value = flow.notificationIntervalSeconds.toFloat(),
                    valueText = stringResource(R.string.halo_notice_seconds, flow.notificationIntervalSeconds),
                    valueRange = 5f..30f,
                    onValueChange = { v -> update { it.copy(notificationIntervalSeconds = v.roundToInt()) } },
                )
                Text(
                    stringResource(R.string.halo_notice_motion),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
                HaloChoices(
                    options = listOf(
                        stringResource(R.string.halo_notice_breathe),
                        stringResource(R.string.halo_notice_blink),
                        stringResource(R.string.halo_notice_steady),
                    ),
                    selectedIndex = flow.notificationMotion.ordinal,
                    onSelect = { index ->
                        update { it.copy(notificationMotion = HaloNoticeMotion.entries[index]) }
                    },
                )
                HaloNoticePreview(flow.notificationMotion, waterdrop, accent)
                SectionHint(stringResource(R.string.halo_notice_colors_hint))
            }
        }
        }
    }

    if (allEvents || group == HaloFlowGroup.MUSIC) {
        HaloPanel(title = stringResource(R.string.halo_flow_music)) {
        val modes = listOf(
            HaloMusicMode.WAVE, HaloMusicMode.WAVE_ON_PROGRESS, HaloMusicMode.SPECTRUM, HaloMusicMode.OFF,
        )
        HaloChoices(
            options = listOf(
                stringResource(R.string.halo_flow_music_wave),
                stringResource(R.string.halo_flow_music_wave_progress),
                stringResource(R.string.halo_flow_music_spectrum),
                stringResource(R.string.halo_flow_off),
            ),
            selectedIndex = modes.indexOf(flow.music).coerceAtLeast(0),
            onSelect = { index -> update { it.copy(music = modes[index]) } },
        )
        SectionHint(stringResource(R.string.halo_flow_music_hint))
        if (flow.music != HaloMusicMode.OFF) {
            val spectrum = flow.music == HaloMusicMode.SPECTRUM
            val liveRing = spectrum && flow.musicRing == HaloMusicRing.LIVE_RING
            val musicEffect = halo.effectFor(HaloEventSlot.MUSIC)
            HaloPreview(halo.copy(enabled = true, effect = musicEffect, unknownProgress = HaloUnknownProgress.WAVE),
                if (liveRing || flow.music == HaloMusicMode.WAVE) null else 0.56f, accent,
                showMusicSpectrum = spectrum, waterdrop = waterdrop)
            if (spectrum) {
                Text(stringResource(R.string.halo_music_dance_style), style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(top = 12.dp))
                HaloChoices(listOf("Pulse Dance", "Classic Wave"), flow.spectrumStyle.ordinal,
                    onSelect = { index -> update { it.copy(spectrumStyle = HaloSpectrumStyle.entries[index]) } })
                Text(stringResource(R.string.halo_music_ring_title), style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(top = 12.dp))
                HaloChoices(
                    listOf(
                        stringResource(R.string.halo_music_ring_progress),
                        stringResource(R.string.halo_music_ring_live),
                    ),
                    flow.musicRing.ordinal,
                    onSelect = { index -> update { it.copy(musicRing = HaloMusicRing.entries[index]) } },
                )
            }
        }
        }
    }
    val merge = group == HaloFlowGroup.ALL || group == HaloFlowGroup.MERGE
    if (merge) HaloPanel(title = stringResource(R.string.halo_flow_morph)) {
        val transitions = HaloFusionTransition.entries
        val selected = flow.fusionTransition?.ordinal ?: when (flow.morph) {
            HaloMorphStyle.FLOW -> 0
            HaloMorphStyle.SOFT -> 3
            HaloMorphStyle.INSTANT -> 4
            HaloMorphStyle.OFF -> 5
        }
        HaloChoices(
            options = listOf("Liquid Morph", "Spring Fusion", "Light Flow", "Minimal Fade",
                stringResource(R.string.halo_flow_morph_instant), stringResource(R.string.halo_flow_off)),
            selectedIndex = selected,
            onSelect = { index ->
                update {
                    it.copy(fusionTransition = transitions.getOrNull(index), morph = when (index) {
                        3 -> HaloMorphStyle.SOFT
                        4 -> HaloMorphStyle.INSTANT
                        5 -> HaloMorphStyle.OFF
                        else -> HaloMorphStyle.FLOW
                    })
                }
            },
        )
    }
    if (allEvents || group == HaloFlowGroup.ENERGY) {
        HaloPanel(title = stringResource(R.string.halo_flow_energy)) {
        HaloChoices(
            options = listOf(
                stringResource(R.string.halo_flow_energy_peek),
                stringResource(R.string.halo_flow_energy_static),
                stringResource(R.string.halo_flow_energy_wave),
                stringResource(R.string.halo_flow_off),
            ),
            selectedIndex = flow.energy.ordinal,
            onSelect = { index -> update { it.copy(energy = HaloEnergyMode.entries[index]) } },
        )
        if (flow.energy != HaloEnergyMode.OFF) {
            HaloPreview(halo.copy(enabled = true, effect = halo.effectFor(HaloEventSlot.CHARGING)),
                0.62f, accent, waterdrop = waterdrop)
        }
        }
        if (flow.energy != HaloEnergyMode.OFF && updateHalo != null)
            HaloEventEffectEditor(halo, HaloEventSlot.CHARGING, updateHalo, expanded = true)
    }
    if (group == HaloFlowGroup.ALL) HaloPanel(title = stringResource(R.string.halo_flow_demo)) {
        HaloFlowDemo(halo, accent)
    }
}

/** Demonstrates actual package palettes and the selected pulse style, not fake progress. */
@Composable
private fun HaloNoticePreview(motion: HaloNoticeMotion, waterdrop: Boolean, accent: Int) {
    var selected by rememberSaveable { mutableIntStateOf(0) }
    val sources = listOf(
        "org.telegram.messenger" to HaloNoticeKind.MESSAGE,
        "com.google.android.gm" to HaloNoticeKind.MESSAGE,
        "com.viber.voip" to HaloNoticeKind.MESSAGE,
        "com.whatsapp" to HaloNoticeKind.MESSAGE,
        "com.discord" to HaloNoticeKind.MESSAGE,
        "org.thoughtcrime.securesms" to HaloNoticeKind.MESSAGE,
        "im.vector.app" to HaloNoticeKind.MESSAGE,
        "unknown.preview" to HaloNoticeKind.MESSAGE,
        "com.android.dialer" to HaloNoticeKind.MISSED_CALL,
    )
    val labels = listOf(
        stringResource(R.string.halo_notice_telegram),
        stringResource(R.string.halo_notice_gmail),
        stringResource(R.string.halo_notice_viber),
        "WhatsApp", "Discord", "Signal", "Element",
        stringResource(R.string.island_halo_palette_theme),
        stringResource(R.string.halo_notice_missed),
    )
    val theme = dev.kapsula.island.core.ui.theme.LocalDualToneTheme.current
    val colors = HaloNoticePalette.spectrum(sources[selected].first, sources[selected].second)
        ?: theme?.rimColors ?: listOf(accent.toLong() and 0xFFFFFFFFL, accent.toLong() and 0xFFFFFFFFL)
    val transition = rememberInfiniteTransition(label = "notice-ring-preview")
    val phase by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
        label = "notice-light-cycle",
    )
    val pulse = when (motion) {
        HaloNoticeMotion.BREATHE -> sin(Math.PI * phase).toFloat().coerceAtLeast(0f)
        HaloNoticeMotion.BLINK -> sin(3.0 * Math.PI * phase).toFloat().coerceAtLeast(0f)
        HaloNoticeMotion.STEADY -> 0.65f
    }
    val contour = remember { WaterdropContour() }
    val notchPath = remember { android.graphics.Path() }
    val paint = remember { android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG) }
    Canvas(
        Modifier.fillMaxWidth().height(92.dp).padding(top = 10.dp)
            .clip(RoundedCornerShape(18.dp))
            .previewStageBackground(),
    ) {
        if (waterdrop) {
            val notch = WaterdropGeometry.centered(
                size.width.toInt(), size.height.toInt(), 36.dp.toPx(), 22.dp.toPx(), 0,
            )
            drawIntoCanvas { target ->
                contour.trace(notchPath, notch, 2.dp.toPx())
                paint.style = android.graphics.Paint.Style.STROKE
                paint.strokeCap = android.graphics.Paint.Cap.ROUND
                paint.strokeJoin = android.graphics.Paint.Join.ROUND
                paint.color = colors.first().toInt()
                paint.shader = android.graphics.LinearGradient(
                    notch.edgeX - 24.dp.toPx(), 0f, notch.edgeX + 24.dp.toPx(), 0f,
                    colors.map { it.toInt() }.toIntArray(), null, android.graphics.Shader.TileMode.CLAMP,
                )
                paint.strokeWidth = 7.dp.toPx()
                paint.alpha = (255 * (0.16f + 0.18f * pulse)).toInt()
                target.nativeCanvas.drawPath(notchPath, paint)
                paint.strokeWidth = 2.8.dp.toPx()
                paint.alpha = (255 * (0.30f + 0.70f * pulse)).toInt()
                target.nativeCanvas.drawPath(notchPath, paint)
                contour.trace(notchPath, notch, closed = true)
                paint.style = android.graphics.Paint.Style.FILL
                paint.shader = null
                paint.color = 0xFF020409.toInt()
                target.nativeCanvas.drawPath(notchPath, paint)
            }
            return@Canvas
        }
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = 20.dp.toPx()
        val tint = Color(colors.first().toInt())
        drawCircle(tint.copy(alpha = 0.16f + 0.18f * pulse),
            radius = radius + 7.dp.toPx(), center = center,
            style = Stroke(width = 7.dp.toPx()),
        )
        drawCircle(brush = androidx.compose.ui.graphics.Brush.sweepGradient(
            colors = (colors + colors.first()).map { Color(it) }, center = center),
            alpha = 0.30f + 0.70f * pulse,
            radius = radius, center = center, style = Stroke(width = 2.8.dp.toPx()),
        )
        drawCircle(Color(0xFF020409), radius = radius - 3.dp.toPx(), center = center)
    }
    HaloChoices(
        options = labels, selectedIndex = selected,
        onSelect = { selected = it }, modifier = Modifier.padding(vertical = 10.dp), columns = 3,
    )
}

@Composable
private fun HaloFlowDemo(halo: HaloConfig, accent: Int) {
    var scene by rememberSaveable { mutableIntStateOf(0) }
    var ring by rememberSaveable { mutableStateOf(false) }
    val springy = halo.flow.fusionTransition == HaloFusionTransition.SPRING_FUSION
    val amount by animateFloatAsState(
        targetValue = if (ring) 1f else 0f,
        animationSpec = if (springy) spring(dampingRatio = 0.58f) else tween(500),
        label = "halo-flow-demo",
    )
    val isMorph = scene == 3
    HaloPanel(title = stringResource(R.string.halo_flow_demo)) {
        HaloChoices(
            options = listOf(
                stringResource(R.string.halo_flow_music_wave),
                stringResource(R.string.halo_flow_music_wave_progress),
                stringResource(R.string.halo_flow_energy),
                stringResource(R.string.halo_flow_morph),
            ),
            selectedIndex = scene,
            onSelect = { scene = it },
        )
        if (isMorph) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.alpha(1f - amount.coerceIn(0f, 1f)),
                ) {
                    Text(
                        stringResource(R.string.halo_flow_demo_pill),
                        Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
                TextButton(onClick = { ring = !ring }) {
                    Text(stringResource(R.string.halo_flow_demo_toggle))
                }
            }
        }
        val progress = when (scene) {
            0 -> null
            1 -> 0.56f
            2 -> 0.82f
            else -> 0.68f
        }
        HaloPreview(
            halo.copy(enabled = true, unknownProgress = HaloUnknownProgress.WAVE),
            progress, accent,
            ringOpacity = 1f,
            morphAmount = if (isMorph) amount else null,
            showMusicSpectrum = scene == 0 && halo.flow.music == HaloMusicMode.SPECTRUM,
        )
    }
}
