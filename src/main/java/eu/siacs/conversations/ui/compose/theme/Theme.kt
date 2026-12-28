package eu.siacs.conversations.ui.compose.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.drawable.ColorDrawable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val SnikketLightColorScheme = lightColorScheme(
    primary = SnikketBlue,
    onPrimary = Color.White,
    primaryContainer = SnikketBlueContainerLight,
    onPrimaryContainer = Color(0xFF0A3254),
    secondary = Color(0xFF3E6E96),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE1F0FC),
    onSecondaryContainer = Color(0xFF0F3554),
    tertiary = OnlineGreen,
    onTertiary = Color.White,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceContainer,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLowest = LightSurface,
    surfaceContainerLow = LightSurfaceContainerLow,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceContainerHigh,
    surfaceContainerHighest = LightSurfaceContainerHighest,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = ErrorLight,
    onError = Color.White,
    errorContainer = Color(0xFFFCE8E6),
    onErrorContainer = Color(0xFF7A1510),
)

private val SnikketDarkColorScheme = darkColorScheme(
    primary = SnikketBlueDark,
    onPrimary = Color.White,
    primaryContainer = SnikketBlueContainerDark,
    onPrimaryContainer = Color(0xFFD9ECFC),
    secondary = Color(0xFF7CB8E8),
    onSecondary = Color(0xFF06233B),
    secondaryContainer = Color(0xFF17334D),
    onSecondaryContainer = Color(0xFFD9ECFC),
    tertiary = OnlineGreen,
    onTertiary = Color(0xFF042914),
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceContainer,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = DarkSurfaceContainerLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    surfaceContainerHighest = DarkSurfaceContainerHighest,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = ErrorDark,
    onError = Color(0xFF3B0907),
    errorContainer = Color(0xFF5C1513),
    onErrorContainer = Color(0xFFFFDAD6),
)

val SnikketShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

val LocalChatColors = staticCompositionLocalOf { LightChatColors }
val LocalGlassColors = staticCompositionLocalOf { LightGlassColors }
val LocalIsDarkTheme = staticCompositionLocalOf { false }

object SnikketThemeDefaults {
    val chatColors: SnikketChatColors
        @Composable get() = LocalChatColors.current

    val glassColors: SnikketGlassColors
        @Composable get() = LocalGlassColors.current

    val isDarkTheme: Boolean
        @Composable get() = LocalIsDarkTheme.current
}

@Composable
fun SnikketTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    syncSystemBars: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) SnikketDarkColorScheme else SnikketLightColorScheme
    val chatColors = if (darkTheme) DarkChatColors else LightChatColors
    val glassColors = if (darkTheme) DarkGlassColors else LightGlassColors

    if (syncSystemBars) {
        val view = LocalView.current
        if (!view.isInEditMode) {
            SideEffect {
                val window = view.context.findActivity()?.window ?: return@SideEffect
                window.setBackgroundDrawable(ColorDrawable(colorScheme.background.toArgb()))
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(
        LocalChatColors provides chatColors,
        LocalGlassColors provides glassColors,
        LocalIsDarkTheme provides darkTheme,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SnikketTypography,
            shapes = SnikketShapes,
        ) {
            // Guarantee LocalContentColor matches the active Light/Dark theme even on plain Box screens!
            CompositionLocalProvider(
                LocalContentColor provides colorScheme.onBackground,
                content = content,
            )
        }
    }
}

/**
 * Temporarily overrides status/navigation bar icon polarity (e.g. white icons over dark hero
 * or full-screen media viewer even when the app is in Light Mode) and restores on dispose.
 */
@Composable
fun SystemBarsAppearanceEffect(
    lightStatusBars: Boolean,
    lightNavigationBars: Boolean = !SnikketThemeDefaults.isDarkTheme,
) {
    val view = LocalView.current
    val restoreLight = !SnikketThemeDefaults.isDarkTheme
    if (!view.isInEditMode) {
        DisposableEffect(view, lightStatusBars, lightNavigationBars, restoreLight) {
            val window = view.context.findActivity()?.window
            val controller = window?.let { WindowCompat.getInsetsController(it, view) }
            controller?.isAppearanceLightStatusBars = lightStatusBars
            controller?.isAppearanceLightNavigationBars = lightNavigationBars
            onDispose {
                controller?.isAppearanceLightStatusBars = restoreLight
                controller?.isAppearanceLightNavigationBars = restoreLight
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
