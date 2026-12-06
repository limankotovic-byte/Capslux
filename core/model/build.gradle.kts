// Модели предметной области: IslandKind, AlertSpec, IslandGeometry, ThemeToken, RuleSpec (06 §2).
plugins {
    id("kapsula.jvm.library")
    id("kapsula.kotlin.serialization")
}

dependencies {
    api(libs.kotlinx.serialization.json)
}
