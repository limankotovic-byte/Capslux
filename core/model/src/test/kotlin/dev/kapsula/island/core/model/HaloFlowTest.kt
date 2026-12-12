package dev.kapsula.island.core.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class HaloFlowTest {
    @Test
    fun batteryRateUsesNetPowerAndRejectsMissingMeasurements() {
        assertEquals(ChargeRate.UNKNOWN, ChargeRate.estimate(Int.MIN_VALUE, 4000))
        assertEquals(ChargeRate.UNKNOWN, ChargeRate.estimate(-2000000, 4000))
        assertEquals(ChargeRate.UNKNOWN, ChargeRate.estimate(2000000, -1))
        assertEquals(ChargeRate.SLOW, ChargeRate.estimate(400000, 4000))
        assertEquals(ChargeRate.NORMAL, ChargeRate.estimate(1000000, 4000))
        assertEquals(ChargeRate.FAST, ChargeRate.estimate(2000000, 4000))
    }

    private val music =
        MusicHaloState(
            "session:track",
            "player",
            true,
            25_000L,
            100_000L,
            1_000L,
            2f,
            1_000L,
            IslandEvent(IslandKind("media"), "track"),
        )
    private val energy = EnergyHaloState(37, 100, true, true, false, 1_000L)
    private val config =
        HaloConfig(
            flow = HaloFlowConfig(music = HaloMusicMode.TRACK_PROGRESS, energy = HaloEnergyMode.STATIC),
        )

    @Test
    fun `spectrum is the new default and does not invent audio progress`() {
        assertEquals(HaloMusicMode.SPECTRUM, HaloFlowConfig().music)
        val focus =
            requireNotNull(
                HaloFlowPolicy.select(HaloFlowSnapshot(music = music), HaloConfig(), 6_000L),
            )
        assertEquals(HaloEventKind.MEDIA, focus.task.kind)
        assertEquals(0.35f, focus.task.progress)
        assertFalse(focus.decoration)
        assertFalse(focus.showIndeterminate)
        assertEquals(HaloStatus.RUNNING, focus.task.status)
        assertNull(
            HaloFlowPolicy.select(
                HaloFlowSnapshot(music = music),
                HaloConfig(flow = HaloFlowConfig(music = HaloMusicMode.OFF)),
                6_000L,
            ),
        )
    }

    @Test
    fun `YouTube videos keep progress ring but have no dancing music bars`() {
        val youtube = music.copy(packageName = "com.google.android.youtube")
        val focus = requireNotNull(HaloFlowPolicy.select(HaloFlowSnapshot(music = youtube), HaloConfig(), 6_000L))
        assertEquals(0.35f, focus.task.progress)
        assertFalse(focus.decoration)
        assertFalse(MusicHaloApps.shouldDance(youtube.packageName))
    }

    @Test
    fun `YouTube Music and Spotify keep spectrum above duration ring`() {
        val musicPlayers =
            listOf(
                "com.google.android.apps.youtube.music",
                "com.spotify.music",
                "moe.rukamori.archivetune",
                "com.metrolist.music",
                "com.maxmpz.audioplayer",
                "org.fossify.musicplayer",
            )
        for (pkg in musicPlayers) {
            val snapshot = HaloFlowSnapshot(music = music.copy(packageName = pkg))
            val focus = requireNotNull(HaloFlowPolicy.select(snapshot, HaloConfig(), 6_000L))
            assertTrue(focus.decoration)
            assertEquals(0.35f, focus.task.progress)
            assertFalse(focus.showIndeterminate)
        }
    }

    @Test
    fun `unknown session with artist metadata does not get spectrum but keeps progress`() {
        val local = music.copy(packageName = "org.new.musicplayer", audioLike = true)
        val focus =
            requireNotNull(
                HaloFlowPolicy.select(HaloFlowSnapshot(music = local), HaloConfig(), 6_000L),
            )
        assertEquals(0.35f, focus.task.progress)
        assertFalse(focus.decoration)
        assertFalse(focus.showIndeterminate)
    }

    @Test
    fun `known video app remains spectrum-free even with artist metadata`() {
        val video = music.copy(packageName = "com.google.android.youtube", audioLike = true)
        val focus =
            requireNotNull(
                HaloFlowPolicy.select(HaloFlowSnapshot(music = video), HaloConfig(), 6_000L),
            )
        assertEquals(0.35f, focus.task.progress)
        assertFalse(focus.decoration)
        assertFalse(MusicHaloApps.shouldDance(video.packageName, override = true))
    }

    @Test
    fun `per-app override may enable visualizer for custom audio players or disable it`() {
        val unknownMusic = music.copy(packageName = "org.example.player")
        val enabled =
            HaloConfig(
                apps =
                    mapOf(
                        "org.example.player" to
                            HaloAppSettings(
                                packageName = "org.example.player",
                                musicSpectrum = true,
                            ),
                    ),
            )
        val disabled =
            enabled.copy(
                apps =
                    mapOf(
                        "org.example.player" to
                            HaloAppSettings(
                                packageName = "org.example.player",
                                musicSpectrum = false,
                            ),
                    ),
            )
        assertTrue(
            requireNotNull(HaloFlowPolicy.select(HaloFlowSnapshot(music = unknownMusic), enabled, 6_000L)).decoration,
        )
        assertFalse(
            requireNotNull(HaloFlowPolicy.select(HaloFlowSnapshot(music = unknownMusic), disabled, 6_000L)).decoration,
        )
    }

    @Test
    fun `messengers and video apps never dance even with stale explicit overrides`() {
        for (pkg in listOf(
            "org.telegram.messenger",
            "org.telegram.messenger.web",
            "com.whatsapp",
            "com.google.android.youtube",
            "app.revanced.android.youtube",
            "org.schabi.newpipe",
        )) {
            val config = HaloConfig(apps = mapOf(pkg to HaloAppSettings(pkg, musicSpectrum = true)))
            val snapshot = HaloFlowSnapshot(music = music.copy(packageName = pkg, audioLike = true))
            assertFalse(requireNotNull(HaloFlowPolicy.select(snapshot, config, 6_000L)).decoration)
            assertFalse(MusicHaloApps.shouldDance(pkg, override = true))
        }
    }

    @Test
    fun `paused music does not dance`() {
        val snapshot = HaloFlowSnapshot(music = music.copy(packageName = "moe.rukamori.archivetune", playing = false))
        assertFalse(requireNotNull(HaloFlowPolicy.select(snapshot, HaloConfig(), 6_000L)).decoration)
    }

    @Test
    fun `pulse dance is default and live ring hides only the measured arc`() {
        assertEquals(HaloSpectrumStyle.PULSE_DANCE, HaloFlowConfig().spectrumStyle)
        assertEquals(HaloMusicRing.TRACK_PROGRESS, HaloFlowConfig().musicRing)
        val player = music.copy(packageName = "com.spotify.music")
        val live = HaloConfig(flow = HaloFlowConfig(musicRing = HaloMusicRing.LIVE_RING))
        val focus = requireNotNull(HaloFlowPolicy.select(HaloFlowSnapshot(music = player), live, 6_000L))
        assertEquals(0.35f, focus.task.progress)
        val frame = focus.frame(6_000L, HaloMorphStyle.FLOW, true)
        assertNull(frame.progress)
        assertTrue(frame.indeterminate)
        assertTrue(focus.decoration)
        val video = player.copy(packageName = "com.google.android.youtube")
        val videoFocus = requireNotNull(HaloFlowPolicy.select(HaloFlowSnapshot(music = video), live, 6_000L))
        assertEquals(0.35f, videoFocus.frame(6_000L, HaloMorphStyle.FLOW, true).progress)
        assertFalse(videoFocus.decoration)
        val pausedMusic = HaloFlowSnapshot(music = player.copy(playing = false))
        val paused = requireNotNull(HaloFlowPolicy.select(pausedMusic, live, 6_000L))
        assertFalse(paused.decoration)
        assertNull(paused.frame(6_000L, HaloMorphStyle.FLOW, true).progress)
    }

    @Test
    fun `position is extrapolated only when playing and never exceeds duration`() {
        assertEquals(0.35f, music.progressAt(6_000L))
        assertEquals(1f, music.progressAt(1_000_000L))
        assertEquals(0.25f, music.copy(playing = false).progressAt(6_000L))
        assertEquals(0.01f, music.copy(positionMs = 1_000L, observedAt = 6_000L).progressAt(6_000L))
        assertNull(music.copy(durationMs = 0L).progressAt(6_000L))
        assertNull(music.copy(positionMs = -1L).progressAt(6_000L))
    }

    @Test
    fun `playing music takes precedence over charging and notices but paused music does not`() {
        val snapshot = HaloFlowSnapshot(music, energy, HaloNotice("chat", 6_000L))
        assertEquals(HaloEventKind.MEDIA, HaloFlowPolicy.select(snapshot, config, 6_100L)?.task?.kind)
        val paused = snapshot.copy(music = music.copy(playing = false))
        assertEquals(HaloEventKind.BATTERY, HaloFlowPolicy.select(paused, config, 6_100L)?.task?.kind)
        val onCall = snapshot.copy(activeCalls = setOf("call"))
        assertNull(HaloFlowPolicy.select(onCall, config, 6_100L))
        assertNull(HaloFlowPolicy.select(snapshot, config.copy(flow = config.flow.copy(enabled = false)), 6_100L))
    }

    @Test
    fun `charging level and full status are separate and sticky startup does not replay peek`() {
        val reached = energy.copy(level = 100)
        assertEquals(1f, reached.progress)
        assertFalse(reached.full)
        assertNull(reached.copy(scale = 0).progress)
        val peek = config.copy(flow = config.flow.copy(energy = HaloEnergyMode.PEEK))
        assertNull(HaloFlowPolicy.select(HaloFlowSnapshot(energy = reached.copy(recovered = true)), peek, 8_000L))
        assertNull(HaloFlowPolicy.select(HaloFlowSnapshot(energy = reached), peek, 15_000L))
    }

    @Test
    fun `handoff uses one source and reduced motion switches on the boundary`() {
        val focus = requireNotNull(HaloFlowPolicy.select(HaloFlowSnapshot(energy = energy), config, 4_000L))
        assertEquals(HaloPresentationPhase.PILL, focus.phase(3_999L, false, HaloMorphStyle.FLOW))
        assertEquals(HaloPresentationPhase.HANDOFF, focus.phase(4_100L, false, HaloMorphStyle.FLOW))
        assertEquals(HaloPresentationPhase.UNMORPH, focus.phase(5_000L, true, HaloMorphStyle.FLOW))
        assertFalse(focus.frame(3_999L, HaloMorphStyle.FLOW, false).visible)
        assertEquals(0.37f, focus.frame(4_000L, HaloMorphStyle.FLOW, false).progress)
        assertTrue(focus.frame(4_250L, HaloMorphStyle.FLOW, true).visible)
    }

    @Test
    fun `notice waits for the compact pill then breathes for twenty minutes`() {
        val snapshot = HaloFlowSnapshot(notice = HaloNotice("org.telegram.messenger", 1_000L))
        val focus = requireNotNull(HaloFlowPolicy.select(snapshot, config, 1_100L))
        assertEquals(7_000L, focus.enterAt)
        assertFalse(focus.frame(1_100L, HaloMorphStyle.FLOW, true).visible)
        val frame = focus.frame(8_700L, HaloMorphStyle.FLOW, true)
        assertTrue(frame.visible)
        assertFalse(frame.indeterminate)
        assertNull(frame.progress)
        assertTrue(HaloFlowPolicy.select(snapshot, config, 1_000L + 19 * 60_000L) != null)
        assertNull(HaloFlowPolicy.select(snapshot, config, 1_000L + 20 * 60_000L + HaloTimeline.EXIT_MS))
    }

    @Test
    fun `reminder defaults to twenty minutes and clamps its settings`() {
        assertEquals(20 * 60_000L, HaloFlowConfig().noticeDurationMs)
        assertEquals(10_000L, HaloFlowConfig().noticeIntervalMs)
        assertEquals(5 * 60_000L, HaloFlowConfig(notificationMinutes = -8).noticeDurationMs)
        assertEquals(60 * 60_000L, HaloFlowConfig(notificationMinutes = 90).noticeDurationMs)
        assertEquals(5_000L, HaloFlowConfig(notificationIntervalSeconds = -1).noticeIntervalMs)
        assertEquals(60_000L, HaloFlowConfig(notificationIntervalSeconds = 100).noticeIntervalMs)
    }

    @Test
    fun `symphony preserves playing music through notice pulses`() {
        val snapshot =
            HaloFlowSnapshot(
                music = music.copy(packageName = "com.spotify.music"),
                notice = HaloNotice("org.telegram.messenger", 1_000L),
            )
        assertEquals(HaloEventKind.MEDIA, HaloFlowPolicy.select(snapshot, config, 7_000L)?.task?.kind)
        assertEquals(HaloEventKind.MEDIA, HaloFlowPolicy.select(snapshot, config, 7_800L)?.task?.kind)
        assertEquals(HaloEventKind.MEDIA, HaloFlowPolicy.select(snapshot, config, 11_000L)?.task?.kind)
        assertEquals(HaloEventKind.MEDIA, HaloFlowPolicy.select(snapshot, config, 17_800L)?.task?.kind)
    }

    @Test
    fun `per-app colors and incoming versus missed calls`() {
        assertEquals(0xFF18D9F7, HaloNoticePalette.colors("org.telegram.messenger").first)
        assertEquals(
            listOf(0xFFEA4335L, 0xFFFBBC04L, 0xFF34A853L, 0xFF4285F4L),
            HaloNoticePalette.spectrum("com.google.android.gm"),
        )
        assertEquals(0xFFBE75FF, HaloNoticePalette.colors("com.viber.voip").first)
        assertEquals(0xFF31E4A8, HaloNoticePalette.colors("com.android.dialer", HaloNoticeKind.MISSED_CALL).first)
        assertNull(HaloNoticePalette.spectrum("com.android.dialer", HaloNoticeKind.INCOMING_CALL))
        assertNull(HaloNoticePalette.spectrum("unknown.player"))
        assertEquals(0xFF25D366L, HaloNoticePalette.spectrum("com.whatsapp")?.first())
        assertEquals(0xFF0DBD8BL, HaloNoticePalette.spectrum("im.vector.app")?.first())
    }

    @Test
    fun `chat sources take turns in Halo at the configured cadence`() {
        val snapshot =
            HaloFlowSnapshot(
                notices =
                    listOf(
                        HaloNotice("com.google.android.gm", 1_000L, "gm:1"),
                        HaloNotice("org.telegram.messenger", 2_000L, "tg:1"),
                    ),
            )
        assertEquals(
            "org.telegram.messenger",
            HaloFlowPolicy.select(snapshot, config, 10_000L)?.task?.sourcePackage,
        )
        assertEquals(
            "com.google.android.gm",
            HaloFlowPolicy.select(snapshot, config, 13_000L)?.task?.sourcePackage,
        )
    }

    @Test
    fun `per-app notice overrides do not change the global defaults`() {
        val custom =
            HaloConfig(
                apps =
                    mapOf(
                        "com.google.android.gm" to
                            HaloAppSettings(
                                packageName = "com.google.android.gm",
                                notificationMinutes = 5,
                                notificationIntervalSeconds = 6,
                                notificationMotion = HaloNoticeMotion.BLINK,
                            ),
                    ),
            )
        val focus =
            requireNotNull(
                HaloFlowPolicy.select(
                    HaloFlowSnapshot(notice = HaloNotice("com.google.android.gm", 1_000L)),
                    custom,
                    10_000L,
                ),
            )
        assertEquals(301_000L, focus.expiresAt)
        assertEquals(6_000L, focus.noticeIntervalMs)
        assertEquals(HaloNoticeMotion.BLINK, focus.noticeMotion)
        assertEquals(20, custom.flow.notificationMinutes)
        assertNull(
            HaloFlowPolicy.select(
                HaloFlowSnapshot(notice = HaloNotice("com.google.android.gm", 1_000L)),
                custom,
                302_000L,
            ),
        )
    }

    @Test
    fun `disabled per-app Halo suppresses its reminders`() {
        val disabled =
            HaloConfig(
                apps =
                    mapOf(
                        "com.viber.voip" to HaloAppSettings("com.viber.voip", enabled = false),
                    ),
            )
        assertNull(
            HaloFlowPolicy.select(
                HaloFlowSnapshot(notice = HaloNotice("com.viber.voip", 1_000L)),
                disabled,
                10_000L,
            ),
        )
    }

    @Test
    fun noticeCacheExpiresWithoutAnotherNotification() {
        val cache = HaloNoticeCache()
        val snapshot = HaloFlowSnapshot(notice = HaloNotice("chat", 1_000L))
        val settings = HaloConfig(flow = HaloFlowConfig(enabled = true, notificationAccent = true))
        cache.update(snapshot, settings, 0, 1_000L)
        assertEquals(1, cache.pending.size)
        val dots = cache.dots
        cache.update(snapshot.copy(music = music), settings, 0, 1_100L)
        assertEquals(true, dots === cache.dots)
        val expiry = cache.nextChange
        cache.update(snapshot, settings, 0, expiry)
        assertEquals(0, cache.dots.size)
        assertEquals(
            HaloFlowPolicy.select(snapshot, settings, expiry),
            HaloFlowPolicy.select(snapshot, settings, expiry, cache),
        )
        val afterExit = expiry + HaloTimeline.EXIT_MS
        cache.update(snapshot, settings, 0, afterExit)
        assertEquals(null, HaloFlowPolicy.select(snapshot, settings, afterExit, cache))
    }
}
