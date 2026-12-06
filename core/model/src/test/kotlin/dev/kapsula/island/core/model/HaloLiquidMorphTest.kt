package dev.kapsula.island.core.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class HaloLiquidMorphTest {
    private val circle = HaloLiquidMorph.Shape(10f, 10f, 30f, 30f, 10f)

    @Test
    fun `morph endpoints are exact circle and actual shell`() {
        val shell = HaloLiquidMorph.Shape(12f, 12f, 120f, 36f, 12f)
        assertEquals(circle, HaloLiquidMorph.shape(circle, shell, 0f))
        assertEquals(shell, HaloLiquidMorph.shape(circle, shell, 1f))
        assertEquals(shell, HaloLiquidMorph.shape(circle, shell, 0.55f))
    }

    @Test
    fun `growing rail never crosses into shell bounds on either side`() {
        val shells =
            listOf(
                HaloLiquidMorph.Shape(12f, 12f, 120f, 36f, 12f),
                HaloLiquidMorph.Shape(-100f, 12f, 28f, 36f, 12f),
                HaloLiquidMorph.Shape(0f, 0f, 120f, 180f, 20f),
            )
        for (shell in shells) {
            for (step in 1..100) {
                val frame = HaloLiquidMorph.shape(circle, shell, step / 100f)
                assertTrue(frame.left <= shell.left && frame.top <= shell.top)
                assertTrue(frame.right >= shell.right && frame.bottom >= shell.bottom)
                assertTrue(frame.radius <= minOf(frame.right - frame.left, frame.bottom - frame.top) / 2f)
            }
        }
    }

    @Test
    fun `old transition setting still resolves without a migration`() {
        assertEquals(HaloCoordinatedTransition.ORBIT, HaloConfig().resolvedTransition)
        assertEquals(
            HaloCoordinatedTransition.ORBIT,
            HaloConfig(orbitHandoff = false, coordinatedTransition = null).resolvedTransition,
        )
        assertEquals(
            HaloCoordinatedTransition.ORBIT,
            HaloConfig(coordinatedTransition = HaloCoordinatedTransition.LEGACY).resolvedTransition,
        )
        assertEquals(
            HaloCoordinatedTransition.LIQUID_MORPH,
            HaloConfig(coordinatedTransition = HaloCoordinatedTransition.LIQUID_MORPH).resolvedTransition,
        )
    }
}
