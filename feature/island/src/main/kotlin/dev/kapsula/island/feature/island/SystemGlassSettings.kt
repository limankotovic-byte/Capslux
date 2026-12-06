package dev.kapsula.island.feature.island

import android.view.WindowManager
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import dev.kapsula.island.core.model.GlassMaterialConfig
import dev.kapsula.island.core.ui.components.SliderRow
import dev.kapsula.island.core.ui.components.SwitchRow
import java.util.function.Consumer

/** The platform capability is not proof that a particular overlay actually blurs. */
@Composable
internal fun SystemGlassSettings(
    material: GlassMaterialConfig,
    onChange: ((GlassMaterialConfig) -> GlassMaterialConfig) -> Unit,
) {
    val context = LocalContext.current
    val manager = remember(context) { context.getSystemService(WindowManager::class.java) }
    var available by remember(manager) {
        mutableStateOf(runCatching { manager?.isCrossWindowBlurEnabled == true }.getOrDefault(false))
    }
    DisposableEffect(manager) {
        val listener = Consumer<Boolean> { available = it }
        val registered = runCatching {
            manager?.addCrossWindowBlurEnabledListener(context.mainExecutor, listener)
            manager != null
        }.getOrDefault(false)
        onDispose {
            if (registered) runCatching { manager?.removeCrossWindowBlurEnabledListener(listener) }
        }
    }

    SwitchRow(
        title = stringResource(R.string.system_glass_title),
        subtitle = stringResource(R.string.system_glass_hint),
        checked = material.systemBlurEnabled,
        onCheckedChange = { enabled -> onChange { it.copy(systemBlurEnabled = enabled) } },
    )
    if (material.systemBlurEnabled) {
        Text(
            stringResource(if (available) R.string.system_glass_available else R.string.system_glass_unavailable),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SliderRow(
            label = stringResource(R.string.system_glass_radius),
            value = material.systemBlurRadiusDp.toFloat(),
            valueText = stringResource(R.string.system_glass_radius_value, material.systemBlurRadiusDp),
            valueRange = 0f..36f,
            onValueChange = { radius -> onChange { it.copy(systemBlurRadiusDp = radius.toInt()) } },
        )
        Text(
            stringResource(R.string.system_glass_motion_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
