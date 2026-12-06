package dev.kapsula.island.service.media

/** Перемотка, пауза и загрузка обложки обновляют, но не показывают тот же трек заново. */
internal class MediaPresentation {
    private var lastPresented: Pair<String, String>? = null

    fun updateOnly(packageName: String, mediaId: String, playing: Boolean): Boolean {
        val identity = packageName to mediaId
        if (!playing || identity == lastPresented) return true
        lastPresented = identity
        return false
    }

    fun clear() {
        lastPresented = null
    }
}
