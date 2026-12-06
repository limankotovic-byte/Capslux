// Экран(ы) этапа S3 «UI настроек» (09).
plugins {
    id("kapsula.android.library.compose")
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:ui"))
    implementation(project(":core:common"))
    implementation(project(":core:platform"))
    // «Центр надёжности» читает состояние службы через синхронизатор (09 Этап 5).
    implementation(project(":service:reliability"))
    // rememberLauncherForActivityResult для запроса разрешений и SAF.
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
}
