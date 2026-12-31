package id.pembersihhp.scan

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import android.view.accessibility.AccessibilityManager
import androidx.core.app.NotificationManagerCompat

data class ScannedApp(
    val facts: AppFacts,
    val risk: RiskResult,
    val firstInstallTime: Long,
)

class AppScanner(private val context: Context) {
    private val pm: PackageManager = context.packageManager

    /**
     * Operasi berat: jalankan di luar thread utama.
     * [engine] menilai tiap aplikasi.
     * [onProgress] menerima jumlah selesai, jumlah total, dan aplikasi yang baru diperiksa.
     */
    suspend fun scan(
        engine: RiskEngine,
        onProgress: suspend (done: Int, total: Int, app: ScannedApp) -> Unit = { _, _, _ -> },
    ): List<ScannedApp> {
        val accessibility = activeAccessibilityPackages()
        val admins = activeAdminPackages()
        val listeners = NotificationManagerCompat.getEnabledListenerPackages(context)
        val withIcon = launcherPackages()

        val installed = pm.getInstalledApplications(0)
            .filter { it.packageName != context.packageName }
        return installed
            .mapIndexedNotNull { index, app ->
                val info = packageInfo(app.packageName) ?: return@mapIndexedNotNull null
                val name = app.packageName
                val requested = info.requestedPermissions.orEmpty().toSet()
                val facts = AppFacts(
                    packageName = name,
                    label = app.loadLabel(pm).toString(),
                    isSystem = app.flags and ApplicationInfo.FLAG_SYSTEM != 0,
                    fromOfficialStore = installerOf(name) in officialStores,
                    hasLauncherIcon = name in withIcon,
                    accessibilityActive = name in accessibility,
                    deviceAdminActive = name in admins,
                    notificationAccessActive = name in listeners,
                    requestsOverlay = Manifest.permission.SYSTEM_ALERT_WINDOW in requested,
                    smsGranted = smsPermissions.any {
                        pm.checkPermission(it, name) == PackageManager.PERMISSION_GRANTED
                    },
                    requestsInstallPackages =
                        Manifest.permission.REQUEST_INSTALL_PACKAGES in requested,
                    startsOnBoot = Manifest.permission.RECEIVE_BOOT_COMPLETED in requested,
                    requestedPermissions = requested,
                    adSdks = adSdksIn(info),
                )
                ScannedApp(facts, engine.evaluate(facts), info.firstInstallTime)
                    .also { onProgress(index + 1, installed.size, it) }
            }
            .sortedWith(
                compareByDescending<ScannedApp> { it.risk.score }
                    .thenBy { it.facts.label.lowercase() },
            )
    }

    private fun packageInfo(name: String): PackageInfo? {
        // Daftar activity bisa terlalu besar untuk sebagian aplikasi; ulangi tanpa daftar itu.
        val flagOptions = listOf(
            PackageManager.GET_PERMISSIONS or PackageManager.GET_ACTIVITIES,
            PackageManager.GET_PERMISSIONS,
        )
        for (flags in flagOptions) {
            try {
                return pm.getPackageInfo(name, flags)
            } catch (_: PackageManager.NameNotFoundException) {
                return null
            } catch (_: RuntimeException) {
                continue
            }
        }
        return null
    }

    private fun installerOf(name: String): String? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            pm.getInstallSourceInfo(name).installingPackageName
        } else {
            @Suppress("DEPRECATION")
            pm.getInstallerPackageName(name)
        }
    } catch (_: PackageManager.NameNotFoundException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }

    private fun launcherPackages(): Set<String> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(intent, 0).map { it.activityInfo.packageName }.toSet()
    }

    private fun activeAccessibilityPackages(): Set<String> =
        context.getSystemService(AccessibilityManager::class.java)
            ?.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            .orEmpty()
            .mapNotNull { it.resolveInfo?.serviceInfo?.packageName }
            .toSet()

    private fun activeAdminPackages(): Set<String> =
        context.getSystemService(DevicePolicyManager::class.java)
            ?.activeAdmins
            .orEmpty()
            .map { it.packageName }
            .toSet()

    private fun adSdksIn(info: PackageInfo): List<String> {
        val activities = info.activities.orEmpty()
        return adSdkPrefixes
            .filter { (prefix, _) -> activities.any { it.name.startsWith(prefix) } }
            .map { it.second }
            .distinct()
    }

    private companion object {
        val officialStores = setOf(
            "com.android.vending",
            "com.sec.android.app.samsungapps",
            "com.xiaomi.mipicks",
            "com.xiaomi.market",
            "com.huawei.appmarket",
            "com.oppo.market",
            "com.heytap.market",
            "com.vivo.appstore",
            "com.bbk.appstore",
            "com.transsnet.store",
            "com.amazon.venezia",
        )
        val smsPermissions = listOf(Manifest.permission.READ_SMS, Manifest.permission.RECEIVE_SMS)
        val adSdkPrefixes = listOf(
            "com.google.android.gms.ads." to "Google AdMob",
            "com.applovin." to "AppLovin",
            "com.unity3d.services.ads." to "Unity Ads",
            "com.unity3d.ads." to "Unity Ads",
            "com.facebook.ads." to "Meta Audience Network",
            "com.ironsource." to "ironSource",
            "com.vungle." to "Vungle",
            "com.mbridge." to "Mintegral",
            "com.bytedance.sdk.openadsdk." to "Pangle",
            "com.inmobi." to "InMobi",
            "com.startapp." to "Start.io",
        )
    }
}