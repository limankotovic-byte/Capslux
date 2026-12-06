package dev.kapsula.island.core.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import dev.kapsula.island.core.ui.R

/**
 * Локализованные слова для подписей скринридера (02 §10).
 *
 * Сама сборка фраз живёт в [AccessibilityText] без Compose и Android, а здесь —
 * только выбор строк из ресурсов, поэтому подписи следуют языку интерфейса.
 */

/** Описание живого превью острова: состояние и содержимое капсулы. */
@Composable
fun islandPreviewLabel(
    title: String,
    subtitle: String?,
    value: String?,
    expanded: Boolean,
): String {
    val state =
        stringResource(
            if (expanded) R.string.core_a11y_preview_expanded else R.string.core_a11y_preview_collapsed,
        )
    return AccessibilityText.islandPreview(state, title, subtitle, value)
}

/** Свотч акцента без текста на экране — нумеруем, чтобы он был различим на слух. */
@Composable
fun accentSwatchLabel(
    index: Int,
    total: Int,
): String = stringResource(R.string.core_a11y_accent, index + 1, total)

/** Состояние раскрываемой группы (аккордеона) словами. */
@Composable
fun expandedStateLabel(expanded: Boolean): String =
    stringResource(if (expanded) R.string.core_a11y_expanded else R.string.core_a11y_collapsed)
