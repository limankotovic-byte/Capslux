package dev.kapsula.island.core.common.event

import dev.kapsula.island.core.model.IslandKind
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Process-local metadata history; short previews only for still-active notifications. No disk or network. */
object SymphonyNoticeStore {
    val GROUP_KIND = IslandKind("symphony_notices")
    val HISTORY_KIND = IslandKind("symphony_history")
    const val HISTORY_MS = 30 * 60 * 1000L
    private const val BURST_MS = 2_500L
    private const val LIMIT = 128
    private const val PREVIEW_CHARS = 160

    data class Entry(
        val key: String,
        val packageName: String,
        val at: Long,
        val fingerprint: Int = 0,
        val preview: String? = null,
        val canOpen: Boolean = false,
    )

    data class Snapshot(
        val active: List<Entry> = emptyList(),
        val history: List<Entry> = emptyList(),
    )

    data class Recorded(
        val isNew: Boolean,
        val burst: Boolean,
    )

    data class Group(
        val packageName: String,
        val count: Int,
        val latestAt: Long,
    )

    private val mutable = MutableStateFlow(Snapshot())
    val state = mutable.asStateFlow()

    @Synchronized
    fun record(
        key: String,
        packageName: String,
        now: Long,
        fingerprint: Int = 0,
        preview: String? = null,
        canOpen: Boolean = false,
    ): Recorded {
        val old = mutable.value
        val existing = old.active.firstOrNull { it.key == key && it.fingerprint == fingerprint }
        if (existing != null) {
            val updated = existing.copy(preview = preview?.take(PREVIEW_CHARS), canOpen = canOpen)
            if (updated != existing) {
                val active = old.active.map { if (it.key == key) updated else it }
                mutable.value = old.copy(active = active)
            }
            return Recorded(false, false)
        }
        val entry = Entry(key, packageName, now, fingerprint, preview?.take(PREVIEW_CHARS), canOpen)
        val recent = old.history.filter { now - it.at in 0L until HISTORY_MS }
        val burst = old.active.any { now - it.at in 0L..BURST_MS }
        val historyEntry = entry.copy(preview = null, canOpen = false)
        mutable.value =
            Snapshot(
                active = (old.active.filterNot { it.key == key } + entry).takeLast(LIMIT),
                history = (recent.filterNot { it.key == key } + historyEntry).takeLast(LIMIT),
            )
        return Recorded(true, burst)
    }

    @Synchronized
    fun remove(key: String) {
        val old = mutable.value
        mutable.value = old.copy(active = old.active.filterNot { it.key == key })
    }

    @Synchronized
    fun clearPreviews() {
        val old = mutable.value
        mutable.value = old.copy(active = old.active.map { it.copy(preview = null) })
    }

    @Synchronized
    fun clear() {
        mutable.value = Snapshot()
    }

    fun groups(
        snapshot: Snapshot,
        now: Long,
        history: Boolean = false,
    ): List<Group> =
        (if (history) snapshot.history.filter { now - it.at in 0L until HISTORY_MS } else snapshot.active)
            .groupBy { it.packageName }
            .map { (pkg, entries) ->
                Group(pkg, entries.size, entries.maxOf { it.at })
            }.sortedByDescending { it.latestAt }
}
