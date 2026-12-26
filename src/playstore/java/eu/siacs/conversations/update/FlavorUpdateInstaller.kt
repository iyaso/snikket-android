package eu.siacs.conversations.update

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import eu.siacs.conversations.BuildConfig
import java.io.File

object FlavorUpdateInstaller {
    const val supportsInAppApkDownload: Boolean = false

    fun canInstallPackages(context: Context): Boolean = false

    fun openInstallPermissionSettings(context: Context) {
        // Not used in Play Store flavor
    }

    fun launchInstaller(context: Context, apkFile: File): Boolean = false

    fun openStoreOrReleasePage(context: Context, fallbackUrl: String?) {
        val appId = BuildConfig.APPLICATION_ID
        val marketIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("market://details?id=$appId"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(marketIntent)
        } catch (_: ActivityNotFoundException) {
            val webUrl = "https://play.google.com/store/apps/details?id=$appId"
            try {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse(webUrl))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            } catch (_: Exception) {
                // No browser available
            }
        }
    }
}
