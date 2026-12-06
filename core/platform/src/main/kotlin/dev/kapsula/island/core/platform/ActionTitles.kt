package dev.kapsula.island.core.platform

import android.content.Context
import androidx.annotation.StringRes
import dev.kapsula.island.core.model.ActionCatalog

/**
 * Переводимые названия действий жеста (S6). [ActionCatalog] остаётся данными с русскими
 * значениями по умолчанию, а интерфейс показывает строки из ресурсов этого модуля.
 *
 * Ключ ресурса — `action_<id действия>_title` и `action_<id действия>_subtitle`; то же
 * правило действует для пояснений. Новое действие требует двух строк в `values/`
 * и `values-ru/` и записей в [Titles] и [Subtitles].
 */
object ActionTitles {

    /** Ресурс названия действия; null — такого действия нет в каталоге. */
    @StringRes
    fun titleRes(id: String): Int? = Titles[id]

    /** Ресурс пояснения действия; null — такого действия нет в каталоге. */
    @StringRes
    fun subtitleRes(id: String): Int? = Subtitles[id]

    /**
     * Название действия на языке интерфейса. Для действия вне каталога — исходное
     * название из каталога (если оно там есть) либо сам идентификатор.
     */
    fun title(
        context: Context,
        id: String,
    ): String = titleRes(id)?.let(context::getString) ?: ActionCatalog.find(id)?.title ?: id

    /** Пояснение действия на языке интерфейса; запасной вариант — как у [title]. */
    fun subtitle(
        context: Context,
        id: String,
    ): String = subtitleRes(id)?.let(context::getString) ?: ActionCatalog.find(id)?.subtitle ?: id

    /** Соответствие «действие → название»; порядок — как в [ActionCatalog.ALL]. */
    private val Titles: Map<String, Int> =
        mapOf(
            "rules" to R.string.action_rules_title,
            "companion_swap" to R.string.action_companion_swap_title,
            "widgets" to R.string.action_widgets_title,
            "island_expand" to R.string.action_island_expand_title,
            "island_collapse" to R.string.action_island_collapse_title,
            "none" to R.string.action_none_title,
            "media_toggle" to R.string.action_media_toggle_title,
            "media_next" to R.string.action_media_next_title,
            "media_previous" to R.string.action_media_previous_title,
            "media_seek_forward" to R.string.action_media_seek_forward_title,
            "media_seek_back" to R.string.action_media_seek_back_title,
            "volume_up" to R.string.action_volume_up_title,
            "volume_down" to R.string.action_volume_down_title,
            "volume_mute" to R.string.action_volume_mute_title,
            "open_app" to R.string.action_open_app_title,
            "app_shortcut" to R.string.action_app_shortcut_title,
            "search" to R.string.action_search_title,
            "nav_back" to R.string.action_nav_back_title,
            "nav_home" to R.string.action_nav_home_title,
            "nav_recents" to R.string.action_nav_recents_title,
            "nav_shade" to R.string.action_nav_shade_title,
            "nav_quick_settings" to R.string.action_nav_quick_settings_title,
            "lock_screen" to R.string.action_lock_screen_title,
            "screenshot" to R.string.action_screenshot_title,
            "torch" to R.string.action_torch_title,
            "wifi" to R.string.action_wifi_title,
            "bluetooth" to R.string.action_bluetooth_title,
            "settings" to R.string.action_settings_title,
        )

    /** Соответствие «действие → пояснение»; порядок — как в [ActionCatalog.ALL]. */
    private val Subtitles: Map<String, Int> =
        mapOf(
            "rules" to R.string.action_rules_subtitle,
            "companion_swap" to R.string.action_companion_swap_subtitle,
            "widgets" to R.string.action_widgets_subtitle,
            "island_expand" to R.string.action_island_expand_subtitle,
            "island_collapse" to R.string.action_island_collapse_subtitle,
            "none" to R.string.action_none_subtitle,
            "media_toggle" to R.string.action_media_toggle_subtitle,
            "media_next" to R.string.action_media_next_subtitle,
            "media_previous" to R.string.action_media_previous_subtitle,
            "media_seek_forward" to R.string.action_media_seek_forward_subtitle,
            "media_seek_back" to R.string.action_media_seek_back_subtitle,
            "volume_up" to R.string.action_volume_up_subtitle,
            "volume_down" to R.string.action_volume_down_subtitle,
            "volume_mute" to R.string.action_volume_mute_subtitle,
            "open_app" to R.string.action_open_app_subtitle,
            "app_shortcut" to R.string.action_app_shortcut_subtitle,
            "search" to R.string.action_search_subtitle,
            "nav_back" to R.string.action_nav_back_subtitle,
            "nav_home" to R.string.action_nav_home_subtitle,
            "nav_recents" to R.string.action_nav_recents_subtitle,
            "nav_shade" to R.string.action_nav_shade_subtitle,
            "nav_quick_settings" to R.string.action_nav_quick_settings_subtitle,
            "lock_screen" to R.string.action_lock_screen_subtitle,
            "screenshot" to R.string.action_screenshot_subtitle,
            "torch" to R.string.action_torch_subtitle,
            "wifi" to R.string.action_wifi_subtitle,
            "bluetooth" to R.string.action_bluetooth_subtitle,
            "settings" to R.string.action_settings_subtitle,
        )
}
