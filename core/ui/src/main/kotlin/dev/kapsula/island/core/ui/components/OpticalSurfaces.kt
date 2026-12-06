@file:Suppress("UNUSED_PARAMETER")

package dev.kapsula.island.core.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp

/** Old optical call sites are inert. Theme surfaces use regular Compose gradients. */
@Composable
fun OpticalGlassBackdrop(modifier: Modifier = Modifier) = Unit

@Composable
fun Modifier.opticalGlassSurface(tint: Color, radius: Dp = Dp.Unspecified, active: Boolean = false): Modifier = this
