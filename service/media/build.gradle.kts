// Медиа-источник острова: метаданные, обложка в память, управление воспроизведением (06 §3.4).
plugins {
    id("kapsula.android.library")
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:common"))
    implementation(libs.kotlinx.coroutines.android)
}
