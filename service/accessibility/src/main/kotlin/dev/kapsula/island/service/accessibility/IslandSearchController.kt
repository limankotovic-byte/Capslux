package dev.kapsula.island.service.accessibility

import android.content.Context
import android.content.Intent
import android.provider.Settings
import dev.kapsula.island.core.common.log.KapsulaLog
import dev.kapsula.island.core.model.SearchCandidate
import dev.kapsula.island.core.model.SearchRanking
import dev.kapsula.island.core.platform.AppDirectory
import dev.kapsula.island.core.render.SearchHit
import dev.kapsula.island.service.overlay.OverlayEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Поиск на раскрытом острове (05 §4.1, P-6; F-16).
 *
 * Ищем там, где система отдаёт данные любому приложению: запускаемые приложения
 * и экраны «Настроек». Выбор запускает приложение или системный экран и сразу
 * сворачивает карточку — как обычное действие жеста.
 *
 * Контакты (`ContactsContract`) требуют разрешения `READ_CONTACTS`: его нет
 * в списке доступов проекта, поэтому контакты в поиск пока не входят
 * (отмечено в `CHANGELOG.md`).
 */
class IslandSearchController(
    private val context: Context,
    private val engine: OverlayEngine,
    private val scope: CoroutineScope,
    private val launchPackage: (String) -> Boolean,
) : OverlayEngine.SearchListener {

    private var candidates: List<SearchCandidate> = emptyList()
    private var hits: List<SearchHit> = emptyList()
    private var query: String = ""

    /** Открыть поиск: действие «Поиск» или жест, назначенный на него. */
    fun open(): Boolean {
        engine.searchListener = this
        if (!engine.beginSearch()) {
            KapsulaLog.d(TAG, "поиск недоступен: остров скрыт")
            return false
        }
        onQueryChanged("")
        // Список приложений читаем в фоне: главный поток службы держит окна оверлея.
        if (candidates.isEmpty()) loadInBackground()
        return true
    }

    /**
     * Загрузка списка: `queryIntentActivities` и метки пакетов — работа не для
     * главного потока (иначе система убивает службу по ANR). Пока список грузится,
     * карточка уже открыта и показывает подсказку.
     */
    private fun loadInBackground() {
        scope.launch(Dispatchers.Default) {
            val loaded = loadCandidates()
            withContext(Dispatchers.Main) {
                candidates = loaded
                KapsulaLog.d(TAG, "список готов, вариантов: ${candidates.size}")
                onQueryChanged(query)
            }
        }
    }

    override fun onQueryChanged(query: String) {
        this.query = query
        hits =
            SearchRanking.rank(candidates, query).map { candidate ->
                SearchHit(id = candidate.id, title = candidate.title, subtitle = candidate.subtitle)
            }
        engine.showSearchResults(hits)
        // Строка в журнале: по ней видно, что искали и сколько нашлось (диагностика P-6).
        KapsulaLog.d(TAG, "поиск «${query.take(MAX_LOGGED_QUERY)}»: совпадений ${hits.size}")
    }

    /** «Поиск» на клавиатуре запускает ближайшее совпадение (первое в списке). */
    override fun onSubmit() {
        val first = hits.firstOrNull() ?: return
        launch(first.id)
    }

    override fun onPick(id: String) {
        launch(id)
    }

    /** Запуск выбранного варианта: приложение или системный экран «Настроек». */
    private fun launch(id: String): Boolean {
        val done =
            when {
                id.startsWith(APP_PREFIX) -> launchPackage(id.removePrefix(APP_PREFIX))
                id.startsWith(SETTINGS_PREFIX) -> openSettings(id.removePrefix(SETTINGS_PREFIX))
                else -> false
            }
        if (done) {
            engine.collapse()
        } else {
            KapsulaLog.w(TAG, "не удалось запустить «$id»")
        }
        return done
    }

    private fun loadCandidates(): List<SearchCandidate> {
        val apps =
            AppDirectory.launchable(context, withIcons = false).map { app ->
                SearchCandidate(id = APP_PREFIX + app.packageName, title = app.label, subtitle = app.packageName)
            }
        return apps + settingsScreens()
    }

    /** Подписи системных экранов берём из ресурсов: их видит пользователь в результатах поиска. */
    private fun settingsScreens(): List<SearchCandidate> {
        val subtitle = context.getString(R.string.accessibility_search_settings_subtitle)
        return SETTINGS_SCREENS.map { screen ->
            SearchCandidate(
                id = SETTINGS_PREFIX + screen.action,
                title = context.getString(screen.title),
                subtitle = subtitle,
            )
        }
    }

    private fun openSettings(action: String): Boolean =
        runCatching {
            context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        }.getOrDefault(false)

    /** Системный экран «Настроек»: подпись из ресурсов и действие, которое его открывает. */
    private data class SettingsScreen(
        val title: Int,
        val action: String,
    )

    private companion object {
        const val TAG = "KapsulaSearch"
        const val MAX_LOGGED_QUERY = 32
        const val APP_PREFIX = "app:"
        const val SETTINGS_PREFIX = "settings:"

        /** Системные экраны, которые открываются без разрешений (05 §4.1, P-6). */
        val SETTINGS_SCREENS: List<SettingsScreen> =
            listOf(
                SettingsScreen(R.string.accessibility_search_wifi, Settings.Panel.ACTION_WIFI),
                SettingsScreen(R.string.accessibility_search_bluetooth, Settings.ACTION_BLUETOOTH_SETTINGS),
                SettingsScreen(R.string.accessibility_search_display, Settings.ACTION_DISPLAY_SETTINGS),
                SettingsScreen(R.string.accessibility_search_sound, Settings.ACTION_SOUND_SETTINGS),
                SettingsScreen(R.string.accessibility_search_battery, Settings.ACTION_BATTERY_SAVER_SETTINGS),
                SettingsScreen(R.string.accessibility_search_apps, Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS),
                SettingsScreen(R.string.accessibility_search_storage, Settings.ACTION_INTERNAL_STORAGE_SETTINGS),
                SettingsScreen(R.string.accessibility_search_language, Settings.ACTION_INPUT_METHOD_SETTINGS),
                SettingsScreen(
                    R.string.accessibility_search_accessibility,
                    Settings.ACTION_ACCESSIBILITY_SETTINGS,
                ),
                SettingsScreen(R.string.accessibility_search_privacy, Settings.ACTION_PRIVACY_SETTINGS),
                SettingsScreen(R.string.accessibility_search_about, Settings.ACTION_DEVICE_INFO_SETTINGS),
            )
    }
}
