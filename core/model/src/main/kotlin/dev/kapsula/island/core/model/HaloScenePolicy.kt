package dev.kapsula.island.core.model

import kotlinx.serialization.Serializable

/** Which eligible source may own the single ring. App/transfer focus still applies within a group. */
@Serializable
enum class HaloOwnerPriority { TRANSFERS_FIRST, MUSIC_FIRST, REMINDERS_FIRST, SMART, MINIMAL }

enum class HaloSceneOwner { NONE, TRANSFER, FLOW, COMPLETION, IDLE }

object HaloScenePolicy {
    fun select(
        transfer: HaloTask?,
        flow: HaloFlowFocus?,
        priority: HaloOwnerPriority,
        now: Long,
        transferPinned: Boolean = false,
        critical: Boolean = false,
        completion: Boolean = false,
        idle: Boolean = false,
    ): HaloSceneOwner =
        when {
            critical -> HaloSceneOwner.NONE
            completion && transfer == null -> HaloSceneOwner.COMPLETION
            transfer == null && flow == null -> if (idle) HaloSceneOwner.IDLE else HaloSceneOwner.NONE
            transfer == null -> HaloSceneOwner.FLOW
            flow == null || transferPinned -> HaloSceneOwner.TRANSFER
            prefersFlow(flow, priority, now) -> HaloSceneOwner.FLOW
            else -> HaloSceneOwner.TRANSFER
        }

    /** Забирает ли поток камеру у передачи при данном приоритете. */
    private fun prefersFlow(
        flow: HaloFlowFocus,
        priority: HaloOwnerPriority,
        now: Long,
    ): Boolean =
        when (priority) {
            HaloOwnerPriority.TRANSFERS_FIRST -> {
                false
            }

            HaloOwnerPriority.MUSIC_FIRST -> {
                flow.task.kind == HaloEventKind.MEDIA &&
                    flow.task.status == HaloStatus.RUNNING && now >= flow.enterAt && now < flow.expiresAt
            }

            HaloOwnerPriority.REMINDERS_FIRST -> {
                flow.noticePulseActive(now)
            }

            // Symphony and Minimal keep a transfer stable; ordinary notices never steal it.
            HaloOwnerPriority.SMART, HaloOwnerPriority.MINIMAL -> {
                false
            }
        }
}
