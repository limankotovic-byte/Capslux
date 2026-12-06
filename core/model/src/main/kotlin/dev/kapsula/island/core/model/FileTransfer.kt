package dev.kapsula.island.core.model

enum class TransferDirection { UP, DOWN, BLUETOOTH }

/** Временный снимок уведомления, не записывается в настройки или журнал. */
data class FileTransfer(
    val direction: TransferDirection,
    /** «KDE Connect · 12,4 МБ из 48,0 МБ · 5,6 МБ/с» — только измеренные или сообщённые значения. */
    val detail: String,
    val notificationKey: String? = null,
    val actions: Set<NotificationCommand> = emptySet(),
    val storeName: String? = null,
    val installedPackage: String? = null,
    val sourcePackage: String? = null,
    val fileName: String? = null,
    val downloadAtEnd: Boolean = false,
    val downloadCompleted: Boolean = false,
) {
    companion object {
        val KIND = IslandKind("file_transfer")
        val STORE_INSTALLED_KIND = IslandKind("store_installed")
        val DOWNLOADED_KIND = IslandKind("download_completed")
    }
}
