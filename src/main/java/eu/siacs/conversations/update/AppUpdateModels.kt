package eu.siacs.conversations.update

import kotlinx.serialization.Serializable
import java.io.File
import java.security.MessageDigest

@Serializable
data class ApkArtifact(
    val url: String,
    val sha256: String,
    val sizeBytes: Long? = null,
)

@Serializable
data class UpdateManifest(
    val latestVersionCode: Int,
    val latestVersionName: String,
    val minSupportedVersionCode: Int = 0,
    val releaseNotes: String = "",
    val releaseUrl: String? = null,
    val apks: Map<String, ApkArtifact> = emptyMap(),
)

enum class UpdateRequirement {
    UP_TO_DATE,
    OPTIONAL,
    FORCED,
}

sealed interface AppUpdateState {
    data object Idle : AppUpdateState

    data class Checking(val isManual: Boolean) : AppUpdateState

    data class UpToDate(val isManual: Boolean) : AppUpdateState

    data class Available(
        val manifest: UpdateManifest,
        val isForced: Boolean,
        val supportsInAppDownload: Boolean,
    ) : AppUpdateState

    data class Downloading(
        val manifest: UpdateManifest,
        val isForced: Boolean,
        val progress: Float?,
        val downloadedBytes: Long,
        val totalBytes: Long,
    ) : AppUpdateState

    data class ReadyToInstall(
        val manifest: UpdateManifest,
        val isForced: Boolean,
        val apkFile: File,
        val awaitingInstallPermission: Boolean = false,
    ) : AppUpdateState

    data class Error(
        val manifest: UpdateManifest?,
        val isForced: Boolean,
        val message: String,
        val isManual: Boolean,
    ) : AppUpdateState
}

object UpdateDecisionEngine {

    fun evaluate(
        currentVersionCode: Int,
        manifest: UpdateManifest,
        snoozedVersionCode: Int,
        manualCheck: Boolean,
    ): UpdateRequirement {
        if (currentVersionCode < manifest.minSupportedVersionCode) {
            return UpdateRequirement.FORCED
        }
        if (currentVersionCode < manifest.latestVersionCode) {
            if (!manualCheck && snoozedVersionCode >= manifest.latestVersionCode) {
                return UpdateRequirement.UP_TO_DATE
            }
            return UpdateRequirement.OPTIONAL
        }
        return UpdateRequirement.UP_TO_DATE
    }

    fun selectBestApk(
        manifest: UpdateManifest,
        supportedAbis: Array<String>,
    ): ApkArtifact? {
        for (abi in supportedAbis) {
            val match = manifest.apks[abi]
            if (match != null && match.url.isNotBlank()) {
                return match
            }
        }
        return manifest.apks["universal"]?.takeIf { it.url.isNotBlank() }
    }

    fun computeSha256Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(8 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun verifySha256(file: File, expectedHex: String): Boolean {
        val normalizedExpected = expectedHex.trim().lowercase()
        if (normalizedExpected.length != 64 || !file.isFile) return false
        val actual = computeSha256Hex(file)
        return MessageDigest.isEqual(
            actual.toByteArray(Charsets.US_ASCII),
            normalizedExpected.toByteArray(Charsets.US_ASCII),
        )
    }

    fun isAllowedUrl(url: String, allowLocalDebugHttp: Boolean): Boolean {
        val trimmed = url.trim()
        if (trimmed.startsWith("https://", ignoreCase = true)) return true
        if (allowLocalDebugHttp &&
            (trimmed.startsWith("http://127.0.0.1") ||
                trimmed.startsWith("http://localhost") ||
                trimmed.startsWith("http://10.0.2.2"))
        ) {
            return true
        }
        return false
    }
}
