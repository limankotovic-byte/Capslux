package dev.kapsula.island.core.common.event

import dev.kapsula.island.core.model.EnergyHaloState
import dev.kapsula.island.core.model.HaloClassifier
import dev.kapsula.island.core.model.HaloFlowSnapshot
import dev.kapsula.island.core.model.HaloFocus
import dev.kapsula.island.core.model.HaloFocusPolicy
import dev.kapsula.island.core.model.HaloNotice
import dev.kapsula.island.core.model.HaloNoticeKind
import dev.kapsula.island.core.model.HaloSignal
import dev.kapsula.island.core.model.HaloSnapshot
import dev.kapsula.island.core.model.HaloStatus
import dev.kapsula.island.core.model.HaloTask
import dev.kapsula.island.core.model.MusicHaloState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Единое хранилище задач Halo (ТЗ §7): один согласованный снапшот для пилюли,
 * кольца и раскрытой карточки. Живёт в процессе приложения — служба доступности
 * и прослушиватель уведомлений работают вместе, как и [IslandEventBus].
 *
 * Классификацию выполняет [HaloClassifier]; хранилище отвечает за склейку
 * обновлений одной задачи, сохранение процента и выбор фокуса.
 */
@Suppress("TooManyFunctions") // Передачи и Flow остаются в одном хранилище источников.
object HaloEventStore {
    /** Больше 12 одновременных задач не отслеживаем — как и в конвейере передач. */
    private const val TRACK_LIMIT = 12
    private const val MAX_NOTICES = 16

    /** Долго нет обновлений: процент сохраняется, состояние помечается как приглушённое. */
    const val STALE_AFTER_MS: Long = 20_000L

    private val mutable = MutableStateFlow(HaloSnapshot.Empty)

    private val mutableCompletion = MutableStateFlow<HaloCompletion?>(null)

    val snapshot: StateFlow<HaloSnapshot> = mutable.asStateFlow()

    private val mutableFlow = MutableStateFlow(HaloFlowSnapshot())
    val flow: StateFlow<HaloFlowSnapshot> = mutableFlow.asStateFlow()

    fun setMusic(state: MusicHaloState?) {
        mutableFlow.update { it.copy(music = state) }
    }

    fun setEnergy(state: EnergyHaloState?) {
        mutableFlow.update { it.copy(energy = state) }
    }

    /** Only package/key/time are kept in memory. Never retain message content. */
    fun setNotice(
        packageName: String,
        now: Long,
        notificationKey: String? = null,
        kind: HaloNoticeKind = HaloNoticeKind.MESSAGE,
    ) {
        mutableFlow.update { current ->
            val preceding =
                current.notices.filterNot {
                    notificationKey != null && it.notificationKey == notificationKey
                }
            val count = preceding.count { it.packageName == packageName } + 1
            val notice = HaloNotice(packageName, now, notificationKey, kind, count)
            val updated = (preceding + notice).takeLast(MAX_NOTICES)
            current.copy(notice = notice, notices = updated)
        }
    }

    /** Clearing a notification also clears its reminder; no stale unread light. */
    fun clearNotice(notificationKey: String) {
        mutableFlow.update { current ->
            val updated = current.notices.filterNot { it.notificationKey == notificationKey }
            current.copy(notice = updated.lastOrNull(), notices = updated)
        }
    }

    fun setCall(
        key: String,
        active: Boolean,
    ) {
        mutableFlow.update { current ->
            val calls = current.activeCalls
            if (active ==
                (key in calls)
            ) {
                current
            } else {
                current.copy(activeCalls = if (active) calls + key else calls - key)
            }
        }
    }

    /**
     * Последнее завершение: нужно кадру кольца, чтобы показать импульс и уход.
     * Сбрасывается владельцем анимации через [dismissCompletion].
     */
    val completion: StateFlow<HaloCompletion?> = mutableCompletion.asStateFlow()

    /** Задача, которую должно показывать кольцо при данной политике фокуса. */
    fun focused(policy: HaloFocusPolicy): HaloTask? = HaloFocus.select(mutable.value, policy)

    /**
     * То же с учётом настроек приложений: [allows] отсекает выключенные пакеты,
     * [priorityOf] добавляет приоритет пакета поверх приоритета вида события (ТЗ §7, §9).
     */
    fun focused(
        policy: HaloFocusPolicy,
        allows: (HaloTask) -> Boolean,
        priorityOf: (HaloTask) -> Int,
    ): HaloTask? = HaloFocus.select(mutable.value, policy, allows, priorityOf)

    /**
     * Обновление наблюдения. Повторное уведомление с тем же ключом не создаёт вторую
     * задачу и не сбрасывает уже известный процент (ТЗ §6.2, §7).
     */
    @Synchronized
    fun update(signal: HaloSignal) {
        val incoming = HaloClassifier.classify(signal) ?: return
        val current = mutable.value
        val existing = current.byId(incoming.id)
        val trackedPause = existing != null && incoming.status == HaloStatus.PAUSED
        val hasProgressEvidence = signal.ongoing || signal.indeterminate || incoming.progress != null || trackedPause
        if (incoming.status.isFinished || !hasProgressEvidence) {
            finish(existing, incoming.status.takeIf { it.isFinished }, incoming.lastSourceUpdateMillis)
            return
        }
        val task =
            if (existing == null) {
                incoming.copy(status = startingStatus(incoming))
            } else {
                val keepProgress =
                    incoming.keepsLastPercent && incoming.stage == existing.stage && incoming.progress == null
                incoming.copy(
                    progress = if (keepProgress) existing.progress else incoming.progress,
                    source = if (keepProgress) existing.source else incoming.source,
                    startedAtMillis = existing.startedAtMillis,
                    isUserSelected = existing.isUserSelected,
                )
            }
        val tasks = (current.tasks.filterNot { it.id == task.id } + task).takeLast(TRACK_LIMIT)
        mutable.value =
            current.copy(tasks = tasks, selectedId = current.selectedId?.takeIf { id -> tasks.any { it.id == id } })
    }

    /**
     * Уведомление исчезло. Результат берётся только из явного текста: без него задача
     * закрывается как [HaloStatus.UNKNOWN_END], ложное «Готово» не показывается (ТЗ §2.3).
     *
     * @return закрытая задача с итоговым состоянием — для короткого эффекта завершения.
     */
    @Synchronized
    fun remove(signal: HaloSignal): HaloTask? {
        val existing = mutable.value.byId(signal.key) ?: return null
        val status = HaloClassifier.classify(signal.copy(removed = true, progress = null))?.status
        return finish(existing, status, signal.nowMillis)
    }

    private fun finish(
        existing: HaloTask?,
        status: HaloStatus?,
        atMillis: Long,
    ): HaloTask? {
        if (existing == null) return null
        val current = mutable.value
        val finished = existing.copy(status = status ?: HaloStatus.UNKNOWN_END, title = "")
        mutableCompletion.value = HaloCompletion(finished, atMillis)
        mutable.value =
            current.copy(
                tasks = current.tasks.filterNot { it.id == existing.id },
                selectedId = current.selectedId.takeIf { it != existing.id },
            )
        return finished
    }

    /** Сбрасываем принятое движком завершение, не затирая пришедшее следом. */
    @Synchronized
    fun dismissCompletion(expected: HaloCompletion? = null) {
        if (expected == null || mutableCompletion.value == expected) mutableCompletion.value = null
    }

    @Synchronized
    fun clear() {
        mutable.value = HaloSnapshot.Empty
        mutableCompletion.value = null
        mutableFlow.update { it.copy(notice = null, notices = emptyList(), activeCalls = emptySet()) }
    }

    /** Задача, для которой пользователь выбрал фокус в раскрытой карточке. */
    @Synchronized
    fun select(id: String?) {
        val current = mutable.value
        val selected = current.byId(id)?.id
        mutable.value =
            current.copy(
                tasks = current.tasks.map { it.copy(isUserSelected = it.id == selected) },
                selectedId = selected,
            )
    }

    /**
     * Приглушение без ошибки: если источник молчит дольше [thresholdMs], процент
     * сохраняется, а состояние помечается [HaloStatus.STALLED] (ТЗ §2.3).
     */
    @Synchronized
    fun markStalled(
        nowMillis: Long,
        thresholdMs: Long = STALE_AFTER_MS,
    ) {
        val current = mutable.value
        val updated =
            current.tasks.map { task ->
                val silent = nowMillis - task.lastSourceUpdateMillis >= thresholdMs
                if (silent && (task.status == HaloStatus.RUNNING || task.status == HaloStatus.STARTING)) {
                    task.copy(status = HaloStatus.STALLED)
                } else {
                    task
                }
            }
        if (updated != current.tasks) mutable.value = current.copy(tasks = updated)
    }

    /**
     * Первое наблюдение без процента — это уже идущая операция с неизвестным процентом,
     * а не «нулевой старт»: STARTING оставляем только для явного 0 %.
     */
    private fun startingStatus(task: HaloTask): HaloStatus {
        val progress = task.progress
        return if (progress == 0f && task.status == HaloStatus.RUNNING) HaloStatus.STARTING else task.status
    }
}

/** Итог завершённой задачи: основа для короткого импульса и ухода кольца. */
data class HaloCompletion(
    val task: HaloTask,
    val atMillis: Long,
)
