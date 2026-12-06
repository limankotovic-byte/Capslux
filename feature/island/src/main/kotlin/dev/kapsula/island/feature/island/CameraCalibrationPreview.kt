package dev.kapsula.island.feature.island

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import dev.kapsula.island.core.model.CameraPlacement
import dev.kapsula.island.core.model.KapsulaSettings
import dev.kapsula.island.core.ui.components.IslandPreview

/** Use the actual overlay renderer rather than an independently sized placeholder. */
@Composable
internal fun CameraCalibrationPreview(
    settings: KapsulaSettings,
    onPlacementSelected: (CameraPlacement) -> Unit = {},
) {
    IslandPreview(
        settings = settings.copy(companion = settings.companion.copy(enabled = false)),
        height = 134.dp,
        modifier = Modifier.pointerInput(onPlacementSelected) {
            detectTapGestures { position ->
                val fraction = position.x / size.width.coerceAtLeast(1)
                onPlacementSelected(when {
                    fraction < 1f / 3f -> CameraPlacement.LEFT
                    fraction > 2f / 3f -> CameraPlacement.RIGHT
                    else -> CameraPlacement.CENTER
                })
            }
        },
    )
}
