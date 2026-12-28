package eu.siacs.conversations.ui.compose.onboarding

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ServerInputParserTest {

    @Test
    fun `parses plain server domain`() {
        val parsed = ServerInputParser.parse("  chat.example.org ")
        assertNotNull(parsed)
        assertEquals("chat.example.org", parsed!!.serverDomain)
        assertNull(parsed.username)
        assertNull(parsed.preAuthToken)
        assertFalse(parsed.isRegistrationInvite)
    }

    @Test
    fun `parses full user handle`() {
        val parsed = ServerInputParser.parse("Alice@chat.example.org")
        assertNotNull(parsed)
        assertEquals("chat.example.org", parsed!!.serverDomain)
        assertEquals("Alice", parsed.username)
    }

    @Test
    fun `parses web invite link with token`() {
        val parsed = ServerInputParser.parse("https://chat.example.org/i/TOKEN123")
        assertNotNull(parsed)
        assertEquals("chat.example.org", parsed!!.serverDomain)
        assertEquals("TOKEN123", parsed.preAuthToken)
        assertTrue(parsed.isRegistrationInvite)
    }

    @Test
    fun `parses relay web invite link carrying target server domain`() {
        val parsed = ServerInputParser.parse("https://invite.example.net/i/team.selfhosted.org/TOK789")
        assertNotNull(parsed)
        assertEquals("team.selfhosted.org", parsed!!.serverDomain)
        assertEquals("TOK789", parsed.preAuthToken)
        assertTrue(parsed.isRegistrationInvite)
    }

    @Test
    fun `parses web invite link with xmpp fragment`() {
        val parsed = ServerInputParser.parse("https://invite.example.net/#xmpp:maya@team.selfhosted.org?roster;preauth=ABC12;ibr=y")
        assertNotNull(parsed)
        assertEquals("team.selfhosted.org", parsed!!.serverDomain)
        assertEquals("ABC12", parsed.preAuthToken)
        assertEquals("maya@team.selfhosted.org", parsed.inviteContactJid)
        assertNull(parsed.username)
        assertTrue(parsed.isRegistrationInvite)
    }

    @Test
    fun `parses xmpp register uri with preauth token`() {
        val parsed = ServerInputParser.parse("xmpp:maya@chat.example.org?register;preauth=SECRET42")
        assertNotNull(parsed)
        assertEquals("chat.example.org", parsed!!.serverDomain)
        assertEquals("maya", parsed.username)
        assertEquals("SECRET42", parsed.preAuthToken)
        assertTrue(parsed.isRegistrationInvite)
    }

    @Test
    fun `parses xmpp roster invite uri and sets inviter jid without stealing username`() {
        val parsed = ServerInputParser.parse("xmpp:maya@chat.example.org?roster;preauth=INV99;ibr=y")
        assertNotNull(parsed)
        assertEquals("chat.example.org", parsed!!.serverDomain)
        assertNull(parsed.username)
        assertEquals("maya@chat.example.org", parsed.inviteContactJid)
        assertEquals("INV99", parsed.preAuthToken)
        assertTrue(parsed.isRegistrationInvite)
    }

    @Test
    fun `parses fallback contact qr uri and auto-sets server`() {
        val parsed = ServerInputParser.parse("xmpp:maya@team.selfhosted.org?roster;ibr=y")
        assertNotNull(parsed)
        assertEquals("team.selfhosted.org", parsed!!.serverDomain)
        assertNull(parsed.username)
        assertEquals("maya@team.selfhosted.org", parsed.inviteContactJid)
        assertTrue(parsed.isRegistrationInvite)
    }

    @Test
    fun `parses pasted invite message containing link`() {
        val parsed = ServerInputParser.parse(
            "You're invited to chat with me! Open https://team.selfhosted.org/invite/JOIN55 to get started.",
        )
        assertNotNull(parsed)
        assertEquals("team.selfhosted.org", parsed!!.serverDomain)
        assertEquals("JOIN55", parsed.preAuthToken)
        assertTrue(parsed.isRegistrationInvite)
    }

    @Test
    fun `rejects invalid domains`() {
        assertNull(ServerInputParser.parse(""))
        assertNull(ServerInputParser.parse("notadomain"))
        assertNull(ServerInputParser.parse("bad domain.com"))
    }

    @Test
    fun `resolves contact jid for logged-in qr scan`() {
        assertEquals(
            "maya@chat.example.org",
            ServerInputParser.resolveContactJid("xmpp:maya@chat.example.org?roster;preauth=INV99;ibr=y"),
        )
        assertEquals(
            "maya@chat.example.org",
            ServerInputParser.resolveContactJid("xmpp:maya@chat.example.org"),
        )
        assertEquals(
            "Alice@chat.example.org",
            ServerInputParser.resolveContactJid("Alice@chat.example.org"),
        )
        assertEquals(
            "maya@team.selfhosted.org",
            ServerInputParser.resolveContactJid("https://invite.example.net/#xmpp:maya@team.selfhosted.org?roster;preauth=ABC12;ibr=y"),
        )
        assertNull(ServerInputParser.resolveContactJid("chat.example.org"))
        assertNull(ServerInputParser.resolveContactJid("https://chat.example.org/i/TOKEN123"))
    }
}
