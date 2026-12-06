@file:Suppress("MagicNumber") // Hex-цвета и доли свечения сцены превью — токены дизайна.

package dev.kapsula.island.core.ui.components

import androidx.compose.runtime.Composable
import dev.kapsula.island.core.model.ThemeColors
import androidx.compose.ui.Modifier
import dev.kapsula.island.core.ui.theme.LocalKapsulaNeon
import dev.kapsula.island.core.ui.theme.LocalDualToneTheme
import dev.kapsula.island.core.ui.theme.LocalKapsulaCoral
import dev.kapsula.island.core.ui.theme.CoralColors
import dev.kapsula.island.core.ui.theme.LocalKapsulaTitanium
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope

private enum class PreviewTexture { CORAL, TITANIUM, QUANTUM, VIOLET }

/** One quiet violet studio for the settings previews; does not affect the real overlay. */
fun DrawScope.drawPreviewBackdrop(
    quantum: Boolean = false,
    pureGlass: Boolean = false,
    coral: Boolean = false,
    dual: ThemeColors? = null,
) {
    if (dual != null) {
        drawDualToneBackdrop(dual)
        return
    }
    val kind = when {
        coral -> PreviewTexture.CORAL
        pureGlass -> PreviewTexture.TITANIUM
        quantum -> PreviewTexture.QUANTUM
        else -> PreviewTexture.VIOLET
    }
    val texture=staticThemeTexture(kind,size,this,layoutDirection) {
        when(kind) {
            PreviewTexture.CORAL -> drawCoralBackdrop()
            PreviewTexture.TITANIUM -> drawTitaniumBackdrop()
            PreviewTexture.QUANTUM -> drawQuantumBackdrop()
            PreviewTexture.VIOLET -> drawVioletBackdrop()
        }
    }
    drawSakuraTexture(texture)
}

private fun DrawScope.drawCoralBackdrop() {
    drawRect(Brush.linearGradient(listOf(CoralColors.Cool, CoralColors.Background, CoralColors.Deep)))
    val radius = (size.width * CORAL_RADIUS).coerceAtLeast(1f)
    drawRect(
        Brush.radialGradient(
            listOf(CoralColors.Coral.copy(alpha = 0.24f), Color.Transparent),
            Offset(size.width * 0.10f, size.height * 0.12f),
            radius,
        ),
    )
    drawRect(
        Brush.radialGradient(
            listOf(CoralColors.Tide.copy(alpha = 0.23f), Color.Transparent),
            Offset(size.width * 0.92f, size.height * 0.80f),
            radius,
        ),
    )
}

private fun DrawScope.drawTitaniumBackdrop() {
    drawRect(Brush.linearGradient(listOf(Color(0xFF536360), Color(0xFF30373D), Color(0xFF191D22))))
    val radius = (size.width * TITANIUM_RADIUS).coerceAtLeast(1f)
    drawRect(
        Brush.radialGradient(
            listOf(Color(0x80CAD8E1), Color.Transparent),
            center = Offset(size.width * 0.14f, size.height * 0.07f),
            radius = radius,
        ),
    )
    drawRect(
        Brush.radialGradient(
            listOf(Color(0x508BA4B2), Color.Transparent),
            center = Offset(size.width * 0.95f, size.height * 0.78f),
            radius = radius,
        ),
    )
}

private fun DrawScope.drawQuantumBackdrop() {
    drawRect(Brush.linearGradient(listOf(Color(0xFF221C3D), Color(0xFF10162B), Color(0xFF090D19))))
    val radius = (size.width * QUANTUM_RADIUS).coerceAtLeast(1f)
    drawRect(
        Brush.radialGradient(
            listOf(Color(0x303C9AD9), Color.Transparent),
            center = Offset(size.width * 0.25f, size.height * 0.25f),
            radius = radius,
        ),
    )
    drawRect(
        Brush.radialGradient(
            listOf(Color(0x405139A0), Color.Transparent),
            center = Offset(size.width * 0.90f, size.height * 0.20f),
            radius = radius,
        ),
    )
}

private fun DrawScope.drawVioletBackdrop() {
    drawRect(Brush.verticalGradient(listOf(Color(0xFF2C1D3C), Color(0xFF181023), Color(0xFF0C0913))))
    val radius = size.width * VIOLET_RADIUS
    if (radius <= 0f) return
    drawRect(
        Brush.radialGradient(
            listOf(Color(0x806D294E), Color.Transparent),
            center = Offset(size.width * 0.10f, 0f),
            radius = radius,
        ),
    )
    drawRect(
        Brush.radialGradient(
            listOf(Color(0x78583992), Color.Transparent),
            center = Offset(size.width * 0.94f, 0f),
            radius = radius,
        ),
    )
}

/** Радиусы свечения подобраны под ширину сцены превью. */
private const val CORAL_RADIUS = 0.75f
private const val TITANIUM_RADIUS = 0.85f
private const val QUANTUM_RADIUS = 0.62f
private const val VIOLET_RADIUS = 0.67f

@Composable
fun Modifier.previewStageBackground(): Modifier {
    val quantum = LocalKapsulaNeon.current
    val pure = LocalKapsulaTitanium.current
    val coral = LocalKapsulaCoral.current
    val dual = LocalDualToneTheme.current
    return drawWithCache { onDrawBehind { drawPreviewBackdrop(quantum, pure, coral, dual) } }
}
