package eu.siacs.conversations.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SnikketRepositoryUtilsTest {

    @Test
    fun `appends current server when user types bare username`() {
        assertEquals(
            "maya@chat.example.org",
            SnikketRepository.normalizeContactHandle("maya", "chat.example.org"),
        )
        assertEquals(
            "maya@chat.example.org",
            SnikketRepository.normalizeContactHandle("@maya", "chat.example.org"),
        )
    }

    @Test
    fun `preserves explicit remote handles and xmpp uris`() {
        assertEquals(
            "alex@other.example",
            SnikketRepository.normalizeContactHandle("alex@other.example", "chat.example.org"),
        )
        assertEquals(
            "alex@other.example",
            SnikketRepository.normalizeContactHandle("xmpp:alex@other.example?message", "chat.example.org"),
        )
    }

    @Test
    fun `rejects blank input`() {
        assertNull(SnikketRepository.normalizeContactHandle("   ", "chat.example.org"))
    }
}
