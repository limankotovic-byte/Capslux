package dev.kapsula.island.service.sources

import android.bluetooth.BluetoothDevice
import android.content.Context
import android.util.Log
import dev.kapsula.island.core.platform.AlertTitles
import dev.kapsula.island.core.model.KapsulaSettings

/**
 * Реестр источников событий (06 §3.6): собирает все модуль `sources` и управляет их жизненным
 * циклом вместе с оверлей-ядром. Медиа и уведомления приходят из `service/listener`.
 */
class SourceRegistry(
    context: Context,
    suppressBluetoothConnection: (BluetoothDevice) -> Boolean = { false },
    settingsProvider: () -> KapsulaSettings,
) {
    private val publisher = AlertPublisher(settingsProvider) { kind -> AlertTitles.title(context, kind) }

    private val sources: List<EventSource> = listOf(
        BatterySource(context, publisher),
        NetworkSource(context, publisher),
        SystemToggleSource(context, publisher),
        BluetoothUsbSource(context, publisher, suppressBluetoothConnection),
        SoundSource(context, publisher),
        ScreenSource(context, publisher),
        PrivacySource(context, publisher),
        ScreenshotSource(context, publisher),
        AppChangeSource(context, publisher),
    )

    /** Запуск всех источников; падение одного не мешает остальным. */
    fun start() {
        sources.forEach { source ->
            runCatching { source.start() }
                .onFailure { Log.w(TAG, "источник ${source.id} не запустился: ${it.message}") }
        }
    }

    fun stop() {
        sources.forEach { source -> runCatching { source.stop() } }
    }

    fun ids(): List<String> = sources.map(EventSource::id)

    private companion object {
        const val TAG = "KapsulaSourceRegistry"
    }
}
