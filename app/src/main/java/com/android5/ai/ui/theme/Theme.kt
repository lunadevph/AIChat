package com.android5.ai.ui.theme

import android.app.Activity
import android.content.ContextWrapper
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val ExpressiveShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
    largeIncreased = RoundedCornerShape(48.dp),
    extraLargeIncreased = RoundedCornerShape(56.dp),
    extraExtraLarge = RoundedCornerShape(64.dp)
)

val ExpressiveSheetShape = RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
val ExpressiveButtonShapes = ButtonShapes(
    shape = RoundedCornerShape(50),
    pressedShape = RoundedCornerShape(16.dp)
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
val ExpressiveIconButtonShapes = IconButtonShapes(
    shape = CircleShape,
    pressedShape = RoundedCornerShape(20.dp)
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AIChatTheme(
    themeMode: String = "dynamic",
    content: @Composable () -> Unit
) {
    // "light" is always light, "amoled" is always dark; "dynamic" follows the
    // system light/dark setting (previously it was hard-coded to dark, so the
    // "Dynamic (System)" option never respected a light system theme).
    val darkTheme = when (themeMode) {
        "light" -> false
        "amoled", "midnight", "ocean", "forest" -> true
        "sunset" -> false
        else -> isSystemInDarkTheme()
    }
    val useDynamic = themeMode == "dynamic"
    val isAmoled = themeMode == "amoled"

    val colorScheme = when {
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
        motionScheme = MotionScheme.expressive(),
        shapes = ExpressiveShapes,
        typography = Typography,
        content = content
    )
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
