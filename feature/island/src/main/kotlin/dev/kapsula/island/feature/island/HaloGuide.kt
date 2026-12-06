package dev.kapsula.island.feature.island

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.kapsula.island.core.model.HaloConfig
import dev.kapsula.island.core.model.HaloNoticePalette
import dev.kapsula.island.core.model.HaloPaletteMode
import dev.kapsula.island.core.ui.components.GlassChoiceTile
import dev.kapsula.island.core.ui.components.previewStageBackground
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

/** Isolated tutorial. No notifications, settings mutations, overlay events or permissions. */
@Suppress("MagicNumber", "LongMethod")
@Composable
internal fun HaloGuide(halo: HaloConfig, accent: Int, waterdrop: Boolean) {
    HaloAccordion(title = stringResource(R.string.halo_guide_title), initiallyExpanded = true) {
        val titles = listOf(
            R.string.halo_guide_tap, R.string.halo_guide_hold,
            R.string.halo_guide_distribution, R.string.halo_guide_colors, R.string.halo_guide_profiles,
        )
        val hints = listOf(
            R.string.halo_guide_tap_hint, R.string.halo_guide_hold_hint,
            R.string.halo_guide_distribution_hint, R.string.halo_guide_colors_hint, R.string.halo_guide_profiles_hint,
        )
        val pager = rememberPagerState { titles.size }
        val scope = rememberCoroutineScope()
        var replay by remember { mutableIntStateOf(0) }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            HorizontalPager(state = pager, verticalAlignment = Alignment.Top) { page ->
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(titles[page]), style = MaterialTheme.typography.titleMedium)
                    HaloGuideStage(
                        page = page, active = page == pager.settledPage && !pager.isScrollInProgress,
                        replay = replay, halo = halo, accent = accent, waterdrop = waterdrop,
                    )
                    Text(stringResource(hints[page]), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.heightIn(min = 48.dp))
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically) {
                titles.indices.forEach { index ->
                    val label = stringResource(titles[index])
                    Box(
                        Modifier.size(40.dp).semantics { contentDescription = label }
                            .clickable(role = Role.Button) { scope.launch { pager.animateScrollToPage(index) } },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(Modifier.size(if (index == pager.currentPage) 9.dp else 6.dp)
                            .clip(CircleShape).background(
                                if (index == pager.currentPage) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                            ))
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassChoiceTile(false, { replay++ }, Modifier.weight(1f)) {
                    GuideButtonLabel(stringResource(R.string.halo_guide_replay))
                }
                GlassChoiceTile(true, {
                    scope.launch { pager.animateScrollToPage((pager.currentPage + 1) % titles.size) }
                }, Modifier.weight(1f)) {
                    GuideButtonLabel(stringResource(if (pager.currentPage == titles.lastIndex)
                        R.string.halo_guide_start else R.string.halo_guide_next))
                }
            }
            Text(stringResource(R.string.halo_guide_swipe), style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun GuideButtonLabel(label: String) {
    Text(label, modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 6.dp),
        textAlign = TextAlign.Center, style = MaterialTheme.typography.labelLarge)
}

@Suppress("MagicNumber", "LongMethod")
@Composable
private fun HaloGuideStage(page: Int, active: Boolean, replay: Int, halo: HaloConfig, accent: Int, waterdrop: Boolean) {
    val timeline = remember(page) { Animatable(0f) }
    var touch by remember(page) { mutableIntStateOf(0) }
    // One finite sequence per page, cancelled on page change or collapse.
    LaunchedEffect(active, replay, touch) {
        timeline.snapTo(0f)
        if (active) timeline.animateTo(1f, tween(
            durationMillis = if (page >= 2) 7_200 else 4_200,
            easing = LinearEasing,
        ))
    }
    val t = timeline.value
    val reveal = when (page) {
        0, 1 -> ((t - 0.28f) / 0.18f).coerceIn(0f, 1f)
        2 -> if (t in 0.45f..0.65f) sin(((t - 0.45f) / 0.20f) * PI).toFloat().coerceIn(0f, 1f) else 0f
        else -> 0f
    }
    val download = page == 2 && t >= 0.22f && t < 0.78f || page == 4 && (t < 0.33f || t >= 0.67f)
    val music = (page == 2 || page == 4) && !download
    val progress = if (page == 4 && download) 0.68f
        else if (download) (0.14f + (t - 0.22f) / 0.56f * 0.86f).coerceIn(0f, 1f)
        else if (music) 0.42f + 0.17f * t else 0.68f
    val tg = HaloNoticePalette.spectrum("org.telegram.messenger").orEmpty()
    val gmail = HaloNoticePalette.spectrum("com.google.android.gm").orEmpty()
    val dots = when {
        page == 3 && t >= 0.34f -> listOfNotNull(tg.firstOrNull(), gmail.firstOrNull()).map { it.toInt() }
        page == 3 && t >= 0.12f || page == 2 && t >= 0.45f -> listOfNotNull(tg.firstOrNull()).map { it.toInt() }
        else -> emptyList()
    }
    val pulse = when {
        page == 3 && t in 0.40f..0.57f -> tg
        page == 3 && t in 0.66f..0.83f -> gmail
        else -> emptyList()
    }
    val demo = if (pulse.size >= 2) halo.copy(enabled = true, paletteMode = HaloPaletteMode.THEME,
        useCurrentTheme = true, fusionPalette = null, customFusionColors = pulse)
        else halo.copy(enabled = true)
    val status = when (page) {
        0 -> if (reveal > 0.5f) R.string.halo_guide_card_open else R.string.halo_guide_tap_ring
        1 -> if (reveal > 0.5f) R.string.halo_guide_history_open else R.string.halo_guide_hold_ring
        2 -> when {
            t >= 0.78f -> R.string.halo_guide_music_return
            t in 0.45f..0.65f -> R.string.halo_guide_message_arrives
            download -> R.string.halo_guide_download_active
            else -> R.string.halo_guide_music_active
        }
        4 -> when {
            t < 0.33f -> R.string.halo_symphony
            t < 0.67f -> R.string.halo_symphony_music
            else -> R.string.halo_symphony_minimal
        }
        else -> when {
            pulse == tg && pulse.isNotEmpty() -> R.string.halo_guide_telegram_pulse
            pulse == gmail && pulse.isNotEmpty() -> R.string.halo_guide_gmail_pulse
            else -> R.string.halo_guide_sources
        }
    }
    val action = stringResource(when (page) {
        0 -> R.string.halo_guide_tap_ring
        1 -> R.string.halo_guide_hold_ring
        else -> R.string.halo_guide_replay
    })
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).previewStageBackground()
            .semantics { contentDescription = action }
            .pointerInput(page) {
                detectTapGestures(
                    onTap = { if (page != 1) touch++ },
                    onLongPress = { if (page == 1) touch++ },
                )
            }
            .padding(bottom = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(Modifier.fillMaxWidth().height(116.dp), contentAlignment = Alignment.Center) {
            HaloPreviewCanvas(
                halo = demo, progress = progress, themeAccent = accent,
                showRing = true, ringOpacity = 1f,
                showMusicSpectrum = music,
                morphAmount = null,
                orbitReveal = reveal.takeIf { it > 0f },
                waterdrop = waterdrop, canvasHeight = 116.dp,
                demoPhase = (t * 4f).mod(1f), noticeDots = dots,
                showDemoActivities = false,
            )
            if (page <= 1 && reveal < 0.5f) {
                val beat = (0.25f + 0.75f * sin(PI * (t / 0.28f).coerceIn(0f, 1f))).toFloat()
                val touchColor = MaterialTheme.colorScheme.primary
                Box(Modifier.align(if (waterdrop) Alignment.TopCenter else Alignment.Center)
                    .offset(x = 14.dp, y = if (waterdrop) 24.dp else 13.dp)
                    .size(if (page == 1) 24.dp else 17.dp)
                    .graphicsLayer {
                        alpha = beat
                        scaleX = 0.8f + 0.2f * beat
                        scaleY = scaleX
                    }.clip(CircleShape)
                    .background(touchColor.copy(alpha = 0.18f))
                    .border(1.5.dp, touchColor, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.size(6.dp).clip(CircleShape).background(touchColor))
                }
            }
        }
        Text(stringResource(status), style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 8.dp))
        Box(Modifier.fillMaxWidth().height(72.dp).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
            when {
                page == 1 && reveal > 0f -> Column(
                    Modifier.fillMaxWidth().graphicsLayer {
                        alpha = reveal
                        translationY = (1f - reveal) * -12.dp.toPx()
                    }.clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f))
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    GuideDetail("Telegram", stringResource(R.string.halo_guide_sample_message), Color(0xFF229ED9))
                    GuideDetail("Gmail", stringResource(R.string.halo_guide_sample_mail), Color(0xFFEA4335))
                }
                page == 0 && reveal > 0f -> Column(
                    Modifier.fillMaxWidth().graphicsLayer { alpha = reveal }
                        .clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .padding(10.dp)
                ) {
                    GuideDetail(
                        stringResource(R.string.halo_guide_download_active), "68%",
                        MaterialTheme.colorScheme.primary,
                    )
                }
                page == 2 && t in 0.45f..0.65f -> GuideDetail("Telegram",
                    stringResource(R.string.halo_guide_sample_message), Color(0xFF229ED9))
                page == 4 -> Text(stringResource(when {
                    t < 0.33f -> R.string.halo_guide_profile_smart
                    t < 0.67f -> R.string.halo_guide_profile_music
                    else -> R.string.halo_guide_profile_minimal
                }), color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
                page == 3 -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (dots.isNotEmpty()) {
                        GuideDetail(
                            "Telegram", stringResource(R.string.halo_guide_one_source), Color(0xFF229ED9),
                        )
                    }
                    if (dots.size > 1) {
                        GuideDetail(
                            "Gmail", stringResource(R.string.halo_guide_one_source), Color(0xFFEA4335),
                        )
                    }
                }
                else -> Text(if (page == 2) stringResource(R.string.island_halo_percent, (progress * 100).toInt())
                    else stringResource(R.string.halo_guide_try),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun GuideDetail(title: String, value: String, color: Color) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(color))
        Text(title, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        Text(value, modifier = Modifier.weight(1f), textAlign = TextAlign.End,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}
