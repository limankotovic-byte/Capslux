package dev.kapsula.island.service.widget

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import dev.kapsula.island.core.model.WidgetSettings

/** Провайдер виджета, который можно поставить на остров. */
data class WidgetProvider(
    /** `ComponentName.flattenToString()`: строку можно сохранить в настройки и бэкп. */
    val key: String,
    /** Человекочитаемая подпись провайдера — то, что видит пользователь в списке. */
    val label: String,
)

/**
 * Хост виджетов острова (05 §4.1, P-4; критерий F-14 «виджет отображается,
 * обновляется и принимает нажатия»).
 *
 * Один и тот же [HOST_ID] использует и экран привязки, и оверлей: система
 * хранит привязку виджета за парой «пакет + host id», поэтому id виджета,
 * сохранённый в настройках, действует в любом экземпляре хоста этого процесса.
 *
 * Слушать обновления провайдеров ([start]) нужно только пока хост показывает
 * виджеты: приёмник держится в контексте, и без [stop] экран остался бы в памяти.
 */
class WidgetHost(
    private val hostContext: Context,
) : AppWidgetHost(hostContext, HOST_ID) {

    private var listening = false

    /**
     * Провайдеры, установленные в системе, по алфавиту. Системные (часы,
     * музыка и т. п.) тоже попадают в список — пользователь вправе выбрать их.
     */
    fun providers(): List<WidgetProvider> {
        val manager = AppWidgetManager.getInstance(hostContext)
        return runCatching { manager.installedProviders }
            .getOrDefault(emptyList())
            .mapNotNull { info -> describe(info) }
            .distinctBy { provider -> provider.key }
            .sortedBy { provider -> provider.label.lowercase() }
    }

    /** Начать слушать обновления: без этого система не пришлёт новые `RemoteViews`. */
    fun start() {
        if (listening) return
        startListening()
        listening = true
    }

    /** Перестать слушать: обязательно звать при уходе с экрана и при уничтожении оверлея. */
    fun stop() {
        if (!listening) return
        stopListening()
        listening = false
    }

    /**
     * Готовая вьюха виджета для карточки острова.
     *
     * `null` — id не выделялся этим приложением, привязка не состоялась или
     * провайдер уже удалён (приложение виджета обновили или удалили):
     * вместо пустой заглушки вызывающий показывает «виджет недоступен».
     */
    fun createView(appWidgetId: Int): AppWidgetHostView? =
        appWidgetId
            .takeUnless { id -> id == WidgetSettings.NO_WIDGET }
            ?.let { id -> providerInfo(id) }
            ?.let { info -> runCatching { createView(hostContext, appWidgetId, info) }.getOrNull() }

    /**
     * Провайдер, к которому привязан id: подпись для экрана настроек и оверлея.
     * `null` — id пуст, ещё не привязан или провайдер исчез из системы.
     */
    fun provider(appWidgetId: Int): WidgetProvider? =
        appWidgetId
            .takeUnless { id -> id == WidgetSettings.NO_WIDGET }
            ?.let { id -> providerInfo(id) }
            ?.let { info -> describe(info) }

    /** Привязан ли id к провайдеру — то есть выдал ли системный диалог разрешение. */
    fun isBound(appWidgetId: Int): Boolean = providerInfo(appWidgetId) != null

    /**
     * Проверить показываемые виджеты перед раскрытием карточки: живы ли провайдеры.
     *
     * `AppWidgetHost` не умеет просить провайдера перестроить разметку — свежие
     * `RemoteViews` присылает сам провайдер, а система отдаёт текущее состояние
     * при создании вьюхи. Поэтому «обновление» на экране делает вызывающий через
     * [createView], а этот метод отвечает на вопрос «есть ли что показывать».
     *
     * @return true, если хоть один виджет этого хоста привязан и его провайдер на месте.
     */
    fun update(): Boolean = getAppWidgetIds().any { appWidgetId -> providerInfo(appWidgetId) != null }

    /** Информация о провайдере привязанного id; исключения системы наружу не пробрасываем. */
    private fun providerInfo(appWidgetId: Int): AppWidgetProviderInfo? {
        if (appWidgetId == WidgetSettings.NO_WIDGET) return null
        val manager = AppWidgetManager.getInstance(hostContext)
        // Без привязки система вернёт null, а на «чужой» id — SecurityException.
        return runCatching { manager.getAppWidgetInfo(appWidgetId) }.getOrNull()
    }

    /** Описание провайдера для списка: подпись из манифеста, имя пакета как запасной вариант. */
    private fun describe(info: AppWidgetProviderInfo): WidgetProvider? {
        val component = info.provider ?: return null
        val label = runCatching { info.loadLabel(hostContext.packageManager) }.getOrNull()?.toString()
        return WidgetProvider(
            key = component.flattenToString(),
            label = label?.takeIf { text -> text.isNotBlank() } ?: component.packageName,
        )
    }

    companion object {
        /** Идентификатор хоста острова: «KA» — ищем в бэкапе и логах по нему. */
        const val HOST_ID: Int = 0x4B41
    }
}
