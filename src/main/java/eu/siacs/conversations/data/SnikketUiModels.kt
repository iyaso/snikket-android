package eu.siacs.conversations.data

import androidx.compose.runtime.Immutable
import eu.siacs.conversations.entities.Account

@Immutable
enum class DeliveryStatus {
    RECEIVED,
    SENDING,
    SENT,
    DELIVERED,
    READ,
    FAILED,
}

@Immutable
data class AccountUi(
    val uuid: String,
    val jid: String,
    val username: String,
    val server: String,
    val displayName: String,
    val status: Account.State,
    val isOnline: Boolean,
    val isConnecting: Boolean,
    val isError: Boolean,
    val isEnabled: Boolean,
    val shareableUri: String,
    val ownFingerprint: String?,
)

@Immutable
data class ChatListItemUi(
    val uuid: String,
    val title: String,
    val handle: String,
    val lastMessagePreview: String,
    val lastMessageSender: String?,
    val lastMessageTime: Long,
    val formattedTime: String,
    val unreadCount: Int,
    val isMuted: Boolean,
    val isPinned: Boolean,
    val isGroup: Boolean,
    val isOnline: Boolean,
    val isTyping: Boolean,
    val isOutgoingLast: Boolean,
    val deliveryStatus: DeliveryStatus,
    val hasDraft: Boolean,
    val isEncrypted: Boolean,
    val accountJid: String,
    val contactJid: String,
    val avatarSeed: String,
)

@Immutable
data class ReactionGroupUi(
    val emoji: String,
    val count: Int,
    val reactedByMe: Boolean,
)

@Immutable
data class MessageUi(
    val uuid: String,
    val body: String,
    val senderName: String,
    val senderJid: String?,
    val isOutgoing: Boolean,
    val timestamp: Long,
    val formattedTime: String,
    val dateLabel: String,
    val deliveryStatus: DeliveryStatus,
    val isEdited: Boolean,
    val isDeleted: Boolean,
    val isEncrypted: Boolean,
    val isStatusMessage: Boolean,
    val isCallEvent: Boolean,
    val isImage: Boolean,
    val isVideo: Boolean,
    val isAudio: Boolean,
    val isFile: Boolean,
    val mimeType: String?,
    val filePath: String?,
    val fileSize: Long,
    val audioDurationMs: Long,
    val isDownloading: Boolean = false,
    val canDownload: Boolean = false,
    val callSuccessful: Boolean = false,
    val callDurationMs: Long = 0L,
    val quotedAuthor: String?,
    val quotedBody: String?,
    val reactions: List<ReactionGroupUi>,
    val groupedWithPrev: Boolean,
    val groupedWithNext: Boolean,
    val errorMessage: String?,
)

@Immutable
data class ContactUi(
    val accountJid: String,
    val jid: String,
    val displayName: String,
    val username: String,
    val server: String,
    val isOnline: Boolean,
    val isBlocked: Boolean,
    val isGroup: Boolean,
    val presenceSubtitle: String,
)

@Immutable
data class GroupMemberUi(
    val nick: String,
    val jid: String?,
    val roleLabel: String,
    val isSelf: Boolean,
    val isOnline: Boolean,
)

@Immutable
data class MediaItemUi(
    val messageUuid: String,
    val conversationUuid: String,
    val filePath: String,
    val mimeType: String,
    val timestamp: Long,
    val isVideo: Boolean,
    val isAudio: Boolean,
    val fileSize: Long,
    val senderName: String,
)

@Immutable
data class SearchResultUi(
    val messageUuid: String,
    val conversationUuid: String,
    val conversationTitle: String,
    val senderName: String,
    val body: String,
    val formattedTime: String,
    val timestamp: Long,
)
