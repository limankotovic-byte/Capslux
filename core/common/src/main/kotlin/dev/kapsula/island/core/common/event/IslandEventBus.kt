package dev.kapsula.island.core.common.event

import dev.kapsula.island.core.model.IslandEvent
import dev.kapsula.island.core.model.IslandKind
import dev.kapsula.island.core.model.NotificationCommandRequest
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Шина событий острова: источники (модуль `sources`), медиа и прослушиватель уведомлений
 * публикуют события, а оверлей-ядро подписывается и показывает их.
 *
 * Живёт в процессе приложения: компоненты (accessibility-служба и notification listener)
 * работают в одном процессе, поэтому шина общая. Данные никуда не отправляются.
 */
object IslandEventBus {
    private const val EXTRA_CAPACITY = 16

    private val mutableEvents =
        MutableSharedFlow<IslandEvent>(
            replay = 0,
            extraBufferCapacity = EXTRA_CAPACITY,
        )

    val events: SharedFlow<IslandEvent> = mutableEvents.asSharedFlow()
    private val mutableTransfer = MutableStateFlow<IslandEvent?>(null)
    val transfer = mutableTransfer.asStateFlow()

    // Persistent live task: the listener owns the truth; the island can be
    // recreated after rotation/service reconnect without replaying stale peeks.
    private val mutableOngoing = MutableStateFlow<IslandEvent?>(null)
    val ongoing = mutableOngoing.asStateFlow()

    fun setOngoing(event: IslandEvent?) {
        mutableOngoing.value = event
    }

    fun setTransfer(event: IslandEvent?) {
        mutableTransfer.value = event
    }

    private val mutableClears =
        MutableSharedFlow<IslandKind>(
            replay = 0,
            extraBufferCapacity = EXTRA_CAPACITY,
        )

    /** Запросы «убрать событие такого-то типа» — например, медиа остановилось. */
    val clears: SharedFlow<IslandKind> = mutableClears.asSharedFlow()

    /** Публикация события; при переполнении буфера событие отбрасывается, поток не блокируется. */
    fun publish(event: IslandEvent) {
        mutableEvents.tryEmit(event)
    }

    /** Снять с острова событие указанного типа. */
    fun clear(kind: IslandKind) {
        mutableClears.tryEmit(kind)
    }

    /** Listener owns notification PendingIntents. Android objects never cross this bus. */
    private val mutableNotificationCommands =
        MutableSharedFlow<NotificationCommandRequest>(
            replay = 0,
            extraBufferCapacity = EXTRA_CAPACITY,
        )
    val notificationCommands: SharedFlow<NotificationCommandRequest> =
        mutableNotificationCommands.asSharedFlow()

    fun requestNotificationAction(request: NotificationCommandRequest) {
        mutableNotificationCommands.tryEmit(request)
    }
}
