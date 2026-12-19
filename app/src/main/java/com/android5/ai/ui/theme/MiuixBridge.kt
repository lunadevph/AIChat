package com.android5.ai.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import top.yukonga.miuix.kmp.theme.Colors
import top.yukonga.miuix.kmp.theme.defaultTextStyles

/**
 * The existing Markdown renderer, dialogs and Compose Material controls require
 * Material tokens. Map the genuine Miuix palette into those roles so they match
 * the native Miuix controls, rather than displaying two incompatible themes.
 */
internal fun miuixMaterialColors(c: Colors, dark: Boolean): ColorScheme {
    // Miuix blue buttons use the native blue; Material uses a contrast-adjusted
    // blue for small text, focus rings and other foreground roles.
    val primary = if (dark) Color(0xFF8EB8FF) else Color(0xFF215CC9)
    val contrast = if (dark) Color(0xFF0D2C55) else Color.White
    val primaryContainer = lerp(c.surface, c.primary, if (dark) 0.28f else 0.13f)
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = primary, onPrimary = contrast,
        primaryContainer = primaryContainer, onPrimaryContainer = c.onSurface,
        inversePrimary = if (dark) Color(0xFF215CC9) else Color(0xFF8EB8FF),
        secondary = c.onSurfaceSecondary, onSecondary = c.surface,
        secondaryContainer = c.secondaryContainer, onSecondaryContainer = c.onSurface,
        tertiary = primary, onTertiary = contrast,
        tertiaryContainer = c.tertiaryContainer, onTertiaryContainer = c.onSurface,
        background = c.background, onBackground = c.onBackground,
        surface = c.surface, onSurface = c.onSurface,
        surfaceVariant = c.surfaceVariant, onSurfaceVariant = c.onSurfaceSecondary,
        surfaceTint = c.primary, outline = c.outline, outlineVariant = c.dividerLine,
        surfaceContainerLowest = c.background,
        surfaceContainerLow = c.background,
        surfaceContainer = c.surfaceContainer,
        surfaceContainerHigh = c.surface,
        surfaceContainerHighest = c.surfaceContainerHighest,
        surfaceBright = c.surface, surfaceDim = c.background,
        inverseSurface = if (dark) Color(0xFFEAEAEA) else Color(0xFF252525),
        inverseOnSurface = if (dark) Color(0xFF252525) else Color(0xFFEAEAEA)
    )
}

private val nativeText = defaultTextStyles()
private fun TextStyle.miuix(style: TextStyle) = copy(
    fontFamily = FontFamily.Default,
    fontSize = style.fontSize,
    letterSpacing = style.letterSpacing
)

// Retain the app's readable line heights and hierarchy, but take the native
// Miuix type sizes and device font instead of Google's rounded typeface.
internal val MiuixTypography = Typography.copy(
    headlineLarge = Typography.headlineLarge.miuix(nativeText.title1),
    headlineMedium = Typography.headlineMedium.miuix(nativeText.title2),
    headlineSmall = Typography.headlineSmall.miuix(nativeText.title2),
    titleLarge = Typography.titleLarge.miuix(nativeText.title3),
    titleMedium = Typography.titleMedium.miuix(nativeText.headline1),
    titleSmall = Typography.titleSmall.miuix(nativeText.headline2),
    bodyLarge = Typography.bodyLarge.miuix(nativeText.main),
    bodyMedium = Typography.bodyMedium.miuix(nativeText.body2),
    bodySmall = Typography.bodySmall.miuix(nativeText.footnote1),
    labelLarge = Typography.labelLarge.miuix(nativeText.body2),
    labelMedium = Typography.labelMedium.miuix(nativeText.footnote1),
    labelSmall = Typography.labelSmall.miuix(nativeText.footnote2),
    headlineLargeEmphasized = Typography.headlineLargeEmphasized.miuix(nativeText.title1),
    headlineMediumEmphasized = Typography.headlineMediumEmphasized.miuix(nativeText.title2),
    headlineSmallEmphasized = Typography.headlineSmallEmphasized.miuix(nativeText.title2),
    titleLargeEmphasized = Typography.titleLargeEmphasized.miuix(nativeText.title3),
    titleMediumEmphasized = Typography.titleMediumEmphasized.miuix(nativeText.headline1),
    titleSmallEmphasized = Typography.titleSmallEmphasized.miuix(nativeText.headline2),
    bodyLargeEmphasized = Typography.bodyLargeEmphasized.miuix(nativeText.main),
    bodyMediumEmphasized = Typography.bodyMediumEmphasized.miuix(nativeText.body2),
    bodySmallEmphasized = Typography.bodySmallEmphasized.miuix(nativeText.footnote1),
    labelLargeEmphasized = Typography.labelLargeEmphasized.miuix(nativeText.body2),
    labelMediumEmphasized = Typography.labelMediumEmphasized.miuix(nativeText.footnote1),
    labelSmallEmphasized = Typography.labelSmallEmphasized.miuix(nativeText.footnote2),
    displayLarge = Typography.displayLarge.copy(fontFamily = FontFamily.Default),
    displayMedium = Typography.displayMedium.copy(fontFamily = FontFamily.Default),
    displaySmall = Typography.displaySmall.copy(fontFamily = FontFamily.Default),
    displayLargeEmphasized = Typography.displayLargeEmphasized.copy(fontFamily = FontFamily.Default),
    displayMediumEmphasized = Typography.displayMediumEmphasized.copy(fontFamily = FontFamily.Default),
    displaySmallEmphasized = Typography.displaySmallEmphasized.copy(fontFamily = FontFamily.Default)
)
