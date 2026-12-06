package dev.kapsula.island.core.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class HaloScenePolicyTest {
    private val transfer = HaloTask("download", "browser", HaloEventKind.DOWNLOAD, HaloStatus.RUNNING, 0.45f)
    private val music =
        HaloFlowFocus(
            HaloTask("music", "player", HaloEventKind.MEDIA, HaloStatus.RUNNING, 0.2f),
            1_000L,
        )
    private val notice =
        HaloFlowFocus(
            HaloTask("notice", "chat", HaloEventKind.MESSAGE, HaloStatus.RUNNING, null),
            enterAt = 1_000L,
            expiresAt = 20_000L,
        )

    @Test
    fun `critical events own the scene even when idle light is enabled`() {
        assertEquals(
            HaloSceneOwner.NONE,
            HaloScenePolicy.select(
                transfer,
                music,
                HaloOwnerPriority.MUSIC_FIRST,
                2_000L,
                critical = true,
                idle = true,
            ),
        )
    }

    @Test
    fun `idle light never creates a measured task`() {
        assertEquals(
            HaloSceneOwner.IDLE,
            HaloScenePolicy.select(
                null,
                null,
                HaloOwnerPriority.TRANSFERS_FIRST,
                0L,
                idle = true,
            ),
        )
        assertEquals(
            HaloSceneOwner.NONE,
            HaloScenePolicy.select(
                null,
                null,
                HaloOwnerPriority.TRANSFERS_FIRST,
                0L,
            ),
        )
    }

    @Test
    fun `music priority respects handoff and an explicitly pinned transfer`() {
        val priority = HaloOwnerPriority.MUSIC_FIRST
        assertEquals(HaloSceneOwner.TRANSFER, HaloScenePolicy.select(transfer, music, priority, 500L))
        assertEquals(HaloSceneOwner.FLOW, HaloScenePolicy.select(transfer, music, priority, 2_000L))
        assertEquals(
            HaloSceneOwner.TRANSFER,
            HaloScenePolicy.select(transfer, music, priority, 2_000L, transferPinned = true),
        )
        val paused = music.copy(task = music.task.copy(status = HaloStatus.PAUSED))
        assertEquals(HaloSceneOwner.TRANSFER, HaloScenePolicy.select(transfer, paused, priority, 2_000L))
        assertEquals(
            HaloSceneOwner.TRANSFER,
            HaloScenePolicy.select(
                transfer,
                music,
                HaloOwnerPriority.TRANSFERS_FIRST,
                2_000L,
            ),
        )
    }

    @Test
    fun `reminder temporarily interrupts without consuming the transfer`() {
        val priority = HaloOwnerPriority.REMINDERS_FIRST
        assertEquals(HaloSceneOwner.TRANSFER, HaloScenePolicy.select(transfer, notice, priority, 1_100L))
        assertEquals(HaloSceneOwner.FLOW, HaloScenePolicy.select(transfer, notice, priority, 2_000L))
        assertEquals(HaloSceneOwner.TRANSFER, HaloScenePolicy.select(transfer, notice, priority, 4_000L))
        assertEquals(0.45f, transfer.progress)
    }

    @Test
    fun `symphony keeps transfers stable even during a burst of reminders`() {
        val mode = HaloOwnerPriority.SMART
        val unknown = transfer.copy(progress = null)
        assertEquals(HaloSceneOwner.TRANSFER, HaloScenePolicy.select(transfer, music, mode, 2_000L))
        assertEquals(HaloSceneOwner.TRANSFER, HaloScenePolicy.select(unknown, music, mode, 2_000L))
        assertEquals(
            HaloSceneOwner.TRANSFER,
            HaloScenePolicy.select(unknown, music, mode, 2_000L, transferPinned = true),
        )
        assertEquals(HaloSceneOwner.TRANSFER, HaloScenePolicy.select(transfer, notice, mode, 2_000L))
        assertEquals(HaloSceneOwner.TRANSFER, HaloScenePolicy.select(transfer, notice, mode, 4_000L))
        assertEquals(
            HaloSceneOwner.TRANSFER,
            HaloScenePolicy.select(unknown.copy(kind = HaloEventKind.INSTALL), music, mode, 2_000L),
        )
    }

    @Test
    fun `minimal preserves the main ring and critical calls preempt it`() {
        val mode = HaloOwnerPriority.MINIMAL
        assertEquals(HaloSceneOwner.TRANSFER, HaloScenePolicy.select(transfer, notice, mode, 2_000L))
        assertEquals(HaloSceneOwner.NONE, HaloScenePolicy.select(transfer, music, mode, 2_000L, critical = true))
        assertEquals(HaloSceneOwner.FLOW, HaloScenePolicy.select(null, music, mode, 2_000L))
    }

    @Test
    fun `completion has priority over idle and music without an active transfer`() {
        assertEquals(
            HaloSceneOwner.COMPLETION,
            HaloScenePolicy.select(
                null,
                music,
                HaloOwnerPriority.MUSIC_FIRST,
                2_000L,
                completion = true,
                idle = true,
            ),
        )
    }
}
