package dev.kapsula.island

import dev.kapsula.island.core.common.event.IslandEventBus
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.kapsula.island.core.model.SettingsSchema
import dev.kapsula.island.core.model.WidgetSettings
import dev.kapsula.island.core.ui.theme.KapsulaTheme
import dev.kapsula.island.core.ui.theme.ThemeWave
import dev.kapsula.island.core.model.resolvedPreset
import dev.kapsula.island.di.AppContainer
import dev.kapsula.island.service.widget.WidgetBinder
import dev.kapsula.island.service.widget.WidgetHost
import dev.kapsula.island.ui.KapsulaApp
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val container: AppContainer by lazy { (application as KapsulaApplication).container }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        container.logger.i(TAG, "MainActivity создана")

        setContent {
            val settings by
                container.settingsRepository.settings.collectAsStateWithLifecycle(initialValue = null)
            val loaded = settings
            KapsulaTheme(theme = loaded?.theme ?: SettingsSchema.DEFAULTS.theme) {
                if (loaded == null) {
                    // Настройки ещё читаются из DataStore — показываем фон темы без содержимого.
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface))
                } else {
                    ThemeWave(loaded.resolvedPreset()) {
                        KapsulaApp(
                            settings = loaded,
                            updater = container.settingsUpdater,
                            logger = container.logger,
                        )
                    }
                }
            }
        }
    }

    /**
     * Пока приложение на экране, сверяем желаемое состояние службы с фактическим
     * (06 §5): пользователь мог только что включить службу доступности или сменить
     * настройки — foreground-сервис должен подняться сразу, а не через watchdog.
     */
    override fun onResume() {
        super.onResume()
        IslandEventBus.permissionChanges.value++
        container.applicationScope.launch {
            val settings = runCatching { container.settingsRepository.current() }.getOrNull() ?: return@launch
            container.reliability.sync(settings.island.enabled)
        }
    }

    /**
     * Результат системного диалога привязки виджета (экран «Виджет на острове»).
     * Compose-экраны о результате не знают: они читают сохранённый id из настроек,
     * поэтому запись сюда и перерисовывает экран.
     */
    @Suppress("OVERRIDE_DEPRECATION")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?,
    ) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != WidgetBinder.REQUEST_BIND) return

        // Хост нужен только чтобы подтвердить привязку или освободить id при отказе:
        // вьюху виджета создаёт оверлей, когда раскрывается карточка.
        val host = WidgetHost(this)
        host.start()
        val appWidgetId = WidgetBinder.finishBind(host, data)
        host.stop()
        if (appWidgetId == null) {
            container.logger.i(TAG, "Привязка виджета отменена")
            return
        }
        container.applicationScope.launch {
            // Прежний id освобождаем: иначе выделенные виджеты копились бы за хостом.
            val previous = container.settingsRepository.current().widget.appWidgetId
            if (previous != WidgetSettings.NO_WIDGET && previous != appWidgetId) {
                runCatching { host.deleteAppWidgetId(previous) }
            }
            container.settingsUpdater.update { it.copy(widget = WidgetSettings(appWidgetId = appWidgetId)) }
            container.logger.i(TAG, "Виджет привязан: id=$appWidgetId")
        }
    }

    private companion object {
        const val TAG = "MainActivity"
    }
}
