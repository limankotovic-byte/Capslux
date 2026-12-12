package dev.kapsula.island.service.media

import java.io.ByteArrayInputStream
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class ArtworkTest {
    @Test
    fun fragmentedReadsRespectTheLimitAndRejectOversize() {
        val bytes = ByteArray(70_001) { it.toByte() }
        val input = object : ByteArrayInputStream(bytes) {
            override fun read(buffer: ByteArray, off: Int, len: Int): Int =
                super.read(buffer, off, minOf(113, len))
        }
        assertArrayEquals(bytes, readArtwork(input, bytes.size))
        assertNull(readArtwork(bytes.inputStream(), bytes.size - 1))
        assertNull(readArtwork(byteArrayOf().inputStream(), bytes.size))
        assertEquals(1, artworkSample(512))
        assertEquals(16, artworkSample(4097))
    }
}
