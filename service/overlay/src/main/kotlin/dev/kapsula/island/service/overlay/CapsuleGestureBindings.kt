package dev.kapsula.island.service.overlay

import dev.kapsula.island.core.model.ActionSpec
import dev.kapsula.island.core.model.GestureBinding
import dev.kapsula.island.core.model.GestureType
import dev.kapsula.island.core.model.defaultActionFor

internal class CapsuleGestureBindings {
    private var actions: Map<GestureType, ActionSpec> = emptyMap()

    fun update(bindings: List<GestureBinding>) {
        actions = bindings.associate { binding ->
            val action = binding.action
            binding.gesture to if (action.id == "rules") {
                action.copy(params = action.params + ("gesture" to binding.gesture.name))
            } else action
        }
    }

    fun actionFor(gesture: GestureType): ActionSpec? = actions[gesture] ?: defaultActionFor(gesture)

    fun trackAction(gesture: GestureType, enabled: Boolean, playing: Boolean): ActionSpec? {
        if (!enabled || !playing) return null
        return when (gesture) {
            GestureType.SWIPE_LEFT -> ActionSpec("media_previous")
            GestureType.SWIPE_RIGHT -> ActionSpec("media_next")
            else -> null
        }
    }
}
