package dev.kapsula.island.service.listener

import android.app.Notification
import android.os.SystemClock
import dev.kapsula.island.core.model.NotificationCommand
import dev.kapsula.island.core.model.OngoingClock
import dev.kapsula.island.core.model.OngoingClockMode
import dev.kapsula.island.core.model.OngoingClockText

/** Read actual Android chronometer extras; never invent a stopwatch start or timer deadline. */
internal object OngoingClockReader {
    fun read(
        notification: Notification,
        mode: OngoingClockMode,
        commands: Set<NotificationCommand> = NotificationActionExecutor.available(notification, mode),
    ): OngoingClock {
        val extras = notification.extras
        val usesChronometer = extras?.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER, false) == true
        val countsDown = extras?.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN, false) == true
        val wallNow = System.currentTimeMillis()
        val observed = SystemClock.elapsedRealtime()
        val whenMs = notification.`when`
        val paused = NotificationCommand.RESUME in commands && NotificationCommand.PAUSE !in commands
        val trustedChronometer = !paused && usesChronometer && whenMs > 0L &&
            (mode == OngoingClockMode.COUNTDOWN) == countsDown
        val time = if (trustedChronometer) {
            when (mode) {
                OngoingClockMode.COUNTDOWN -> (whenMs - wallNow).coerceAtLeast(0L)
                OngoingClockMode.STOPWATCH -> (wallNow - whenMs).coerceAtLeast(0L)
            }
        } else {
            val label = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
            OngoingClockText.parse(label)
                ?: OngoingClockText.parse(extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty())
                ?: OngoingClockText.parse(extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty())
        }
        return OngoingClock(
            mode = mode,
            sampleTimeMs = time,
            sampledAtElapsedRealtimeMs = observed,
            running = trustedChronometer || (!paused && time != null && NotificationCommand.PAUSE in commands),
        )
    }
}
