package eu.siacs.conversations.ui.compose.permissions

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import eu.siacs.conversations.BuildConfig

enum class AppPermissionId {
    NOTIFICATIONS,
    CAMERA,
    MICROPHONE,
    BLUETOOTH,
    LOCATION,
    CONTACTS,
    MEDIA_STORAGE,
    BATTERY_OPTIMIZATION,
    FULL_SCREEN_CALLS,
    INSTALL_UPDATES,
}

enum class AppPermissionKind {
    RUNTIME,
    SPECIAL,
}

data class AppPermissionItem(
    val id: AppPermissionId,
    val kind: AppPermissionKind,
    val title: String,
    val description: String,
    val runtimePermissions: List<String> = emptyList(),
    val isGranted: Boolean,
)

object AppPermissions {

    /**
     * Collects all applicable runtime and special permissions for the current build flavor
     * and Android version, along with their current grant status.
     */
    fun getPermissionItems(context: Context): List<AppPermissionItem> {
        val declared = getDeclaredPermissions(context)
        return resolvePermissionItems(
            sdkInt = Build.VERSION.SDK_INT,
            declaredPermissions = declared,
            selfUpdateEnabled = BuildConfig.SELF_UPDATE_ENABLED,
            isRuntimeGranted = { permission ->
                ContextCompat.checkSelfPermission(context, permission) ==
                    PackageManager.PERMISSION_GRANTED
            },
            isBatteryOptimizationIgnored = {
                isBatteryOptimizationIgnored(context)
            },
            canUseFullScreenIntent = {
                canUseFullScreenIntent(context)
            },
            canRequestPackageInstalls = {
                canRequestPackageInstalls(context)
            },
        )
    }

    /**
     * Returns every missing runtime permission string that can be requested in a single
     * `RequestMultiplePermissions` batch.
     */
    fun collectMissingRuntimePermissions(items: List<AppPermissionItem>): Array<String> =
        items
            .asSequence()
            .filter { it.kind == AppPermissionKind.RUNTIME && !it.isGranted }
            .flatMap { it.runtimePermissions.asSequence() }
            .distinct()
            .toList()
            .toTypedArray()

    /**
     * Returns all special permissions that are not yet granted, in the order they should
     * be prompted after the runtime permission batch completes.
     */
    fun collectMissingSpecialPermissions(items: List<AppPermissionItem>): List<AppPermissionId> =
        items
            .filter { it.kind == AppPermissionKind.SPECIAL && !it.isGranted }
            .map { it.id }

    fun hasAnyMissingPermission(context: Context): Boolean =
        getPermissionItems(context).any { !it.isGranted }

    @SuppressLint("BatteryLife")
    fun createSpecialPermissionIntent(context: Context, id: AppPermissionId): Intent {
        val packageUri = Uri.fromParts("package", context.packageName, null)
        return when (id) {
            AppPermissionId.BATTERY_OPTIMIZATION -> {
                val direct = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, packageUri)
                if (direct.resolveActivity(context.packageManager) != null) {
                    direct
                } else {
                    Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                }
            }
            AppPermissionId.FULL_SCREEN_CALLS -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, packageUri)
                } else {
                    createAppDetailsIntent(context)
                }
            }
            AppPermissionId.INSTALL_UPDATES -> {
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, packageUri)
            }
            else -> createAppDetailsIntent(context)
        }
    }

    fun createAppDetailsIntent(context: Context): Intent =
        Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null),
        )

    @SuppressLint("InlinedApi")
    internal fun resolvePermissionItems(
        sdkInt: Int,
        declaredPermissions: Set<String>,
        selfUpdateEnabled: Boolean,
        isRuntimeGranted: (String) -> Boolean,
        isBatteryOptimizationIgnored: () -> Boolean,
        canUseFullScreenIntent: () -> Boolean,
        canRequestPackageInstalls: () -> Boolean,
    ): List<AppPermissionItem> {
        val items = mutableListOf<AppPermissionItem>()

        if (sdkInt >= Build.VERSION_CODES.TIRAMISU &&
            Manifest.permission.POST_NOTIFICATIONS in declaredPermissions
        ) {
            items += AppPermissionItem(
                id = AppPermissionId.NOTIFICATIONS,
                kind = AppPermissionKind.RUNTIME,
                title = "Notifications",
                description = "Incoming messages and call alerts",
                runtimePermissions = listOf(Manifest.permission.POST_NOTIFICATIONS),
                isGranted = isRuntimeGranted(Manifest.permission.POST_NOTIFICATIONS),
            )
        }

        if (Manifest.permission.CAMERA in declaredPermissions) {
            items += AppPermissionItem(
                id = AppPermissionId.CAMERA,
                kind = AppPermissionKind.RUNTIME,
                title = "Camera",
                description = "QR invite scanning, photos, and video calls",
                runtimePermissions = listOf(Manifest.permission.CAMERA),
                isGranted = isRuntimeGranted(Manifest.permission.CAMERA),
            )
        }

        if (Manifest.permission.RECORD_AUDIO in declaredPermissions) {
            items += AppPermissionItem(
                id = AppPermissionId.MICROPHONE,
                kind = AppPermissionKind.RUNTIME,
                title = "Microphone",
                description = "Voice notes and audio or video calls",
                runtimePermissions = listOf(Manifest.permission.RECORD_AUDIO),
                isGranted = isRuntimeGranted(Manifest.permission.RECORD_AUDIO),
            )
        }

        if (sdkInt >= Build.VERSION_CODES.S &&
            Manifest.permission.BLUETOOTH_CONNECT in declaredPermissions
        ) {
            items += AppPermissionItem(
                id = AppPermissionId.BLUETOOTH,
                kind = AppPermissionKind.RUNTIME,
                title = "Bluetooth audio",
                description = "Use Bluetooth headsets during calls",
                runtimePermissions = listOf(Manifest.permission.BLUETOOTH_CONNECT),
                isGranted = isRuntimeGranted(Manifest.permission.BLUETOOTH_CONNECT),
            )
        }

        val locationPerms = listOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ).filter { it in declaredPermissions }
        if (locationPerms.isNotEmpty()) {
            items += AppPermissionItem(
                id = AppPermissionId.LOCATION,
                kind = AppPermissionKind.RUNTIME,
                title = "Location",
                description = "Share your location in chats",
                runtimePermissions = locationPerms,
                isGranted = locationPerms.any(isRuntimeGranted),
            )
        }

        if (Manifest.permission.READ_CONTACTS in declaredPermissions) {
            items += AppPermissionItem(
                id = AppPermissionId.CONTACTS,
                kind = AppPermissionKind.RUNTIME,
                title = "Contacts",
                description = "Find friends from your address book",
                runtimePermissions = listOf(Manifest.permission.READ_CONTACTS),
                isGranted = isRuntimeGranted(Manifest.permission.READ_CONTACTS),
            )
        }

        val mediaPerms = resolveMediaPermissions(sdkInt, declaredPermissions)
        if (mediaPerms.isNotEmpty()) {
            val isMediaGranted = isMediaPermissionGroupGranted(
                sdkInt = sdkInt,
                requestedMediaPermissions = mediaPerms,
                declaredPermissions = declaredPermissions,
                isRuntimeGranted = isRuntimeGranted,
            )
            items += AppPermissionItem(
                id = AppPermissionId.MEDIA_STORAGE,
                kind = AppPermissionKind.RUNTIME,
                title = "Photos, media & files",
                description = "Send attachments, save media, and restore backups",
                runtimePermissions = mediaPerms,
                isGranted = isMediaGranted,
            )
        }

        if (Manifest.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS in declaredPermissions) {
            items += AppPermissionItem(
                id = AppPermissionId.BATTERY_OPTIMIZATION,
                kind = AppPermissionKind.SPECIAL,
                title = "Background delivery",
                description = "Allow unrestricted background connection for reliable messages",
                isGranted = isBatteryOptimizationIgnored(),
            )
        }

        if (sdkInt >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
            Manifest.permission.USE_FULL_SCREEN_INTENT in declaredPermissions
        ) {
            items += AppPermissionItem(
                id = AppPermissionId.FULL_SCREEN_CALLS,
                kind = AppPermissionKind.SPECIAL,
                title = "Full-screen calls",
                description = "Show incoming calls when your screen is locked",
                isGranted = canUseFullScreenIntent(),
            )
        }

        if (selfUpdateEnabled &&
            Manifest.permission.REQUEST_INSTALL_PACKAGES in declaredPermissions
        ) {
            items += AppPermissionItem(
                id = AppPermissionId.INSTALL_UPDATES,
                kind = AppPermissionKind.SPECIAL,
                title = "Install app updates",
                description = "Allow in-app updates from GitHub Releases",
                isGranted = canRequestPackageInstalls(),
            )
        }

        return items
    }

    @SuppressLint("InlinedApi")
    private fun resolveMediaPermissions(
        sdkInt: Int,
        declaredPermissions: Set<String>,
    ): List<String> {
        val candidates = when {
            sdkInt >= Build.VERSION_CODES.TIRAMISU -> listOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.READ_MEDIA_AUDIO,
            )
            sdkInt <= Build.VERSION_CODES.Q -> listOf(
                Manifest.permission.READ_EXTERNAL_STORAGE,
                Manifest.permission.WRITE_EXTERNAL_STORAGE,
            )
            else -> listOf(
                Manifest.permission.READ_EXTERNAL_STORAGE,
            )
        }
        return candidates.filter { it in declaredPermissions }
    }

    @SuppressLint("InlinedApi")
    private fun isMediaPermissionGroupGranted(
        sdkInt: Int,
        requestedMediaPermissions: List<String>,
        declaredPermissions: Set<String>,
        isRuntimeGranted: (String) -> Boolean,
    ): Boolean {
        if (sdkInt < Build.VERSION_CODES.TIRAMISU) {
            return requestedMediaPermissions.all(isRuntimeGranted)
        }
        val visualPerms = requestedMediaPermissions.filter {
            it == Manifest.permission.READ_MEDIA_IMAGES || it == Manifest.permission.READ_MEDIA_VIDEO
        }
        val audioPerm = Manifest.permission.READ_MEDIA_AUDIO
            .takeIf { it in requestedMediaPermissions }

        val visualGranted = if (visualPerms.isEmpty()) {
            true
        } else {
            val userSelectedGranted = sdkInt >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
                Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED in declaredPermissions &&
                isRuntimeGranted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
            visualPerms.all(isRuntimeGranted) || userSelectedGranted
        }
        val audioGranted = audioPerm == null || isRuntimeGranted(audioPerm)
        return visualGranted && audioGranted
    }

    @Suppress("DEPRECATION")
    private fun getDeclaredPermissions(context: Context): Set<String> {
        return try {
            val packageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong()),
                )
            } else {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.GET_PERMISSIONS,
                )
            }
            packageInfo.requestedPermissions?.toSet().orEmpty()
        } catch (_: Exception) {
            emptySet()
        }
    }

    private fun isBatteryOptimizationIgnored(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    private fun canUseFullScreenIntent(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return true
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return true
        return nm.canUseFullScreenIntent()
    }

    private fun canRequestPackageInstalls(context: Context): Boolean =
        context.packageManager.canRequestPackageInstalls()
}
