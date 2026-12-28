package eu.siacs.conversations.data

import android.media.MediaMetadataRetriever
import android.net.Uri
import android.text.format.DateUtils
import android.util.Log
import eu.siacs.conversations.Config
import eu.siacs.conversations.crypto.axolotl.FingerprintStatus
import eu.siacs.conversations.entities.Account
import eu.siacs.conversations.entities.Contact
import eu.siacs.conversations.entities.Conversation
import eu.siacs.conversations.entities.Conversational
import eu.siacs.conversations.entities.Message
import eu.siacs.conversations.entities.Reaction
import eu.siacs.conversations.entities.RtpSessionStatus
import eu.siacs.conversations.entities.Transferable
import eu.siacs.conversations.services.CallIntegrationConnectionService
import eu.siacs.conversations.services.XmppConnectionService
import eu.siacs.conversations.ui.RtpSessionActivity
import eu.siacs.conversations.utils.CryptoHelper
import eu.siacs.conversations.xmpp.Jid
import eu.siacs.conversations.xmpp.manager.ChatStateManager
import eu.siacs.conversations.xmpp.manager.JingleManager
import eu.siacs.conversations.xmpp.manager.ReactionManager
import eu.siacs.conversations.xmpp.manager.RosterManager
import im.conversations.android.xmpp.model.state.Composing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Clean Kotlin repository wrapping [XmppConnectionService] with reactive Flows and
 * silent automatic OMEMO encryption handling.
 */
object SnikketRepository {

    private val audioDurationCache = ConcurrentHashMap<String, Long>()

    val accountsFlow: Flow<List<AccountUi>> = combine(
        XmppServiceConnector.service,
        XmppServiceConnector.accountTick,
    ) { svc, _ ->
        svc?.accounts?.map { it.toAccountUi() }.orEmpty()
    }.flowOn(Dispatchers.Default)

    val conversationsFlow: Flow<List<ChatListItemUi>> = combine(
        XmppServiceConnector.service,
        XmppServiceConnector.conversationTick,
    ) { svc, _ ->
        if (svc == null) {
            emptyList()
        } else {
            val list = ArrayList<Conversation>()
            svc.populateWithOrderedConversations(list)
            list.map { it.toChatListItemUi() }
        }
    }.flowOn(Dispatchers.Default)

    val contactsFlow: Flow<List<ContactUi>> = combine(
        XmppServiceConnector.service,
        XmppServiceConnector.rosterTick,
    ) { svc, _ ->
        if (svc == null) {
            emptyList()
        } else {
            val contacts = ArrayList<ContactUi>()
            for (account in svc.accounts) {
                for (contact in account.roster.contacts) {
                    if (contact.showInContactList()) {
                        contacts.add(contact.toContactUi(account))
                    }
                }
            }
            contacts.sortedBy { it.displayName.lowercase(Locale.getDefault()) }
        }
    }.flowOn(Dispatchers.Default)

    fun observeConversation(uuid: String): Flow<ChatListItemUi?> = combine(
        XmppServiceConnector.service,
        XmppServiceConnector.conversationTick,
    ) { svc, _ ->
        svc?.findConversationByUuid(uuid)?.toChatListItemUi()
    }.flowOn(Dispatchers.Default)

    fun observeMessages(uuid: String): Flow<List<MessageUi>> = combine(
        XmppServiceConnector.service,
        XmppServiceConnector.conversationTick,
    ) { svc, _ ->
        val conversation = svc?.findConversationByUuid(uuid) ?: return@combine emptyList()
        val raw = ArrayList<Message>()
        conversation.populateWithMessages(raw)
        mapMessagesWithGrouping(raw, svc)
    }.flowOn(Dispatchers.Default)

    fun observeGroupMembers(uuid: String): Flow<List<GroupMemberUi>> = combine(
        XmppServiceConnector.service,
        XmppServiceConnector.rosterTick,
    ) { svc, _ ->
        val conversation = svc?.findConversationByUuid(uuid) ?: return@combine emptyList()
        if (conversation.mode != Conversational.MODE_MULTI) return@combine emptyList()
        val muc = conversation.mucOptions
        muc.users.map { user ->
            GroupMemberUi(
                nick = user.resource() ?: user.realJid?.local ?: "Member",
                jid = user.realJid?.asBareJid()?.toString(),
                roleLabel = user.affiliation.name.lowercase(Locale.getDefault())
                    .replaceFirstChar { it.uppercase() },
                isSelf = user == muc.self,
                isOnline = true,
            )
        }.sortedBy { it.nick.lowercase(Locale.getDefault()) }
    }.flowOn(Dispatchers.Default)

    fun observeSharedMedia(uuid: String): Flow<List<MediaItemUi>> = observeMessages(uuid).map { list ->
        list.mapNotNull { msg ->
            val path = msg.filePath ?: return@mapNotNull null
            if (!msg.isImage && !msg.isVideo && !msg.isAudio) return@mapNotNull null
            MediaItemUi(
                messageUuid = msg.uuid,
                conversationUuid = uuid,
                filePath = path,
                mimeType = msg.mimeType ?: "*/*",
                timestamp = msg.timestamp,
                isVideo = msg.isVideo,
                isAudio = msg.isAudio,
                fileSize = msg.fileSize,
                senderName = msg.senderName,
            )
        }.reversed()
    }

    fun getRawConversation(uuid: String): Conversation? =
        XmppServiceConnector.service.value?.findConversationByUuid(uuid)

    fun getPrimaryAccount(): Account? {
        val accounts = XmppServiceConnector.service.value?.accounts.orEmpty()
        return accounts.firstOrNull { it.isOnlineAndConnected }
            ?: accounts.firstOrNull { it.isEnabled }
            ?: accounts.firstOrNull()
    }

    /**
     * Silently fetches OMEMO sessions, trusts undecided device keys (BTBV-style),
     * and accepts crypto targets so end-to-end encryption works with zero user dialogs.
     */
    suspend fun prepareSilentOmemoSession(conversationUuid: String) = withContext(Dispatchers.IO) {
        val svc = XmppServiceConnector.service.value ?: return@withContext
        val conversation = svc.findConversationByUuid(conversationUuid) ?: return@withContext
        val isPublicChannel = conversation.mode == Conversational.MODE_MULTI &&
            !conversation.mucOptions.membersOnly()
        if (isPublicChannel) return@withContext
        val axolotl = conversation.account?.axolotlService ?: return@withContext
        try {
            axolotl.createSessionsIfNeeded(conversation)
            trustUndecidedKeysSilently(conversation, svc)
        } catch (e: Exception) {
            Log.w(Config.LOGTAG, "Silent OMEMO pre-warm failed", e)
        }
    }

    private fun trustUndecidedKeysSilently(conversation: Conversation, svc: XmppConnectionService) {
        val axolotl = conversation.account?.axolotlService ?: return
        val targets = axolotl.getCryptoTargets(conversation)
        for (ownKey in axolotl.getKeysWithTrust(FingerprintStatus.createActiveUndecided())) {
            val fp = CryptoHelper.bytesToHex(ownKey.publicKey.serialize())
            axolotl.setFingerprintTrust(fp, FingerprintStatus.createActive(true))
        }
        for (jid in targets) {
            for (foreignKey in axolotl.getKeysWithTrust(FingerprintStatus.createActiveUndecided(), jid)) {
                val fp = CryptoHelper.bytesToHex(foreignKey.publicKey.serialize())
                axolotl.setFingerprintTrust(fp, FingerprintStatus.createActive(true))
            }
        }
        if (conversation.mode == Conversational.MODE_MULTI &&
            !conversation.acceptedCryptoTargets.containsAll(targets)
        ) {
            conversation.setAcceptedCryptoTargets(targets)
            svc.updateConversation(conversation)
        }
    }

    /**
     * Resolves the best encryption automatically without bothering the user:
     * - 1:1 chats & private non-anonymous groups -> triggers session creation, waits briefly for
     *   key bundle fetches, silently trusts undecided keys, and uses OMEMO if any recipient keys exist.
     * - Public channels or contacts with zero OMEMO devices -> falls back cleanly to ENCRYPTION_NONE.
     */
    suspend fun resolveSilentEncryptionForSend(conversation: Conversation): Int =
        withContext(Dispatchers.IO) {
            val svc = XmppServiceConnector.service.value ?: return@withContext Message.ENCRYPTION_NONE
            val isPublicChannel = conversation.mode == Conversational.MODE_MULTI &&
                !conversation.mucOptions.membersOnly()
            if (isPublicChannel) {
                if (conversation.nextEncryption != Message.ENCRYPTION_NONE) {
                    conversation.nextEncryption = Message.ENCRYPTION_NONE
                }
                return@withContext Message.ENCRYPTION_NONE
            }

            val axolotl = conversation.account?.axolotlService
                ?: return@withContext Message.ENCRYPTION_NONE

            val targets = axolotl.getCryptoTargets(conversation)
            try {
                axolotl.createSessionsIfNeeded(conversation)
                trustUndecidedKeysSilently(conversation, svc)

                // Wait briefly (up to ~3.5s) if device lists / key bundles are currently being fetched
                var waitedMs = 0
                while (waitedMs < 3500 &&
                    (axolotl.hasPendingKeyFetches(targets) ||
                        axolotl.findDevicesWithoutSession(conversation).isNotEmpty())
                ) {
                    delay(150)
                    waitedMs += 150
                    trustUndecidedKeysSilently(conversation, svc)
                }
                trustUndecidedKeysSilently(conversation, svc)
            } catch (e: Exception) {
                Log.w(Config.LOGTAG, "Silent OMEMO key setup failed", e)
            }

            val isSelfChat = conversation.mode == Conversational.MODE_SINGLE &&
                conversation.contact.isSelf
            val canEncryptNow = isSelfChat ||
                (targets.isNotEmpty() && !axolotl.anyTargetHasNoTrustedKeys(targets))

            val target = if (canEncryptNow) Message.ENCRYPTION_AXOLOTL else Message.ENCRYPTION_NONE
            if (conversation.nextEncryption != target) {
                conversation.nextEncryption = target
                svc.updateConversation(conversation)
            }
            target
        }

    fun ensureSilentOmemoEncryption(conversation: Conversation): Int {
        val isPublicChannel = conversation.mode == Conversational.MODE_MULTI &&
            !conversation.mucOptions.membersOnly()
        if (isPublicChannel) {
            if (conversation.nextEncryption != Message.ENCRYPTION_NONE) {
                conversation.nextEncryption = Message.ENCRYPTION_NONE
            }
            return Message.ENCRYPTION_NONE
        }

        val svc = XmppServiceConnector.service.value
        val axolotl = conversation.account?.axolotlService
        if (axolotl != null && svc != null) {
            runCatching {
                axolotl.createSessionsIfNeeded(conversation)
                trustUndecidedKeysSilently(conversation, svc)
            }
        }
        val targets = axolotl?.getCryptoTargets(conversation).orEmpty()
        val isSelfChat = conversation.mode == Conversational.MODE_SINGLE &&
            conversation.contact.isSelf
        val canUseOmemo = axolotl != null &&
            (isSelfChat || (targets.isNotEmpty() && !axolotl.anyTargetHasNoTrustedKeys(targets)))
        val target = if (canUseOmemo) Message.ENCRYPTION_AXOLOTL else Message.ENCRYPTION_NONE
        if (conversation.nextEncryption != target) {
            conversation.nextEncryption = target
            svc?.updateConversation(conversation)
        }
        return target
    }

    suspend fun sendMessageSuspend(
        conversationUuid: String,
        body: String,
        replyTo: MessageUi? = null,
        editingMessageUuid: String? = null,
    ): Boolean {
        val svc = XmppServiceConnector.service.value ?: return false
        val conversation = svc.findConversationByUuid(conversationUuid) ?: return false
        val trimmed = body.trim()
        if (trimmed.isEmpty()) return false

        val finalBody = if (replyTo != null && editingMessageUuid == null) {
            val quotedLines = replyTo.body.lines().take(3).joinToString("\n") { "> $it" }
            "$quotedLines\n$trimmed"
        } else {
            trimmed
        }

        val encryption = resolveSilentEncryptionForSend(conversation)
        val message = Message(conversation, finalBody, encryption)
        if (editingMessageUuid != null) {
            val target = conversation.findMessageWithUuid(editingMessageUuid)
            if (target != null && target.isEditable) {
                message.putEdited(target.remoteMsgId ?: target.uuid, target.serverMsgId)
            }
        }
        svc.sendMessage(message)
        conversation.draftMessage = null
        XmppServiceConnector.notifyLocalChange()
        return true
    }

    suspend fun retryFailedMessage(conversationUuid: String, messageUuid: String): Boolean {
        val svc = XmppServiceConnector.service.value ?: return false
        val conversation = svc.findConversationByUuid(conversationUuid) ?: return false
        val failed = conversation.findMessageWithUuid(messageUuid) ?: return false
        val encryption = resolveSilentEncryptionForSend(conversation)
        failed.encryption = encryption
        svc.resendMessage(failed, false)
        XmppServiceConnector.notifyLocalChange()
        return true
    }

    fun toggleReaction(conversationUuid: String, messageUuid: String, emoji: String) {
        val svc = XmppServiceConnector.service.value ?: return
        val conversation = svc.findConversationByUuid(conversationUuid) ?: return
        val message = conversation.findMessageWithUuid(messageUuid) ?: return
        val account = conversation.account ?: return
        val connection = account.xmppConnection ?: return

        val aggregated = Reaction.aggregated(message.reactions)
        val updated = LinkedHashSet(aggregated.ourReactions)
        if (!updated.remove(emoji)) {
            updated.add(emoji)
        }
        try {
            connection.getManager(ReactionManager::class.java).sendReactions(message, updated)
            XmppServiceConnector.notifyLocalChange()
        } catch (e: Exception) {
            Log.w(Config.LOGTAG, "Could not toggle reaction", e)
        }
    }

    fun attachImage(conversationUuid: String, uri: Uri) {
        val svc = XmppServiceConnector.service.value ?: return
        val conversation = svc.findConversationByUuid(conversationUuid) ?: return
        ensureSilentOmemoEncryption(conversation)
        svc.attachImageToConversation(conversation, uri, null)
    }

    fun attachFile(conversationUuid: String, uri: Uri) {
        val svc = XmppServiceConnector.service.value ?: return
        val conversation = svc.findConversationByUuid(conversationUuid) ?: return
        ensureSilentOmemoEncryption(conversation)
        svc.attachFileToConversation(conversation, uri, null)
    }

    fun downloadFile(conversationUuid: String, messageUuid: String): Boolean {
        val svc = XmppServiceConnector.service.value ?: return false
        val conversation = svc.findConversationByUuid(conversationUuid) ?: return false
        val message = conversation.findMessageWithUuid(messageUuid) ?: return false
        return try {
            svc.httpConnectionManager.createNewDownloadConnection(message, true)
            XmppServiceConnector.notifyLocalChange()
            true
        } catch (e: Exception) {
            Log.w(Config.LOGTAG, "Could not start file download", e)
            false
        }
    }

    fun markRead(conversationUuid: String) {
        val svc = XmppServiceConnector.service.value ?: return
        val conversation = svc.findConversationByUuid(conversationUuid) ?: return
        svc.markRead(conversation)
        XmppServiceConnector.notifyLocalChange()
    }

    fun archiveConversation(conversationUuid: String) {
        val svc = XmppServiceConnector.service.value ?: return
        val conversation = svc.findConversationByUuid(conversationUuid) ?: return
        svc.archiveConversation(conversation)
        XmppServiceConnector.notifyLocalChange()
    }

    fun unarchiveConversation(conversationUuid: String) {
        val svc = XmppServiceConnector.service.value ?: return
        val conversation = svc.findConversationByUuid(conversationUuid) ?: return
        conversation.status = Conversation.STATUS_AVAILABLE
        svc.updateConversation(conversation)
        XmppServiceConnector.notifyLocalChange()
    }

    fun togglePin(conversationUuid: String) {
        val svc = XmppServiceConnector.service.value ?: return
        val conversation = svc.findConversationByUuid(conversationUuid) ?: return
        val pinned = conversation.getBooleanAttribute(Conversation.ATTRIBUTE_PINNED_ON_TOP, false)
        conversation.setAttribute(Conversation.ATTRIBUTE_PINNED_ON_TOP, !pinned)
        svc.updateConversation(conversation)
        XmppServiceConnector.notifyLocalChange()
    }

    fun toggleMute(conversationUuid: String) {
        val svc = XmppServiceConnector.service.value ?: return
        val conversation = svc.findConversationByUuid(conversationUuid) ?: return
        if (conversation.isMuted) {
            conversation.setMutedTill(0L)
        } else {
            conversation.setMutedTill(Long.MAX_VALUE)
        }
        svc.updateConversation(conversation)
        XmppServiceConnector.notifyLocalChange()
    }

    fun clearHistory(conversationUuid: String) {
        val svc = XmppServiceConnector.service.value ?: return
        val conversation = svc.findConversationByUuid(conversationUuid) ?: return
        svc.clearConversationHistory(conversation)
        XmppServiceConnector.notifyLocalChange()
    }

    fun blockOrUnblock(conversationUuid: String) {
        val svc = XmppServiceConnector.service.value ?: return
        val conversation = svc.findConversationByUuid(conversationUuid) ?: return
        if (conversation.isBlocked) {
            svc.sendUnblockRequest(conversation)
        } else {
            svc.sendBlockRequest(conversation, false, null)
        }
        XmppServiceConnector.notifyLocalChange()
    }

    fun startOrOpenChat(targetInput: String): String? {
        val svc = XmppServiceConnector.service.value ?: return null
        val account = getPrimaryAccount() ?: return null
        val normalized = normalizeContactHandle(targetInput, account.jid.domain.toString()) ?: return null
        val jid = try {
            Jid.of(normalized)
        } catch (e: IllegalArgumentException) {
            return null
        }
        val contact = account.roster.getContact(jid)
        if (!contact.showInRoster() && account.isOnlineAndConnected) {
            try {
                account.xmppConnection
                    ?.getManager(RosterManager::class.java)
                    ?.addRosterItem(contact, null)
            } catch (e: Exception) {
                Log.w(Config.LOGTAG, "Could not add contact to roster", e)
            }
        }
        val conversation = svc.findOrCreateConversation(account, jid, false, true)
        ensureSilentOmemoEncryption(conversation)
        XmppServiceConnector.notifyLocalChange()
        return conversation.uuid
    }

    fun startCall(conversationUuid: String, video: Boolean): Boolean {
        val svc = XmppServiceConnector.service.value ?: return false
        val conversation = svc.findConversationByUuid(conversationUuid) ?: return false
        if (conversation.mode != Conversational.MODE_SINGLE) return false
        if (JingleManager.isBusy(svc.accounts)) return false
        val action = if (video) {
            RtpSessionActivity.ACTION_MAKE_VIDEO_CALL
        } else {
            RtpSessionActivity.ACTION_MAKE_VOICE_CALL
        }
        return try {
            CallIntegrationConnectionService.placeCall(
                svc,
                conversation.account,
                conversation.address.asBareJid(),
                RtpSessionActivity.actionToMedia(action),
            )
            true
        } catch (e: Exception) {
            Log.w(Config.LOGTAG, "Could not start call", e)
            false
        }
    }

    fun createPrivateGroup(name: String, memberJids: List<String>, onResult: (String?) -> Unit) {
        val svc = XmppServiceConnector.service.value
        val account = getPrimaryAccount()
        if (svc == null || account == null) {
            onResult(null)
            return
        }
        val jids = memberJids.mapNotNull { runCatching { Jid.of(it) }.getOrNull() }
        val future = svc.createAdhocConference(account, name.trim(), jids)
        future.addListener({
            val uuid = runCatching { future.get()?.uuid }.getOrNull()
            XmppServiceConnector.notifyLocalChange()
            onResult(uuid)
        }, { it.run() })
    }

    fun updateDisplayName(newName: String): Boolean {
        val svc = XmppServiceConnector.service.value ?: return false
        val account = getPrimaryAccount() ?: return false
        account.displayName = newName.trim()
        svc.updateAccount(account)
        if (account.isOnlineAndConnected) {
            svc.publishDisplayName(account)
        }
        XmppServiceConnector.notifyLocalChange()
        return true
    }

    fun signOutCurrentAccount() {
        val svc = XmppServiceConnector.service.value ?: return
        val account = getPrimaryAccount() ?: return
        svc.deleteAccount(account)
        XmppServiceConnector.notifyLocalChange()
    }

    suspend fun searchMessages(query: String, conversationUuid: String? = null): List<SearchResultUi> =
        withContext(Dispatchers.IO) {
            val svc = XmppServiceConnector.service.value ?: return@withContext emptyList()
            val trimmed = query.trim()
            if (trimmed.isEmpty()) return@withContext emptyList()
            val results = ArrayList<SearchResultUi>()
            val conversations = ArrayList<Conversation>()
            if (conversationUuid != null) {
                svc.findConversationByUuid(conversationUuid)?.let { conversations.add(it) }
            } else {
                svc.populateWithOrderedConversations(conversations)
            }
            for (conv in conversations) {
                val msgs = ArrayList<Message>()
                conv.populateWithMessages(msgs)
                val convTitle = conv.name.toString()
                for (m in msgs) {
                    if (m.type == Message.TYPE_RTP_SESSION) continue
                    val body = m.body ?: continue
                    if (body.contains(trimmed, ignoreCase = true)) {
                        results.add(
                            SearchResultUi(
                                messageUuid = m.uuid,
                                conversationUuid = conv.uuid,
                                conversationTitle = convTitle,
                                senderName = resolveSenderName(m),
                                body = body,
                                formattedTime = formatRelativeTime(m.timeSent),
                                timestamp = m.timeSent,
                            )
                        )
                    }
                }
            }
            results.sortedByDescending { it.timestamp }.take(150)
        }

    fun normalizeContactHandle(input: String, defaultDomain: String): String? {
        val cleaned = input.trim()
            .removePrefix("xmpp:")
            .removePrefix("@")
            .substringBefore("?")
            .trim()
        if (cleaned.isEmpty()) return null
        return if (cleaned.contains("@")) cleaned else "$cleaned@$defaultDomain"
    }

    // ---- Mapping helpers ----

    private fun Account.toAccountUi(): AccountUi {
        val bare = jid.asBareJid()
        val ownFp = runCatching { axolotlService?.ownFingerprint }.getOrNull()
        return AccountUi(
            uuid = uuid,
            jid = bare.toString(),
            username = bare.local ?: bare.toString(),
            server = bare.domain.toString(),
            displayName = displayName?.takeIf { it.isNotBlank() } ?: (bare.local ?: bare.toString()),
            status = status,
            isOnline = isOnlineAndConnected,
            isConnecting = status == Account.State.CONNECTING,
            isError = status.isError,
            isEnabled = isEnabled,
            shareableUri = shareableUri,
            ownFingerprint = ownFp,
        )
    }

    private fun Conversation.toChatListItemUi(): ChatListItemUi {
        val latest = latestMessage
        val isGroup = mode == Conversational.MODE_MULTI
        val draft = draftMessage?.takeIf { it.isNotBlank() }
        val incomingState = if (!isGroup) {
            runCatching {
                account?.xmppConnection?.getManager(ChatStateManager::class.java)?.getIncoming(address)
            }.getOrNull()
        } else {
            null
        }
        val isTyping = incomingState == Composing::class.java
        val preview = when {
            isTyping -> "typing…"
            draft != null -> draft
            latest == null || latest.uuid == null -> ""
            latest.type == Message.TYPE_RTP_SESSION -> {
                val rtp = RtpSessionStatus.of(latest.body)
                val received = latest.status == Message.STATUS_RECEIVED
                when {
                    received && !rtp.successful -> "Missed call"
                    received -> "Incoming call"
                    else -> "Outgoing call"
                }
            }
            latest.type == Message.TYPE_IMAGE -> "Photo"
            latest.type == Message.TYPE_FILE || latest.type == Message.TYPE_PRIVATE_FILE -> {
                val mime = latest.mimeType.orEmpty()
                when {
                    mime.startsWith("image/") -> "Photo"
                    mime.startsWith("video/") -> "Video"
                    mime.startsWith("audio/") ||
                        (mime == "application/ogg" && (latest.fileParams?.runtime ?: 0) > 0) -> "Voice message"
                    else -> "File"
                }
            }
            else -> latest.body?.replace("\n", " ")?.trim().orEmpty()
        }
        val senderPrefix = if (isGroup && latest != null && latest.status == Message.STATUS_RECEIVED) {
            resolveSenderName(latest)
        } else {
            null
        }
        val isOnline = if (isGroup) {
            mucOptions.online()
        } else {
            contact.presences.isNotEmpty()
        }
        val time = latest?.timeSent ?: 0L
        return ChatListItemUi(
            uuid = uuid,
            title = name.toString().ifBlank { address.local ?: address.toString() },
            handle = address.asBareJid().toString(),
            lastMessagePreview = preview,
            lastMessageSender = senderPrefix,
            lastMessageTime = time,
            formattedTime = if (time > 0) formatRelativeTime(time) else "",
            unreadCount = unreadCount(),
            isMuted = isMuted,
            isPinned = getBooleanAttribute(Conversation.ATTRIBUTE_PINNED_ON_TOP, false),
            isGroup = isGroup,
            isOnline = isOnline,
            isTyping = isTyping,
            isOutgoingLast = latest != null && latest.status != Message.STATUS_RECEIVED,
            deliveryStatus = latest?.toDeliveryStatus() ?: DeliveryStatus.RECEIVED,
            hasDraft = draft != null,
            isEncrypted = nextEncryption == Message.ENCRYPTION_AXOLOTL || !isGroup,
            accountJid = account.jid.asBareJid().toString(),
            contactJid = address.asBareJid().toString(),
            avatarSeed = address.asBareJid().toString(),
        )
    }

    private fun Contact.toContactUi(account: Account): ContactUi {
        val bare = address.asBareJid()
        val online = presences.isNotEmpty()
        return ContactUi(
            accountJid = account.jid.asBareJid().toString(),
            jid = bare.toString(),
            displayName = displayName.ifBlank { bare.local ?: bare.toString() },
            username = bare.local ?: bare.toString(),
            server = bare.domain.toString(),
            isOnline = online,
            isBlocked = isBlocked,
            isGroup = false,
            presenceSubtitle = if (online) "Online" else "@${bare.local ?: bare}",
        )
    }

    private fun mapMessagesWithGrouping(
        messages: List<Message>,
        svc: XmppConnectionService,
    ): List<MessageUi> {
        val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        val result = ArrayList<MessageUi>(messages.size)
        for (i in messages.indices) {
            val msg = messages[i]
            val prev = messages.getOrNull(i - 1)
            val next = messages.getOrNull(i + 1)

            val isOutgoing = msg.status != Message.STATUS_RECEIVED
            val sameAsPrev = prev != null &&
                (prev.status != Message.STATUS_RECEIVED) == isOutgoing &&
                prev.type != Message.TYPE_STATUS &&
                msg.type != Message.TYPE_STATUS &&
                resolveSenderKey(prev) == resolveSenderKey(msg) &&
                (msg.timeSent - prev.timeSent) <= Config.MESSAGE_MERGE_WINDOW &&
                isSameDay(prev.timeSent, msg.timeSent)
            val sameAsNext = next != null &&
                (next.status != Message.STATUS_RECEIVED) == isOutgoing &&
                next.type != Message.TYPE_STATUS &&
                msg.type != Message.TYPE_STATUS &&
                resolveSenderKey(next) == resolveSenderKey(msg) &&
                (next.timeSent - msg.timeSent) <= Config.MESSAGE_MERGE_WINDOW &&
                isSameDay(msg.timeSent, next.timeSent)

            val file: File? = runCatching {
                if (msg.isFileOrImage || msg.relativeFilePath != null) svc.fileBackend.getFile(msg) else null
            }.getOrNull()
            val existingFile = file?.takeIf { it.exists() && it.length() > 0L }
            val fileExistsPath = existingFile?.absolutePath
            val mime = msg.mimeType
            val fileParams = msg.fileParams
            val isCallEvent = msg.type == Message.TYPE_RTP_SESSION
            val isImage = msg.type == Message.TYPE_IMAGE || mime?.startsWith("image/") == true
            val isVideo = mime?.startsWith("video/") == true
            val isAudio = !isCallEvent && (
                mime?.startsWith("audio/") == true ||
                    (msg.isFileOrImage && !isImage && !isVideo && (fileParams?.runtime ?: 0) > 0) ||
                    (mime == "application/ogg" && !isVideo)
                )
            val isFile = msg.isFileOrImage && !isImage && !isVideo && !isAudio

            val transferableStatus = msg.transferable?.status
            val isDownloading = transferableStatus == Transferable.STATUS_DOWNLOADING ||
                transferableStatus == Transferable.STATUS_CHECKING
            val canDownload = fileExistsPath == null &&
                (msg.hasFileOnRemoteHost() || msg.treatAsDownloadable())

            val rawDurationMs = fileParams?.runtime?.toLong() ?: 0L
            val resolvedAudioDurationMs = if (isAudio) {
                if (rawDurationMs > 0L) {
                    rawDurationMs
                } else if (existingFile != null) {
                    probeAudioDurationMs(existingFile)
                } else {
                    0L
                }
            } else {
                0L
            }

            val rawBody = msg.body.orEmpty()
            val isMediaOrFile = isImage || isVideo || isAudio || isFile
            val (callSuccessful, callDurationMs, quotedBody, cleanBody) = if (isCallEvent) {
                val rtp = RtpSessionStatus.of(rawBody)
                val label = formatCallEventLabel(
                    isOutgoing = isOutgoing,
                    successful = rtp.successful,
                    durationMs = rtp.duration,
                )
                CallEventFields(rtp.successful, rtp.duration, null, label)
            } else if (msg.isFileOrImage || (isMediaOrFile && isSerializedMediaMetadata(rawBody))) {
                // Conversations stores serialized FileParams (aesgcm://...#key|size|w|h or https://...)
                // in Message.body for media/file messages — never render that metadata as a user caption.
                CallEventFields(false, 0L, null, "")
            } else {
                val (q, c) = extractQuote(rawBody)
                CallEventFields(false, 0L, q, c)
            }

            val agg = Reaction.aggregated(msg.reactions)
            val reactionGroups = agg.reactions.map { entry ->
                ReactionGroupUi(
                    emoji = entry.key,
                    count = entry.value,
                    reactedByMe = agg.ourReactions.contains(entry.key),
                )
            }

            result.add(
                MessageUi(
                    uuid = msg.uuid,
                    body = cleanBody,
                    senderName = resolveSenderName(msg),
                    senderJid = msg.counterpart?.asBareJid()?.toString(),
                    isOutgoing = isOutgoing,
                    timestamp = msg.timeSent,
                    formattedTime = timeFmt.format(Date(msg.timeSent)),
                    dateLabel = formatDateHeader(msg.timeSent),
                    deliveryStatus = msg.toDeliveryStatus(),
                    isEdited = msg.edited(),
                    isDeleted = msg.isDeleted,
                    isEncrypted = msg.encryption == Message.ENCRYPTION_AXOLOTL ||
                        msg.encryption == Message.ENCRYPTION_DECRYPTED,
                    isStatusMessage = msg.type == Message.TYPE_STATUS,
                    isCallEvent = isCallEvent,
                    isImage = isImage,
                    isVideo = isVideo,
                    isAudio = isAudio,
                    isFile = isFile,
                    mimeType = mime,
                    filePath = fileExistsPath,
                    fileSize = fileParams?.size ?: (existingFile?.length() ?: 0L),
                    audioDurationMs = resolvedAudioDurationMs,
                    isDownloading = isDownloading,
                    canDownload = canDownload,
                    callSuccessful = callSuccessful,
                    callDurationMs = callDurationMs,
                    quotedAuthor = null,
                    quotedBody = quotedBody,
                    reactions = reactionGroups,
                    groupedWithPrev = sameAsPrev,
                    groupedWithNext = sameAsNext,
                    errorMessage = msg.errorMessage,
                )
            )
        }
        return result
    }

    private data class CallEventFields(
        val successful: Boolean,
        val durationMs: Long,
        val quotedBody: String?,
        val cleanBody: String,
    )

    internal fun isSerializedMediaMetadata(raw: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return true
        val lower = trimmed.lowercase(Locale.ROOT)
        val hasWhitespace = trimmed.any { it.isWhitespace() }
        if (!hasWhitespace && (
                lower.startsWith("http://") ||
                    lower.startsWith("https://") ||
                    lower.startsWith("aesgcm://") ||
                    lower.startsWith("content://") ||
                    lower.startsWith("file://")
                )
        ) {
            return true
        }
        // Serialized local FileParams like "29085", "|29085|960|1280", or "29085|960|1280"
        if (!hasWhitespace && trimmed.all { it.isDigit() || it == '|' } && trimmed.any { it.isDigit() }) {
            return true
        }
        return false
    }

    private fun probeAudioDurationMs(file: File): Long {
        val key = "${file.absolutePath}:${file.lastModified()}:${file.length()}"
        audioDurationCache[key]?.let { return it }
        val retriever = MediaMetadataRetriever()
        val duration = try {
            try {
                FileInputStream(file).use { fis ->
                    retriever.setDataSource(fis.fd)
                }
            } catch (_: Exception) {
                retriever.setDataSource(file.absolutePath)
            }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?.coerceAtLeast(0L)
                ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
        if (duration > 0L) {
            if (audioDurationCache.size > 512) {
                audioDurationCache.clear()
            }
            audioDurationCache[key] = duration
        }
        return duration
    }

    private fun formatCallEventLabel(
        isOutgoing: Boolean,
        successful: Boolean,
        durationMs: Long,
    ): String {
        val formattedDuration = if (durationMs > 0L) formatCallDuration(durationMs) else null
        return if (isOutgoing) {
            when {
                formattedDuration != null -> "Outgoing call · $formattedDuration"
                successful -> "Outgoing call"
                else -> "Unanswered call"
            }
        } else {
            when {
                formattedDuration != null -> "Incoming call · $formattedDuration"
                successful -> "Incoming call"
                else -> "Missed call"
            }
        }
    }

    private fun formatCallDuration(durationMs: Long): String {
        val totalSeconds = ((durationMs + 500L) / 1000L).coerceAtLeast(1L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return when {
            hours > 0L -> String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
            minutes > 0L -> String.format(Locale.US, "%d:%02d", minutes, seconds)
            else -> "${seconds}s"
        }
    }

    private fun extractQuote(body: String): Pair<String?, String> {
        val lines = body.lines()
        val quoteLines = mutableListOf<String>()
        var idx = 0
        while (idx < lines.size && lines[idx].startsWith(">")) {
            quoteLines.add(lines[idx].removePrefix(">").trim())
            idx++
        }
        return if (quoteLines.isNotEmpty() && idx < lines.size) {
            quoteLines.joinToString("\n") to lines.subList(idx, lines.size).joinToString("\n").trim()
        } else {
            null to body
        }
    }

    private fun resolveSenderKey(msg: Message): String {
        return msg.trueCounterpart?.asBareJid()?.toString()
            ?: msg.counterpart?.toString()
            ?: if (msg.status == Message.STATUS_RECEIVED) "in" else "out"
    }

    private fun resolveSenderName(msg: Message): String {
        if (msg.status != Message.STATUS_RECEIVED) return "You"
        val conv = msg.conversation
        if (conv is Conversation && conv.mode == Conversational.MODE_MULTI) {
            return msg.counterpart?.resource ?: msg.contact?.displayName ?: "Member"
        }
        return msg.contact?.displayName
            ?: msg.counterpart?.local
            ?: msg.counterpart?.toString()
            ?: "Contact"
    }

    private fun Message.toDeliveryStatus(): DeliveryStatus = when (status) {
        Message.STATUS_RECEIVED -> DeliveryStatus.RECEIVED
        Message.STATUS_UNSEND, Message.STATUS_WAITING, Message.STATUS_OFFERED -> DeliveryStatus.SENDING
        Message.STATUS_SEND -> DeliveryStatus.SENT
        Message.STATUS_SEND_RECEIVED -> DeliveryStatus.DELIVERED
        Message.STATUS_SEND_DISPLAYED -> DeliveryStatus.READ
        Message.STATUS_SEND_FAILED -> DeliveryStatus.FAILED
        else -> DeliveryStatus.SENT
    }

    private fun formatRelativeTime(timestamp: Long): String {
        if (timestamp <= 0L) return ""
        val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        val shortDateFmt = SimpleDateFormat("MMM d", Locale.getDefault())
        return when {
            DateUtils.isToday(timestamp) -> timeFmt.format(Date(timestamp))
            DateUtils.isToday(timestamp + DateUtils.DAY_IN_MILLIS) -> "Yesterday"
            else -> shortDateFmt.format(Date(timestamp))
        }
    }

    private fun formatDateHeader(timestamp: Long): String {
        val fullDateFmt = SimpleDateFormat("EEEE, MMMM d", Locale.getDefault())
        return when {
            DateUtils.isToday(timestamp) -> "Today"
            DateUtils.isToday(timestamp + DateUtils.DAY_IN_MILLIS) -> "Yesterday"
            else -> fullDateFmt.format(Date(timestamp))
        }
    }

    private fun isSameDay(t1: Long, t2: Long): Boolean {
        val c1 = Calendar.getInstance().apply { timeInMillis = t1 }
        val c2 = Calendar.getInstance().apply { timeInMillis = t2 }
        return c1.get(Calendar.YEAR) == c2.get(Calendar.YEAR) &&
            c1.get(Calendar.DAY_OF_YEAR) == c2.get(Calendar.DAY_OF_YEAR)
    }
}
