package dev.kapsula.island.core.common.log

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class SafeDiagnosticsTest {
    @Test
    fun `private text and exception are not exposed by the log summary`() {
        val entries =
            listOf(
                LogEntry(123L, LogLevel.WARN, "private-tag", "private-message", IllegalStateException("secret")),
                LogEntry(456L, LogLevel.WARN, "other", "other message"),
                LogEntry(789L, LogLevel.ERROR, "private", "private"),
            )
        val summary = SafeLogSummary.countByLevel(entries)
        assertEquals(mapOf(LogLevel.DEBUG to 0, LogLevel.INFO to 0, LogLevel.WARN to 2, LogLevel.ERROR to 1), summary)
    }
}
