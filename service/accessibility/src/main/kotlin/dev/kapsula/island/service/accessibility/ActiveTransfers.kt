package dev.kapsula.island.service.accessibility

import dev.kapsula.island.core.common.event.HaloEventStore
import dev.kapsula.island.core.common.event.IslandEventBus
import dev.kapsula.island.core.model.HaloConfig
import dev.kapsula.island.core.model.HaloTask
import dev.kapsula.island.core.model.HaloUnknownProgress
import dev.kapsula.island.core.model.IslandEvent

/** Resolve the same transfer after a visibility change, unless the user has selected another one. */
internal class ActiveTransfers(
    private val haloConfig: () -> HaloConfig,
    private val haloTransfer: (HaloTask) -> IslandEvent,
) {
    private var openedHaloId: String? = null

    fun clearSelection() {
        openedHaloId = null
    }

    fun open(task: HaloTask): IslandEvent {
        openedHaloId = task.id
        HaloEventStore.select(task.id)
        return eventFor(task)
    }

    fun resolve(): IslandEvent? {
        if (IslandEventBus.locked.value) return null
        val config = haloConfig()
        val legacy = IslandEventBus.transfer.value
        return if (config.enabled) {
            openedTransfer(config) ?: usualTransfer(config, legacy)
        } else {
            openedHaloId = null
            legacy
        }
    }

    private fun openedTransfer(config: HaloConfig): IslandEvent? {
        val task = HaloEventStore.snapshot.value.byId(openedHaloId)?.takeIf(config::showsRingFor)
        if (task == null) openedHaloId = null
        return task?.let(::eventFor)
    }

    private fun usualTransfer(config: HaloConfig, legacy: IslandEvent?): IslandEvent? {
        val legacyTask = HaloEventStore.snapshot.value.byId(legacy?.transfer?.notificationKey)
        if (legacy != null && !(legacyTask != null && hidesUnknown(config, legacyTask))) {
            return if (legacyTask == null) legacy else eventFor(legacyTask)
        }
        return HaloEventStore.focused(
            policy = config.focusPolicy,
            allows = { config.allows(it.sourcePackage, it.kind) && !hidesUnknown(config, it) },
            priorityOf = { config.priorityOf(it.sourcePackage) },
        )?.let(::eventFor)
    }

    private fun eventFor(task: HaloTask): IslandEvent {
        val fallback = haloTransfer(task)
        val legacy = IslandEventBus.transfer.value?.takeIf { it.transfer?.notificationKey == task.id }
        return legacy?.copy(progress = task.progress, value = fallback.value) ?: fallback
    }
}

private fun hidesUnknown(config: HaloConfig, task: HaloTask): Boolean =
    config.unknownProgress == HaloUnknownProgress.HIDDEN && task.progress == null &&
        config.allows(task.sourcePackage, task.kind)
