package eu.siacs.conversations.ui.compose.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// Telegram-inspired modern palette blended with Snikket's clean blue identity (WCAG AA >= 5:1 contrast)
val BrandBlueLight = Color(0xFF1967D2)
val BrandBlueDark = Color(0xFF64A9FF)
val BrandBlueContainerLight = Color(0xFFD8E9FF)
val BrandBlueContainerDark = Color(0xFF0E3A6E)

val BrandAmberLight = Color(0xFF9A7317)
val BrandAmberDark = Color(0xFFF2C94C)

val LightBackground = Color(0xFFF6F8FB)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceContainerLow = Color(0xFFF1F4F9)
val LightSurfaceContainer = Color(0xFFE9EEF6)
val LightSurfaceContainerHigh = Color(0xFFE0E7F1)
val LightOnSurface = Color(0xFF141820)
val LightOnSurfaceVariant = Color(0xFF5D6777)
val LightOutline = Color(0xFFCFD6E2)
val LightOutlineVariant = Color(0xFFE5EAF2)

val DarkBackground = Color(0xFF0E1621)
val DarkSurface = Color(0xFF17212B)
val DarkSurfaceContainerLow = Color(0xFF1B2734)
val DarkSurfaceContainer = Color(0xFF202E3D)
val DarkSurfaceContainerHigh = Color(0xFF273748)
val DarkOnSurface = Color(0xFFF0F4F8)
val DarkOnSurfaceVariant = Color(0xFF8E9EAE)
val DarkOutline = Color(0xFF344557)
val DarkOutlineVariant = Color(0xFF23303E)

val ErrorLight = Color(0xFFD93025)
val ErrorDark = Color(0xFFFF8A80)

@Immutable
data class SnikketChatColors(
    val chatBackground: Color,
    val outgoingBubble: Color,
    val outgoingOnBubble: Color,
    val outgoingMeta: Color,
    val incomingBubble: Color,
    val incomingOnBubble: Color,
    val incomingMeta: Color,
    val unreadBadge: Color,
    val unreadBadgeText: Color,
    val mutedBadge: Color,
    val onlineDot: Color,
    val readCheck: Color,
    val datePillBackground: Color,
    val datePillText: Color,
    val pinnedHighlight: Color,
    val replyBarAccent: Color,
    val encryptionSubtle: Color,
    val avatarPalette: List<Color>,
)

val LightChatColors = SnikketChatColors(
    chatBackground = Color(0xFFEBF1F7),
    outgoingBubble = Color(0xFF1967D2),
    outgoingOnBubble = Color(0xFFFFFFFF),
    outgoingMeta = Color(0xFFE2EFFF),
    incomingBubble = Color(0xFFFFFFFF),
    incomingOnBubble = Color(0xFF141820),
    incomingMeta = Color(0xFF5D6777),
    unreadBadge = Color(0xFF1967D2),
    unreadBadgeText = Color(0xFFFFFFFF),
    mutedBadge = Color(0xFF64748B),
    onlineDot = Color(0xFF16A34A),
    readCheck = Color(0xFF60D394),
    datePillBackground = Color(0xCC1E293B),
    datePillText = Color(0xFFFFFFFF),
    pinnedHighlight = Color(0xFFF2F6FC),
    replyBarAccent = Color(0xFF1967D2),
    encryptionSubtle = Color(0xFF15803D),
    avatarPalette = listOf(
        Color(0xFF1D4ED8),
        Color(0xFF6D28D9),
        Color(0xFFBE185D),
        Color(0xFFB45309),
        Color(0xFF047857),
        Color(0xFF0E7490),
        Color(0xFFB91C1C),
        Color(0xFF4338CA),
    ),
)

val DarkChatColors = SnikketChatColors(
    chatBackground = Color(0xFF0E1621),
    outgoingBubble = Color(0xFF2B5278),
    outgoingOnBubble = Color(0xFFF5F9FF),
    outgoingMeta = Color(0xFFC8E1F8),
    incomingBubble = Color(0xFF182533),
    incomingOnBubble = Color(0xFFF0F4F8),
    incomingMeta = Color(0xFF9FB2C4),
    unreadBadge = Color(0xFF5EA8FF),
    unreadBadgeText = Color(0xFF081421),
    mutedBadge = Color(0xFF425466),
    onlineDot = Color(0xFF4ADE80),
    readCheck = Color(0xFF60D394),
    datePillBackground = Color(0xCC202E3D),
    datePillText = Color(0xFFE2EBF4),
    pinnedHighlight = Color(0xFF1B2734),
    replyBarAccent = Color(0xFF64A9FF),
    encryptionSubtle = Color(0xFF4ADE80),
    avatarPalette = listOf(
        Color(0xFF1D4ED8),
        Color(0xFF6D28D9),
        Color(0xFFBE185D),
        Color(0xFFB45309),
        Color(0xFF047857),
        Color(0xFF0E7490),
        Color(0xFFB91C1C),
        Color(0xFF4338CA),
    ),
)
