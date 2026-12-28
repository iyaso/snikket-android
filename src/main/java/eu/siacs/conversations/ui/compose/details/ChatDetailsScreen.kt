package eu.siacs.conversations.ui.compose.details

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import eu.siacs.conversations.data.AppPreferencesStore
import eu.siacs.conversations.data.SnikketRepository
import eu.siacs.conversations.ui.compose.components.SnikketAvatar
import eu.siacs.conversations.ui.compose.components.avatarGradientIndex
import eu.siacs.conversations.ui.compose.theme.OnlineGreen
import eu.siacs.conversations.ui.compose.theme.SnikketAvatarGradients
import eu.siacs.conversations.ui.compose.theme.SnikketGlassBackdropState
import eu.siacs.conversations.ui.compose.theme.SnikketGlassIconButton
import eu.siacs.conversations.ui.compose.theme.SnikketGroupedCard
import eu.siacs.conversations.ui.compose.theme.SnikketThemeDefaults
import eu.siacs.conversations.ui.compose.theme.SystemBarsAppearanceEffect
import eu.siacs.conversations.ui.compose.theme.rememberSnikketGlassBackdropState
import eu.siacs.conversations.ui.compose.theme.snikketGlassBackdropSource
import eu.siacs.conversations.ui.compose.theme.snikketGlassSurface
import java.io.File

@Composable
fun ChatDetailsScreen(
    conversationUuid: String,
    onBack: () -> Unit,
    onOpenMedia: (String, String) -> Unit,
    onOpenAdvancedKeys: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val chat by SnikketRepository.observeConversation(conversationUuid)
        .collectAsStateWithLifecycle(initialValue = null)
    val members by SnikketRepository.observeGroupMembers(conversationUuid)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val media by SnikketRepository.observeSharedMedia(conversationUuid)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val prefs by AppPreferencesStore.state.collectAsStateWithLifecycle()

    val isGroup = chat?.isGroup == true
    val tabs = if (isGroup) listOf("Members", "Media") else listOf("Media")
    var selectedTab by remember(isGroup) { mutableIntStateOf(0) }
    val isDark = SnikketThemeDefaults.isDarkTheme
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    // Status bar icons stay crisp white over the full-bleed colored hero, restoring on pop
    SystemBarsAppearanceEffect(
        lightStatusBars = false,
        lightNavigationBars = !isDark,
    )

    val seed = chat?.avatarSeed ?: conversationUuid
    val heroPair = remember(seed) { SnikketAvatarGradients[avatarGradientIndex(seed)] }
    val heroBackdrop = rememberSnikketGlassBackdropState()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = navBottom + 32.dp),
        ) {
            // Full-bleed Atmospheric Hero Header (matching right Light & center Dark screenshots!)
            item(key = "hero") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(352.dp),
                ) {
                    // Live backdrop source inside hero for circular glass quick-action pills
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .snikketGlassBackdropSource(heroBackdrop)
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        heroPair.first,
                                        heroPair.second,
                                    ),
                                    start = Offset(0f, 0f),
                                    end = Offset(600f, 1050f),
                                ),
                            ),
                    ) {
                        // Subtle atmospheric light bloom
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.radialGradient(
                                        colors = listOf(
                                            Color.White.copy(alpha = 0.24f),
                                            Color.Transparent,
                                        ),
                                        center = Offset(520f, 240f),
                                        radius = 650f,
                                    ),
                                ),
                        )

                        // Centered large avatar
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .statusBarsPadding()
                                .padding(top = 40.dp),
                        ) {
                            SnikketAvatar(
                                name = chat?.title ?: "Chat",
                                seed = seed,
                                size = 104.dp,
                                isGroup = isGroup,
                                isOnline = chat?.isOnline == true,
                            )
                        }

                        // Soft bottom vignette for crisp white typography
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .height(180.dp)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.50f)),
                                    ),
                                ),
                        )
                    }

                    // Bottom hero content: Left-aligned Name + Status + Circular Frosted Glass Action Row
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 18.dp),
                    ) {
                        Text(
                            text = chat?.title ?: "Conversation",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        val statusLabel = when {
                            isGroup -> "${members.size} members"
                            chat?.isOnline == true -> "online"
                            else -> "encrypted conversation"
                        }
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.82f),
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        // Circular frosted dark-glass quick-action pills (matching reference screenshots!)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            if (!isGroup) {
                                HeroGlassActionButton(
                                    icon = Icons.Rounded.Call,
                                    label = "call",
                                    backdropState = heroBackdrop,
                                    onClick = { SnikketRepository.startCall(conversationUuid, video = false) },
                                )
                                HeroGlassActionButton(
                                    icon = Icons.Rounded.Videocam,
                                    label = "video",
                                    backdropState = heroBackdrop,
                                    onClick = { SnikketRepository.startCall(conversationUuid, video = true) },
                                )
                            }
                            HeroGlassActionButton(
                                icon = if (chat?.isMuted == true) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                                label = if (chat?.isMuted == true) "unmute" else "mute",
                                backdropState = heroBackdrop,
                                onClick = { SnikketRepository.toggleMute(conversationUuid) },
                            )
                            HeroGlassActionButton(
                                icon = Icons.Rounded.DeleteSweep,
                                label = "clear",
                                backdropState = heroBackdrop,
                                onClick = { SnikketRepository.clearHistory(conversationUuid) },
                            )
                        }
                    }
                }
            }

            // Rounded Inset-Grouped Info Card (matching reference mobile/username card)
            item(key = "info_card") {
                SnikketGroupedCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    if (!chat?.handle.isNullOrBlank()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 14.dp),
                        ) {
                            Text(
                                text = "address",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = chat?.handle.orEmpty(),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 18.dp),
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant,
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(OnlineGreen.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = OnlineGreen,
                                modifier = Modifier.size(17.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "End-to-end encrypted",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Messages and calls are secured automatically",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    if (!isGroup) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 18.dp),
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { SnikketRepository.blockOrUnblock(conversationUuid) }
                                .padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.error.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Block,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(17.dp),
                                )
                            }
                            Text(
                                text = "Block / Unblock contact",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }

                    if (prefs.advancedModeEnabled && onOpenAdvancedKeys != null) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 18.dp),
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onOpenAdvancedKeys)
                                .padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Security,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Column {
                                Text(
                                    text = "Encryption details (Advanced)",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "Inspect OMEMO device keys",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            // Sleek sliding underline tabs (Members / Media)
            item(key = "tabs") {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                ) {
                    val tabWidth = maxWidth / tabs.size
                    val underlineOffset by animateDpAsState(
                        targetValue = tabWidth * selectedTab,
                        animationSpec = spring(dampingRatio = 0.8f, stiffness = 420f),
                        label = "profile_tab_offset",
                    )
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            tabs.forEachIndexed { idx, title ->
                                val active = selectedTab == idx
                                val color by animateColorAsState(
                                    targetValue = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    label = "profile_tab_color",
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null,
                                            onClick = { selectedTab = idx },
                                        )
                                        .padding(vertical = 12.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                        color = color,
                                    )
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .offset(x = underlineOffset + tabWidth * 0.25f)
                                .width(tabWidth * 0.5f)
                                .height(2.5.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                        )
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant,
                        )
                    }
                }
            }

            val showingMembers = isGroup && selectedTab == 0
            if (showingMembers) {
                items(members, key = { it.nick + (it.jid ?: "") }) { member ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SnikketAvatar(
                            name = member.nick,
                            seed = member.jid ?: member.nick,
                            size = 42.dp,
                            isOnline = member.isOnline,
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (member.isSelf) "${member.nick} (You)" else member.nick,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            if (member.jid != null) {
                                Text(
                                    text = member.jid,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Text(
                            text = member.roleLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            } else {
                val visualMedia = media.filter { !it.isAudio }
                if (visualMedia.isEmpty()) {
                    item(key = "no_media") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(36.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "No shared photos or videos yet",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    val rows = visualMedia.chunked(3)
                    items(rows.size) { rowIdx ->
                        val rowItems = rows[rowIdx]
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 2.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            rowItems.forEach { item ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                        .clickable { onOpenMedia(conversationUuid, item.messageUuid) },
                                ) {
                                    AsyncImage(
                                        model = File(item.filePath),
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.matchParentSize(),
                                    )
                                    if (item.isVideo) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.Center)
                                                .size(34.dp)
                                                .snikketGlassSurface(shape = CircleShape, forceDark = true),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.PlayArrow,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                    }
                                }
                            }
                            repeat(3 - rowItems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // Floating Circular Glass Back Button hovering over top-left of hero
        SnikketGlassIconButton(
            onClick = onBack,
            forceDark = true,
            size = 44.dp,
            backdropState = heroBackdrop,
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                tint = Color.White,
                modifier = Modifier.size(21.dp),
            )
        }
    }
}

@Composable
private fun HeroGlassActionButton(
    icon: ImageVector,
    label: String,
    backdropState: SnikketGlassBackdropState,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        SnikketGlassIconButton(
            onClick = onClick,
            forceDark = true,
            size = 50.dp,
            backdropState = backdropState,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier.size(22.dp),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.90f),
        )
    }
}
