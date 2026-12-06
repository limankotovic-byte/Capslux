package dev.kapsula.island.core.model

/**
 * Вариант для поиска на раскрытом острове (05 §4.1, P-6).
 *
 * [id] — то, что нужно запустить: `app:<пакет>` для приложения и
 * `settings:<intent-action>` для системного экрана. Разбор идентификатора
 * остаётся службе: модель не знает ни о пакетах, ни о намерениях.
 */
data class SearchCandidate(
    val id: String,
    val title: String,
    val subtitle: String,
)

/**
 * Ранжирование поиска (05 §4.1, P-6): «ближайшее совпадение» — это название,
 * которое начинается с запроса, а не просто содержит его. Совпадение в пояснении
 * (имя пакета) идёт последним, чтобы «Настройки» не перебивались пакетом.
 *
 * Сравнение идёт по буквам и цифрам, поэтому «wifi» находит «Wi-Fi», а «настрой»
 * — «Настройки». Функция чистая: её проверяют юнит-тесты, а служба только
 * подставляет список приложений и системных экранов.
 */
object SearchRanking {
    /** Сколько вариантов показываем в карточке: больше в неё не влезает. */
    const val MAX_RESULTS: Int = 4

    /** Совпадения по запросу, ближайшее первым; пустой запрос — первые [limit] подряд. */
    fun rank(
        candidates: List<SearchCandidate>,
        query: String,
        limit: Int = MAX_RESULTS,
    ): List<SearchCandidate> {
        val needle = normalize(query)
        if (needle.isEmpty()) return candidates.take(limit)
        return candidates
            .mapNotNull { candidate -> weight(candidate, needle)?.let { it to candidate } }
            // При равном весе выше название короче: точное попадание лучше длинного.
            .sortedWith(compareBy({ it.first }, { it.second.title.length }))
            .map { it.second }
            .take(limit)
    }

    /**
     * Вес совпадения: 0 — название начинается с запроса, 1 — с запроса начинается
     * одно из слов, 2 — запрос внутри названия, 3 — только в пояснении.
     * `null` — совпадения нет.
     */
    private fun weight(
        candidate: SearchCandidate,
        needle: String,
    ): Int? {
        val title = normalize(candidate.title)
        val words = candidate.title.lowercase().split(WORD_SPLIT)
        return when {
            title.startsWith(needle) -> WEIGHT_PREFIX
            words.any { normalize(it).startsWith(needle) } -> WEIGHT_WORD
            needle in title -> WEIGHT_INSIDE
            needle in normalize(candidate.subtitle) -> WEIGHT_SUBTITLE
            else -> null
        }
    }

    /** Только буквы и цифры в нижнем регистре: так «Wi-Fi» и «wifi» — одно и то же. */
    private fun normalize(value: String): String = value.lowercase().filter { it.isLetterOrDigit() }

    /** Разделители слов в названиях: «Язык и ввод», «Настройки (система)», «Wi-Fi». */
    private val WORD_SPLIT = Regex("[\\s\\-.,()«»]+")

    /** Вес совпадения: меньше — ближе к началу названия. */
    private const val WEIGHT_PREFIX = 0
    private const val WEIGHT_WORD = 1
    private const val WEIGHT_INSIDE = 2
    private const val WEIGHT_SUBTITLE = 3
}
