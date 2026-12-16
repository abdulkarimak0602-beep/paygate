package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val PayGateDarkColorScheme = darkColorScheme(
    primary = EmeraldPrimaryDark,
    onPrimary = OnEmeraldPrimaryDark,
    primaryContainer = EmeraldContainerDark,
    onPrimaryContainer = OnEmeraldContainerDark,
    secondary = SlateSecondaryDark,
    onSecondary = OnSlateSecondaryDark,
    secondaryContainer = SlateContainerDark,
    onSecondaryContainer = OnSlateContainerDark,
    tertiary = AmberTertiaryDark,
    onTertiary = OnAmberTertiaryDark,
    tertiaryContainer = AmberContainerDark,
    onTertiaryContainer = OnAmberContainerDark,
    error = RoseErrorDark,
    onError = OnRoseErrorDark,
    errorContainer = RoseErrorContainerDark,
    onErrorContainer = OnRoseErrorContainerDark,
    background = CanvasBackgroundDark,
    onBackground = OnSurfaceDark,
    surface = CardSurfaceDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    surfaceContainerLowest = CanvasBackgroundDark,
    surfaceContainerLow = CardSurfaceDark,
    surfaceContainer = SurfaceVariantDark,
    surfaceContainerHigh = ColorTokens.DarkCardElevated,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark
)

private val PayGateLightColorScheme = lightColorScheme(
    primary = EmeraldPrimaryLight,
    onPrimary = OnEmeraldPrimaryLight,
    primaryContainer = EmeraldContainerLight,
    onPrimaryContainer = OnEmeraldContainerLight,
    secondary = SlateSecondaryLight,
    onSecondary = OnSlateSecondaryLight,
    secondaryContainer = SlateContainerLight,
    onSecondaryContainer = OnSlateContainerLight,
    tertiary = AmberTertiaryLight,
    onTertiary = OnAmberTertiaryLight,
    tertiaryContainer = AmberContainerLight,
    onTertiaryContainer = OnAmberContainerLight,
    error = RoseErrorLight,
    onError = OnRoseErrorLight,
    errorContainer = RoseErrorContainerLight,
    onErrorContainer = OnRoseErrorContainerLight,
    background = CanvasBackgroundLight,
    onBackground = OnSurfaceLight,
    surface = CardSurfaceLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    surfaceContainerLowest = CardSurfaceLight,
    surfaceContainerLow = CanvasBackgroundLight,
    surfaceContainer = SurfaceVariantLight,
    surfaceContainerHigh = ColorTokens.LightCardElevated,
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight
)

private object ColorTokens {
    val DarkCardElevated = androidx.compose.ui.graphics.Color(0xFF1E293B)
    val LightCardElevated = androidx.compose.ui.graphics.Color(0xFFE2E8F0)
}

val PayGateShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun PayGateTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> PayGateDarkColorScheme
        else -> PayGateLightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = PayGateTypography,
        shapes = PayGateShapes,
        content = content
    )
}
