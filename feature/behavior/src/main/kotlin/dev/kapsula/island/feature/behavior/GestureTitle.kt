package dev.kapsula.island.feature.behavior

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import dev.kapsula.island.core.model.GestureType

/** Название жеста для интерфейса (02 §5). */
@Composable
fun gestureTitle(gesture: GestureType): String =
    when (gesture) {
        GestureType.TAP -> stringResource(R.string.behavior_gesture_tap)
        GestureType.TRIPLE_TAP -> stringResource(R.string.behavior_gesture_triple_tap)
        GestureType.DOUBLE_TAP -> stringResource(R.string.behavior_gesture_double_tap)
        GestureType.LONG_PRESS -> stringResource(R.string.behavior_gesture_long_press)
        GestureType.SWIPE_LEFT -> stringResource(R.string.behavior_gesture_swipe_left)
        GestureType.SWIPE_RIGHT -> stringResource(R.string.behavior_gesture_swipe_right)
        GestureType.SWIPE_DOWN -> stringResource(R.string.behavior_gesture_swipe_down)
    }
