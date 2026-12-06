@file:Suppress("UNUSED_PARAMETER", "MatchingDeclarationName")

package dev.kapsula.island.core.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Совместимость с прежним оптическим движком.
 *
 * Живой линзы больше нет: раскладка и навигация рисуются обычными Compose-слоями.
 * Объявления оставлены, чтобы не менять точки вызова и сохранённые настройки.
 * Функции, возвращающие константу, — часть этого совместимого API, а не логика.
 */
@Suppress("FunctionOnlyReturningConstant")
internal class LegacyLens private constructor()

/** Живая линза отключена: навигация всегда использует обычную раскладку. */
@Suppress("FunctionOnlyReturningConstant")
@Composable
fun liquidNavigationAvailable(): Boolean = false

@Composable
fun Modifier.liquidNavigationSource(): Modifier = this

@Composable
fun LiquidNavigationScope(content: @Composable () -> Unit) = content()

@Suppress("FunctionOnlyReturningConstant")
@Composable
internal fun rememberLiquidControlState(): LegacyLens? = null

internal fun Modifier.liquidControlSource(state: LegacyLens?): Modifier = this

@Composable
internal fun LiquidControlLens(state: LegacyLens?, content: @Composable () -> Unit) = content()
