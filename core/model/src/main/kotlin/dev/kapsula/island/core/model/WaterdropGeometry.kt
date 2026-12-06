package dev.kapsula.island.core.model

/** Local notch coordinates: x along the edge, y into the screen. Rotation uses Android Surface values. */
data class WaterdropGeometry(
    val edgeX: Float,
    val edgeY: Float,
    val width: Float,
    val depth: Float,
    val rotation: Int = 0,
) {
    val horizontalEdge: Boolean get() = rotation == 0 || rotation == 2
    val angle: Float get() =
        when (rotation) {
            1 -> -90f
            2 -> 180f
            3 -> 90f
            else -> 0f
        }
    val tipX: Float get() =
        edgeX +
            when (rotation) {
                1 -> depth
                3 -> -depth
                else -> 0f
            }
    val tipY: Float get() =
        edgeY +
            when (rotation) {
                0 -> depth
                2 -> -depth
                else -> 0f
            }

    companion object {
        const val DEFAULT_WIDTH_DP = 32f
        const val DEFAULT_DEPTH_DP = 20f
        const val SHELL_SIDE_DP = 6f
        const val SHELL_DEPTH_DP = 6f

        /** Surface rotation квадранты боковых (вертикальных) кромок: 90° и 270°. */
        private val SIDE_ROTATIONS = setOf(1, 3)

        /** Center is always the midpoint of the physical edge, never the previous punch-hole position. */
        fun centered(
            screenWidth: Int,
            screenHeight: Int,
            width: Float,
            depth: Float,
            rotation: Int,
        ): WaterdropGeometry {
            val side = rotation in SIDE_ROTATIONS
            val along = if (side) screenHeight else screenWidth
            val inward = if (side) screenWidth else screenHeight
            return WaterdropGeometry(
                edgeX =
                    when (rotation) {
                        1 -> 0f
                        3 -> screenWidth.toFloat()
                        else -> screenWidth / 2f
                    },
                edgeY =
                    when (rotation) {
                        0 -> 0f
                        2 -> screenHeight.toFloat()
                        else -> screenHeight / 2f
                    },
                width = width.coerceIn(1f, along.coerceAtLeast(1).toFloat()),
                depth = depth.coerceIn(1f, inward.coerceAtLeast(1).toFloat()),
                rotation = rotation,
            )
        }
    }
}
