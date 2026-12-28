package eu.siacs.conversations.ui.compose

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.siacs.conversations.ui.compose.chats.ChatsScreen
import eu.siacs.conversations.ui.compose.chats.ChatsViewModel
import eu.siacs.conversations.ui.compose.contacts.ContactsTabScreen
import eu.siacs.conversations.ui.compose.settings.SettingsScreen
import eu.siacs.conversations.ui.compose.theme.SnikketGlassBackdropState
import eu.siacs.conversations.ui.compose.theme.SnikketThemeDefaults
import eu.siacs.conversations.ui.compose.theme.rememberSnikketGlassBackdropState
import eu.siacs.conversations.ui.compose.theme.snikketGlassBackdropSource
import eu.siacs.conversations.ui.compose.theme.snikketGlassSurface
import kotlin.math.abs
import kotlin.math.roundToInt

// Ordered Contacts | Chats (center hero tab) | Settings matching reference screenshots
enum class MainTab(
    val title: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    CONTACTS("Contacts", Icons.Rounded.People, Icons.Outlined.PeopleOutline),
    CHATS("Chats", Icons.Rounded.ChatBubble, Icons.Outlined.ChatBubbleOutline),
    SETTINGS("Settings", Icons.Rounded.Settings, Icons.Outlined.Settings),
}

val FloatingTabBarBottomClearance = 104.dp

@Composable
fun SnikketMainWorkspace(
    selectedTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    chatsViewModel: ChatsViewModel,
    onChatClick: (String) -> Unit,
    onNewChatClick: () -> Unit,
    onGlobalSearchClick: () -> Unit,
    onInviteFriendClick: () -> Unit,
    onScanQrCode: () -> Unit,
    onOpenLegacyAdvancedSettings: () -> Unit,
    onOpenManageAccounts: () -> Unit,
    onRestoreBackup: () -> Unit,
    onSignedOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val chatsState by chatsViewModel.uiState.collectAsStateWithLifecycle()
    val workspaceBackdrop = rememberSnikketGlassBackdropState()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Full-bleed tab content captured as live GPU refraction/blur source for floating dock
        Box(
            modifier = Modifier
                .fillMaxSize()
                .snikketGlassBackdropSource(workspaceBackdrop),
        ) {
            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = {
                    (fadeIn(tween(200)) + scaleIn(initialScale = 0.985f, animationSpec = tween(220))) togetherWith
                        fadeOut(tween(150))
                },
                label = "main_tab_transition",
            ) { tab ->
                when (tab) {
                    MainTab.CHATS -> ChatsScreen(
                        viewModel = chatsViewModel,
                        onChatClick = onChatClick,
                        onNewChatClick = onNewChatClick,
                        onGlobalSearchClick = onGlobalSearchClick,
                        onInviteFriendClick = onInviteFriendClick,
                        bottomBarClearance = FloatingTabBarBottomClearance,
                    )

                    MainTab.CONTACTS -> ContactsTabScreen(
                        onOpenChat = onChatClick,
                        onInviteFriend = onInviteFriendClick,
                        onScanQrCode = onScanQrCode,
                        bottomBarClearance = FloatingTabBarBottomClearance,
                    )

                    MainTab.SETTINGS -> SettingsScreen(
                        onBack = null,
                        onInviteFriend = onInviteFriendClick,
                        onOpenLegacyAdvancedSettings = onOpenLegacyAdvancedSettings,
                        onOpenManageAccounts = onOpenManageAccounts,
                        onOpenBackupImport = onRestoreBackup,
                        onSignedOut = onSignedOut,
                        bottomBarClearance = FloatingTabBarBottomClearance,
                    )
                }
            }
        }

        // Floating Liquid Glass Dock with sliding & draggable droplet lens indicator
        SnikketFloatingGlassTabBar(
            selectedTab = selectedTab,
            unreadChatsCount = chatsState.totalUnreadChats,
            backdropState = workspaceBackdrop,
            onSelectTab = onSelectTab,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 14.dp),
        )
    }
}

@Composable
private fun SnikketFloatingGlassTabBar(
    selectedTab: MainTab,
    unreadChatsCount: Int,
    backdropState: SnikketGlassBackdropState,
    onSelectTab: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val glassColors = SnikketThemeDefaults.glassColors
    val isDark = SnikketThemeDefaults.isDarkTheme
    val tabs = MainTab.entries
    val selectedIndex = tabs.indexOf(selectedTab).coerceAtLeast(0)
    val dockShape = CircleShape

    var isDragging by remember { mutableStateOf(false) }
    var dragIndexFloat by remember { mutableFloatStateOf(selectedIndex.toFloat()) }

    BoxWithConstraints(
        modifier = modifier
            .widthIn(max = 356.dp)
            .fillMaxWidth()
            .height(62.dp)
            .snikketGlassSurface(
                shape = dockShape,
                backdropState = backdropState,
                blurRadius = 22.dp,
                shadowElevation = 4.dp,
                borderWidth = 0.5.dp,
            )
            .padding(5.dp),
    ) {
        val density = LocalDensity.current
        val slotWidth = maxWidth / tabs.size
        val slotWidthPx = with(density) { slotWidth.toPx().coerceAtLeast(1f) }

        val targetOffset = if (isDragging) {
            slotWidth * dragIndexFloat.coerceIn(0f, (tabs.size - 1).toFloat())
        } else {
            slotWidth * selectedIndex
        }

        val animatedOffset by animateDpAsState(
            targetValue = targetOffset,
            animationSpec = spring(
                dampingRatio = 0.80f,
                stiffness = 420f,
            ),
            label = "sliding_tab_offset",
        )

        // Clean flat sliding pill indicator (zero 3D gloss gradient or bevel)
        Box(
            modifier = Modifier
                .offset(x = animatedOffset)
                .width(slotWidth)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(glassColors.activeTabFill),
        )

        // Interactive tab slots with horizontal drag-scrubbing across the glass dock
        Row(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(tabs.size, slotWidthPx, selectedIndex) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            dragIndexFloat = (offset.x / slotWidthPx - 0.5f).coerceIn(0f, (tabs.size - 1).toFloat())
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            val nextFloat = (change.position.x / slotWidthPx - 0.5f)
                                .coerceIn(0f, (tabs.size - 1).toFloat())
                            val prevSnap = dragIndexFloat.roundToInt()
                            val nextSnap = nextFloat.roundToInt()
                            dragIndexFloat = nextFloat
                            if (nextSnap != prevSnap && nextSnap in tabs.indices) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectTab(tabs[nextSnap])
                            }
                        },
                        onDragEnd = {
                            val snapped = dragIndexFloat.roundToInt().coerceIn(0, tabs.lastIndex)
                            isDragging = false
                            if (tabs[snapped] != selectedTab) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectTab(tabs[snapped])
                            }
                        },
                        onDragCancel = { isDragging = false },
                    )
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEach { tab ->
                val selected = tab == selectedTab
                FloatingGlassTabItem(
                    tab = tab,
                    selected = selected,
                    badgeCount = if (tab == MainTab.CHATS) unreadChatsCount else 0,
                    onClick = {
                        if (!selected) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectTab(tab)
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
            }
        }
    }
}

@Composable
private fun FloatingGlassTabItem(
    tab: MainTab,
    selected: Boolean,
    badgeCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val chatColors = SnikketThemeDefaults.chatColors
    val interactionSource = remember { MutableInteractionSource() }

    val contentColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
        },
        animationSpec = tween(durationMillis = 180),
        label = "tab_content_color",
    )
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.12f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "tab_icon_scale",
    )

    Column(
        modifier = modifier
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            Icon(
                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                contentDescription = tab.title,
                tint = contentColor,
                modifier = Modifier
                    .size(22.dp)
                    .scale(iconScale),
            )
            if (badgeCount > 0) {
                Box(
                    modifier = Modifier
                        .offset(x = 11.dp, y = (-5).dp)
                        .clip(CircleShape)
                        .background(chatColors.unreadBadge)
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                        color = chatColors.unreadBadgeText,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 12.sp,
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = tab.title,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = contentColor,
            maxLines = 1,
        )
    }
}
