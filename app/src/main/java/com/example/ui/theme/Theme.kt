package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class StudioPalette(
    val border: Color = StudioBorder,
    val borderDashed: Color = StudioBorderDashed,
    val panelElevated: Color = StudioPanelElevated,
    val emerald: Color = StudioEmerald,
    val onEmerald: Color = StudioEmeraldDark
)

val LocalStudioPalette = staticCompositionLocalOf { StudioPalette() }

private val KurdiSubDarkColorScheme = darkColorScheme(
    primary = StudioAmber,
    onPrimary = StudioAmberDark,
    primaryContainer = StudioAmberContainer,
    onPrimaryContainer = StudioAmberLight,
    secondary = StudioEmerald,
    onSecondary = StudioEmeraldDark,
    secondaryContainer = StudioEmeraldContainer,
    onSecondaryContainer = StudioTextPrimary,
    background = StudioBg,
    onBackground = StudioTextPrimary,
    surface = StudioPanel,
    onSurface = StudioTextPrimary,
    surfaceVariant = StudioPanelElevated,
    onSurfaceVariant = StudioTextMuted,
    outline = StudioBorder,
    outlineVariant = StudioBorderDashed,
    error = StudioDanger,
    onError = StudioTextPrimary,
    errorContainer = StudioDangerContainer,
    onErrorContainer = StudioDangerSoft
)

private val KurdiSubShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(20.dp)
)

@Composable
fun KurdiSubTheme(
    content: @Composable () -> Unit
) {
    androidx.compose.runtime.CompositionLocalProvider(
        LocalStudioPalette provides StudioPalette()
    ) {
        MaterialTheme(
            colorScheme = KurdiSubDarkColorScheme,
            typography = KurdiSubTypography,
            shapes = KurdiSubShapes,
            content = content
        )
    }
}
