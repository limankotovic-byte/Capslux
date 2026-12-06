// Служба доступности: трекер окон, политика видимости, хост оверлея (09 Этап 1–2).
plugins {
    id("kapsula.android.library")
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:render"))
    implementation(project(":core:data"))
    implementation(project(":core:common"))
    // Список приложений для поиска на острове (05 §4.1, P-6).
    implementation(project(":core:platform"))
    implementation(project(":service:overlay"))
    implementation(project(":service:sources"))
    implementation(project(":service:media"))
    implementation(project(":service:actions"))
    // Виджет на раскрытой карточке (05 §4.1, P-4).
    implementation(project(":service:widget"))
    // Отметка «остров жив» для watchdog (06 §3.5, R-02).
    implementation(project(":service:reliability"))

    // Context.kapsulaDataStore из core:data в сигнатуре композиции настроек.
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.coroutines.android)
    testImplementation(libs.kotlinx.coroutines.test)
}
