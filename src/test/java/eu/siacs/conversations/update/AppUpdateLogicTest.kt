package eu.siacs.conversations.update

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class AppUpdateLogicTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `evaluate returns FORCED when current version is below minSupportedVersionCode`() {
        val manifest = UpdateManifest(
            latestVersionCode = 42170,
            latestVersionName = "3.0.2",
            minSupportedVersionCode = 42168,
        )
        val result = UpdateDecisionEngine.evaluate(
            currentVersionCode = 42167,
            manifest = manifest,
            snoozedVersionCode = 42170, // Forced update must ignore snooze
            manualCheck = false,
        )
        assertEquals(UpdateRequirement.FORCED, result)
    }

    @Test
    fun `evaluate returns OPTIONAL when newer version exists and is not snoozed`() {
        val manifest = UpdateManifest(
            latestVersionCode = 42168,
            latestVersionName = "3.0.1",
            minSupportedVersionCode = 42165,
        )
        val result = UpdateDecisionEngine.evaluate(
            currentVersionCode = 42167,
            manifest = manifest,
            snoozedVersionCode = 0,
            manualCheck = false,
        )
        assertEquals(UpdateRequirement.OPTIONAL, result)
    }

    @Test
    fun `evaluate respects snooze on automatic check but ignores snooze on manual check`() {
        val manifest = UpdateManifest(
            latestVersionCode = 42168,
            latestVersionName = "3.0.1",
            minSupportedVersionCode = 42165,
        )
        assertEquals(
            UpdateRequirement.UP_TO_DATE,
            UpdateDecisionEngine.evaluate(
                currentVersionCode = 42167,
                manifest = manifest,
                snoozedVersionCode = 42168,
                manualCheck = false,
            ),
        )
        assertEquals(
            UpdateRequirement.OPTIONAL,
            UpdateDecisionEngine.evaluate(
                currentVersionCode = 42167,
                manifest = manifest,
                snoozedVersionCode = 42168,
                manualCheck = true,
            ),
        )
    }

    @Test
    fun `evaluate returns UP_TO_DATE when installed version matches or exceeds latest`() {
        val manifest = UpdateManifest(
            latestVersionCode = 42167,
            latestVersionName = "3.0.0",
            minSupportedVersionCode = 42160,
        )
        assertEquals(
            UpdateRequirement.UP_TO_DATE,
            UpdateDecisionEngine.evaluate(42167, manifest, 0, manualCheck = true),
        )
        assertEquals(
            UpdateRequirement.UP_TO_DATE,
            UpdateDecisionEngine.evaluate(42170, manifest, 0, manualCheck = true),
        )
    }

    @Test
    fun `selectBestApk prefers highest priority supported ABI and falls back to universal`() {
        val arm64 = ApkArtifact("https://example.com/arm64.apk", "a".repeat(64))
        val universal = ApkArtifact("https://example.com/universal.apk", "b".repeat(64))
        val manifest = UpdateManifest(
            latestVersionCode = 42168,
            latestVersionName = "3.0.1",
            apks = mapOf(
                "arm64-v8a" to arm64,
                "universal" to universal,
            ),
        )

        assertEquals(
            arm64,
            UpdateDecisionEngine.selectBestApk(manifest, arrayOf("arm64-v8a", "armeabi-v7a")),
        )
        assertEquals(
            universal,
            UpdateDecisionEngine.selectBestApk(manifest, arrayOf("x86_64")),
        )
        assertNull(
            UpdateDecisionEngine.selectBestApk(
                manifest.copy(apks = emptyMap()),
                arrayOf("arm64-v8a"),
            ),
        )
    }

    @Test
    fun `verifySha256 validates matching hash and rejects tampered files`() {
        val file: File = tempFolder.newFile("test.apk")
        file.writeText("snikket-apk-payload")
        val validHash = UpdateDecisionEngine.computeSha256Hex(file)

        assertTrue(UpdateDecisionEngine.verifySha256(file, validHash))
        assertTrue(UpdateDecisionEngine.verifySha256(file, validHash.uppercase()))
        assertFalse(UpdateDecisionEngine.verifySha256(file, "0".repeat(64)))
        assertFalse(UpdateDecisionEngine.verifySha256(file, "too-short"))
    }

    @Test
    fun `isAllowedUrl enforces HTTPS in release and allows localhost only in debug`() {
        assertTrue(
            UpdateDecisionEngine.isAllowedUrl(
                "https://github.com/iyaso/snikket-android/releases/latest/download/update.json",
                allowLocalDebugHttp = false,
            ),
        )
        assertFalse(
            UpdateDecisionEngine.isAllowedUrl(
                "http://example.com/update.json",
                allowLocalDebugHttp = true,
            ),
        )
        assertFalse(
            UpdateDecisionEngine.isAllowedUrl(
                "http://127.0.0.1:8080/update.json",
                allowLocalDebugHttp = false,
            ),
        )
        assertTrue(
            UpdateDecisionEngine.isAllowedUrl(
                "http://127.0.0.1:8080/update.json",
                allowLocalDebugHttp = true,
            ),
        )
    }

    @Test
    fun `manifest JSON deserialization ignores unknown fields`() {
        val raw = """
            {
              "latestVersionCode": 42168,
              "latestVersionName": "3.0.1",
              "minSupportedVersionCode": 42165,
              "releaseNotes": "Stability fixes",
              "futureField": true,
              "apks": {
                "arm64-v8a": {
                  "url": "https://github.com/iyaso/snikket-android/releases/download/v3.0.1/Snikket-3.0.1-arm64-v8a-release.apk",
                  "sha256": "${"a".repeat(64)}",
                  "sizeBytes": 12345678
                }
              }
            }
        """.trimIndent()

        val parsed = json.decodeFromString<UpdateManifest>(raw)
        assertEquals(42168, parsed.latestVersionCode)
        assertEquals("3.0.1", parsed.latestVersionName)
        assertEquals(42165, parsed.minSupportedVersionCode)
        assertEquals("Stability fixes", parsed.releaseNotes)
        assertEquals(12345678L, parsed.apks["arm64-v8a"]?.sizeBytes)
    }
}
