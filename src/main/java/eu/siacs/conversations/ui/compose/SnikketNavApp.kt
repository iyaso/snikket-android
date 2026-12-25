package eu.siacs.conversations.ui.compose

import android.net.Uri
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import eu.siacs.conversations.data.AppPreferencesStore
import eu.siacs.conversations.data.ThemeMode
import eu.siacs.conversations.ui.compose.chat.ChatScreen
import eu.siacs.conversations.ui.compose.chat.ChatViewModel
import eu.siacs.conversations.ui.compose.chats.ChatsScreen
import eu.siacs.conversations.ui.compose.chats.ChatsViewModel
import eu.siacs.conversations.ui.compose.contacts.StartChatScreen
import eu.siacs.conversations.ui.compose.details.ChatDetailsScreen
import eu.siacs.conversations.ui.compose.media.MediaViewerScreen
import eu.siacs.conversations.ui.compose.onboarding.OnboardingScreen
import eu.siacs.conversations.ui.compose.onboarding.OnboardingViewModel
import eu.siacs.conversations.ui.compose.search.GlobalSearchScreen
import eu.siacs.conversations.ui.compose.settings.SettingsScreen
import eu.siacs.conversations.ui.compose.theme.SnikketTheme
import kotlinx.serialization.Serializable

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

    LaunchedEffect(initialConversationUuid, isLoggedIn) {
        if (isLoggedIn && !initialConversationUuid.isNullOrBlank()) {
            val top = backStack.lastOrNull()
            if (top !is SnikketRoute.Chat || top.conversationUuid != initialConversationUuid) {
                backStack.add(SnikketRoute.Chat(initialConversationUuid))
            }
        }
    }

    SnikketTheme(
        darkTheme = isDarkTheme,
        dynamicColor = prefs.dynamicColors,
    ) {
        NavDisplay(
            backStack = backStack,
            onBack = {
                if (backStack.size > 1) {
                    backStack.removeLastOrNull()
                }
            },
            entryProvider = entryProvider {
                entry<SnikketRoute.Onboarding> {
                    val vm: OnboardingViewModel = viewModel()
                    LaunchedEffect(incomingInviteUri) {
                        if (!incomingInviteUri.isNullOrBlank()) {
                            vm.applyIncomingInviteOrUri(context, incomingInviteUri)
                        }
                    }
                    OnboardingScreen(
                        viewModel = vm,
                        onScanQrCode = onScanQrCode,
                        onRestoreBackup = onRestoreBackup,
                        onOnboardingComplete = {
                            backStack.clear()
                            backStack.add(SnikketRoute.Chats)
                        },
                    )
                }

                entry<SnikketRoute.Chats> {
                    val vm: ChatsViewModel = viewModel()
                    ChatsScreen(
                        viewModel = vm,
                        isDarkTheme = isDarkTheme,
                        onToggleTheme = {
                            val next = if (isDarkTheme) ThemeMode.LIGHT else ThemeMode.DARK
                            AppPreferencesStore.setThemeMode(context, next)
                        },
                        onChatClick = { uuid -> backStack.add(SnikketRoute.Chat(uuid)) },
                        onNewChatClick = { backStack.add(SnikketRoute.StartChat) },
                        onGlobalSearchClick = { backStack.add(SnikketRoute.GlobalSearch(null)) },
                        onSettingsClick = { backStack.add(SnikketRoute.Settings) },
                        onInviteFriendClick = onInviteFriend,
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
                        onBack = { backStack.removeLastOrNull() },
                        onOpenDetails = { uuid -> backStack.add(SnikketRoute.ChatDetails(uuid)) },
                        onOpenSearch = { uuid -> backStack.add(SnikketRoute.GlobalSearch(uuid)) },
                        onOpenMedia = { convUuid, msgUuid ->
                            backStack.add(SnikketRoute.MediaViewer(convUuid, msgUuid))
                        },
                    )
                }

                entry<SnikketRoute.StartChat> {
                    StartChatScreen(
                        onBack = { backStack.removeLastOrNull() },
                        onOpenChat = { uuid ->
                            backStack.removeLastOrNull()
                            backStack.add(SnikketRoute.Chat(uuid))
                        },
                        onInviteFriend = onInviteFriend,
                    )
                }

                entry<SnikketRoute.ChatDetails> { route ->
                    ChatDetailsScreen(
                        conversationUuid = route.conversationUuid,
                        onBack = { backStack.removeLastOrNull() },
                        onOpenMedia = { convUuid, msgUuid ->
                            backStack.add(SnikketRoute.MediaViewer(convUuid, msgUuid))
                        },
                        onOpenAdvancedKeys = { onOpenAdvancedKeys(route.conversationUuid) },
                    )
                }

                entry<SnikketRoute.GlobalSearch> { route ->
                    GlobalSearchScreen(
                        scopedConversationUuid = route.scopedConversationUuid,
                        onBack = { backStack.removeLastOrNull() },
                        onOpenChat = { uuid ->
                            backStack.removeLastOrNull()
                            backStack.add(SnikketRoute.Chat(uuid))
                        },
                    )
                }

                entry<SnikketRoute.MediaViewer> { route ->
                    MediaViewerScreen(
                        conversationUuid = route.conversationUuid,
                        initialMessageUuid = route.initialMessageUuid,
                        onBack = { backStack.removeLastOrNull() },
                    )
                }

                entry<SnikketRoute.Settings> {
                    SettingsScreen(
                        onBack = { backStack.removeLastOrNull() },
                        onInviteFriend = onInviteFriend,
                        onOpenLegacyAdvancedSettings = onOpenLegacyAdvancedSettings,
                        onOpenManageAccounts = onOpenManageAccounts,
                        onOpenBackupImport = onRestoreBackup,
                        onSignedOut = {
                            backStack.clear()
                            backStack.add(SnikketRoute.Onboarding)
                        },
                    )
                }
            },
        )
    }
}
