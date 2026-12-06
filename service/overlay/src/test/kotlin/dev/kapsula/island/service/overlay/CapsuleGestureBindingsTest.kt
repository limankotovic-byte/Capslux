package dev.kapsula.island.service.overlay

import dev.kapsula.island.core.model.ActionSpec
import dev.kapsula.island.core.model.GestureBinding
import dev.kapsula.island.core.model.GestureType
import dev.kapsula.island.core.model.defaultActionFor
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class CapsuleGestureBindingsTest {
    @Test
    fun `unconfigured gestures retain their defaults`() {
        val bindings = CapsuleGestureBindings()
        GestureType.entries.forEach { gesture ->
            assertEquals(defaultActionFor(gesture), bindings.actionFor(gesture))
        }
    }

    @Test
    fun `explicit none overrides the default`() {
        val bindings = CapsuleGestureBindings()
        bindings.update(listOf(GestureBinding(GestureType.DOUBLE_TAP, ActionSpec("none"))))
        assertEquals(ActionSpec("none"), bindings.actionFor(GestureType.DOUBLE_TAP))
    }

    @Test
    fun `rule dispatch carries the triggering gesture`() {
        val bindings = CapsuleGestureBindings()
        val action = ActionSpec("rules", mapOf("rule" to "example"))
        bindings.update(listOf(GestureBinding(GestureType.TRIPLE_TAP, action)))
        assertEquals(
            ActionSpec("rules", mapOf("rule" to "example", "gesture" to "TRIPLE_TAP")),
            bindings.actionFor(GestureType.TRIPLE_TAP),
        )
    }

    @Test
    fun `updated bindings replace previous assignments`() {
        val bindings = CapsuleGestureBindings()
        bindings.update(listOf(GestureBinding(GestureType.DOUBLE_TAP, ActionSpec("none"))))
        bindings.update(emptyList())
        assertEquals(defaultActionFor(GestureType.DOUBLE_TAP), bindings.actionFor(GestureType.DOUBLE_TAP))
    }

    @Test
    fun `track swipes require enabled gestures and active playback`() {
        val bindings = CapsuleGestureBindings()
        assertEquals(ActionSpec("media_previous"), bindings.trackAction(GestureType.SWIPE_LEFT, true, true))
        assertEquals(ActionSpec("media_next"), bindings.trackAction(GestureType.SWIPE_RIGHT, true, true))
        assertNull(bindings.trackAction(GestureType.SWIPE_LEFT, false, true))
        assertNull(bindings.trackAction(GestureType.SWIPE_RIGHT, true, false))
        assertNull(bindings.trackAction(GestureType.TAP, true, true))
    }
}
