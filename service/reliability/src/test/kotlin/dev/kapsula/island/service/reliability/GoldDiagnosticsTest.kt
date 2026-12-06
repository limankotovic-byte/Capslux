package dev.kapsula.island.service.reliability

import dev.kapsula.island.core.common.log.CameraDiagnosticGeometry
import dev.kapsula.island.core.common.log.DiagnosticEvent
import dev.kapsula.island.core.common.log.LogEntry
import dev.kapsula.island.core.common.log.LogLevel
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class GoldDiagnosticsTest {
    @Test
    fun `report uses only fixed fields and excludes private journal contents`() {
        val diagnostics = GoldDiagnosticSnapshot(33, "1.2.3", mapOf(
            DiagnosticCheck.SYSTEM_GLASS to CheckState.LIMITED,
        ), mapOf(DiagnosticEvent.GLASS_WINDOW_REJECTED to 2),
            CameraDiagnosticGeometry(1080, 2400, 10, 12, 40, 40, 30, 32, 40, true, false))
        val reliability = ReliabilitySnapshot(IslandServiceStatus.RUNNING, true, true, 200L, 1,
            listOf(ProcessExit(123456789L, 4, "private exit description", true)))
        val entries = listOf(LogEntry(987654321L, LogLevel.ERROR, "private tag",
            "message from user, SSID, MAC, /storage/private", IllegalStateException("private exception")))
        val report = GoldDiagnostics.report(diagnostics, reliability, entries)
        assertTrue(report.contains("event_GLASS_WINDOW_REJECTED=2"))
        assertTrue(report.contains("exit_reason_4=1"))
        assertTrue(report.contains("log_ERROR_count=1"))
        assertTrue(report.contains("service_status=RUNNING"))
        assertFalse(DiagnosticCheck.entries.any { it.name == "BLUETOOTH" })
        assertFalse(report.contains("check_BLUETOOTH="))
        assertTrue(report.contains("screen_px=1080x2400"))
        assertTrue(report.contains("camera_center_px=30,32"))
        assertTrue(report.contains("capsule_bounds_px=10,12,40,40"))
        listOf("private", "SSID", "MAC", "123456789", "987654321").forEach {
            assertFalse(report.contains(it), it)
        }
    }
}
