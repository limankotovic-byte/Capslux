package dev.kapsula.island.core.common.event

import dev.kapsula.island.core.model.IslandEvent
import dev.kapsula.island.core.model.IslandKind
import dev.kapsula.island.core.model.NotificationCommandRequest
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicLong

/**
 * Шина событий острова: источники (модуль `sources`), медиа и прослушиватель уведомлений
 * публикуют события, а оверлей-ядро подписывается и показывает их.
 *
 * Живёт в процессе приложения: компоненты (accessibility-служба и notification listener)
 * работают в одном процессе, поэтому шина общая. Данные никуда не отправляются.
 */
object IslandEventBus {
    @Volatile var activeSources = emptyList<String>()
    val locked = MutableStateFlow(false)
    val permissionChanges = MutableStateFlow(0L)
    val frames = AtomicLong()

    @Volatile var visibility = "offline"
    val dropped = AtomicLong()
    val rejected = AtomicLong()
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
        if (!mutableEvents.tryEmit(event)) dropped.incrementAndGet()
    }

    /** Снять с острова событие указанного типа. */
    fun clear(kind: IslandKind) {
        if (!mutableClears.tryEmit(kind)) dropped.incrementAndGet()
    }

    // UI and listener run on the main thread. Never queue commands across a reconnect.
    var commandHandler: ((NotificationCommandRequest) -> Boolean)? = null

    fun requestNotificationAction(request: NotificationCommandRequest): Boolean {
        val sent = runCatching { commandHandler?.invoke(request) == true }.getOrDefault(false)
        if (!sent) rejected.incrementAndGet()
        return sent
    }
}
