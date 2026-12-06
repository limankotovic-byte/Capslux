package dev.kapsula.island.core.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.kapsula.island.core.model.StudioMaterial
import dev.kapsula.island.core.ui.R
import dev.kapsula.island.core.ui.theme.LocalKapsulaDimens
import dev.kapsula.island.core.ui.theme.LocalKapsulaNeon
import dev.kapsula.island.core.ui.theme.LocalDualToneTheme
import dev.kapsula.island.core.ui.theme.LocalKapsulaCoral
import dev.kapsula.island.core.ui.theme.CoralColors
import dev.kapsula.island.core.ui.theme.LocalKapsulaGlass
import dev.kapsula.island.core.ui.theme.QuantumColors
import dev.kapsula.island.core.ui.theme.isQuantumTheme

@Composable
fun ScreenTitle(
    title: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.displaySmall,
) {
    val theme = LocalDualToneTheme.current
    val ink = MaterialTheme.colorScheme.onSurface
    val headingModifier = Modifier.semantics { heading() }
    if (theme?.studio == StudioMaterial.SUMI) {
        val outlineWidth = with(LocalDensity.current) { 3.dp.toPx() }
        Box(modifier) {
            Text(
                text = title,
                style = style.copy(drawStyle = Stroke(width = outlineWidth, join = StrokeJoin.Round)),
                color = Color(theme.background),
                modifier = Modifier.clearAndSetSemantics {},
            )
            Text(text = title, style = style, color = ink, modifier = headingModifier)
        }
    } else {
        Text(text = title, style = style, color = ink, modifier = modifier.then(headingModifier))
    }
}

@Composable
fun ScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val dimens = LocalKapsulaDimens.current
    if (LocalDualToneTheme.current?.studio == dev.kapsula.island.core.model.StudioMaterial.SAKURA && trailing != null) {
        Column(modifier.fillMaxWidth().padding(horizontal = dimens.pageMargin, vertical = 16.dp)) {
            Text(title, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() })
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Box(Modifier.align(Alignment.End)) { trailing() }
        }
        return
    }
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = dimens.pageMargin, vertical = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            ScreenTitle(title = title)
            if (subtitle != null) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        trailing?.invoke()
    }
}

@Composable
fun SectionLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    val dimens = LocalKapsulaDimens.current
    Text(
        // Смысловой текст остаётся как в макете: uppercase — только оформление.
        text = text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = if (LocalKapsulaNeon.current) QuantumColors.Muted else MaterialTheme.colorScheme.primary,
        modifier =
            modifier
                .semantics { heading() }
                .padding(start = dimens.pageMargin, top = 24.dp, bottom = 8.dp),
    )
}

@Composable
fun SectionHint(
    text: String,
    modifier: Modifier = Modifier,
) {
    val dimens = LocalKapsulaDimens.current
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(horizontal = dimens.pageMargin, vertical = 4.dp),
    )
}

@Composable
fun KapsulaCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable () -> Unit,
) {
    val dimens = LocalKapsulaDimens.current
    val isNeon = LocalKapsulaNeon.current
    val clickModifier =
        if (onClick != null) {
            Modifier.quantumClickable(role = Role.Button, onClick = onClick)
        } else {
            Modifier
        }
    val themedChrome = LocalKapsulaGlass.current || isNeon ||
        LocalKapsulaCoral.current || LocalDualToneTheme.current != null
    if (themedChrome) {
        val surface = if (LocalKapsulaGlass.current) {
            Modifier.opticalGlassSurface(MaterialTheme.colorScheme.surfaceContainer, dimens.cardRadius)
        } else Modifier.neonGlassSurface(RoundedCornerShape(dimens.cardRadius))
        Box(
            modifier = modifier.fillMaxWidth()
                .then(surface)
                .then(clickModifier)
                .padding(contentPadding),
        ) {
            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) { content() }
        }
    } else {
        Surface(
            modifier = modifier.fillMaxWidth().then(clickModifier),
            shape = RoundedCornerShape(dimens.cardRadius),
            color = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Box(modifier = Modifier.padding(contentPadding)) { content() }
        }
    }
}

@Composable
fun NavRow(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    trailingText: String? = null,
    purrIndex: Int = 0,
    onClick: () -> Unit,
) {
    val dimens = LocalKapsulaDimens.current
    val openLabel = stringResource(R.string.core_action_open)
    val gemTheme = LocalDualToneTheme.current?.takeIf { it.studio?.gemstone == true }
    val artTheme = LocalDualToneTheme.current?.takeIf {
        it.studio == dev.kapsula.island.core.model.StudioMaterial.AQUARELLE
    }
    val printTheme = LocalDualToneTheme.current?.takeIf { it.studio?.artPrint == true }
    val paperRow = printTheme?.studio == dev.kapsula.island.core.model.StudioMaterial.PAPER_CUT
    val lightRow = paperRow && (title.hashCode() and 1) == 0
    val rowInk = if (lightRow) Color(0xFF14353A) else MaterialTheme.colorScheme.onSurface
    val rowMuted = if (lightRow) Color(0xFF31585B) else MaterialTheme.colorScheme.onSurfaceVariant
    val purr = isPurrTheme()
    val showPurrCat = purr
    val perch = if (showPurrCat) Modifier.purrPerch(title.hashCode(), purrIndex, tileInset = true) else Modifier
    val individualTile = gemTheme != null || artTheme != null || printTheme != null || purr
    val rowSurface = when {
        purr -> Modifier.padding(vertical = 4.dp).purrSurface(RoundedCornerShape(20.dp), false,
            seed = title.hashCode())
        printTheme != null -> Modifier.padding(vertical = 4.dp)
            .artPrintSurface(printTheme, RoundedCornerShape(18.dp), false, paperLight = lightRow)
        artTheme != null ->
            Modifier
                .padding(vertical = 4.dp)
                .aquarelleSurface(artTheme, RoundedCornerShape(18.dp), false, variant = title.hashCode())
        gemTheme != null ->
            Modifier
                .padding(vertical = 4.dp)
                .gemstoneSurface(gemTheme, RoundedCornerShape(18.dp), false)
        else -> Modifier
    }
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .then(perch)
                .then(rowSurface)
                .quantumClickable(role = Role.Button, onClickLabel = openLabel, onClick = onClick)
                .padding(start = if (individualTile) 10.dp else 0.dp,
                    end = if (showPurrCat) 24.dp else if (individualTile) 10.dp else 0.dp,
                    top = if (individualTile) 12.dp else 14.dp,
                    bottom = if (individualTile) 12.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            IconTile(icon = icon, accent = false, paperLight = if (paperRow) !lightRow else null)
            Spacer(Modifier.width(14.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = rowInk,
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = rowMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (trailingText != null) {
            Text(
                text = trailingText,
                style = MaterialTheme.typography.bodySmall,
                color = rowMuted,
            )
        }
        Spacer(Modifier.width(8.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = rowMuted,
        )
        Spacer(Modifier.size(2.dp))
        Box(modifier = Modifier.width(2.dp))
    }
}

/** Плитка значка строки (08 §4: 24 dp иконка в тач-таргете 40 dp). */
@Composable
fun IconTile(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    accent: Boolean = true,
    paperLight: Boolean? = null,
) {
    val dimens = LocalKapsulaDimens.current
    val paperCut = LocalDualToneTheme.current?.studio == dev.kapsula.island.core.model.StudioMaterial.PAPER_CUT
    val lightTile = paperLight ?: ((icon.name.hashCode() and 1) == 0)
    val tile: @Composable () -> Unit = {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(dimens.iconTile)) {
            val aquarelle = LocalDualToneTheme.current?.studio == dev.kapsula.island.core.model.StudioMaterial.AQUARELLE
            val purr = isPurrTheme()
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (purr) {
                    Color(0xFFFFE5CE)
                } else if (paperCut) {
                    if (lightTile) Color(0xFF16464B) else Color(0xFFF4D397)
                } else if (LocalDualToneTheme.current?.studio?.artPrint == true) {
                    MaterialTheme.colorScheme.onSurface
                } else if (aquarelle) {
                    Color(0xFFFFF9F5)
                } else if (LocalDualToneTheme.current?.studio?.gemstone == true) {
                    Color(0xFFF5FFFC).copy(alpha = if (accent) 1f else .85f)
                } else if (isMoltenTheme()) {
                    if (accent) Color(0xFFFFF3DF) else Color(0xFFD5D7DF)
                } else if (LocalDualToneTheme.current != null) {
                    if (accent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
                } else if (LocalKapsulaCoral.current) {
                    if (accent) CoralColors.Coral else CoralColors.Pearl
                } else if (LocalKapsulaNeon.current) {
                    QuantumColors.IconInk.copy(alpha = if (accent) 1f else 0.85f)
                } else if (accent) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(22.dp),
            )
        }
    }
    if (isPurrTheme()) {
        Box(modifier.purrSurface(RoundedCornerShape(13.dp),true,seed=icon.name.hashCode()),
            contentAlignment=Alignment.Center) { tile() }
    } else if (LocalDualToneTheme.current?.studio?.artPrint == true) {
        val theme = checkNotNull(LocalDualToneTheme.current)
        Box(modifier.artPrintSurface(theme, RoundedCornerShape(13.dp), accent, paperLight = paperCut && lightTile),
            contentAlignment = Alignment.Center) { tile() }
    } else if (LocalDualToneTheme.current?.studio == dev.kapsula.island.core.model.StudioMaterial.AQUARELLE) {
        val theme = checkNotNull(LocalDualToneTheme.current)
        Box(modifier.aquarelleSurface(theme, RoundedCornerShape(13.dp), true, variant = icon.name.hashCode()),
            contentAlignment = Alignment.Center) { tile() }
    } else if (LocalDualToneTheme.current?.studio?.gemstone == true) {
        val theme = checkNotNull(LocalDualToneTheme.current)
        Box(modifier.gemstoneSurface(theme, RoundedCornerShape(13.dp), true),
            contentAlignment = Alignment.Center) { tile() }
    } else if (isMoltenTheme()) {
        Box(
            modifier = modifier.moltenIconSurface(RoundedCornerShape(13.dp), accent),
            contentAlignment = Alignment.Center,
        ) { tile() }
    } else if (LocalKapsulaGlass.current) {
        val tint = if (LocalKapsulaNeon.current) QuantumColors.IconMiddle
            else MaterialTheme.colorScheme.surfaceContainerHighest
        Box(
            modifier = modifier.opticalGlassSurface(tint, 13.dp, active = accent),
            contentAlignment = Alignment.Center,
        ){
            tile()
        }
    } else if (isQuantumTheme()) {
        Box(
            modifier = modifier.quantumIconSurface(RoundedCornerShape(13.dp), emphasized = accent),
            contentAlignment = Alignment.Center,
        ){
            tile()
        }
    } else {
        Surface(
            modifier = modifier,
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) { tile() }
    }
}

@Composable
fun BannerRow(
    text: String,
    actionLabel: String,
    modifier: Modifier = Modifier,
    onAction: () -> Unit,
) {
    KapsulaCard(modifier = modifier, contentPadding = PaddingValues(start = 16.dp, end = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f).padding(vertical = 12.dp),
            )
            TextButton(onClick = onAction) {
                Text(text = actionLabel, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/**
 * Каркас подэкрана (02 §1: верхняя панель «Назад» слева).
 * Содержимое прокручивается, поэтому экран не «прыгает» на длинных списках.
 */
@Suppress("UnusedParameter") // Legacy call sites may still pass a reset callback; no toolbar action.
@Composable
fun SubScreenScaffold(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onReset: (() -> Unit)? = null,
    insetContent: Boolean = false,
    content: @Composable () -> Unit,
) {
    val dimens = LocalKapsulaDimens.current
    BackHandler(onBack = onBack)
    Column(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(horizontal = dimens.pageMargin)) {
            ScreenTitle(title = title, style = MaterialTheme.typography.headlineSmall)
            if (subtitle != null) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        if (insetContent) {
            Column(Modifier.fillMaxWidth().padding(horizontal = dimens.pageMargin)) {
                CompositionLocalProvider(LocalKapsulaDimens provides dimens.copy(pageMargin = 0.dp)) {
                    content()
                }
            }
        } else {
            content()
        }
    }
}
