package eu.siacs.conversations.ui.compose.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.siacs.conversations.ui.compose.theme.SnikketThemeDefaults
import kotlin.math.abs

/**
 * Telegram-inspired circular gradient avatar with optional online status dot.
 */
@Composable
fun SnikketAvatar(
    name: String,
    modifier: Modifier = Modifier,
    seed: String = name,
    size: Dp = 52.dp,
    isGroup: Boolean = false,
    isOnline: Boolean = false,
) {
    val chatColors = SnikketThemeDefaults.chatColors
    val palette = chatColors.avatarPalette
    val baseColor = palette[abs(seed.hashCode()) % palette.size]
    val lighterColor = baseColor.copy(alpha = 0.78f)
    val initials = rememberInitials(name)

    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(lighterColor, baseColor))),
            contentAlignment = Alignment.Center,
        ) {
            if (isGroup && initials.isEmpty()) {
                Icon(
                    imageVector = Icons.Rounded.Group,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(size * 0.48f),
                )
            } else {
                Text(
                    text = initials.ifEmpty { "?" },
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = (size.value * 0.36f).sp,
                )
            }
        }

        if (isOnline && !isGroup) {
            val dotSize = (size.value * 0.27f).coerceIn(10f, 16f).dp
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(dotSize)
                    .clip(CircleShape)
                    .background(chatColors.onlineDot)
                    .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape),
            )
        }
    }
}

private fun rememberInitials(name: String): String {
    val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    return when {
        parts.isEmpty() -> ""
        parts.size == 1 -> parts[0].take(1).uppercase()
        else -> (parts[0].take(1) + parts[1].take(1)).uppercase()
    }
}
