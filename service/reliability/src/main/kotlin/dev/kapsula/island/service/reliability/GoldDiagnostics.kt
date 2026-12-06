package dev.kapsula.island.service.reliability

import android.Manifest
import android.animation.ValueAnimator
import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import android.view.WindowManager
import dev.kapsula.island.core.common.log.CameraDiagnosticGeometry
import dev.kapsula.island.core.common.log.SafeCameraDiagnostics
import dev.kapsula.island.core.common.log.DiagnosticEvent
import dev.kapsula.island.core.common.log.LogEntry
import dev.kapsula.island.core.common.log.SafeDiagnostics
import dev.kapsula.island.core.common.log.SafeLogSummary
import dev.kapsula.island.core.platform.PermissionStatus

enum class DiagnosticCheck {
    NOTIFICATION_ACCESS, NOTIFICATIONS, BATTERY_EXEMPTION,
    SCREENSHOTS, WIFI_LOCATION, POWER_SAVER, ANIMATIONS, SYSTEM_GLASS, LOW_RAM,
}
enum class CheckState { OK, ACTION_NEEDED, LIMITED, UNKNOWN }

data class GoldDiagnosticSnapshot(
    val sdk: Int,
    val appVersion: String,
    val checks: Map<DiagnosticCheck, CheckState>,
    val events: Map<DiagnosticEvent, Int>,
    val camera: CameraDiagnosticGeometry? = null,
)

object GoldDiagnostics {
    private const val VERSION_MAX_CHARS = 40

    fun inspect(context: Context): GoldDiagnosticSnapshot {
        val app = context.applicationContext
        val power = app.getSystemService(PowerManager::class.java)
        val events = SafeDiagnostics.snapshot()
        val checks = linkedMapOf(
            DiagnosticCheck.NOTIFICATION_ACCESS to probe { PermissionStatus.notificationListenerEnabled(app) },
            DiagnosticCheck.NOTIFICATIONS to probe { !PermissionStatus.notificationsRuntimeRequired() ||
                PermissionStatus.notificationsGranted(app) },
            DiagnosticCheck.BATTERY_EXEMPTION to probe { PermissionStatus.batteryOptimizationIgnored(app) },
            DiagnosticCheck.SCREENSHOTS to probe {
                PermissionStatus.runtimeGranted(app, Manifest.permission.READ_MEDIA_IMAGES)
            },
            DiagnosticCheck.WIFI_LOCATION to probe {
                PermissionStatus.runtimeGranted(app, Manifest.permission.ACCESS_FINE_LOCATION)
            },
            DiagnosticCheck.POWER_SAVER to limited { power?.isPowerSaveMode },
            DiagnosticCheck.ANIMATIONS to limited { !ValueAnimator.areAnimatorsEnabled() },
            DiagnosticCheck.SYSTEM_GLASS to limited {
                val enabled = app.getSystemService(WindowManager::class.java)?.isCrossWindowBlurEnabled
                if ((events[DiagnosticEvent.GLASS_WINDOW_REJECTED] ?: 0) > 0 ||
                    (events[DiagnosticEvent.GLASS_RUNTIME_FAILED] ?: 0) > 0 ||
                    power?.isPowerSaveMode == true) true else enabled?.not()
            },
            DiagnosticCheck.LOW_RAM to limited { app.getSystemService(ActivityManager::class.java)?.isLowRamDevice },
        )
        val version = runCatching {
            app.packageManager.getPackageInfo(app.packageName, 0).versionName.orEmpty()
        }.getOrDefault("")
        return GoldDiagnosticSnapshot(Build.VERSION.SDK_INT, version, checks, events, SafeCameraDiagnostics.snapshot())
    }

    private fun probe(read: () -> Boolean): CheckState = runCatching {
        if (read()) CheckState.OK else CheckState.ACTION_NEEDED
    }.getOrDefault(CheckState.UNKNOWN)

    private fun limited(read: () -> Boolean?): CheckState = runCatching {
        when (read()) {
            true -> CheckState.LIMITED
            false -> CheckState.OK
            null -> CheckState.UNKNOWN
        }
    }.getOrDefault(CheckState.UNKNOWN)

    /** Fixed fields, no notification text, device identifier, SSID, path or stack trace. */
    fun report(snapshot: GoldDiagnosticSnapshot, reliability: ReliabilitySnapshot?, entries: List<LogEntry>): String =
        buildString {
            appendLine("Capslux diagnostic report v2")
            appendLine("android_sdk=${snapshot.sdk}")
            val version = snapshot.appVersion.take(VERSION_MAX_CHARS).filter { it.isLetterOrDigit() || it in ".-+" }
            appendLine("app_version=$version")
            appendLine("service_status=${reliability?.status?.name ?: "UNKNOWN"}")
            reliability?.let {
                appendLine("keep_alive=${it.keepAliveRunning}")
                appendLine("starts_24h=${it.starts24h}")
                appendLine("unexpected_exits_24h=${it.unexpectedExits24h}")
                it.exits.groupingBy { exit -> exit.reasonCode }.eachCount().toSortedMap().forEach { (code, count) ->
                    appendLine("exit_reason_$code=$count")
                }
            }
            snapshot.camera?.let { camera ->
                appendLine("screen_px=${camera.screenWidth}x${camera.screenHeight}")
                appendLine(
                    "capsule_bounds_px=${camera.capsuleLeft},${camera.capsuleTop}," +
                        "${camera.capsuleWidth},${camera.capsuleHeight}",
                )
                appendLine("camera_center_px=${camera.cameraCenterX},${camera.cameraCenterY}")
                appendLine("camera_diameter_px=${camera.cameraDiameter}")
                appendLine("camera_anchor=${camera.hasCameraAnchor}")
                appendLine("waterdrop=${camera.waterdrop}")
            }
            snapshot.checks.forEach { (check, state) -> appendLine("check_${check.name}=${state.name}") }
            DiagnosticEvent.entries.forEach { event ->
                appendLine("event_${event.name}=${snapshot.events[event] ?: 0}")
            }
            SafeLogSummary.countByLevel(entries).forEach { (level, count) ->
                appendLine("log_${level.name}_count=$count")
            }
        }
}
