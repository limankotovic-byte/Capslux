package dev.kapsula.island.service.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import dev.kapsula.island.core.model.WidgetSettings

/**
 * Привязка виджета к острову через системный диалог `ACTION_APPWIDGET_BIND`.
 *
 * Почему именно диалог: `AppWidgetManager.bindAppWidgetIdIfAllowed` без
 * разрешения `BIND_APPWIDGET` возвращает `false` — обычному приложению
 * нельзя привязать виджет самому. Системный диалог спрашивает пользователя
 * и выдаёт разрешение на этот конкретный id, после чего привязка считается
 * состоявшейся и виджет можно показать.
 */
object WidgetBinder {

    /** Код запроса для `Activity.onActivityResult`; снаружи сравнивать именно с ним. */
    const val REQUEST_BIND: Int = 0x4B42

    /**
     * id, выделенный последним [requestBind]. Нужен на случай отмены диалога:
     * результат при отмене приходит без данных, и взять id больше неоткуда,
     * а выделенный id обязан быть освобождён, иначе копится мусор за хостом.
     */
    @Volatile
    private var pendingAppWidgetId: Int = WidgetSettings.NO_WIDGET

    /** Выделить id под будущий виджет (система запоминает его за нашим хостом). */
    fun allocate(host: WidgetHost): Int = host.allocateAppWidgetId()

    /**
     * Открыть системный диалог привязки для провайдера [providerKey]
     * (`ComponentName.flattenToString()` из [WidgetHost.providers]).
     *
     * @return выделенный id; [WidgetSettings.NO_WIDGET], если ключ провайдера битый —
     * в этом случае диалог не открывается и id сразу освобождается.
     */
    fun requestBind(
        activity: Activity,
        host: WidgetHost,
        providerKey: String,
    ): Int {
        val provider = ComponentName.unflattenFromString(providerKey)
        if (provider == null) return WidgetSettings.NO_WIDGET
        val appWidgetId = allocate(host)
        pendingAppWidgetId = appWidgetId
        val intent =
            Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, provider)
        activity.startActivityForResult(intent, REQUEST_BIND)
        return appWidgetId
    }

    /**
     * Разобрать результат диалога (звать из `onActivityResult` при [REQUEST_BIND]).
     *
     * @return id привязанного виджета или `null`, если пользователь отказался:
     * в этом случае выделенный id освобождается и настройки не меняются.
     */
    fun finishBind(host: WidgetHost, data: Intent?): Int? {
        val fromResult = data?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, WidgetSettings.NO_WIDGET)
        val appWidgetId =
            listOfNotNull(fromResult, pendingAppWidgetId).firstOrNull { id -> id != WidgetSettings.NO_WIDGET }
        pendingAppWidgetId = WidgetSettings.NO_WIDGET
        // Диалог уже привязал виджет (в т. ч. выдал разрешение на этот id) — проверяем факт.
        if (appWidgetId != null && !host.isBound(appWidgetId)) {
            // Отказ или отмена: id остался выделенным, освобождаем, чтобы не копить мусор.
            runCatching { host.deleteAppWidgetId(appWidgetId) }
            return null
        }
        return appWidgetId
    }
}
