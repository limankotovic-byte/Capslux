package dev.kapsula.island.core.model

/**
 * Восемь встроенных палитр (08 §2). Значения — наши собственные четырёхступенчатые
 * рампы (светлый → тёмный); в оригинале точные ступени трёх тем остались неизвестны
 * (`12` п.15), поэтому остальные рампы подобраны, а не скопированы.
 */
data class KapsulaPalette(
    val id: String,
    val displayName: String,
    /** Ступени рампы: 0 — самая светлая, 3 — самая тёмная. */
    val ramp: List<Long>,
) {
    init {
        require(ramp.size == RAMP_SIZE) { "Рампа палитры должна содержать $RAMP_SIZE ступени" }
    }

    val lightest: Long get() = ramp[0]
    val accent: Long get() = ramp[1]
    val mid: Long get() = ramp[2]
    val container: Long get() = ramp[3]

    companion object {
        const val RAMP_SIZE = 4
    }
}

/** Реестр палитр оформления. Идентификаторы стабильны — они хранятся в настройках. */
object KapsulaPalettes {
    const val DEFAULT_ID: String = "lavender"

    /** Палитра, собранная пользователем из одного цвета (08 §2: «создать свою»). */
    const val CUSTOM_ID: String = "custom"

    val LAVENDER = KapsulaPalette("lavender", "Лаванда", listOf(0xFFEADDFF, 0xFFD8BDF8, 0xFF9A7DBF, 0xFF4A2E63))
    val CORAL = KapsulaPalette("coral", "Коралл", listOf(0xFFFFDBD2, 0xFFFFB4A6, 0xFFC9756A, 0xFF63302A))
    val OCEAN = KapsulaPalette("ocean", "Океан", listOf(0xFFDDE3FF, 0xFFB4C4FF, 0xFF6E86D6, 0xFF2A3C6E))
    val SAND = KapsulaPalette("sand", "Песок", listOf(0xFFF6E7D2, 0xFFE2C49B, 0xFFB08A5E, 0xFF5A3F28))
    val INDIGO = KapsulaPalette("indigo", "Индиго", listOf(0xFFE0DDFF, 0xFFB9B2FF, 0xFF7C74C9, 0xFF322B63))
    val LIME = KapsulaPalette("lime", "Лайм", listOf(0xFFE8F5CC, 0xFFC9E88F, 0xFF8FAF55, 0xFF3F5220))
    val GRAPHITE = KapsulaPalette("graphite", "Графит", listOf(0xFFE8E8EC, 0xFFC3C3CB, 0xFF8A8A94, 0xFF3A3A42))

    /** Full app palette from our cyan → electric blue → violet Neon Island material. */
    val NEON = KapsulaPalette("neon", "Quantum Night", listOf(0xFF42E8FF, 0xFF168DFA, 0xFF5655DE, 0xFFA763FF))

    /** Neutral preset colors, including Halo when its palette mode is THEME. */
    val LIQUID_GLASS =
        KapsulaPalette("liquid_glass", "Titanium Mist", listOf(0xFFE8EDF0L, 0xFFB7D9D4L, 0xFF7A9699L, 0xFF303A42L))

    val CORAL_TIDE =
        KapsulaPalette(
            "coral_tide",
            "Coral Tide",
            listOf(CoralTideColors.PEARL, CoralTideColors.CORAL, CoralTideColors.TIDE, CoralTideColors.SURFACE),
        )

    val ECLIPSE_BLOOM = DualToneTheme.ECLIPSE_BLOOM.palette
    val VELVET_COSMOS = DualToneTheme.VELVET_COSMOS.palette
    val SOLAR_DRIFT = DualToneTheme.SOLAR_DRIFT.palette
    val NEBULA_GENESIS = DualToneTheme.NEBULA_GENESIS.palette
    val OBSIDIAN_FLAME = DualToneTheme.OBSIDIAN_FLAME.palette
    val CRIMSON_NOVA = DualToneTheme.CRIMSON_NOVA.palette

    /** Восемь фиксированных палитр, включая отдельный Neon, плюс «своя» [CUSTOM_ID]. */
    val ALL: List<KapsulaPalette> = listOf(LAVENDER, CORAL, OCEAN, SAND, INDIGO, LIME, GRAPHITE, NEON)

    fun byId(id: String): KapsulaPalette =
        (
            ALL +
                listOf(
                    LIQUID_GLASS,
                    CORAL_TIDE,
                    ECLIPSE_BLOOM,
                    VELVET_COSMOS,
                    SOLAR_DRIFT,
                    NEBULA_GENESIS,
                    OBSIDIAN_FLAME,
                    CRIMSON_NOVA,
                ) +
                DualToneTheme.entries.filter { it.studio != null }.map { it.palette }
        ).firstOrNull {
            it.id ==
                id
        }
            ?: LAVENDER

    /**
     * Своя палитра из одного цвета: ступени получаются смешиванием акцента
     * с белым (светлые ступени) и с чёрным (тёмные). Без HSL-библиотек —
     * линейная интерполяция каналов в sRGB, достаточная для плашек и свитчей.
     */
    fun customPalette(accentArgb: Long): KapsulaPalette {
        val accent = accentArgb and ARGB_MASK
        return KapsulaPalette(
            id = CUSTOM_ID,
            displayName = "Своя тема",
            ramp =
                listOf(
                    mix(accent, WHITE, LIGHT_STEP_FAR),
                    mix(accent, WHITE, LIGHT_STEP_NEAR),
                    mix(accent, BLACK, DARK_STEP_NEAR),
                    mix(accent, BLACK, DARK_STEP_FAR),
                ),
        )
    }

    private fun mix(
        color: Long,
        other: Long,
        ratio: Double,
    ): Long {
        val r = mixChannel(color, other, ratio, SHIFT_RED)
        val g = mixChannel(color, other, ratio, SHIFT_GREEN)
        val b = mixChannel(color, other, ratio, SHIFT_BLUE)
        return OPAQUE_MASK or (r shl SHIFT_RED) or (g shl SHIFT_GREEN) or b
    }

    private fun mixChannel(
        color: Long,
        other: Long,
        ratio: Double,
        shift: Int,
    ): Long {
        val from = ((color shr shift) and CHANNEL_MASK).toDouble()
        val to = ((other shr shift) and CHANNEL_MASK).toDouble()
        return (from + (to - from) * ratio).toLong() and CHANNEL_MASK
    }

    private const val WHITE = 0xFFFFFFFFL
    private const val BLACK = 0xFF000000L
    private const val OPAQUE_MASK = 0xFF000000L
    private const val ARGB_MASK = 0xFFFFFFFFL
    private const val CHANNEL_MASK = 0xFFL
    private const val SHIFT_RED = 16
    private const val SHIFT_GREEN = 8
    private const val SHIFT_BLUE = 0

    /** Доли смешивания со белым и чёрным для ступеней своей палитры. */
    private const val LIGHT_STEP_FAR = 0.72
    private const val LIGHT_STEP_NEAR = 0.12
    private const val DARK_STEP_NEAR = 0.35
    private const val DARK_STEP_FAR = 0.68
}
