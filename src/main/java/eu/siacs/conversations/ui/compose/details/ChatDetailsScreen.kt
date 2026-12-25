package eu.siacs.conversations.ui.compose.details

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import eu.siacs.conversations.data.AppPreferencesStore
import eu.siacs.conversations.data.SnikketRepository
import eu.siacs.conversations.ui.compose.components.SnikketAvatar
import eu.siacs.conversations.ui.compose.theme.SnikketThemeDefaults
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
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

    val chatColors = SnikketThemeDefaults.chatColors
    val isGroup = chat?.isGroup == true
    val tabs = if (isGroup) listOf("Members", "Media") else listOf("Media")
    var selectedTab by remember(isGroup) { mutableIntStateOf(0) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(if (isGroup) "Group Info" else "Profile") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(bottom = 32.dp),
        ) {
            // Hero Header
            item(key = "hero") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    SnikketAvatar(
                        name = chat?.title ?: "Chat",
                        seed = chat?.avatarSeed ?: conversationUuid,
                        size = 88.dp,
                        isGroup = isGroup,
                        isOnline = chat?.isOnline == true,
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = chat?.title ?: "Conversation",
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = chat?.handle.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    // Subtle encryption reassurance pill
                    if (chat?.isEncrypted == true) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = chatColors.encryptionSubtle.copy(alpha = 0.14f),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = chatColors.encryptionSubtle,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "End-to-end encrypted",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = chatColors.encryptionSubtle,
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    // Quick Action Pills (Telegram style)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        if (!isGroup) {
                            QuickActionPill(
                                icon = Icons.Rounded.Call,
                                label = "Call",
                                onClick = { SnikketRepository.startCall(conversationUuid, video = false) },
                            )
                            QuickActionPill(
                                icon = Icons.Rounded.Videocam,
                                label = "Video",
                                onClick = { SnikketRepository.startCall(conversationUuid, video = true) },
                            )
                        }
                        QuickActionPill(
                            icon = if (chat?.isMuted == true) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                            label = if (chat?.isMuted == true) "Unmute" else "Mute",
                            onClick = { SnikketRepository.toggleMute(conversationUuid) },
                        )
                    }
                }
            }

            // Simple Management Actions
            item(key = "actions") {
                Column {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    ListItem(
                        headlineContent = { Text("Clear chat history") },
                        leadingContent = { Icon(Icons.Rounded.DeleteSweep, contentDescription = null) },
                        modifier = Modifier.clickable { SnikketRepository.clearHistory(conversationUuid) },
                    )
                    if (!isGroup) {
                        ListItem(
                            headlineContent = { Text("Block / Unblock contact") },
                            leadingContent = {
                                Icon(
                                    Icons.Rounded.Block,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            },
                            modifier = Modifier.clickable { SnikketRepository.blockOrUnblock(conversationUuid) },
                        )
                    }
                    // Opt-in Advanced encryption verification ONLY shown if user explicitly enabled Advanced mode
                    if (prefs.advancedModeEnabled && onOpenAdvancedKeys != null) {
                        ListItem(
                            headlineContent = { Text("Encryption details (Advanced)") },
                            supportingContent = { Text("Inspect OMEMO device keys") },
                            leadingContent = { Icon(Icons.Rounded.Security, contentDescription = null) },
                            modifier = Modifier.clickable(onClick = onOpenAdvancedKeys),
                        )
                    }
                    HorizontalDivider(modifier = Modifier.padding(top = 6.dp))
                }
            }

            // Tabs
            item(key = "tabs") {
                PrimaryTabRow(selectedTabIndex = selectedTab) {
                    tabs.forEachIndexed { idx, title ->
                        Tab(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            text = { Text(title, fontWeight = FontWeight.Medium) },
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
                            .padding(horizontal = 16.dp, vertical = 10.dp),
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
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            rowItems.forEach { item ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(8.dp))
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
                                                .size(32.dp)
                                                .clip(CircleShape)
                                                .background(Color.Black.copy(alpha = 0.5f)),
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
    }
}

@Composable
private fun QuickActionPill(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .width(86.dp),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
