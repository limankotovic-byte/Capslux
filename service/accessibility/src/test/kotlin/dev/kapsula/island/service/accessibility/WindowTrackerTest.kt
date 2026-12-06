package dev.kapsula.island.service.accessibility

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class WindowTrackerTest {

    @Test
    fun `пустой трекер не знает переднего плана`() {
        assertNull(WindowTracker().foregroundPackage())
    }

    @Test
    fun `событие без пакета игнорируется`() {
        val tracker = WindowTracker()
        tracker.onWindowChanged(windowId = 1, packageName = null)

        assertNull(tracker.foregroundPackage())
        assertEquals(0, tracker.size())
    }

    @Test
    fun `передний план - самый свежий пакет`() {
        val tracker = WindowTracker()
        tracker.onWindowChanged(1, "com.launcher")
        tracker.onWindowChanged(2, "com.browser")
        tracker.onWindowChanged(3, "com.chat")

        assertEquals("com.chat", tracker.foregroundPackage())

        // Возврат в предыдущее окно делает его самым свежим.
        tracker.onWindowChanged(1, "com.launcher")
        assertEquals("com.launcher", tracker.foregroundPackage())
    }

    @Test
    fun `LRU удерживает не больше 64 записей`() {
        val tracker = WindowTracker()
        repeat(WINDOWS_TOTAL) { index ->
            tracker.onWindowChanged(index, "pkg$index")
        }

        assertEquals(64, tracker.size())
        // Самое свежее из оставшихся — последнее добавленное.
        assertEquals("pkg${WINDOWS_TOTAL - 1}", tracker.foregroundPackage())
        // Самое старое вытеснено.
        tracker.onWindowRemoved(WINDOWS_TOTAL - 1)
        assertEquals("pkg${WINDOWS_TOTAL - 2}", tracker.foregroundPackage())
    }

    @Test
    fun `обновление окна обновляет его позицию в LRU`() {
        val tracker = WindowTracker()
        tracker.onWindowChanged(0, "pkg0")
        repeat(63) { index -> tracker.onWindowChanged(index + 1, "pkg${index + 1}") }
        // Окно 0 снова активное — вытесниться должно окно 1.
        tracker.onWindowChanged(0, "pkg0")
        tracker.onWindowChanged(64, "pkg64")

        assertEquals(64, tracker.size())
        assertTrue(tracker.foregroundPackage() == "pkg64")

        tracker.onWindowRemoved(64)
        assertEquals("pkg0", tracker.foregroundPackage())
    }

    private companion object {
        const val WINDOWS_TOTAL = 70
    }
}
