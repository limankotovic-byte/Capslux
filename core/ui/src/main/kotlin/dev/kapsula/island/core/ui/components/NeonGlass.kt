@file:Suppress("MagicNumber")

package dev.kapsula.island.core.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.kapsula.island.core.ui.theme.LocalKapsulaNeon
import dev.kapsula.island.core.ui.theme.LocalDualToneTheme
import dev.kapsula.island.core.ui.theme.LocalKapsulaCoral
import dev.kapsula.island.core.ui.theme.CoralColors
import dev.kapsula.island.core.ui.theme.LocalKapsulaGlass
import dev.kapsula.island.core.ui.theme.QuantumColors as Q

private enum class NeonTexture { BACKDROP, TILE, ACTIVE_TILE }

/** Quiet matte surfaces for the app. Only a selected control uses the capsule rim. */
@Composable
internal fun Modifier.neonGlassSurface(shape: Shape, active: Boolean = false): Modifier =
    LocalDualToneTheme.current?.let { dualToneSurface(it, shape, active) }
        ?: if (
            LocalKapsulaCoral.current) coralSurface(shape,
            active) else if (active) quantumIconSurface(shape,
            emphasized = true) else clip(shape,
        )
        .background(Brush.verticalGradient(listOf(Q.Raised, Q.Surface)))
        .border(1.dp, Q.Border, shape)

/** The actual island's palette, echoed on small tiles rather than whole cards. */
@Composable
    // Плитка темы: три варианта материала и ранние выходы — часть контракта модификатора.
    @Suppress("ReturnCount")
internal fun Modifier.quantumIconSurface(shape: Shape, emphasized: Boolean = false): Modifier {
    val dual = LocalDualToneTheme.current
    if (dual != null) return dualToneSurface(dual, shape, accent = true)
    if (LocalKapsulaCoral.current) return coralTile(shape, emphasized)
    // Неон: градиентная плитка с бликом.
    val rimAlpha = if (emphasized) 0.95f else 0.62f
    return clip(shape)
        .drawWithCache {
            val kind=if(emphasized) NeonTexture.ACTIVE_TILE else NeonTexture.TILE
            val texture=staticThemeTexture(kind,size,this,layoutDirection) {
                drawRect(Brush.linearGradient(listOf(Q.IconTop, Q.IconMiddle, Q.IconBottom)))
                drawRect(Brush.radialGradient(
                    listOf(Q.Cyan.copy(alpha = if (emphasized) 0.22f else 0.12f), Color.Transparent),
                    center = Offset(size.width * 0.25f, size.height * 0.12f),
                    radius = size.maxDimension.coerceAtLeast(1f) * 0.72f,
                ))
            }
            onDrawBehind { drawSakuraTexture(texture) }
        }
        .border(
            1.dp,
            Brush.linearGradient(listOf(Q.Cyan, Q.RimMiddle, Q.Violet).map { it.copy(alpha = rimAlpha) }),
            shape,
        )
}

@Composable
internal fun Modifier.neonGlassOrb(
    shape: Shape = RoundedCornerShape(100),
    active: Boolean = false,
): Modifier = neonGlassSurface(shape, active)

/** Preserve standard ripple, accessibility and click ownership; animate only while pressed. */
@Composable
internal fun Modifier.quantumClickable(
    role: Role = Role.Button,
    onClickLabel: String? = null,
    onClick: () -> Unit,
): Modifier {
    val themed = LocalKapsulaNeon.current || LocalKapsulaGlass.current ||
        LocalKapsulaCoral.current || LocalDualToneTheme.current != null
    if (!themed) return clickable(role = role, onClickLabel = onClickLabel, onClick = onClick)
    val rain = isRainTheme()
    val source = remember { MutableInteractionSource() }
    val pressed = source.collectIsPressedAsState()
    val scale = animateFloatAsState(
        if (pressed.value) 0.975f else 1f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 480f),
        label = "quantum-press",
    )
    return graphicsLayer {
        val s=scale.value
        scaleX=if(rain) 1f+(1f-s)*.65f else s
        scaleY=if(rain) 1f-(1f-s)*1.8f else s
    }
        .clickable(
            interactionSource = source,
            indication = if (rain) null else LocalIndication.current,
            role = role,
            onClickLabel = onClickLabel,
            onClick = onClick,
        )
}

/** Static cached backdrop, without waves, borders, blur or animation. */
@Composable
fun NeonBackdrop(modifier: Modifier = Modifier) {
    androidx.compose.foundation.layout.Box(
        modifier.fillMaxSize().drawWithCache {
            val texture=staticThemeTexture(NeonTexture.BACKDROP,size,this,layoutDirection,large=true) {
            val base = Brush.verticalGradient(listOf(Color(0xFF101526), Q.Background, Color(0xFF0D0B19)))
            val radius = size.maxDimension.coerceAtLeast(1f) * 0.56f
            val violet = Brush.radialGradient(
                listOf(Color(0x305139A0), Color.Transparent),
                center = Offset(size.width * 0.96f, size.height * 0.07f),
                radius = radius,
            )
            val blue = Brush.radialGradient(
                listOf(Color(0x182B629A), Color.Transparent),
                center = Offset(0f, size.height * 0.76f),
                radius = radius,
            )
                drawRect(base)
                drawRect(violet)
                drawRect(blue)
            }
            onDrawBehind { drawSakuraTexture(texture) }
        },
    )
}
