package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val HekayatColorScheme = darkColorScheme(
    primary = BrassGold,
    onPrimary = NileNavy,
    primaryContainer = BrassGoldDark,
    onPrimaryContainer = SandstoneCream,
    secondary = EmeraldMosque,
    onSecondary = SandstoneCream,
    tertiary = TerracottaAccent,
    onTertiary = SandstoneCream,
    background = NileNavy,
    onBackground = HudTextPrimary,
    surface = TwilightSlate,
    onSurface = HudTextPrimary,
    surfaceVariant = CairoObsidian,
    onSurfaceVariant = HudTextSecondary,
    error = CrimsonAlert,
    onError = SandstoneCream,
    outline = HudGlassBorder
)

val HekayatShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp)
)

@Composable
fun MyApplicationTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = HekayatColorScheme,
        typography = Typography,
        shapes = HekayatShapes,
        content = content
    )
}
