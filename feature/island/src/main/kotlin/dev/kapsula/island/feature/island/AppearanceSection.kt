package dev.kapsula.island.feature.island

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.kapsula.island.core.model.DualToneTheme
import dev.kapsula.island.core.model.KapsulaSettings
import dev.kapsula.island.core.model.SettingsUpdater
import dev.kapsula.island.core.model.ThemePreset
import dev.kapsula.island.core.model.ThemeCollection
import dev.kapsula.island.core.model.SceneMotion
import dev.kapsula.island.core.ui.components.SakuraThemeHero
import dev.kapsula.island.core.ui.components.WinterThemeHero
import dev.kapsula.island.core.ui.components.RainThemeHero
import dev.kapsula.island.core.ui.components.MoltenThemeHero
import dev.kapsula.island.core.ui.components.AbyssThemeHero
import dev.kapsula.island.core.ui.components.ChoiceChips
import dev.kapsula.island.core.model.StudioMaterial
import dev.kapsula.island.core.ui.components.drawStudioMotif
import dev.kapsula.island.core.ui.components.drawGemstonePreview
import dev.kapsula.island.core.ui.components.GemstoneHero
import dev.kapsula.island.core.ui.components.AquarelleHero
import dev.kapsula.island.core.ui.components.ArtPrintHero
import dev.kapsula.island.core.ui.components.PurrHero
import dev.kapsula.island.core.ui.components.drawPurrPreview
import dev.kapsula.island.core.ui.components.drawAquarellePreview
import dev.kapsula.island.core.model.resolvedPreset
import dev.kapsula.island.core.model.withThemePreset
import dev.kapsula.island.core.model.resetCardEffects
import dev.kapsula.island.core.render.resolveThemeColors
import dev.kapsula.island.core.model.withGlassMaterial
import dev.kapsula.island.core.ui.components.KapsulaCard
import dev.kapsula.island.core.ui.components.SectionLabel
import dev.kapsula.island.core.ui.components.SliderRow
import dev.kapsula.island.core.ui.theme.LocalKapsulaDimens
import dev.kapsula.island.core.ui.theme.LocalThemeWave

/** Presets that ship a full-screen animated hero above the gallery preview. */
private val heroPresets = setOf(
    ThemePreset.SAKURA_REVERIE,
    ThemePreset.MIDNIGHT_SNOWFALL,
    ThemePreset.RAIN_VEIL,
    ThemePreset.MOLTEN_RIFT,
    ThemePreset.ABYSSAL_BLOOM,
    ThemePreset.MIDNIGHT_PURR,
)

@Composable
internal fun AppearanceSection(settings: KapsulaSettings, updater: SettingsUpdater) {
    val dimens = LocalKapsulaDimens.current
    val preset = settings.resolvedPreset()
    val revealTheme = LocalThemeWave.current
    SectionLabel(stringResource(R.string.settings_theme_section))
    KapsulaCard(modifier = Modifier.padding(horizontal = dimens.pageMargin)) {
        Column {
            Text(if (preset == ThemePreset.DYNAMIC) stringResource(R.string.appearance_dynamic_name)
                else tiles.firstOrNull { it.preset == preset }?.name.orEmpty(),
                style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(when (preset) {
                    ThemePreset.CLASSIC -> R.string.appearance_classic_hint
                    ThemePreset.LAVANDA -> R.string.appearance_lavanda_hint
                    ThemePreset.DYNAMIC -> R.string.appearance_dynamic_hint
                    ThemePreset.QUANTUM_NIGHT -> R.string.appearance_quantum_hint
                    ThemePreset.LIQUID_GLASS -> R.string.appearance_glass_hint
                    ThemePreset.CORAL_TIDE -> R.string.appearance_coral_hint
                    ThemePreset.ECLIPSE_BLOOM -> R.string.appearance_eclipse_hint
                    ThemePreset.VELVET_COSMOS -> R.string.appearance_velvet_hint
                    ThemePreset.SOLAR_DRIFT -> R.string.appearance_solar_hint
                    ThemePreset.NEBULA_GENESIS -> R.string.appearance_nebula_hint
                    ThemePreset.OBSIDIAN_FLAME -> R.string.appearance_obsidian_hint
                    ThemePreset.CRIMSON_NOVA -> R.string.appearance_crimson_hint
                    ThemePreset.BORDEAUX_PORCELAIN -> R.string.studio_bordeaux_porcelain_hint
                    ThemePreset.POLAR_REEF -> R.string.studio_polar_reef_hint
                    ThemePreset.PRISM_OVERDRIVE -> R.string.studio_prism_overdrive_hint
                    ThemePreset.MATCHA_ATELIER -> R.string.studio_matcha_atelier_hint
                    ThemePreset.SCARLET_ALLOY -> R.string.studio_scarlet_alloy_hint
                    ThemePreset.OPAL_AURA -> R.string.studio_opal_aura_hint
                    ThemePreset.AMBER_TERMINAL -> R.string.studio_amber_terminal_hint
                    ThemePreset.PAPER_CIRCUIT -> R.string.studio_paper_circuit_hint
                    ThemePreset.KINTSUGI -> R.string.studio_kintsugi_hint
                    ThemePreset.MOCHI_CLAY -> R.string.studio_mochi_clay_hint
                    ThemePreset.POP_FICTION -> R.string.studio_pop_fiction_hint
                    ThemePreset.THERMAL_FLUX -> R.string.studio_thermal_flux_hint
                    ThemePreset.COPPER_RELIC -> R.string.studio_copper_relic_hint
                    ThemePreset.HOLOGRAPHIC_CHROME -> R.string.studio_holographic_chrome_hint
                    ThemePreset.CATHEDRAL_GLASS -> R.string.studio_cathedral_glass_hint
                    ThemePreset.BIOLUMINESCENCE -> R.string.studio_bioluminescence_hint
                    ThemePreset.LAVA_LOUNGE -> R.string.studio_lava_lounge_hint
                    ThemePreset.MIDNIGHT_BLOOM -> R.string.studio_midnight_bloom_hint
                    ThemePreset.SAKURA_REVERIE -> R.string.studio_sakura_reverie_hint
                    ThemePreset.MIDNIGHT_SNOWFALL -> R.string.studio_midnight_snowfall_hint
                    ThemePreset.RAIN_VEIL -> R.string.studio_rain_veil_hint
                    ThemePreset.MOLTEN_RIFT -> R.string.studio_molten_rift_hint
                    ThemePreset.ABYSSAL_BLOOM -> R.string.studio_abyssal_bloom_hint
                    ThemePreset.FRACTAL_ELEGANCE -> R.string.studio_fractal_elegance_hint
                    ThemePreset.EMERALD_REGALIA -> R.string.studio_emerald_regalia_hint
                    ThemePreset.AMETHYST_DIAMOND -> R.string.studio_amethyst_diamond_hint
                    ThemePreset.AQUARELLE_ATELIER -> R.string.studio_aquarelle_atelier_hint
                    ThemePreset.MIDNIGHT_PURR -> R.string.studio_midnight_purr_hint
                    ThemePreset.SUMI_NOIR -> R.string.studio_sumi_noir_hint
                    ThemePreset.BAUHAUS_1923 -> R.string.studio_bauhaus_1923_hint
                    ThemePreset.PAPER_DIMENSION -> R.string.studio_paper_dimension_hint
                }),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            val gemTheme = DualToneTheme.forPreset(preset)?.takeIf { it.studio?.gemstone == true }
            val printTheme = DualToneTheme.forPreset(preset)?.takeIf { it.studio?.artPrint == true }
            if (printTheme != null) {
                ArtPrintHero(printTheme)
                Spacer(Modifier.height(12.dp))
            } else if (preset == ThemePreset.AQUARELLE_ATELIER) {
                AquarelleHero()
                Spacer(Modifier.height(12.dp))
            } else if (gemTheme != null) {
                GemstoneHero(gemTheme)
                Spacer(Modifier.height(12.dp))
            } else if (preset in heroPresets) {
                when(preset) {
                    ThemePreset.RAIN_VEIL -> RainThemeHero()
                    ThemePreset.MOLTEN_RIFT -> MoltenThemeHero()
                    ThemePreset.ABYSSAL_BLOOM -> AbyssThemeHero()
                    ThemePreset.MIDNIGHT_PURR -> PurrHero()
                    ThemePreset.MIDNIGHT_SNOWFALL -> WinterThemeHero()
                    else -> SakuraThemeHero()
                }
                Spacer(Modifier.height(10.dp))
                SakuraMotionControls(settings, updater)
                Spacer(Modifier.height(12.dp))
            }
            AppearancePreview(settings)
            Spacer(Modifier.height(16.dp))
            ThemeGallery(preset) { selected, origin ->
                revealTheme(selected, origin) { updater.update { it.withThemePreset(selected) } }
            }
        }
    }
    SectionLabel(stringResource(R.string.appearance_material))
    KapsulaCard(modifier = Modifier.padding(horizontal = dimens.pageMargin)) {
        Column {
            SystemGlassSettings(settings.theme.resolvedMaterial()) { transform ->
                updater.update { current -> current.withGlassMaterial(transform(current.theme.resolvedMaterial())) }
            }
            CardEffectSliders(settings, updater)
            TextButton(onClick = { updater.update { it.resetCardEffects() } }) {
                Text(stringResource(R.string.appearance_reset_effects))
            }
        }
    }
}

@Composable
private fun CardEffectSliders(settings: KapsulaSettings, updater: SettingsUpdater) {
    Spacer(Modifier.height(8.dp))
    SliderRow(
        label = stringResource(R.string.appearance_opacity),
        value = settings.style.theme.opacityPercent.toFloat(),
        valueText = "${settings.style.theme.opacityPercent}%",
        valueRange = 30f..100f,
        onValueChange = { value ->
            updater.update {
                it.copy(style = it.style.copy(theme = it.style.theme.copy(opacityPercent = value.toInt())))
            }
        },
    )
    SliderRow(
        label = stringResource(R.string.appearance_highlights),
        value = settings.style.theme.glowPercent.toFloat(),
        valueText = "${settings.style.theme.glowPercent}%",
        onValueChange = { value ->
            updater.update {
                it.copy(style = it.style.copy(theme = it.style.theme.copy(glowPercent = value.toInt())))
            }
        },
    )
}

private val DEFAULT_TILE_SURFACE = Color(0xFF11151C)

private data class ThemeTile(
    val preset: ThemePreset,
    val name: String,
    val base: Color,
    val end: Color,
    val accent: Color,
    val edge: Color,
    val spectrum: List<Color> = listOf(accent, edge),
    val studio: StudioMaterial? = null,
    val ink: Color = Color.White,
    val surface: Color = DEFAULT_TILE_SURFACE,
)

@Suppress("MagicNumber")
private val tiles = listOf(
    ThemeTile(
        ThemePreset.QUANTUM_NIGHT,
        "Quantum Night",
        Color(0xFF11182D),
        Color(0xFF312047),
        Color(0xFF42E8FF),
        Color(0xFFA763FF),
    ),
    ThemeTile(
        ThemePreset.LIQUID_GLASS,
        "Titanium Mist",
        Color(0xFF20252B),
        Color(0xFF414B50),
        Color(0xFFB7D9D4),
        Color(0xFF8D9CA6),
    ),
    ThemeTile(
        ThemePreset.CORAL_TIDE,
        "Coral Tide",
        Color(0xFF102D2D),
        Color(0xFF503035),
        Color(0xFF65DCC7),
        Color(0xFFFF857D),
    ),
) + DualToneTheme.selectable.map { theme ->
    ThemeTile(
        ThemePreset.entries.first { it.islandAppearance == theme.appearance },
        theme.displayName, Color(theme.background), Color(theme.coolSurface),
        Color(theme.primary), Color(theme.secondary), theme.rimColors.map { Color(it) },
        theme.studio, Color(theme.ink), Color(theme.surface),
    )
}

/** Each category is a visual cover; browsing does not change the current theme. */
@Suppress("MagicNumber")
@Composable
private fun ThemeGallery(selected: ThemePreset, onSelect: (ThemePreset, Offset) -> Unit) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val dynamic = remember(context, configuration) { resolveThemeColors(context, ThemePreset.DYNAMIC) }
    val dynamicName = stringResource(R.string.appearance_dynamic_name)
    val visibleTiles = remember(dynamic, dynamicName) {
        tiles.associate { tile ->
            tile.preset to if (tile.preset != ThemePreset.DYNAMIC || dynamic == null) tile else tile.copy(
                name = dynamicName,
                base = Color(dynamic.background),
                end = Color(dynamic.coolSurface),
                accent = Color(dynamic.primary),
                edge = Color(dynamic.secondary),
                spectrum = dynamic.rimColors.map { Color(it) },
                ink = Color(dynamic.ink),
                surface = Color(dynamic.surface),
            )
        }
    }
    var collectionName by rememberSaveable { mutableStateOf(ThemeCollection.forPreset(selected).name) }
    val collection = ThemeCollection.entries.firstOrNull { it.name == collectionName }
        ?: ThemeCollection.forPreset(selected)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.studio_collections_title), style = MaterialTheme.typography.titleMedium)
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ThemeCollection.entries.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEach { item ->
                        CollectionCover(
                            collection = item,
                            cover = visibleTiles.getValue(item.cover),
                            selected = item == collection,
                            containsCurrent = selected in item.presets,
                            onClick = { collectionName = item.name },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(collectionLabel(collection)), style = MaterialTheme.typography.titleSmall)
            Text(stringResource(R.string.studio_collection_count, collection.presets.size),
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Crossfade(targetState = collection, animationSpec = tween(220), label = "studio-collection") { current ->
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                current.presets.map { visibleTiles.getValue(it) }.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        pair.forEach { tile ->
                            GalleryThemeTile(tile, selected == tile.preset, onSelect, Modifier.weight(1f))
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Suppress("MagicNumber", "LongMethod")
@Composable
private fun CollectionCover(
    collection: ThemeCollection,
    cover: ThemeTile,
    selected: Boolean,
    containsCurrent: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focus by animateFloatAsState(if (selected) 1f else 0f, tween(200), label = "collection-focus")
    val shape = RoundedCornerShape(18.dp)
    // Stable cover palettes identify categories even when browsing a different app theme.
    val ink = cover.ink
    val rim = cover.spectrum.map { it.copy(alpha = .30f + .65f*focus) }
    Column(
        modifier = modifier.clip(shape)
            .background(Brush.linearGradient(listOf(cover.base, cover.end)))
            .border((.8f+1.2f*focus).dp, Brush.linearGradient(rim), shape)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(9.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(Modifier.fillMaxWidth().height(42.dp)) {
            Canvas(Modifier.matchParentSize()) {
                val w = size.width
                val h = size.height
                val center = Offset(w*.72f,h*.5f)
                val radius = h*.36f
                cover.studio?.let { drawStudioMotif(it, strength = .18f+.10f*focus) }
                when (collection) {
                    ThemeCollection.STANDARD -> {
                        drawRoundRect(cover.surface,Offset(w*.08f,h*.28f),Size(w*.64f,h*.44f),CornerRadius(h*.22f))
                        drawRoundRect(Brush.horizontalGradient(cover.spectrum),Offset(w*.08f,h*.28f),
                            Size(w*.64f,h*.44f),CornerRadius(h*.22f),style = Stroke(1.4.dp.toPx()))
                        drawCircle(Color(0xFF080A0D), h*.15f, Offset(w*.08f+h*.22f,h*.5f))
                        for (i in 0..4) {
                            val bar = h*(.11f+(i%3)*.06f)
                            drawRoundRect(cover.accent,Offset(w*.40f+i*w*.035f,h*.5f-bar/2),
                                Size(w*.018f,bar),CornerRadius(2.dp.toPx()))
                        }
                    }
                    ThemeCollection.PREMIUM -> {
                        for (i in 0..7) {
                            val a = i*6.283185f/8f
                            val dx = kotlin.math.cos(a)
                            val dy = kotlin.math.sin(a)
                            val petal = Path().apply {
                                moveTo(center.x,center.y)
                                quadraticTo(center.x+radius*(dx*.45f-dy*.40f),center.y+radius*(dy*.45f+dx*.40f),
                                    center.x+radius*dx,center.y+radius*dy)
                                quadraticTo(center.x+radius*(dx*.45f+dy*.40f),center.y+radius*(dy*.45f-dx*.40f),
                                    center.x,center.y)
                                close()
                            }
                            drawPath(
                                petal,
                                cover.spectrum[(i%2+1).coerceAtMost(cover.spectrum.lastIndex)].copy(alpha = .8f),
                            )
                        }
                        drawCircle(cover.base,radius*.37f,center)
                        drawCircle(cover.accent,radius*.45f,center,style = Stroke(1.2.dp.toPx()))
                        drawCircle(cover.surface,radius*.22f,center)
                    }
                    ThemeCollection.ART_HOUSE -> {
                        val colors = cover.studio?.swatches.orEmpty().map { Color(it) }
                        for (i in colors.indices) {
                            val x = w*(.42f+i*.15f)
                            drawRoundRect(colors[i],Offset(x,h*(.18f+(i%2)*.23f)),Size(w*.23f,h*.47f),
                                CornerRadius(h*.13f))
                        }
                        drawCircle(cover.ink.copy(alpha = .7f),h*.09f,Offset(w*.58f,h*.3f))
                    }
                    ThemeCollection.THEMATIC -> {
                        drawCircle(cover.edge.copy(alpha=.30f),radius,center)
                        drawCircle(cover.accent.copy(alpha=.8f),radius,center,style=Stroke(1.dp.toPx()))
                        rotate(-24f,center) {
                            drawOval(cover.accent,center-Offset(radius*1.55f,radius*.25f),
                                Size(radius*3.1f,radius*.5f),style=Stroke(1.4.dp.toPx()))
                        }
                        for (i in 0..4) {
                            drawCircle(cover.spectrum[i%cover.spectrum.size],2.dp.toPx(),
                                Offset(w*(.38f+i*.12f),h*(.2f+(i%3)*.2f)))
                        }
                    }
                }
                // The indicator is tied to category focus, not a theme or subscription state.
                drawRoundRect(ink.copy(alpha = .22f),Offset(0f,h-2.dp.toPx()),Size(w*.25f,2.dp.toPx()),
                    CornerRadius(2.dp.toPx()))
                drawRoundRect(cover.accent.copy(alpha = .35f+.65f*focus),Offset(0f,h-2.dp.toPx()),
                    Size(w*(.25f+.48f*focus),2.dp.toPx()),CornerRadius(2.dp.toPx()))
            }
            Text(collection.presets.size.toString(), color = ink.copy(alpha = .8f),
                style = MaterialTheme.typography.labelSmall, modifier = Modifier.align(Alignment.TopStart))
            if (containsCurrent) {
                Text("✓", color = ink, style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.align(Alignment.TopEnd))
            }
        }
        Text(stringResource(collectionLabel(collection)), color = ink,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(stringResource(collectionSubtitle(collection)), color = ink.copy(alpha = .78f),
            style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Suppress("MagicNumber")
@Composable
private fun GalleryThemeTile(
    tile: ThemeTile, active: Boolean, onSelect: (ThemePreset, Offset) -> Unit, modifier: Modifier,
) {
    val shape = RoundedCornerShape((tile.studio?.cardRadiusDp ?: 18).dp)
    var origin by remember(tile.preset) { mutableStateOf(Offset.Zero) }
    Column(
        modifier = modifier.clip(shape)
            .background(Brush.linearGradient(listOf(tile.base, tile.end)))
            .border(if (active) 2.dp else 1.dp, Brush.linearGradient(tile.spectrum), shape)
            .onGloballyPositioned { origin = it.boundsInRoot().center }
            .selectable(selected = active, role = Role.RadioButton, onClick = {
                if (!active) onSelect(tile.preset, origin)
            })
            .padding(10.dp),
    ) {
        if (tile.preset == ThemePreset.SAKURA_REVERIE) {
            SakuraThemeHero(Modifier.height(118.dp))
        } else if (tile.preset == ThemePreset.MIDNIGHT_SNOWFALL) {
            WinterThemeHero(Modifier.height(118.dp), gallery = true)
        } else if (tile.preset == ThemePreset.RAIN_VEIL) {
            RainThemeHero(Modifier.height(118.dp), gallery = true)
        } else if (tile.preset == ThemePreset.MOLTEN_RIFT) {
            MoltenThemeHero(Modifier.height(118.dp), gallery = true)
        } else if (tile.preset == ThemePreset.ABYSSAL_BLOOM) {
            AbyssThemeHero(Modifier.height(118.dp), gallery = true)
        } else if (tile.preset == ThemePreset.MIDNIGHT_PURR) {
            PurrHero(Modifier.height(118.dp), gallery = true)
        }
        Box(Modifier.fillMaxWidth().height(66.dp)) {
            Canvas(Modifier.matchParentSize()) {
                val h = size.height
                val w = size.width
                val shell = Size(w * 0.82f, h * 0.35f)
                val start = Offset(w * 0.06f, h * 0.20f)
                val rounding = CornerRadius(shell.height / 2 * (tile.studio?.pillRoundness ?: 1f))
                tile.studio?.let { drawStudioMotif(it, strength = .32f) }
                if (tile.studio == StudioMaterial.PURR) {
                    drawPurrPreview(start,shell,rounding.x)
                } else if (tile.studio?.artPrint == true) {
                    drawRoundRect(if (tile.studio == StudioMaterial.PAPER_CUT) Color(0xFF102B30)
                        else Color(0xFF211B17), start, shell, rounding)
                    drawRoundRect(Brush.horizontalGradient(tile.spectrum), start, shell, rounding,
                        style = Stroke(1.5.dp.toPx()))
                } else if (tile.studio == StudioMaterial.AQUARELLE) {
                    drawAquarellePreview(start, shell, rounding.x)
                } else if (tile.studio?.gemstone == true) {
                    drawGemstonePreview(requireNotNull(tile.studio), start, shell, rounding.x)
                } else {
                    drawRoundRect(tile.surface, start, shell, rounding)
                    drawRoundRect(Brush.horizontalGradient(tile.spectrum),start,shell,rounding,
                        style = Stroke(1.5.dp.toPx()))
                }
                val camera = Offset(start.x+shell.height/2,start.y+shell.height/2)
                if (tile.studio?.gemstone != true && tile.studio != StudioMaterial.AQUARELLE) {
                    drawCircle(Color(0xFF080A0D),shell.height*.35f,camera)
                    drawCircle(tile.accent,shell.height*.39f,camera,style = Stroke(1.dp.toPx()))
                }
                for (i in 0..4) {
                    val bar = h*(.07f+(i%3)*.045f)
                    drawRoundRect(tile.accent,Offset(w*.42f+i*w*.045f,h*.375f-bar/2),
                        Size(w*.022f,bar),CornerRadius(2.dp.toPx()))
                }
                drawRoundRect(tile.edge.copy(alpha = .38f),Offset(w*.13f,h*.72f),
                    Size(w*.63f,h*.11f),CornerRadius(h*.055f))
            }
            if (active) Text("✓", color = tile.ink, modifier = Modifier.align(Alignment.TopEnd))
        }
        // Two lines are reserved for every name so neighboring tiles stay aligned.
        Text(tile.name, color = tile.ink, style = MaterialTheme.typography.labelLarge,
            minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(5.dp))
        val swatches = tile.studio?.swatches?.map { Color(it) } ?: tile.spectrum
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            swatches.forEach { swatch ->
                Box(Modifier.weight(1f).height(5.dp).clip(RoundedCornerShape(2.dp)).background(swatch))
            }
        }
    }
}

private fun collectionLabel(collection: ThemeCollection): Int = when (collection) {
    ThemeCollection.STANDARD -> R.string.studio_collection_standard
    ThemeCollection.PREMIUM -> R.string.studio_collection_premium
    ThemeCollection.ART_HOUSE -> R.string.studio_collection_art_house
    ThemeCollection.THEMATIC -> R.string.studio_collection_thematic
}

private fun collectionSubtitle(collection: ThemeCollection): Int = when (collection) {
    ThemeCollection.STANDARD -> R.string.studio_collection_standard_subtitle
    ThemeCollection.PREMIUM -> R.string.studio_collection_premium_subtitle
    ThemeCollection.ART_HOUSE -> R.string.studio_collection_art_house_subtitle
    ThemeCollection.THEMATIC -> R.string.studio_collection_thematic_subtitle
}

@Composable
private fun SakuraMotionControls(settings: KapsulaSettings, updater: SettingsUpdater) {
    Text(stringResource(R.string.studio_scene_motion), style = MaterialTheme.typography.titleSmall)
    val modes = SceneMotion.entries
    ChoiceChips(
        options = modes.map { mode ->
            stringResource(when (mode) {
                SceneMotion.STATIC -> R.string.studio_scene_static
                SceneMotion.ECO -> R.string.studio_scene_eco
                SceneMotion.FULL -> R.string.studio_scene_full
            })
        },
        selectedIndex = modes.indexOf(settings.theme.sceneMotion),
        onSelect = { index ->
            updater.update { it.copy(theme = it.theme.copy(sceneMotion = modes[index])) }
        },
        columns = 3,
    )
}
