package com.example.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

@Immutable
data class AminaExtendedColors(
    val isDark: Boolean,
    val backgroundTop: Color,
    val backgroundBottom: Color,
    val glassSurface: Color,
    val glassSurfaceElevated: Color,
    val glassBorder: Color,
    val accentCyan: Color,
    val accentBlue: Color,
    val accentPurple: Color,
    val accentMagenta: Color,
    val success: Color,
    val warning: Color,
    val error: Color,
    val textMuted: Color
)

private val DarkExtendedColors = AminaExtendedColors(
    isDark = true,
    backgroundTop = AminaObsidian,
    backgroundBottom = AminaMidnight,
    glassSurface = AminaGlassDark,
    glassSurfaceElevated = AminaGlassDarkElevated,
    glassBorder = AminaGlassBorderDark,
    accentCyan = NeonCyan,
    accentBlue = ElectricBlue,
    accentPurple = NeonPurple,
    accentMagenta = NeonMagenta,
    success = SuccessNeon,
    warning = WarningAmber,
    error = ErrorCoral,
    textMuted = TextTertiaryDark
)

private val LightExtendedColors = AminaExtendedColors(
    isDark = false,
    backgroundTop = LightMist,
    backgroundBottom = LightSurfaceVariant,
    glassSurface = Color(0xD9FFFFFF),
    glassSurfaceElevated = Color(0xF5FFFFFF),
    glassBorder = LightGlassBorder,
    accentCyan = LightCyan,
    accentBlue = LightElectricBlue,
    accentPurple = LightPurple,
    accentMagenta = Color(0xFFA21CAF),
    success = Color(0xFF059669),
    warning = Color(0xFFD97706),
    error = Color(0xFFDC2626),
    textMuted = TextTertiaryLight
)

val LocalAminaColors = staticCompositionLocalOf { DarkExtendedColors }

private val AminaDarkColorScheme = darkColorScheme(
    primary = NeonCyan,
    onPrimary = Color(0xFF001C24),
    primaryContainer = Color(0xFF0B354D),
    onPrimaryContainer = NeonCyanSoft,
    secondary = ElectricBlue,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFF102A66),
    onSecondaryContainer = Color(0xFFBDD4FF),
    tertiary = NeonPurple,
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFF2B1C5C),
    onTertiaryContainer = NeonPurpleSoft,
    background = AminaObsidian,
    onBackground = TextPrimaryDark,
    surface = AminaMidnight,
    onSurface = TextPrimaryDark,
    surfaceVariant = AminaDeepNavy,
    onSurfaceVariant = TextSecondaryDark,
    outline = AminaGlassBorderDark,
    outlineVariant = Color(0x1FFFFFFF),
    error = ErrorCoral,
    onError = Color(0xFF2A0009)
)

private val AminaLightColorScheme = lightColorScheme(
    primary = LightElectricBlue,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF0F2557),
    secondary = LightCyan,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCFFAFE),
    onSecondaryContainer = Color(0xFF083344),
    tertiary = LightPurple,
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFEDE9FE),
    onTertiaryContainer = Color(0xFF2E1065),
    background = LightMist,
    onBackground = TextPrimaryLight,
    surface = LightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = TextSecondaryLight,
    outline = LightGlassBorder,
    outlineVariant = Color(0x1A0F172A),
    error = Color(0xFFDC2626),
    onError = Color(0xFFFFFFFF)
)

val AminaShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

object AminaTheme {
    val colors: AminaExtendedColors
        @Composable get() = LocalAminaColors.current
}

private tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun AminaAITheme(
    themeMode: String = "DARK",
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode.uppercase()) {
        "LIGHT" -> false
        "SYSTEM" -> isSystemInDarkTheme()
        else -> true
    }

    val colorScheme = if (darkTheme) AminaDarkColorScheme else AminaLightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !darkTheme
            insetsController.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    CompositionLocalProvider(LocalAminaColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AminaTypography,
            shapes = AminaShapes,
            content = content
        )
    }
}
