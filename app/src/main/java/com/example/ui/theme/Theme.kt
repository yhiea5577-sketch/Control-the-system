package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val CyberMindDarkColorScheme = darkColorScheme(
    primary = CyberCyan,
    onPrimary = ObsidianVoid,
    primaryContainer = CyberCyanSoft,
    onPrimaryContainer = CyberCyan,
    secondary = NeuralViolet,
    onSecondary = TextPrimary,
    secondaryContainer = NeuralVioletSoft,
    onSecondaryContainer = NeuralViolet,
    tertiary = SilentAmber,
    onTertiary = ObsidianVoid,
    tertiaryContainer = SilentAmberSoft,
    onTertiaryContainer = SilentAmber,
    background = ObsidianVoid,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianCard,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianVoid,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianCard,
    surfaceContainerHigh = ObsidianCardElevated,
    surfaceContainerHighest = ObsidianBorderSubtle,
    outline = ObsidianBorder,
    outlineVariant = ObsidianBorderSubtle,
    error = EmergencyCrimson,
    onError = TextPrimary,
    errorContainer = EmergencyCrimsonSoft,
    onErrorContainer = EmergencyCrimson,
)

val CyberMindShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun CyberMindTheme(
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = false
                isAppearanceLightNavigationBars = false
            }
        }
    }

    MaterialTheme(
        colorScheme = CyberMindDarkColorScheme,
        typography = CyberMindTypography,
        shapes = CyberMindShapes,
        content = content
    )
}
