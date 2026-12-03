package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape

private val DarkColorScheme = darkColorScheme(
    primary = BroadcastSkyCyan,
    onPrimary = BroadcastNavyDark,
    primaryContainer = BroadcastDeepBlue,
    onPrimaryContainer = Color(0xFFD6F3FF),
    secondary = BroadcastElectricCyan,
    onSecondary = BroadcastNavyDark,
    secondaryContainer = DarkSlateSurfaceElevated,
    onSecondaryContainer = Color(0xFFBAE6FD),
    tertiary = EditorialGold,
    onTertiary = BroadcastNavyDark,
    tertiaryContainer = Color(0xFF422006),
    onTertiaryContainer = EditorialGoldSoft,
    error = BroadcastLiveRed,
    onError = Color.White,
    errorContainer = Color(0xFF4C0519),
    onErrorContainer = BroadcastLiveRedSoft,
    background = DarkSlateBg,
    onBackground = DarkOnSurface,
    surface = DarkSlateSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSlateSurfaceElevated,
    onSurfaceVariant = DarkOnSurfaceMuted,
    outline = DarkOutline
)

private val LightColorScheme = lightColorScheme(
    primary = BroadcastNavy,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = BroadcastNavy,
    secondary = BroadcastElectricCyan,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F7FA),
    onSecondaryContainer = Color(0xFF004D61),
    tertiary = EditorialGold,
    onTertiary = Color.White,
    tertiaryContainer = EditorialGoldSoft,
    onTertiaryContainer = Color(0xFF78350F),
    error = BroadcastLiveRed,
    onError = Color.White,
    errorContainer = BroadcastLiveRedSoft,
    onErrorContainer = Color(0xFF881337),
    background = NewsprintLightBg,
    onBackground = NewsprintOnSurface,
    surface = NewsprintSurface,
    onSurface = NewsprintOnSurface,
    surfaceVariant = NewsprintSurfaceVariant,
    onSurfaceVariant = NewsprintOnSurfaceMuted,
    outline = NewsprintOutline
)

val NousShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun NousOneTvTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = NousTypography,
        shapes = NousShapes,
        content = content
    )
}
