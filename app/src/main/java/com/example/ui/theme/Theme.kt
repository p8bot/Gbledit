package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ColorOnDark = VoidBg

private val RigLabColorScheme = darkColorScheme(
    primary = CyanPrimary,
    onPrimary = OnCyan,
    primaryContainer = CyanContainer,
    onPrimaryContainer = CyanPrimary,
    secondary = EmeraldBone,
    onSecondary = ColorOnDark,
    secondaryContainer = EmeraldContainer,
    onSecondaryContainer = EmeraldBone,
    tertiary = AmberEvent,
    onTertiary = ColorOnDark,
    tertiaryContainer = AmberContainer,
    onTertiaryContainer = AmberEvent,
    error = CoralError,
    onError = ColorOnDark,
    errorContainer = CoralContainer,
    onErrorContainer = CoralError,
    background = VoidBg,
    onBackground = TextPrimary,
    surface = SlateSurface,
    onSurface = TextPrimary,
    surfaceVariant = SlateContainer,
    onSurfaceVariant = TextSecondary,
    outline = SlateBorder,
    outlineVariant = SlateElevated,
)

val RigLabShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
)

@Composable
fun RigLabTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = RigLabColorScheme,
        typography = RigLabTypography,
        shapes = RigLabShapes,
        content = content,
    )
}
