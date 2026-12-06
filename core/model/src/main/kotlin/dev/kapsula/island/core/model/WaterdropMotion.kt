package dev.kapsula.island.core.model

import kotlin.math.pow

/** Edge-anchored cinematic effects keep the physical notch fixed. */
@Suppress("MagicNumber")
object WaterdropMotion {
    data class Frame(
        val along: Float,
        val inward: Float,
    )

    /** Classic notch handoff fades along the whole reveal, unlike early Orbit ownership. */
    fun classicVisibility(
        pill: Float,
        card: Float,
        accessory: Float = 0f,
    ): Float {
        val t = HaloLiquidMorph.coverage(pill, card, accessory)
        return 1f - t * t * (3f - 2f * t)
    }

    fun frame(
        style: MotionStyle,
        progress: Float,
    ): Frame {
        val p = progress.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f

        return when (style.effective) {
            MotionStyle.CRT -> {
                Frame(MotionTokens.smoothStep(p / 0.44f), CardMotionProfile.crtScreen(p))
            }

            MotionStyle.APERTURE -> {
                Frame(
                    MotionTokens.smoothStep(p / 0.84f),
                    MotionTokens.smoothStep((p - 0.12f) / 0.88f),
                )
            }

            MotionStyle.EVENT_HORIZON -> {
                Frame(p.pow(1.8f), p.pow(0.60f))
            }

            MotionStyle.MAGIC_LAMP -> {
                Frame(
                    MotionTokens.smoothStep((p - 0.24f) / 0.76f),
                    MotionTokens.smoothStep(p / 0.78f),
                )
            }

            MotionStyle.PHOENIX -> {
                Frame(
                    MotionTokens.smoothStep(p / 0.90f),
                    MotionTokens.smoothStep(p / 0.96f),
                )
            }

            MotionStyle.HEXAGON -> {
                Frame(
                    MotionTokens.smoothStep(p / 0.65f),
                    MotionTokens.smoothStep((p - 0.23f) / 0.77f),
                )
            }

            MotionStyle.ACCENT -> {
                Frame(
                    MotionTokens.smoothStep(p / 0.72f),
                    MotionTokens.smoothStep((p - 0.15f) / 0.85f),
                )
            }

            else -> {
                Frame(p, p)
            }
        }
    }
}
