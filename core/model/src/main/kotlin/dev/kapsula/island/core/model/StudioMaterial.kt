package dev.kapsula.island.core.model

/** Normalized motifs are created once and reused by both renderers. */
enum class StudioGroup { PREMIUM, NATURE, GRAPHIC, ARTISTIC, EXPERIMENTAL }

data class StudioSegment(
    val x1: Float,
    val y1: Float,
    val x2: Float,
    val y2: Float,
    val colorIndex: Int = 0,
)

data class StudioDot(
    val x: Float,
    val y: Float,
    val radius: Float,
    val colorIndex: Int = 0,
)

data class StudioPoint(
    val x: Float,
    val y: Float,
)

data class StudioPatch(
    val colorIndex: Int,
    val points: List<StudioPoint>,
)

data class StudioOval(
    val x: Float,
    val y: Float,
    val rx: Float,
    val ry: Float,
    val rotation: Float,
    val colorIndex: Int,
)

@Suppress("MagicNumber")
enum class StudioMaterial(
    val group: StudioGroup,
    val cardRadiusDp: Int,
    val pillRoundness: Float,
    val sheen: Float,
    val swatches: List<Long>,
) {
    CERAMIC(StudioGroup.PREMIUM, 22, 0.88f, 0.28f, listOf(0xFFD65B77L, 0xFFF4E5D0L, 0xFFCE9675L)),
    TIDE(StudioGroup.NATURE, 24, 0.91f, 0.68f, listOf(0xFF3B94ECL, 0xFF4FE6B0L, 0xFFC9F9F8L)),
    PRISM(StudioGroup.EXPERIMENTAL, 19, 0.88f, 0.8f, listOf(0xFFFF4D69L, 0xFFFFDC54L, 0xFF47E899L, 0xFF4D8FFFL)),
    CLAY(StudioGroup.NATURE, 26, 0.96f, 0.12f, listOf(0xFF294638L, 0xFFA6BC88L, 0xFFE4E9CBL)),
    ALLOY(StudioGroup.PREMIUM, 13, 0.66f, 0.24f, listOf(0xFFF1474DL, 0xFFB8BBC0L, 0xFF121214L)),
    OPAL(StudioGroup.PREMIUM, 25, 0.94f, 0.57f, listOf(0xFF91C8BCL, 0xFFD8A5C7L, 0xFFD8C78FL, 0xFF8E9DD3L)),
    TERMINAL(StudioGroup.GRAPHIC, 6, 0.3f, 0.21f, listOf(0xFF15110BL, 0xFFF5AA44L)),
    PAPER(StudioGroup.GRAPHIC, 4, 0.18f, 0.1f, listOf(0xFFE8E6DDL, 0xFF20211FL)),
    KINTSUGI(StudioGroup.ARTISTIC, 19, 0.85f, 0.28f, listOf(0xFF111C2BL, 0xFFECE4D0L, 0xFFD5AC61L)),
    MOCHI(StudioGroup.ARTISTIC, 28, 0.98f, 0.1f, listOf(0xFFB1DFC9L, 0xFFF2BFC5L, 0xFFC9BDF1L)),
    COMIC(StudioGroup.GRAPHIC, 12, 0.6f, 0.05f, listOf(0xFFA494EBL, 0xFFF8AE52L, 0xFF62C9BAL, 0xFFF5EDE0L)),
    THERMAL(StudioGroup.EXPERIMENTAL, 23, 0.91f, 0.67f, listOf(0xFF6958D8L, 0xFF7CE9C5L, 0xFFFF7455L, 0xFFFFCB60L)),
    PATINA(StudioGroup.PREMIUM, 18, 0.82f, 0.33f, listOf(0xFF19473FL, 0xFFD39B77L)),
    CHROME(StudioGroup.EXPERIMENTAL, 23, 0.9f, 0.75f, listOf(0xFFE1E5EDL, 0xFFA5F5CBL, 0xFF8975C7L)),
    VITRAIL(StudioGroup.ARTISTIC, 20, 0.85f, 0.4f, listOf(0xFFE15577L, 0xFFE5BA60L, 0xFF4DD5AFL, 0xFF6298F5L)),
    BIO(StudioGroup.NATURE, 26, 0.96f, 0.73f, listOf(0xFF72FFAEL, 0xFF26C8CCL, 0xFF5869FFL, 0xFFE6FA80L)),
    LAVA(StudioGroup.ARTISTIC, 30, 0.99f, 0.22f, listOf(0xFF29152FL, 0xFFF68A43L, 0xFFD8EB8AL, 0xFFF1D9A9L)),
    BLOOM(StudioGroup.NATURE, 30, 0.98f, 0.36f, listOf(0xFF180D20L, 0xFFBB577FL, 0xFFF9D9DEL, 0xFFC1DDA6L)),
    SAKURA(StudioGroup.PREMIUM, 26, .97f, .84f, listOf(0xFFA8D8FFL, 0xFFB49AECL, 0xFFEDB0D8L, 0xFFFFD0A6L)),
    WINTER(StudioGroup.PREMIUM, 24, .96f, .82f, listOf(0xFFB6DEFFL, 0xFF85AAE6L, 0xFFB8B9E9L, 0xFFF1D3A0L)),
    RAIN(StudioGroup.PREMIUM, 23, .97f, .86f, listOf(0xFFB9F8EFL, 0xFF82D9D5L, 0xFF4A9BA9L, 0xFFEDC68BL)),
    MOLTEN(StudioGroup.PREMIUM, 23, .97f, .42f, listOf(0xFFFF7836L, 0xFFFFA347L, 0xFFFF4420L, 0xFFFFE19AL)),
    ABYSS(StudioGroup.NATURE, 26, 0.96f, 0.73f, listOf(0xFF639EFFL, 0xFF83B8FFL, 0xFF535BCBL, 0xFFB9A7FAL)),
    FRACTAL(StudioGroup.PREMIUM, 24, .96f, .67f, listOf(0xFF9BB9FFL, 0xFF686DD7L, 0xFFB49AF4L, 0xFFF2D2A5L)),
    EMERALD(StudioGroup.PREMIUM, 23, .95f, .95f, listOf(0xFF30E7A8L, 0xFF087C60L, 0xFFBCFFDFL, 0xFFE5CFA2L)),
    AMETHYST(StudioGroup.PREMIUM, 23, .95f, .95f, listOf(0xFFBB65FFL, 0xFF6326BFL, 0xFFF1CCFFL, 0xFFB6A6FFL)),
    AQUARELLE(StudioGroup.ARTISTIC, 25, .98f, .86f, listOf(0xFF8DE7F5L, 0xFFA79BF8L, 0xFFF3A0D2L, 0xFFFFD5A0L)),
    PURR(StudioGroup.ARTISTIC, 25, .98f, .70f, listOf(0xFFE7C5F5L, 0xFFAF81E8L, 0xFF9ED8F7L, 0xFFFFD2A3L)),
    SUMI(StudioGroup.ARTISTIC, 24, .98f, .70f, listOf(0xFFF0DFC5L, 0xFF28231FL, 0xFFC33227L)),
    BAUHAUS(StudioGroup.ARTISTIC, 23, .96f, .82f, listOf(0xFFB74228L, 0xFFE9A32FL, 0xFF211B17L, 0xFFF1D5A9L)),
    PAPER_CUT(StudioGroup.ARTISTIC, 24, .98f, .28f, listOf(0xFF12434AL, 0xFF50928FL, 0xFFF1DAB1L, 0xFFF4D397L)),
    ;

    val artPrint: Boolean get() = this == SUMI || this == BAUHAUS || this == PAPER_CUT
    val gemstone: Boolean get() = this == EMERALD || this == AMETHYST
    val livingScene: Boolean get() = this in LIVING_SCENES
    val light: Boolean get() = this == PAPER || this == MOCHI || this == COMIC || this == SUMI
    val flat: Boolean get() = this == PAPER || this == COMIC || this == TERMINAL
    val strokeDp: Float get() =
        if (this == COMIC) {
            2f
        } else if (this == CHROME || this == PATINA) {
            1.6f
        } else {
            1f
        }

    val lines: List<StudioSegment> by lazy {
        when (this) {
            CERAMIC -> {
                listOf(StudioSegment(.05f, .10f, .95f, .10f, 2), StudioSegment(.05f, .90f, .95f, .90f, 2))
            }

            TIDE -> {
                (0..3).flatMap { i -> wave(.18f + i * .22f, .065f, .7f + i * .2f, i) }
            }

            PRISM -> {
                (0..3).map { i -> StudioSegment(.05f + i * .25f, 0f, .32f + i * .25f, 1f, i) }
            }

            CLAY -> {
                listOf(StudioSegment(.08f, .08f, .92f, .08f, 2))
            }

            ALLOY -> {
                (0..12).map { i -> StudioSegment(0f, i / 12f, 1f, i / 12f, 1) }
            }

            OPAL -> {
                (0..2).flatMap { i -> wave(.12f + i * .36f, .11f, .65f, i) }
            }

            TERMINAL -> {
                (0..7).map { i -> StudioSegment(i / 7f, 0f, i / 7f, 1f, 1) } +
                    (0..4).map { i -> StudioSegment(0f, i / 4f, 1f, i / 4f, 1) }
            }

            PAPER -> {
                listOf(StudioSegment(.06f, .10f, .94f, .10f, 1), StudioSegment(.06f, .9f, .94f, .9f, 1))
            }

            KINTSUGI -> {
                listOf(
                    StudioSegment(.25f, 0f, .34f, .28f, 2),
                    StudioSegment(.34f, .28f, .28f, .55f, 2),
                    StudioSegment(.28f, .55f, .45f, .78f, 2),
                    StudioSegment(.45f, .78f, .42f, 1f, 2),
                    StudioSegment(.34f, .28f, .61f, .4f, 2),
                    StudioSegment(.61f, .4f, .78f, 0f, 2),
                    StudioSegment(.45f, .78f, .73f, .7f, 2),
                    StudioSegment(.73f, .7f, .86f, 1f, 2),
                )
            }

            MOCHI -> {
                listOf(StudioSegment(.10f, .08f, .90f, .08f, 0))
            }

            COMIC -> {
                emptyList()
            }

            THERMAL -> {
                (0..5).flatMap { i -> wave(.11f + i * .15f, .095f, 1.1f, i % 4) }
            }

            PATINA -> {
                (0..9).map { i -> StudioSegment(.05f, i / 9f, .95f, i / 9f, 1) }
            }

            CHROME -> {
                (0..5).map { i -> StudioSegment(i * .20f - .25f, 0f, i * .20f + .30f, 1f, i % 3) }
            }

            VITRAIL -> {
                listOf(
                    StudioSegment(.22f, 0f, .14f, .55f, 1),
                    StudioSegment(.14f, .55f, .28f, 1f, 1),
                    StudioSegment(.14f, .55f, .51f, .39f, 1),
                    StudioSegment(.51f, .39f, .62f, 0f, 1),
                    StudioSegment(.51f, .39f, .73f, .76f, 1),
                    StudioSegment(.73f, .76f, 1f, .54f, 1),
                    StudioSegment(.73f, .76f, .65f, 1f, 1),
                )
            }

            BIO, ABYSS -> {
                (0..7).map { i -> StudioSegment(i * .15f, .78f, i * .15f + .06f, .94f, i % 4) }
            }

            LAVA -> {
                (0..2).flatMap { i -> wave(.18f + i * .34f, .16f, .72f, i + 1) }
            }

            MOLTEN, FRACTAL, EMERALD, AMETHYST, AQUARELLE, PURR, SUMI, BAUHAUS, PAPER_CUT -> {
                emptyList()
            }

            RAIN -> {
                (0..3).flatMap { i -> wave(.53f + i * .11f, .10f, .72f, i % 3) }
            }

            WINTER -> {
                (0..2).flatMap { i -> wave(.60f + i * .12f, .06f, .9f, i) }
            }

            SAKURA -> {
                listOf(StudioSegment(.87f, .10f, .96f, .22f, 2))
            }

            BLOOM -> {
                (0..3).flatMap { i ->
                    val x = .73f + i * .08f
                    listOf(
                        StudioSegment(x, .92f, x + .03f, .18f, 3),
                        StudioSegment(x + .02f, .55f, x - .04f, .37f, 3),
                        StudioSegment(x + .02f, .55f, x + .09f, .36f, 1),
                    )
                }
            }
        }
    }
    val dots: List<StudioDot> by lazy {
        when (this) {
            RAIN -> {
                List(
                    17,
                ) { i ->
                    StudioDot(
                        .05f + ((i * 37) % 90) / 100f,
                        .05f + ((i * 29) % 90) / 100f,
                        .009f + (i % 3) * .003f,
                        i % 3,
                    )
                }
            }

            WINTER -> {
                List(
                    16,
                ) { i ->
                    StudioDot(
                        .05f + ((i * 37) % 90) / 100f,
                        .05f + ((i * 23) % 90) / 100f,
                        .005f + (i % 3) * .002f,
                        i % 4,
                    )
                }
            }

            SAKURA -> {
                List(
                    18,
                ) { i ->
                    StudioDot(
                        .05f + ((i * 37) % 90) / 100f,
                        .05f + ((i * 23) % 90) / 100f,
                        .007f + (i % 3) * .003f,
                        i % 4,
                    )
                }
            }

            COMIC -> {
                List(45) { i -> StudioDot(.08f + (i % 9) * .105f, .12f + (i / 9) * .18f, .015f, 2) }
            }

            BIO, ABYSS -> {
                List(
                    20,
                ) { i ->
                    StudioDot(
                        .04f + ((i * 37) % 91) / 100f,
                        .04f + ((i * 23) % 91) / 100f,
                        .013f + (i % 3) * .005f,
                        i % 4,
                    )
                }
            }

            LAVA -> {
                listOf(StudioDot(.16f, .14f, .22f, 1), StudioDot(.9f, .83f, .27f, 2), StudioDot(.79f, .06f, .13f, 3))
            }

            BLOOM -> {
                List(7) { i ->
                    StudioDot(
                        .84f + .07f * kotlin.math.cos(i * 6.283185f / 7f),
                        .25f + .16f * kotlin.math.sin(i * 6.283185f / 7f),
                        .06f,
                        1,
                    )
                }
            }

            OPAL -> {
                listOf(StudioDot(.13f, .2f, .2f, 0), StudioDot(.86f, .84f, .24f, 3))
            }

            THERMAL -> {
                listOf(StudioDot(.13f, .88f, .28f, 2), StudioDot(.90f, .09f, .25f, 1))
            }

            VITRAIL -> {
                listOf(StudioDot(.08f, .2f, .16f, 0), StudioDot(.95f, .8f, .18f, 3))
            }

            else -> {
                emptyList()
            }
        }
    }
    val patches: List<StudioPatch> by lazy {
        when (this) {
            PRISM -> {
                listOf(
                    patch(0, 0f, 0f, .28f, 0f, .56f, 1f, 0f, 1f),
                    patch(1, .28f, 0f, .52f, 0f, .80f, 1f, .56f, 1f),
                    patch(2, .52f, 0f, .78f, 0f, 1.06f, 1f, .80f, 1f),
                    patch(3, .78f, 0f, 1f, 0f, 1f, 1f, 1.06f, 1f),
                )
            }

            VITRAIL -> {
                listOf(
                    patch(2, 0f, 0f, .22f, 0f, .14f, .55f, 0f, .32f),
                    patch(3, .22f, 0f, .62f, 0f, .51f, .39f, .14f, .55f),
                    patch(1, .62f, 0f, 1f, 0f, 1f, .54f, .73f, .76f, .51f, .39f),
                    patch(0, 0f, .32f, .14f, .55f, .28f, 1f, 0f, 1f),
                    patch(1, .14f, .55f, .51f, .39f, .73f, .76f, .65f, 1f, .28f, 1f),
                    patch(2, .73f, .76f, 1f, .54f, 1f, 1f, .65f, 1f),
                )
            }

            CHROME -> {
                listOf(
                    patch(0, 0f, 0f, .14f, 0f, .54f, 1f, .40f, 1f),
                    patch(1, .48f, 0f, .59f, 0f, .99f, 1f, .88f, 1f),
                )
            }

            COMIC -> {
                listOf(
                    patch(1, 0f, 0f, .30f, 0f, .13f, 1f, 0f, 1f),
                    patch(2, .83f, 0f, 1f, 0f, 1f, 1f, .67f, 1f),
                )
            }

            else -> {
                emptyList()
            }
        }
    }
    val ovals: List<StudioOval> by lazy {
        when (this) {
            SAKURA -> {
                emptyList()
            }

            BLOOM -> {
                List(8) { i ->
                    val angle = i * 6.283185f / 8f
                    StudioOval(
                        .86f + .075f * kotlin.math.cos(angle),
                        .33f + .20f * kotlin.math.sin(angle),
                        .044f,
                        .12f,
                        i * 45f + 90f,
                        if (i % 2 == 0) 1 else 2,
                    )
                } + listOf(StudioOval(.74f, .79f, .035f, .12f, -45f, 3), StudioOval(.92f, .64f, .035f, .12f, 40f, 3))
            }

            LAVA -> {
                listOf(
                    StudioOval(.1f, .25f, .21f, .33f, -20f, 1),
                    StudioOval(.27f, .04f, .16f, .28f, 30f, 1),
                    StudioOval(.95f, .72f, .20f, .37f, -28f, 2),
                    StudioOval(.74f, .14f, .09f, .16f, 35f, 3),
                )
            }

            MOCHI -> {
                listOf(StudioOval(.18f, .12f, .25f, .20f, 0f, 0), StudioOval(.88f, .87f, .26f, .29f, 0f, 1))
            }

            CLAY -> {
                listOf(StudioOval(.85f, .20f, .20f, .26f, -28f, 1))
            }

            else -> {
                emptyList()
            }
        }
    }

    private fun patch(
        index: Int,
        vararg xy: Float,
    ): StudioPatch = StudioPatch(index, xy.toList().chunked(2).map { StudioPoint(it[0], it[1]) })

    private fun wave(
        y: Float,
        amplitude: Float,
        cycles: Float,
        index: Int,
    ): List<StudioSegment> =
        List(16) { i ->
            val a = i / 16f
            val b = (i + 1) / 16f
            StudioSegment(
                a,
                y + amplitude * kotlin.math.sin(a * 6.283185f * cycles),
                b,
                y + amplitude * kotlin.math.sin(b * 6.283185f * cycles),
                index,
            )
        }

    private companion object {
        val LIVING_SCENES = setOf(SAKURA, WINTER, RAIN, MOLTEN, ABYSS, PURR)
    }
}
