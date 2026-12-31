package id.pembersihhp.scan

/** Fakta tentang satu aplikasi, tanpa ketergantungan pada API Android. */
data class AppFacts(
    val packageName: String,
    val label: String,
    val isSystem: Boolean = false,
    val fromOfficialStore: Boolean = true,
    val hasLauncherIcon: Boolean = true,
    val accessibilityActive: Boolean = false,
    val deviceAdminActive: Boolean = false,
    val notificationAccessActive: Boolean = false,
    val requestsOverlay: Boolean = false,
    val smsGranted: Boolean = false,
    val requestsInstallPackages: Boolean = false,
    val startsOnBoot: Boolean = false,
    val requestedPermissions: Set<String> = emptySet(),
    /** Hanya informasi, tidak memengaruhi skor. */
    val adSdks: List<String> = emptyList(),
)

enum class RiskLevel { SAFE, CHECK, SUSPICIOUS }

data class Reason(val text: String, val points: Int)

data class RiskResult(val score: Int, val level: RiskLevel, val reasons: List<Reason>)

class RiskEngine(private val rules: Rules) {
    private companion object {
        const val CHECK_FROM = 30
        const val SUSPICIOUS_FROM = 60
        const val KNOWN_BAD_POINTS = 60
    }

    fun evaluate(app: AppFacts): RiskResult {
        val reasons = buildList {
            fun rule(matches: Boolean, id: String, text: String) {
                val points = rules.points.getValue(id)
                if (matches && points > 0) add(Reason(text, points))
            }
            // Malware bisa meniru nama paket aplikasi asli, jadi versi dari toko resmi dikecualikan.
            rules.knownBad[app.packageName]?.takeIf { !app.fromOfficialStore }?.let {
                add(
                    Reason(
                        "Nama paketnya sama dengan malware ${it.family} yang dilaporkan peneliti keamanan.",
                        KNOWN_BAD_POINTS,
                    ),
                )
            }
            rule(
                app.accessibilityActive && !app.fromOfficialStore, "accessibility_sideloaded",
                "Layanan Aksesibilitasnya aktif, padahal bukan dari toko resmi. Aplikasi ini bisa membaca layar dan menekan tombol sendiri.",
            )
            rule(
                imitatesSystem(app), "imitates_system",
                "Namanya mirip aplikasi Google atau sistem, tetapi bukan aplikasi bawaan dan bukan dari toko resmi.",
            )
            rule(
                app.deviceAdminActive, "device_admin",
                "Menjadi admin perangkat, sehingga lebih sulit dihapus.",
            )
            rule(
                app.accessibilityActive && app.requestsOverlay, "accessibility_overlay",
                "Bisa mengendalikan layar sekaligus menampilkan jendela di atas aplikasi lain. Pencuri data bank sering memakai gabungan ini.",
            )
            rule(
                app.smsGranted && (app.requestsOverlay || app.accessibilityActive), "sms_overlay",
                "Diizinkan membaca SMS dan bisa menutupi atau mengendalikan layar. Kode OTP bisa dicuri.",
            )
            rule(
                !app.hasLauncherIcon, "hidden_icon",
                "Tidak punya ikon di menu aplikasi, sehingga sulit ditemukan.",
            )
            rule(
                !app.fromOfficialStore, "sideloaded",
                "Dipasang dari luar toko aplikasi resmi.",
            )
            rule(
                app.notificationAccessActive, "notification_access",
                "Bisa membaca semua notifikasi, termasuk isi pesan dan kode OTP.",
            )
            rule(
                app.requestsInstallPackages, "install_packages",
                "Bisa meminta memasang aplikasi lain.",
            )
            rule(
                app.requestsOverlay, "overlay",
                "Bisa meminta tampil di atas aplikasi lain. Adware memakainya untuk memunculkan iklan.",
            )
            rule(
                app.startsOnBoot, "boot",
                "Berjalan otomatis saat HP dinyalakan.",
            )
            rules.combos
                .filter { combo ->
                    app.requestedPermissions.containsAll(combo.permissions) &&
                        combo.signals.all { it.matches(app) }
                }
                .forEach { add(Reason(it.text, it.points)) }
        }
        val score = reasons.sumOf { it.points }.coerceAtMost(100)
        val level = when {
            score >= SUSPICIOUS_FROM -> RiskLevel.SUSPICIOUS
            score >= CHECK_FROM -> RiskLevel.CHECK
            else -> RiskLevel.SAFE
        }
        return RiskResult(score, level, reasons)
    }

    private fun imitatesSystem(app: AppFacts): Boolean {
        if (app.isSystem || app.fromOfficialStore) return false
        val name = app.label.trim().lowercase()
        return name in rules.imitatedExactNames || rules.imitatedNames.any { it in name }
    }
}