package eu.siacs.conversations.ui.compose.onboarding

import eu.siacs.conversations.entities.Account
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

data class ParsedServerInput(
    val serverDomain: String,
    val username: String? = null,
    val preAuthToken: String? = null,
    val isRegistrationInvite: Boolean = false,
    val inviteContactJid: String? = null,
)

/**
 * Parses human-friendly server addresses, full handles, xmpp: URIs, https:// invite links,
 * or pasted share messages containing an invite link without exposing XMPP/JID jargon.
 */
object ServerInputParser {

    private val EMBEDDED_URI_REGEX = Regex("""(xmpp:[^\s"'<>]+|https?://[^\s"'<>]+)""", RegexOption.IGNORE_CASE)

    /**
     * Extracts the first xmpp: or https:// URL from a pasted invite message if the input
     * contains surrounding prose (e.g. "Join me on Snikket: https://...").
     */
    fun extractUrlFromText(rawInput: String): String? {
        val match = EMBEDDED_URI_REGEX.find(rawInput) ?: return null
        return match.value.trimEnd('.', ',', ')', ']', '!', '?')
    }

    fun parse(rawInput: String): ParsedServerInput? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null

        // If user pasted a full share message containing a link, extract and parse the link
        if (trimmed.contains(" ") || trimmed.contains("\n")) {
            val extracted = extractUrlFromText(trimmed)
            if (extracted != null) {
                return parse(extracted)
            }
        }

        // Handle xmpp: URI (invite links & QR codes)
        if (trimmed.startsWith("xmpp:", ignoreCase = true)) {
            return parseXmppUri(trimmed)
        }

        // Handle web invite links like https://chat.example.org/i/TOKEN or https://invite.example/i/chat.example.org/TOKEN
        if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            return parseHttpUrl(trimmed)
        }

        // Handle full handle like alice@chat.example.org
        if (trimmed.contains("@")) {
            val parts = trimmed.removePrefix("@").split("@", limit = 2)
            val user = parts[0].trim()
            val domain = cleanDomain(parts[1])
            if (domain != null) {
                return ParsedServerInput(
                    serverDomain = domain,
                    username = user.takeIf { it.isNotEmpty() },
                )
            }
            return null
        }

        // Plain server/community address like chat.example.org
        val domain = cleanDomain(trimmed) ?: return null
        return ParsedServerInput(serverDomain = domain)
    }

    /**
     * Resolves a scanned QR code, xmpp: URI, or bare handle into a contact JID (user@domain)
     * when the user is already signed in. Returns null if the input has no contact username.
     */
    fun resolveContactJid(rawInput: String): String? {
        val parsed = parse(rawInput) ?: return null
        if (!parsed.inviteContactJid.isNullOrBlank()) {
            return parsed.inviteContactJid
        }
        val user = parsed.username?.trim()
        if (!user.isNullOrEmpty() && parsed.serverDomain.isNotBlank()) {
            return "$user@${parsed.serverDomain}"
        }
        return null
    }

    private fun parseXmppUri(uri: String): ParsedServerInput? {
        val withoutScheme = uri.substringAfter(":").removePrefix("//")
        val targetPart = withoutScheme.substringBefore("?")
        val queryPart = withoutScheme.substringAfter("?", "")
        val params = parseQueryParams(queryPart)

        val username: String?
        val domain: String?
        if (targetPart.contains("@")) {
            val parts = targetPart.split("@", limit = 2)
            username = parts[0].trim().takeIf { it.isNotEmpty() }
            domain = cleanDomain(parts[1])
        } else {
            username = null
            domain = cleanDomain(targetPart)
        }
        if (domain == null) return null

        val isExplicitRegister = queryPart.startsWith("register", ignoreCase = true)
        val isIbr = params["ibr"].equals("y", ignoreCase = true)
        val isRosterOrContact = queryPart.startsWith("roster", ignoreCase = true) ||
            queryPart.startsWith("message", ignoreCase = true) ||
            (queryPart.isEmpty() && username != null)
        val preAuth = params["preauth"]

        // For roster/contact QR codes (xmpp:alice@server?roster;preauth=...;ibr=y or xmpp:alice@server),
        // the username belongs to the inviter, NOT the new user's desired username.
        val inviteContact = if (isRosterOrContact && !isExplicitRegister && username != null) {
            "$username@$domain"
        } else {
            null
        }
        return ParsedServerInput(
            serverDomain = domain,
            username = if (inviteContact != null) null else username,
            preAuthToken = preAuth,
            isRegistrationInvite = isExplicitRegister || isIbr || preAuth != null || inviteContact != null,
            inviteContactJid = inviteContact,
        )
    }

    private fun parseHttpUrl(rawUrl: String): ParsedServerInput? {
        return try {
            val uri = URI(rawUrl)
            val host = cleanDomain(uri.host ?: return null) ?: return null
            val fragment = uri.fragment.orEmpty()
            if (fragment.startsWith("xmpp:", ignoreCase = true)) {
                return parseXmppUri(fragment)
            }

            val pathSegments = uri.path.orEmpty().split("/").filter { it.isNotBlank() }
            val queryParams = parseQueryParams(uri.query.orEmpty())

            // Handle relay/landing invite URLs carrying the server domain in path,
            // e.g. https://invite.example.org/i/chat.example.org/TOKEN or /invite/chat.example.org/TOKEN
            if (pathSegments.size >= 3 &&
                (pathSegments[0].equals("i", ignoreCase = true) ||
                    pathSegments[0].equals("invite", ignoreCase = true))
            ) {
                val embeddedDomain = cleanDomain(pathSegments[1])
                if (embeddedDomain != null) {
                    return ParsedServerInput(
                        serverDomain = embeddedDomain,
                        preAuthToken = pathSegments[2],
                        isRegistrationInvite = true,
                    )
                }
            }

            // Handle query param specifying target domain/jid (e.g. ?domain=chat.example.org&token=...)
            val queryDomain = queryParams["domain"]?.let { cleanDomain(it) }
                ?: queryParams["server"]?.let { cleanDomain(it) }
            val preAuth = queryParams["preauth"]
                ?: queryParams["token"]
                ?: if (pathSegments.size >= 2 &&
                    (pathSegments[0].equals("i", ignoreCase = true) ||
                        pathSegments[0].equals("invite", ignoreCase = true))
                ) {
                    pathSegments[1]
                } else {
                    null
                }

            ParsedServerInput(
                serverDomain = queryDomain ?: host,
                preAuthToken = preAuth,
                isRegistrationInvite = preAuth != null || queryDomain != null,
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun parseQueryParams(query: String): Map<String, String> {
        if (query.isBlank()) return emptyMap()
        val result = mutableMapOf<String, String>()
        // XMPP URIs use ';' as separator, HTTP uses '&'
        val tokens = query.split(";", "&")
        for (token in tokens) {
            val eqIdx = token.indexOf('=')
            if (eqIdx > 0) {
                val key = token.substring(0, eqIdx).trim().lowercase()
                val value = runCatching {
                    URLDecoder.decode(token.substring(eqIdx + 1).trim(), StandardCharsets.UTF_8.name())
                }.getOrElse { token.substring(eqIdx + 1).trim() }
                if (value.isNotEmpty()) {
                    result[key] = value
                }
            }
        }
        return result
    }

    private fun cleanDomain(raw: String): String? {
        val cleaned = raw.trim()
            .lowercase()
            .removePrefix("https://")
            .removePrefix("http://")
            .substringBefore("/")
            .substringBefore(":")
            .trim()
        if (cleaned.isEmpty() || !cleaned.contains(".") || cleaned.contains(" ")) {
            return null
        }
        val validChars = Regex("^[a-z0-9.-]+$")
        return if (validChars.matches(cleaned) && !cleaned.startsWith(".") && !cleaned.endsWith(".")) {
            cleaned
        } else {
            null
        }
    }

    /**
     * Translates technical XMPP account states into clear, calm messages for non-technical users.
     */
    fun friendlyErrorMessage(state: Account.State, isSignUp: Boolean): String = when (state) {
        Account.State.UNAUTHORIZED ->
            "Incorrect username or password. Please double-check and try again."
        Account.State.REGISTRATION_CONFLICT ->
            "That username is already taken. Try picking a different one."
        Account.State.REGISTRATION_NOT_SUPPORTED ->
            "This server requires an invitation link to create a new account. Ask your host for an invite, or sign in if you already have an account."
        Account.State.REGISTRATION_INVALID_TOKEN ->
            "That invite code is invalid or has already been used. Ask for a fresh invite link."
        Account.State.REGISTRATION_PASSWORD_TOO_WEAK ->
            "Please choose a stronger password (at least 6 characters, not containing your username)."
        Account.State.REGISTRATION_PLEASE_WAIT ->
            "Too many attempts right now. Wait a moment and try again."
        Account.State.REGISTRATION_WEB ->
            "This server completes sign-up on its website. Please create your account there, then sign in here."
        Account.State.REGISTRATION_FAILED ->
            "Couldn't create your account on this server. Check your details or invite code and try again."
        Account.State.SERVER_NOT_FOUND, Account.State.HOST_UNKNOWN ->
            "We couldn't find that server. Check the spelling and make sure you're online."
        Account.State.NO_INTERNET ->
            "No internet connection. Connect to Wi-Fi or mobile data and try again."
        Account.State.CONNECTION_TIMEOUT ->
            "The server took too long to respond. Please try again in a moment."
        Account.State.TLS_ERROR,
        Account.State.TLS_ERROR_DOMAIN,
        Account.State.TLS_ERROR_UNTRUSTED,
        Account.State.TLS_ERROR_PROTOCOL ->
            "Couldn't establish a secure connection to this server. Please check the server address."
        Account.State.POLICY_VIOLATION, Account.State.PAYMENT_REQUIRED ->
            "This server declined the request. Please contact your server administrator."
        else -> if (isSignUp) {
            "Could not complete sign-up right now. Please try again."
        } else {
            "Could not sign in right now. Please check your details and try again."
        }
    }
}
