package dev.kapsula.island.service.overlay

import dev.kapsula.island.core.model.HaloEventKind
import dev.kapsula.island.core.model.HaloEventSlot
import dev.kapsula.island.core.model.HaloStatus
import dev.kapsula.island.core.model.HaloTask

internal object HaloEventPolicy {
    fun slotOf(task: HaloTask): HaloEventSlot =
        when {
            task.status == HaloStatus.FAILED -> HaloEventSlot.ERROR
            task.status == HaloStatus.SUCCEEDED -> HaloEventSlot.COMPLETION
            task.kind == HaloEventKind.BATTERY -> HaloEventSlot.CHARGING
            task.kind == HaloEventKind.MEDIA -> HaloEventSlot.MUSIC
            task.kind == HaloEventKind.CALL -> HaloEventSlot.CALL
            task.kind == HaloEventKind.DOWNLOAD || task.kind == HaloEventKind.INSTALL -> HaloEventSlot.DOWNLOAD
            task.kind == HaloEventKind.TRANSFER -> HaloEventSlot.TRANSFER
            else -> HaloEventSlot.NOTIFICATION
        }
}
