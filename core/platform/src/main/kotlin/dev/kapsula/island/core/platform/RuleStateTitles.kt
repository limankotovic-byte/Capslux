package dev.kapsula.island.core.platform

import android.content.Context
import androidx.annotation.StringRes
import dev.kapsula.island.core.model.RuleStateCatalog

/**
 * Переводимые подписи состояний устройства для условий правила (S6). [RuleStateCatalog]
 * остаётся данными с русскими значениями по умолчанию, а интерфейс показывает строки
 * из ресурсов этого модуля.
 *
 * Ключ ресурса — `rule_state_<ключ состояния>_title` и `rule_state_<ключ состояния>_subtitle`.
 * Новое состояние требует двух строк в `values/` и `values-ru/` и записей в [Titles]
 * и [Subtitles].
 */
object RuleStateTitles {

    /** Ресурс названия состояния; null — такого состояния нет в каталоге. */
    @StringRes
    fun titleRes(key: String): Int? = Titles[key]

    /** Ресурс пояснения состояния; null — такого состояния нет в каталоге. */
    @StringRes
    fun subtitleRes(key: String): Int? = Subtitles[key]

    /** Название состояния на языке интерфейса; вне каталога — ключ. */
    fun title(
        context: Context,
        key: String,
    ): String = titleRes(key)?.let(context::getString) ?: RuleStateCatalog.find(key)?.title ?: key

    /** Пояснение состояния на языке интерфейса; вне каталога — ключ. */
    fun subtitle(
        context: Context,
        key: String,
    ): String = subtitleRes(key)?.let(context::getString) ?: RuleStateCatalog.find(key)?.subtitle ?: key

    /** Соответствие «состояние → название»; порядок — как в [RuleStateCatalog.ALL]. */
    private val Titles: Map<String, Int> =
        mapOf(
            "charging" to R.string.rule_state_charging_title,
            "power_save" to R.string.rule_state_power_save_title,
            "silent" to R.string.rule_state_silent_title,
            "screen_off" to R.string.rule_state_screen_off_title,
            "headphones" to R.string.rule_state_headphones_title,
            "battery_low" to R.string.rule_state_battery_low_title,
        )

    /** Соответствие «состояние → пояснение»; порядок — как в [RuleStateCatalog.ALL]. */
    private val Subtitles: Map<String, Int> =
        mapOf(
            "charging" to R.string.rule_state_charging_subtitle,
            "power_save" to R.string.rule_state_power_save_subtitle,
            "silent" to R.string.rule_state_silent_subtitle,
            "screen_off" to R.string.rule_state_screen_off_subtitle,
            "headphones" to R.string.rule_state_headphones_subtitle,
            "battery_low" to R.string.rule_state_battery_low_subtitle,
        )
}
