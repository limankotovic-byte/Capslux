// Хост виджетов для острова: AppWidgetHost, привязка через системный диалог (05 §4.1, P-4).
plugins {
    id("kapsula.android.library")
}

dependencies {
    // WidgetSettings.NO_WIDGET: «виджета нет» — одно значение на весь проект.
    implementation(project(":core:model"))
}
