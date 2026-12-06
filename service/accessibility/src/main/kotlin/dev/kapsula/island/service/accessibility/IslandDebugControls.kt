package dev.kapsula.island.service.accessibility

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.os.SystemClock
import android.util.Log
import dev.kapsula.island.core.common.event.HaloEventStore
import dev.kapsula.island.core.common.event.IslandEventBus
import dev.kapsula.island.core.data.SettingsRepository
import dev.kapsula.island.core.data.di.kapsulaDataStore
import dev.kapsula.island.core.model.AlertCatalog
import dev.kapsula.island.core.model.AlertResolver
import dev.kapsula.island.core.model.FileTransfer
import dev.kapsula.island.core.model.HaloEventKind
import dev.kapsula.island.core.model.HaloSignal
import dev.kapsula.island.core.model.HaloSource
import dev.kapsula.island.core.model.IslandEvent
import dev.kapsula.island.core.model.KapsulaSettings
import dev.kapsula.island.core.model.TransferDirection
import dev.kapsula.island.service.overlay.OverlayEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Отладочные команды для проверки этапов до появления UI настроек:
 * `adb shell am broadcast` показывает/прячет остров, дёргает раскрытие/сворачивание
 * и включает/выключает все 32 оповещения каталога (проверка F-11).
 */
internal class IslandDebugControls(
    private val context: Context,
    private val engine: OverlayEngine,
    private val onSearch: () -> Unit = {},
    private val onSearchQuery: (String) -> Unit = {},
    private val onWidgets: () -> Unit = {},
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var receiver: BroadcastReceiver? = null

    fun register() {
        if (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE == 0) return
        val newReceiver = object : BroadcastReceiver() {
            override fun onReceive(receivedContext: Context, intent: Intent) {
                when (intent.action) {
                    ACTION_SHOW -> showSample(intent.getStringExtra(EXTRA_SAMPLE))
                    ACTION_HIDE -> engine.hide()
                    ACTION_EXPAND -> engine.onCapsuleTap()
                    ACTION_COLLAPSE -> engine.onOutsideTap()
                    ACTION_ENABLE_ALL -> setAllAlerts(enabled = true)
                    ACTION_RESET_ALERTS -> setAllAlerts(enabled = false)
                    ACTION_COMPANION -> showCompanion()
                    ACTION_SEARCH -> onSearch()
                    ACTION_SEARCH_QUERY -> onSearchQuery(intent.getStringExtra(EXTRA_QUERY).orEmpty())
                    ACTION_WIDGETS -> onWidgets()
                    ACTION_HALO_STATE -> {
                        val statuses = HaloEventStore.snapshot.value.tasks.map { it.status }
                        Log.i(TAG, "halo task statuses=$statuses")
                        Log.i(TAG, "halo ${engine.haloDebugState()}")
                    }
                }
            }
        }
        val filter = IntentFilter(ACTION_SHOW).apply {
            addAction(ACTION_HIDE)
            addAction(ACTION_EXPAND)
            addAction(ACTION_COLLAPSE)
            addAction(ACTION_ENABLE_ALL)
            addAction(ACTION_RESET_ALERTS)
            addAction(ACTION_COMPANION)
            addAction(ACTION_SEARCH)
            addAction(ACTION_SEARCH_QUERY)
            addAction(ACTION_WIDGETS)
            addAction(ACTION_HALO_STATE)
        }
        // RECEIVER_EXPORTED — приём `adb shell am broadcast` с shell-uid.
        context.registerReceiver(newReceiver, filter, Context.RECEIVER_EXPORTED)
        receiver = newReceiver
    }

    /** Контрольные данные: не выключаем Wi-Fi ADB и не трогаем плеер владельца. */
    private fun showSample(sample: String?) {
        val event = sampleEvent(sample)
        when (sample) {
            // Демо идёт тем же путём, что и настоящая передача: задача живёт в хранилище,
            // пилюля — в канале передачи, а остров сворачивается, отдавая прогресс кольцу.
            "transfer" -> {
                HaloEventStore.update(demoSignal(progress = 0.68f, text = "12,4 МБ из 48,0 МБ"))
                IslandEventBus.setTransfer(event)
            }
            "transfer-unknown" -> {
                HaloEventStore.update(demoSignal(progress = null, text = "Передача файла"))
                IslandEventBus.setTransfer(event)
            }
            "transfer-done" -> {
                completeDemoTransfer()
                IslandEventBus.setTransfer(null)
            }
            else -> if (event == null) engine.show() else IslandEventBus.publish(event)
        }
    }

    private fun sampleEvent(sample: String?): IslandEvent? =
        when (sample) {
            "wifi" -> IslandEvent(
                AlertCatalog.WIFI_CONNECTED.kind, "Wi-Fi", value = "Kapsula Test", durationMs = SAMPLE_MS,
            )
            "music" -> IslandEvent(
                AlertCatalog.MEDIA.kind,
                "Kapsula Test",
                subtitle = "Demo track",
                durationMs = SAMPLE_MS,
                playing = true,
                progress = 0.34f,
            )
            "transfer" -> IslandEvent(
                kind = FileTransfer.KIND,
                title = "Загрузка",
                subtitle = "kapsula-demo.zip",
                value = "68%",
                durationMs = SAMPLE_MS,
                progress = 0.68f,
                transfer = FileTransfer(TransferDirection.DOWN, "Kapsula Test · 12,4 МБ из 48,0 МБ", DEMO_TASK_ID),
            )
            "transfer-unknown" -> IslandEvent(
                kind = FileTransfer.KIND,
                title = "Передача файла",
                subtitle = "kapsula-demo.zip",
                durationMs = SAMPLE_MS,
                progress = null,
                transfer = FileTransfer(TransferDirection.UP, "Kapsula Test", DEMO_TASK_ID),
            )
            else -> null
        }

    /** Завершение демо-передачи: закрываем задачу и показываем импульс кольца. */
    private fun completeDemoTransfer() {
        HaloEventStore.remove(
            HaloSignal(
                key = DEMO_TASK_ID,
                packageName = context.packageName,
                kind = HaloEventKind.DOWNLOAD,
                text = "Загрузка завершена",
                removed = true,
                nowMillis = SystemClock.elapsedRealtime(),
            ),
        )
    }

    private fun demoSignal(
        progress: Float?,
        text: String,
    ) = HaloSignal(
        key = DEMO_TASK_ID,
        packageName = context.packageName,
        kind = HaloEventKind.DOWNLOAD,
        title = "kapsula-demo.zip",
        text = text,
        progress = progress,
        ongoing = true,
        source = HaloSource.STRUCTURED_NOTIFICATION,
        nowMillis = SystemClock.elapsedRealtime(),
    )

    /**
     * Включает или выключает все оповещения каталога: до UI настроек (S3) это проверка
     * F-11 «все 32 одновременно» и способ показать любой алерт вручную.
     */
    private fun setAllAlerts(enabled: Boolean) {
        val repository = SettingsRepository(context.applicationContext.kapsulaDataStore)
        scope.launch {
            repository.update { settings -> settings.withAllAlerts(enabled) }
        }
    }

    private fun KapsulaSettings.withAllAlerts(enabled: Boolean): KapsulaSettings = copy(
        alerts = AlertCatalog.NOTIFICATION_ALERTS.map { descriptor ->
            val existing = alerts.firstOrNull { it.kind == descriptor.kind }
            (existing ?: AlertResolver.defaultConfig(descriptor)).copy(enabled = enabled)
        },
    )

    /** Проверка второй капсулы без ожидания второго события: включить и показать. */
    private fun showCompanion() {
        val repository = SettingsRepository(context.applicationContext.kapsulaDataStore)
        scope.launch {
            repository.update { settings ->
                settings.copy(companion = settings.companion.copy(enabled = true))
            }
        }
        engine.showCompanion(
            dev.kapsula.island.core.render.IslandContent(
                title = "Второе событие",
                value = "50 %",
                progress = 0.5f,
                glyph = dev.kapsula.island.core.render.IslandGlyph.WIFI,
            ),
        )
    }

    fun unregister() {
        receiver?.let(context::unregisterReceiver)
        receiver = null
        scope.cancel()
    }

    private companion object {
        const val SAMPLE_MS = 12_000L
        const val EXTRA_SAMPLE = "sample"
        const val ACTION_SHOW = "dev.capslux.island.action.DEBUG_SHOW"
        const val ACTION_HIDE = "dev.capslux.island.action.DEBUG_HIDE"
        const val ACTION_EXPAND = "dev.capslux.island.action.DEBUG_EXPAND"
        const val ACTION_COLLAPSE = "dev.capslux.island.action.DEBUG_COLLAPSE"
        const val ACTION_ENABLE_ALL = "dev.capslux.island.action.DEBUG_ENABLE_ALL_ALERTS"
        const val ACTION_RESET_ALERTS = "dev.capslux.island.action.DEBUG_RESET_ALERTS"
        const val ACTION_COMPANION = "dev.capslux.island.action.DEBUG_COMPANION"
        const val ACTION_SEARCH = "dev.capslux.island.action.DEBUG_SEARCH"
        const val ACTION_SEARCH_QUERY = "dev.capslux.island.action.DEBUG_SEARCH_QUERY"
        const val EXTRA_QUERY = "query"
        const val ACTION_HALO_STATE = "dev.capslux.island.action.DEBUG_HALO_STATE"
        const val ACTION_WIDGETS = "dev.capslux.island.action.DEBUG_WIDGETS"

        /** Метка журнала отладочных команд. */
        const val TAG = "KapsulaDebug"

        /** Ключ демонстрационной задачи Halo: не пересекается с настоящими уведомлениями. */
        const val DEMO_TASK_ID = "kapsula|demo-transfer"
    }
}
