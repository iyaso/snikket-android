package eu.siacs.conversations.ui.compose

import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import eu.siacs.conversations.data.AppPreferencesStore
import eu.siacs.conversations.data.SnikketRepository
import eu.siacs.conversations.data.ThemeMode
import eu.siacs.conversations.ui.compose.chat.ChatScreen
import eu.siacs.conversations.ui.compose.chat.ChatViewModel
import eu.siacs.conversations.ui.compose.chats.ChatsViewModel
import eu.siacs.conversations.ui.compose.contacts.StartChatScreen
import eu.siacs.conversations.ui.compose.details.ChatDetailsScreen
import eu.siacs.conversations.ui.compose.media.MediaViewerScreen
import eu.siacs.conversations.ui.compose.onboarding.OnboardingScreen
import eu.siacs.conversations.ui.compose.onboarding.OnboardingViewModel
import eu.siacs.conversations.ui.compose.onboarding.ServerInputParser
import eu.siacs.conversations.ui.compose.permissions.FirstOpenPermissionsOverlay
import eu.siacs.conversations.ui.compose.search.GlobalSearchScreen
import eu.siacs.conversations.ui.compose.settings.SettingsScreen
import eu.siacs.conversations.ui.compose.theme.SnikketTheme
import eu.siacs.conversations.ui.compose.update.AppUpdateOverlay
import eu.siacs.conversations.update.AppUpdateController
import kotlinx.serialization.Serializable

private const val NAV_ENTER_DURATION_MS = 320
private const val NAV_EXIT_DURATION_MS = 260

private fun navPushTransform(): ContentTransform =
    ContentTransform(
        targetContentEnter = slideInHorizontally(
            animationSpec = tween(NAV_ENTER_DURATION_MS, easing = FastOutSlowInEasing),
            initialOffsetX = { fullWidth -> (fullWidth * 0.28f).toInt() },
        ) + fadeIn(animationSpec = tween(220)),
        initialContentExit = slideOutHorizontally(
            animationSpec = tween(NAV_EXIT_DURATION_MS, easing = FastOutSlowInEasing),
            targetOffsetX = { fullWidth -> -(fullWidth * 0.12f).toInt() },
        ) + scaleOut(
            animationSpec = tween(NAV_EXIT_DURATION_MS, easing = FastOutSlowInEasing),
            targetScale = 0.96f,
        ) + fadeOut(animationSpec = tween(200)),
    )

private fun navPopTransform(): ContentTransform =
    ContentTransform(
        targetContentEnter = slideInHorizontally(
            animationSpec = tween(NAV_ENTER_DURATION_MS, easing = FastOutSlowInEasing),
            initialOffsetX = { fullWidth -> -(fullWidth * 0.14f).toInt() },
        ) + scaleIn(
            animationSpec = tween(NAV_ENTER_DURATION_MS, easing = FastOutSlowInEasing),
            initialScale = 0.96f,
        ) + fadeIn(animationSpec = tween(220)),
        initialContentExit = slideOutHorizontally(
            animationSpec = tween(NAV_EXIT_DURATION_MS, easing = FastOutSlowInEasing),
            targetOffsetX = { fullWidth -> (fullWidth * 0.30f).toInt() },
        ) + fadeOut(animationSpec = tween(180)),
    )

@Serializable
sealed interface SnikketRoute : NavKey {
    @Serializable
    data object Onboarding : SnikketRoute

    @Serializable
    data object Chats : SnikketRoute

    @Serializable
    data class Chat(val conversationUuid: String) : SnikketRoute

    @Serializable
    data object StartChat : SnikketRoute

    @Serializable
    data class ChatDetails(val conversationUuid: String) : SnikketRoute

    @Serializable
    data class GlobalSearch(val scopedConversationUuid: String? = null) : SnikketRoute

    @Serializable
    data class MediaViewer(
        val conversationUuid: String,
        val initialMessageUuid: String,
    ) : SnikketRoute

    @Serializable
    data object Settings : SnikketRoute
}

@Composable
fun SnikketNavApp(
    isLoggedIn: Boolean,
    initialConversationUuid: String? = null,
    incomingInviteUri: String? = null,
    onConsumeIncomingInviteUri: () -> Unit = {},
    pendingShareText: String? = null,
    pendingShareUris: List<Uri> = emptyList(),
    pendingShareMimeType: String? = null,
    onConsumePendingShare: () -> Unit = {},
    onScanQrCode: () -> Unit,
    onRestoreBackup: () -> Unit,
    onInviteFriend: () -> Unit,
    onOpenLegacyAdvancedSettings: () -> Unit,
    onOpenManageAccounts: () -> Unit,
    onOpenAdvancedKeys: (String) -> Unit,
) {
    val context = LocalContext.current
    val prefs by AppPreferencesStore.state.collectAsStateWithLifecycle()
    val systemDark = isSystemInDarkTheme()
    val isDarkTheme = when (prefs.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val startRoute: SnikketRoute = if (!isLoggedIn) SnikketRoute.Onboarding else SnikketRoute.Chats
    val backStack = rememberNavBackStack(startRoute)
    var selectedTab by rememberSaveable { mutableStateOf(MainTab.CHATS) }

    fun push(route: SnikketRoute) {
        if (backStack.lastOrNull() != route) {
            backStack.add(route)
        }
    }

    fun popBack(expectedTop: SnikketRoute? = null) {
        if (backStack.size <= 1) return
        if (expectedTop != null && backStack.lastOrNull() != expectedTop) return
        backStack.removeLastOrNull()
    }

    fun replaceTop(expectedTop: SnikketRoute, newRoute: SnikketRoute) {
        if (backStack.lastOrNull() == expectedTop && backStack.isNotEmpty()) {
            backStack[backStack.lastIndex] = newRoute
        } else if (backStack.lastOrNull() != newRoute) {
            backStack.add(newRoute)
        }
    }

    fun resetTo(route: SnikketRoute) {
        if (backStack.isEmpty()) {
            backStack.add(route)
        } else {
            backStack[0] = route
            while (backStack.size > 1) {
                backStack.removeLastOrNull()
            }
        }
    }

    LaunchedEffect(Unit) {
        AppUpdateController.checkForUpdates(context, manual = false)
    }

    LaunchedEffect(initialConversationUuid, isLoggedIn) {
        if (isLoggedIn && !initialConversationUuid.isNullOrBlank()) {
            selectedTab = MainTab.CHATS
            val top = backStack.lastOrNull()
            if (top !is SnikketRoute.Chat || top.conversationUuid != initialConversationUuid) {
                push(SnikketRoute.Chat(initialConversationUuid))
            }
        }
    }

    LaunchedEffect(incomingInviteUri, isLoggedIn) {
        if (isLoggedIn && !incomingInviteUri.isNullOrBlank()) {
            val contactJid = ServerInputParser.resolveContactJid(incomingInviteUri)
            if (contactJid != null) {
                val uuid = SnikketRepository.startOrOpenChat(contactJid)
                if (uuid != null) {
                    selectedTab = MainTab.CHATS
                    val top = backStack.lastOrNull()
                    if (top !is SnikketRoute.Chat || top.conversationUuid != uuid) {
                        push(SnikketRoute.Chat(uuid))
                    }
                } else {
                    Toast.makeText(
                        context,
                        "Couldn't open chat for $contactJid",
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            } else {
                Toast.makeText(
                    context,
                    "This QR code doesn't contain a Snikket contact address",
                    Toast.LENGTH_SHORT,
                ).show()
            }
            onConsumeIncomingInviteUri()
        }
    }

    SnikketTheme(darkTheme = isDarkTheme) {
        NavDisplay(
            backStack = backStack,
            onBack = { popBack() },
            transitionSpec = { navPushTransform() },
            popTransitionSpec = { navPopTransform() },
            predictivePopTransitionSpec = { navPopTransform() },
            entryProvider = entryProvider {
                entry<SnikketRoute.Onboarding> {
                    val vm: OnboardingViewModel = viewModel()
                    LaunchedEffect(incomingInviteUri) {
                        if (!incomingInviteUri.isNullOrBlank()) {
                            vm.applyIncomingInviteOrUri(context, incomingInviteUri)
                            onConsumeIncomingInviteUri()
                        }
                    }
                    OnboardingScreen(
                        viewModel = vm,
                        onScanQrCode = onScanQrCode,
                        onRestoreBackup = onRestoreBackup,
                        onOnboardingComplete = {
                            selectedTab = MainTab.CHATS
                            resetTo(SnikketRoute.Chats)
                        },
                    )
                }

                entry<SnikketRoute.Chats> {
                    val vm: ChatsViewModel = viewModel()
                    SnikketMainWorkspace(
                        selectedTab = selectedTab,
                        onSelectTab = { selectedTab = it },
                        chatsViewModel = vm,
                        onChatClick = { uuid -> push(SnikketRoute.Chat(uuid)) },
                        onNewChatClick = { push(SnikketRoute.StartChat) },
                        onGlobalSearchClick = { push(SnikketRoute.GlobalSearch(null)) },
                        onInviteFriendClick = onInviteFriend,
                        onOpenLegacyAdvancedSettings = onOpenLegacyAdvancedSettings,
                        onOpenManageAccounts = onOpenManageAccounts,
                        onRestoreBackup = onRestoreBackup,
                        onSignedOut = {
                            selectedTab = MainTab.CHATS
                            resetTo(SnikketRoute.Onboarding)
                        },
                    )
                }

                entry<SnikketRoute.Chat> { route ->
                    val vm: ChatViewModel = viewModel(key = "chat_${route.conversationUuid}") {
                        ChatViewModel(route.conversationUuid)
                    }
                    LaunchedEffect(route.conversationUuid, pendingShareText, pendingShareUris) {
                        if (route.conversationUuid == initialConversationUuid &&
                            (!pendingShareText.isNullOrBlank() || pendingShareUris.isNotEmpty())
                        ) {
                            if (!pendingShareText.isNullOrBlank()) {
                                vm.onComposerTextChanged(pendingShareText)
                            }
                            val isImage = pendingShareMimeType?.startsWith("image/") == true
                            pendingShareUris.forEach { uri ->
                                if (isImage) vm.attachImage(uri) else vm.attachFile(uri)
                            }
                            onConsumePendingShare()
                        }
                    }
                    ChatScreen(
                        viewModel = vm,
                        onBack = { popBack(expectedTop = route) },
                        onOpenDetails = { uuid -> push(SnikketRoute.ChatDetails(uuid)) },
                        onOpenSearch = { uuid -> push(SnikketRoute.GlobalSearch(uuid)) },
                        onOpenMedia = { convUuid, msgUuid ->
                            push(SnikketRoute.MediaViewer(convUuid, msgUuid))
                        },
                    )
                }

                entry<SnikketRoute.StartChat> { route ->
                    StartChatScreen(
                        onBack = { popBack(expectedTop = route) },
                        onOpenChat = { uuid -> replaceTop(route, SnikketRoute.Chat(uuid)) },
                    )
                }

                entry<SnikketRoute.ChatDetails> { route ->
                    ChatDetailsScreen(
                        conversationUuid = route.conversationUuid,
                        onBack = { popBack(expectedTop = route) },
                        onOpenMedia = { convUuid, msgUuid ->
                            push(SnikketRoute.MediaViewer(convUuid, msgUuid))
                        },
                        onOpenAdvancedKeys = { onOpenAdvancedKeys(route.conversationUuid) },
                    )
                }

                entry<SnikketRoute.GlobalSearch> { route ->
                    GlobalSearchScreen(
                        scopedConversationUuid = route.scopedConversationUuid,
                        onBack = { popBack(expectedTop = route) },
                        onOpenChat = { uuid -> replaceTop(route, SnikketRoute.Chat(uuid)) },
                    )
                }

                entry<SnikketRoute.MediaViewer> { route ->
                    MediaViewerScreen(
                        conversationUuid = route.conversationUuid,
                        initialMessageUuid = route.initialMessageUuid,
                        onBack = { popBack(expectedTop = route) },
                    )
                }

                entry<SnikketRoute.Settings> { route ->
                    SettingsScreen(
                        onBack = { popBack(expectedTop = route) },
                        onInviteFriend = onInviteFriend,
                        onOpenLegacyAdvancedSettings = onOpenLegacyAdvancedSettings,
                        onOpenManageAccounts = onOpenManageAccounts,
                        onOpenBackupImport = onRestoreBackup,
                        onSignedOut = {
                            selectedTab = MainTab.CHATS
                            resetTo(SnikketRoute.Onboarding)
                        },
                    )
                }
            },
        )
        FirstOpenPermissionsOverlay()
        AppUpdateOverlay()
    }
}
