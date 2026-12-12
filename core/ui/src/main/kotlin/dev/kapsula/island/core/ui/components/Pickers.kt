@file:Suppress("MagicNumber")

package dev.kapsula.island.core.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.kapsula.island.core.model.GestureType
import dev.kapsula.island.core.model.KapsulaPalette
import dev.kapsula.island.core.model.KapsulaPalettes
import dev.kapsula.island.core.ui.R
import dev.kapsula.island.core.ui.theme.LocalKapsulaDimens
import dev.kapsula.island.core.ui.theme.LocalTabActive
import dev.kapsula.island.core.ui.theme.LocalKapsulaNeon
import dev.kapsula.island.core.ui.theme.LocalKapsulaCoral
import dev.kapsula.island.core.ui.theme.LocalKapsulaGlass
import dev.kapsula.island.core.ui.theme.LocalDualToneTheme
import dev.kapsula.island.core.ui.theme.QuantumColors as Q
import kotlinx.coroutines.delay

@Composable
fun ThemeSwatchGrid(
    palettes: List<KapsulaPalette>,
    customAccent: Long?,
    selectedId: String,
    onSelect: (KapsulaPalette) -> Unit,
    modifier: Modifier = Modifier,
    onCustomClick: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier.fillMaxWidth().selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        palettes.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { palette ->
                    ThemeSwatch(
                        palette = palette,
                        selected = palette.id == selectedId,
                        modifier = Modifier.weight(1f),
                        onClick = { onSelect(palette) },
                    )
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        if (onCustomClick != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val customPalette =
                    customAccent?.let(KapsulaPalettes::customPalette)
                        ?: KapsulaPalettes.customPalette(DEFAULT_CUSTOM_ACCENT)
                ThemeSwatch(
                    palette = customPalette,
                    selected = selectedId == KapsulaPalettes.CUSTOM_ID,
                    modifier = Modifier.weight(1f),
                    onClick = onCustomClick,
                )
                Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ThemeSwatch(
    palette: KapsulaPalette,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .clip(RoundedCornerShape(14.dp))
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
                .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        Brush.horizontalGradient(
                            if (palette.id == KapsulaPalettes.NEON.id) {
                                listOf(Q.Background, Q.Raised, Q.Cyan, Q.Violet)
                            } else palette.ramp.map { Color(it) },
                        ),
                    )
                    .then(
                        if (selected) {
                            Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(10.dp))
                        } else {
                            Modifier
                        },
                    ),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    // Выбор объявлен состоянием `selectable`, отдельная подпись не нужна.
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.inverseSurface,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = palette.displayName,
            style = MaterialTheme.typography.bodySmall,
            color =
                if (selected) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun AccentColorRow(
    colors: List<Long>,
    selected: Long?,
    onSelect: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        itemsIndexed(colors) { index, color ->
            val isSelected = selected != null && (selected and 0xFFFFFF) == (color and 0xFFFFFF)
            // У свотча нет текста: без подписи TalkBack читает просто «кнопка».
            val swatchLabel = accentSwatchLabel(index, colors.size)
            // Внешний слот 48 dp — тач-таргет по 02 §10; сам кружок остаётся 40 dp.
            Box(
                modifier =
                    Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .selectable(selected = isSelected, role = Role.RadioButton) { onSelect(color) }
                        .semantics {
                            contentDescription = swatchLabel
                        },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color(color))
                            .then(
                                if (isSelected) {
                                    Modifier.border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                } else {
                                    Modifier
                                },
                            ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun IconVariantPicker(
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    onAddClick: (() -> Unit)? = null,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(
            modifier = Modifier.padding(6.dp).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconVariants.forEachIndexed { index, icon ->
                IconVariantTile(
                    icon = icon,
                    description = stringResource(R.string.core_icon_variant_description, index + 1),
                    selected = index == selectedIndex,
                    onClick = { onSelect(index) },
                )
            }
            if (onAddClick != null) {
                IconVariantTile(
                    icon = Icons.Filled.Add,
                    description = stringResource(R.string.core_add_icon),
                    selected = false,
                    role = Role.Button,
                    onClick = onAddClick,
                )
            }
        }
    }
}

@Composable
private fun IconVariantTile(
    icon: ImageVector,
    description: String,
    selected: Boolean,
    onClick: () -> Unit,
    role: Role = Role.RadioButton,
) {
    val dimens = LocalKapsulaDimens.current
    // 6 вариантов + «Добавить» помещаются в строку при 40 dp; 48 dp здесь не влезает
    // по ширине экрана, поэтому размер плитки остаётся токеном `iconTile`.
    val interaction =
        if (role == Role.Button) {
            Modifier.clickable(role = Role.Button, onClick = onClick)
        } else {
            Modifier.selectable(selected = selected, role = role, onClick = onClick)
        }
    Box(
        modifier =
            Modifier
                .size(dimens.iconTile)
                .clip(RoundedCornerShape(10.dp))
                .then(
                    if (isRainTheme()) {
                        Modifier.neonGlassSurface(RoundedCornerShape(10.dp),active=selected)
                    } else {
                        Modifier.background(
                            if(selected)MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                        )
                    },
                )
                .then(interaction)
                .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint =
                if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
fun ReliabilityCard(
    statusTitle: String,
    statusSubtitle: String,
    journal: List<String>,
    incidents: Int,
    modifier: Modifier = Modifier,
    onFix: () -> Unit,
) {
    KapsulaCard(modifier = modifier) {
        Column {
            Text(
                text = statusTitle,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = statusSubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            journal.take(MAX_JOURNAL_LINES).forEach { line ->
                Text(
                    text = line,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 2.dp),
                )
            }
            if (incidents > 0) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = pluralStringResource(R.plurals.core_unexpected_close_count, incidents, incidents),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            TextButton(onClick = onFix) {
                Text(text = stringResource(R.string.core_fix), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

enum class GesturePreviewMode { CAPSULE, HALO, CAMERA }

/** A real gesture demonstration with a moving touch marker, not a text pill. */
@Composable
@Suppress("MagicNumber")
fun GestureStagePreview(
    gestureLabel: String,
    actionTitle: String,
    modifier: Modifier = Modifier,
    gesture: GestureType = GestureType.TAP,
    mode: GesturePreviewMode = GesturePreviewMode.CAPSULE,
    onReplay: (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val theme = LocalDualToneTheme.current
    val colors = if (theme != null) {
        GestureStageColors(
            body = listOf(Color(theme.warmSurface), Color(theme.background), Color(theme.coolSurface)),
            rim = theme.rimColors.map { Color(it) },
            ink = Color(theme.ink),
            accent = Color(theme.primary),
            muted = Color(theme.muted),
        )
    } else {
        GestureStageColors(
            body = listOf(scheme.surfaceContainerHigh, scheme.surface, scheme.surfaceContainer),
            rim = listOf(scheme.primary, scheme.secondary),
            ink = scheme.onSurface,
            accent = scheme.primary,
            muted = scheme.onSurfaceVariant,
        )
    }
    val clock = remember { Animatable(0f) }
    val active = LocalTabActive.current
    LaunchedEffect(gesture, mode, active) {
        if (!active) return@LaunchedEffect
        while (true) {
            clock.snapTo(0f)
            clock.animateTo(1f, tween(1450))
            delay(500)
        }
    }
    Column(
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
            .previewStageBackground()
            .then(if (onReplay != null) Modifier.clickable(onClick = onReplay) else Modifier)
            .semantics { contentDescription = AccessibilityText.gesture(gestureLabel, actionTitle) }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(gestureLabel, style = MaterialTheme.typography.labelMedium,
            color = colors.ink)
        Canvas(Modifier.fillMaxWidth().height(82.dp)) {
            val t = clock.value
            val touch = ((t - 0.12f) / 0.65f).coerceIn(0f, 1f)
            val pulse = gesturePulse(gesture, t)
            val center = Offset(size.width / 2f, 29.dp.toPx())
            val h = 30.dp.toPx() * (1f - 0.06f * pulse)
            val w = 114.dp.toPx() * (1f - 0.04f * pulse)
            val pillOrigin = Offset(center.x - w / 2f, center.y - h / 2f)
            when (mode) {
                GesturePreviewMode.CAPSULE -> {
                    drawStagePill(pillOrigin, w, h, colors)
                    drawStageGlyph(center, w, h, t, colors)
                }
                GesturePreviewMode.HALO -> {
                    drawCircle(colors.accent.copy(alpha = 0.15f), 18.dp.toPx(), center)
                    drawCircle(colors.accent, 13.dp.toPx(), center, style = Stroke(2.dp.toPx()))
                    drawCircle(Color(0xFF080A0D), 8.dp.toPx(), center)
                }
                GesturePreviewMode.CAMERA -> {
                    drawCircle(colors.accent.copy(alpha = 0.12f), 18.dp.toPx(), center)
                    drawCircle(colors.muted.copy(alpha = 0.45f), 18.dp.toPx(), center, style = Stroke(1.dp.toPx()))
                    drawCircle(Color(0xFF080A0D), 8.dp.toPx(), center)
                }
            }
            drawStageTouch(center, w, t, touch, pulse, gesture, colors)
        }
        Text(actionTitle, style = MaterialTheme.typography.labelSmall,
            color = colors.muted,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun ChoiceChips(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    columns: Int = 2,
    inactiveAlpha: Float = 1f,
) {
    Column(
        modifier = modifier.fillMaxWidth().selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.chunked(columns).forEachIndexed { rowIndex, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEachIndexed { columnIndex, option ->
                    val index = rowIndex * columns + columnIndex
                    val selected = index == selectedIndex
                    PremiumChoiceChip(
                        label = option,
                        selected = selected,
                        onClick = { onSelect(index) },
                        modifier = Modifier.weight(1f),
                        inactiveAlpha = inactiveAlpha,
                    )
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** A tactile, theme-native tile, shared by preview scenes and settings choices. */
@Suppress("MagicNumber")
@Composable
private fun PremiumChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    inactiveAlpha: Float = 1f,
) {
    val shape = RoundedCornerShape(16.dp)
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed = interaction.collectIsPressedAsState()
    val scale = animateFloatAsState(
        targetValue = if (pressed.value) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 480f),
        label = "choice-press",
    )
    val emphasis = animateFloatAsState(
        targetValue = if (selected) 1f else inactiveAlpha,
        animationSpec = tween(200),
        label = "choice-emphasis",
    )
    val rain = isRainTheme()
    val base = if (selected) scheme.primaryContainer else scheme.surfaceContainerHigh
    val material = when {
        LocalKapsulaGlass.current -> Modifier.opticalGlassSurface(base, 16.dp, active = selected)
        LocalDualToneTheme.current != null || LocalKapsulaNeon.current || LocalKapsulaCoral.current ->
            Modifier.neonGlassSurface(shape, active = selected)
        else -> Modifier.background(
            Brush.verticalGradient(listOf(lerp(base, scheme.onSurface, 0.09f), base)),
        ).border(1.dp, scheme.primary.copy(alpha = if (selected) 0.8f else 0.22f), shape)
    }
    Box(
        modifier = modifier
            .graphicsLayer {
                val s = scale.value
                scaleX = if (rain) 1f + (1f - s) * 0.4f else s
                scaleY = s
                alpha = emphasis.value
            }
            .clip(shape)
            .then(material)
            .selectable(
                selected = selected,
                interactionSource = interaction,
                indication = if (rain) null else LocalIndication.current,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .heightIn(min = 48.dp)
            .padding(horizontal = 6.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) scheme.onSurface else scheme.onSurfaceVariant,
        )
    }
}

private val IconVariants =
    listOf(
        Icons.Filled.Bolt,
        Icons.Filled.Wifi,
        Icons.Filled.Bluetooth,
        Icons.Filled.VolumeUp,
        Icons.Filled.FlashlightOn,
        Icons.Filled.MusicNote,
    )

private const val DEFAULT_CUSTOM_ACCENT = 0xFFD8BDF8
private const val MAX_JOURNAL_LINES = 6
