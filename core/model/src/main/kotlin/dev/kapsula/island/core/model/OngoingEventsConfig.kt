package dev.kapsula.island.core.model

import kotlinx.serialization.Serializable

/** User-owned live notification categories. Transfers and media keep their dedicated sources. */
@Serializable
data class OngoingEventsConfig(
    val enabled: Boolean = true,
    val navigation: Boolean = true,
    val calls: Boolean = true,
    val timers: Boolean = true,
    val other: Boolean = false,
    /** Optional accent for all live activity cards. Null = theme/default. */
    val accentColorArgb: Long? = null,
) {
    fun allows(kind: OngoingKind): Boolean =
        enabled &&
            when (kind) {
                OngoingKind.NAVIGATION -> navigation
                OngoingKind.CALL -> calls
                OngoingKind.TIMER -> timers
                OngoingKind.OTHER -> other
            }
}

enum class OngoingKind { NAVIGATION, CALL, TIMER, OTHER }

/**
 * A conservative classifier: avoid turning an unrelated ongoing notification
 * into "navigation" or "timer". Unknown ongoing tasks stay in OTHER (opt-in).
 */
object OngoingClassifier {
    private val clockPackages =
        setOf(
            "com.google.android.deskclock",
            "com.android.deskclock",
            "com.coloros.alarmclock",
            "com.oplus.alarmclock",
            "com.realme.alarmclock",
            "com.heytap.alarmclock",
            "com.oppo.alarmclock",
            "com.miui.deskclock",
            "com.sec.android.app.clockpackage",
            "com.miui.clock",
            "com.android.clock",
            "com.google.android.apps.clock",
        )

    fun isClockPackage(packageName: String): Boolean = packageName in clockPackages

    private val stopwatchWords = listOf("stopwatch", "секундомер", "секундомір", "хронометр")
    private val countdownWords =
        listOf(
            "timer",
            "countdown",
            "таймер",
            "отсчёт",
            "отсчет",
            "відлік",
            "зворотний",
        )

    /** Классификация режима часов: таблица сочетаний категорий и подсказок, ветвления только по флагам. */
    @Suppress("CyclomaticComplexMethod")
    fun clockMode(
        packageName: String,
        category: String?,
        title: String,
        text: String,
        isChronometer: Boolean = false,
        countsDown: Boolean = false,
        channelId: String? = null,
    ): OngoingClockMode? {
        val headline = "$title $text ${if (isClockPackage(packageName)) channelId.orEmpty() else ""}".lowercase()
        val stopwatch = stopwatchWords.any(headline::contains)
        val countdown = countdownWords.any(headline::contains)
        val recognised = isClockPackage(packageName)
        return when {
            category == "stopwatch" -> OngoingClockMode.STOPWATCH
            category == "timer" -> OngoingClockMode.COUNTDOWN
            recognised && stopwatch -> OngoingClockMode.STOPWATCH
            recognised && countdown -> OngoingClockMode.COUNTDOWN
            recognised && isChronometer && countsDown -> OngoingClockMode.COUNTDOWN
            recognised && isChronometer && category != "alarm" -> OngoingClockMode.STOPWATCH
            category == "alarm" && isChronometer && countsDown -> OngoingClockMode.COUNTDOWN
            else -> null
        }
    }

    fun classify(
        packageName: String,
        category: String?,
        title: String = "",
        text: String = "",
        isChronometer: Boolean = false,
        countsDown: Boolean = false,
    ): OngoingKind =
        when {
            category == "call" -> OngoingKind.CALL

            category == "navigation" ||
                packageName == "com.google.android.apps.maps" ||
                packageName == "com.waze" ||
                packageName == "net.osmand" ||
                packageName == "net.osmand.plus" -> OngoingKind.NAVIGATION

            clockMode(packageName, category, title, text, isChronometer, countsDown) != null -> OngoingKind.TIMER

            else -> OngoingKind.OTHER
        }
}
