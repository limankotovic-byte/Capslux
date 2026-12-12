// Схема темы — таблица токенов дизайн-системы (08 §1); числа здесь осмысленны
// по своей природе, как и hex-цвета в объявлениях свойств.
@file:Suppress("MagicNumber")

package dev.kapsula.island.core.ui.theme

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import android.os.SystemClock
import kotlinx.coroutines.delay
import dev.kapsula.island.core.model.SakuraPetals
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import dev.kapsula.island.core.ui.components.TactileIndication
import dev.kapsula.island.core.ui.components.LocalAbyssAtlas
import dev.kapsula.island.core.ui.components.rememberAbyssAtlas
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import dev.kapsula.island.core.model.StudioMaterial
import dev.kapsula.island.core.model.SceneMotion
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import dev.kapsula.island.core.model.DarkMode
import dev.kapsula.island.core.model.ThemeColors
import dev.kapsula.island.core.render.resolveThemeColors
import dev.kapsula.island.core.model.KapsulaPalette
import dev.kapsula.island.core.model.KapsulaPalettes
import dev.kapsula.island.core.model.ThemeConfig
import dev.kapsula.island.core.model.ThemePreset

/**
 * Тема приложения (08 §1–2). Схема собирается из палитры пользователя
 * (восемь встроенных + «своя» из одного цвета), поддерживает светлый и тёмный
 * режим, а также динамические цвета обоев (Material You) на Android 12+.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KapsulaTheme(
    theme: ThemeConfig = ThemeConfig(),
    content: @Composable () -> Unit,
) {
    val dark =
        when (theme.darkMode) {
            DarkMode.LIGHT -> false
            DarkMode.DARK -> true
            DarkMode.SYSTEM -> isSystemInDarkTheme()
        }
    val preset = theme.resolvedPreset()
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val colors = remember(context, configuration, preset) { resolveThemeColors(context, preset) }
    val scheme = remember(theme, dark, colors) { buildScheme(theme, dark, colors) }
    val accent = tactileColor(colors?.let { Color(it.primary) } ?: scheme.primary, scheme.secondary)
    val secondary = tactileColor(colors?.let { Color(it.secondary) } ?: scheme.secondary, accent)
    val touch = remember(accent, secondary, colors?.studio) { TactileIndication(accent, secondary, colors?.studio) }
    val materialRipple = remember(accent) { RippleConfiguration(color = accent) }
    val sakuraClock = if (colors?.studio?.livingScene == true && theme.sceneMotion != SceneMotion.STATIC)
        rememberSakuraClock(theme.sceneMotion) else null
    CompositionLocalProvider(
        LocalKapsulaDimens provides KapsulaDimens(
            cardRadius = (colors?.studio?.cardRadiusDp ?: 20).dp,
            cardRadiusSmall = (colors?.studio?.cardRadiusDp?.let { (it*0.60f).coerceIn(3f,18f) } ?: 12f).dp,
        ),
        LocalKapsulaNeon provides (preset == ThemePreset.QUANTUM_NIGHT),
        LocalKapsulaCoral provides (preset == ThemePreset.CORAL_TIDE),
        LocalKapsulaTitanium provides (preset == ThemePreset.LIQUID_GLASS),
        LocalDualToneTheme provides colors,
        LocalSceneMotion provides theme.sceneMotion,
        LocalSakuraClock provides sakuraClock,
        LocalAbyssAtlas provides rememberAbyssAtlas(colors?.studio, theme.sceneMotion),
        LocalContentColor provides scheme.onSurface,
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = studioTypography(colors?.studio),
            shapes = colors?.studio?.let { material ->
                Shapes(small = RoundedCornerShape((material.cardRadiusDp / 2).dp),
                    medium = RoundedCornerShape(material.cardRadiusDp.dp),
                    large = RoundedCornerShape(material.cardRadiusDp.dp),
                    extraLarge = RoundedCornerShape((material.cardRadiusDp + 4).dp))
            } ?: KapsulaShapes,
        ) {
            CompositionLocalProvider(
                LocalIndication provides touch,
                LocalRippleConfiguration provides materialRipple,
                content = content,
            )
        }
    }
}

private fun tactileColor(color: Color, fallback: Color): Color = when {
    color.luminance() < .86f -> color
    fallback.luminance() < .86f -> fallback
    else -> Color(0xFF8D9AAB)
}

/** Enabled only for the user-selected app Neon palette. */
val LocalKapsulaNeon = staticCompositionLocalOf { false }
val LocalKapsulaCoral = staticCompositionLocalOf { false }
val LocalDualToneTheme = staticCompositionLocalOf<ThemeColors?> { null }
val LocalSceneMotion = staticCompositionLocalOf { SceneMotion.ECO }
val LocalSakuraClock = staticCompositionLocalOf<State<Long>?> { null }
val LocalTabActive = compositionLocalOf { true }

@Composable
private fun rememberSakuraClock(mode: SceneMotion): State<Long> {
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val clock = remember { mutableLongStateOf(0L) }
    val interval = SakuraPetals.interval(mode)
    LaunchedEffect(lifecycleState,mode) {
        if (interval == 0L) { clock.longValue = 0L; return@LaunchedEffect }
        if (!lifecycleState.isAtLeast(Lifecycle.State.RESUMED)) return@LaunchedEffect
        while (true) {
            clock.longValue = SystemClock.uptimeMillis()
            delay(interval)
        }
    }
    return clock
}

/**
 * Тема рисует собственный «квантовый» хром: неон, коралл или двойная палитра.
 * Стекло считается отдельно — у него свои правила блика и кромки.
 */
@Composable
fun isQuantumTheme(): Boolean =
    LocalKapsulaNeon.current || LocalKapsulaCoral.current || LocalDualToneTheme.current != null

/** Скругления из 08 §4: малые 8–12 dp, карточки 16 dp, крупные 24–28 dp. */
val KapsulaShapes: Shapes =
    Shapes(
        extraSmall = RoundedCornerShape(8.dp),
        small = RoundedCornerShape(12.dp),
        medium = RoundedCornerShape(16.dp),
        large = RoundedCornerShape(24.dp),
        extraLarge = RoundedCornerShape(28.dp),
    )

/** Preserve system body metrics; only headings and short labels get material typography. */
private fun studioTypography(material: StudioMaterial?) = when (material) {
    StudioMaterial.TERMINAL -> KapsulaTypography.copy(
        displaySmall = KapsulaTypography.displaySmall.copy(fontFamily = FontFamily.Monospace),
        titleMedium = KapsulaTypography.titleMedium.copy(fontFamily = FontFamily.Monospace),
        labelMedium = KapsulaTypography.labelMedium.copy(fontFamily = FontFamily.Monospace, letterSpacing = 0.4.sp),
    )
    StudioMaterial.CERAMIC, StudioMaterial.KINTSUGI, StudioMaterial.BLOOM,
    StudioMaterial.PATINA, StudioMaterial.VITRAIL, StudioMaterial.SUMI, StudioMaterial.PAPER_CUT ->
        KapsulaTypography.copy(
            displaySmall = KapsulaTypography.displaySmall.copy(fontFamily = FontFamily.Serif),
            headlineSmall = KapsulaTypography.headlineSmall.copy(fontFamily = FontFamily.Serif),
        )
    StudioMaterial.PAPER, StudioMaterial.COMIC, StudioMaterial.BAUHAUS -> KapsulaTypography.copy(
        displaySmall = KapsulaTypography.displaySmall.copy(fontWeight = FontWeight.Black, letterSpacing = (-1).sp),
        titleMedium = KapsulaTypography.titleMedium.copy(fontWeight = FontWeight.Bold),
    )
    else -> KapsulaTypography
}
