package dev.kapsula.island.core.model

import kotlinx.serialization.Serializable

/**
 * Набор эффектов свечения вокруг фронтальной камеры (ТЗ §4).
 * Значения не меняют длину измеренной дуги — только её оформление.
 */
@Serializable
enum class HaloEffectKind {
    /** Главный режим: сине-фиолетовая волна света вдоль кольца. */
    WAVE_GRADIENT,
    BREATHING,
    COMET_ORBIT,
    CIRCLE_TRACE,
    SOFT_PULSE,
    HEARTBEAT,
    ORBITING_DOTS,
    SEGMENTED_FLOW,
    NEON_BLOOM,

    /** Цветовые сегменты разных ожидающих событий; **не** проценты (ТЗ §4). */
    MULTI_APP_SEGMENTS,
    ;

    val isAnimated: Boolean
        get() = this != CIRCLE_TRACE && this != NEON_BLOOM && this != MULTI_APP_SEGMENTS
}

/** Вид события, для которого можно назначить отдельный эффект (ТЗ §9). */
@Serializable
enum class HaloEventSlot {
    NOTIFICATION,
    DOWNLOAD,
    TRANSFER,
    CALL,
    CHARGING,
    ERROR,
    COMPLETION,
    MUSIC,
}

/** Направление движения света по кольцу (по умолчанию — по часовой стрелке, ТЗ §3). */
@Serializable
enum class HaloDirection {
    CLOCKWISE,
    COUNTER_CLOCKWISE,
}

/** Откуда кольцо берёт цвета (ТЗ §9: тема / Wave Gradient / сплошной / два своих HEX). */
@Serializable
enum class HaloPaletteMode {
    /** Текущая тема Kapsula (акцент интерфейса). */
    THEME,
    WAVE_GRADIENT,
    SOLID,
    CUSTOM_GRADIENT,
}

/** Что показывать, когда достоверного процента нет (ТЗ §9). */
@Serializable
enum class HaloUnknownProgress {
    WAVE,
    PILL_ONLY,
    HIDDEN,
}

/** Как выбирается задача для кольца при нескольких загрузках (ТЗ §7, §9). */
@Serializable
enum class HaloFocusPolicy {
    SELECTED,
    LAST_ACTIVE,
    SOURCE_PRIORITY,
}

/**
 * Настройки Halo для одного приложения (ТЗ §9). Правило «событие приложения важнее
 * приложения, приложение важнее категории, категория важнее общего пресета» держится
 * на том, что этот объект лишь **перекрывает** общий пресет ([HaloConfig.effect]).
 */
@Serializable
data class HaloAppSettings(
    val packageName: String,
    /** Выключено — кольцо не показывает события этого приложения вовсе. */
    val enabled: Boolean = true,
    /** Показывать загрузки и передачи этого приложения кольцом (ТЗ §9). */
    val showDownloads: Boolean = true,
    /** null = known music players only; true/false = explicit override per app. */
    val musicSpectrum: Boolean? = null,
    /** null: inherit general reminder settings. */
    val notificationMinutes: Int? = null,
    val notificationIntervalSeconds: Int? = null,
    val notificationMotion: HaloNoticeMotion? = null,
    /** Дополнительный приоритет в выборе фокусной задачи: больше — важнее (ТЗ §7). */
    val priority: Int = 0,
    /** Свои цвета; [NO_COLOR] — наследовать глобальные (ТЗ §9). */
    val primaryColor: Long = NO_COLOR,
    val secondaryColor: Long = NO_COLOR,
) {
    companion object {
        /** «Цвет не задан»: значит, берём глобальный. */
        const val NO_COLOR: Long = 0L
    }
}

/**
 * Параметры одного эффекта Halo (ТЗ §4: duration, repeat, speed, thickness, glowRadius,
 * glowIntensity, opacity, primaryColor, secondaryColor, direction).
 */
@Serializable
data class HaloEffect(
    val kind: HaloEffectKind = HaloEffectKind.WAVE_GRADIENT,
    val durationMs: Int = DEFAULT_DURATION_MS,
    /** 0 — повторять бесконечно, пока событие активно. */
    val repeatCount: Int = 0,
    val speedPercent: Int = DEFAULT_SPEED_PERCENT,
    val thicknessDp: Float = DEFAULT_THICKNESS_DP,
    val glowRadiusDp: Float = DEFAULT_GLOW_RADIUS_DP,
    val glowIntensityPercent: Int = DEFAULT_GLOW_PERCENT,
    val opacityPercent: Int = DEFAULT_OPACITY_PERCENT,
    val primaryColorArgb: Long = DEFAULT_PRIMARY_COLOR,
    val secondaryColorArgb: Long = DEFAULT_SECONDARY_COLOR,
    val direction: HaloDirection = HaloDirection.CLOCKWISE,
    val fusionEffect: HaloFusionEffect = HaloFusionEffect.LEGACY,
    val colorMotion: HaloColorMotion = HaloColorMotion.CHROMATIC_FLOW,
) {
    /** Spectrum is a separate, media-only decoration; retain old serialized values safely. */
    fun withoutGeneralSpectrum(): HaloEffect =
        if (fusionEffect == HaloFusionEffect.SPECTRUM) {
            copy(fusionEffect = HaloFusionEffect.PRECISION)
        } else {
            this
        }

    fun polished(): HaloEffect =
        withoutGeneralSpectrum().let {
            it.copy(
                kind = if (it.kind == HaloEffectKind.CIRCLE_TRACE) HaloEffectKind.WAVE_GRADIENT else it.kind,
                colorMotion =
                    if (it.colorMotion == HaloColorMotion.STATIC) {
                        HaloColorMotion.CHROMATIC_FLOW
                    } else {
                        it.colorMotion
                    },
            )
        }

    val animates: Boolean get() =
        (
            if (fusionEffect ==
                HaloFusionEffect.LEGACY
            ) {
                kind.isAnimated
            } else {
                fusionEffect.animated
            }
        ) ||
            (colorMotion != HaloColorMotion.STATIC && colorMotion != HaloColorMotion.ADAPTIVE)
    val periodMillis: Int
        get() =
            (
                durationMs.coerceIn(MIN_PERIOD_MS, MAX_PERIOD_MS) *
                    DEFAULT_SPEED_PERCENT / speedPercent.coerceIn(MIN_SPEED_PERCENT, MAX_SPEED_PERCENT)
            ).coerceAtLeast(MIN_PERIOD_MS)

    companion object {
        const val DEFAULT_DURATION_MS: Int = 1_400
        const val DEFAULT_SPEED_PERCENT: Int = 100
        const val MIN_SPEED_PERCENT: Int = 25
        const val MAX_SPEED_PERCENT: Int = 200
        private const val MIN_PERIOD_MS: Int = 200
        private const val MAX_PERIOD_MS: Int = 10_000
        const val DEFAULT_THICKNESS_DP: Float = 2.5f
        const val DEFAULT_GLOW_RADIUS_DP: Float = 10f
        const val DEFAULT_GLOW_PERCENT: Int = 45
        const val DEFAULT_OPACITY_PERCENT: Int = 90

        /** Палитра по умолчанию (ТЗ §9): #00D9FF → #327DFF → #9454FF. */
        const val DEFAULT_PRIMARY_COLOR: Long = 0xFF00D9FF
        const val DEFAULT_SECONDARY_COLOR: Long = 0xFF9454FF
        const val DEFAULT_MID_COLOR: Long = 0xFF327DFF
    }
}

/**
 * Настройки Halo целиком (ТЗ §9). Отдельно от [IslandSettings], чтобы включение
 * кольца не влияло на поведение самой Kapsula при выключенном Halo.
 */
@Serializable
data class HaloConfig(
    /** Halo вкл/выкл независимо от самой Kapsula (ТЗ §9). */
    val enabled: Boolean = true,
    val paletteMode: HaloPaletteMode = HaloPaletteMode.THEME,
    /** Общий эффект; отдельные виды событий перекрывают его через [eventEffects]. */
    val effect: HaloEffect = HaloEffect(),
    val eventEffects: Map<HaloEventSlot, HaloEffect> = emptyMap(),
    /**
     * Радиус кольца в dp от центра объектива; 0 — рассчитать автоматически
     * (край объектива + [gapDp] + половина толщины).
     */
    val radiusDp: Float = 0f,
    /** Минимальный зазор от фактического отверстия камеры, dp (ТЗ §3). */
    val gapDp: Float = DEFAULT_GAP_DP,
    /** Брать цвета из текущей темы Kapsula, если выбран [HaloPaletteMode.THEME]. */
    val useCurrentTheme: Boolean = true,
    /** «Передавать прогресс из пилюли в кольцо» (ТЗ §9). */
    val transferFromPill: Boolean = true,
    /** Сколько обычная пилюля видна до передачи в кольцо, мс (ТЗ §2.1.3: 2–8 с). */
    val pillDurationMs: Int = DEFAULT_PILL_DURATION_MS,
    /** «Halo до окончания загрузки» (ТЗ §9). */
    val untilTransferEnd: Boolean = true,
    val unknownProgress: HaloUnknownProgress = HaloUnknownProgress.WAVE,
    val focusPolicy: HaloFocusPolicy = HaloFocusPolicy.LAST_ACTIVE,
    /** Halo в полноэкранных приложениях; по умолчанию выключено (ТЗ §8.6). */
    val inFullscreen: Boolean = false,
    /** Перекрытия по приложениям: «приложение важнее общего пресета» (ТЗ §9). */
    val apps: Map<String, HaloAppSettings> = emptyMap(),
    val flow: HaloFlowConfig = HaloFlowConfig(),
    val fusionPalette: HaloFusionPalette? = null,
    val customFusionColors: List<Long> = emptyList(),
    val multiActivity: Boolean = false,
    val ecoMotion: Boolean = false,
    val powerProfile: PowerProfile? = null,
    /** Orbit hands the camera contour to the pill before it occupies the anchor. */
    val orbitHandoff: Boolean = true,
    val ownerPriority: HaloOwnerPriority = HaloOwnerPriority.SMART,
    /** Optional low-power light when no eligible event owns the camera. */
    val idleLight: Boolean = false,
    /** Old null and LEGACY values resolve to Orbit; retained for backup compatibility. */
    val coordinatedTransition: HaloCoordinatedTransition? = HaloCoordinatedTransition.ORBIT,
    /** Use the calibrated compact camera footprint; manual radius and gap remain saved. */
    val fitCameraContour: Boolean = true,
) {
    val resolvedTransition: HaloCoordinatedTransition
        get() =
            coordinatedTransition?.takeUnless { it == HaloCoordinatedTransition.LEGACY }
                ?: HaloCoordinatedTransition.ORBIT

    val coordinatedHandoff: Boolean get() = resolvedTransition != HaloCoordinatedTransition.LEGACY

    /** Эффект для конкретного вида события: своё правило важнее общего пресета (ТЗ §4). */
    val profile: PowerProfile
        get() = powerProfile ?: if (ecoMotion) PowerProfile.BALANCED else PowerProfile.SMOOTH

    fun effectFor(slot: HaloEventSlot): HaloEffect =
        (eventEffects[slot]?.takeIf { slot in customizableSlots } ?: effect).polished()

    /** Keep old enum values readable but migrate retired choices on every settings load. */
    fun polished(): HaloConfig =
        copy(
            effect = effect.polished(),
            eventEffects = eventEffects.filterKeys { it in customizableSlots }.mapValues { it.value.polished() },
            paletteMode = if (paletteMode == HaloPaletteMode.SOLID) HaloPaletteMode.THEME else paletteMode,
            useCurrentTheme = if (paletteMode == HaloPaletteMode.SOLID) true else useCurrentTheme,
            unknownProgress =
                if (unknownProgress == HaloUnknownProgress.HIDDEN) {
                    HaloUnknownProgress.WAVE
                } else {
                    unknownProgress
                },
            coordinatedTransition = resolvedTransition,
            orbitHandoff = true,
            ownerPriority =
                when (ownerPriority) {
                    HaloOwnerPriority.TRANSFERS_FIRST, HaloOwnerPriority.REMINDERS_FIRST -> HaloOwnerPriority.SMART
                    else -> ownerPriority
                },
            flow =
                flow.copy(
                    music =
                        when (flow.music) {
                            HaloMusicMode.TRACK_PROGRESS, HaloMusicMode.MINIMAL -> HaloMusicMode.WAVE_ON_PROGRESS
                            else -> flow.music
                        },
                ),
        )

    /** Эффект для пары «приложение + вид события»: цвета приложения перекрывают пресет. */
    fun effectFor(
        packageName: String?,
        slot: HaloEventSlot,
    ): HaloEffect {
        val base = effectFor(slot)
        val app = packageName?.let { apps[it] } ?: return base
        return base.copy(
            primaryColorArgb =
                app.primaryColor.takeIf { it != HaloAppSettings.NO_COLOR } ?: base.primaryColorArgb,
            secondaryColorArgb =
                app.secondaryColor.takeIf { it != HaloAppSettings.NO_COLOR } ?: base.secondaryColorArgb,
        )
    }

    /**
     * Показывает ли кольцо событие приложения. Выключенный пакет гасит всё, а
     * [HaloAppSettings.showDownloads] относится только к загрузкам и передачам (ТЗ §9).
     */
    fun allows(
        packageName: String?,
        kind: HaloEventKind,
    ): Boolean {
        val app = packageName?.let { apps[it] } ?: return true
        val transfer = kind == HaloEventKind.DOWNLOAD || kind == HaloEventKind.TRANSFER
        return app.enabled && (!transfer || app.showDownloads)
    }

    /** Дополнительный приоритет пакета в выборе фокусной задачи (ТЗ §7). */
    fun priorityOf(packageName: String?): Int = packageName?.let { apps[it]?.priority } ?: 0

    fun showsRingFor(task: HaloTask): Boolean =
        enabled && allows(task.sourcePackage, task.kind) &&
            (task.progress != null || unknownProgress == HaloUnknownProgress.WAVE)

    /** Длительность пилюли в разрешённом диапазоне 2–8 с (ТЗ §9). */
    val pillDurationClampedMs: Int
        get() = pillDurationMs.coerceIn(PILL_DURATION_MIN_MS, PILL_DURATION_MAX_MS)

    companion object {
        private val customizableSlots = setOf(HaloEventSlot.CHARGING)
        const val DEFAULT_GAP_DP: Float = 0f
        const val DEFAULT_PILL_DURATION_MS: Int = 4_000
        const val PILL_DURATION_MIN_MS: Int = 2_000
        const val PILL_DURATION_MAX_MS: Int = 8_000
    }
}

/**
 * Арифметика дуги (ТЗ §3, §11): старт в точке «12 часов», заполнение по часовой
 * стрелке, `progress 0/25/50/68/75/100 %` → `0°/90°/180°/244.8°/270°/360°`.
 *
 * Живёт в `core/model` без зависимостей от Android, поэтому проверяется unit-тестом.
 */
object HaloProgress {
    /** Начало дуги на канве: −90° — это «12 часов» в системе координат `Canvas`. */
    const val START_ANGLE_DEGREES: Float = -90f

    const val FULL_SWEEP_DEGREES: Float = 360f

    /** Длина заполненной дуги в градусах; `null`, NaN и бесконечность дают 0. */
    fun sweepDegrees(progress: Float?): Float {
        val value = progress?.takeIf { it.isFinite() } ?: return 0f
        return value.coerceIn(0f, 1f) * FULL_SWEEP_DEGREES
    }

    /**
     * Доля из пары «прогресс/максимум». Недостоверные входы (`max <= 0`, NaN, inf)
     * дают `null` — это indeterminate, а не 0 % (ТЗ §7).
     */
    fun normalize(
        progress: Float,
        maximum: Float,
    ): Float? {
        if (!progress.isFinite() || !maximum.isFinite() || maximum <= 0f) return null
        return (progress / maximum).coerceIn(0f, 1f)
    }
}

@Serializable
enum class PowerProfile { SMOOTH, BALANCED, SAVER }
