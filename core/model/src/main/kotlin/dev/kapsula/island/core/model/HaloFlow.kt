package dev.kapsula.island.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class HaloMusicMode { WAVE, TRACK_PROGRESS, WAVE_ON_PROGRESS, MINIMAL, OFF, SPECTRUM }

/** Two purely procedural bar styles; no audio data or additional permissions. */
@Serializable
enum class HaloSpectrumStyle { PULSE_DANCE, CLASSIC_WAVE }

@Serializable
enum class HaloMusicRing { TRACK_PROGRESS, LIVE_RING }

@Serializable
enum class HaloEnergyMode { PEEK, STATIC, WAVE, OFF }

@Serializable
enum class HaloMorphStyle { FLOW, SOFT, INSTANT, OFF }

@Serializable
enum class HaloNoticeMotion { BREATHE, BLINK, STEADY }

enum class HaloNoticeKind { MESSAGE, MISSED_CALL, INCOMING_CALL }

/** Brand-inspired notification colors; exact package identifiers, never title heuristics. */
@Suppress("MagicNumber")
object HaloNoticePalette {
    private val catalog: Map<String, List<Long>> =
        buildMap {
            fun add(
                packages: List<String>,
                vararg colors: Long,
            ) {
                val palette = colors.toList()
                packages.forEach { put(it, palette) }
            }
            add(
                listOf("org.telegram.messenger", "org.telegram.messenger.web", "org.thunderdog.challegram"),
                0xFF18D9F7L,
                0xFF268BFFL,
            )
            add(listOf("com.whatsapp", "com.whatsapp.w4b"), 0xFF25D366L, 0xFF128C7EL)
            add(listOf("org.thoughtcrime.securesms"), 0xFF3A76F0L, 0xFF2C6BEDL)
            add(listOf("com.discord"), 0xFF5865F2L, 0xFF929BFFL)
            add(listOf("com.facebook.katana", "com.facebook.lite"), 0xFF1877F2L, 0xFF0866FFL)
            add(listOf("com.facebook.orca", "com.facebook.mlite"), 0xFF00B2FFL, 0xFFA334FAL)
            add(
                listOf("com.instagram.android", "com.instagram.lite"),
                0xFFFEDA75L,
                0xFFFA7E1EL,
                0xFFD62976L,
                0xFF962FBFL,
            )
            add(listOf("com.instagram.barcelona"), 0xFFF5F5F5L, 0xFF858585L)
            add(listOf("com.twitter.android"), 0xFFE7E9EAL, 0xFF71767BL)
            add(listOf("com.google.android.gm"), 0xFFEA4335L, 0xFFFBBC04L, 0xFF34A853L, 0xFF4285F4L)
            add(listOf("com.google.android.apps.messaging"), 0xFF8AB4F8L, 0xFF4285F4L)
            add(listOf("com.viber.voip"), 0xFFBE75FFL, 0xFF7950E9L)
            add(listOf("im.vector.app", "io.element.android.x"), 0xFF0DBD8BL, 0xFF087F5BL)
            add(listOf("com.Slack"), 0xFF36C5F0L, 0xFF2EB67DL, 0xFFECB22EL, 0xFFE01E5AL)
            add(listOf("com.reddit.frontpage"), 0xFFFF4500L, 0xFFFF8717L)
            add(listOf("com.linkedin.android"), 0xFF0A66C2L, 0xFF70B5F9L)
            add(listOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill"), 0xFF25F4EEL, 0xFFFE2C55L)
            add(listOf("com.google.android.youtube", "com.google.android.apps.youtube.music"), 0xFFFF0033L, 0xFFFF6464L)
            add(listOf("com.spotify.music"), 0xFF1DB954L, 0xFF7CFF9EL)
            add(listOf("com.microsoft.office.outlook"), 0xFF0078D4L, 0xFF50B9FAL)
            add(listOf("ch.protonmail.android"), 0xFF6D4AFFL, 0xFFB49BFFL)
            add(listOf("com.microsoft.teams"), 0xFF6264A7L, 0xFF9B9DDCL)
            add(listOf("com.skype.raider"), 0xFF00AFF0L, 0xFF0078D7L)
            add(listOf("us.zoom.videomeetings"), 0xFF2D8CFFL, 0xFF76B6FFL)
            add(listOf("com.google.android.apps.tachyon"), 0xFF4285F4L, 0xFF34A853L)
            add(listOf("com.google.android.apps.dynamite"), 0xFF34A853L, 0xFF8DE4A8L)
            add(listOf("com.snapchat.android"), 0xFFFFFC00L, 0xFFFFD84DL)
            add(listOf("com.pinterest"), 0xFFE60023L, 0xFFFF6578L)
            add(listOf("com.tencent.mm"), 0xFF07C160L, 0xFF64DD95L)
            add(listOf("jp.naver.line.android"), 0xFF06C755L, 0xFF70EFA0L)
            add(listOf("com.kakao.talk"), 0xFFFEE500L, 0xFFE8BA20L)
            add(listOf("com.imo.android.imoim"), 0xFF2196F3L, 0xFF77CFFFL)
            add(listOf("com.zing.zalo"), 0xFF0068FFL, 0xFF65B4FFL)
            add(listOf("com.vkontakte.android"), 0xFF0077FFL, 0xFF65B8FFL)
            add(listOf("ru.ok.android"), 0xFFEE8208L, 0xFFFFB65FL)
            add(listOf("com.mail.ru"), 0xFF005FF9L, 0xFFFF9E00L)
            add(listOf("ru.yandex.mail"), 0xFFFC3F1DL, 0xFFFFCC00L)
            add(listOf("com.yahoo.mobile.client.android.mail"), 0xFF6001D2L, 0xFFA97DFFL)
            add(listOf("com.fsck.k9", "net.thunderbird.android"), 0xFF1373D9L, 0xFF73CFFFL)
            add(listOf("de.tutao.tutanota"), 0xFFA20018L, 0xFFFF5D6DL)
            add(listOf("com.fastmail.app"), 0xFF1685DDL, 0xFF6BCBFFL)
            add(listOf("com.blix.bluemail"), 0xFF1688F0L, 0xFF54C8FFL)
            add(listOf("com.ninefolders.hd3"), 0xFF3679C6L, 0xFF87B8ECL)
            add(listOf("com.duckduckgo.mobile.android"), 0xFFDE5833L, 0xFFFF966DL)
            add(listOf("com.google.android.apps.googlevoice"), 0xFF34A853L, 0xFF81DFA0L)
            add(listOf("com.google.android.apps.photos"), 0xFF4285F4L, 0xFFEA4335L, 0xFFFBBC04L, 0xFF34A853L)
            add(listOf("com.google.android.apps.docs"), 0xFF0F9D58L, 0xFF79DCA2L)
            add(listOf("com.google.android.calendar"), 0xFF4285F4L, 0xFF34A853L, 0xFFFBBC04L)
            add(listOf("com.google.android.keep"), 0xFFFBBC04L, 0xFFFFE18AL)
            add(listOf("com.google.android.apps.tasks"), 0xFF4285F4L, 0xFF8AB4F8L)
            add(listOf("com.teamspeak.ts3client"), 0xFF2580C3L, 0xFF91CBF2L)
            add(listOf("com.ringcentral.android"), 0xFFFF8800L, 0xFFFFBE70L)
            add(listOf("com.vonage.Mobile"), 0xFF6E2CFFL, 0xFFB49AFFL)
            add(listOf("com.nextcloud.talk2"), 0xFF0082C9L, 0xFF63C8F2L)
            add(listOf("com.beeper.android"), 0xFF7A5CFAL, 0xFFAFA0FFL)
            add(listOf("org.joinmastodon.android"), 0xFF6364FFL, 0xFFA4A4FFL)
            add(listOf("xyz.blueskyweb.app"), 0xFF1185FEL, 0xFF77C5FFL)
            add(listOf("chat.rocket.android"), 0xFFF5455CL, 0xFFFF8795L)

            // AI assistants: brand-inspired light palettes. Match only the actual notification package.
            add(listOf("com.openai.chatgpt"), 0xFFFFFFFFL, 0xFFB9C5D0L)
            add(listOf("com.anthropic.claude"), 0xFFD97757L, 0xFFF1B08DL)
            add(listOf("com.deepseek.chat"), 0xFF4D6BFEL, 0xFF82ABFFL)
            add(listOf("com.google.android.apps.bard"), 0xFF4285F4L, 0xFF67B5F9L, 0xFFAA78F5L, 0xFFF3A6D1L)
            add(listOf("ai.perplexity.app.android"), 0xFF20B8B5L, 0xFFA2E4DDL)
            add(listOf("ai.x.grok"), 0xFFE9E9E9L, 0xFF777E8CL)
            add(listOf("com.tongyi.intl"), 0xFF7559F4L, 0xFFB497FFL)
            add(listOf("ai.mistral.chat"), 0xFFFFD35BL, 0xFFFF922BL, 0xFFEF4923L)
            add(listOf("com.poe.android"), 0xFF7765FAL, 0xFFB8ABFFL)
            add(listOf("com.moonshot.kimichat"), 0xFFD8E9FFL, 0xFF7299E8L)
            add(listOf("com.facebook.stella"), 0xFF0866FFL, 0xFF49D5F8L, 0xFF9D70FFL)
            add(listOf("com.microsoft.office.officehubrow"), 0xFF26BCEBL, 0xFF6559F0L, 0xFFF5A650L)
        }

    /** Unknown apps return null so the caller uses the actual active theme. */
    fun spectrum(
        packageName: String,
        kind: HaloNoticeKind = HaloNoticeKind.MESSAGE,
    ): List<Long>? =
        when {
            kind == HaloNoticeKind.MISSED_CALL -> listOf(0xFF31E4A8L, 0xFF80F3B6L)
            kind == HaloNoticeKind.INCOMING_CALL -> null
            isTelegramPackage(packageName) -> catalog["org.telegram.messenger"]
            else -> catalog[packageName]
        }

    /** Compatibility helper for older two-color previews. */
    fun colors(
        packageName: String,
        kind: HaloNoticeKind = HaloNoticeKind.MESSAGE,
        fallback: List<Long> = listOf(HaloEffect.DEFAULT_PRIMARY_COLOR, HaloEffect.DEFAULT_SECONDARY_COLOR),
    ): Pair<Long, Long> {
        val palette = spectrum(packageName, kind) ?: fallback
        return palette.first() to palette.last()
    }
}

@Serializable
data class HaloFlowConfig(
    val enabled: Boolean = true,
    val music: HaloMusicMode = HaloMusicMode.SPECTRUM,
    val energy: HaloEnergyMode = HaloEnergyMode.OFF,
    val morph: HaloMorphStyle = HaloMorphStyle.FLOW,
    val notificationAccent: Boolean = true,
    /** Reminder duration, 5-60 minutes. Kept independent of the initial pill duration. */
    val notificationMinutes: Int = DEFAULT_NOTICE_MINUTES,
    /** Refresh the visible notification indicator at a human-readable cadence. */
    val notificationIntervalSeconds: Int = DEFAULT_NOTICE_SECONDS,
    val notificationMotion: HaloNoticeMotion = HaloNoticeMotion.BREATHE,
    val fusionTransition: HaloFusionTransition? = null,
    val spectrumStyle: HaloSpectrumStyle = HaloSpectrumStyle.PULSE_DANCE,
    val musicRing: HaloMusicRing = HaloMusicRing.TRACK_PROGRESS,
) {
    val noticeDurationMs: Long
        get() =
            notificationMinutes.coerceIn(MIN_NOTICE_MINUTES, MAX_NOTICE_MINUTES) * MILLIS_PER_MINUTE

    val noticeIntervalMs: Long
        get() =
            notificationIntervalSeconds.coerceIn(MIN_NOTICE_SECONDS, MAX_NOTICE_SECONDS) * MILLIS_PER_SECOND

    companion object {
        const val DEFAULT_NOTICE_MINUTES = 20
        const val DEFAULT_NOTICE_SECONDS = 10
        const val MIN_NOTICE_MINUTES = 5
        const val MAX_NOTICE_MINUTES = 60
        const val MIN_NOTICE_SECONDS = 5
        const val MAX_NOTICE_SECONDS = 60
        const val MILLIS_PER_SECOND = 1_000L
        const val MILLIS_PER_MINUTE = 60_000L
    }
}

data class MusicHaloState(
    val key: String,
    val packageName: String,
    val playing: Boolean,
    val positionMs: Long?,
    val durationMs: Long?,
    val observedAt: Long,
    val playbackSpeed: Float,
    val startedAt: Long,
    val islandEvent: IslandEvent,
    /** Metadata is retained for compatibility with earlier in-process callers, not classification. */
    val audioLike: Boolean = false,
) {
    fun progressAt(now: Long): Float? {
        val duration = durationMs ?: 0L
        val position = positionMs ?: -1L
        if (duration <= 0L || position < 0L) return null
        val speed = playbackSpeed.takeIf { playing && it.isFinite() && it >= 0f } ?: 0f
        val elapsed = (now - observedAt).coerceAtLeast(0L)
        return ((position.toDouble() + elapsed * speed.toDouble()) / duration).coerceIn(0.0, 1.0).toFloat()
    }
}

/** Estimate of net battery-side charging power, not a charger protocol or advertised wattage. */
enum class ChargeRate {
    UNKNOWN,
    SLOW,
    NORMAL,
    FAST,
    ;

    companion object {
        @Suppress("MagicNumber")
        fun estimate(
            currentMicroamps: Int,
            voltageMillivolts: Int,
        ): ChargeRate {
            if (currentMicroamps <= 0 || voltageMillivolts !in 2500..10000) return UNKNOWN
            val watts = currentMicroamps.toDouble() * voltageMillivolts / 1_000_000_000.0
            return when {
                watts > 100.0 -> UNKNOWN
                watts < 2.5 -> SLOW
                watts >= 7.5 -> FAST
                else -> NORMAL
            }
        }
    }
}

data class EnergyHaloState(
    val level: Int,
    val scale: Int,
    val plugged: Boolean,
    val charging: Boolean,
    val full: Boolean,
    val startedAt: Long,
    val recovered: Boolean = false,
    val chargeRate: ChargeRate = ChargeRate.UNKNOWN,
) {
    val progress: Float?
        get() = level.takeIf { it >= 0 }?.let { HaloProgress.normalize(it.toFloat(), scale.toFloat()) }
}

data class HaloNotice(
    val packageName: String,
    val atMillis: Long,
    val notificationKey: String? = null,
    val kind: HaloNoticeKind = HaloNoticeKind.MESSAGE,
    val count: Int = 1,
)

data class HaloFlowSnapshot(
    val music: MusicHaloState? = null,
    val energy: EnergyHaloState? = null,
    val notice: HaloNotice? = null,
    val notices: List<HaloNotice> = emptyList(),
    val activeCalls: Set<String> = emptySet(),
)

enum class HaloPresentationPhase { SEED, PILL, HANDOFF, HALO, UNMORPH, EXIT }

data class HaloFlowFocus(
    val task: HaloTask,
    val enterAt: Long,
    val expiresAt: Long = Long.MAX_VALUE,
    val decoration: Boolean = true,
    val showIndeterminate: Boolean = true,
    val dynamicProgress: Boolean = false,
    val noticeMotion: HaloNoticeMotion = HaloNoticeMotion.BREATHE,
    val noticeIntervalMs: Long = 10_000L,
    val noticeKind: HaloNoticeKind = HaloNoticeKind.MESSAGE,
    val liveMusicRing: Boolean = false,
) {
    fun phase(
        now: Long,
        opened: Boolean,
        style: HaloMorphStyle,
    ): HaloPresentationPhase =
        when {
            opened -> HaloPresentationPhase.UNMORPH
            now >= expiresAt -> HaloPresentationPhase.EXIT
            now < minOf(enterAt, task.startedAtMillis + HaloFlowPolicy.SEED_MS) -> HaloPresentationPhase.SEED
            now < enterAt -> HaloPresentationPhase.PILL
            now < enterAt + style.fadeMillis -> HaloPresentationPhase.HANDOFF
            else -> HaloPresentationPhase.HALO
        }

    fun frame(
        now: Long,
        style: HaloMorphStyle,
        motion: Boolean,
        transition: HaloFusionTransition? = null,
    ): HaloRingState {
        if (task.kind == HaloEventKind.MESSAGE) return noticeFrame(now, motion)
        val fade = if (motion) style.fadeMillis else 0L
        val handoff = handoffAt(now, fade, transition)
        val seed = motion && style == HaloMorphStyle.FLOW && phase(now, false, style) == HaloPresentationPhase.SEED
        val dimmed = task.status == HaloStatus.PAUSED
        val startAlpha = if (seed) SEED_ALPHA else handoff
        val endAlpha = if (!motion && now >= expiresAt) 0f else exitAlpha(now)
        val alpha = startAlpha * endAlpha * if (dimmed) HaloTimeline.DIMMED_ALPHA else 1f
        return HaloRingState(
            visible = alpha > 0f,
            alpha = alpha,
            progress = task.progress.takeUnless { seed || liveMusicRing },
            indeterminate = showsIndeterminate(seed),
            dimmed = dimmed,
            handoff = handoff,
        )
    }

    /** Единая точка вычисления передачи света: без морфинга — ступенька, с ним — кривая слияния. */
    private fun handoffAt(
        now: Long,
        fade: Long,
        transition: HaloFusionTransition?,
    ): Float =
        if (fade == 0L) {
            if (now >= enterAt) 1f else 0f
        } else {
            HaloFusionMath.handoff((now - enterAt).toFloat() / fade, transition)
        }

    /** Неопределённость показываем только когда у задачи нет собственного прогресса. */
    private fun showsIndeterminate(seed: Boolean): Boolean =
        (task.progress == null || liveMusicRing) && showIndeterminate && !seed

    private fun exitAlpha(now: Long): Float =
        if (now < expiresAt) 1f else 1f - HaloTimeline.smooth((now - expiresAt).toFloat() / HaloTimeline.EXIT_MS)

    /** The reminder owns the ring only after the pill hands the light over. */
    private val pulseStart: Long get() = enterAt + HaloTimeline.HANDOFF_MS

    /** A bounded 2.4s light beat each interval, with a low-power resting ring. */
    fun noticePulseActive(now: Long): Boolean =
        task.kind == HaloEventKind.MESSAGE && now >= pulseStart && now < expiresAt &&
            (now - pulseStart) % noticeIntervalMs < HaloFlowPolicy.NOTICE_PULSE_MS

    fun nextNoticePulse(now: Long): Long =
        when {
            task.kind != HaloEventKind.MESSAGE || now >= expiresAt -> Long.MAX_VALUE
            now < pulseStart -> pulseStart
            else -> pulseStart + ((now - pulseStart) / noticeIntervalMs + 1L) * noticeIntervalMs
        }

    @Suppress("MagicNumber") // Breathing envelope, two phases and ambient glow floor.
    private fun noticeFrame(
        now: Long,
        motion: Boolean,
    ): HaloRingState {
        if (now < enterAt || now >= expiresAt + HaloTimeline.EXIT_MS) return HaloRingState.Hidden
        val elapsed = (now - pulseStart).coerceAtLeast(0L)
        val pulse = elapsed % noticeIntervalMs
        val phase = (pulse.toFloat() / HaloFlowPolicy.NOTICE_PULSE_MS).coerceIn(0f, 1f)
        val beat =
            when (noticeMotion) {
                HaloNoticeMotion.BREATHE -> {
                    kotlin.math
                        .sin(Math.PI * phase)
                        .toFloat()
                        .coerceAtLeast(0f)
                }

                HaloNoticeMotion.BLINK -> {
                    kotlin.math
                        .sin(3.0 * Math.PI * phase)
                        .toFloat()
                        .coerceAtLeast(0f)
                }

                HaloNoticeMotion.STEADY -> {
                    0.65f
                }
            }
        val strength = if (motion) 0.22f + 0.78f * beat else 0.55f
        val handoff =
            if (motion) {
                HaloTimeline.smooth(((now - enterAt).toFloat() / HaloTimeline.HANDOFF_MS))
            } else {
                1f
            }
        val exit =
            if (now < expiresAt) {
                1f
            } else {
                1f - HaloTimeline.smooth((now - expiresAt).toFloat() / HaloTimeline.EXIT_MS)
            }
        val alpha = (strength * handoff * exit).coerceIn(0f, 1f)
        return HaloRingState(visible = alpha > 0f, alpha = alpha, handoff = handoff)
    }

    private companion object {
        const val SEED_ALPHA = 0.35f
    }
}

val HaloMorphStyle.fadeMillis: Long
    get() =
        when (this) {
            HaloMorphStyle.FLOW, HaloMorphStyle.OFF -> HaloTimeline.HANDOFF_MS
            HaloMorphStyle.SOFT -> 400L
            HaloMorphStyle.INSTANT -> 0L
        }

/**
 * Только одна задача владеет дугой. Обычное сообщение никогда не становится измеренным прогрессом.
 * A reminder is a paint layer, not an owner. Its timing never changes measured progress.
 */
data class HaloSecondaryReminder(
    val notice: HaloNotice,
    val strength: Float,
    val nextWake: Long,
)

@Suppress("MagicNumber")
object HaloSecondaryNotices {
    fun pending(
        snapshot: HaloFlowSnapshot,
        config: HaloConfig,
        now: Long,
    ): List<HaloNotice> {
        if (!config.isNoticeLayerActive(snapshot)) return emptyList()
        return snapshot.notices
            .ifEmpty { listOfNotNull(snapshot.notice) }
            .filter { notice ->
                now >= notice.atMillis && now < notice.expiresAt(config) &&
                    config.allows(notice.packageName, HaloEventKind.MESSAGE)
            }.groupBy { it.packageName }
            .values
            .mapNotNull { group -> group.maxByOrNull { it.atMillis } }
            .sortedWith(compareBy<HaloNotice> { it.atMillis }.thenBy { it.packageName })
    }

    fun reminder(
        notices: List<HaloNotice>,
        config: HaloConfig,
        now: Long,
        transfer: Boolean,
    ): HaloSecondaryReminder? {
        val first = notices.firstOrNull() ?: return null
        val baseSeconds =
            config.flow.notificationIntervalSeconds
                .coerceIn(HaloFlowConfig.MIN_NOTICE_SECONDS, HaloFlowConfig.MAX_NOTICE_SECONDS)
        val interval = baseSeconds * 1000L * (if (transfer) 2 else 1)
        val anchor = first.atMillis + interval
        val slot = ((now - anchor).coerceAtLeast(0L) / interval)
        val notice = notices[(slot % notices.size).toInt()]
        val phase = (now - anchor).coerceAtLeast(0L) % interval
        val pulse = HaloFlowPolicy.NOTICE_PULSE_MS
        val active = now >= anchor && phase < pulse
        val motion = config.apps[notice.packageName]?.notificationMotion ?: config.flow.notificationMotion
        val t = (phase.toDouble() / pulse).coerceIn(0.0, 1.0)
        val strength =
            if (!active) {
                0f
            } else {
                when (motion) {
                    HaloNoticeMotion.BREATHE -> kotlin.math.sin(Math.PI * t).toFloat()
                    HaloNoticeMotion.BLINK -> kotlin.math.abs(kotlin.math.sin(3 * Math.PI * t)).toFloat()
                    HaloNoticeMotion.STEADY -> 1f
                }
            }
        val wake =
            when {
                now < anchor -> anchor
                active -> now + 50L
                else -> now + interval - phase
            }
        return HaloSecondaryReminder(notice, strength.coerceIn(0f, 1f), wake)
    }

    fun colors(
        notice: HaloNotice,
        config: HaloConfig,
    ): List<Long>? {
        val rule = config.apps[notice.packageName]
        val primary = rule?.primaryColor?.takeUnless { it == HaloAppSettings.NO_COLOR }
        val secondary = rule?.secondaryColor?.takeUnless { it == HaloAppSettings.NO_COLOR }
        val brand = HaloNoticePalette.spectrum(notice.packageName, notice.kind)
        if (primary == null && secondary == null) return brand
        return listOf(
            primary ?: brand?.firstOrNull() ?: secondary!!,
            secondary ?: brand?.lastOrNull() ?: primary!!,
        )
    }
}

@Suppress("MagicNumber")
object HaloFlowPolicy {
    const val SEED_MS = 120L
    const val NOTICE_PULSE_MS = 2_400L
    const val NOTICE_MS = NOTICE_PULSE_MS // API compatibility for existing transfer accents
    const val ENERGY_PEEK_MS = 10_000L
    const val MEDIA_PILL_MS = 4_000L
    const val ENERGY_PILL_MS = 3_000L

    fun select(
        snapshot: HaloFlowSnapshot,
        config: HaloConfig,
        now: Long,
        cache: HaloNoticeCache? = null,
    ): HaloFlowFocus? {
        if (!config.isFlowActive(snapshot)) return null
        val music =
            snapshot.music
                ?.takeIf { config.allows(it.packageName, HaloEventKind.MEDIA) }
                ?.let {
                    musicFocus(it, config.flow, now, config.apps[it.packageName]?.musicSpectrum)
                }
        val energy = snapshot.energy?.let { energyFocus(it, config.flow.energy, now) }
        val notice = noticeFocus(snapshot, config, now, cache)
        val liveMusic = music?.takeUnless { it.task.status == HaloStatus.PAUSED }
        // New messages briefly interrupt a dancing music Halo; music resumes automatically.
        // Without live music the reminder yields to charging and to a paused player.
        return owner(config.ownerPriority, liveMusic, notice, energy, music, now)
    }

    /** Wake for a reminder even when a static transfer or charging ring owns the camera. */
    fun nextReminderWake(
        snapshot: HaloFlowSnapshot,
        config: HaloConfig,
        now: Long,
        cache: HaloNoticeCache? = null,
    ): Long {
        val notice = if (config.isFlowActive(snapshot)) noticeFocus(snapshot, config, now, cache) else null
        return notice?.wakeAt(now) ?: Long.MAX_VALUE
    }

    private fun musicFocus(
        state: MusicHaloState,
        flow: HaloFlowConfig,
        now: Long,
        spectrumOverride: Boolean?,
    ): HaloFlowFocus? {
        val mode = flow.music
        if (mode == HaloMusicMode.OFF) return null
        // SPECTRUM is no longer an indeterminate comet. The ring represents
        // the *actual playback duration* while only recognized music players dance.
        val progress = if (mode.isMeasured()) state.progressAt(now) else null
        val status = if (state.playing) HaloStatus.RUNNING else HaloStatus.PAUSED
        val eligible =
            mode == HaloMusicMode.SPECTRUM &&
                MusicHaloApps.shouldDance(state.packageName, spectrumOverride)
        val spectrum = eligible && state.playing
        val liveRing = eligible && flow.musicRing == HaloMusicRing.LIVE_RING
        val positionMoves = state.playing && state.playbackSpeed > 0f
        val dynamicProgress = !liveRing && progress != null && progress < 1f && positionMoves
        return HaloFlowFocus(
            task =
                HaloTask(
                    state.key,
                    state.packageName,
                    HaloEventKind.MEDIA,
                    status,
                    progress,
                    startedAtMillis = state.startedAt,
                ),
            enterAt = state.startedAt + MEDIA_PILL_MS,
            decoration = mode.showsWave(spectrum),
            showIndeterminate = showsIndeterminateRing(liveRing, mode),
            dynamicProgress = dynamicProgress,
            liveMusicRing = liveRing,
        )
    }

    private fun energyFocus(
        state: EnergyHaloState,
        mode: HaloEnergyMode,
        now: Long,
    ): HaloFlowFocus? {
        val enter = state.startedAt + ENERGY_PILL_MS
        val expires = if (mode == HaloEnergyMode.PEEK) enter + ENERGY_PEEK_MS else Long.MAX_VALUE
        val hidePeek = mode == HaloEnergyMode.PEEK && (state.recovered || now > expires + HaloTimeline.EXIT_MS)
        if (!state.plugged || mode == HaloEnergyMode.OFF || hidePeek) return null
        val status = if (state.charging || state.full) HaloStatus.RUNNING else HaloStatus.PAUSED
        return HaloFlowFocus(
            task =
                HaloTask(
                    "flow:battery",
                    "",
                    HaloEventKind.BATTERY,
                    status,
                    state.progress,
                    startedAtMillis = state.startedAt,
                ),
            enterAt = enter,
            expiresAt = expires,
            decoration = mode == HaloEnergyMode.WAVE && state.charging,
            showIndeterminate = false,
        )
    }

    private fun noticeFocus(
        snapshot: HaloFlowSnapshot,
        config: HaloConfig,
        now: Long,
        cache: HaloNoticeCache?,
    ): HaloFlowFocus? {
        val available = cache?.primary ?: primaryNotices(snapshot, config, now)
        val latest = available.firstOrNull() ?: return null
        // Several chats share the single ring: they take turns at the reminder cadence.
        val turn =
            ((now - latest.atMillis).coerceAtLeast(0L) / config.noticeIntervalMs(latest.packageName)) %
                available.size
        val current = available[turn.toInt()]
        val app = config.apps[current.packageName]
        return HaloFlowFocus(
            task =
                HaloTask(
                    "flow:notice:${current.packageName}",
                    current.packageName,
                    HaloEventKind.MESSAGE,
                    HaloStatus.RUNNING,
                    null,
                    startedAtMillis = current.atMillis,
                ),
            // Start the light handoff during the final half-second of the pill.
            enterAt = current.atMillis + pillMillis(current.packageName) - HaloTimeline.HANDOFF_MS,
            expiresAt = current.atMillis + config.noticeDurationMs(current.packageName),
            decoration = false,
            showIndeterminate = false,
            noticeMotion = app?.notificationMotion ?: config.flow.notificationMotion,
            noticeIntervalMs = config.noticeIntervalMs(current.packageName),
            noticeKind = current.kind,
        )
    }

    internal fun primaryNotices(
        snapshot: HaloFlowSnapshot,
        config: HaloConfig,
        now: Long,
    ): List<HaloNotice> {
        // Reminders are opt-in: without the accent no chat ever takes the ring.
        val notices =
            (snapshot.notices.ifEmpty { listOfNotNull(snapshot.notice) })
                .takeIf { config.flow.notificationAccent }
                .orEmpty()
        return notices
            .filter { now < it.expiresAt(config) + HaloTimeline.EXIT_MS }
            .filter { config.allows(it.packageName, HaloEventKind.MESSAGE) }
            .groupBy { it.packageName }
            .values
            .mapNotNull { entries -> entries.maxByOrNull { it.atMillis } }
            .sortedByDescending { it.atMillis }
    }

    /** Per-app reminder duration in millis, clamped to the configurable range. */
    private fun HaloConfig.noticeDurationMs(packageName: String): Long =
        (apps[packageName]?.notificationMinutes ?: flow.notificationMinutes)
            .coerceIn(HaloFlowConfig.MIN_NOTICE_MINUTES, HaloFlowConfig.MAX_NOTICE_MINUTES) *
            HaloFlowConfig.MILLIS_PER_MINUTE

    /** Per-app reminder cadence in millis, clamped to the configurable range. */
    private fun HaloConfig.noticeIntervalMs(packageName: String): Long =
        (apps[packageName]?.notificationIntervalSeconds ?: flow.notificationIntervalSeconds)
            .coerceIn(HaloFlowConfig.MIN_NOTICE_SECONDS, HaloFlowConfig.MAX_NOTICE_SECONDS) *
            HaloFlowConfig.MILLIS_PER_SECOND

    private fun pillMillis(packageName: String): Long =
        if (isTelegramPackage(packageName)) TELEGRAM_PILL_MS else STANDARD_PILL_MS

    private const val TELEGRAM_PILL_MS = 6_500L
    private const val STANDARD_PILL_MS = 4_000L
}

private const val TELEGRAM_X_PACKAGE = "org.thunderdog.challegram"

private fun isTelegramPackage(packageName: String): Boolean =
    packageName.startsWith("org.telegram.") || packageName == TELEGRAM_X_PACKAGE

/** Поток Halo активен: включён и нет активных звонков, забирающих камеру. */
private fun HaloConfig.isFlowActive(snapshot: HaloFlowSnapshot): Boolean =
    enabled && flow.enabled && snapshot.activeCalls.isEmpty()

/** Слой напоминаний активен только при включённом акценте уведомлений. */
private fun HaloConfig.isNoticeLayerActive(snapshot: HaloFlowSnapshot): Boolean =
    isFlowActive(snapshot) && flow.notificationAccent

private fun owner(
    priority: HaloOwnerPriority,
    liveMusic: HaloFlowFocus?,
    notice: HaloFlowFocus?,
    energy: HaloFlowFocus?,
    music: HaloFlowFocus?,
    now: Long,
): HaloFlowFocus? {
    val pulsedNotice = notice?.takeIf { it.noticePulseActive(now) }
    val fallback = energy ?: music ?: notice
    return when (priority) {
        HaloOwnerPriority.MUSIC_FIRST -> {
            liveMusic ?: fallback
        }

        HaloOwnerPriority.SMART, HaloOwnerPriority.MINIMAL -> {
            smartOwner(liveMusic, pulsedNotice, energy, notice, music)
        }

        HaloOwnerPriority.REMINDERS_FIRST -> {
            pulsedNotice ?: liveMusic ?: fallback
        }

        HaloOwnerPriority.TRANSFERS_FIRST -> {
            if (liveMusic == null) fallback else pulsedNotice ?: liveMusic
        }
    }
}

private fun smartOwner(
    liveMusic: HaloFlowFocus?,
    pulsedNotice: HaloFlowFocus?,
    energy: HaloFlowFocus?,
    notice: HaloFlowFocus?,
    music: HaloFlowFocus?,
): HaloFlowFocus? = liveMusic ?: pulsedNotice ?: energy ?: notice ?: music

private const val PULSE_WAKE_STEP_MS = 250L

private fun HaloFlowFocus.wakeAt(now: Long): Long =
    if (noticePulseActive(now)) {
        // Re-evaluate during the short pulse, including its end.
        minOf(now + PULSE_WAKE_STEP_MS, expiresAt)
    } else {
        minOf(nextNoticePulse(now), expiresAt.takeIf { it > now } ?: Long.MAX_VALUE)
    }

private fun HaloMusicMode.isMeasured(): Boolean =
    this == HaloMusicMode.TRACK_PROGRESS ||
        this == HaloMusicMode.WAVE_ON_PROGRESS ||
        this == HaloMusicMode.SPECTRUM

/** Волновая декорация: либо тематический режим, либо активный спектр. */
private fun HaloMusicMode.showsWave(spectrum: Boolean): Boolean =
    this == HaloMusicMode.WAVE || this == HaloMusicMode.WAVE_ON_PROGRESS || spectrum

/** Индикатор неопределённости уместен везде, кроме минимального и спектрального режимов. */
private fun showsIndeterminateRing(
    liveRing: Boolean,
    mode: HaloMusicMode,
): Boolean = liveRing || (mode != HaloMusicMode.MINIMAL && mode != HaloMusicMode.SPECTRUM)

private fun HaloNotice.expiresAt(config: HaloConfig): Long =
    atMillis + (config.apps[packageName]?.notificationMinutes ?: config.flow.notificationMinutes)
        .coerceIn(HaloFlowConfig.MIN_NOTICE_MINUTES, HaloFlowConfig.MAX_NOTICE_MINUTES) *
        HaloFlowConfig.MILLIS_PER_MINUTE

/** A playback position tick does not change notice membership or colors. */
class HaloNoticeCache {
    private var notices: List<HaloNotice>? = null
    private var single: HaloNotice? = null
    private var config: HaloConfig? = null
    private var accent = 0
    private var active = false
    var nextChange = Long.MAX_VALUE
        private set
    internal var primary = emptyList<HaloNotice>()
        private set
    var pending = emptyList<HaloNotice>()
        private set
    var dots = emptyList<Int>()
        private set
    private var palettes = emptyMap<HaloNotice, List<Long>?>()

    fun colors(notice: HaloNotice): List<Long>? = palettes[notice]

    fun update(
        snapshot: HaloFlowSnapshot,
        settings: HaloConfig,
        theme: Int,
        now: Long,
    ) {
        val visible = settings.isNoticeLayerActive(snapshot)
        val sameInput = notices === snapshot.notices && single == snapshot.notice && active == visible
        val sameStyle = settings === config && accent == theme
        if (sameInput && sameStyle && now < nextChange) return
        notices = snapshot.notices
        single = snapshot.notice
        config = settings
        accent = theme
        active = visible
        primary = HaloFlowPolicy.primaryNotices(snapshot, settings, now)
        pending = HaloSecondaryNotices.pending(snapshot, settings, now)
        nextChange = pending.minOfOrNull { it.expiresAt(settings) } ?: Long.MAX_VALUE
        primary.forEach { nextChange = minOf(nextChange, it.expiresAt(settings) + HaloTimeline.EXIT_MS) }
        snapshot.notices.ifEmpty { listOfNotNull(single) }.forEach {
            if (it.atMillis > now) nextChange = minOf(nextChange, it.atMillis)
        }
        palettes = pending.associateWith { HaloSecondaryNotices.colors(it, settings) }
        dots = pending.take(MAX_DOTS).map { colors(it)?.firstOrNull()?.toInt() ?: theme }
    }

    private companion object {
        const val MAX_DOTS = 4
    }
}
