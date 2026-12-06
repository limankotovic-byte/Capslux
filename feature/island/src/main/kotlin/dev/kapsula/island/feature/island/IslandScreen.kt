package dev.kapsula.island.feature.island

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.kapsula.island.core.model.KapsulaSettings
import dev.kapsula.island.core.model.SettingsUpdater
import dev.kapsula.island.core.ui.components.KapsulaCard
import dev.kapsula.island.core.ui.components.NavRow
import dev.kapsula.island.core.ui.components.ScreenHeader
import dev.kapsula.island.core.ui.components.SectionLabel
import dev.kapsula.island.core.ui.components.SwitchRow
import dev.kapsula.island.core.ui.theme.LocalKapsulaDimens

/**
 * Вкладка «Остров» (02 §4): пять пунктов оформления и группа «Скрывать остров».
 * В оригинале 0.5.1 пункт «Шрифт» был заглушкой — у нас он открывает полноценный подэкран.
 */
@Composable
fun IslandScreen(
    settings: KapsulaSettings,
    updater: SettingsUpdater,
    onOpenPosition: () -> Unit,
    onOpenShape: () -> Unit,
    onOpenFont: () -> Unit,
    onOpenAnimation: () -> Unit,
    onOpenCompanion: () -> Unit,
    onOpenHideIsland: () -> Unit,
    onOpenHalo: () -> Unit,
    onOpenAppIcon: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dimens = LocalKapsulaDimens.current
    val hiddenCount =
        listOf(
            settings.island.hideOnLauncher,
            settings.island.hideOnFullscreen,
            settings.island.hideOnLockScreen,
            settings.island.hiddenPackages.isNotEmpty(),
        ).count { it }

    Column(modifier = modifier.fillMaxWidth()) {
        ScreenHeader(
            title = stringResource(R.string.island_title),
            subtitle = stringResource(R.string.island_header_subtitle),
        )
        SectionLabel(stringResource(R.string.island_section_setup))

        KapsulaCard(modifier = Modifier.padding(horizontal = dimens.pageMargin)) {
            Column {
                NavRow(
                    purrIndex = 0,
                    title = stringResource(R.string.island_nav_position),
                    subtitle = stringResource(R.string.island_nav_position_subtitle),
                    icon = Icons.Filled.AspectRatio,
                    onClick = onOpenPosition,
                )
                NavRow(
                    purrIndex = 1,
                    title = stringResource(R.string.island_nav_shape),
                    subtitle = stringResource(R.string.island_nav_shape_subtitle),
                    icon = Icons.Filled.Palette,
                    onClick = onOpenShape,
                )
                NavRow(
                    purrIndex = 2,
                    title = stringResource(R.string.island_nav_animation),
                    subtitle = stringResource(R.string.island_nav_animation_subtitle),
                    icon = Icons.Filled.Animation,
                    onClick = onOpenAnimation,
                )
                NavRow(
                    purrIndex = 3,
                    title = stringResource(R.string.island_nav_companion),
                    subtitle = stringResource(R.string.island_nav_companion_subtitle),
                    icon = Icons.Filled.PictureInPictureAlt,
                    onClick = onOpenCompanion,
                )
                NavRow(
                    purrIndex = 4,
                    title = stringResource(R.string.island_nav_font),
                    subtitle = stringResource(R.string.island_nav_font_subtitle),
                    icon = Icons.Filled.TextFields,
                    onClick = onOpenFont,
                )
                NavRow(
                    purrIndex = 5,
                    title = stringResource(R.string.island_halo_nav),
                    subtitle = stringResource(R.string.island_halo_caption),
                    icon = Icons.Filled.CenterFocusStrong,
                    onClick = onOpenHalo,
                )
                NavRow(
                    purrIndex = 6,
                    title = stringResource(R.string.island_nav_app_icon),
                    subtitle = stringResource(R.string.island_nav_app_icon_subtitle),
                    icon = Icons.Filled.Apps,
                    onClick = onOpenAppIcon,
                )
            }
        }


        SectionLabel(stringResource(R.string.island_hide_section))
        Text(
            text = stringResource(R.string.island_hide_count, hiddenCount),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = dimens.pageMargin, vertical = 4.dp),
        )
        KapsulaCard(modifier = Modifier.padding(horizontal = dimens.pageMargin)) {
            Column {
                SwitchRow(
                    title = stringResource(R.string.island_hide_when_empty),
                    subtitle = stringResource(R.string.island_hide_when_empty_subtitle),
                    checked = settings.island.hideOnLauncher,
                    onCheckedChange = { value ->
                        updater.update { it.copy(island = it.island.copy(hideOnLauncher = value)) }
                    },
                )
                SwitchRow(
                    title = stringResource(R.string.island_hide_fullscreen),
                    subtitle = stringResource(R.string.island_hide_fullscreen_subtitle),
                    checked = settings.island.hideOnFullscreen,
                    onCheckedChange = { value ->
                        updater.update { it.copy(island = it.island.copy(hideOnFullscreen = value)) }
                    },
                )
                SwitchRow(
                    title = stringResource(R.string.island_hide_lock_screen),
                    subtitle = stringResource(R.string.island_hide_lock_screen_subtitle),
                    checked = settings.island.hideOnLockScreen,
                    onCheckedChange = { value ->
                        updater.update { it.copy(island = it.island.copy(hideOnLockScreen = value)) }
                    },
                )
                NavRow(
                    purrIndex = 8,
                    title = stringResource(R.string.island_hide_selected_apps),
                    subtitle = appCountSubtitle(settings.island.hiddenPackages.size),
                    onClick = onOpenHideIsland,
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

/** Подпись строки «в выбранных приложениях»: сколько приложений скрывают остров. */
@Composable
private fun appCountSubtitle(count: Int): String =
    if (count == 0) {
        stringResource(R.string.island_hidden_apps_none)
    } else {
        pluralStringResource(R.plurals.island_hidden_apps_count, count, count)
    }
