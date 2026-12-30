package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val SkyAgentColorScheme = lightColorScheme(
    primary = SoapPrimary,
    onPrimary = SoapPureWhite,
    primaryContainer = SoapPrimarySoft,
    onPrimaryContainer = SoapPrimaryDeep,
    secondary = SoapPrimaryGlow,
    onSecondary = SoapPureWhite,
    secondaryContainer = SoapPearlTint,
    onSecondaryContainer = SoapInk,
    tertiary = SoapSuccess,
    onTertiary = SoapPureWhite,
    background = SoapPearlBlue,
    onBackground = SoapInk,
    surface = SoapPureWhite,
    onSurface = SoapInk,
    surfaceVariant = SoapSurfaceSoft,
    onSurfaceVariant = SoapInkSecondary,
    outline = SoapBorderStrong,
    outlineVariant = SoapBorder,
    error = SoapDanger,
    onError = SoapPureWhite,
    errorContainer = SoapDangerSoft,
    onErrorContainer = SoapDangerInk
)

private val SkyAgentShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun SkyAgentTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = SkyAgentColorScheme,
            typography = SkyAgentTypography,
            shapes = SkyAgentShapes,
            content = content
        )
    }
}
