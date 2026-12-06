package dev.kapsula.island.ui

import dev.kapsula.island.core.ui.Routes

/**
 * Куда вернёт системная кнопка «Назад» с текущего подэкрана.
 *
 * Возвращает пару «маршрут к аргументу» либо null, если возврата нет и
 * приложение должно закрыться. Вынесено из composable: правило навигации
 * проще читать и тестировать отдельно от разметки.
 */
internal fun parentRoute(route: String?, arg: String?): Pair<String, String?>? = when (route) {
    Routes.CAMERA_HALO_APPS -> Routes.CAMERA_HALO to HALO_BEHAVIOR_ARG
    Routes.RULE_EDITOR ->
        Routes.RULES to arg?.substringBefore(':')?.takeIf { it.isNotBlank() }
    Routes.RULES, Routes.WIDGETS ->
        if (arg != null) Routes.ACTION_PICKER to arg else null
    else -> null
}

/** Аргумент поведения Halo: экран приложений возвращается к нему. */
internal const val HALO_BEHAVIOR_ARG = "behavior"
