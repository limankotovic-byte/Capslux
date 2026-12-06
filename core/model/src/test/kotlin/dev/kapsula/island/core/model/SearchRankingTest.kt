package dev.kapsula.island.core.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Ранжирование поиска на острове (05 §4.1, P-6; F-16). */
class SearchRankingTest {
    private val candidates =
        listOf(
            candidate("app:chrome", "Chrome", "com.android.chrome"),
            candidate("app:clock", "Часы", "com.android.deskclock"),
            candidate("app:settings", "Настройки", "com.android.settings"),
            candidate("settings:display", "Экран", "Настройки системы"),
            candidate("settings:wifi", "Wi-Fi", "Настройки системы"),
            candidate("app:telegram", "Telegram", "org.telegram.messenger"),
        )

    @Test
    fun `название с начала запроса идёт первым`() {
        val hits = SearchRanking.rank(candidates, "нас")

        // «Настройки» — совпадение в названии; системные экраны — только в пояснении
        // «Настройки системы», поэтому идут следом и между собой неразличимы.
        assertEquals("app:settings", hits.first().id)
        assertEquals(listOf("settings:display", "settings:wifi"), hits.drop(1).map { it.id })
    }

    @Test
    fun `совпадение в имени пакета идёт последним`() {
        val hits = SearchRanking.rank(candidates, "clock")

        // «Часы» не латиницей, совпадение только в пакете com.android.deskclock.
        assertEquals(listOf("app:clock"), hits.map { it.id })
    }

    @Test
    fun `поиск не зависит от регистра`() {
        assertEquals(SearchRanking.rank(candidates, "CHROME"), SearchRanking.rank(candidates, "chrome"))
    }

    @Test
    fun `дефис и регистр не мешают поиску`() {
        // «wifi» находит «Wi-Fi»: сравнение идёт только по буквам и цифрам.
        assertEquals(listOf("settings:wifi"), SearchRanking.rank(candidates, "wifi").map { it.id })
        assertEquals(listOf("settings:wifi"), SearchRanking.rank(candidates, "WI-FI").map { it.id })
    }

    @Test
    fun `пустой запрос показывает первые варианты`() {
        assertEquals(4, SearchRanking.rank(candidates, "").size)
        assertEquals("app:chrome", SearchRanking.rank(candidates, "").first().id)
        assertEquals(2, SearchRanking.rank(candidates, "   ", limit = 2).size)
    }

    @Test
    fun `количество вариантов ограничено карточкой`() {
        assertTrue(SearchRanking.rank(candidates, "а").size <= SearchRanking.MAX_RESULTS)
        assertEquals(1, SearchRanking.rank(candidates, "а", limit = 1).size)
    }

    @Test
    fun `без совпадений список пуст`() {
        assertTrue(SearchRanking.rank(candidates, "нет такого").isEmpty())
    }

    @Test
    fun `пояснение участвует в поиске последним`() {
        val hits = SearchRanking.rank(candidates, "org.telegram")

        assertEquals(listOf("app:telegram"), hits.map { it.id })
    }

    private fun candidate(
        id: String,
        title: String,
        subtitle: String,
    ): SearchCandidate = SearchCandidate(id = id, title = title, subtitle = subtitle)
}
