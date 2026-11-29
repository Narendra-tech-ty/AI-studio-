package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class PrivacySemanticColors(
    val safe: Color,
    val safeContainer: Color,
    val caution: Color,
    val cautionContainer: Color,
    val alert: Color,
    val alertContainer: Color,
    val telemetry: Color,
    val telemetryContainer: Color,
    val elevatedCard: Color
)

val LocalPrivacyColors = staticCompositionLocalOf {
    PrivacySemanticColors(
        safe = EmeraldSafe,
        safeContainer = EmeraldContainerDark,
        caution = AmberCaution,
        cautionContainer = AmberContainerDark,
        alert = CoralAlert,
        alertContainer = CoralContainerDark,
        telemetry = CyanPulse,
        telemetryContainer = CyanSoftDark,
        elevatedCard = ObsidianSurfaceElevated
    )
}

private val DarkColorScheme = darkColorScheme(
    primary = CyanPulse,
    onPrimary = ObsidianBg,
    primaryContainer = CyanSoftDark,
    onPrimaryContainer = CyanPulse,
    secondary = EmeraldSafe,
    onSecondary = ObsidianBg,
    secondaryContainer = EmeraldContainerDark,
    onSecondaryContainer = EmeraldSafe,
    tertiary = IndigoAccent,
    onTertiary = Color.White,
    tertiaryContainer = IndigoSoftDark,
    onTertiaryContainer = Color(0xFFC7D2FE),
    error = CoralAlert,
    onError = Color.White,
    errorContainer = CoralContainerDark,
    onErrorContainer = Color(0xFFFCA5A5),
    background = ObsidianBg,
    onBackground = TextOnDark,
    surface = ObsidianSurface,
    onSurface = TextOnDark,
    surfaceVariant = ObsidianSurfaceVariant,
    onSurfaceVariant = TextMutedOnDark,
    outline = ObsidianOutline,
    outlineVariant = Color(0xFF232D42)
)

private val LightColorScheme = lightColorScheme(
    primary = CyanDeep,
    onPrimary = Color.White,
    primaryContainer = CyanSoftLight,
    onPrimaryContainer = Color(0xFF0E4A5C),
    secondary = EmeraldSafeDark,
    onSecondary = Color.White,
    secondaryContainer = EmeraldContainerLight,
    onSecondaryContainer = Color(0xFF065F46),
    tertiary = IndigoAccent,
    onTertiary = Color.White,
    tertiaryContainer = IndigoSoftLight,
    onTertiaryContainer = Color(0xFF312E81),
    error = CoralAlertDark,
    onError = Color.White,
    errorContainer = CoralContainerLight,
    onErrorContainer = Color(0xFF991B1B),
    background = LabBg,
    onBackground = TextOnLight,
    surface = LabSurface,
    onSurface = TextOnLight,
    surfaceVariant = LabSurfaceVariant,
    onSurfaceVariant = TextMutedOnLight,
    outline = LabOutline,
    outlineVariant = Color(0xFFE2E8F0)
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SensorGuardTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) {
        PrivacySemanticColors(
            safe = EmeraldSafe,
            safeContainer = EmeraldContainerDark,
            caution = AmberCaution,
            cautionContainer = AmberContainerDark,
            alert = CoralAlert,
            alertContainer = CoralContainerDark,
            telemetry = CyanPulse,
            telemetryContainer = CyanSoftDark,
            elevatedCard = ObsidianSurfaceElevated
        )
    } else {
        PrivacySemanticColors(
            safe = EmeraldSafeDark,
            safeContainer = EmeraldContainerLight,
            caution = AmberCautionDark,
            cautionContainer = AmberContainerLight,
            alert = CoralAlertDark,
            alertContainer = CoralContainerLight,
            telemetry = CyanDeep,
            telemetryContainer = CyanSoftLight,
            elevatedCard = LabSurfaceVariant
        )
    }

    CompositionLocalProvider(LocalPrivacyColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}
