package dev.kapsula.island.core.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class HaloSecondaryNoticesTest {
    private val config = HaloConfig()
    private val gmail = HaloNotice("com.google.android.gm", 1_000L, "gmail")
    private val telegram = HaloNotice("org.telegram.messenger", 2_000L, "telegram")

    @Test
    fun `AI notification colors are package-specific and shared by secondary reminders`() {
        val expected =
            mapOf(
                "com.openai.chatgpt" to listOf(0xFFFFFFFFL, 0xFFB9C5D0L),
                "com.anthropic.claude" to listOf(0xFFD97757L, 0xFFF1B08DL),
                "com.deepseek.chat" to listOf(0xFF4D6BFEL, 0xFF82ABFFL),
                "com.google.android.apps.bard" to listOf(0xFF4285F4L, 0xFF67B5F9L, 0xFFAA78F5L, 0xFFF3A6D1L),
                "ai.perplexity.app.android" to listOf(0xFF20B8B5L, 0xFFA2E4DDL),
                "ai.x.grok" to listOf(0xFFE9E9E9L, 0xFF777E8CL),
                "com.tongyi.intl" to listOf(0xFF7559F4L, 0xFFB497FFL),
                "ai.mistral.chat" to listOf(0xFFFFD35BL, 0xFFFF922BL, 0xFFEF4923L),
                "com.poe.android" to listOf(0xFF7765FAL, 0xFFB8ABFFL),
                "com.moonshot.kimichat" to listOf(0xFFD8E9FFL, 0xFF7299E8L),
                "com.facebook.stella" to listOf(0xFF0866FFL, 0xFF49D5F8L, 0xFF9D70FFL),
                "com.microsoft.office.officehubrow" to listOf(0xFF26BCEBL, 0xFF6559F0L, 0xFFF5A650L),
            )
        for ((pkg, colors) in expected) {
            assertEquals(colors, HaloNoticePalette.spectrum(pkg))
            assertEquals(colors, HaloSecondaryNotices.colors(HaloNotice(pkg, 1_000L), config))
        }
        // The Google app may host many unrelated notifications; don't assume all are Gemini.
        assertNull(HaloNoticePalette.spectrum("com.google.android.googlequicksearchbox"))
        assertNull(HaloNoticePalette.spectrum("unknown.chatgpt"))
    }

    @Test
    fun `Gmail retains four colors even while a transfer owns progress`() {
        val pending = HaloSecondaryNotices.pending(HaloFlowSnapshot(notices = listOf(gmail)), config, 22_200L)
        val beat = requireNotNull(HaloSecondaryNotices.reminder(pending, config, 22_200L, transfer = true))
        assertTrue(beat.strength > 0.9f)
        assertEquals(
            listOf(0xFFEA4335L, 0xFFFBBC04L, 0xFF34A853L, 0xFF4285F4L),
            HaloSecondaryNotices.colors(beat.notice, config),
        )
    }

    @Test
    fun `music reminders use ten seconds and transfer reminders use twenty`() {
        val notices = listOf(gmail)
        assertEquals(0f, HaloSecondaryNotices.reminder(notices, config, 9_000L, false)?.strength)
        assertTrue(requireNotNull(HaloSecondaryNotices.reminder(notices, config, 12_200L, false)).strength > 0.9f)
        assertEquals(0f, HaloSecondaryNotices.reminder(notices, config, 12_200L, true)?.strength)
        assertTrue(requireNotNull(HaloSecondaryNotices.reminder(notices, config, 22_200L, true)).strength > 0.9f)
    }

    @Test
    fun `one dot per source and fair turns for multiple apps`() {
        val pending =
            HaloSecondaryNotices.pending(
                HaloFlowSnapshot(
                    notices =
                        listOf(gmail, gmail.copy(notificationKey = "gmail2"), telegram),
                ),
                config,
                12_200L,
            )
        assertEquals(2, pending.size)
        assertEquals(
            gmail.packageName,
            HaloSecondaryNotices.reminder(pending, config, 12_200L, false)?.notice?.packageName,
        )
        assertEquals(
            telegram.packageName,
            HaloSecondaryNotices.reminder(pending, config, 22_200L, false)?.notice?.packageName,
        )
        assertTrue(
            HaloSecondaryNotices
                .pending(
                    HaloFlowSnapshot(notices = pending, activeCalls = setOf("call")),
                    config,
                    12_200L,
                ).isEmpty(),
        )
        assertNull(HaloSecondaryNotices.colors(HaloNotice("unknown.app", 0L), config))
    }
}
