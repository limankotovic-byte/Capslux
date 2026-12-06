// Надёжность и восстановление (06 §3.5, 09 Этап 5): foreground-сервис,
// watchdog, синхронизатор «желаемое ⇄ фактическое» и чтение причин смерти процесса.
plugins {
    id("kapsula.android.library")
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:common"))
    implementation(project(":core:data"))
    implementation(project(":core:platform"))

    // SettingsRepository в сигнатуре: класс DataStore из core:data.
    implementation(libs.androidx.datastore.preferences)
    // KeepAliveService и WorkManager watchdog.
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.kotlinx.coroutines.test)
}
