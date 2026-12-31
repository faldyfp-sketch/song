package id.pembersihhp.scan

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Memeriksa rules/rules.json yang akan diunduh HP. Usulan AI harus lolos uji ini. */
class RulesTest {
    private val text = File("../rules/rules.json").readText()
    private val engine = RiskEngine(Rules.parse(text))

    private val commonPermissions = listOf(
        "INTERNET", "CAMERA", "RECORD_AUDIO", "READ_CONTACTS", "ACCESS_FINE_LOCATION",
        "POST_NOTIFICATIONS", "FOREGROUND_SERVICE", "WAKE_LOCK", "READ_PHONE_STATE", "VIBRATE",
        "CALL_PHONE", "USE_BIOMETRIC", "SYSTEM_ALERT_WINDOW", "REQUEST_INSTALL_PACKAGES",
        "RECEIVE_BOOT_COMPLETED", "READ_SMS", "RECEIVE_SMS",
    ).map { "android.permission.$it" }.toSet()

    @Test fun `aplikasi wajar tetap berisiko rendah`() {
        val base = AppFacts("com.contoh.wajar", "Contoh", requestedPermissions = commonPermissions)
        val normal = mapOf(
            "pesan" to base.copy(
                requestsOverlay = true, requestsInstallPackages = true, startsOnBoot = true,
            ),
            "bank" to base.copy(startsOnBoot = true),
            "jam pintar" to base.copy(notificationAccessActive = true, startsOnBoot = true),
            "pembaca layar" to base.copy(accessibilityActive = true, startsOnBoot = true),
            "tema tanpa ikon" to base.copy(hasLauncherIcon = false),
            "gim dari luar toko" to AppFacts(
                "com.contoh.gim", "Gim", fromOfficialStore = false,
                requestedPermissions = setOf(
                    "android.permission.INTERNET", "android.permission.VIBRATE",
                    "android.permission.WAKE_LOCK",
                ),
            ),
        )
        normal.forEach { (name, app) ->
            val result = engine.evaluate(app)
            assertEquals("$name: ${result.reasons}", RiskLevel.SAFE, result.level)
        }
    }

    @Test fun `trojan bank umum tetap terdeteksi`() {
        val trojan = AppFacts(
            "com.contoh.trojan", "Contoh", fromOfficialStore = false,
            accessibilityActive = true, requestsOverlay = true,
        )
        assertEquals(RiskLevel.SUSPICIOUS, engine.evaluate(trojan).level)
    }

    @Test fun `setiap kriteria baru mencantumkan sumber`() {
        val json = org.json.JSONObject(text)
        for (key in listOf("combos", "knownBad")) {
            val items = json.getJSONArray(key)
            repeat(items.length()) {
                assertTrue(items.getJSONObject(it).getString("source").startsWith("https://"))
            }
        }
    }

    @Test fun `berkas yang salah ditolak`() {
        val broken = listOf(
            "bukan json",
            "{}",
            text.replace("\"schema\": 1", "\"schema\": 2"),
            text.replace("\"accessibility_sideloaded\"", "\"lain\""),
            text.replace(Regex("\"boot\": \\d+"), "\"boot\": 100"),
            text.replace(Regex("\"imitatedNames\": \\["), "\"imitatedNames\": [\"a\","),
        )
        broken.forEach { assertThrows(InvalidRulesException::class.java) { Rules.parse(it) } }
    }
}