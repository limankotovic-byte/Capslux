package dev.kapsula.island.feature.island

/** Приложение с иконкой в лаунчере: показывается в списке «скрывать в выбранных». */
data class AppEntry(
    val label: String,
    val packageName: String,
)
