package eu.siacs.conversations.update

import android.content.Context
import android.os.Build
import android.util.Log
import eu.siacs.conversations.BuildConfig
import eu.siacs.conversations.data.AppPreferencesStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

object AppUpdateController {
    private const val TAG = "AppUpdateController"
    private const val AUTO_CHECK_INTERVAL_MS = 6L * 60L * 60L * 1000L // 6 hours
    private const val UPDATES_CACHE_DIR = "updates"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .followRedirects(true)
            .followSslRedirects(true)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    private val _state = MutableStateFlow<AppUpdateState>(AppUpdateState.Idle)
    val state: StateFlow<AppUpdateState> = _state.asStateFlow()

    private var activeJob: Job? = null

    fun checkForUpdates(context: Context, manual: Boolean = false) {
        val appContext = context.applicationContext
        val current = _state.value

        if (current is AppUpdateState.Downloading || current is AppUpdateState.Checking) {
            return
        }
        if (!manual && current is AppUpdateState.Available && current.isForced) {
            return
        }

        val manifestUrl = BuildConfig.UPDATE_MANIFEST_URL
        if (!UpdateDecisionEngine.isAllowedUrl(manifestUrl, BuildConfig.DEBUG)) {
            if (manual) {
                _state.value = AppUpdateState.Error(
                    manifest = null,
                    isForced = false,
                    message = "Update URL is not configured.",
                    isManual = true,
                )
            }
            return
        }

        if (!manual) {
            val lastCheck = AppPreferencesStore.getLastUpdateCheckEpochMs(appContext)
            if (System.currentTimeMillis() - lastCheck < AUTO_CHECK_INTERVAL_MS) {
                return
            }
        }

        activeJob?.cancel()
        activeJob = scope.launch {
            _state.value = AppUpdateState.Checking(isManual = manual)
            try {
                val request = Request.Builder()
                    .url(manifestUrl)
                    .header("Accept", "application/json")
                    .header("User-Agent", "${BuildConfig.APP_NAME}/${BuildConfig.VERSION_NAME}")
                    .build()

                val body = httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IllegalStateException("HTTP ${response.code}")
                    }
                    response.body.string()
                }

                val manifest = json.decodeFromString<UpdateManifest>(body)
                AppPreferencesStore.setLastUpdateCheckEpochMs(appContext, System.currentTimeMillis())

                val snoozed = AppPreferencesStore.getSnoozedUpdateVersionCode(appContext)
                val requirement = UpdateDecisionEngine.evaluate(
                    currentVersionCode = BuildConfig.BASE_VERSION_CODE,
                    manifest = manifest,
                    snoozedVersionCode = snoozed,
                    manualCheck = manual,
                )

                _state.value = when (requirement) {
                    UpdateRequirement.FORCED -> AppUpdateState.Available(
                        manifest = manifest,
                        isForced = true,
                        supportsInAppDownload = FlavorUpdateInstaller.supportsInAppApkDownload,
                    )
                    UpdateRequirement.OPTIONAL -> AppUpdateState.Available(
                        manifest = manifest,
                        isForced = false,
                        supportsInAppDownload = FlavorUpdateInstaller.supportsInAppApkDownload,
                    )
                    UpdateRequirement.UP_TO_DATE -> if (manual) {
                        AppUpdateState.UpToDate(isManual = true)
                    } else {
                        AppUpdateState.Idle
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Update check failed: ${e.message}")
                if (manual) {
                    _state.value = AppUpdateState.Error(
                        manifest = null,
                        isForced = false,
                        message = "Could not check for updates. Please try again later.",
                        isManual = true,
                    )
                } else {
                    _state.value = AppUpdateState.Idle
                }
            }
        }
    }

    fun startUpdate(context: Context) {
        val appContext = context.applicationContext
        val (manifest, isForced) = when (val s = _state.value) {
            is AppUpdateState.Available -> s.manifest to s.isForced
            is AppUpdateState.Error -> (s.manifest ?: return) to s.isForced
            is AppUpdateState.ReadyToInstall -> {
                installReadyApk(context, s.apkFile, s.manifest, s.isForced)
                return
            }
            else -> return
        }

        if (!FlavorUpdateInstaller.supportsInAppApkDownload) {
            FlavorUpdateInstaller.openStoreOrReleasePage(context, manifest.releaseUrl)
            return
        }

        val artifact = UpdateDecisionEngine.selectBestApk(manifest, Build.SUPPORTED_ABIS)
        if (artifact == null) {
            if (!manifest.releaseUrl.isNullOrBlank()) {
                FlavorUpdateInstaller.openStoreOrReleasePage(context, manifest.releaseUrl)
            } else {
                _state.value = AppUpdateState.Error(
                    manifest = manifest,
                    isForced = isForced,
                    message = "No compatible APK found for this device.",
                    isManual = true,
                )
            }
            return
        }

        if (!UpdateDecisionEngine.isAllowedUrl(artifact.url, BuildConfig.DEBUG)) {
            _state.value = AppUpdateState.Error(
                manifest = manifest,
                isForced = isForced,
                message = "Update download URL must use HTTPS.",
                isManual = true,
            )
            return
        }

        activeJob?.cancel()
        activeJob = scope.launch {
            val updatesDir = File(appContext.cacheDir, UPDATES_CACHE_DIR).apply { mkdirs() }
            val targetFile = File(updatesDir, "snikket-${manifest.latestVersionCode}.apk")

            // Clean stale APKs from previous versions
            updatesDir.listFiles()?.forEach { file ->
                if (file.name != targetFile.name) {
                    file.delete()
                }
            }

            // Reuse already-downloaded APK if checksum matches
            if (targetFile.isFile && UpdateDecisionEngine.verifySha256(targetFile, artifact.sha256)) {
                installReadyApk(appContext, targetFile, manifest, isForced)
                return@launch
            }

            val tempFile = File(updatesDir, "snikket-${manifest.latestVersionCode}.apk.part")
            _state.value = AppUpdateState.Downloading(
                manifest = manifest,
                isForced = isForced,
                progress = null,
                downloadedBytes = 0L,
                totalBytes = artifact.sizeBytes ?: -1L,
            )

            try {
                val request = Request.Builder()
                    .url(artifact.url)
                    .header("User-Agent", "${BuildConfig.APP_NAME}/${BuildConfig.VERSION_NAME}")
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IllegalStateException("Download failed (HTTP ${response.code})")
                    }
                    val responseBody = response.body
                    val totalBytes = responseBody.contentLength().takeIf { it > 0L }
                        ?: artifact.sizeBytes
                        ?: -1L

                    var downloadedBytes = 0L
                    var lastEmitMs = 0L

                    responseBody.byteStream().use { input ->
                        tempFile.outputStream().buffered().use { output ->
                            val buffer = ByteArray(16 * 1024)
                            while (true) {
                                val read = input.read(buffer)
                                if (read <= 0) break
                                output.write(buffer, 0, read)
                                downloadedBytes += read

                                val now = System.currentTimeMillis()
                                if (now - lastEmitMs >= 100L) {
                                    lastEmitMs = now
                                    val progress = if (totalBytes > 0L) {
                                        (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                                    } else {
                                        null
                                    }
                                    _state.value = AppUpdateState.Downloading(
                                        manifest = manifest,
                                        isForced = isForced,
                                        progress = progress,
                                        downloadedBytes = downloadedBytes,
                                        totalBytes = totalBytes,
                                    )
                                }
                            }
                        }
                    }
                }

                if (!UpdateDecisionEngine.verifySha256(tempFile, artifact.sha256)) {
                    tempFile.delete()
                    throw SecurityException("APK integrity verification failed (SHA-256 mismatch).")
                }

                if (targetFile.exists()) targetFile.delete()
                if (!tempFile.renameTo(targetFile)) {
                    tempFile.copyTo(targetFile, overwrite = true)
                    tempFile.delete()
                }

                installReadyApk(appContext, targetFile, manifest, isForced)
            } catch (e: CancellationException) {
                tempFile.delete()
                throw e
            } catch (e: Exception) {
                tempFile.delete()
                Log.w(TAG, "Update download failed: ${e.message}")
                _state.value = AppUpdateState.Error(
                    manifest = manifest,
                    isForced = isForced,
                    message = e.message ?: "Download failed. Please check your connection and try again.",
                    isManual = true,
                )
            }
        }
    }

    private fun installReadyApk(
        context: Context,
        apkFile: File,
        manifest: UpdateManifest,
        isForced: Boolean,
    ) {
        if (!FlavorUpdateInstaller.canInstallPackages(context)) {
            _state.value = AppUpdateState.ReadyToInstall(
                manifest = manifest,
                isForced = isForced,
                apkFile = apkFile,
                awaitingInstallPermission = true,
            )
            FlavorUpdateInstaller.openInstallPermissionSettings(context)
            return
        }

        _state.value = AppUpdateState.ReadyToInstall(
            manifest = manifest,
            isForced = isForced,
            apkFile = apkFile,
            awaitingInstallPermission = false,
        )
        val launched = FlavorUpdateInstaller.launchInstaller(context, apkFile)
        if (!launched) {
            _state.value = AppUpdateState.Error(
                manifest = manifest,
                isForced = isForced,
                message = "Could not open Android package installer.",
                isManual = true,
            )
        }
    }

    fun onAppResumed(context: Context) {
        val current = _state.value
        if (current is AppUpdateState.ReadyToInstall &&
            current.awaitingInstallPermission &&
            FlavorUpdateInstaller.canInstallPackages(context)
        ) {
            installReadyApk(context, current.apkFile, current.manifest, current.isForced)
        }
    }

    fun dismissOptionalUpdate(context: Context) {
        val current = _state.value
        when (current) {
            is AppUpdateState.Available -> if (!current.isForced) {
                AppPreferencesStore.setSnoozedUpdateVersionCode(
                    context.applicationContext,
                    current.manifest.latestVersionCode,
                )
                _state.value = AppUpdateState.Idle
            }
            is AppUpdateState.ReadyToInstall -> if (!current.isForced) {
                _state.value = AppUpdateState.Idle
            }
            is AppUpdateState.UpToDate -> _state.value = AppUpdateState.Idle
            is AppUpdateState.Error -> if (!current.isForced) {
                _state.value = AppUpdateState.Idle
            }
            else -> Unit
        }
    }

    fun cancelDownload() {
        val current = _state.value
        if (current is AppUpdateState.Downloading) {
            activeJob?.cancel()
            _state.value = AppUpdateState.Available(
                manifest = current.manifest,
                isForced = current.isForced,
                supportsInAppDownload = FlavorUpdateInstaller.supportsInAppApkDownload,
            )
        }
    }
}
