package dev.kapsula.island.service.overlay

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

@Suppress("MagicNumber")
class TapSequenceTest {
    @Test
    fun `three taps emit exactly one triple`() {
        val sequence = TapSequence(300, 20)
        assertNull(sequence.record(0, 10f, 10f, 3))
        assertNull(sequence.begin(100, 10f, 10f))
        assertNull(sequence.record(120, 10f, 10f, 3))
        assertNull(sequence.begin(200, 10f, 10f))
        assertEquals(3, sequence.record(220, 10f, 10f, 3)?.count)
        assertNull(sequence.confirm())
    }

    @Test
    fun `single and double wait for confirmation`() {
        val sequence = TapSequence(300, 20)
        assertNull(sequence.record(0, 10f, 10f, 3))
        assertEquals(1, sequence.confirm()?.count)
        assertNull(sequence.record(500, 10f, 10f, 3))
        assertNull(sequence.record(650, 10f, 10f, 3))
        assertEquals(2, sequence.confirm()?.count)
        assertNull(sequence.confirm())
    }

    @Test
    fun `distant or expired tap starts a new sequence`() {
        val sequence = TapSequence(300, 20)
        sequence.record(0, 10f, 10f, 3)
        assertEquals(1, sequence.begin(301, 10f, 10f)?.count)
        sequence.record(310, 10f, 10f, 3)
        assertEquals(1, sequence.begin(400, 40f, 10f)?.count)
        assertNull(sequence.confirm())
    }

    @Test
    fun `competing gesture cancels pending taps`() {
        val sequence = TapSequence(300, 20)
        sequence.record(0, 10f, 10f, 3)
        sequence.cancel()
        assertNull(sequence.confirm())
        assertEquals(1, sequence.record(500, 10f, 10f, 1)?.count)
    }

    @Test
    fun `double only mode executes without third tap delay`() {
        val sequence = TapSequence(300, 20)
        assertNull(sequence.record(0, 10f, 10f, 2))
        assertEquals(2, sequence.record(120, 10f, 10f, 2)?.count)
        assertNull(sequence.confirm())
    }
}
