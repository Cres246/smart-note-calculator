package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val CeramicStudioColorScheme = lightColorScheme(
    primary = FountainPenBlue,
    onPrimary = CeramicRimHighlight,
    primaryContainer = FountainPenBlueSoft,
    onPrimaryContainer = FountainPenBlue,
    secondary = TerracottaAccent,
    onSecondary = CeramicRimHighlight,
    secondaryContainer = TerracottaSoft,
    onSecondaryContainer = TerracottaAccent,
    tertiary = ForestInk,
    onTertiary = CeramicRimHighlight,
    tertiaryContainer = ForestInkSoft,
    onTertiaryContainer = ForestInk,
    background = CeramicBodyMid,
    onBackground = GraphiteInk,
    surface = CeramicBodyTop,
    onSurface = GraphiteInk,
    surfaceVariant = DisplayGlassTop,
    onSurfaceVariant = GraphiteMuted,
    outline = CeramicRimShadow,
    outlineVariant = DisplayBezelEdge
)

@Composable
fun NotluHesapTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = CeramicStudioColorScheme,
        typography = Typography,
        content = content
    )
}
