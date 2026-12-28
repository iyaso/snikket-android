package eu.siacs.conversations.ui.compose.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.siacs.conversations.ui.compose.theme.SnikketAvatarGradients
import eu.siacs.conversations.ui.compose.theme.SnikketThemeDefaults
import java.util.Locale

/**
 * Deterministic djb2 hash matching snikket-ios `SnikketTheme.gradient(for:)`
 * so the same JID/seed maps to the exact same gradient across iOS and Android.
 */
fun avatarGradientIndex(seed: String, paletteSize: Int = SnikketAvatarGradients.size): Int {
    if (paletteSize <= 0) return 0
    var hash = 5381UL
    for (byte in seed.lowercase(Locale.ROOT).encodeToByteArray()) {
        hash = ((hash shl 5) + hash) + (byte.toUInt() and 0xFFu).toULong()
    }
    return (hash % paletteSize.toULong()).toInt()
}

/**
 * Initials extraction matching snikket-ios `SnikketTheme.initials(for:)`:
 * strips `@domain`, splits on whitespace / `.` / `_` / `-`, and returns up to 2 uppercase letters.
 */
fun extractSnikketInitials(name: String): String {
    val trimmed = name.trim()
    if (trimmed.isEmpty()) return "?"
    val clean = trimmed.substringBefore('@').ifEmpty { trimmed }
    val parts = clean.split(' ', '\t', '\n', '.', '_', '-').filter { it.isNotEmpty() }
    if (parts.size >= 2) {
        val a = parts[0].first()
        val b = parts[1].first()
        return "$a$b".uppercase(Locale.ROOT)
    }
    return clean.take(2).uppercase(Locale.ROOT)
}

/**
 * Modern circular Liquid Glass avatar with deterministic 7-pair iOS gradient,
 * optional group glyph, and crisp presence status dot.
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
    val gradientPair = remember(seed) {
        SnikketAvatarGradients[avatarGradientIndex(seed)]
    }
    val initials = remember(name) { extractSnikketInitials(name) }

    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(gradientPair.first, gradientPair.second),
                    ),
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (isGroup) {
                Icon(
                    imageVector = Icons.Rounded.Groups,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(size * 0.44f),
                )
            } else {
                Text(
                    text = initials,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = (size.value * 0.37f).sp,
                )
            }
        }

        if (isOnline && !isGroup) {
            val dotSize = (size.value * 0.25f).coerceIn(10f, 16f).dp
            val ringWidth = (dotSize.value * 0.18f).coerceAtLeast(1.5f).dp
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 1.dp, y = 1.dp)
                    .size(dotSize)
                    .clip(CircleShape)
                    .background(chatColors.onlineDot)
                    .border(ringWidth, MaterialTheme.colorScheme.surface, CircleShape),
            )
        }
    }
}
