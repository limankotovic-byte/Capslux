package dev.kapsula.island.ui

/** Одна страница оболочки: вкладка, подэкран и его аргумент. */
internal data class AppPage(val tab: Int, val route: String?, val arg: String?)
