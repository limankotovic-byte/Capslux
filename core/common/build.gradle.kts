// Result-типы, диспетчеры, утилиты, логгер с ring-buffer (06 §2, 09 Этап 0).
plugins {
    id("kapsula.jvm.library")
}

dependencies {
    implementation(project(":core:model"))
    implementation(libs.kotlinx.coroutines.core)
}
