package eu.siacs.conversations.ui.compose.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// =============================================================================
// Snikket Flat Frosted Glass Palette (Light & Pure OLED Dark)
// =============================================================================

val SnikketBlue = Color(0xFF0088FF)
val SnikketBlueDeep = Color(0xFF006BD6)
val SnikketBlueDark = Color(0xFF339EFF)
val SnikketBlueContainerLight = Color(0xFFD9EEFF)
val SnikketBlueContainerDark = Color(0xFF0D3358)

// Light Mode surfaces
val LightBackground = Color(0xFFF2F2F7)          // Grouped canvas (Settings, Contacts, Profile)
val LightSurface = Color(0xFFFFFFFF)             // Primary canvas (Chats list, grouped cards)
val LightSurfaceContainerLow = Color(0xFFF6F7FA)
val LightSurfaceContainer = Color(0xFFEBECEF)    // Search pill, segmented track
val LightSurfaceContainerHigh = Color(0xFFE0E2E8)
val LightSurfaceContainerHighest = Color(0xFFD3D6DF)
val LightOnSurface = Color(0xFF111318)
val LightOnSurfaceVariant = Color(0xFF6B7280)
val LightOutline = Color(0xFFCFD4DF)
val LightOutlineVariant = Color(0xFFE5E7EE)

// Pure OLED Dark Mode surfaces
val DarkBackground = Color(0xFF000000)           // Pure OLED black canvas
val DarkSurface = Color(0xFF000000)              // Pure OLED black list canvas
val DarkSurfaceContainerLow = Color(0xFF141416)
val DarkSurfaceContainer = Color(0xFF1C1C1E)     // Grouped cards, search pill, bottom sheets
val DarkSurfaceContainerHigh = Color(0xFF28282B)
val DarkSurfaceContainerHighest = Color(0xFF343438)
val DarkOnSurface = Color(0xFFF5F7FA)
val DarkOnSurfaceVariant = Color(0xFF989EA8)
val DarkOutline = Color(0xFF383A40)
val DarkOutlineVariant = Color(0xFF26272B)

// Semantic status colors
val OnlineGreen = Color(0xFF2EC76B)
val AwayAmber = Color(0xFFF5AD24)
val BusyRed = Color(0xFFEB4742)
val ErrorLight = Color(0xFFD93025)
val ErrorDark = Color(0xFFFF6961)

// Deterministic 7-pair avatar gradients (exact match with snikket-ios SnikketTheme.avatarGradients)
val SnikketAvatarGradients: List<Pair<Color, Color>> = listOf(
    Color(0xFF1A8FF2) to Color(0xFF0A61CC), // Blue
    Color(0xFF21BA8C) to Color(0xFF0F876B), // Emerald
    Color(0xFFF5853D) to Color(0xFFD65729), // Orange
    Color(0xFF9E5CEB) to Color(0xFF7038C7), // Purple
    Color(0xFFE85280) to Color(0xFFBD2E61), // Pink
    Color(0xFF2EABD1) to Color(0xFF177AA8), // Cyan
    Color(0xFFE0A329) to Color(0xFFBA7814), // Amber
)

@Immutable
data class SnikketChatColors(
    val chatBackground: Color,
    val wallpaperColors: List<Color>,
    val outgoingBubble: Color,
    val outgoingOnBubble: Color,
    val outgoingMeta: Color,
    val incomingBubble: Color,
    val incomingBubbleBorder: Color,
    val incomingOnBubble: Color,
    val incomingMeta: Color,
    val unreadBadge: Color,
    val unreadBadgeText: Color,
    val mutedBadge: Color,
    val onlineDot: Color,
    val awayDot: Color,
    val busyDot: Color,
    val readCheck: Color,
    val datePillText: Color,
    val pinnedHighlight: Color,
    val replyBarAccent: Color,
    val encryptionSubtle: Color,
    val headerAccentText: Color,
    val avatarPalette: List<Color>,
)

@Immutable
data class SnikketGlassColors(
    val liveBlurFill: Color,
    val fallbackFill: Color,
    val hairlineBorder: Color,
    val activeTabFill: Color,
    val ambientShadow: Color,
    val darkOverlayLiveFill: Color,
    val darkOverlayFallbackFill: Color,
    val darkOverlayBorder: Color,
)

val LightChatColors = SnikketChatColors(
    chatBackground = Color(0xFFE4F0FB),
    // Serene minimalist pastel gradient (clean backdrop for flat frosted glass)
    wallpaperColors = listOf(
        Color(0xFFDCECFB),
        Color(0xFFEAE6FA),
        Color(0xFFD8F0ED),
    ),
    outgoingBubble = SnikketBlue,
    outgoingOnBubble = Color(0xFFFFFFFF),
    outgoingMeta = Color(0xD9FFFFFF),
    incomingBubble = Color(0xFFFFFFFF),
    incomingBubbleBorder = Color(0x12000000),
    incomingOnBubble = Color(0xFF111318),
    incomingMeta = Color(0xFF6B7280),
    unreadBadge = SnikketBlue,
    unreadBadgeText = Color(0xFFFFFFFF),
    mutedBadge = Color(0xFF9CA3AF),
    onlineDot = OnlineGreen,
    awayDot = AwayAmber,
    busyDot = BusyRed,
    readCheck = OnlineGreen,
    datePillText = Color(0xFF4B5563),
    pinnedHighlight = Color(0xFFF5F8FD),
    replyBarAccent = SnikketBlue,
    encryptionSubtle = Color(0xFF16A34A),
    headerAccentText = SnikketBlueDeep,
    avatarPalette = SnikketAvatarGradients.map { it.first },
)

val DarkChatColors = SnikketChatColors(
    chatBackground = Color(0xFF0A0F1A),
    // Serene deep obsidian/indigo/teal midnight gradient
    wallpaperColors = listOf(
        Color(0xFF0A101E),
        Color(0xFF111124),
        Color(0xFF091720),
    ),
    outgoingBubble = Color(0xFF1A73E8),
    outgoingOnBubble = Color(0xFFFFFFFF),
    outgoingMeta = Color(0xCCFFFFFF),
    incomingBubble = Color(0xFF1D1F26),
    incomingBubbleBorder = Color(0x1CFFFFFF),
    incomingOnBubble = Color(0xFFF5F7FA),
    incomingMeta = Color(0xFF989EA8),
    unreadBadge = SnikketBlueDark,
    unreadBadgeText = Color(0xFFFFFFFF),
    mutedBadge = Color(0xFF4B5563),
    onlineDot = OnlineGreen,
    awayDot = AwayAmber,
    busyDot = BusyRed,
    readCheck = OnlineGreen,
    datePillText = Color(0xFFD1D5DB),
    pinnedHighlight = Color(0xFF101218),
    replyBarAccent = SnikketBlueDark,
    encryptionSubtle = OnlineGreen,
    headerAccentText = SnikketBlueDark,
    avatarPalette = SnikketAvatarGradients.map { it.first },
)

// Clean Flat Frosted Glass tokens (no 3D gloss, no multi-stop bevels)
val LightGlassColors = SnikketGlassColors(
    liveBlurFill = Color(0xB3FFFFFF),          // 70% frosted white over live blur
    fallbackFill = Color(0xEBFFFFFF),          // 92% fallback on API 26–30
    hairlineBorder = Color(0x14000000),        // 8% crisp uniform 0.5dp dark hairline
    activeTabFill = Color(0x10000000),         // 6% flat subtle pill on white glass dock
    ambientShadow = Color(0x14000000),         // Whisper-soft shadow
    darkOverlayLiveFill = Color(0x8F14161D),   // 56% smoked glass over live blur
    darkOverlayFallbackFill = Color(0xC714161D),
    darkOverlayBorder = Color(0x2EFFFFFF),     // 18% crisp white hairline
)

val DarkGlassColors = SnikketGlassColors(
    liveBlurFill = Color(0xA81C1C1E),          // 66% smoked obsidian over live blur
    fallbackFill = Color(0xE61C1C1E),          // 90% fallback on API 26–30
    hairlineBorder = Color(0x24FFFFFF),        // 14% crisp uniform 0.5dp white hairline
    activeTabFill = Color(0x22FFFFFF),         // 13% flat lighter pill on dark glass dock
    ambientShadow = Color.Transparent,         // Zero shadow in dark mode
    darkOverlayLiveFill = Color(0x8F14161D),
    darkOverlayFallbackFill = Color(0xC714161D),
    darkOverlayBorder = Color(0x2EFFFFFF),
)
