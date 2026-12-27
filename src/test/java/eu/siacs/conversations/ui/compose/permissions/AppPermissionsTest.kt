package eu.siacs.conversations.ui.compose.permissions

import android.Manifest
import android.os.Build
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppPermissionsTest {

    private val freeDeclaredPermissions = setOf(
        Manifest.permission.POST_NOTIFICATIONS,
        Manifest.permission.CAMERA,
        Manifest.permission.RECORD_AUDIO,
        Manifest.permission.BLUETOOTH_CONNECT,
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION,
        Manifest.permission.READ_CONTACTS,
        Manifest.permission.READ_MEDIA_IMAGES,
        Manifest.permission.READ_MEDIA_VIDEO,
        Manifest.permission.READ_MEDIA_AUDIO,
        Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
        Manifest.permission.READ_EXTERNAL_STORAGE,
        Manifest.permission.WRITE_EXTERNAL_STORAGE,
        Manifest.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
        Manifest.permission.USE_FULL_SCREEN_INTENT,
        Manifest.permission.REQUEST_INSTALL_PACKAGES,
    )

    private val playstoreDeclaredPermissions = setOf(
        Manifest.permission.POST_NOTIFICATIONS,
        Manifest.permission.CAMERA,
        Manifest.permission.RECORD_AUDIO,
        Manifest.permission.BLUETOOTH_CONNECT,
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION,
        Manifest.permission.READ_EXTERNAL_STORAGE,
        Manifest.permission.WRITE_EXTERNAL_STORAGE,
        Manifest.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
        Manifest.permission.USE_FULL_SCREEN_INTENT,
    )

    @Test
    fun freeFlavorApi34_includesAllRuntimeAndSpecialPermissions() {
        val items = AppPermissions.resolvePermissionItems(
            sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
            declaredPermissions = freeDeclaredPermissions,
            selfUpdateEnabled = true,
            isRuntimeGranted = { false },
            isBatteryOptimizationIgnored = { false },
            canUseFullScreenIntent = { false },
            canRequestPackageInstalls = { false },
        )

        assertEquals(
            listOf(
                AppPermissionId.NOTIFICATIONS,
                AppPermissionId.CAMERA,
                AppPermissionId.MICROPHONE,
                AppPermissionId.BLUETOOTH,
                AppPermissionId.LOCATION,
                AppPermissionId.CONTACTS,
                AppPermissionId.MEDIA_STORAGE,
                AppPermissionId.BATTERY_OPTIMIZATION,
                AppPermissionId.FULL_SCREEN_CALLS,
                AppPermissionId.INSTALL_UPDATES,
            ),
            items.map { it.id },
        )

        val missingRuntime = AppPermissions.collectMissingRuntimePermissions(items).toSet()
        assertTrue(Manifest.permission.POST_NOTIFICATIONS in missingRuntime)
        assertTrue(Manifest.permission.CAMERA in missingRuntime)
        assertTrue(Manifest.permission.RECORD_AUDIO in missingRuntime)
        assertTrue(Manifest.permission.BLUETOOTH_CONNECT in missingRuntime)
        assertTrue(Manifest.permission.ACCESS_FINE_LOCATION in missingRuntime)
        assertTrue(Manifest.permission.ACCESS_COARSE_LOCATION in missingRuntime)
        assertTrue(Manifest.permission.READ_CONTACTS in missingRuntime)
        assertTrue(Manifest.permission.READ_MEDIA_IMAGES in missingRuntime)
        assertTrue(Manifest.permission.READ_MEDIA_VIDEO in missingRuntime)
        assertTrue(Manifest.permission.READ_MEDIA_AUDIO in missingRuntime)
        assertFalse(Manifest.permission.READ_EXTERNAL_STORAGE in missingRuntime)

        assertEquals(
            listOf(
                AppPermissionId.BATTERY_OPTIMIZATION,
                AppPermissionId.FULL_SCREEN_CALLS,
                AppPermissionId.INSTALL_UPDATES,
            ),
            AppPermissions.collectMissingSpecialPermissions(items),
        )
    }

    @Test
    fun playstoreFlavorApi34_omitsContactsMediaAndInstallUpdates() {
        val items = AppPermissions.resolvePermissionItems(
            sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
            declaredPermissions = playstoreDeclaredPermissions,
            selfUpdateEnabled = false,
            isRuntimeGranted = { false },
            isBatteryOptimizationIgnored = { false },
            canUseFullScreenIntent = { false },
            canRequestPackageInstalls = { false },
        )

        val ids = items.map { it.id }
        assertFalse(AppPermissionId.CONTACTS in ids)
        assertFalse(AppPermissionId.MEDIA_STORAGE in ids)
        assertFalse(AppPermissionId.INSTALL_UPDATES in ids)
        assertTrue(AppPermissionId.NOTIFICATIONS in ids)
        assertTrue(AppPermissionId.BATTERY_OPTIMIZATION in ids)
        assertTrue(AppPermissionId.FULL_SCREEN_CALLS in ids)
    }

    @Test
    fun api29_requestsLegacyStorageAndSkipsNewerApiPermissions() {
        val items = AppPermissions.resolvePermissionItems(
            sdkInt = Build.VERSION_CODES.Q,
            declaredPermissions = freeDeclaredPermissions,
            selfUpdateEnabled = true,
            isRuntimeGranted = { false },
            isBatteryOptimizationIgnored = { true },
            canUseFullScreenIntent = { true },
            canRequestPackageInstalls = { true },
        )

        val ids = items.map { it.id }
        assertFalse(AppPermissionId.NOTIFICATIONS in ids)
        assertFalse(AppPermissionId.BLUETOOTH in ids)
        assertFalse(AppPermissionId.FULL_SCREEN_CALLS in ids)

        val mediaItem = items.first { it.id == AppPermissionId.MEDIA_STORAGE }
        assertEquals(
            listOf(
                Manifest.permission.READ_EXTERNAL_STORAGE,
                Manifest.permission.WRITE_EXTERNAL_STORAGE,
            ),
            mediaItem.runtimePermissions,
        )
    }

    @Test
    fun api34_selectedVisualMediaAndAudioMarksMediaGranted() {
        val granted = setOf(
            Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
            Manifest.permission.READ_MEDIA_AUDIO,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        )
        val items = AppPermissions.resolvePermissionItems(
            sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
            declaredPermissions = freeDeclaredPermissions,
            selfUpdateEnabled = true,
            isRuntimeGranted = { it in granted },
            isBatteryOptimizationIgnored = { true },
            canUseFullScreenIntent = { true },
            canRequestPackageInstalls = { true },
        )

        assertTrue(items.first { it.id == AppPermissionId.MEDIA_STORAGE }.isGranted)
        assertTrue(items.first { it.id == AppPermissionId.LOCATION }.isGranted)
        assertFalse(items.first { it.id == AppPermissionId.CAMERA }.isGranted)
    }
}
