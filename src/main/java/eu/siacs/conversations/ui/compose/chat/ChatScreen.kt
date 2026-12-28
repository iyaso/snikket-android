package eu.siacs.conversations.ui.compose.chat

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.siacs.conversations.data.ChatListItemUi
import eu.siacs.conversations.data.DeliveryStatus
import eu.siacs.conversations.data.MessageUi
import eu.siacs.conversations.data.ReactionGroupUi
import eu.siacs.conversations.ui.compose.theme.SnikketBlue
import eu.siacs.conversations.ui.compose.theme.SnikketChatWallpaper
import eu.siacs.conversations.ui.compose.theme.SnikketGlassCard
import eu.siacs.conversations.ui.compose.theme.SnikketGlassDropdownMenu
import eu.siacs.conversations.ui.compose.theme.SnikketGlassIconButton
import eu.siacs.conversations.ui.compose.theme.SnikketGlassMenuDivider
import eu.siacs.conversations.ui.compose.theme.SnikketGlassMenuItem
import eu.siacs.conversations.ui.compose.theme.SnikketTheme
import eu.siacs.conversations.ui.compose.theme.SnikketThemeDefaults
import eu.siacs.conversations.ui.compose.theme.rememberSnikketGlassBackdropState
import eu.siacs.conversations.ui.compose.theme.snikketGlassBackdropSource
import eu.siacs.conversations.ui.compose.theme.snikketGlassSurface

private val QuickReactions = listOf("👍", "❤️", "😂", "😮", "😢", "🙏")

@Composable
fun ChatScreen(
    viewModel: ChatViewModel,
    onBack: () -> Unit,
    onOpenDetails: (String) -> Unit,
    onOpenSearch: (String) -> Unit,
    onOpenMedia: (String, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri != null) viewModel.attachImage(uri)
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) viewModel.attachFile(uri)
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            viewModel.startVoiceRecording(context)
        } else {
            Toast.makeText(context, "Microphone permission is needed to record voice notes", Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(state.audioPlaybackError) {
        val err = state.audioPlaybackError
        if (err != null) {
            Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
            viewModel.clearAudioPlaybackError()
        }
    }

    ChatScreenContent(
        state = state,
        onBack = onBack,
        onOpenDetails = { onOpenDetails(state.conversationUuid) },
        onOpenSearch = { onOpenSearch(state.conversationUuid) },
        onMediaClick = { messageUuid -> onOpenMedia(state.conversationUuid, messageUuid) },
        onComposerTextChanged = viewModel::onComposerTextChanged,
        onSendMessage = viewModel::sendTextMessage,
        onRetryMessage = viewModel::retryMessage,
        onReply = viewModel::startReply,
        onEdit = viewModel::startEdit,
        onClearReplyOrEdit = viewModel::clearReplyOrEdit,
        onToggleReaction = viewModel::toggleReaction,
        onToggleAudio = viewModel::toggleAudioPlayback,
        onPickPhoto = {
            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
        },
        onPickFile = {
            filePicker.launch(arrayOf("*/*"))
        },
        onStartVoiceRecord = {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
            ) {
                viewModel.startVoiceRecording(context)
            } else {
                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        },
        onStopAndSendVoice = viewModel::stopAndSendVoiceRecording,
        onCancelVoice = viewModel::cancelVoiceRecording,
        onAudioCall = {
            if (!viewModel.startCall(video = false)) {
                Toast.makeText(context, "Unable to start call right now", Toast.LENGTH_SHORT).show()
            }
        },
        onVideoCall = {
            if (!viewModel.startCall(video = true)) {
                Toast.makeText(context, "Unable to start video call right now", Toast.LENGTH_SHORT).show()
            }
        },
        onToggleMute = viewModel::toggleMute,
        onClearHistory = viewModel::clearHistory,
        onArchiveChat = {
            viewModel.archiveChat()
            onBack()
        },
        onCopyMessage = { msg ->
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("Message", msg.body))
            Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
        },
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreenContent(
    state: ChatScreenUiState,
    onBack: () -> Unit,
    onOpenDetails: () -> Unit,
    onOpenSearch: () -> Unit,
    onMediaClick: (String) -> Unit,
    onComposerTextChanged: (String) -> Unit,
    onSendMessage: () -> Unit,
    onRetryMessage: (String) -> Unit,
    onReply: (MessageUi) -> Unit,
    onEdit: (MessageUi) -> Unit,
    onClearReplyOrEdit: () -> Unit,
    onToggleReaction: (String, String) -> Unit,
    onToggleAudio: (MessageUi) -> Unit,
    onPickPhoto: () -> Unit,
    onPickFile: () -> Unit,
    onStartVoiceRecord: () -> Unit,
    onStopAndSendVoice: () -> Unit,
    onCancelVoice: () -> Unit,
    onAudioCall: () -> Unit,
    onVideoCall: () -> Unit,
    onToggleMute: () -> Unit,
    onClearHistory: () -> Unit,
    onArchiveChat: () -> Unit,
    onCopyMessage: (MessageUi) -> Unit,
    modifier: Modifier = Modifier,
) {
    val chatColors = SnikketThemeDefaults.chatColors
    val chat = state.chat
    val listState = rememberLazyListState()
    val chatBackdrop = rememberSnikketGlassBackdropState()
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showAttachmentSheet by remember { mutableStateOf(false) }
    var selectedMessage by remember { mutableStateOf<MessageUi?>(null) }

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottomInset = WindowInsets.navigationBars.union(WindowInsets.ime).asPaddingValues().calculateBottomPadding()
    val hasBanner = state.replyingTo != null || state.editingMessage != null
    val composerClearance = bottomInset + if (hasBanner) 136.dp else 78.dp

    val reversedMessages = remember(state.messages) { state.messages.asReversed() }

    LaunchedEffect(state.messages.size) {
        if (state.messages.isNotEmpty() && listState.firstVisibleItemIndex <= 2) {
            listState.animateScrollToItem(0)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Live backdrop source: lush pastel/aurora wallpaper + scrolling messages
        Box(
            modifier = Modifier
                .fillMaxSize()
                .snikketGlassBackdropSource(chatBackdrop),
        ) {
            SnikketChatWallpaper()

            if (reversedMessages.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            top = statusTop + 72.dp,
                            bottom = composerClearance,
                            start = 32.dp,
                            end = 32.dp,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    SnikketGlassCard(
                        shape = RoundedCornerShape(24.dp),
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 22.dp),
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = chatColors.encryptionSubtle,
                                modifier = Modifier.size(26.dp),
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Say hello!",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Messages in this chat are end-to-end encrypted automatically.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    reverseLayout = true,
                    contentPadding = PaddingValues(
                        top = statusTop + 74.dp,
                        bottom = composerClearance,
                    ),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    itemsIndexed(
                        items = reversedMessages,
                        key = { _, item -> item.uuid },
                    ) { index, message ->
                        val olderMessage = reversedMessages.getOrNull(index + 1)
                        val showDateHeader = olderMessage == null || olderMessage.dateLabel != message.dateLabel

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateItem(),
                        ) {
                            if (showDateHeader) {
                                DateHeaderPill(label = message.dateLabel)
                            }
                            val isPlaying = state.playingAudioUuid == message.uuid
                            MessageBubbleItem(
                                message = message,
                                isGroup = chat?.isGroup == true,
                                isPlayingAudio = isPlaying,
                                audioPositionMs = if (isPlaying) state.playingAudioPositionMs else 0L,
                                audioDurationOverrideMs = if (isPlaying) state.playingAudioDurationMs else 0L,
                                onReply = { onReply(message) },
                                onLongPress = { selectedMessage = message },
                                onToggleReaction = { emoji -> onToggleReaction(message.uuid, emoji) },
                                onMediaClick = onMediaClick,
                                onAudioToggle = { onToggleAudio(message) },
                                onRetryFailed = { onRetryMessage(message.uuid) },
                            )
                        }
                    }
                }
            }
        }

        // Detached Floating Frosted Glass Top Bar — Row layout guarantees zero overlap on any screen width
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Left: Floating circular glass Back button
            SnikketGlassIconButton(
                onClick = onBack,
                size = 42.dp,
                backdropState = chatBackdrop,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp),
                )
            }

            // Center: Flexible slot holding the frosted glass Contact + Status Pill (never overlaps right actions)
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(min = 96.dp)
                        .snikketGlassSurface(
                            shape = CircleShape,
                            backdropState = chatBackdrop,
                            blurRadius = 20.dp,
                            shadowElevation = 3.dp,
                        )
                        .clickable(onClick = onOpenDetails)
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = chat?.title ?: "Conversation",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val subtitle = when {
                        chat?.isTyping == true -> "typing…"
                        chat?.isGroup == true -> "Group"
                        chat?.isOnline == true -> "online"
                        else -> "encrypted"
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (chat?.isTyping == true || chat?.isOnline == true) {
                            chatColors.headerAccentText
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Right: Floating Flat Frosted Glass Action Pill (Calls + Menu)
            if (chat?.isGroup == true) {
                SnikketGlassIconButton(
                    onClick = { showOverflowMenu = true },
                    size = 42.dp,
                    backdropState = chatBackdrop,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "More options",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .snikketGlassSurface(
                            shape = CircleShape,
                            backdropState = chatBackdrop,
                            blurRadius = 20.dp,
                            shadowElevation = 3.dp,
                        )
                        .padding(horizontal = 3.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onAudioCall),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Call,
                            contentDescription = "Voice call",
                            tint = chatColors.headerAccentText,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onVideoCall),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Videocam,
                            contentDescription = "Video call",
                            tint = chatColors.headerAccentText,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .clickable { showOverflowMenu = true },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "More options",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        // Detached Floating Liquid Glass Capsule Composer
        ChatComposerBar(
            text = state.composerText,
            replyingTo = state.replyingTo,
            editingMessage = state.editingMessage,
            isRecordingVoice = state.isRecordingVoice,
            recordingSeconds = state.recordingSeconds,
            backdropState = chatBackdrop,
            onTextChange = onComposerTextChanged,
            onClearReplyOrEdit = onClearReplyOrEdit,
            onAttachClick = { showAttachmentSheet = true },
            onSendClick = onSendMessage,
            onStartVoiceRecord = onStartVoiceRecord,
            onStopAndSendVoice = onStopAndSendVoice,
            onCancelVoice = onCancelVoice,
            modifier = Modifier.align(Alignment.BottomCenter),
        )

        // Modern Frosted Glass Overflow Menu with live GPU backdrop blur
        SnikketGlassDropdownMenu(
            expanded = showOverflowMenu,
            onDismissRequest = { showOverflowMenu = false },
            backdropState = chatBackdrop,
        ) {
            SnikketGlassMenuItem(
                text = "Search",
                icon = Icons.Rounded.Search,
                onClick = {
                    showOverflowMenu = false
                    onOpenSearch()
                },
            )
            SnikketGlassMenuItem(
                text = if (chat?.isMuted == true) "Unmute" else "Mute",
                icon = if (chat?.isMuted == true) {
                    Icons.AutoMirrored.Rounded.VolumeUp
                } else {
                    Icons.AutoMirrored.Rounded.VolumeOff
                },
                onClick = {
                    showOverflowMenu = false
                    onToggleMute()
                },
            )
            SnikketGlassMenuItem(
                text = "Profile & shared media",
                icon = Icons.Rounded.PhotoLibrary,
                onClick = {
                    showOverflowMenu = false
                    onOpenDetails()
                },
            )
            SnikketGlassMenuDivider()
            SnikketGlassMenuItem(
                text = "Archive chat",
                icon = Icons.Rounded.Archive,
                onClick = {
                    showOverflowMenu = false
                    onArchiveChat()
                },
            )
            SnikketGlassMenuItem(
                text = "Clear history",
                icon = Icons.Rounded.DeleteSweep,
                isDestructive = true,
                onClick = {
                    showOverflowMenu = false
                    onClearHistory()
                },
            )
        }
    }

    if (showAttachmentSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAttachmentSheet = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
            ) {
                Text(
                    text = "Share",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(bottom = 18.dp),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    AttachmentOptionButton(
                        icon = Icons.Rounded.Image,
                        label = "Photo or Video",
                        tint = SnikketBlue,
                        onClick = {
                            showAttachmentSheet = false
                            onPickPhoto()
                        },
                    )
                    AttachmentOptionButton(
                        icon = Icons.Rounded.Folder,
                        label = "File",
                        tint = Color(0xFF9E5CEB),
                        onClick = {
                            showAttachmentSheet = false
                            onPickFile()
                        },
                    )
                }
            }
        }
    }

    selectedMessage?.let { msg ->
        ModalBottomSheet(
            onDismissRequest = { selectedMessage = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    QuickReactions.forEach { emoji ->
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .snikketGlassSurface(shape = CircleShape, shadowElevation = 0.dp)
                                .clickable {
                                    onToggleReaction(msg.uuid, emoji)
                                    selectedMessage = null
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(text = emoji, fontSize = 22.sp)
                        }
                    }
                }
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 8.dp),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
                if (msg.deliveryStatus == DeliveryStatus.FAILED) {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text("Retry sending") },
                        leadingContent = { Icon(Icons.Rounded.Refresh, contentDescription = null) },
                        modifier = Modifier.clickable {
                            onRetryMessage(msg.uuid)
                            selectedMessage = null
                        },
                    )
                }
                ListItem(
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    headlineContent = { Text("Reply") },
                    leadingContent = { Icon(Icons.AutoMirrored.Rounded.Reply, contentDescription = null) },
                    modifier = Modifier.clickable {
                        onReply(msg)
                        selectedMessage = null
                    },
                )
                if (msg.body.isNotBlank()) {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text("Copy text") },
                        leadingContent = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) },
                        modifier = Modifier.clickable {
                            onCopyMessage(msg)
                            selectedMessage = null
                        },
                    )
                }
                if (msg.isOutgoing && !msg.isImage && !msg.isVideo && !msg.isAudio) {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text("Edit message") },
                        leadingContent = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                        modifier = Modifier.clickable {
                            onEdit(msg)
                            selectedMessage = null
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun AttachmentOptionButton(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(58.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(28.dp),
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ChatScreenPreviewLight() {
    SnikketTheme(darkTheme = false) {
        ChatScreenContent(
            state = ChatScreenUiState(
                conversationUuid = "c1",
                chat = ChatListItemUi(
                    uuid = "c1",
                    title = "Maya Lin",
                    handle = "maya@chat.example.org",
                    lastMessagePreview = "",
                    lastMessageSender = null,
                    lastMessageTime = 0L,
                    formattedTime = "",
                    unreadCount = 0,
                    isMuted = false,
                    isPinned = false,
                    isGroup = false,
                    isOnline = true,
                    isTyping = false,
                    isOutgoingLast = true,
                    deliveryStatus = DeliveryStatus.READ,
                    hasDraft = false,
                    isEncrypted = true,
                    accountJid = "alex@chat.example.org",
                    contactJid = "maya@chat.example.org",
                    avatarSeed = "maya@chat.example.org",
                ),
                messages = listOf(
                    MessageUi(
                        uuid = "m1",
                        body = "Haha, deal! I'll keep a few just for you!",
                        senderName = "Maya Lin",
                        senderJid = "maya@chat.example.org",
                        isOutgoing = false,
                        timestamp = 1L,
                        formattedTime = "11:42",
                        dateLabel = "Today",
                        deliveryStatus = DeliveryStatus.RECEIVED,
                        isEdited = false,
                        isDeleted = false,
                        isEncrypted = true,
                        isStatusMessage = false,
                        isCallEvent = false,
                        isImage = false,
                        isVideo = false,
                        isAudio = false,
                        isFile = false,
                        mimeType = null,
                        filePath = null,
                        fileSize = 0L,
                        audioDurationMs = 0L,
                        quotedAuthor = null,
                        quotedBody = null,
                        reactions = listOf(ReactionGroupUi("❤️", 1, true)),
                        groupedWithPrev = false,
                        groupedWithNext = false,
                        errorMessage = null,
                    ),
                    MessageUi(
                        uuid = "m2",
                        body = "You're the best!",
                        senderName = "You",
                        senderJid = null,
                        isOutgoing = true,
                        timestamp = 2L,
                        formattedTime = "11:43",
                        dateLabel = "Today",
                        deliveryStatus = DeliveryStatus.READ,
                        isEdited = false,
                        isDeleted = false,
                        isEncrypted = true,
                        isStatusMessage = false,
                        isCallEvent = false,
                        isImage = false,
                        isVideo = false,
                        isAudio = false,
                        isFile = false,
                        mimeType = null,
                        filePath = null,
                        fileSize = 0L,
                        audioDurationMs = 0L,
                        quotedAuthor = null,
                        quotedBody = null,
                        reactions = emptyList(),
                        groupedWithPrev = false,
                        groupedWithNext = false,
                        errorMessage = null,
                    ),
                ),
            ),
            onBack = {},
            onOpenDetails = {},
            onOpenSearch = {},
            onMediaClick = {},
            onComposerTextChanged = {},
            onSendMessage = {},
            onRetryMessage = {},
            onReply = {},
            onEdit = {},
            onClearReplyOrEdit = {},
            onToggleReaction = { _, _ -> },
            onToggleAudio = {},
            onPickPhoto = {},
            onPickFile = {},
            onStartVoiceRecord = {},
            onStopAndSendVoice = {},
            onCancelVoice = {},
            onAudioCall = {},
            onVideoCall = {},
            onToggleMute = {},
            onClearHistory = {},
            onArchiveChat = {},
            onCopyMessage = {},
        )
    }
}
