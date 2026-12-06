// DataStore-схемы, репозитории, миграции, экспорт/импорт JSON (06 §2, §4).
plugins {
    id("kapsula.android.library")
    id("kapsula.kotlin.serialization")
}

dependencies {
    api(project(":core:model"))
    implementation(project(":core:common"))

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.kotlinx.coroutines.test)
}
