package id.pembersihhp

import android.content.Context
import id.pembersihhp.scan.ScannedApp

/** Waktu pasang ikut disimpan, jadi aplikasi yang dipasang ulang harus dipercaya ulang. */
class TrustStore(context: Context) {
    private val prefs = context.getSharedPreferences("tepercaya", Context.MODE_PRIVATE)

    fun isTrusted(app: ScannedApp): Boolean =
        prefs.getLong(app.facts.packageName, -1L) == app.firstInstallTime

    fun setTrusted(app: ScannedApp, trusted: Boolean) {
        prefs.edit().apply {
            if (trusted) putLong(app.facts.packageName, app.firstInstallTime)
            else remove(app.facts.packageName)
        }.apply()
    }
}