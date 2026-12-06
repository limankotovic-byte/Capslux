package dev.kapsula.island.core.ui.components

/**
 * Подписи для скринридера (02 §10): у каждого интерактивного элемента есть понятное
 * описание, а визуальные состояния проговариваются словами.
 *
 * Функции чистые (без Compose и Android), поэтому их можно проверить юнит-тестами
 * и переиспользовать в разных компонентах без дублирования формулировок.
 * Зависящие от языка слова приходят параметром из [AccessibilityLabels].
 */
object AccessibilityText {

    /** Описание живого превью острова: состояние и содержимое капсулы. */
    fun islandPreview(
        stateLabel: String,
        title: String,
        subtitle: String?,
        value: String?,
    ): String {
        val content =
            listOfNotNull(
                title.trim().takeIf { it.isNotBlank() },
                subtitle?.trim()?.takeIf { it.isNotBlank() },
            ).distinct()
        val spokenValue =
            value?.trim()?.takeIf { it.isNotBlank() }?.takeUnless { candidate ->
                content.any { it == candidate || it.endsWith(" $candidate") }
            }
        return (listOf(stateLabel) + content + listOfNotNull(spokenValue)).joinToString(". ")
    }

    /** Действие кнопки шага вместе с настройкой, к которой оно относится. */
    fun stepAction(
        action: String,
        subject: String?,
    ): String = if (subject.isNullOrBlank()) action else "$action: $subject"

    /** Превью жеста: какой жест и какое действие ему назначено. */
    fun gesture(
        gestureLabel: String,
        actionTitle: String,
    ): String = "$gestureLabel: $actionTitle"
}
