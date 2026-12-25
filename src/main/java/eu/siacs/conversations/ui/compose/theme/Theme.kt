package eu.siacs.conversations.ui.compose.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val SnikketLightColorScheme = lightColorScheme(
    primary = BrandBlueLight,
    onPrimary = Color.White,
    primaryContainer = BrandBlueContainerLight,
    onPrimaryContainer = Color(0xFF072B59),
    secondary = Color(0xFF3E638D),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE3EEFF),
    onSecondaryContainer = Color(0xFF0E2C52),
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
    surfaceContainerHighest = Color(0xFFD5DFED),
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = ErrorLight,
    onError = Color.White,
)

private val SnikketDarkColorScheme = darkColorScheme(
    primary = BrandBlueDark,
    onPrimary = Color(0xFF062547),
    primaryContainer = BrandBlueContainerDark,
    onPrimaryContainer = Color(0xFFD8E9FF),
    secondary = Color(0xFF8AB8EB),
    onSecondary = Color(0xFF0A2442),
    secondaryContainer = Color(0xFF1D3550),
    onSecondaryContainer = Color(0xFFD8E9FF),
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceContainer,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = Color(0xFF0A1018),
    surfaceContainerLow = DarkSurfaceContainerLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    surfaceContainerHighest = Color(0xFF2F4256),
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = ErrorDark,
    onError = Color(0xFF3E0A07),
)

val SnikketShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

val LocalChatColors = staticCompositionLocalOf { LightChatColors }

object SnikketThemeDefaults {
    val chatColors: SnikketChatColors
        @Composable get() = LocalChatColors.current
}

@Composable
fun SnikketTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> SnikketDarkColorScheme
        else -> SnikketLightColorScheme
    }

    val chatColors = if (darkTheme) {
        if (dynamicColor) {
            DarkChatColors.copy(
                outgoingBubble = colorScheme.primaryContainer,
                outgoingOnBubble = colorScheme.onPrimaryContainer,
                unreadBadge = colorScheme.primary,
                unreadBadgeText = colorScheme.onPrimary,
                replyBarAccent = colorScheme.primary,
            )
        } else {
            DarkChatColors
        }
    } else {
        if (dynamicColor) {
            LightChatColors.copy(
                outgoingBubble = colorScheme.primary,
                outgoingOnBubble = colorScheme.onPrimary,
                unreadBadge = colorScheme.primary,
                unreadBadgeText = colorScheme.onPrimary,
                replyBarAccent = colorScheme.primary,
            )
        } else {
            LightChatColors
        }
    }

    CompositionLocalProvider(LocalChatColors provides chatColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SnikketTypography,
            shapes = SnikketShapes,
            content = content,
        )
    }
}
