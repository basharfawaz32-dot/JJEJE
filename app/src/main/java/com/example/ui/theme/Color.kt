package com.example.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// =========================================================================
// الهوية البصرية الديناميكية: Light Wars AR × The Finals
// تدعم الوضع المشرق الصناعي والوضع الداكن القتالي بسلاسة لحظية عبر كل الشاشات.
// =========================================================================

@Immutable
data class LightWarsPalette(
    val isDark: Boolean,
    val studioBg: Color,
    val studioSurface: Color,
    val studioPanel: Color,
    val studioWeaponPad: Color,
    val studioBorder: Color,
    val studioInk: Color,
    val studioSlate: Color,
    val studioMuted: Color,
    val broadcastRed: Color,
    val alphaBlue: Color,
    val tungstenGold: Color,
    val tacticalGreen: Color,
    val epicViolet: Color,
    val tacticalTeal: Color
)

/**
 * الوضع المشرق الصناعي (The Finals — خرسانة فاتحة وأبيض سيراميكي وحبر فحمي).
 */
val LightIndustrialPalette = LightWarsPalette(
    isDark = false,
    studioBg = Color(0xFFEFECE6),
    studioSurface = Color(0xFFFAF8F4),
    studioPanel = Color(0xFFE3DFD6),
    studioWeaponPad = Color(0xFFE8E4DC),
    studioBorder = Color(0xFFC8C2B6),
    studioInk = Color(0xFF14171D),
    studioSlate = Color(0xFF242934),
    studioMuted = Color(0xFF5A606D),
    broadcastRed = Color(0xFFD31F3C),
    alphaBlue = Color(0xFF0088FF),
    tungstenGold = Color(0xFFD99300),
    tacticalGreen = Color(0xFF16A35B),
    epicViolet = Color(0xFF6D28D9),
    tacticalTeal = Color(0xFF0E9AA7)
)

/**
 * الوضع الداكن القتالي (Obsidian Broadcast — أردواز فولاذي مطفي وأحمر إشارات حيوي وتباين عالٍ).
 */
val DarkBroadcastPalette = LightWarsPalette(
    isDark = true,
    studioBg = Color(0xFF0D1117),
    studioSurface = Color(0xFF151B24),
    studioPanel = Color(0xFF1E2633),
    studioWeaponPad = Color(0xFFD7D2C8),
    studioBorder = Color(0xFF333E52),
    studioInk = Color(0xFFECE8E1),
    studioSlate = Color(0xFF242E3E),
    studioMuted = Color(0xFF9BA5B6),
    broadcastRed = Color(0xFFFF3B52),
    alphaBlue = Color(0xFF29A0FF),
    tungstenGold = Color(0xFFF5B700),
    tacticalGreen = Color(0xFF22C574),
    epicViolet = Color(0xFFA78BFA),
    tacticalTeal = Color(0xFF1FD6C1)
)

val LocalLightWarsPalette = staticCompositionLocalOf { LightIndustrialPalette }

// ألوان ديناميكية تستجيب فورياً لتبديل الوضع الداكن / المشرق داخل كل شاشات Compose
val StudioBg: Color @Composable @ReadOnlyComposable get() = LocalLightWarsPalette.current.studioBg
val StudioSurface: Color @Composable @ReadOnlyComposable get() = LocalLightWarsPalette.current.studioSurface
val StudioPanel: Color @Composable @ReadOnlyComposable get() = LocalLightWarsPalette.current.studioPanel
val StudioWeaponPad: Color @Composable @ReadOnlyComposable get() = LocalLightWarsPalette.current.studioWeaponPad
val StudioBorder: Color @Composable @ReadOnlyComposable get() = LocalLightWarsPalette.current.studioBorder
val StudioInk: Color @Composable @ReadOnlyComposable get() = LocalLightWarsPalette.current.studioInk
val StudioSlate: Color @Composable @ReadOnlyComposable get() = LocalLightWarsPalette.current.studioSlate
val StudioMuted: Color @Composable @ReadOnlyComposable get() = LocalLightWarsPalette.current.studioMuted

val BroadcastRed: Color @Composable @ReadOnlyComposable get() = LocalLightWarsPalette.current.broadcastRed
val SignalRed: Color @Composable @ReadOnlyComposable get() = LocalLightWarsPalette.current.broadcastRed
val AlphaBlue: Color @Composable @ReadOnlyComposable get() = LocalLightWarsPalette.current.alphaBlue
val TungstenGold: Color @Composable @ReadOnlyComposable get() = LocalLightWarsPalette.current.tungstenGold
val TacticalGreen: Color @Composable @ReadOnlyComposable get() = LocalLightWarsPalette.current.tacticalGreen
val EpicViolet: Color @Composable @ReadOnlyComposable get() = LocalLightWarsPalette.current.epicViolet
val TacticalTeal: Color @Composable @ReadOnlyComposable get() = LocalLightWarsPalette.current.tacticalTeal

// ثوابت لا تتغير لضمان وضوح HUD القتالي فوق الكاميرا الحية في كل الأوضاع
val TungstenGoldBright = Color(0xFFF5B700)
val HudInk = Color(0xFF101318)
val HudGlass = Color(0xFF171C24)
val HudWhite = Color(0xFFF5F3EE)
val BroadcastWhite = Color(0xFFF5F3EE)
val LaserPurple = Color(0xFF7B3FE4)
val LaserRed = Color(0xFFD31F3C)

// أسماء توافقية ديناميكية لجميع الشاشات
val VoidBg: Color @Composable @ReadOnlyComposable get() = LocalLightWarsPalette.current.studioBg
val SurfaceCard: Color @Composable @ReadOnlyComposable get() = LocalLightWarsPalette.current.studioSurface
val SurfaceElevated: Color @Composable @ReadOnlyComposable get() = LocalLightWarsPalette.current.studioPanel
val SurfaceBorder: Color @Composable @ReadOnlyComposable get() = LocalLightWarsPalette.current.studioInk
val TextPrimary: Color @Composable @ReadOnlyComposable get() = LocalLightWarsPalette.current.studioInk
val TextSecondary: Color @Composable @ReadOnlyComposable get() = LocalLightWarsPalette.current.studioMuted

val NeonCyan: Color @Composable @ReadOnlyComposable get() = LocalLightWarsPalette.current.alphaBlue
val NeonMagenta: Color @Composable @ReadOnlyComposable get() = LocalLightWarsPalette.current.broadcastRed
val CyberAmber: Color @Composable @ReadOnlyComposable get() = LocalLightWarsPalette.current.tungstenGold
val CyberGreen: Color @Composable @ReadOnlyComposable get() = LocalLightWarsPalette.current.tacticalGreen
