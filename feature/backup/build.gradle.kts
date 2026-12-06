// Экран(ы) этапа S3 «UI настроек» (09).
plugins {
    id("kapsula.android.library.compose")
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:data"))
    implementation(project(":core:ui"))
    implementation(project(":core:common"))
    implementation(project(":core:platform"))
    // rememberLauncherForActivityResult для запроса разрешений и SAF.
    implementation(libs.androidx.activity.compose)
    // Экспорт/импорт настроек — JSON-документ KapsulaSettings (06 §4).
    implementation(libs.kotlinx.serialization.json)
}
