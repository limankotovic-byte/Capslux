package dev.kapsula.island.service.media

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class MediaPresentationTest {
    @Test
    fun `перемотка и пауза не поднимают остров второй раз`() {
        val presentation = MediaPresentation()
        assertTrue(presentation.updateOnly("player", "video-1", playing = false))
        assertFalse(presentation.updateOnly("player", "video-1", playing = true))
        assertTrue(presentation.updateOnly("player", "video-1", playing = false))
        assertTrue(presentation.updateOnly("player", "video-1", playing = true))
        assertFalse(presentation.updateOnly("player", "video-2", playing = true))
    }

    @Test
    fun `тот же идентификатор в другом плеере считается новым событием`() {
        val presentation = MediaPresentation()
        assertFalse(presentation.updateOnly("a", "id", playing = true))
        assertFalse(presentation.updateOnly("b", "id", playing = true))
        presentation.clear()
        assertFalse(presentation.updateOnly("b", "id", playing = true))
    }
}
