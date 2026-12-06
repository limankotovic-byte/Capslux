package dev.kapsula.island.service.reliability

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Проверка чистой логики надёжности (06 §3.5, R-01…R-05). */
class ReliabilityCenterTest {

    @Test
    fun `foreground-сервис нужен только когда остров и служба включены`() {
        assertTrue(ReliabilityMath.shouldKeepAlive(islandEnabled = true, accessibilityEnabled = true))
        assertFalse(ReliabilityMath.shouldKeepAlive(islandEnabled = true, accessibilityEnabled = false))
        assertFalse(ReliabilityMath.shouldKeepAlive(islandEnabled = false, accessibilityEnabled = true))
    }

    @Test
    fun `отметка свежая в пределах окна и устаревает после него`() {
        val window = HeartbeatRecorder.STALE_WINDOW_MS

        assertEquals(IslandServiceStatus.RUNNING, ReliabilityMath.islandStatus(true, true, window, window))
        assertEquals(
            IslandServiceStatus.NOT_RESPONDING,
            ReliabilityMath.islandStatus(true, true, window + 1, window + 1),
        )
    }

    @Test
    fun `выключенный остров и отозванное разрешение не считаются сбоем`() {
        assertEquals(IslandServiceStatus.DISABLED, ReliabilityMath.islandStatus(false, true, null, 180_000L))
        assertEquals(IslandServiceStatus.NEEDS_PERMISSION, ReliabilityMath.islandStatus(true, false, 0L, 180_000L))
    }

    @Test
    fun `после запуска процесса даём Android подключить службу`() {
        val grace = ReliabilityMath.CONNECTION_GRACE_MS

        assertEquals(IslandServiceStatus.CONNECTING, ReliabilityMath.islandStatus(true, true, null, grace - 1))
        assertEquals(IslandServiceStatus.NOT_RESPONDING, ReliabilityMath.islandStatus(true, true, null, grace))
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `отметка обновляется без событий окон и сбрасывается при отключении`() = runTest {
        val heartbeat = Heartbeat { testScheduler.currentTime }
        assertNull(heartbeat.ageMs())

        val session = backgroundScope.launch { heartbeat.recordUntilCancelled() }
        runCurrent()
        assertEquals(0L, heartbeat.ageMs())
        advanceTimeBy(HeartbeatRecorder.STALE_WINDOW_MS + HeartbeatRecorder.INTERVAL_MS + 5)
        runCurrent()
        assertEquals(5L, heartbeat.ageMs())

        session.cancelAndJoin()
        assertNull(heartbeat.ageMs())

        val reconnected = backgroundScope.launch { heartbeat.recordUntilCancelled() }
        runCurrent()
        assertEquals(0L, heartbeat.ageMs())
        reconnected.cancelAndJoin()
        assertNull(heartbeat.ageMs())
    }

    @Test
    fun `падения и ANR неожиданны, действия пользователя — нет`() {
        assertTrue(ExitReasons.isUnexpected(ExitReasons.CRASH))
        assertTrue(ExitReasons.isUnexpected(ExitReasons.ANR))
        assertTrue(ExitReasons.isUnexpected(ExitReasons.LOW_MEMORY))
        assertFalse(ExitReasons.isUnexpected(ExitReasons.USER_REQUESTED))
        assertFalse(ExitReasons.isUnexpected(ExitReasons.USER_STOPPED))
        assertFalse(ExitReasons.isUnexpected(ExitReasons.EXIT_SELF))
        assertFalse(ExitReasons.isUnexpected(ExitReasons.PACKAGE_UPDATED))
    }

    @Test
    fun `каждая известная причина имеет понятную подпись`() {
        val known =
            listOf(
                ExitReasons.UNKNOWN,
                ExitReasons.SIGNALED,
                ExitReasons.LOW_MEMORY,
                ExitReasons.CRASH,
                ExitReasons.CRASH_NATIVE,
                ExitReasons.ANR,
                ExitReasons.USER_REQUESTED,
                ExitReasons.PACKAGE_UPDATED,
            )

        known.forEach { code ->
            val label = ExitReasons.label(code)
            assertTrue(label.isNotBlank())
            assertFalse(label == "Код причины $code", "причина $code осталась без подписи")
        }
    }

    @Test
    fun `граница последних суток применяется отдельно к каждой записи`() {
        val now = 5 * ReliabilityMath.DAY_MS

        assertTrue(ReliabilityMath.isWithinDay(now, now))
        assertTrue(ReliabilityMath.isWithinDay(now - ReliabilityMath.DAY_MS, now))
        assertFalse(ReliabilityMath.isWithinDay(now - ReliabilityMath.DAY_MS - 1, now))
        assertFalse(ReliabilityMath.isWithinDay(now + 1, now))
    }
}
