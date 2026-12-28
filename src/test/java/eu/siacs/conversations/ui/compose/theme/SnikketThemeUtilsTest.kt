package eu.siacs.conversations.ui.compose.theme

import eu.siacs.conversations.data.SnikketRepository
import eu.siacs.conversations.ui.compose.components.avatarGradientIndex
import eu.siacs.conversations.ui.compose.components.extractSnikketInitials
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SnikketThemeUtilsTest {

    @Test
    fun avatarGradientIndex_isDeterministicAndCaseInsensitive() {
        val a = avatarGradientIndex("Maya@Chat.Example.ORG")
        val b = avatarGradientIndex("maya@chat.example.org")
        assertEquals(a, b)
        assertTrue(a in SnikketAvatarGradients.indices)
    }

    @Test
    fun avatarGradientIndex_matchesDjb2ReferenceFormula() {
        // 64-bit unsigned djb2 matching iOS UInt64:
        // "alex" -> (((5381*33+'a')*33+'l')*33+'e')*33+'x' = 6385047855UL
        // 6385047855UL % 7UL == 4
        assertEquals(4, avatarGradientIndex("alex", 7))
        assertEquals(4, avatarGradientIndex("ALEX", 7))
        assertEquals(0, avatarGradientIndex("seed", 0))
    }

    @Test
    fun extractSnikketInitials_matchesIosRules() {
        assertEquals("ML", extractSnikketInitials("Maya Lin"))
        assertEquals("AR", extractSnikketInitials("alex.rivera@chat.example.org"))
        assertEquals("JD", extractSnikketInitials("john_doe@example.org"))
        assertEquals("AL", extractSnikketInitials("alex@chat.example.org"))
        assertEquals("M", extractSnikketInitials("m"))
        assertEquals("?", extractSnikketInitials("   "))
    }

    @Test
    fun isSerializedMediaMetadata_detectsUrlsAndFileParamsOnly() {
        assertTrue(
            SnikketRepository.isSerializedMediaMetadata(
                "aesgcm://share.snikket.iyas.pw/upload/01a2bcc3/file.jpg#e62418a3|29085|960|1280",
            ),
        )
        assertTrue(SnikketRepository.isSerializedMediaMetadata("https://example.org/photo.jpg|12345"))
        assertTrue(SnikketRepository.isSerializedMediaMetadata("29085|960|1280"))
        assertTrue(SnikketRepository.isSerializedMediaMetadata("|29085|960|1280"))
        assertTrue(SnikketRepository.isSerializedMediaMetadata("   "))
        assertFalse(SnikketRepository.isSerializedMediaMetadata("Look at this photo!"))
        assertFalse(SnikketRepository.isSerializedMediaMetadata("Check out https://example.org when you can"))
    }
}
