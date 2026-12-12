package dev.kapsula.island.core.model

/**
 * Обновление настроек одним атомарным преобразованием (06 §4).
 * UI не пишет поля напрямую: он просит применить изменение к текущему значению,
 * поэтому параллельные правки разных экранов не затирают друг друга.
 */
interface SettingsUpdater {
    suspend fun commit(transform: (KapsulaSettings) -> KapsulaSettings): KapsulaSettings

    fun update(transform: (KapsulaSettings) -> KapsulaSettings)
}
