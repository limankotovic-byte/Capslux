// Экран(ы) этапа S3 «UI настроек» (09).
plugins {
    id("kapsula.android.library.compose")
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:ui"))
    implementation(project(":core:common"))
    implementation(project(":core:platform"))
    // rememberLauncherForActivityResult для запроса разрешений и SAF.
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
}
