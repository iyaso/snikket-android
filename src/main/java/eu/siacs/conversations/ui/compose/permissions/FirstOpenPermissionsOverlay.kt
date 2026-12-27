package eu.siacs.conversations.ui.compose.permissions

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PermMedia
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.app.ActivityCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import eu.siacs.conversations.BuildConfig
import eu.siacs.conversations.data.AppPreferencesStore
import eu.siacs.conversations.ui.compose.theme.SnikketTheme

@Composable
fun FirstOpenPermissionsOverlay() {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }

    var shouldShow by rememberSaveable {
        val alreadyCompleted = AppPreferencesStore.hasCompletedInitialPermissionsPrompt(context)
        val hasMissing = !alreadyCompleted && AppPermissions.hasAnyMissingPermission(context)
        if (!alreadyCompleted && !hasMissing) {
            AppPreferencesStore.setInitialPermissionsPromptCompleted(context, completed = true)
        }
        mutableStateOf(hasMissing)
    }

    if (!shouldShow) return

    var items by remember { mutableStateOf(AppPermissions.getPermissionItems(context)) }
    var hasAttemptedGrantAll by rememberSaveable { mutableStateOf(false) }
    var isRunningBatch by rememberSaveable { mutableStateOf(false) }
    var pendingSpecialQueue by remember { mutableStateOf<List<AppPermissionId>>(emptyList()) }
    var attemptedRuntimeIds by remember { mutableStateOf<Set<AppPermissionId>>(emptySet()) }

    fun completeAndDismiss() {
        AppPreferencesStore.setInitialPermissionsPromptCompleted(context, true)
        isRunningBatch = false
        pendingSpecialQueue = emptyList()
        shouldShow = false
    }

    LaunchedEffect(Unit) {
        val current = AppPermissions.getPermissionItems(context)
        items = current
        if (current.all { it.isGranted }) {
            completeAndDismiss()
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        val refreshed = AppPermissions.getPermissionItems(context)
        items = refreshed
        if (!isRunningBatch && refreshed.all { it.isGranted }) {
            completeAndDismiss()
        }
    }

    lateinit var launchNextSpecialInQueue: (List<AppPermissionId>) -> Unit

    val specialPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) {
        val refreshed = AppPermissions.getPermissionItems(context)
        items = refreshed
        if (isRunningBatch) {
            val remaining = pendingSpecialQueue.filter { id ->
                refreshed.any { it.id == id && !it.isGranted }
            }
            if (remaining.isNotEmpty()) {
                launchNextSpecialInQueue(remaining)
            } else {
                isRunningBatch = false
                hasAttemptedGrantAll = true
                if (refreshed.all { it.isGranted }) {
                    completeAndDismiss()
                }
            }
        } else if (refreshed.all { it.isGranted }) {
            completeAndDismiss()
        }
    }

    launchNextSpecialInQueue = { queue ->
        var launched = false
        var cursor = queue
        while (cursor.isNotEmpty() && !launched) {
            val next = cursor.first()
            cursor = cursor.drop(1)
            pendingSpecialQueue = cursor
            launched = runCatching {
                specialPermissionLauncher.launch(
                    AppPermissions.createSpecialPermissionIntent(context, next),
                )
            }.isSuccess
        }
        if (!launched) {
            val refreshed = AppPermissions.getPermissionItems(context)
            items = refreshed
            isRunningBatch = false
            hasAttemptedGrantAll = true
            if (refreshed.all { it.isGranted }) {
                completeAndDismiss()
            }
        }
    }

    val batchRuntimeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        val refreshed = AppPermissions.getPermissionItems(context)
        items = refreshed
        val remainingSpecial = AppPermissions.collectMissingSpecialPermissions(refreshed)
        if (remainingSpecial.isNotEmpty()) {
            launchNextSpecialInQueue(remainingSpecial)
        } else {
            isRunningBatch = false
            hasAttemptedGrantAll = true
            if (refreshed.all { it.isGranted }) {
                completeAndDismiss()
            }
        }
    }

    val singleRuntimeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        val refreshed = AppPermissions.getPermissionItems(context)
        items = refreshed
        if (refreshed.all { it.isGranted }) {
            completeAndDismiss()
        }
    }

    fun startGrantAllFlow() {
        val current = AppPermissions.getPermissionItems(context)
        items = current
        if (current.all { it.isGranted }) {
            completeAndDismiss()
            return
        }

        val missingRuntime = AppPermissions.collectMissingRuntimePermissions(current)
        val missingSpecial = AppPermissions.collectMissingSpecialPermissions(current)
        isRunningBatch = true

        if (missingRuntime.isNotEmpty()) {
            attemptedRuntimeIds += current
                .asSequence()
                .filter { it.kind == AppPermissionKind.RUNTIME && !it.isGranted }
                .map { it.id }
                .toList()
            pendingSpecialQueue = missingSpecial
            batchRuntimeLauncher.launch(missingRuntime)
        } else if (missingSpecial.isNotEmpty()) {
            launchNextSpecialInQueue(missingSpecial)
        } else {
            isRunningBatch = false
            completeAndDismiss()
        }
    }

    fun requestSingleItem(item: AppPermissionItem) {
        if (item.isGranted) return
        isRunningBatch = false
        pendingSpecialQueue = emptyList()

        when (item.kind) {
            AppPermissionKind.SPECIAL -> {
                runCatching {
                    specialPermissionLauncher.launch(
                        AppPermissions.createSpecialPermissionIntent(context, item.id),
                    )
                }
            }
            AppPermissionKind.RUNTIME -> {
                val alreadyAsked = hasAttemptedGrantAll || item.id in attemptedRuntimeIds
                val canAskAgain = activity != null && item.runtimePermissions.any { permission ->
                    ActivityCompat.shouldShowRequestPermissionRationale(activity, permission)
                }
                if (alreadyAsked && !canAskAgain) {
                    runCatching {
                        specialPermissionLauncher.launch(AppPermissions.createAppDetailsIntent(context))
                    }
                } else {
                    attemptedRuntimeIds = attemptedRuntimeIds + item.id
                    singleRuntimeLauncher.launch(item.runtimePermissions.toTypedArray())
                }
            }
        }
    }

    Dialog(
        onDismissRequest = { completeAndDismiss() },
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        FirstOpenPermissionsContent(
            items = items,
            hasAttemptedGrantAll = hasAttemptedGrantAll,
            onGrantAll = { startGrantAllFlow() },
            onItemClick = { requestSingleItem(it) },
            onSkipOrContinue = { completeAndDismiss() },
            onOpenAppSettings = {
                isRunningBatch = false
                pendingSpecialQueue = emptyList()
                runCatching {
                    specialPermissionLauncher.launch(AppPermissions.createAppDetailsIntent(context))
                }
            },
        )
    }
}

@Composable
internal fun FirstOpenPermissionsContent(
    items: List<AppPermissionItem>,
    hasAttemptedGrantAll: Boolean,
    onGrantAll: () -> Unit,
    onItemClick: (AppPermissionItem) -> Unit,
    onSkipOrContinue: () -> Unit,
    onOpenAppSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val grantedCount = items.count { it.isGranted }
    val totalCount = items.size
    val allGranted = grantedCount == totalCount

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(modifier = Modifier.height(12.dp))

                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary,
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.72f),
                                ),
                            ),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(34.dp),
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = "Allow permissions",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "${BuildConfig.APP_NAME} needs these permissions for notifications, calls, media, and reliable background delivery.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )

                if (totalCount > 0) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (allGranted) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                    ) {
                        Text(
                            text = "$grantedCount of $totalCount allowed",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = if (allGranted) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        items.forEachIndexed { index, item ->
                            PermissionItemRow(
                                item = item,
                                onClick = { onItemClick(item) },
                            )
                            if (index < items.lastIndex) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant,
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            Column(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (!hasAttemptedGrantAll && !allGranted) {
                    Button(
                        onClick = onGrantAll,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp),
                    ) {
                        Text(
                            text = "Grant all permissions",
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    TextButton(
                        onClick = onSkipOrContinue,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Not now")
                    }
                } else {
                    Button(
                        onClick = onSkipOrContinue,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp),
                    ) {
                        Text(
                            text = "Continue",
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }
                    if (!allGranted) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButton(onClick = onGrantAll) {
                                Text("Try remaining")
                            }
                            TextButton(onClick = onOpenAppSettings) {
                                Text("App settings")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionItemRow(
    item: AppPermissionItem,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !item.isGranted, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(
                    if (item.isGranted) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = iconForPermission(item.id),
                contentDescription = null,
                tint = if (item.isGranted) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(20.dp),
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = item.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (item.isGranted) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = "Allowed",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
        } else {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = "Allow",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

private fun iconForPermission(id: AppPermissionId): ImageVector = when (id) {
    AppPermissionId.NOTIFICATIONS -> Icons.Rounded.Notifications
    AppPermissionId.CAMERA -> Icons.Rounded.CameraAlt
    AppPermissionId.MICROPHONE -> Icons.Rounded.Mic
    AppPermissionId.BLUETOOTH -> Icons.Rounded.Bluetooth
    AppPermissionId.LOCATION -> Icons.Rounded.LocationOn
    AppPermissionId.CONTACTS -> Icons.Rounded.Contacts
    AppPermissionId.MEDIA_STORAGE -> Icons.Rounded.PermMedia
    AppPermissionId.BATTERY_OPTIMIZATION -> Icons.Rounded.BatteryChargingFull
    AppPermissionId.FULL_SCREEN_CALLS -> Icons.Rounded.PhoneInTalk
    AppPermissionId.INSTALL_UPDATES -> Icons.Rounded.SystemUpdate
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Preview(showBackground = true)
@Composable
private fun FirstOpenPermissionsPreview() {
    SnikketTheme {
        FirstOpenPermissionsContent(
            items = listOf(
                AppPermissionItem(
                    id = AppPermissionId.NOTIFICATIONS,
                    kind = AppPermissionKind.RUNTIME,
                    title = "Notifications",
                    description = "Incoming messages and call alerts",
                    isGranted = true,
                ),
                AppPermissionItem(
                    id = AppPermissionId.CAMERA,
                    kind = AppPermissionKind.RUNTIME,
                    title = "Camera",
                    description = "QR invite scanning, photos, and video calls",
                    isGranted = false,
                ),
                AppPermissionItem(
                    id = AppPermissionId.MICROPHONE,
                    kind = AppPermissionKind.RUNTIME,
                    title = "Microphone",
                    description = "Voice notes and audio or video calls",
                    isGranted = false,
                ),
                AppPermissionItem(
                    id = AppPermissionId.BATTERY_OPTIMIZATION,
                    kind = AppPermissionKind.SPECIAL,
                    title = "Background delivery",
                    description = "Allow unrestricted background connection for reliable messages",
                    isGranted = false,
                ),
            ),
            hasAttemptedGrantAll = false,
            onGrantAll = {},
            onItemClick = {},
            onSkipOrContinue = {},
            onOpenAppSettings = {},
        )
    }
}
