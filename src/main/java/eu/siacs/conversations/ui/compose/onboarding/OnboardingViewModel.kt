package eu.siacs.conversations.ui.compose.onboarding

import android.content.Context
import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import eu.siacs.conversations.Config
import eu.siacs.conversations.data.CaptchaChallenge
import eu.siacs.conversations.data.XmppServiceConnector
import eu.siacs.conversations.entities.Account
import eu.siacs.conversations.http.HttpConnectionManager
import eu.siacs.conversations.xmpp.Jid
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request

enum class OnboardingStep {
    WELCOME,
    SERVER_PICKER,
    AUTH,
}

enum class AuthMode {
    SIGN_UP,
    SIGN_IN,
}

@Immutable
data class OnboardingUiState(
    val step: OnboardingStep = OnboardingStep.WELCOME,
    val authMode: AuthMode = AuthMode.SIGN_UP,
    val serverDomain: String = "",
    val serverInputText: String = "",
    val username: String = "",
    val displayName: String = "",
    val password: String = "",
    val autoGeneratePassword: Boolean = false,
    val inviteCode: String = "",
    val fixedUsername: Boolean = false,
    val inviteContactJid: String? = null,
    val isResolvingInvite: Boolean = false,
    val isConnecting: Boolean = false,
    val statusText: String? = null,
    val errorMessage: String? = null,
    val captcha: CaptchaChallenge? = null,
    val captchaAnswer: String = "",
    val completed: Boolean = false,
)

class OnboardingViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(OnboardingUiState())
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    private var pendingAccountJid: Jid? = null

    init {
        viewModelScope.launch {
            combine(
                XmppServiceConnector.service,
                XmppServiceConnector.accountTick,
            ) { svc, _ -> svc }.collect { svc ->
                val targetJid = pendingAccountJid ?: return@collect
                val account = svc?.findAccountByJid(targetJid) ?: return@collect
                handleAccountStateUpdate(account)
            }
        }

        viewModelScope.launch {
            XmppServiceConnector.captchaChallenge.collect { challenge ->
                val target = pendingAccountJid?.asBareJid()?.toString()
                if (target != null && target == challenge.accountJid) {
                    _uiState.update {
                        it.copy(
                            captcha = challenge,
                            captchaAnswer = "",
                            statusText = "Complete verification to continue",
                        )
                    }
                }
            }
        }
    }

    /**
     * Parses an incoming QR scan result, deep link, or pasted invite URL.
     * If it's an https:// web invite page (such as a Snikket invite landing page),
     * resolves the HTTP Link header / embedded xmpp: URI so the exact server domain
     * and invite token are set automatically.
     */
    fun applyIncomingInviteOrUri(context: Context, rawUri: String) {
        val candidate = ServerInputParser.extractUrlFromText(rawUri) ?: rawUri.trim()
        if (candidate.isEmpty()) return

        val needsHttpResolution =
            (candidate.startsWith("https://", ignoreCase = true) ||
                candidate.startsWith("http://", ignoreCase = true)) &&
                !candidate.contains("#xmpp:", ignoreCase = true)

        if (!needsHttpResolution) {
            val parsed = ServerInputParser.parse(candidate) ?: return
            applyParsedInvite(parsed)
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isResolvingInvite = true,
                    errorMessage = null,
                )
            }
            val resolvedXmppUri = resolveHttpInviteToXmppUri(context, candidate)
            val parsed = (resolvedXmppUri?.let { ServerInputParser.parse(it) })
                ?: ServerInputParser.parse(candidate)
            _uiState.update { it.copy(isResolvingInvite = false) }
            if (parsed != null) {
                applyParsedInvite(parsed)
            } else {
                _uiState.update {
                    it.copy(errorMessage = "Could not read that invite link. Check the link and try again.")
                }
            }
        }
    }

    private fun applyParsedInvite(parsed: ParsedServerInput) {
        _uiState.update { state ->
            state.copy(
                step = OnboardingStep.AUTH,
                authMode = if (parsed.isRegistrationInvite) AuthMode.SIGN_UP else state.authMode,
                serverDomain = parsed.serverDomain,
                serverInputText = parsed.serverDomain,
                username = parsed.username ?: state.username,
                fixedUsername = parsed.username != null && parsed.preAuthToken != null,
                inviteCode = parsed.preAuthToken ?: state.inviteCode,
                inviteContactJid = parsed.inviteContactJid ?: state.inviteContactJid,
                isResolvingInvite = false,
                errorMessage = null,
            )
        }
    }

    private suspend fun resolveHttpInviteToXmppUri(context: Context, url: String): String? =
        withContext(Dispatchers.IO) {
            try {
                val client = HttpConnectionManager.okHttpClient(context)
                // 1) Fast HEAD check for RFC 8288 Link: <xmpp:...>; rel="alternate" (Snikket/XEP-0401)
                val headReq = Request.Builder().url(url).head().build()
                client.newCall(headReq).execute().use { response ->
                    val linkHeaders = response.headers("Link")
                    for (header in linkHeaders) {
                        val match = LINK_XMPP_REGEX.find(header)
                        if (match != null) {
                            return@withContext match.groupValues[1]
                        }
                    }
                }
                // 2) Fallback GET to inspect landing page HTML for an xmpp: invite URI
                val getReq = Request.Builder().url(url).get().build()
                client.newCall(getReq).execute().use { response ->
                    if (!response.isSuccessful) return@withContext null
                    val linkHeaders = response.headers("Link")
                    for (header in linkHeaders) {
                        val match = LINK_XMPP_REGEX.find(header)
                        if (match != null) {
                            return@withContext match.groupValues[1]
                        }
                    }
                    val body = response.body.string().take(32_768)
                    val htmlMatch = HTML_XMPP_REGEX.find(body)
                    if (htmlMatch != null) {
                        return@withContext htmlMatch.value.replace("&amp;", "&")
                    }
                }
            } catch (e: Exception) {
                Log.d(Config.LOGTAG, "Could not resolve HTTP invite link $url", e)
            }
            null
        }

    fun openServerPicker(mode: AuthMode? = null) {
        _uiState.update {
            it.copy(
                step = OnboardingStep.SERVER_PICKER,
                authMode = mode ?: it.authMode,
                serverInputText = it.serverDomain,
                errorMessage = null,
            )
        }
    }

    fun backToWelcome() {
        cancelPendingAttempt()
        _uiState.update {
            it.copy(
                step = OnboardingStep.WELCOME,
                isConnecting = false,
                isResolvingInvite = false,
                statusText = null,
                errorMessage = null,
                captcha = null,
            )
        }
    }

    fun setAuthMode(mode: AuthMode) {
        _uiState.update {
            it.copy(
                authMode = mode,
                errorMessage = null,
            )
        }
    }

    fun onServerInputChanged(value: String) {
        _uiState.update { it.copy(serverInputText = value, errorMessage = null) }
    }

    fun confirmServerInput(context: Context) {
        val raw = _uiState.value.serverInputText.trim()
        if (raw.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Enter your server address or paste an invite link.") }
            return
        }
        val extractedUrl = ServerInputParser.extractUrlFromText(raw)
        if (extractedUrl != null &&
            (extractedUrl.startsWith("http://", ignoreCase = true) ||
                extractedUrl.startsWith("https://", ignoreCase = true))
        ) {
            applyIncomingInviteOrUri(context, extractedUrl)
            return
        }
        val parsed = ServerInputParser.parse(raw)
        if (parsed == null) {
            _uiState.update {
                it.copy(errorMessage = "That doesn't look like a valid server address (for example: chat.example.org).")
            }
            return
        }
        applyParsedInvite(parsed)
    }

    fun onUsernameChanged(value: String) {
        // Smartly split full handle if user pastes alice@myserver.org
        if (value.contains("@")) {
            val parsed = ServerInputParser.parse(value)
            if (parsed != null && parsed.username != null) {
                _uiState.update {
                    it.copy(
                        username = parsed.username,
                        serverDomain = parsed.serverDomain,
                        errorMessage = null,
                    )
                }
                return
            }
        }
        _uiState.update { it.copy(username = value.replace(" ", ""), errorMessage = null) }
    }

    fun onDisplayNameChanged(value: String) {
        _uiState.update { it.copy(displayName = value, errorMessage = null) }
    }

    fun onPasswordChanged(value: String) {
        _uiState.update { it.copy(password = value, errorMessage = null) }
    }

    fun resetAfterCompletion() {
        cancelPendingAttempt()
        _uiState.value = OnboardingUiState()
    }

    fun onAutoGeneratePasswordChanged(enabled: Boolean) {
        _uiState.update { it.copy(autoGeneratePassword = enabled, errorMessage = null) }
    }

    fun onInviteCodeChanged(context: Context, value: String) {
        // If user pastes a full invite link into the invite code box, resolve & parse it seamlessly!
        if (value.contains("://") || value.startsWith("xmpp:", ignoreCase = true)) {
            applyIncomingInviteOrUri(context, value)
            return
        }
        _uiState.update { it.copy(inviteCode = value.trim(), errorMessage = null) }
    }

    fun onCaptchaAnswerChanged(value: String) {
        _uiState.update { it.copy(captchaAnswer = value) }
    }

    fun submitCaptcha() {
        val state = _uiState.value
        val challenge = state.captcha ?: return
        val svc = XmppServiceConnector.service.value ?: return
        val targetJid = pendingAccountJid ?: return
        val account = svc.findAccountByJid(targetJid) ?: return

        _uiState.update { it.copy(captcha = null, statusText = "Verifying…") }
        account.xmppConnection?.register(challenge.data, state.captchaAnswer.trim())
    }

    fun dismissCaptcha() {
        val targetJid = pendingAccountJid
        val svc = XmppServiceConnector.service.value
        if (targetJid != null && svc != null) {
            svc.findAccountByJid(targetJid)?.xmppConnection?.cancelRegistration()
        }
        cancelPendingAttempt()
        _uiState.update {
            it.copy(
                captcha = null,
                isConnecting = false,
                statusText = null,
            )
        }
    }

    fun submitAuth() {
        val state = _uiState.value
        val svc = XmppServiceConnector.service.value
        if (svc == null) {
            _uiState.update { it.copy(errorMessage = "Starting messaging service… try again in a moment.") }
            return
        }

        val domain = state.serverDomain.trim().lowercase()
        if (domain.isEmpty()) {
            _uiState.update {
                it.copy(
                    step = OnboardingStep.SERVER_PICKER,
                    errorMessage = "Please enter your server address or scan an invite QR code.",
                )
            }
            return
        }

        val cleanUser = state.username.trim().lowercase()
        if (cleanUser.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Please choose a username.") }
            return
        }

        val isSignUp = state.authMode == AuthMode.SIGN_UP
        val passwordToUse = when {
            state.password.isEmpty() -> {
                _uiState.update { it.copy(errorMessage = "Please enter a password.") }
                return
            }
            isSignUp && state.password.length < 6 -> {
                _uiState.update { it.copy(errorMessage = "Use a password with at least 6 characters.") }
                return
            }
            else -> state.password
        }

        val jid = try {
            Jid.ofLocalAndDomain(cleanUser, domain)
        } catch (_: IllegalArgumentException) {
            _uiState.update {
                it.copy(errorMessage = "Username contains unsupported characters. Try letters, numbers, dots, or underscores.")
            }
            return
        }

        cancelPendingAttempt()

        val existing = svc.findAccountByJid(jid)
        if (existing != null) {
            existing.password = passwordToUse
            existing.setOption(Account.OPTION_DISABLED, false)
            existing.setOption(Account.OPTION_REGISTER, isSignUp)
            if (isSignUp && state.inviteCode.isNotBlank()) {
                existing.setKey(Account.KEY_PRE_AUTH_REGISTRATION_TOKEN, state.inviteCode.trim())
            }
            if (state.displayName.isNotBlank()) {
                existing.displayName = state.displayName.trim()
            }
            svc.updateAccount(existing)
        } else {
            val fresh = Account(jid, passwordToUse)
            fresh.setOption(Account.OPTION_REGISTER, isSignUp)
            fresh.setOption(Account.OPTION_DISABLED, false)
            fresh.setOption(Account.OPTION_MAGIC_CREATE, isSignUp)
            fresh.setOption(Account.OPTION_FIXED_USERNAME, state.fixedUsername)
            if (isSignUp && state.inviteCode.isNotBlank()) {
                fresh.setKey(Account.KEY_PRE_AUTH_REGISTRATION_TOKEN, state.inviteCode.trim())
            }
            if (state.displayName.isNotBlank()) {
                fresh.displayName = state.displayName.trim()
            }
            svc.createAccount(fresh)
        }

        pendingAccountJid = jid
        _uiState.update {
            it.copy(
                isConnecting = true,
                errorMessage = null,
                statusText = if (isSignUp) "Creating your account on $domain…" else "Signing in to $domain…",
            )
        }
    }

    private fun handleAccountStateUpdate(account: Account) {
        val state = _uiState.value
        val status = account.status
        when {
            status == Account.State.ONLINE || status == Account.State.REGISTRATION_SUCCESSFUL -> {
                val svc = XmppServiceConnector.service.value
                if (state.displayName.isNotBlank() && account.displayName != state.displayName.trim()) {
                    account.displayName = state.displayName.trim()
                    svc?.updateAccount(account)
                }
                if (status == Account.State.ONLINE && state.displayName.isNotBlank()) {
                    svc?.publishDisplayName(account)
                }
                // Automatically add the friend who invited us so they appear right in Chats!
                val inviterRaw = state.inviteContactJid
                if (!inviterRaw.isNullOrBlank() && svc != null) {
                    runCatching {
                        val inviterJid = Jid.of(inviterRaw).asBareJid()
                        if (inviterJid != account.jid.asBareJid()) {
                            val contact = account.roster.getContact(inviterJid)
                            if (!contact.showInRoster()) {
                                val preAuth = state.inviteCode.takeIf { it.isNotBlank() }
                                if (preAuth != null) {
                                    svc.createContact(contact, preAuth)
                                } else {
                                    svc.createContact(contact)
                                }
                            }
                            svc.findOrCreateConversation(account, inviterJid, false, true)
                        }
                    }
                }
                pendingAccountJid = null
                _uiState.update {
                    it.copy(
                        isConnecting = false,
                        statusText = null,
                        errorMessage = null,
                        captcha = null,
                        completed = true,
                    )
                }
            }
            status == Account.State.CONNECTING -> {
                _uiState.update {
                    it.copy(
                        isConnecting = true,
                        statusText = if (it.authMode == AuthMode.SIGN_UP) {
                            "Setting up your encrypted chat…"
                        } else {
                            "Connecting securely…"
                        },
                    )
                }
            }
            status.isError -> {
                val serverDetail = account.xmppConnection?.lastRegistrationErrorMessage
                    ?.takeIf { it.isNotBlank() }
                val friendly = serverDetail ?: ServerInputParser.friendlyErrorMessage(
                    state = status,
                    isSignUp = state.authMode == AuthMode.SIGN_UP,
                )
                val svc = XmppServiceConnector.service.value
                if (!account.isOptionSet(Account.OPTION_LOGGED_IN_SUCCESSFULLY)) {
                    svc?.deleteAccount(account)
                }
                pendingAccountJid = null
                _uiState.update {
                    it.copy(
                        isConnecting = false,
                        statusText = null,
                        captcha = null,
                        errorMessage = friendly,
                    )
                }
            }
        }
    }

    private fun cancelPendingAttempt() {
        val targetJid = pendingAccountJid ?: return
        val svc = XmppServiceConnector.service.value
        val account = svc?.findAccountByJid(targetJid)
        if (account != null && !account.isOptionSet(Account.OPTION_LOGGED_IN_SUCCESSFULLY)) {
            svc.deleteAccount(account)
        }
        pendingAccountJid = null
    }

    companion object {
        private val LINK_XMPP_REGEX = Regex("""<(xmpp:[^>]+)>""", RegexOption.IGNORE_CASE)
        private val HTML_XMPP_REGEX = Regex("""xmpp:[^\s"'<>]+""", RegexOption.IGNORE_CASE)
    }
}
