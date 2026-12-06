package dev.kapsula.island.core.model

/** Local square coordinates preserve flower proportions on tall or wide surfaces. */
object SakuraOrnament {
    data class Curve(
        val x: Float,
        val y: Float,
        val c1x: Float,
        val c1y: Float,
        val c2x: Float,
        val c2y: Float,
        val endX: Float,
        val endY: Float,
        val width: Float,
    )

    data class Blossom(
        val x: Float,
        val y: Float,
        val radius: Float,
        val angle: Float,
    )

    val branches =
        listOf(
            Curve(1.04f, .02f, .84f, .12f, .88f, .41f, .39f, .64f, .020f),
            Curve(.83f, .32f, .71f, .22f, .61f, .15f, .47f, .18f, .011f),
            Curve(.64f, .49f, .56f, .43f, .44f, .36f, .28f, .39f, .009f),
            Curve(.77f, .39f, .82f, .52f, .91f, .56f, .90f, .73f, .011f),
            Curve(.48f, .59f, .37f, .69f, .27f, .67f, .18f, .79f, .008f),
            Curve(.59f, .23f, .52f, .30f, .43f, .29f, .38f, .27f, .006f),
        )
    val blossoms =
        listOf(
            Blossom(.83f, .30f, .077f, 13f),
            Blossom(.47f, .18f, .069f, -17f),
            Blossom(.28f, .39f, .061f, 32f),
            Blossom(.64f, .49f, .083f, 7f),
            Blossom(.90f, .73f, .069f, 41f),
            Blossom(.18f, .79f, .051f, -9f),
            Blossom(.38f, .27f, .043f, 18f),
        )
}
