package dev.kapsula.island.feature.island

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.kapsula.island.core.model.FileTransfer
import dev.kapsula.island.core.model.TransferDirection
import dev.kapsula.island.core.model.KapsulaSettings
import dev.kapsula.island.core.model.NotificationCard
import dev.kapsula.island.core.model.OngoingClock
import dev.kapsula.island.core.model.OngoingClockMode
import dev.kapsula.island.core.render.IslandChip
import dev.kapsula.island.core.render.IslandChipIds
import dev.kapsula.island.core.render.IslandContent
import dev.kapsula.island.core.render.IslandGlyph
import dev.kapsula.island.core.render.IslandSlider
import dev.kapsula.island.core.render.IslandSliderIds
import dev.kapsula.island.core.ui.components.ChoiceChips
import dev.kapsula.island.core.ui.components.IslandPreview
import dev.kapsula.island.core.ui.components.SwitchRow

/** Real renderer samples, not mock screenshots or actual notification actions. */
@Suppress("MagicNumber")
@Composable
internal fun AppearancePreview(settings: KapsulaSettings) {
    var scene by rememberSaveable { mutableStateOf(0) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    var companion by rememberSaveable { mutableStateOf(true) }
    val companionReveal by animateFloatAsState(
        if (companion) 1f else 0f,
        animationSpec = tween(if (companion) 760 else 610),
        label = "appearance-companion",
    )
    val labels = listOf(
        R.string.appearance_preview_charge, R.string.appearance_preview_message,
        R.string.appearance_preview_music, R.string.appearance_preview_timer,
        R.string.appearance_preview_download, R.string.appearance_preview_volume,
    ).map { stringResource(it) }
    val message = stringResource(R.string.appearance_preview_message_body)
    val content = when (scene) {
        1 -> IslandContent(
            title = "Telegram", subtitle = labels[1], glyph = IslandGlyph.MESSAGE,
            messageBody = message,
            notificationCard = NotificationCard("preview", canOpen = true, messageText = message),
            chips = listOf(IslandChip(IslandChipIds.NOTIFICATION_OPEN, "", icon = IslandGlyph.MESSAGE)),
        )
        2 -> IslandContent(
            title = "After Dark", subtitle = "Capslux", glyph = IslandGlyph.MUSIC, progress = 0.42f, playing = true,
            chips = listOf(
                IslandChip(IslandChipIds.PREVIOUS, "", icon = IslandGlyph.PREVIOUS),
                IslandChip(IslandChipIds.PLAY_PAUSE, "", selected = true, icon = IslandGlyph.PAUSE),
                IslandChip(IslandChipIds.NEXT, "", icon = IslandGlyph.NEXT),
            ),
        )
        3 -> IslandContent(
            title = labels[3], value = "04:19", glyph = IslandGlyph.ALARM,
            clock = OngoingClock(OngoingClockMode.COUNTDOWN, 259_000L, 0L, false, 360_000L),
        )
        4 -> IslandContent(
            title = labels[4],
            subtitle = "Capslux.zip",
            value = "62%",
            progress = 0.62f,
            glyph = IslandGlyph.DOWNLOAD,
            kind = FileTransfer.KIND,
            transfer = FileTransfer(TransferDirection.DOWN, "31 / 50 MB"),
        )
        5 -> IslandContent(
            title = labels[5], value = "64%", glyph = IslandGlyph.VOLUME,
            sliders = listOf(IslandSlider(IslandSliderIds.VOLUME, 0.64f, labels[5])),
        )
        else -> null
    }
    IslandPreview(
        settings = settings.copy(companion = settings.companion.copy(enabled = companion || companionReveal > 0f)),
        expanded = expanded,
        content = content,
        height = if (expanded) 278.dp else 134.dp,
        companionReveal = companionReveal,
        modifier = Modifier.clickable { expanded = !expanded },
    )
    Text(stringResource(R.string.appearance_preview_expand), style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(8.dp))
    ChoiceChips(labels, scene, { scene = it }, columns = 3)
    SwitchRow(
        title = stringResource(R.string.appearance_preview_companion),
        subtitle = "",
        checked = companion,
        onCheckedChange = { companion = it },
    )
}
