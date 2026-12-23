package com.example.ui.theme

import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.unit.dp

private val LightWarsLightScheme = lightColorScheme(
    primary = LightIndustrialPalette.broadcastRed,
    onPrimary = BroadcastWhite,
    primaryContainer = LightIndustrialPalette.studioInk,
    onPrimaryContainer = BroadcastWhite,
    secondary = LightIndustrialPalette.alphaBlue,
    onSecondary = BroadcastWhite,
    tertiary = LightIndustrialPalette.tungstenGold,
    onTertiary = LightIndustrialPalette.studioInk,
    background = LightIndustrialPalette.studioBg,
    onBackground = LightIndustrialPalette.studioInk,
    surface = LightIndustrialPalette.studioSurface,
    onSurface = LightIndustrialPalette.studioInk,
    surfaceVariant = LightIndustrialPalette.studioPanel,
    onSurfaceVariant = LightIndustrialPalette.studioMuted,
    error = LightIndustrialPalette.broadcastRed,
    onError = BroadcastWhite,
    outline = LightIndustrialPalette.studioInk,
    outlineVariant = LightIndustrialPalette.studioBorder
)

private val LightWarsDarkScheme = darkColorScheme(
    primary = DarkBroadcastPalette.broadcastRed,
    onPrimary = BroadcastWhite,
    primaryContainer = DarkBroadcastPalette.studioPanel,
    onPrimaryContainer = DarkBroadcastPalette.studioInk,
    secondary = DarkBroadcastPalette.alphaBlue,
    onSecondary = HudInk,
    tertiary = DarkBroadcastPalette.tungstenGold,
    onTertiary = HudInk,
    background = DarkBroadcastPalette.studioBg,
    onBackground = DarkBroadcastPalette.studioInk,
    surface = DarkBroadcastPalette.studioSurface,
    onSurface = DarkBroadcastPalette.studioInk,
    surfaceVariant = DarkBroadcastPalette.studioPanel,
    onSurfaceVariant = DarkBroadcastPalette.studioMuted,
    error = DarkBroadcastPalette.broadcastRed,
    onError = BroadcastWhite,
    outline = DarkBroadcastPalette.studioBorder,
    outlineVariant = DarkBroadcastPalette.studioPanel
)

private val LightWarsShapes = Shapes(
    extraSmall = CutCornerShape(2.dp),
    small = CutCornerShape(4.dp),
    medium = CutCornerShape(8.dp),
    large = CutCornerShape(12.dp),
    extraLarge = CutCornerShape(16.dp)
)

val isLightWarsDarkTheme: Boolean
    @Composable
    @ReadOnlyComposable
    get() = LocalLightWarsPalette.current.isDark

@Composable
fun LightWarsTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val palette = if (darkTheme) DarkBroadcastPalette else LightIndustrialPalette
    val colorScheme = if (darkTheme) LightWarsDarkScheme else LightWarsLightScheme
    CompositionLocalProvider(LocalLightWarsPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = LightWarsShapes,
            content = content
        )
    }
}
