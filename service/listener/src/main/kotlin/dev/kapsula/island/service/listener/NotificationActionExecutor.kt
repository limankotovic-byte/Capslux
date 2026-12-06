package dev.kapsula.island.service.listener

import android.app.KeyguardManager
import android.app.Notification
import android.content.Context
import android.service.notification.StatusBarNotification
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import dev.kapsula.island.core.model.NotificationCommand
import dev.kapsula.island.core.model.OngoingClockMode
import java.util.Locale
import java.util.WeakHashMap

/** Action availability is derived from actual notification PendingIntents. */
internal object NotificationActionExecutor {
    fun available(
        notification: Notification,
        clockMode: OngoingClockMode? = null,
        context: Context? = null,
    ): Set<NotificationCommand> = buildSet {
        if (notification.contentIntent != null) add(NotificationCommand.OPEN)
        notification.actions.orEmpty().forEach { action ->
            if (action.actionIntent != null) commandOf(action, clockMode)?.let(::add)
        }
        if (clockMode != null && context != null) {
            addAll(clockViewCommands.getOrPut(notification) {
                clockViews(context, notification, clockMode).keys.toSet()
            })
        }
    }

    // Cache command names only, not inflated views or a service context.
    private val clockViewCommands = WeakHashMap<Notification, Set<NotificationCommand>>()

    /**
     * OEM Clock may expose controls inside custom RemoteViews instead of
     * Notification.actions. Inflate the provider's view offscreen through the
     * public API. Only explicitly labeled, clickable clock controls qualify.
     */
    @Suppress("DEPRECATION")
    private fun clockViews(
        context: Context,
        notification: Notification,
        mode: OngoingClockMode,
    ): Map<NotificationCommand, View> = buildMap {
        listOfNotNull(notification.bigContentView, notification.contentView).forEach { remote ->
            val root = runCatching { remote.apply(context, FrameLayout(context)) }.getOrNull()
                ?: return@forEach
            findClockViews(root, root, mode, this)
        }
    }

    private fun findClockViews(
        root: View,
        view: View,
        mode: OngoingClockMode,
        result: MutableMap<NotificationCommand, View>,
    ) {
        if (view.visibility != View.VISIBLE || !view.isEnabled) return
        if (view !== root && view.isClickable && view.hasOnClickListeners()) {
            val commands = listOfNotNull(
                view.contentDescription?.toString(), (view as? TextView)?.text?.toString(),
            ).mapNotNull { labelCommand(it, mode) }.filter { it in CLOCK_CONTROLS }.distinct()
            val command = commands.singleOrNull() ?: if (commands.isEmpty()) {
                val name = runCatching { view.resources.getResourceEntryName(view.id) }.getOrNull()
                name?.let(::clockResourceCommand)
            } else null
            command?.let { result.putIfAbsent(it, view) }
        }
        if (view is ViewGroup) {
            for (index in 0 until view.childCount) findClockViews(root, view.getChildAt(index), mode, result)
        }
    }

    /** Execute only the provider's own action, never invent a PendingIntent. */
    fun execute(
        context: Context,
        sbn: StatusBarNotification,
        command: NotificationCommand,
        clockMode: OngoingClockMode? = null,
    ): Boolean {
        val notification = sbn.notification
        val locked = context.getSystemService(KeyguardManager::class.java)?.isDeviceLocked == true
        if (notification == null || locked) return false
        val pending = if (command == NotificationCommand.OPEN) {
            notification.contentIntent
        } else {
            notification.actions.orEmpty().firstOrNull { action ->
                action.actionIntent != null && commandOf(action, clockMode) == command
            }?.actionIntent
        }
        return runCatching {
            when {
                pending != null -> {
                    pending.send()
                    true
                }
                clockMode != null && command in CLOCK_CONTROLS ->
                    clockViews(context, notification, clockMode)[command]?.performClick() == true
                else -> false
            }
        }.onFailure { Log.w(TAG, "Notification action unavailable: ${it.javaClass.simpleName}") }
            .getOrDefault(false)
    }

    private fun commandOf(action: Notification.Action, mode: OngoingClockMode?): NotificationCommand? =
        when (action.semanticAction) {
            Notification.Action.SEMANTIC_ACTION_MARK_AS_READ -> NotificationCommand.MARK_READ
            Notification.Action.SEMANTIC_ACTION_MUTE -> NotificationCommand.MUTE
            Notification.Action.SEMANTIC_ACTION_UNMUTE -> NotificationCommand.UNMUTE
            else -> labelCommand(action.title?.toString().orEmpty(), mode)
        }

    private fun normalize(title: String): String =
        title.lowercase(Locale.ROOT).replace('ё', 'е')
            .replace(Regex("[\\p{Cf}\\p{Punct}&&[^+]]"), " ")
            .replace(Regex("[\\s\\p{Z}]+"), " ").trim()
            .replace(Regex("^\\+\\s+"), "+")

    internal fun labelCommand(title: String, mode: OngoingClockMode? = null): NotificationCommand? {
        val label = normalize(title)
        return when {
            label in PAUSE_TITLES -> NotificationCommand.PAUSE
            label in RESUME_TITLES -> NotificationCommand.RESUME
            label in CANCEL_TITLES -> NotificationCommand.CANCEL
            label in STOP_TITLES -> NotificationCommand.STOP
            label in ADD_MINUTE_TITLES -> NotificationCommand.ADD_MINUTE
            label in LAP_TITLES -> NotificationCommand.LAP
            label in RESET_TITLES -> NotificationCommand.RESET
            label in ANSWER_TITLES -> NotificationCommand.ANSWER
            label in DECLINE_TITLES -> NotificationCommand.DECLINE
            label in END_CALL_TITLES -> NotificationCommand.END_CALL
            else -> if (mode != null) clockLabelCommand(label) else null
        }
    }

    private fun clockResourceCommand(name: String): NotificationCommand? {
        val filler = setOf(
            "btn", "button", "iv", "tv", "icon", "action", "notification",
            "notify", "clock", "timer", "stopwatch", "chronometer", "control",
        )
        val words = name.lowercase(Locale.ROOT).split('_').filterNot { it in filler }
        return when (words.joinToString("_")) {
            "pause" -> NotificationCommand.PAUSE
            "resume", "continue", "start", "play" -> NotificationCommand.RESUME
            "cancel" -> NotificationCommand.CANCEL
            "stop" -> NotificationCommand.STOP
            "reset" -> NotificationCommand.RESET
            "lap", "split" -> NotificationCommand.LAP
            "add_minute", "add_one_minute" -> NotificationCommand.ADD_MINUTE
            else -> null
        }
    }

    private fun clockLabelCommand(label: String): NotificationCommand? = when (label) {
        "приостановка", "приостановить отсчет", "призупинити відлік", "pause countdown",
        "pause the timer", "призупинити таймер", "призупинити секундомір" -> NotificationCommand.PAUSE
        "продолжение", "возобновление", "продолжить работу", "продолжить секундомер",
        "возобновить секундомер", "запустить таймер", "запустить секундомер", "начать отсчет",
        "начать таймер", "начать секундомер", "продолж", "возобн", "продолжить отсчет времени",
        "resume countdown", "continue countdown", "start countdown",
        "продовжити відлік", "відновити таймер", "продовжити секундомір" -> NotificationCommand.RESUME
        "отменить отсчет", "отмена отсчета", "отменить секундомер", "cancel countdown",
        "cancel stopwatch", "скасувати таймер", "скасувати відлік" -> NotificationCommand.CANCEL
        "остановка", "остановить отсчет", "stop countdown", "завершить таймер",
        "зупинити таймер", "зупинити секундомір" -> NotificationCommand.STOP
        "сброс отсчета", "сброс таймера", "сброс секундомера", "reset countdown",
        "скинути таймер", "скинути секундомір" -> NotificationCommand.RESET
        "зафиксировать круг", "отметка", "зафиксировать время", "записать промежуток",
        "record lap", "lap split", "записати коло" -> NotificationCommand.LAP
        "+1", "+1m", "добавить минуту", "добавить 1 минуту",
        "add minute", "add one minute", "додати хвилину" -> NotificationCommand.ADD_MINUTE
        else -> null
    }

    private val CLOCK_CONTROLS = setOf(
        NotificationCommand.PAUSE, NotificationCommand.RESUME, NotificationCommand.CANCEL,
        NotificationCommand.STOP, NotificationCommand.RESET, NotificationCommand.LAP, NotificationCommand.ADD_MINUTE,
    )

    private val PAUSE_TITLES = setOf(
        "pause", "пауза", "приостановить", "pause download", "pause timer", "pause stopwatch", "призупинити",
        "пауза таймера", "пауза секундомера", "приостановить таймер", "приостановить секундомер",
    )
    private val RESUME_TITLES = setOf(
        "resume", "продолжить", "возобновить", "resume download", "resume timer", "resume stopwatch", "продовжити",
        "відновити", "start", "старт", "начать", "почати", "пуск", "запустить", "запустити", "продолжить таймер",
        "продолжить отсчет", "возобновить таймер", "возобновить отсчет", "continue", "continue timer",
        "continue stopwatch", "start timer", "start stopwatch", "play",
    )
    private val CANCEL_TITLES = setOf(
        "cancel", "отмена", "отменить", "cancel download", "cancel timer", "отменить таймер", "отмена таймера",
        "скасувати", "скасування", "delete timer", "удалить таймер",
    )
    private val STOP_TITLES = setOf(
        "stop", "stop timer", "остановить", "стоп", "stop stopwatch", "остановить таймер", "остановить секундомер",
        "зупинити", "зупинка",
    )
    private val ADD_MINUTE_TITLES = setOf(
        "+1 min", "+1 minute", "add 1 minute", "+1 мин", "+1 минута",
        "еще 1 мин", "ще 1 хв", "+1 хв", "+1 хвилина",
    )
    private val LAP_TITLES = setOf(
        "lap", "new lap", "круг", "новый круг", "коло", "нове коло", "split", "промежуток", "отсечка",
        "засечь круг", "записать круг", "lap time",
    )
    private val RESET_TITLES = setOf(
        "reset", "сброс", "сбросить", "скинути", "reset timer", "reset stopwatch", "сбросить таймер",
        "сбросить секундомер", "обнулить", "обнулити",
    )
    private val ANSWER_TITLES = setOf("answer", "ответить", "accept")
    private val DECLINE_TITLES = setOf("decline", "reject", "отклонить")
    private val END_CALL_TITLES = setOf("hang up", "end call", "завершить")
    private const val TAG = "KapsulaNotificationAction"
}
