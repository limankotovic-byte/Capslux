package dev.kapsula.island.core.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class HaloEffectMathTest {
    /** ТЗ §4: дыхание плавное — ноль в начале цикла, максимум в середине, снова ноль в конце. */
    @Test
    fun `дыхание плавно от нуля к единице и обратно`() {
        assertEquals(0f, HaloEffectMath.breathing(0f), 0.001f)
        assertEquals(1f, HaloEffectMath.breathing(0.5f), 0.001f)
        assertEquals(0f, HaloEffectMath.breathing(1f), 0.001f)
        assertEquals(HaloEffectMath.breathing(0.25f), HaloEffectMath.breathing(0.75f), 0.001f)
    }

    /** Удар сердца: два коротких импульса на цикл и пауза — профиль не равен дыханию. */
    @Test
    fun `удар сердца даёт два импульса и паузу`() {
        val first = HaloEffectMath.heartbeat(0.05f)
        val second = HaloEffectMath.heartbeat(0.24f)
        val rest = HaloEffectMath.heartbeat(0.60f)
        assertTrue(first > 0.3f, "первый удар: $first")
        assertTrue(second > 0.3f, "второй удар: $second")
        assertEquals(0f, rest, 0.001f)
        assertFalse(HaloEffectMath.heartbeat(0.24f) == HaloEffectMath.breathing(0.24f))
    }

    /** ТЗ §4: у каждого вида свой декор, иначе эффекты визуально неразличимы. */
    @Test
    fun `виды эффектов дают разное число бликов и свечение`() {
        assertEquals(1, HaloEffectMath.marks(HaloEffectKind.COMET_ORBIT))
        assertEquals(3, HaloEffectMath.marks(HaloEffectKind.ORBITING_DOTS))
        assertEquals(8, HaloEffectMath.marks(HaloEffectKind.SEGMENTED_FLOW))
        assertEquals(0, HaloEffectMath.marks(HaloEffectKind.WAVE_GRADIENT))
        assertTrue(HaloEffectMath.glowScale(HaloEffectKind.NEON_BLOOM) > 1f)
        assertTrue(HaloEffectMath.rotates(HaloEffectKind.COMET_ORBIT))
        assertFalse(HaloEffectMath.rotates(HaloEffectKind.BREATHING))
    }

    @Test
    fun `пульсирующие виды дают модуляцию а неподвижные нет`() {
        assertNull(HaloEffectMath.pulse(HaloEffectKind.WAVE_GRADIENT, 0.5f))
        assertNull(HaloEffectMath.pulse(HaloEffectKind.COMET_ORBIT, 0.5f))
        assertEquals(1f, HaloEffectMath.pulse(HaloEffectKind.BREATHING, 0.5f)!!, 0.001f)
        assertTrue(HaloEffectMath.pulse(HaloEffectKind.SOFT_PULSE, 0.5f)!! >= 0.45f)
        assertTrue(HaloEffectMath.pulse(HaloEffectKind.HEARTBEAT, 0.05f)!! > 0.3f)
    }

    /** Модуляция не выходит за 0...1 и устойчива к «сырой» фазе вне диапазона. */
    @Test
    fun `модуляция ограничена и переживает фазу вне цикла`() {
        for (kind in HaloEffectKind.entries) {
            for (phase in listOf(-2.5f, -0.1f, 0f, 0.37f, 1f, 7.4f)) {
                val value = HaloEffectMath.pulse(kind, phase) ?: continue
                assertTrue(value in 0f..1f, "kind=$kind phase=$phase value=$value")
            }
        }
    }
}
