// Фейки, тестовые корутин-диспетчеры (06 §2).
plugins {
    id("kapsula.android.library")
}

dependencies {
    api(project(":core:common"))
    api(libs.kotlinx.coroutines.test)
}
