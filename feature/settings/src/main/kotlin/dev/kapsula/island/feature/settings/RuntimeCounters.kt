package dev.kapsula.island.feature.settings

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import dev.kapsula.island.core.common.event.IslandEventBus

@Composable
internal fun RuntimeCounters(refresh: Int) {
    val details = remember(refresh) {
        with(IslandEventBus) {
            "$visibility · ${activeSources.joinToString()}\n" +
                "frames=${frames.get()} · dropped=${dropped.get()} · rejected=${rejected.get()}"
        }
    }
    Text(details, style = MaterialTheme.typography.bodySmall)
}
