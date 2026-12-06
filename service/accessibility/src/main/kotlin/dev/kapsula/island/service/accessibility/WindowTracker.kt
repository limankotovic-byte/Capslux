package dev.kapsula.island.service.accessibility

/**
 * LRU-карта windowId → packageName на 64 записи (04 §5.1): по переднему окну
 * решается, показывать ли остров; содержимое экрана не читается.
 * Все обращения синхронизированы — события приходят с binder-потока.
 */
class WindowTracker(private val maxEntries: Int = MAX_ENTRIES) {

    private val windows = object : LinkedHashMap<Int, String>(INITIAL_CAPACITY, LOAD_FACTOR, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, String>): Boolean =
            size > maxEntries
    }

    /** Событие окна: создаёт/обновляет запись и делает её самой «свежей». */
    fun onWindowChanged(windowId: Int, packageName: String?) {
        if (packageName == null) return
        synchronized(windows) { windows[windowId] = packageName }
    }

    fun onWindowRemoved(windowId: Int) {
        synchronized(windows) { windows.remove(windowId) }
    }

    /** Пакет самого свежего окна — кандидат на «передний план». */
    fun foregroundPackage(): String? =
        synchronized(windows) { windows.entries.lastOrNull()?.value }

    fun size(): Int = synchronized(windows) { windows.size }

    private companion object {
        const val MAX_ENTRIES = 64
        const val INITIAL_CAPACITY = 16
        const val LOAD_FACTOR = 0.75f
    }
}
