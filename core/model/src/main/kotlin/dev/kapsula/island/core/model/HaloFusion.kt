package dev.kapsula.island.core.model

import kotlinx.serialization.Serializable
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/** Legacy settings remain valid; the new library is opt-in per effect. */
@Serializable
enum class HaloFusionEffect {
    LEGACY,
    AURORA,
    LIQUID_FLOW,
    TWIN_COMET,
    PULSE_ECHO,
    CRYSTAL,
    SPECTRUM,
    PRECISION,
    ;

    val animated: Boolean get() = this != LEGACY && this != PRECISION
}

@Serializable
enum class HaloFusionTransition { LIQUID_MORPH, SPRING_FUSION, LIGHT_FLOW, MINIMAL_FADE }

@Serializable
enum class HaloColorMotion { STATIC, CHROMATIC_FLOW, BREATHING, ENERGY_CHASE, DUAL_FUSION, ADAPTIVE }

@Suppress("MagicNumber")
@Serializable
enum class HaloFusionPalette(
    val first: Long,
    val middle: Long,
    val last: Long,
) {
    QUANTUM_NIGHT(0xFF35DFFF, 0xFF566EFF, 0xFFBD64FF),
    CORAL_TIDE(0xFFFF857D, 0xFFF4C69C, 0xFF65DCC7),
    NORTHERN_AURORA(0xFF4CF1AC, 0xFF42BAFF, 0xFFC984FF),
    SOLAR_FIRE(0xFFFF8453, 0xFFFFC65E, 0xFFFFF0B3),
    CRYSTAL_GLASS(0xFFF2FFFF, 0xFF89AECA, 0xFFD9E7FA),
    ECLIPSE_BLOOM(0xFFFF739F, 0xFF895AF6, 0xFFFFBE83),
    DEEP_OCEAN(0xFF1239AC, 0xFF007EDF, 0xFF27EADD),
    VENOM(0xFFD2FF5C, 0xFF30D981, 0xFF097A65),
    ;

    /** Подпись для списков настроек: QUANTUM_NIGHT → «Quantum Night». */
    fun label(): String =
        name.lowercase().split('_').joinToString(" ") { word ->
            word.replaceFirstChar { it.uppercase() }
        }
}

/** Independent color phase; never used to alter measured progress. */
@Suppress("MagicNumber")
object HaloFusionMath {
    /** Semantic event accents, with explicit per-app colors resolved by the overlay first. */
    fun adaptivePalette(kind: HaloEventKind): HaloFusionPalette? =
        when (kind) {
            HaloEventKind.BATTERY, HaloEventKind.CALL -> HaloFusionPalette.VENOM
            HaloEventKind.DOWNLOAD, HaloEventKind.TRANSFER, HaloEventKind.VPN -> HaloFusionPalette.DEEP_OCEAN
            HaloEventKind.MEDIA -> HaloFusionPalette.QUANTUM_NIGHT
            HaloEventKind.TIMER -> HaloFusionPalette.SOLAR_FIRE
            HaloEventKind.INSTALL -> HaloFusionPalette.NORTHERN_AURORA
            HaloEventKind.MESSAGE, HaloEventKind.SYSTEM -> null
        }

    const val COLOR_BLEND_MS = 320L
    const val ECO_TICK_MS = 100L

    fun handoff(
        progress: Float,
        transition: HaloFusionTransition?,
    ): Float {
        val p = progress.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
        if (p == 0f || p == 1f) return p
        return when (transition) {
            HaloFusionTransition.SPRING_FUSION -> {
                (1.0 - exp(-5.5 * p) * cos(7.0 * p)).toFloat().coerceIn(0f, 1f)
            }

            HaloFusionTransition.LIGHT_FLOW -> {
                p * p * (3f - 2f * p)
            }

            else -> {
                HaloTimeline.smooth(p)
            }
        }
    }

    /** A stable outer activity rail: each color means presence, never completion. */
    fun activityColors(
        tasks: List<HaloTask>,
        flow: HaloFlowSnapshot,
        config: HaloConfig,
        now: Long,
        themeAccent: Long = HaloEffect.DEFAULT_PRIMARY_COLOR,
    ): List<Int> {
        if (!config.multiActivity || !config.enabled) return emptyList()
        val colors = linkedMapOf<String, Int>()
        addTaskColors(colors, tasks, config)
        if (config.flow.enabled) {
            addFlowColors(colors, flow, config, now, themeAccent)
        }
        return colors.values
            .take(MAX_ACTIVITY_COLORS)
            .takeIf { it.size > 1 }
            .orEmpty()
    }

    /** Активные задачи: каждая присутствует на рельсе, пока живёт. */
    private fun addTaskColors(
        colors: MutableMap<String, Int>,
        tasks: List<HaloTask>,
        config: HaloConfig,
    ) {
        tasks.filter { it.status.isActive && config.showsRingFor(it) }.sortedBy { it.id }.forEach {
            addColor(colors, config, "task:" + it.id, it.kind, it.sourcePackage)
        }
    }

    /** Музыка, зарядка и напоминания: зарядка важнее музыки, напоминание важнее обеих. */
    private fun addFlowColors(
        colors: MutableMap<String, Int>,
        flow: HaloFlowSnapshot,
        config: HaloConfig,
        now: Long,
        themeAccent: Long,
    ) {
        flow.music?.takeIf { it.playing && config.flow.music != HaloMusicMode.OFF }?.let {
            addColor(colors, config, "music", HaloEventKind.MEDIA, it.packageName)
        }
        flow.energy?.takeIf { isEnergyVisible(it, config, now) }?.let {
            addColor(colors, config, "energy", HaloEventKind.BATTERY, "")
        }
        if (config.flow.notificationAccent) {
            addNoticeColors(colors, flow, config, now, themeAccent)
        }
    }

    /** Зарядка видна всегда, кроме режима PEEK — там только первые минуты после подключения. */
    private fun isEnergyVisible(
        energy: EnergyHaloState,
        config: HaloConfig,
        now: Long,
    ): Boolean =
        when {
            !energy.plugged || config.flow.energy == HaloEnergyMode.OFF -> {
                false
            }

            config.flow.energy != HaloEnergyMode.PEEK -> {
                true
            }

            else -> {
                !energy.recovered &&
                    now < energy.startedAt + HaloFlowPolicy.ENERGY_PILL_MS + HaloFlowPolicy.ENERGY_PEEK_MS
            }
        }

    /** Напоминания живут заданное время; тело сообщения не хранится, только ключ. */
    private fun addNoticeColors(
        colors: MutableMap<String, Int>,
        flow: HaloFlowSnapshot,
        config: HaloConfig,
        now: Long,
        themeAccent: Long,
    ) {
        val notices = flow.notices.ifEmpty { listOfNotNull(flow.notice) }
        notices.sortedBy { it.packageName }.forEach { notice ->
            val minutes = noticeMinutes(config, notice.packageName)
            if (now < notice.atMillis + minutes * HaloFlowConfig.MILLIS_PER_MINUTE) {
                addColor(
                    colors,
                    config,
                    "notice:" + notice.packageName,
                    HaloEventKind.MESSAGE,
                    notice.packageName,
                    HaloNoticePalette.spectrum(notice.packageName, notice.kind)?.firstOrNull() ?: themeAccent,
                )
            }
        }
    }

    /** Цвет источника: своя настройка приложения, затем палитра события, затем значение по умолчанию. */
    private fun addColor(
        colors: MutableMap<String, Int>,
        config: HaloConfig,
        key: String,
        kind: HaloEventKind,
        pkg: String,
        fallback: Long? = null,
    ) {
        if (!config.allows(pkg, kind)) return
        val color =
            config.apps[pkg]?.primaryColor?.takeUnless { it == HaloAppSettings.NO_COLOR }
                ?: fallback ?: adaptivePalette(kind)?.first ?: HaloEffect.DEFAULT_PRIMARY_COLOR
        colors[key] = color.toInt()
    }

    /** Минуты напоминания для пакета: своя настройка приложения важнее общей. */
    private fun noticeMinutes(
        config: HaloConfig,
        pkg: String,
    ): Int {
        val minutes = config.apps[pkg]?.notificationMinutes ?: config.flow.notificationMinutes
        return minutes.coerceIn(HaloFlowConfig.MIN_NOTICE_MINUTES, HaloFlowConfig.MAX_NOTICE_MINUTES)
    }

    fun colorRotation(
        motion: HaloColorMotion,
        phase: Float,
    ): Float {
        val p = phase.takeIf { it.isFinite() }?.mod(1f) ?: 0f
        return when (motion) {
            HaloColorMotion.STATIC, HaloColorMotion.ADAPTIVE -> 0f
            HaloColorMotion.CHROMATIC_FLOW -> p * 360f
            HaloColorMotion.BREATHING -> sin(p * 2f * PI.toFloat()) * 48f
            HaloColorMotion.ENERGY_CHASE -> p * 720f
            HaloColorMotion.DUAL_FUSION -> sin(p * 2f * PI.toFloat()) * 100f
        }
    }
}

/** Рельс показывает не больше четырёх активностей: больше не читается. */
private const val MAX_ACTIVITY_COLORS = 4
