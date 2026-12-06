// Оверлей-ядро: три окна 2032, калибровка геометрии, рендер и движение (04 §1–§5).
plugins {
    id("kapsula.android.library")
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:model"))
    implementation(project(":core:render"))

    implementation(libs.kotlinx.coroutines.core)
}
