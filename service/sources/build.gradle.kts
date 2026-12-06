// Поставщики событий острова: батарея, сеть, Bluetooth/USB, звук, экран, приватность,
// скриншоты, установка приложений (06 §3.6, 09 Этап 2).
plugins {
    id("kapsula.android.library")
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:common"))
    // Локализованные названия оповещений (AlertTitles).
    implementation(project(":core:platform"))
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.kotlinx.coroutines.test)
}
