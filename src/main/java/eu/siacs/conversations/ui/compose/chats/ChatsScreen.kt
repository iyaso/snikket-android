package eu.siacs.conversations.ui.compose.chats

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.MarkChatRead
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.siacs.conversations.data.AccountUi
import eu.siacs.conversations.data.ChatListItemUi
import eu.siacs.conversations.data.DeliveryStatus
import eu.siacs.conversations.entities.Account
import eu.siacs.conversations.ui.compose.components.SnikketAvatar
import eu.siacs.conversations.ui.compose.theme.AwayAmber
import eu.siacs.conversations.ui.compose.theme.BusyRed
import eu.siacs.conversations.ui.compose.theme.OnlineGreen
import eu.siacs.conversations.ui.compose.theme.SnikketGlassIconButton
import eu.siacs.conversations.ui.compose.theme.SnikketGlassPill
import eu.siacs.conversations.ui.compose.theme.SnikketGlassTopBar
import eu.siacs.conversations.ui.compose.theme.SnikketPrimaryGlassButton
import eu.siacs.conversations.ui.compose.theme.SnikketSecondaryGlassButton
import eu.siacs.conversations.ui.compose.theme.SnikketTheme
import eu.siacs.conversations.ui.compose.theme.SnikketThemeDefaults
import eu.siacs.conversations.ui.compose.theme.rememberSnikketGlassBackdropState
import eu.siacs.conversations.ui.compose.theme.snikketGlassBackdropSource
import eu.siacs.conversations.ui.compose.theme.snikketGlassSurface
import kotlinx.coroutines.launch

@Composable
fun ChatsScreen(
    viewModel: ChatsViewModel,
    onChatClick: (String) -> Unit,
    onNewChatClick: () -> Unit,
    onGlobalSearchClick: () -> Unit,
    onInviteFriendClick: () -> Unit,
    bottomBarClearance: Dp = 0.dp,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    ChatsScreenContent(
        state = state,
        snackbarHostState = snackbarHostState,
        onChatClick = onChatClick,
        onNewChatClick = onNewChatClick,
        onGlobalSearchClick = onGlobalSearchClick,
        onInviteFriendClick = onInviteFriendClick,
        onFilterSelected = viewModel::setFilter,
        onArchiveChat = { chat ->
            viewModel.archiveChat(chat.uuid)
            scope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                val res = snackbarHostState.showSnackbar(
                    message = "Archived ${chat.title}",
                    actionLabel = "Undo",
                    duration = SnackbarDuration.Short,
                )
                if (res == SnackbarResult.ActionPerformed) {
                    viewModel.unarchiveChat(chat.uuid)
                }
            }
        },
        onTogglePin = viewModel::togglePin,
        onToggleMute = viewModel::toggleMute,
        onMarkRead = viewModel::markRead,
        bottomBarClearance = bottomBarClearance,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatsScreenContent(
    state: ChatsUiState,
    snackbarHostState: SnackbarHostState,
    onChatClick: (String) -> Unit,
    onNewChatClick: () -> Unit,
    onGlobalSearchClick: () -> Unit,
    onInviteFriendClick: () -> Unit,
    onFilterSelected: (ChatFilter) -> Unit,
    onArchiveChat: (ChatListItemUi) -> Unit,
    onTogglePin: (String) -> Unit,
    onToggleMute: (String) -> Unit,
    onMarkRead: (String) -> Unit,
    bottomBarClearance: Dp = 0.dp,
    modifier: Modifier = Modifier,
) {
    var contextMenuChat by remember { mutableStateOf<ChatListItemUi?>(null) }
    val listBackdrop = rememberSnikketGlassBackdropState()
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val isDark = SnikketThemeDefaults.isDarkTheme

    val showConnectionBanner = state.primaryAccount != null && !state.primaryAccount.isOnline

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
    ) {
        // Scrollable content captured as live AGSL blur/refraction source for floating top pills
        Box(
            modifier = Modifier
                .fillMaxSize()
                .snikketGlassBackdropSource(listBackdrop),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    top = topInset + 64.dp,
                    bottom = navBottomInset + bottomBarClearance + 20.dp,
                ),
            ) {
                // Sleek inline Search capsule bar (matches reference dark/light screenshots)
                item(key = "inline_search") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainer)
                                .clickable(onClick = onGlobalSearchClick)
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Search",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                // Connection status pill when connecting/offline
                if (showConnectionBanner) {
                    item(key = "connection_banner") {
                        val acct = state.primaryAccount
                        val statusLabel = when {
                            acct?.isConnecting == true -> "Connecting…"
                            acct?.status == Account.State.NO_INTERNET -> "Waiting for network…"
                            acct?.isError == true -> "Connection issue"
                            else -> "Offline"
                        }
                        val dotColor = when {
                            acct?.isConnecting == true -> AwayAmber
                            acct?.isError == true -> BusyRed
                            else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                        ) {
                            SnikketGlassPill(
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            ) {
                                if (acct?.isConnecting == true) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(dotColor),
                                    )
                                }
                                Text(
                                    text = statusLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                // Sleek animated underline folder tabs (matches Telegram iOS 26 screenshots)
                item(key = "folder_tabs") {
                    AnimatedVisibility(visible = state.chats.isNotEmpty() || state.selectedFilter != ChatFilter.ALL) {
                        SlidingFolderTabs(
                            selectedFilter = state.selectedFilter,
                            unreadCount = state.totalUnreadChats,
                            onSelect = onFilterSelected,
                        )
                    }
                }

                if (state.chats.isEmpty()) {
                    item(key = "empty_state") {
                        EmptyChatsState(
                            filter = state.selectedFilter,
                            isFiltered = state.selectedFilter != ChatFilter.ALL || state.searchQuery.isNotBlank(),
                            onNewChat = onNewChatClick,
                            onInviteFriend = onInviteFriendClick,
                        )
                    }
                } else {
                    items(
                        items = state.chats,
                        key = { it.uuid },
                    ) { chat ->
                        val dismissState = rememberSwipeToDismissBoxState(
                            confirmValueChange = { value ->
                                if (value == SwipeToDismissBoxValue.EndToStart) {
                                    onArchiveChat(chat)
                                    true
                                } else {
                                    false
                                }
                            },
                        )
                        SwipeToDismissBox(
                            state = dismissState,
                            enableDismissFromStartToEnd = false,
                            modifier = Modifier.animateItem(),
                            backgroundContent = {
                                val bgColor by animateColorAsState(
                                    targetValue = if (dismissState.targetValue == SwipeToDismissBoxValue.EndToStart) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                    label = "archive_bg",
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(bgColor)
                                        .padding(horizontal = 24.dp),
                                    contentAlignment = Alignment.CenterEnd,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = "Archive",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.Archive,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        )
                                    }
                                }
                            },
                        ) {
                            ChatRow(
                                chat = chat,
                                onClick = { onChatClick(chat.uuid) },
                                onLongClick = { contextMenuChat = chat },
                            )
                        }
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 82.dp, end = 16.dp),
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                        )
                    }
                }
            }
        }

        // Detached floating flat-glass header matching Chats surface canvas
        SnikketGlassTopBar(
            backdropState = listBackdrop,
            centerTitle = true,
            fadeColor = MaterialTheme.colorScheme.surface,
            navigationIcon = {
                SnikketGlassIconButton(
                    onClick = onInviteFriendClick,
                    backdropState = listBackdrop,
                    size = 42.dp,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.QrCode2,
                        contentDescription = "Invite a Friend",
                        modifier = Modifier.size(20.dp),
                    )
                }
            },
            title = {
                Text(
                    text = "Chats",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            },
            actions = {
                Row(
                    modifier = Modifier
                        .snikketGlassSurface(
                            shape = CircleShape,
                            backdropState = listBackdrop,
                            blurRadius = 18.dp,
                            shadowElevation = 2.dp,
                        )
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onGlobalSearchClick),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Search Messages",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onNewChatClick),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "New Chat",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            },
            modifier = Modifier.align(Alignment.TopCenter),
        )

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = bottomBarClearance + 4.dp),
        )
    }

    contextMenuChat?.let { chat ->
        ModalBottomSheet(
            onDismissRequest = { contextMenuChat = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            Column(modifier = Modifier.padding(bottom = 24.dp)) {
                Text(
                    text = chat.title,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 4.dp),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
                ListItem(
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    headlineContent = { Text(if (chat.isPinned) "Unpin chat" else "Pin to top") },
                    leadingContent = { Icon(Icons.Rounded.PushPin, contentDescription = null) },
                    modifier = Modifier.combinedClickable(onClick = {
                        onTogglePin(chat.uuid)
                        contextMenuChat = null
                    }),
                )
                ListItem(
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    headlineContent = { Text(if (chat.isMuted) "Unmute notifications" else "Mute notifications") },
                    leadingContent = {
                        Icon(
                            if (chat.isMuted) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                            contentDescription = null,
                        )
                    },
                    modifier = Modifier.combinedClickable(onClick = {
                        onToggleMute(chat.uuid)
                        contextMenuChat = null
                    }),
                )
                if (chat.unreadCount > 0) {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text("Mark as read") },
                        leadingContent = { Icon(Icons.Rounded.MarkChatRead, contentDescription = null) },
                        modifier = Modifier.combinedClickable(onClick = {
                            onMarkRead(chat.uuid)
                            contextMenuChat = null
                        }),
                    )
                }
                ListItem(
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    headlineContent = { Text("Archive chat") },
                    leadingContent = { Icon(Icons.Rounded.Archive, contentDescription = null) },
                    modifier = Modifier.combinedClickable(onClick = {
                        onArchiveChat(chat)
                        contextMenuChat = null
                    }),
                )
            }
        }
    }
}

@Composable
private fun SlidingFolderTabs(
    selectedFilter: ChatFilter,
    unreadCount: Int,
    onSelect: (ChatFilter) -> Unit,
) {
    val filters = ChatFilter.entries
    val selectedIdx = filters.indexOf(selectedFilter).coerceAtLeast(0)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        ) {
            val tabWidth = maxWidth / filters.size
            val indicatorOffset by animateDpAsState(
                targetValue = tabWidth * selectedIdx,
                animationSpec = spring(
                    dampingRatio = 0.78f,
                    stiffness = 420f,
                ),
                label = "folder_underline_offset",
            )

            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    filters.forEach { filter ->
                        val selected = filter == selectedFilter
                        val textColor by animateColorAsState(
                            targetValue = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            label = "folder_tab_color",
                        )
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = { onSelect(filter) },
                                )
                                .padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (filter == ChatFilter.ALL) "All Chats" else filter.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = textColor,
                            )
                            if (filter == ChatFilter.UNREAD && unreadCount > 0) {
                                Spacer(modifier = Modifier.width(5.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(
                                            if (selected) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f),
                                        )
                                        .padding(horizontal = 5.5.dp, vertical = 1.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = if (unreadCount > 99) "99+" else unreadCount.toString(),
                                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                }

                // Sliding spring underline indicator
                Box(
                    modifier = Modifier
                        .offset(x = indicatorOffset + tabWidth * 0.22f)
                        .width(tabWidth * 0.56f)
                        .height(2.5.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                )
            }
        }
        HorizontalDivider(
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatRow(
    chat: ChatListItemUi,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val chatColors = SnikketThemeDefaults.chatColors
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.985f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "chat_row_scale",
    )
    val rowBg = if (chat.isPinned) chatColors.pinnedHighlight else MaterialTheme.colorScheme.surface

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .scale(scale)
            .background(rowBg)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SnikketAvatar(
            name = chat.title,
            seed = chat.avatarSeed,
            size = 54.dp,
            isGroup = chat.isGroup,
            isOnline = chat.isOnline,
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (chat.isGroup) {
                        Icon(
                            imageVector = Icons.Rounded.Groups,
                            contentDescription = "Group",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                    }
                    Text(
                        text = chat.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (chat.isMuted) {
                        Spacer(modifier = Modifier.width(5.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeOff,
                            contentDescription = "Muted",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))

                if (chat.isOutgoingLast && !chat.hasDraft && !chat.isTyping) {
                    DeliveryTick(status = chat.deliveryStatus)
                    Spacer(modifier = Modifier.width(4.dp))
                }

                Text(
                    text = chat.formattedTime,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(modifier = Modifier.height(3.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val previewText = buildAnnotatedString {
                    when {
                        chat.isTyping -> {
                            withStyle(
                                SpanStyle(
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Medium,
                                    fontStyle = FontStyle.Italic,
                                ),
                            ) {
                                append("typing…")
                            }
                        }
                        chat.hasDraft -> {
                            withStyle(SpanStyle(color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Medium)) {
                                append("Draft: ")
                            }
                            append(chat.lastMessagePreview)
                        }
                        chat.lastMessageSender != null -> {
                            withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Medium)) {
                                append("${chat.lastMessageSender}: ")
                            }
                            append(chat.lastMessagePreview)
                        }
                        else -> append(chat.lastMessagePreview.ifBlank { "No messages yet" })
                    }
                }
                Text(
                    text = previewText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )

                Spacer(modifier = Modifier.width(8.dp))

                if (chat.isPinned) {
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = "Pinned",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                        modifier = Modifier.size(14.dp),
                    )
                    if (chat.unreadCount > 0) {
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                }

                if (chat.unreadCount > 0) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (chat.isMuted) chatColors.mutedBadge else chatColors.unreadBadge)
                            .padding(horizontal = 7.dp, vertical = 2.5.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (chat.unreadCount > 99) "99+" else chat.unreadCount.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            color = chatColors.unreadBadgeText,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DeliveryTick(status: DeliveryStatus) {
    when (status) {
        DeliveryStatus.SENDING -> Icon(
            imageVector = Icons.Rounded.Schedule,
            contentDescription = "Sending",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(14.dp),
        )
        DeliveryStatus.SENT -> Icon(
            imageVector = Icons.Rounded.Done,
            contentDescription = "Sent",
            tint = OnlineGreen,
            modifier = Modifier.size(16.dp),
        )
        DeliveryStatus.DELIVERED -> Icon(
            imageVector = Icons.Rounded.DoneAll,
            contentDescription = "Delivered",
            tint = OnlineGreen,
            modifier = Modifier.size(16.dp),
        )
        DeliveryStatus.READ -> Icon(
            imageVector = Icons.Rounded.DoneAll,
            contentDescription = "Read",
            tint = OnlineGreen,
            modifier = Modifier.size(16.dp),
        )
        DeliveryStatus.FAILED -> Icon(
            imageVector = Icons.Rounded.ErrorOutline,
            contentDescription = "Failed",
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(15.dp),
        )
        DeliveryStatus.RECEIVED -> Unit
    }
}

@Composable
private fun EmptyChatsState(
    filter: ChatFilter,
    isFiltered: Boolean,
    onNewChat: () -> Unit,
    onInviteFriend: () -> Unit,
) {
    val title = when (filter) {
        ChatFilter.ALL -> "No Conversations Yet"
        ChatFilter.UNREAD -> "All Caught Up"
        ChatFilter.GROUPS -> "No Group Chats"
    }
    val desc = when (filter) {
        ChatFilter.ALL -> "Start a conversation or invite a friend to join your server."
        ChatFilter.UNREAD -> "You have no unread messages."
        ChatFilter.GROUPS -> "Join a group chat or create one to see it here."
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 72.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(76.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (filter == ChatFilter.UNREAD) {
                    Icons.Rounded.CheckCircleOutline
                } else {
                    Icons.Rounded.ChatBubbleOutline
                },
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(34.dp),
            )
        }
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = desc,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (!isFiltered) {
            Spacer(modifier = Modifier.height(24.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SnikketPrimaryGlassButton(
                    onClick = onNewChat,
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("New Chat", style = MaterialTheme.typography.labelLarge)
                }
                SnikketSecondaryGlassButton(
                    onClick = onInviteFriend,
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.QrCode2,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Invite Friend", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ChatsScreenPreview() {
    SnikketTheme(darkTheme = true) {
        ChatsScreenContent(
            state = ChatsUiState(
                primaryAccount = AccountUi(
                    uuid = "1",
                    jid = "alex@chat.example.org",
                    username = "alex",
                    server = "chat.example.org",
                    displayName = "Alex Rivera",
                    status = Account.State.ONLINE,
                    isOnline = true,
                    isConnecting = false,
                    isError = false,
                    isEnabled = true,
                    shareableUri = "xmpp:alex@chat.example.org",
                    ownFingerprint = null,
                ),
                chats = listOf(
                    ChatListItemUi(
                        uuid = "c1",
                        title = "Maya Lin",
                        handle = "maya@chat.example.org",
                        lastMessagePreview = "Are we still on for coffee at 4?",
                        lastMessageSender = null,
                        lastMessageTime = System.currentTimeMillis(),
                        formattedTime = "14:22",
                        unreadCount = 2,
                        isMuted = false,
                        isPinned = true,
                        isGroup = false,
                        isOnline = true,
                        isTyping = false,
                        isOutgoingLast = false,
                        deliveryStatus = DeliveryStatus.RECEIVED,
                        hasDraft = false,
                        isEncrypted = true,
                        accountJid = "alex@chat.example.org",
                        contactJid = "maya@chat.example.org",
                        avatarSeed = "maya@chat.example.org",
                    ),
                ),
                totalUnreadChats = 1,
            ),
            snackbarHostState = remember { SnackbarHostState() },
            onChatClick = {},
            onNewChatClick = {},
            onGlobalSearchClick = {},
            onInviteFriendClick = {},
            onFilterSelected = {},
            onArchiveChat = {},
            onTogglePin = {},
            onToggleMute = {},
            onMarkRead = {},
        )
    }
}
