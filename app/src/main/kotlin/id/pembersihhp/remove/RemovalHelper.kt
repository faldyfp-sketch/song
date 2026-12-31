package id.pembersihhp.remove

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings

object RemovalHelper {
    /** Android selalu menampilkan dialog konfirmasi untuk intent ini. */
    fun uninstallIntent(packageName: String) =
        Intent(Intent.ACTION_DELETE, Uri.fromParts("package", packageName, null))

    fun openAccessibilitySettings(context: Context) =
        openFirst(context, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))

    fun openDeviceAdminSettings(context: Context) = openFirst(
        context,
        // Tidak ada intent resmi untuk daftar admin; bila merek HP memakai nama lain, buka Keamanan.
        Intent().setComponent(
            ComponentName("com.android.settings", "com.android.settings.DeviceAdminSettings"),
        ),
        Intent(Settings.ACTION_SECURITY_SETTINGS),
    )

    fun openAppInfo(context: Context, packageName: String) = openFirst(
        context,
        Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", packageName, null),
        ),
    )

    fun isInstalled(context: Context, packageName: String): Boolean = try {
        context.packageManager.getApplicationInfo(packageName, 0)
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    private fun openFirst(context: Context, vararg intents: Intent) {
        for (intent in listOf(*intents, Intent(Settings.ACTION_SETTINGS))) {
            try {
                context.startActivity(intent)
                return
            } catch (_: ActivityNotFoundException) {
                continue
            } catch (_: SecurityException) {
                continue
            }
        }
    }
}