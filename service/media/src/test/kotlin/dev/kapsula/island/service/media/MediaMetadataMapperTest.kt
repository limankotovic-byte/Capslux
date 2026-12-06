package dev.kapsula.island.service.media

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class MediaMetadataMapperTest {

    private fun mapperFor(metadata: Map<String, Any?>): MediaMetadataMapper =
        MediaMetadataMapper { key -> metadata[key] }

    @Test
    fun `название, исполнитель и альбом переносятся`() {
        val info = mapperFor(
            mapOf(
                MediaMetadataMapper.KEY_TITLE to "Track",
                MediaMetadataMapper.KEY_ARTIST to "Artist",
                MediaMetadataMapper.KEY_ALBUM to "Album",
            ),
        ).toMediaInfo("com.player")

        assertEquals("Track", info.title)
        assertEquals("Artist", info.artist)
        assertEquals("Album", info.album)
        assertEquals("com.player", info.packageName)
    }

    @Test
    fun `исполнитель альбома используется как запасной`() {
        val info = mapperFor(mapOf(MediaMetadataMapper.KEY_ALBUM_ARTIST to "Album artist")).toMediaInfo("p")

        assertEquals("Album artist", info.artist)
    }

    @Test
    fun `обложка берётся из первого непустого URI`() {
        val info = mapperFor(
            mapOf(
                MediaMetadataMapper.KEY_ART_URI to "",
                MediaMetadataMapper.KEY_ALBUM_ART_URI to "https://example.org/a.png",
            ),
        ).toMediaInfo("p")

        assertEquals("https://example.org/a.png", info.artworkUri)
    }

    @Test
    fun `длительность и позиция читаются как миллисекунды`() {
        val info = mapperFor(
            mapOf(
                MediaMetadataMapper.KEY_TITLE to "Track",
                MediaMetadataMapper.KEY_DURATION to 90_000L,
            ),
        ).toMediaInfo("p").copy(positionMs = 30_000L)

        assertTrue(info.hasProgress)
        assertEquals(1f / 3f, info.progress, 0.001f)
        assertEquals("Paused", info.state)
    }

    @Test
    fun `без длительности прогресса нет`() {
        val info = mapperFor(mapOf(MediaMetadataMapper.KEY_TITLE to "Track")).toMediaInfo("p")

        assertFalse(info.hasProgress)
        assertEquals(0f, info.progress)
        assertNull(info.artworkUri)
    }
}
