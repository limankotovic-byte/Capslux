package dev.kapsula.island.core.common.log

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class RingBufferLoggerTest {
    private var now: Long = 0
    private val logger = RingBufferLogger(capacity = 4, clock = { ++now })

    @Test
    fun `буфер хранит последние записи в хронологическом порядке`() {
        repeat(6) { i -> logger.i("t", "msg-$i") }

        val entries = logger.entries()

        assertEquals(4, entries.size)
        assertEquals(listOf("msg-2", "msg-3", "msg-4", "msg-5"), entries.map { it.message })
        assertTrue(entries.zipWithNext().all { (a, b) -> a.timestampMs < b.timestampMs })
    }

    @Test
    fun `recent возвращает не больше запрошенного`() {
        repeat(3) { i -> logger.w("t", "msg-$i") }

        assertEquals(2, logger.recent(2).size)
        assertEquals(3, logger.recent(10).size)
        assertEquals(0, logger.recent(0).size)
    }

    @Test
    fun `ошибка сохраняется в записи`() {
        val error = IllegalStateException("boom")

        logger.e("t", "упало", error)

        assertSame(error, logger.entries().single().error)
    }

    @Test
    fun `clear опустошает буфер`() {
        logger.i("t", "msg")

        logger.clear()

        assertTrue(logger.entries().isEmpty())
    }

    @Test
    fun `параллельная запись не теряет и не ломает буфер`() {
        val threads = 4
        val perThread = 500
        val executor = Executors.newFixedThreadPool(threads)
        val start = CountDownLatch(1)
        val done = CountDownLatch(threads)

        repeat(threads) {
            executor.submit {
                start.await()
                repeat(perThread) { i -> logger.d("t", "x-$i") }
                done.countDown()
            }
        }
        start.countDown()
        assertTrue(done.await(10, TimeUnit.SECONDS), "потоки не завершились вовремя")
        executor.shutdown()

        val entries = logger.entries()
        assertEquals(4, entries.size) // буфер заполнен до ёмкости, без дубликатов-«дыр»
        assertTrue(entries.all { it.message.startsWith("x-") })
    }

    @Test
    fun releaseLoggerRedactsBeforeStoringAndForwarding() {
        val forwarded = mutableListOf<LogEntry>()
        val safe = RingBufferLogger(sink = { forwarded.add(it) }, redact = true)
        safe.w("Events", "private", IllegalArgumentException("private"))
        assertEquals("IllegalArgumentException", forwarded.single().message)
        assertEquals(null, forwarded.single().error)
        assertEquals(forwarded, safe.entries())
    }
}
