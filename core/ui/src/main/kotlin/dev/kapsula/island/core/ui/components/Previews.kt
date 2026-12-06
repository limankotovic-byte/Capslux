package dev.kapsula.island.core.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.kapsula.island.core.model.AlertCatalog
import dev.kapsula.island.core.model.AlertResolver
import dev.kapsula.island.core.model.KapsulaSettings
import dev.kapsula.island.core.ui.theme.KapsulaTheme

/**
 * Превью компонентов дизайн-системы (08 §5) — для проверки вёрстки в IDE
 * без запуска приложения. Не участвуют в сборке экранов.
 */
@Preview(name = "Навигация", widthDp = 392)
@Composable
fun PillNavBarPreview() {
    KapsulaTheme {
        PillNavBar(
            items =
                listOf(
                    NavItem("Главная", Icons.Filled.Home),
                    NavItem("Остров", Icons.Filled.Smartphone),
                    NavItem("Поведение", Icons.Filled.Gesture),
                    NavItem("Настройки", Icons.Filled.Settings),
                ),
            selectedIndex = 1,
            onSelect = {},
            modifier = Modifier.padding(12.dp),
        )
    }
}

@Preview(name = "Остров: свернутый и раскрытый", widthDp = 392)
@Composable
fun IslandPreviewPreview() {
    KapsulaTheme {
        Column(modifier = Modifier.padding(20.dp)) {
            IslandPreview(settings = KapsulaSettings())
            IslandPreview(settings = KapsulaSettings(), expanded = true)
        }
    }
}

@Preview(name = "Строка оповещения", widthDp = 392)
@Composable
fun AlertRowPreview() {
    val descriptor = AlertCatalog.CHARGING_STARTED
    KapsulaTheme {
        AlertRow(
            descriptor = descriptor,
            config = AlertResolver.defaultConfig(descriptor),
            permissionGranted = true,
            onClick = {},
            onToggle = {},
            modifier = Modifier.padding(horizontal = 20.dp),
        )
    }
}
