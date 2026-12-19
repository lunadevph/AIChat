package com.android5.ai.ui.theme

import android.app.Activity
import android.content.ContextWrapper
import android.os.Build
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.android5.ai.AppearanceOptions
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.lightColorScheme as miuixLightColorScheme
import top.yukonga.miuix.kmp.theme.darkColorScheme as miuixDarkColorScheme
import top.yukonga.miuix.kmp.utils.G2RoundedCornerShape

private val ExpressiveShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(24.dp),
    large = RoundedCornerShape(32.dp),
    extraLarge = RoundedCornerShape(40.dp),
    largeIncreased = RoundedCornerShape(48.dp),
    extraLargeIncreased = RoundedCornerShape(56.dp),
    extraExtraLarge = RoundedCornerShape(64.dp)
)

// Version 1.1.8 chat geometry; other screens keep the expressive shapes.
private val LegacyChatShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
    largeIncreased = RoundedCornerShape(48.dp),
    extraLargeIncreased = RoundedCornerShape(56.dp),
    extraExtraLarge = RoundedCornerShape(64.dp)
)

// Actual continuous corners from Miuix, not an approximation.
private val MiuixShapes = Shapes(
    extraSmall = G2RoundedCornerShape(8.dp),
    small = G2RoundedCornerShape(12.dp),
    medium = G2RoundedCornerShape(16.dp),
    large = G2RoundedCornerShape(20.dp),
    extraLarge = G2RoundedCornerShape(28.dp),
    largeIncreased = G2RoundedCornerShape(32.dp),
    extraLargeIncreased = G2RoundedCornerShape(40.dp),
    extraExtraLarge = G2RoundedCornerShape(48.dp)
)

internal val LocalMiuixEnabled = staticCompositionLocalOf { false }

private val LocalLegacyChatShapes = staticCompositionLocalOf { false }
private val legacyChatSheet = RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp)
private val materialSheet = RoundedCornerShape(topStart = 40.dp, topEnd = 40.dp)
private val miuixSheet = G2RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
val ExpressiveSheetShape: CornerBasedShape
    @Composable get() = if (LocalMiuixEnabled.current) miuixSheet else if (LocalLegacyChatShapes.current) legacyChatSheet else materialSheet

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private val materialButtons = ButtonShapes(
    shape = RoundedCornerShape(50),
    pressedShape = RoundedCornerShape(16.dp)
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private val miuixButtons = ButtonShapes(
    shape = G2RoundedCornerShape(16.dp),
    pressedShape = G2RoundedCornerShape(12.dp)
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
val ExpressiveButtonShapes: ButtonShapes
    @Composable get() = if (LocalMiuixEnabled.current) miuixButtons else materialButtons

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private val materialIconButtons = IconButtonShapes(
    shape = CircleShape,
    pressedShape = RoundedCornerShape(20.dp)
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private val miuixIconButtons = IconButtonShapes(
    shape = G2RoundedCornerShape(14.dp),
    pressedShape = G2RoundedCornerShape(10.dp)
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
val ExpressiveIconButtonShapes: IconButtonShapes
    @Composable get() = if (LocalMiuixEnabled.current) miuixIconButtons else materialIconButtons

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AIChatTheme(
    themeMode: String = "dynamic",
    legacyChatShapes: Boolean = false,
    content: @Composable () -> Unit
) {
    val darkTheme = AppearanceOptions.isDark(themeMode, isSystemInDarkTheme())
    val useDynamic = themeMode == "dynamic"
    val isAmoled = themeMode == "amoled"
    val isMiuix = AppearanceOptions.isMiuix(themeMode)
    val miuixColors = remember(darkTheme) {
        if (darkTheme) miuixDarkColorScheme() else miuixLightColorScheme()
    }

    val colorScheme = when {
        isMiuix -> miuixMaterialColors(miuixColors, darkTheme)
        isAmoled -> darkColorScheme(
            primary = ExpressivePrimary,
            onPrimary = ExpressiveOnPrimary,
            primaryContainer = ExpressivePrimaryContainer,
            onPrimaryContainer = ExpressiveOnPrimaryContainer,
            secondary = ExpressiveSecondary,
            onSecondary = ExpressiveOnSecondary,
            secondaryContainer = ExpressiveSecondaryContainer,
            onSecondaryContainer = ExpressiveOnSecondaryContainer,
            tertiary = ExpressiveTertiary,
            onTertiary = ExpressiveOnTertiary,
            tertiaryContainer = ExpressiveTertiaryContainer,
            onTertiaryContainer = ExpressiveOnTertiaryContainer,
            background = AmoledBackground,
            onBackground = Color.White,
            surface = AmoledSurface,
            onSurface = Color.White,
            surfaceVariant = AmoledSurfaceVariant,
            onSurfaceVariant = Color(0xFFC4C7D4),
            surfaceContainerLowest = AmoledSurfaceContainerLowest,
            surfaceContainerLow = AmoledSurfaceContainerLow,
            surfaceContainer = AmoledSurfaceContainer,
            surfaceContainerHigh = AmoledSurfaceContainerHigh,
            surfaceContainerHighest = AmoledSurfaceContainerHighest,
            outline = AmoledOutline,
            outlineVariant = AmoledOutlineVariant
        )
        themeMode == "midnight" -> accentDark(Color(0xFFC6B9FF), Color(0xFF15121F), Color(0xFF30274B))
        themeMode == "ocean" -> accentDark(Color(0xFF8AD5FF), Color(0xFF0B1924), Color(0xFF143E54))
        themeMode == "forest" -> accentDark(Color(0xFFA6D9B0), Color(0xFF111C15), Color(0xFF254532))
        themeMode == "sunset" -> expressiveLightColorScheme().copy(
            primary = Color(0xFF963E4B), onPrimary = Color.White,
            primaryContainer = Color(0xFFFFD9DD), onPrimaryContainer = Color(0xFF3D0714),
            secondary = Color(0xFF775847), onSecondary = Color.White,
            secondaryContainer = Color(0xFFFFDCC8), onSecondaryContainer = Color(0xFF2D160B),
            background = Color(0xFFFFF8F5), surface = Color(0xFFFFF8F5),
            surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFFFF0EA),
            surfaceContainer = Color(0xFFFCE8E0), surfaceContainerHigh = Color(0xFFF7E0D8),
            surfaceContainerHighest = Color(0xFFF0D7CF), outlineVariant = Color(0xFFDCC0B9))
        useDynamic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> darkColorScheme(
            primary = ExpressivePrimary,
            onPrimary = ExpressiveOnPrimary,
            primaryContainer = ExpressivePrimaryContainer,
            onPrimaryContainer = ExpressiveOnPrimaryContainer,
            secondary = ExpressiveSecondary,
            onSecondary = ExpressiveOnSecondary,
            secondaryContainer = ExpressiveSecondaryContainer,
            onSecondaryContainer = ExpressiveOnSecondaryContainer,
            tertiary = ExpressiveTertiary,
            onTertiary = ExpressiveOnTertiary,
            tertiaryContainer = ExpressiveTertiaryContainer,
            onTertiaryContainer = ExpressiveOnTertiaryContainer,
            background = Color(0xFF111318),
            onBackground = Color(0xFFE2E2E9),
            surface = Color(0xFF111318),
            onSurface = Color(0xFFE2E2E9),
            surfaceVariant = Color(0xFF1C1E26),
            onSurfaceVariant = Color(0xFFC4C6D0),
            surfaceContainerLowest = Color(0xFF0C0E13),
            surfaceContainerLow = Color(0xFF171920),
            surfaceContainer = Color(0xFF1B1D24),
            surfaceContainerHigh = Color(0xFF252830),
            surfaceContainerHighest = Color(0xFF30333C)
        )
        else -> expressiveLightColorScheme()
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window ?: return@SideEffect
            // The status and navigation bar icons were only set for the status
            // bar, so on a light theme the navigation bar showed white glyphs on
            // a white bar. Both follow the theme now.
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    MaterialExpressiveTheme(
        colorScheme = colorScheme,
        motionScheme = if (isMiuix) MotionScheme.standard() else MotionScheme.expressive(),
        shapes = if (isMiuix) MiuixShapes else if (legacyChatShapes) LegacyChatShapes else ExpressiveShapes,
        typography = if (isMiuix) MiuixTypography else Typography,
    ) {
        // Keep the same composition path across theme changes, including open
        // sheets and chat drafts. In Material mode restore Material ripple.
        val materialIndication = LocalIndication.current
        MiuixTheme(colors = miuixColors) {
            CompositionLocalProvider(
                LocalMiuixEnabled provides isMiuix,
                LocalLegacyChatShapes provides legacyChatShapes,
                LocalIndication provides if (isMiuix) LocalIndication.current else materialIndication,
                content = content
            )
        }
    }
}


private fun accentDark(accent: Color, background: Color, container: Color): ColorScheme = darkColorScheme(
    primary = accent, onPrimary = Color(0xFF102018), primaryContainer = container, onPrimaryContainer = Color(0xFFF2F1F8),
    secondary = androidx.compose.ui.graphics.lerp(accent, Color(0xFFD0CAD7), 0.65f),
    onSecondary = background,
    secondaryContainer = androidx.compose.ui.graphics.lerp(background, Color(0xFFD0CAD7), 0.20f),
    onSecondaryContainer = Color(0xFFF2F1F8),
    tertiary = androidx.compose.ui.graphics.lerp(accent, Color(0xFFFFC7AD), 0.75f),
    onTertiary = background,
    tertiaryContainer = androidx.compose.ui.graphics.lerp(background, Color(0xFFFFC7AD), 0.20f),
    onTertiaryContainer = Color(0xFFFFEDE4),
    background = background, onBackground = Color(0xFFE9E8EF), surface = background, onSurface = Color(0xFFE9E8EF),
    onSurfaceVariant = Color(0xFFC8C7CF), surfaceContainerLowest = androidx.compose.ui.graphics.lerp(background, Color.Black, 0.25f),
    surfaceContainerLow = androidx.compose.ui.graphics.lerp(background, accent, 0.04f),
    surfaceContainer = androidx.compose.ui.graphics.lerp(background, accent, 0.07f),
    surfaceContainerHigh = androidx.compose.ui.graphics.lerp(background, accent, 0.11f),
    surfaceContainerHighest = androidx.compose.ui.graphics.lerp(background, accent, 0.16f),
    surfaceVariant = container, outline = Color(0xFF92939B), outlineVariant = androidx.compose.ui.graphics.lerp(background, accent, 0.25f)
)

/** Views can be hosted by a themed ContextWrapper (for example, in Compose tests). */
private tailrec fun android.content.Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> if (baseContext === this) null else baseContext.findActivity()
    else -> null
}
