// Исполнитель действий жестов и правил: навигация, медиа, звук, железо, связь (09 Этап 4).
plugins {
    id("kapsula.android.library")
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:common"))
    implementation(project(":service:media"))
}
