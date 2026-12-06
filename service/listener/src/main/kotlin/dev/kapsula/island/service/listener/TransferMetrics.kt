package dev.kapsula.island.service.listener

import android.content.Context
import java.util.Locale

private val sizePair =
    Regex(
        """(\d+(?:[.,]\d+)?)\s*(КБ|МБ|ГБ|KB|MB|GB|KiB|MiB|GiB|КиБ|МиБ|ГиБ)""" +
            """\s*(?:из|of|/)\s*""" +
            """(\d+(?:[.,]\d+)?)\s*(КБ|МБ|ГБ|KB|MB|GB|KiB|MiB|GiB|КиБ|МиБ|ГиБ)""",
        RegexOption.IGNORE_CASE,
    )

private val units =
    mapOf(
        "КБ" to KILO,
        "KB" to KILO,
        "КИБ" to KIBI,
        "KIB" to KIBI,
        "МБ" to MEGA,
        "MB" to MEGA,
        "МИБ" to MEBI,
        "MIB" to MEBI,
        "ГБ" to GIGA,
        "GB" to GIGA,
        "ГИБ" to GIBI,
        "GIB" to GIBI,
    )

/** Размер файла из текста уведомления; null, если приложение печатает только проценты. */
internal fun parseSizes(vararg texts: String): TransferSizes? =
    texts.firstNotNullOfOrNull { text ->
        val match = sizePair.find(text) ?: return@firstNotNullOfOrNull null
        val done = match.groupValues[GROUP_DONE].toBytes(match.groupValues[GROUP_DONE_UNIT])
        val total = match.groupValues[GROUP_TOTAL].toBytes(match.groupValues[GROUP_TOTAL_UNIT])
        sizesOf(done, total)
    }

/**
 * Ограниченный текстовый разбор процента (ТЗ §6.4): «68 %», «68%», «68,5 %».
 * Вызывается только для уведомлений, уже распознанных как передача, поэтому
 * случайное «50 %» в обычном сообщении сюда не попадает. Уровень доверия ниже.
 */
internal fun parsePercent(vararg texts: String): Float? =
    texts.firstNotNullOfOrNull { text ->
        if (percentPair.containsMatchIn(text)) return@firstNotNullOfOrNull null
        val match = percentPattern.find(text) ?: return@firstNotNullOfOrNull null
        val value = match.groupValues[GROUP_PERCENT].replace(',', '.').toFloatOrNull()
        value?.takeIf { it in PERCENT_MIN..PERCENT_MAX }?.div(PERCENT_MAX)
    }

/** «50 % из 100 %» — доля внутри строки, а не прогресс этапа: не принимаем как процент. */
private val percentPair = Regex("%\\s*(?:из|of)\\s*\\d?", RegexOption.IGNORE_CASE)
private val percentPattern = Regex("""(?<![\p{N}.,+\-−])(\d{1,3}(?:[.,]\d+)?)\s*%""")
private const val GROUP_PERCENT = 1
private const val PERCENT_MIN = 0f
private const val PERCENT_MAX = 100f

private fun sizesOf(
    done: Long?,
    total: Long?,
): TransferSizes? {
    val valid = done != null && total != null && total > 0L
    return if (valid && done <= total) TransferSizes(done, total) else null
}

private fun String.toBytes(unit: String): Long? {
    val value = replace(',', '.').toDoubleOrNull()
    val multiplier = units[unit.uppercase(Locale.ROOT)]
    return if (value == null || multiplier == null) null else (value * multiplier).toLong()
}

/** Десятичные единицы, как у Android и браузеров; двоичные встречаются в загрузчиках. */
private const val KILO = 1_000.0
private const val KIBI = 1_024.0
private const val MEGA = 1_000_000.0
private const val MEBI = 1_048_576.0
private const val GIGA = 1_000_000_000.0
private const val GIBI = 1_073_741_824.0

/** Короткая подпись размера без лишних нулей: «48 МБ», «1,2 ГБ». */
internal fun formatSize(
    context: Context,
    bytes: Long,
): String = when {
    bytes >= GIGABYTE -> context.getString(R.string.transfer_size_gb, decimal(bytes / GIGABYTE))
    bytes >= MEGABYTE -> context.getString(R.string.transfer_size_mb, decimal(bytes / MEGABYTE))
    else -> context.getString(R.string.transfer_size_kb, decimal(bytes / KILOBYTE))
}

internal fun formatSpeed(
    context: Context,
    bytesPerSecond: Float,
): String = when {
    bytesPerSecond >= GIGABYTE -> context.getString(R.string.transfer_speed_gb, decimal(bytesPerSecond / GIGABYTE))
    bytesPerSecond >= MEGABYTE -> context.getString(R.string.transfer_speed_mb, decimal(bytesPerSecond / MEGABYTE))
    else -> context.getString(R.string.transfer_speed_kb, decimal(bytesPerSecond / KILOBYTE))
}

private fun decimal(value: Float): String =
    String.format(Locale.getDefault(), if (value < SINGLE_DIGIT) "%.1f" else "%.0f", value)

private const val SINGLE_DIGIT = 10f
private const val KILOBYTE = 1_000f
private const val MEGABYTE = 1_000_000f
private const val GIGABYTE = 1_000_000_000f

private const val GROUP_DONE = 1
private const val GROUP_DONE_UNIT = 2
private const val GROUP_TOTAL = 3
private const val GROUP_TOTAL_UNIT = 4
