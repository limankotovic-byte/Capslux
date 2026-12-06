package dev.kapsula.island.service.listener

import android.content.Context
import android.os.Bundle
import dev.kapsula.island.core.model.TransferDirection

/** Тексты карточки переноса: у магазинов заголовок и подпись приходят из уведомления. */
internal const val TRANSFER_TEXT_LIMIT = 180

private val transferLineBreaks = Regex("[\\r\\n\\t]+")

internal fun cleanTransferText(text: CharSequence?): String =
    text?.toString().orEmpty().take(TRANSFER_TEXT_LIMIT).replace(transferLineBreaks, " ").trim()

internal fun transferTitle(
    context: Context,
    store: StoreSource?,
    direction: TransferDirection,
    kde: Boolean,
    sourceTitle: String,
): String = when {
    store != null -> sourceTitle.ifBlank { store.title }
    else -> context.getString(transferTitleRes(direction, kde))
}

internal fun transferSubtitle(
    context: Context,
    store: StoreSource?,
    kde: Boolean,
    sourceTitle: String,
    sourceText: String,
): String = when {
    store != null -> sourceText.ifBlank { context.getString(R.string.store_downloading) }
    else -> transferSubtitleOf(kde, sourceTitle, sourceText)
}

/** Размеры берутся из шкалы уведомления, а для магазинов — только из текста. */
internal fun transferSizes(
    progress: TransferProgress,
    store: StoreSource?,
    sourceText: String,
    subLine: String,
    sourceTitle: String,
): TransferSizes? {
    val scaled = progress.scaleBytes?.takeIf { store == null }
        ?.let { TransferSizes(progress.progress.toLong(), it) }
    return scaled ?: parseSizes(sourceText, subLine, sourceTitle)
}

internal fun hasDownloadEnded(extras: Bundle, sizes: TransferSizes?, sourceText: String): Boolean =
    downloadEndEvidence(extras.readTransferProgress(), sizes) &&
        !isInstallingStatus(sourceText) && !isDownloadFailure(sourceText)

private fun transferTitleRes(direction: TransferDirection, kde: Boolean): Int = when (direction) {
    TransferDirection.UP -> if (kde) R.string.transfer_kde_to_pc else R.string.transfer_sending
    TransferDirection.DOWN -> if (kde) R.string.transfer_kde_from_pc else R.string.transfer_receiving
    TransferDirection.BLUETOOTH -> R.string.transfer_bluetooth
}

private fun transferSubtitleOf(kde: Boolean, title: String, text: String): String =
    if (kde) {
        text.ifBlank { title }
    } else {
        listOf(title, text).filter { it.isNotBlank() }.distinct().joinToString(" · ")
    }
