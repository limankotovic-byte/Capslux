package dev.kapsula.island.core.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Лирика: LRC, обычный текст и выбор текущей строки (05 §2). */
class LyricsParserTest {
    @Test
    fun `LRC разбирается с метками времени`() {
        val lyrics =
            LyricsParser.parse(
                """
                [ar:Kapsula]
                [00:12.50]Первая строка
                [00:20.5]Вторая строка
                """.trimIndent(),
            )

        assertTrue(lyrics?.synced == true)
        assertEquals(2, lyrics?.lines?.size)
        assertEquals(12_500L, lyrics?.lines?.get(0)?.atMs)
        assertEquals("Первая строка", lyrics?.lines?.get(0)?.text)
        assertEquals(20_500L, lyrics?.lines?.get(1)?.atMs)
    }

    @Test
    fun `несколько меток в одной строке дают несколько строк лирики`() {
        val lyrics = LyricsParser.parse("[00:01.00][00:10.00]Припев")

        assertEquals(2, lyrics?.lines?.size)
        assertEquals(listOf(1_000L, 10_000L), lyrics?.lines?.map(LyricLine::atMs))
    }

    @Test
    fun `обычный текст сохраняет порядок и не считается синхронизированным`() {
        val lyrics = LyricsParser.parse("Третья строка\nПервая строка\n\nВторая строка")

        assertFalse(lyrics?.synced == true)
        assertEquals(listOf("Третья строка", "Первая строка", "Вторая строка"), lyrics?.lines?.map(LyricLine::text))
        assertEquals(-1, lyrics?.indexAt(5_000L))
    }

    @Test
    fun `текущая строка выбирается по позиции воспроизведения`() {
        val lyrics = LyricsParser.parse("[00:00.00]Раз\n[00:05.00]Два\n[00:10.00]Три")

        assertEquals(0, lyrics?.indexAt(0L))
        assertEquals(1, lyrics?.indexAt(6_000L))
        assertEquals(2, lyrics?.indexAt(60_000L))
        assertEquals(listOf("Два", "Три"), lyrics?.around(6_000L))
    }

    @Test
    fun `пустая лирика не создаёт объект`() {
        assertNull(LyricsParser.parse(null))
        assertNull(LyricsParser.parse(""))
        assertNull(LyricsParser.parse("\n\n"))
    }

    @Test
    fun `длинная лирика обрезается`() {
        val text = (1..500).joinToString("\n") { line -> "[00:${line / 60}:00]Строка $line" }

        assertEquals(200, LyricsParser.parse(text)?.lines?.size)
    }
}
