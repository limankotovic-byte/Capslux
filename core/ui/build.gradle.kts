// Дизайн-система: токены, темы и базовые компоненты (06 §2, 08). Живое превью
// переиспользует рендер острова из core:render.
plugins {
    id("kapsula.android.library.compose")
}

dependencies {
    api(project(":core:model"))
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    // Списки приложений и ярлыков для действий и правил (05 §4.1, P-5).
    implementation(project(":core:platform"))
    // Живое превью принимает IslandContent и стиль рендера в своей сигнатуре,
    // поэтому рендер виден потребителям core:ui.
    api(project(":core:render"))
}
