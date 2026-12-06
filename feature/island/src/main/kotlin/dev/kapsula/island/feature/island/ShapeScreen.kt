package dev.kapsula.island.feature.island

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import dev.kapsula.island.core.model.KapsulaSettings
import dev.kapsula.island.core.model.SettingsUpdater
import dev.kapsula.island.core.model.resetCardEffects
import dev.kapsula.island.core.ui.components.SubScreenScaffold

/** All presets share the same preview and card effects. */
@Composable
fun ShapeScreen(
    settings: KapsulaSettings,
    updater: SettingsUpdater,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SubScreenScaffold(
        title = stringResource(R.string.island_nav_shape),
        subtitle = stringResource(R.string.island_capsule_caption),
        onBack = onBack,
        onReset = { updater.update { it.resetCardEffects() } },
        insetContent = false,
        modifier = modifier,
    ) {
        AppearanceSection(settings, updater)
    }
}
