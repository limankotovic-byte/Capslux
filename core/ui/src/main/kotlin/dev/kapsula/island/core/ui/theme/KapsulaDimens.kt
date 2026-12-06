package dev.kapsula.island.core.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Геометрия и отступы из 08 §4: сетка 4 dp, боковые поля 20 dp,
 * вертикальный ритм 8 dp.
 */
@Immutable
data class KapsulaDimens(
    val pageMargin: Dp = 20.dp,
    val cardRadius: Dp = 20.dp,
    val cardRadiusSmall: Dp = 12.dp,
    val cardPadding: Dp = 16.dp,
    val headerHeight: Dp = 84.dp,
    val navHeight: Dp = 64.dp,
    val navPillHeight: Dp = 56.dp,
    val fabSize: Dp = 56.dp,
    val navIconSize: Dp = 22.dp,
    val rowMinHeight: Dp = 72.dp,
    val iconTile: Dp = 40.dp,
    val itemSpacing: Dp = 8.dp,
    val sectionSpacing: Dp = 28.dp,
    /** Отступ снизу, чтобы последняя строка не уходила под плавающую навигацию (02 §2). */
    val contentBottomPadding: Dp = 104.dp,
)

val LocalKapsulaDimens = staticCompositionLocalOf { KapsulaDimens() }
