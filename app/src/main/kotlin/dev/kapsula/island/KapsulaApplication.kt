package dev.kapsula.island

import dev.kapsula.island.core.model.ThemePreset
import dev.kapsula.island.core.model.resolvedPreset
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import android.app.Application
import dev.kapsula.island.core.render.AquarelleTexture
import dev.kapsula.island.core.render.PurrArtwork
import dev.kapsula.island.di.AppContainer
import dev.kapsula.island.feature.about.UpdateMonitoring
import dev.kapsula.island.service.reliability.ReliabilityBootstrap

class KapsulaApplication : Application() {

    /** Ручной composition root (06 §1: без Hilt на старте). */
    val container: AppContainer by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        AquarelleTexture.install(this)
        container.applicationScope.launch {
            container.settingsRepository.settings.map { it.theme.resolvedPreset() }.distinctUntilChanged().collect {
                if (it == ThemePreset.MIDNIGHT_PURR) PurrArtwork.install(this@KapsulaApplication)
                else PurrArtwork.release()
            }
        }
        container.logger.i(TAG, "Процесс запущен, контейнер собран")
        // Надёжность (06 §5): watchdog и сверка желаемого состояния службы.
        ReliabilityBootstrap.onProcessStart(this, container.settingsRepository, container.applicationScope)
        UpdateMonitoring.sync(this)
    }

    private companion object {
        const val TAG = "KapsulaApp"
    }
}
