package dev.kapsula.island.ui

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.kapsula.island.core.ui.Routes
import dev.kapsula.island.core.ui.components.CoralBackdrop
import dev.kapsula.island.core.ui.components.DualToneBackdrop
import dev.kapsula.island.core.ui.components.NeonBackdrop
import dev.kapsula.island.core.ui.components.OpticalGlassBackdrop
import dev.kapsula.island.core.ui.theme.LocalDualToneTheme
import dev.kapsula.island.core.ui.theme.LocalKapsulaCoral
import dev.kapsula.island.core.ui.theme.LocalKapsulaGlass
import dev.kapsula.island.core.ui.theme.LocalKapsulaNeon

/**
 * Тематический фон под содержимым: одна точка выбора для онбординга и оболочки.
 *
 * Порядок важен: оптическое стекло перекрывает остальные темы, затем идёт
 * двойная палитра, затем коралл и неон. Классика фона не рисует.
 */
@Composable
internal fun ThemedBackdrop(modifier: Modifier = Modifier) {
    when {
        LocalKapsulaGlass.current -> OpticalGlassBackdrop(modifier)
        LocalDualToneTheme.current != null -> DualToneBackdrop(modifier)
        LocalKapsulaCoral.current -> CoralBackdrop(modifier)
        LocalKapsulaNeon.current -> NeonBackdrop(modifier)
    }
}

/** Направление перехода: вкладки идут по порядку, подэкраны въезжают справа. */
internal fun pageDirection(initial: AppPage, target: AppPage): Int = when {
    target.tab != initial.tab -> if (target.tab > initial.tab) 1 else -1
    initial.route == Routes.CAMERA_HALO_APPS && target.route == Routes.CAMERA_HALO -> -1
    target.route == null -> -1
    else -> 1
}

/** Переход страницы: квантовые темы едут быстрее и короче, классика пружинит. */
internal fun pageTransition(quantum: Boolean, direction: Int): ContentTransform {
    val enter = slideInHorizontally(
        animationSpec = if (quantum) tween(TWEEN_ENTER_MS) else spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
    ) { it / (if (quantum) QUANTUM_ENTER_DIVISOR else CLASSIC_ENTER_DIVISOR) * direction } +
        fadeIn(tween(if (quantum) QUANTUM_FADE_IN_MS else CLASSIC_FADE_IN_MS))
    val exit = slideOutHorizontally(tween(if (quantum) QUANTUM_EXIT_MS else CLASSIC_EXIT_MS)) {
        -it / (if (quantum) QUANTUM_EXIT_DIVISOR else CLASSIC_EXIT_DIVISOR) * direction
    } + fadeOut(tween(if (quantum) QUANTUM_FADE_OUT_MS else CLASSIC_FADE_OUT_MS))
    return enter togetherWith exit
}

private const val TWEEN_ENTER_MS = 280
private const val QUANTUM_FADE_IN_MS = 240
private const val QUANTUM_EXIT_MS = 220
private const val QUANTUM_FADE_OUT_MS = 180
private const val CLASSIC_FADE_IN_MS = 180
private const val CLASSIC_EXIT_MS = 160
private const val CLASSIC_FADE_OUT_MS = 140
private const val QUANTUM_ENTER_DIVISOR = 12
private const val CLASSIC_ENTER_DIVISOR = 7
private const val QUANTUM_EXIT_DIVISOR = 18
private const val CLASSIC_EXIT_DIVISOR = 12
