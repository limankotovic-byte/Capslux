package dev.kapsula.island.core.model

/** Вид события для единой модели задач (ТЗ §7). */
enum class HaloEventKind {
    MESSAGE,
    CALL,
    DOWNLOAD,
    TRANSFER,
    INSTALL,
    MEDIA,
    TIMER,
    BATTERY,
    SYSTEM,
    VPN,
}

/** Состояние задачи (ТЗ §7). Различаем паузу, ошибку, отмену и неизвестный конец. */
enum class HaloStatus {
    STARTING,
    RUNNING,
    PAUSED,

    /** Долго нет обновлений: процент сохраняется и приглушается, это не ошибка (ТЗ §2.3). */
    STALLED,

    /** Загрузка дошла до 100 %, но этап ещё идёт (например, установка) — не «Готово». */
    FINALIZING,
    SUCCEEDED,
    FAILED,
    CANCELED,
    UNKNOWN_END,
    ;

    val isActive: Boolean
        get() = this == STARTING || this == RUNNING || this == PAUSED || this == STALLED || this == FINALIZING

    val isFinished: Boolean
        get() = this == SUCCEEDED || this == FAILED || this == CANCELED || this == UNKNOWN_END
}

/**
 * Откуда взято значение. Уровень доверия нужен, чтобы текстовый разбор `%`
 * никогда не считался таким же надёжным, как структурированные поля (ТЗ §6.4).
 */
enum class HaloSource(
    val trust: Int,
) {
    STRUCTURED_NOTIFICATION(HaloTrust.STRUCTURED),
    OWN_DOWNLOADER(HaloTrust.STRUCTURED),
    SAFE_TEXT_FALLBACK(HaloTrust.TEXT_FALLBACK),
    UNKNOWN(HaloTrust.UNKNOWN),
}

/** Уровни доверия к источнику значения. */
private object HaloTrust {
    /** Структурированные поля уведомления или собственный загрузчик. */
    const val STRUCTURED: Int = 3

    /** Текстовый разбор `%`: меньше доверия, чем у полей (ТЗ §6.4). */
    const val TEXT_FALLBACK: Int = 1

    const val UNKNOWN: Int = 0
}

/** Этап операции. Текст подписи берётся из ресурсов UI, поэтому здесь только код. */
enum class HaloStage {
    DOWNLOAD,
    TRANSFER,
    INSTALL,
    FINALIZING,
}

/** Одна наблюдаемая задача: то, что рисует кольцо и перечисляет раскрытая карточка. */
data class HaloTask(
    val id: String,
    val sourcePackage: String,
    val kind: HaloEventKind,
    val status: HaloStatus,
    /** `null` — процент неизвестен; иначе строго 0f..1f. */
    val progress: Float?,
    /** Текущий этап: «скачивание», «передача», «установка», «финализация». */
    val stage: HaloStage? = null,
    val lastSourceUpdateMillis: Long = 0L,
    val isUserSelected: Boolean = false,
    val source: HaloSource = HaloSource.STRUCTURED_NOTIFICATION,
    val startedAtMillis: Long = lastSourceUpdateMillis,
    val title: String = "",
    val direction: TransferDirection? = null,
) {
    val hasExactProgress: Boolean get() = progress != null

    /** 100 % относится к текущему этапу, а не ко всей операции (ТЗ §2.1.7). */
    val isFinalStage: Boolean get() = status == HaloStatus.FINALIZING

    /** Процент сохраняется при паузе и простое: показание не выдумывается заново. */
    val keepsLastPercent: Boolean get() = status == HaloStatus.PAUSED || status == HaloStatus.STALLED
}

/** Согласованный снапшот задач: все UI-слои читают одно и то же (ТЗ §7). */
data class HaloSnapshot(
    val tasks: List<HaloTask> = emptyList(),
    val selectedId: String? = null,
) {
    val isEmpty: Boolean get() = tasks.isEmpty()

    val hasExactProgress: Boolean get() = tasks.any(HaloTask::hasExactProgress)

    val activeCount: Int get() = tasks.count { it.status.isActive }

    fun byId(id: String?): HaloTask? = tasks.firstOrNull { it.id == id }

    companion object {
        val Empty = HaloSnapshot()
    }
}

/**
 * Выбор задачи для кольца (ТЗ §7): порядок стабильный — по времени старта, а не по
 * времени последнего обновления, иначе фокус прыгал бы на каждом новом проценте.
 */
object HaloFocus {
    fun select(
        snapshot: HaloSnapshot,
        policy: HaloFocusPolicy,
        allows: (HaloTask) -> Boolean = { true },
        priorityOf: (HaloTask) -> Int = { 0 },
    ): HaloTask? {
        val visible = snapshot.tasks.filter(allows)
        val active = visible.filter { it.status.isActive }
        val pool = active.ifEmpty { visible }
        if (pool.isEmpty()) return null
        val ordered = pool.sortedByDescending(HaloTask::startedAtMillis)
        return when (policy) {
            HaloFocusPolicy.SELECTED -> {
                snapshot.byId(snapshot.selectedId)?.takeIf(allows) ?: withProgressFirst(ordered)
            }

            HaloFocusPolicy.LAST_ACTIVE -> {
                withProgressFirst(ordered)
            }

            HaloFocusPolicy.SOURCE_PRIORITY -> {
                // Приоритет пакета и события решает, известный процент — только при равенстве.
                ordered.maxWithOrNull(
                    compareBy<HaloTask> { kindPriority(it.kind) + priorityOf(it).toLong() }
                        .thenBy(HaloTask::hasExactProgress)
                        .thenBy(HaloTask::startedAtMillis),
                )
            }
        }
    }

    /** Внутри одного правила предпочитаем известный процент, порядок остаётся стабильным. */
    private fun withProgressFirst(ordered: List<HaloTask>): HaloTask? =
        ordered.firstOrNull(HaloTask::hasExactProgress) ?: ordered.firstOrNull()

    private fun kindPriority(kind: HaloEventKind): Int =
        when (kind) {
            HaloEventKind.INSTALL -> PRIORITY_HIGH
            HaloEventKind.DOWNLOAD -> PRIORITY_MEDIUM
            HaloEventKind.TRANSFER -> PRIORITY_LOW
            else -> PRIORITY_NONE
        }

    private const val PRIORITY_HIGH = 3
    private const val PRIORITY_MEDIUM = 2
    private const val PRIORITY_LOW = 1
    private const val PRIORITY_NONE = 0
}
