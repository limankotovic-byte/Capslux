package dev.kapsula.island.core.data.di

import dev.kapsula.island.core.data.SettingsRepository
import android.content.Context
import androidx.datastore.preferences.preferencesDataStore

/**
 * Единственный DataStore приложения (06 §1: вместо 14 файлов SharedPreferences
 * оригинала — один store с версионированной схемой).
 */
val Context.kapsulaDataStore by preferencesDataStore(name = "kapsula_settings")

private var shared: SettingsRepository? = null

val Context.settingsRepository: SettingsRepository
    get() = synchronized(SettingsRepository::class.java) {
        shared ?: SettingsRepository(applicationContext.kapsulaDataStore).also { shared = it }
    }
