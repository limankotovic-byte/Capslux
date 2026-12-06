package dev.kapsula.island.core.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class KapsulaPalettesTest {
    @Test
    fun `в реестре восемь фиксированных палитр и уникальные идентификаторы`() {
        assertEquals(8, KapsulaPalettes.ALL.size)
        assertEquals(
            KapsulaPalettes.ALL.size,
            KapsulaPalettes.ALL
                .map { it.id }
                .distinct()
                .size,
        )
        assertTrue(KapsulaPalettes.ALL.all { it.ramp.size == KapsulaPalette.RAMP_SIZE })
    }

    @Test
    fun `неизвестный идентификатор даёт палитру по умолчанию`() {
        assertEquals(KapsulaPalettes.LAVENDER, KapsulaPalettes.byId("нет-такой"))
        assertEquals(KapsulaPalettes.LAVENDER, KapsulaPalettes.byId(KapsulaPalettes.DEFAULT_ID))
    }

    @Test
    fun `своя палитра строится из одного цвета четырьмя ступенями`() {
        val accent = 0xFF3366CC
        val custom = KapsulaPalettes.customPalette(accent)

        assertEquals(KapsulaPalettes.CUSTOM_ID, custom.id)
        assertEquals(KapsulaPalette.RAMP_SIZE, custom.ramp.size)
        // Ступени идут от светлой к тёмной — рампа монотонна по яркости.
        val brightness = custom.ramp.map(::luminance)
        assertEquals(brightness.sortedDescending(), brightness)
        assertTrue(brightness.first() > brightness.last())
    }

    @Test
    fun `Quantum Night retains the existing persisted palette and overlay accent`() {
        val palette = KapsulaPalettes.byId("neon")
        assertEquals("Quantum Night", palette.displayName)
        assertEquals(0xFF168DFAL, palette.accent)
        assertEquals(listOf(0xFF42E8FFL, 0xFF168DFAL, 0xFF5655DEL, 0xFFA763FFL), palette.ramp)
    }

    private fun luminance(color: Long): Int {
        val r = ((color shr 16) and 0xFF).toInt()
        val g = ((color shr 8) and 0xFF).toInt()
        val b = (color and 0xFF).toInt()
        return r * 299 + g * 587 + b * 114
    }
}
