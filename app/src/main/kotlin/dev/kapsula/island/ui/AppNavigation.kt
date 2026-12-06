package dev.kapsula.island.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.kapsula.island.R
import dev.kapsula.island.core.ui.components.NavItem
import dev.kapsula.island.core.ui.components.PillNavBar
import dev.kapsula.island.core.ui.theme.LocalKapsulaNeon
import dev.kapsula.island.core.ui.theme.LocalKapsulaCoral
import dev.kapsula.island.core.ui.theme.LocalKapsulaGlass
import androidx.compose.ui.graphics.Color

@Composable
internal fun AppBottomBar(
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                .padding(horizontal = 12.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PillNavBar(
            items = appNavItems(),
            selectedIndex = selectedIndex,
            onSelect = onSelect,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
internal fun AppNavigationRail(
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    val transparentChrome = LocalKapsulaNeon.current || LocalKapsulaCoral.current || LocalKapsulaGlass.current
    NavigationRail(
        modifier = Modifier.width(112.dp).fillMaxHeight(),
        containerColor = if (transparentChrome) Color.Transparent else MaterialTheme.colorScheme.surface,
        windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical),
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            appNavItems().forEachIndexed { index, item ->
                RailEntry(item = item, selected = index == selectedIndex) {
                    onSelect(index)
                }
            }
        }
    }
}

@Composable
private fun RailEntry(
    item: NavItem,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val transparentChrome = LocalKapsulaNeon.current || LocalKapsulaCoral.current || LocalKapsulaGlass.current
    NavigationRailItem(
        selected = selected,
        onClick = onClick,
        colors = if (transparentChrome) {
            NavigationRailItemDefaults.colors(
                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                selectedTextColor = MaterialTheme.colorScheme.primary,
                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
            )
        } else {
            NavigationRailItemDefaults.colors()
        },
        icon = { Icon(imageVector = item.icon, contentDescription = null) },
        modifier = Modifier.fillMaxWidth(),
        label = { Text(text = item.label, textAlign = TextAlign.Center) },
    )
}

@Composable
private fun appNavItems(): List<NavItem> =
    listOf(
        NavItem(stringResource(R.string.nav_home), Icons.Filled.Home),
        NavItem(stringResource(R.string.nav_island), Icons.Filled.Smartphone),
        NavItem(stringResource(R.string.nav_behavior), Icons.Filled.Gesture),
        NavItem(stringResource(R.string.nav_settings), Icons.Filled.Settings),
    )
