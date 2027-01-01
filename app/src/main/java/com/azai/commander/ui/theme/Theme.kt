package com.azai.commander.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Dukey Luxury Obsidian x Nagi Wolf Palette
val ObsidianBg = Color(0xFF060608)
val CharcoalBg = Color(0xFF0C0D12)
val SurfaceDark = Color(0xFF0A0C14)
val SurfaceCard = Color(0xFF10131F)
val GlassBorder = Color(0x18FFFFFF)
val SapphireAura = Color(0xFF3B82F6)
val ElectricCyan = Color(0xFF00E5FF)
val VelvetCrimson = Color(0xFFB11226)
val SilverMist = Color(0xFFD4D6DC)
val NeonCrimson = Color(0xFFFF2A6D)
val CyberViolet = Color(0xFF8B5CF6)
val SolarGold = Color(0xFFFFB703)
val EmeraldOk = Color(0xFF10B981)
val TextPrimary = Color(0xFFF4F4F6)
val TextMuted = Color(0xFF94A3B8)

private val AzaiDarkScheme = darkColorScheme(
    primary = ElectricCyan,
    secondary = SapphireAura,
    tertiary = NeonCrimson,
    background = ObsidianBg,
    surface = SurfaceDark,
    surfaceVariant = SurfaceCard,
    onPrimary = Color(0xFF021018),
    onSecondary = Color.White,
    onBackground = TextPrimary,
    onSurface = TextPrimary,
    onSurfaceVariant = TextMuted
)

@Composable
fun AzaiTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AzaiDarkScheme,
        content = content
    )
}
