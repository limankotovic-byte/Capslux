package dev.kapsula.island.core.render

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.math.hypot

@Suppress("MagicNumber")
class ReindeerGaitTest {
    @Test
    fun `legs keep their length and the hoof clears the body through the full stride`() {
        for (front in listOf(false, true)) {
            val points = FloatArray(8)
            ReindeerGait.pose(0f, front, points)
            val lengths = (0..4 step 2).map { distance(points, it) }
            for (step in 0..960) {
                ReindeerGait.pose(step / 240f, front, points)
                lengths.forEachIndexed { i, length -> assertEquals(length, distance(points, i * 2), .001f) }
                assertTrue(points[7] > 6f)
            }
        }
    }

    @Test
    fun `offset legs wrap without a jump at the end of the loop`() {
        for (front in listOf(false, true)) {
            val first = FloatArray(8)
            val last = FloatArray(8)
            for (offset in listOf(0f, .38f, .46f, 1.38f, 2.76f)) {
                ReindeerGait.pose(offset, front, first)
                ReindeerGait.pose(3.9999f + offset, front, last)
                assertArrayEquals(first, last, .01f)
            }
        }
    }

    private fun distance(p: FloatArray, i: Int): Float = hypot(p[i + 2] - p[i], p[i + 3] - p[i + 1])
}
