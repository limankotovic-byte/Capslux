package dev.kapsula.island.service.actions

import android.accessibilityservice.AccessibilityService
import android.media.AudioManager
import android.util.Log
import dev.kapsula.island.core.common.log.KapsulaLog
import dev.kapsula.island.core.model.ActionSpec
import dev.kapsula.island.core.model.GestureType
import dev.kapsula.island.service.media.MediaControls

/**
 * Исполнитель действий жеста (09 Этап 4; 04 §4.3): навигация, медиа, звук, железо, связь.
 *
 * Всё, что можно сделать публичным API Android, делается сразу. Невыполнимое действие
 * возвращает false, и оверлей применяет поведение по умолчанию, а в журнал пишется причина.
 */
class ActionExecutor(
    private val service: AccessibilityService,
    private val media: MediaControls,
    private val island: IslandActions,
) {

    /** Действия самого острова: раскрыть, свернуть, поменять местами со второй капсулой. */
    interface IslandActions {
        fun expand(): Boolean

        fun collapse(): Boolean

        /** Поменять основную капсулу и вторую местами (05 §4.1, P-2). */
        fun swapCompanion(): Boolean
    }

    private val audio: AudioManager? = service.getSystemService(AudioManager::class.java)
    private val device = DeviceActions(service)

    /**
     * Движок правил (05 §4.1, P-8): подключается службой после создания исполнителя,
     * потому что правила выполняют действия через этот же исполнитель.
     */
    var rulesEngine: RulesEngine? = null

    /** Поле поиска на раскрытом острове (05 §4.1, P-6) — подключается службой. */
    var search: (() -> Boolean)? = null

    /** Виджет на раскрытом острове (05 §4.1, P-4) — подключается службой. */
    var widgets: (() -> Boolean)? = null

    /** Простые действия без параметров: id → обработчик. */
    private val handlers: Map<String, () -> Boolean> =
        mapOf(
            "island_expand" to island::expand,
            "island_collapse" to island::collapse,
            "companion_swap" to island::swapCompanion,
            "nav_back" to { global(AccessibilityService.GLOBAL_ACTION_BACK) },
            "nav_home" to { global(AccessibilityService.GLOBAL_ACTION_HOME) },
            "nav_recents" to { global(AccessibilityService.GLOBAL_ACTION_RECENTS) },
            "nav_shade" to { global(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS) },
            "nav_quick_settings" to { global(AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS) },
            "lock_screen" to { global(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN) },
            "screenshot" to device::takeScreenshot,
            "media_toggle" to { media.control(MediaControls.Control.PLAY_PAUSE) },
            "media_next" to { media.control(MediaControls.Control.NEXT) },
            "media_previous" to { media.control(MediaControls.Control.PREVIOUS) },
            "media_seek_forward" to { media.seekRelative(SEEK_STEP_MS) },
            "media_seek_back" to { media.seekRelative(-SEEK_STEP_MS) },
            "volume_up" to { adjustVolume(AudioManager.ADJUST_RAISE) },
            "volume_down" to { adjustVolume(AudioManager.ADJUST_LOWER) },
            "volume_mute" to { adjustVolume(AudioManager.ADJUST_TOGGLE_MUTE) },
            "torch" to device::toggleTorch,
            "wifi" to device::wifi,
            "bluetooth" to device::bluetooth,
            "settings" to device::openKapsula,
        )

    fun execute(action: ActionSpec): Boolean = runCatching { dispatch(action) }
        .onFailure { Log.w(TAG, "действие ${action.id} не выполнено: ${it.message}") }
        .getOrDefault(false)

    private fun dispatch(action: ActionSpec): Boolean =
        when (action.id) {
            "none" -> true
            RulesEngine.ACTION_RULES -> rulesEngine?.apply(
                GestureType.entries.firstOrNull { it.name == action.params["gesture"] },
            ) ?: logUnavailable(action.id)
            "open_app" -> device.openPackage(action.params["package"].orEmpty())
            "app_shortcut" ->
                device.openShortcut(
                    packageName = action.params["package"].orEmpty(),
                    shortcutId = action.params["shortcut"].orEmpty(),
                )
            "search" -> search?.invoke() ?: logUnavailable(action.id)
            "widgets" -> widgets?.invoke() ?: logUnavailable(action.id)
            else -> {
                val handler = handlers[action.id]
                if (handler == null) {
                    logUnavailable(action.id)
                } else {
                    handler()
                }
            }
        }

    /** Действие есть в каталоге, но его пока нечем выполнить: причина уходит в журнал. */
    private fun logUnavailable(id: String): Boolean {
        KapsulaLog.d(TAG, "действие $id пока не реализовано")
        return false
    }

    private fun global(action: Int): Boolean = service.performGlobalAction(action)

    private fun adjustVolume(direction: Int): Boolean {
        val manager = audio ?: return false
        manager.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI)
        return true
    }

    private companion object {
        const val TAG = "KapsulaActions"
        const val SEEK_STEP_MS = 10_000L
    }
}
