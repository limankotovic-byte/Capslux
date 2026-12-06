package dev.kapsula.island.core.model

/** Notification actions are optional; a card offers only actions actually present in a notification. */
enum class NotificationCommand {
    OPEN,
    MARK_READ,
    PAUSE,
    RESUME,
    CANCEL,
    STOP,
    ADD_MINUTE,
    LAP,
    RESET,
    ANSWER,
    DECLINE,
    END_CALL,
    MUTE,
    UNMUTE,
}

/** In-process event reference; keys and message text are never persisted to DataStore. */
data class NotificationCard(
    val key: String,
    val canOpen: Boolean,
    val canMarkRead: Boolean = false,
    val conversationTitle: String? = null,
    val messageText: String? = null,
    val availableActions: Set<NotificationCommand> = emptySet(),
)

/** Request from the island to the notification listener, which owns PendingIntents. */
data class NotificationCommandRequest(
    val key: String,
    val command: NotificationCommand,
)
