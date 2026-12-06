package dev.kapsula.island.core.render

import android.content.res.AssetManager
import android.graphics.Typeface

/** The same variable font weights for the overlay and the settings gallery. */
object IslandFonts {
    private val bundled = setOf("exo2", "comfortaa", "unbounded", "jetbrainsmono")

    fun resolve(assets: AssetManager?, family: String, bold: Boolean): Typeface {
        if (family in bundled && assets != null) {
            val weight = if (bold) BOLD_WEIGHT else NORMAL_WEIGHT
            return runCatching {
                Typeface.Builder(assets, "kapslux-fonts/$family.ttf")
                    .setFontVariationSettings("'wght' $weight")
                    .setWeight(weight)
                    .build()
            }.getOrNull() ?: Typeface.create("sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
        }
        return Typeface.create(family, if (bold) Typeface.BOLD else Typeface.NORMAL)
    }

    private const val BOLD_WEIGHT = 650
    private const val NORMAL_WEIGHT = 400
}
