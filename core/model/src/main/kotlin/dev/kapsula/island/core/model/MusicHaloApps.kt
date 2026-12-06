package dev.kapsula.island.core.model

/** Detect known music players by their media-session owner, not song title or artwork. */
object MusicHaloApps {
    private val musicPackages =
        setOf(
            "com.google.android.apps.youtube.music",
            "com.spotify.music",
            "com.apple.android.music",
            "com.amazon.mp3",
            "com.soundcloud.android",
            "deezer.android.app",
            "com.pandora.android",
            "com.tidal",
            "com.yandex.music",
            "ru.yandex.music",
            "com.maxmpz.audioplayer",
            "com.pilots.music",
            "com.aimp.player",
            "com.sec.android.app.music",
            "com.miui.player",
            "app.revanced.android.apps.youtube.music",
            "com.google.android.music",
            "moe.rukamori.archivetune",
            "com.metrolist.music",
            "com.zionhuang.music",
            "com.dd3boh.outertune",
            "com.maxrave.simpmusic",
            "it.fast4x.rimusic",
            "it.vfsfitvnm.vimusic",
            "org.akanework.gramophone",
            "org.fossify.musicplayer",
            "com.simplemobiletools.musicplayer",
            "com.poupa.vinylmusicplayer",
            "com.rhmsoft.pulsar",
        )

    /** Metadata is not evidence of music: voice notes and videos also have artist/album fields. */
    fun shouldDance(
        packageName: String,
        override: Boolean? = null,
    ): Boolean = !isBlocked(packageName) && (override ?: (packageName in musicPackages))

    fun isBlocked(packageName: String): Boolean =
        isVideo(packageName) ||
            packageName.startsWith("org.telegram.") ||
            packageName.startsWith("tw.nekomimi.") ||
            packageName.startsWith("nekox.") ||
            packageName == "com.whatsapp" ||
            packageName == "com.whatsapp.w4b" ||
            packageName == "com.viber.voip" ||
            packageName == "org.thoughtcrime.securesms" ||
            packageName == "com.discord"

    fun isVideo(packageName: String): Boolean =
        packageName == "com.google.android.youtube" ||
            packageName == "app.revanced.android.youtube" ||
            packageName == "com.google.android.apps.youtube.kids" ||
            packageName == "com.netflix.mediaclient" ||
            packageName == "com.amazon.avod.thirdpartyclient" ||
            packageName == "com.disney.disneyplus" ||
            packageName == "com.hulu.plus" ||
            packageName == "org.schabi.newpipe" ||
            packageName == "com.kiwibrowser.browser" ||
            packageName == "com.android.chrome" ||
            packageName == "org.mozilla.firefox" ||
            packageName == "com.ss.android.ugc.trill" ||
            packageName == "com.zhiliaoapp.musically"
}
