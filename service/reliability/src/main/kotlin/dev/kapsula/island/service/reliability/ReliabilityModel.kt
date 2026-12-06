package dev.kapsula.island.service.reliability

import android.content.Context
import androidx.annotation.StringRes

enum class IslandServiceStatus {
    DISABLED,
    NEEDS_PERMISSION,
    CONNECTING,
    RUNNING,
    NOT_RESPONDING,
}

/** Одна запись о смерти процесса из `ActivityManager.getHistoricalProcessExitReasons`. */
data class ProcessExit(
    val atMs: Long,
    val reasonCode: Int,
    val label: String,
    /** Неожиданное закрытие: система или падение, но не действие пользователя. */
    val unexpected: Boolean,
)

/** Снимок фактического состояния для «Центра надёжности» (06 §3.5). */
data class ReliabilitySnapshot(
    val status: IslandServiceStatus,
    val accessibilityEnabled: Boolean,
    val keepAliveRunning: Boolean,
    val heartbeatAgeMs: Long?,
    val starts24h: Int,
    val exits: List<ProcessExit>,
) {
    val unexpectedExits24h: Int get() = exits.count(ProcessExit::unexpected)
}

/**
 * Чистая логика надёжности: отделена от Android, чтобы проверяться юнит-тестами
 * без устройства (10 §5: «ReliabilityCenter (сравнение желаемого/фактического)»).
 */
object ReliabilityMath {

    internal const val CONNECTION_GRACE_MS: Long = 30_000L

    fun shouldKeepAlive(islandEnabled: Boolean, accessibilityEnabled: Boolean): Boolean =
        islandEnabled && accessibilityEnabled

    fun islandStatus(
        islandEnabled: Boolean,
        accessibilityEnabled: Boolean,
        heartbeatAgeMs: Long?,
        processAgeMs: Long,
    ): IslandServiceStatus =
        when {
            !islandEnabled -> IslandServiceStatus.DISABLED
            !accessibilityEnabled -> IslandServiceStatus.NEEDS_PERMISSION
            heartbeatAgeMs != null && heartbeatAgeMs <= HeartbeatRecorder.STALE_WINDOW_MS -> IslandServiceStatus.RUNNING
            heartbeatAgeMs == null && processAgeMs < CONNECTION_GRACE_MS -> IslandServiceStatus.CONNECTING
            else -> IslandServiceStatus.NOT_RESPONDING
        }

    internal fun isWithinDay(timestampMs: Long, nowMs: Long): Boolean = nowMs - timestampMs in 0..DAY_MS

    const val DAY_MS: Long = 24 * 60 * 60 * 1000L
}

/**
 * Коды причин смерти процесса (`ApplicationExitInfo`). Значения зафиксированы в API
 * Android и не меняются; собственные константы нужны, чтобы логику можно было
 * проверять юнит-тестами без Android-рантайма.
 */
object ExitReasons {
    const val UNKNOWN = 0
    const val EXIT_SELF = 1
    const val SIGNALED = 2
    const val LOW_MEMORY = 3
    const val CRASH = 4
    const val CRASH_NATIVE = 5
    const val ANR = 6
    const val INITIALIZATION_FAILURE = 7
    const val PERMISSION_CHANGE = 8
    const val EXCESSIVE_RESOURCE_USAGE = 9
    const val USER_REQUESTED = 10
    const val USER_STOPPED = 11
    const val DEPENDENCY_DIED = 12
    const val OTHER = 13
    const val FREEZER = 14
    const val PACKAGE_STATE_CHANGE = 15
    const val PACKAGE_UPDATED = 16

    /** Неожиданные причины: падения, ANR, нехватка памяти, «убит системой». */
    fun isUnexpected(code: Int): Boolean =
        when (code) {
            USER_REQUESTED, USER_STOPPED, EXIT_SELF, PACKAGE_UPDATED, PACKAGE_STATE_CHANGE, PERMISSION_CHANGE, OTHER ->
                false
            else -> true
        }

    /** Подпись для журнала «Центра надёжности» на языке интерфейса. */
    fun label(context: Context, code: Int): String =
        exitLabelRes(code)?.let { res -> context.getString(res) }
            ?: context.getString(R.string.reliability_exit_unknown_code, code)

    @StringRes
    private fun exitLabelRes(code: Int): Int? = RES_IDS[code]

    /**
     * Фолбэк без ресурсов: нужен юнит-тестам чистой логики, где нет `Context`.
     * В интерфейсе используйте [label] с контекстом — он переводится.
     */
    @Deprecated("Подпись должна быть переводимой: используйте label(context, code)")
    fun label(code: Int): String = LABELS[code] ?: "Код причины $code"

    /** Соответствие «код причины → строка»; перевод — в `values-ru`. */
    private val RES_IDS: Map<Int, Int> =
        mapOf(
            UNKNOWN to R.string.reliability_exit_unknown,
            EXIT_SELF to R.string.reliability_exit_exit_self,
            SIGNALED to R.string.reliability_exit_signaled,
            LOW_MEMORY to R.string.reliability_exit_low_memory,
            CRASH to R.string.reliability_exit_crash,
            CRASH_NATIVE to R.string.reliability_exit_crash_native,
            ANR to R.string.reliability_exit_anr,
            INITIALIZATION_FAILURE to R.string.reliability_exit_initialization_failure,
            PERMISSION_CHANGE to R.string.reliability_exit_permission_change,
            EXCESSIVE_RESOURCE_USAGE to R.string.reliability_exit_excessive_resource_usage,
            USER_REQUESTED to R.string.reliability_exit_user_requested,
            USER_STOPPED to R.string.reliability_exit_user_stopped,
            DEPENDENCY_DIED to R.string.reliability_exit_dependency_died,
            OTHER to R.string.reliability_exit_other,
            FREEZER to R.string.reliability_exit_freezer,
            PACKAGE_STATE_CHANGE to R.string.reliability_exit_package_state_change,
            PACKAGE_UPDATED to R.string.reliability_exit_package_updated,
        )

    private val LABELS: Map<Int, String> =
        mapOf(
            UNKNOWN to "Неизвестная причина",
            EXIT_SELF to "Приложение завершилось само",
            SIGNALED to "Остановлено сигналом системы",
            LOW_MEMORY to "Не хватило памяти",
            CRASH to "Падение приложения",
            CRASH_NATIVE to "Падение нативного кода",
            ANR to "Приложение не отвечало",
            INITIALIZATION_FAILURE to "Ошибка запуска",
            PERMISSION_CHANGE to "Изменены разрешения",
            EXCESSIVE_RESOURCE_USAGE to "Слишком много ресурсов",
            USER_REQUESTED to "Закрыто пользователем",
            USER_STOPPED to "Остановлено пользователем",
            DEPENDENCY_DIED to "Остановлена зависимость",
            OTHER to "Другая причина",
            FREEZER to "Заморожено системой",
            PACKAGE_STATE_CHANGE to "Изменено состояние пакета",
            PACKAGE_UPDATED to "Приложение обновлено",
        )

}
