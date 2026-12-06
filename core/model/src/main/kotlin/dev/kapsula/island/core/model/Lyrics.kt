package dev.kapsula.island.core.model

/** Одна строка лирики: время появления (0 — без синхронизации) и текст. */
data class LyricLine(
    val atMs: Long,
    val text: String,
)

/**
 * Лирика трека (05 §2). Синхронизированная (LRC) позволяет подсветить текущую строку,
 * обычный текст показывается как есть с начала.
 */
data class Lyrics(
    val lines: List<LyricLine>,
    val synced: Boolean,
) {
    /** Индекс строки, которая звучит в позиции [positionMs]; -1 — синхронизации нет. */
    fun indexAt(positionMs: Long): Int {
        if (!synced || lines.isEmpty()) return -1
        val index = lines.indexOfLast { it.atMs <= positionMs }
        return if (index < 0) 0 else index
    }

    /** Текущая и следующая строки для карточки; пустой список — показывать нечего. */
    fun around(positionMs: Long): List<String> {
        val start = if (synced) indexAt(positionMs) else 0
        return lines.drop(start).take(MAX_CARD_LINES).map(LyricLine::text)
    }

    private companion object {
        /** В карточку влезает две строки: текущая и следующая. */
        const val MAX_CARD_LINES = 2
    }
}

/**
 * Разбор лирики из метаданных плеера (05 §2): LRC с метками `[mm:ss.xx]` или обычный
 * текст. Формат не навязывается — читаем то, что отдал плеер.
 */
object LyricsParser {
    private const val MAX_LINES = 200
    private val TIMESTAMP = Regex("""\[(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?]""")
    private const val ZERO_MS = 0L
    private const val MILLIS_IN_SECOND = 1_000L
    private const val MILLIS_IN_MINUTE = 60_000L
    private const val TENTH_MS = 100L
    private const val HUNDREDTH_MS = 10L
    private const val MILLIS_DIGITS = 3
    private const val FRACTION_GROUP = 3
    private const val TENTH_DIGITS = 1
    private const val HUNDREDTH_DIGITS = 2

    fun parse(raw: String?): Lyrics? {
        val text = raw?.trim().orEmpty()
        val synced = text.isNotEmpty() && TIMESTAMP.containsMatchIn(text)
        val lines =
            when {
                text.isEmpty() -> emptyList()
                synced -> parseSynced(text)
                else -> parsePlain(text)
            }
        return lines.takeIf(List<LyricLine>::isNotEmpty)?.let { Lyrics(lines = it, synced = synced) }
    }

    /** Обычный текст: порядок строк — авторский, ничего не сортируем. */
    private fun parsePlain(text: String): List<LyricLine> =
        text
            .lineSequence()
            .map(String::trim)
            .filter(String::isNotEmpty)
            .take(MAX_LINES)
            .map { line -> LyricLine(atMs = 0L, text = line) }
            .toList()

    /** LRC: строки с метками времени, сортировка устойчивая — при равном времени порядок сохраняется. */
    private fun parseSynced(text: String): List<LyricLine> {
        val result = ArrayList<LyricLine>()
        text.lineSequence().forEach { source ->
            val line = source.trim()
            if (line.isEmpty()) return@forEach
            val matches = TIMESTAMP.findAll(line).toList()
            if (matches.isEmpty()) return@forEach
            val content = line.substring(matches.last().range.last + 1).trim()
            if (content.isEmpty()) return@forEach
            matches.forEach { match -> result += LyricLine(atMs = toMillis(match), text = content) }
        }
        return result
            .sortedWith(compareBy(LyricLine::atMs))
            .distinct()
            .take(MAX_LINES)
    }

    private fun toMillis(match: MatchResult): Long {
        val minutes = match.groupValues[1].toLongOrNull() ?: ZERO_MS
        val seconds = match.groupValues[2].toLongOrNull() ?: ZERO_MS
        val fraction = match.groupValues[FRACTION_GROUP]
        val millis =
            when (fraction.length) {
                0 -> ZERO_MS
                TENTH_DIGITS -> fraction.toLong() * TENTH_MS
                HUNDREDTH_DIGITS -> fraction.toLong() * HUNDREDTH_MS
                else -> fraction.take(MILLIS_DIGITS).toLong()
            }
        return minutes * MILLIS_IN_MINUTE + seconds * MILLIS_IN_SECOND + millis
    }
}
