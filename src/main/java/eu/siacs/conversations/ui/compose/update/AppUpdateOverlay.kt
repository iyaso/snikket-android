package eu.siacs.conversations.ui.compose.update

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.siacs.conversations.BuildConfig
import eu.siacs.conversations.ui.compose.theme.SnikketGroupedCard
import eu.siacs.conversations.ui.compose.theme.SnikketPrimaryGlassButton
import eu.siacs.conversations.update.AppUpdateController
import eu.siacs.conversations.update.AppUpdateState
import eu.siacs.conversations.update.FlavorUpdateInstaller
import eu.siacs.conversations.update.UpdateManifest
import java.util.Locale

@Composable
fun AppUpdateOverlay() {
    val context = LocalContext.current
    val state by AppUpdateController.state.collectAsStateWithLifecycle()

    when (val s = state) {
        AppUpdateState.Idle -> Unit
        is AppUpdateState.Checking -> Unit

        is AppUpdateState.UpToDate -> {
            if (s.isManual) {
                AlertDialog(
                    onDismissRequest = { AppUpdateController.dismissOptionalUpdate(context) },
                    title = { Text("You're up to date") },
                    text = {
                        Text("${BuildConfig.APP_NAME} ${BuildConfig.VERSION_NAME} is the latest version.")
                    },
                    confirmButton = {
                        Button(onClick = { AppUpdateController.dismissOptionalUpdate(context) }) {
                            Text("OK")
                        }
                    },
                )
            }
        }

        is AppUpdateState.Available -> {
            if (s.isForced) {
                ForcedUpdateScreen(
                    manifest = s.manifest,
                    supportsInAppDownload = s.supportsInAppDownload,
                    progress = null,
                    downloadedBytes = 0L,
                    totalBytes = -1L,
                    isDownloading = false,
                    isReadyToInstall = false,
                    awaitingInstallPermission = false,
                    errorMessage = null,
                    onPrimaryAction = { AppUpdateController.startUpdate(context) },
                )
            } else {
                OptionalUpdateDialog(
                    manifest = s.manifest,
                    supportsInAppDownload = s.supportsInAppDownload,
                    onUpdate = { AppUpdateController.startUpdate(context) },
                    onDismiss = { AppUpdateController.dismissOptionalUpdate(context) },
                )
            }
        }

        is AppUpdateState.Downloading -> {
            if (s.isForced) {
                ForcedUpdateScreen(
                    manifest = s.manifest,
                    supportsInAppDownload = true,
                    progress = s.progress,
                    downloadedBytes = s.downloadedBytes,
                    totalBytes = s.totalBytes,
                    isDownloading = true,
                    isReadyToInstall = false,
                    awaitingInstallPermission = false,
                    errorMessage = null,
                    onPrimaryAction = {},
                )
            } else {
                AlertDialog(
                    onDismissRequest = { /* Keep open while downloading; use Cancel button */ },
                    title = { Text("Downloading update") },
                    text = {
                        DownloadProgressContent(
                            versionName = s.manifest.latestVersionName,
                            progress = s.progress,
                            downloadedBytes = s.downloadedBytes,
                            totalBytes = s.totalBytes,
                        )
                    },
                    confirmButton = {},
                    dismissButton = {
                        TextButton(onClick = { AppUpdateController.cancelDownload() }) {
                            Text("Cancel")
                        }
                    },
                )
            }
        }

        is AppUpdateState.ReadyToInstall -> {
            if (s.isForced) {
                ForcedUpdateScreen(
                    manifest = s.manifest,
                    supportsInAppDownload = true,
                    progress = 1f,
                    downloadedBytes = 0L,
                    totalBytes = -1L,
                    isDownloading = false,
                    isReadyToInstall = true,
                    awaitingInstallPermission = s.awaitingInstallPermission,
                    errorMessage = null,
                    onPrimaryAction = { AppUpdateController.startUpdate(context) },
                )
            } else {
                AlertDialog(
                    onDismissRequest = { AppUpdateController.dismissOptionalUpdate(context) },
                    title = { Text("Ready to install") },
                    text = {
                        val message = if (s.awaitingInstallPermission) {
                            "Allow ${BuildConfig.APP_NAME} to install updates in Settings, then tap Install to finish updating to ${s.manifest.latestVersionName}."
                        } else {
                            "${BuildConfig.APP_NAME} ${s.manifest.latestVersionName} has been downloaded and verified."
                        }
                        Text(message)
                    },
                    confirmButton = {
                        Button(onClick = { AppUpdateController.startUpdate(context) }) {
                            Text("Install")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { AppUpdateController.dismissOptionalUpdate(context) }) {
                            Text("Later")
                        }
                    },
                )
            }
        }

        is AppUpdateState.Error -> {
            if (s.isForced && s.manifest != null) {
                ForcedUpdateScreen(
                    manifest = s.manifest,
                    supportsInAppDownload = FlavorUpdateInstaller.supportsInAppApkDownload,
                    progress = null,
                    downloadedBytes = 0L,
                    totalBytes = -1L,
                    isDownloading = false,
                    isReadyToInstall = false,
                    awaitingInstallPermission = false,
                    errorMessage = s.message,
                    onPrimaryAction = { AppUpdateController.startUpdate(context) },
                )
            } else if (s.isManual) {
                AlertDialog(
                    onDismissRequest = { AppUpdateController.dismissOptionalUpdate(context) },
                    title = { Text("Update error") },
                    text = { Text(s.message) },
                    confirmButton = {
                        Button(onClick = {
                            if (s.manifest != null) {
                                AppUpdateController.startUpdate(context)
                            } else {
                                AppUpdateController.checkForUpdates(context, manual = true)
                            }
                        }) {
                            Text("Retry")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { AppUpdateController.dismissOptionalUpdate(context) }) {
                            Text("Dismiss")
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun OptionalUpdateDialog(
    manifest: UpdateManifest,
    supportsInAppDownload: Boolean,
    onUpdate: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.SystemUpdate,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = { Text("Update available (${manifest.latestVersionName})") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = "A new version of ${BuildConfig.APP_NAME} is available.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (manifest.releaseNotes.isNotBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = manifest.releaseNotes.trim(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = onUpdate) {
                Text(if (supportsInAppDownload) "Update now" else "Update on Google Play")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Later")
            }
        },
    )
}

@Composable
private fun ForcedUpdateScreen(
    manifest: UpdateManifest,
    supportsInAppDownload: Boolean,
    progress: Float?,
    downloadedBytes: Long,
    totalBytes: Long,
    isDownloading: Boolean,
    isReadyToInstall: Boolean,
    awaitingInstallPermission: Boolean,
    errorMessage: String?,
    onPrimaryAction: () -> Unit,
) {
    Dialog(
        onDismissRequest = { /* Non-dismissible: required update */ },
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
        ),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 28.dp, vertical = 32.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.SystemUpdate,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(64.dp),
                )
                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = "Update required",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Version ${manifest.latestVersionName} is required to continue using ${BuildConfig.APP_NAME}.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )

                if (manifest.releaseNotes.isNotBlank()) {
                    Spacer(modifier = Modifier.height(16.dp))
                    SnikketGroupedCard(
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = manifest.releaseNotes.trim(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }

                if (isDownloading) {
                    Spacer(modifier = Modifier.height(20.dp))
                    DownloadProgressContent(
                        versionName = manifest.latestVersionName,
                        progress = progress,
                        downloadedBytes = downloadedBytes,
                        totalBytes = totalBytes,
                    )
                }

                if (isReadyToInstall && awaitingInstallPermission) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Allow ${BuildConfig.APP_NAME} to install apps in Settings, then tap Install update.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center,
                    )
                }

                if (!errorMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center,
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))
                SnikketPrimaryGlassButton(
                    onClick = onPrimaryAction,
                    enabled = !isDownloading,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    val label = when {
                        isDownloading -> "Downloading..."
                        isReadyToInstall -> "Install update"
                        !errorMessage.isNullOrBlank() -> "Retry update"
                        supportsInAppDownload -> "Download & install"
                        else -> "Update on Google Play"
                    }
                    Text(label, style = MaterialTheme.typography.titleSmall)
                }
            }
        }
    }
}

@Composable
private fun DownloadProgressContent(
    versionName: String,
    progress: Float?,
    downloadedBytes: Long,
    totalBytes: Long,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Downloading ${BuildConfig.APP_NAME} $versionName...",
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(modifier = Modifier.height(12.dp))
        if (progress != null) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        Spacer(modifier = Modifier.height(6.dp))
        val detail = if (totalBytes > 0L) {
            "${formatMegabytes(downloadedBytes)} / ${formatMegabytes(totalBytes)}"
        } else if (downloadedBytes > 0L) {
            formatMegabytes(downloadedBytes)
        } else {
            "Starting download..."
        }
        Text(
            text = detail,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun formatMegabytes(bytes: Long): String {
    val mb = bytes / (1024.0 * 1024.0)
    return String.format(Locale.US, "%.1f MB", mb)
}
