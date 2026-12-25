package eu.siacs.conversations.ui.compose.chats

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import eu.siacs.conversations.data.AccountUi
import eu.siacs.conversations.data.ChatListItemUi
import eu.siacs.conversations.data.SnikketRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

enum class ChatFilter(val label: String) {
    ALL("All"),
    UNREAD("Unread"),
    GROUPS("Groups"),
}

@Immutable
data class ChatsUiState(
    val chats: List<ChatListItemUi> = emptyList(),
    val primaryAccount: AccountUi? = null,
    val selectedFilter: ChatFilter = ChatFilter.ALL,
    val searchQuery: String = "",
    val isSearchActive: Boolean = false,
    val totalUnreadChats: Int = 0,
)

class ChatsViewModel : ViewModel() {

    private val filterFlow = MutableStateFlow(ChatFilter.ALL)
    private val searchQueryFlow = MutableStateFlow("")
    private val searchActiveFlow = MutableStateFlow(false)

    val uiState: StateFlow<ChatsUiState> = combine(
        SnikketRepository.conversationsFlow,
        SnikketRepository.accountsFlow,
        filterFlow,
        searchQueryFlow,
        searchActiveFlow,
    ) { allChats, accounts, filter, query, searchActive ->
        val filtered = allChats.filter { chat ->
            val matchesFilter = when (filter) {
                ChatFilter.ALL -> true
                ChatFilter.UNREAD -> chat.unreadCount > 0
                ChatFilter.GROUPS -> chat.isGroup
            }
            val matchesQuery = query.isBlank() ||
                chat.title.contains(query, ignoreCase = true) ||
                chat.lastMessagePreview.contains(query, ignoreCase = true)
            matchesFilter && matchesQuery
        }
        val primary = accounts.firstOrNull { it.isOnline }
            ?: accounts.firstOrNull { it.isEnabled }
            ?: accounts.firstOrNull()
        ChatsUiState(
            chats = filtered,
            primaryAccount = primary,
            selectedFilter = filter,
            searchQuery = query,
            isSearchActive = searchActive,
            totalUnreadChats = allChats.count { it.unreadCount > 0 },
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ChatsUiState(),
    )

    fun setFilter(filter: ChatFilter) {
        filterFlow.value = filter
    }

    fun setSearchActive(active: Boolean) {
        searchActiveFlow.value = active
        if (!active) searchQueryFlow.value = ""
    }

    fun onSearchQueryChanged(query: String) {
        searchQueryFlow.value = query
    }

    fun archiveChat(uuid: String) {
        SnikketRepository.archiveConversation(uuid)
    }

    fun unarchiveChat(uuid: String) {
        SnikketRepository.unarchiveConversation(uuid)
    }

    fun togglePin(uuid: String) {
        SnikketRepository.togglePin(uuid)
    }

    fun toggleMute(uuid: String) {
        SnikketRepository.toggleMute(uuid)
    }

    fun markRead(uuid: String) {
        SnikketRepository.markRead(uuid)
    }
}
