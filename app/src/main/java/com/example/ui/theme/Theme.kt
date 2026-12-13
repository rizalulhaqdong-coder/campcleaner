package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = OceanCyan,
    onPrimary = PureWhite,
    primaryContainer = AquaContainer,
    onPrimaryContainer = DeepMarine,
    secondary = OceanCyanDark,
    onSecondary = PureWhite,
    secondaryContainer = SoftSurfaceVariant,
    onSecondaryContainer = DeepMarine,
    tertiary = EmeraldSafe,
    onTertiary = PureWhite,
    tertiaryContainer = EmeraldContainer,
    onTertiaryContainer = DeepMarine,
    background = SoftIceCanvas,
    onBackground = DeepMarine,
    surface = PureWhite,
    onSurface = DeepMarine,
    surfaceVariant = SoftSurfaceVariant,
    onSurfaceVariant = MutedMarine,
    outline = SlateBorder,
    error = CoralDanger,
    onError = PureWhite,
    errorContainer = CoralContainer,
    onErrorContainer = CoralDanger
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkCyanPrimary,
    onPrimary = DarkCanvas,
    primaryContainer = DarkAquaContainer,
    onPrimaryContainer = DarkOnSurface,
    secondary = MistAqua,
    onSecondary = DarkCanvas,
    secondaryContainer = DarkSurfaceVariant,
    onSecondaryContainer = DarkOnSurface,
    tertiary = EmeraldSafe,
    onTertiary = PureWhite,
    tertiaryContainer = DarkSurfaceVariant,
    onTertiaryContainer = EmeraldContainer,
    background = DarkCanvas,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkMuted,
    outline = DarkSurfaceVariant,
    error = CoralDanger,
    onError = PureWhite,
    errorContainer = CoralContainer,
    onErrorContainer = CoralDanger
)

val CampCleanerShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp)
)

@Composable
fun CampCleanerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = CampCleanerTypography,
        shapes = CampCleanerShapes,
        content = content
    )
}
