package dev.kapsula.island.service.listener

import android.app.KeyguardManager
import android.content.Context
import android.os.SystemClock
import dev.kapsula.island.core.common.event.IslandEventBus
import dev.kapsula.island.core.model.FileTransfer
import dev.kapsula.island.core.model.IslandEvent
import dev.kapsula.island.service.media.NotificationArtwork

/**
 * Карточка завершённого скачивания. Подтверждением считается только явная
 * формулировка провайдера, конец шкалы или снятие уведомления после установки,
 * поэтому неизвестные и отменённые концы сюда не доходят.
 */
internal class StoreDownloadCards(private val context: Context) {
    private val finished = linkedMapOf<String, Long>()
    private val removedCandidates = linkedMapOf<String, Pair<IslandEvent, Long>>()

    /** Недавнее снятие уведомления самим провайдером — кандидат на позднее подтверждение. */
    fun rememberRemoved(key: String, event: IslandEvent) {
        pruneRemoved()
        removedCandidates[key] = event to SystemClock.elapsedRealtime()
        while (removedCandidates.size > CARD_LIMIT) removedCandidates.remove(removedCandidates.keys.first())
    }

    fun recentEvents(): List<IslandEvent> {
        pruneRemoved()
        return removedCandidates.values.map { it.first }
    }

    fun publish(event: IslandEvent, pkg: String) {
        val name = event.transfer?.fileName?.ifBlank { null } ?: event.title
        val id = "$pkg:$name"
        val now = SystemClock.elapsedRealtime()
        pruneFinished()
        val pending = event.transfer?.takeIf { !isDeviceLocked() && id !in finished }
        if (pending != null) {
            finished[id] = now
            IslandEventBus.publish(
                event.copy(
                    kind = FileTransfer.DOWNLOADED_KIND,
                    title = name,
                    subtitle = context.getString(R.string.transfer_download_completed),
                    value = "",
                    progress = null,
                    durationMs = CARD_DURATION_MS,
                    transfer = pending.copy(actions = emptySet(), downloadCompleted = true),
                ),
            )
        }
    }

    fun clear() {
        finished.clear()
        removedCandidates.clear()
    }

    private fun pruneFinished() {
        val now = SystemClock.elapsedRealtime()
        finished.entries.removeAll { now - it.value > FINISHED_WINDOW_MS }
    }

    private fun pruneRemoved() {
        val now = SystemClock.elapsedRealtime()
        removedCandidates.entries.removeAll { now - it.value.second > REMOVED_WINDOW_MS }
    }

    private fun isDeviceLocked(): Boolean =
        context.getSystemService(KeyguardManager::class.java)?.isDeviceLocked == true

    private companion object {
        const val REMOVED_WINDOW_MS = 30_000L
        const val FINISHED_WINDOW_MS = 15_000L
        const val CARD_DURATION_MS = 6000L
        const val CARD_LIMIT = 12
    }
}

/** Иконка магазина остаётся в памяти, пока есть хотя бы одна карточка переноса. */
internal class StoreArtworkCache(private val context: Context) {
    private val cache = linkedMapOf<String, String>()

    fun icon(pkg: String): String? {
        cache[pkg]?.takeIf { NotificationArtwork.bitmapFor(it) != null }?.let { return it }
        return packageArtwork(context, pkg, "store:$pkg")?.also { cache[pkg] = it }
    }

    fun clear() = cache.clear()
}
