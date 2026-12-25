package eu.siacs.conversations.ui.compose.chats

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MarkChatRead
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.siacs.conversations.data.AccountUi
import eu.siacs.conversations.data.ChatListItemUi
import eu.siacs.conversations.data.DeliveryStatus
import eu.siacs.conversations.entities.Account
import eu.siacs.conversations.ui.compose.components.SnikketAvatar
import eu.siacs.conversations.ui.compose.theme.SnikketTheme
import eu.siacs.conversations.ui.compose.theme.SnikketThemeDefaults
import kotlinx.coroutines.launch

@Composable
fun ChatsScreen(
    viewModel: ChatsViewModel,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onChatClick: (String) -> Unit,
    onNewChatClick: () -> Unit,
    onGlobalSearchClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onInviteFriendClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    ChatsScreenContent(
        state = state,
        isDarkTheme = isDarkTheme,
        snackbarHostState = snackbarHostState,
        onToggleTheme = onToggleTheme,
        onChatClick = onChatClick,
        onNewChatClick = onNewChatClick,
        onGlobalSearchClick = onGlobalSearchClick,
        onSettingsClick = onSettingsClick,
        onInviteFriendClick = onInviteFriendClick,
        onFilterSelected = viewModel::setFilter,
        onSearchActiveChanged = viewModel::setSearchActive,
        onSearchQueryChanged = viewModel::onSearchQueryChanged,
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
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatsScreenContent(
    state: ChatsUiState,
    isDarkTheme: Boolean,
    snackbarHostState: SnackbarHostState,
    onToggleTheme: () -> Unit,
    onChatClick: (String) -> Unit,
    onNewChatClick: () -> Unit,
    onGlobalSearchClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onInviteFriendClick: () -> Unit,
    onFilterSelected: (ChatFilter) -> Unit,
    onSearchActiveChanged: (Boolean) -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onArchiveChat: (ChatListItemUi) -> Unit,
    onTogglePin: (String) -> Unit,
    onToggleMute: (String) -> Unit,
    onMarkRead: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var contextMenuChat by remember { mutableStateOf<ChatListItemUi?>(null) }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            TelegramStyleDrawer(
                account = state.primaryAccount,
                isDarkTheme = isDarkTheme,
                onToggleTheme = onToggleTheme,
                onNewChat = {
                    scope.launch { drawerState.close() }
                    onNewChatClick()
                },
                onInviteFriend = {
                    scope.launch { drawerState.close() }
                    onInviteFriendClick()
                },
                onSettings = {
                    scope.launch { drawerState.close() }
                    onSettingsClick()
                },
            )
        },
        modifier = modifier,
    ) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            containerColor = MaterialTheme.colorScheme.surface,
            topBar = {
                if (state.isSearchActive) {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                        ),
                        navigationIcon = {
                            IconButton(onClick = { onSearchActiveChanged(false) }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Close search")
                            }
                        },
                        title = {
                            TextField(
                                value = state.searchQuery,
                                onValueChange = onSearchQueryChanged,
                                placeholder = { Text("Filter chats…") },
                                singleLine = true,
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent,
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent,
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        },
                    )
                } else {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                        ),
                        navigationIcon = {
                            IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                Icon(Icons.Rounded.Menu, contentDescription = "Open menu")
                            }
                        },
                        title = {
                            val titleText = when {
                                state.primaryAccount?.isConnecting == true -> "Connecting…"
                                state.primaryAccount?.status == Account.State.NO_INTERNET -> "Waiting for network…"
                                else -> "Snikket"
                            }
                            Text(
                                text = titleText,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                            )
                        },
                        actions = {
                            IconButton(onClick = onGlobalSearchClick) {
                                Icon(Icons.Rounded.Search, contentDescription = "Search messages")
                            }
                        },
                    )
                }
            },
            floatingActionButton = {
                FloatingActionButton(
                    onClick = onNewChatClick,
                    shape = CircleShape,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = "New message")
                }
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                // Quick filter chips (Telegram folders feel)
                AnimatedVisibility(visible = state.chats.isNotEmpty() || state.selectedFilter != ChatFilter.ALL) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(ChatFilter.entries) { filter ->
                            val label = if (filter == ChatFilter.UNREAD && state.totalUnreadChats > 0) {
                                "${filter.label} (${state.totalUnreadChats})"
                            } else {
                                filter.label
                            }
                            FilterChip(
                                selected = state.selectedFilter == filter,
                                onClick = { onFilterSelected(filter) },
                                label = { Text(label) },
                                shape = RoundedCornerShape(50),
                            )
                        }
                    }
                }

                if (state.chats.isEmpty()) {
                    EmptyChatsState(
                        isFiltered = state.selectedFilter != ChatFilter.ALL || state.searchQuery.isNotBlank(),
                        onNewChat = onNewChatClick,
                        onInviteFriend = onInviteFriendClick,
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 92.dp),
                    ) {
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
                                modifier = Modifier.padding(start = 82.dp),
                                thickness = 0.5.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                            )
                        }
                    }
                }
            }
        }
    }

    contextMenuChat?.let { chat ->
        ModalBottomSheet(onDismissRequest = { contextMenuChat = null }) {
            Column(modifier = Modifier.padding(bottom = 24.dp)) {
                Text(
                    text = chat.title,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                ListItem(
                    headlineContent = { Text(if (chat.isPinned) "Unpin chat" else "Pin to top") },
                    leadingContent = { Icon(Icons.Rounded.PushPin, contentDescription = null) },
                    modifier = Modifier.combinedClickable(onClick = {
                        onTogglePin(chat.uuid)
                        contextMenuChat = null
                    }),
                )
                ListItem(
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
                        headlineContent = { Text("Mark as read") },
                        leadingContent = { Icon(Icons.Rounded.MarkChatRead, contentDescription = null) },
                        modifier = Modifier.combinedClickable(onClick = {
                            onMarkRead(chat.uuid)
                            contextMenuChat = null
                        }),
                    )
                }
                ListItem(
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatRow(
    chat: ChatListItemUi,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val chatColors = SnikketThemeDefaults.chatColors
    val rowBg = if (chat.isPinned) chatColors.pinnedHighlight else MaterialTheme.colorScheme.surface

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBg)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SnikketAvatar(
            name = chat.title,
            seed = chat.avatarSeed,
            size = 54.dp,
            isGroup = chat.isGroup,
            isOnline = chat.isOnline,
        )

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = chat.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (chat.isMuted) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeOff,
                            contentDescription = "Muted",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.size(15.dp),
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
                    style = MaterialTheme.typography.bodySmall,
                    color = if (chat.unreadCount > 0) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val previewText = buildAnnotatedString {
                    when {
                        chat.isTyping -> {
                            withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium)) {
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
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )

                Spacer(modifier = Modifier.width(8.dp))

                if (chat.unreadCount > 0) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (chat.isMuted) chatColors.mutedBadge else chatColors.unreadBadge)
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (chat.unreadCount > 99) "99+" else chat.unreadCount.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            color = chatColors.unreadBadgeText,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                } else if (chat.isPinned) {
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = "Pinned",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun DeliveryTick(status: DeliveryStatus) {
    val chatColors = SnikketThemeDefaults.chatColors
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
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
        )
        DeliveryStatus.DELIVERED -> Icon(
            imageVector = Icons.Rounded.DoneAll,
            contentDescription = "Delivered",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
        )
        DeliveryStatus.READ -> Icon(
            imageVector = Icons.Rounded.DoneAll,
            contentDescription = "Read",
            tint = chatColors.readCheck,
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
private fun TelegramStyleDrawer(
    account: AccountUi?,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onNewChat: () -> Unit,
    onInviteFriend: () -> Unit,
    onSettings: () -> Unit,
) {
    ModalDrawerSheet(
        drawerContainerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.width(304.dp),
    ) {
        // Profile Header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                .padding(horizontal = 20.dp, vertical = 24.dp),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    SnikketAvatar(
                        name = account?.displayName ?: "You",
                        seed = account?.jid ?: "me",
                        size = 60.dp,
                        isOnline = account?.isOnline == true,
                    )
                    IconButton(onClick = onToggleTheme) {
                        Icon(
                            imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = "Toggle theme",
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = account?.displayName ?: "Snikket",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (account != null) {
                    Text(
                        text = "@${account.username} · ${account.server}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        NavigationDrawerItem(
            label = { Text("New Chat / Group") },
            icon = { Icon(Icons.Rounded.GroupAdd, contentDescription = null) },
            selected = false,
            onClick = onNewChat,
            modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
        )
        NavigationDrawerItem(
            label = { Text("Invite a Friend") },
            icon = { Icon(Icons.Rounded.QrCode2, contentDescription = null) },
            selected = false,
            onClick = onInviteFriend,
            modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
        )
        NavigationDrawerItem(
            label = { Text("Settings") },
            icon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
            selected = false,
            onClick = onSettings,
            modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
        )
    }
}

@Composable
private fun EmptyChatsState(
    isFiltered: Boolean,
    onNewChat: () -> Unit,
    onInviteFriend: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
            modifier = Modifier.size(84.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.PersonAdd,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(38.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = if (isFiltered) "No matching chats" else "Start a conversation",
            style = MaterialTheme.typography.titleLarge,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = if (isFiltered) {
                "Try switching tabs or searching with a different keyword."
            } else {
                "Message friends privately or create a group. Everything is encrypted automatically."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp),
        )
        if (!isFiltered) {
            Spacer(modifier = Modifier.height(24.dp))
            Button(
                onClick = onNewChat,
                shape = RoundedCornerShape(14.dp),
            ) {
                Text("Start New Chat")
            }
            Spacer(modifier = Modifier.height(10.dp))
            FilledTonalButton(
                onClick = onInviteFriend,
                shape = RoundedCornerShape(14.dp),
            ) {
                Text("Invite a Friend")
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ChatsScreenPreview() {
    SnikketTheme(darkTheme = false) {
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
                        avatarSeed = "maya",
                    ),
                    ChatListItemUi(
                        uuid = "c2",
                        title = "Family Group",
                        handle = "family@groups.chat.example.org",
                        lastMessagePreview = "Just shared the weekend photos!",
                        lastMessageSender = "Sam",
                        lastMessageTime = System.currentTimeMillis(),
                        formattedTime = "12:05",
                        unreadCount = 0,
                        isMuted = true,
                        isPinned = false,
                        isGroup = true,
                        isOnline = true,
                        isTyping = false,
                        isOutgoingLast = false,
                        deliveryStatus = DeliveryStatus.RECEIVED,
                        hasDraft = false,
                        isEncrypted = true,
                        accountJid = "alex@chat.example.org",
                        contactJid = "family@groups.chat.example.org",
                        avatarSeed = "family",
                    ),
                    ChatListItemUi(
                        uuid = "c3",
                        title = "Jordan",
                        handle = "jordan@chat.example.org",
                        lastMessagePreview = "Sounds good, see you soon!",
                        lastMessageSender = null,
                        lastMessageTime = System.currentTimeMillis(),
                        formattedTime = "Yesterday",
                        unreadCount = 0,
                        isMuted = false,
                        isPinned = false,
                        isGroup = false,
                        isOnline = false,
                        isTyping = false,
                        isOutgoingLast = true,
                        deliveryStatus = DeliveryStatus.READ,
                        hasDraft = false,
                        isEncrypted = true,
                        accountJid = "alex@chat.example.org",
                        contactJid = "jordan@chat.example.org",
                        avatarSeed = "jordan",
                    ),
                ),
                totalUnreadChats = 1,
            ),
            isDarkTheme = false,
            snackbarHostState = remember { SnackbarHostState() },
            onToggleTheme = {},
            onChatClick = {},
            onNewChatClick = {},
            onGlobalSearchClick = {},
            onSettingsClick = {},
            onInviteFriendClick = {},
            onFilterSelected = {},
            onSearchActiveChanged = {},
            onSearchQueryChanged = {},
            onArchiveChat = {},
            onTogglePin = {},
            onToggleMute = {},
            onMarkRead = {},
        )
    }
}
