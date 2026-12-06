// Прослушиватель уведомлений: медиа-сессии, будильник, превью уведомлений (06 §3.3).
plugins {
    id("kapsula.android.library")
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:data"))
    implementation(project(":core:common"))
    implementation(project(":service:media"))
    implementation(project(":service:sources"))
    implementation(project(":core:platform"))

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.coroutines.android)
}
