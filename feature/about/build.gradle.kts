// Экран(ы) этапа S3 «UI настроек» (09), «Что нового» и обновления из приложения (P-9).
plugins {
    id("kapsula.android.library.compose")
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:ui"))
    implementation(project(":core:common"))
    implementation(project(":core:platform"))

    // FileProvider для установки скачанного APK и системные интенты.
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.work.runtime.ktx)
}
