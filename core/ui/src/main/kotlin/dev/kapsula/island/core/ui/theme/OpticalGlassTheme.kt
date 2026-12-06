package dev.kapsula.island.core.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf

/** Compatibility flags for the former optical UI. Neither activates a shader. */
val LocalKapsulaGlass = staticCompositionLocalOf { false }
val LocalKapsulaPureGlass = staticCompositionLocalOf { false }
val LocalKapsulaTitanium = staticCompositionLocalOf { false }
