// Экран(ы) этапа S3 «UI настроек» (09).
plugins {
    id("kapsula.android.library.compose")
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:ui"))
    implementation(project(":core:common"))
    implementation(project(":core:platform"))
    // Экран «Виджет на острове»: хост виджетов и системный диалог привязки (05 §4.1, P-4).
    implementation(project(":service:widget"))
    // toBitmap для плиток Quick Dock.
    implementation(libs.androidx.core.ktx)
}
