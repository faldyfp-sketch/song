package id.pembersihhp.scan

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** Kriteria tambahan: berlaku bila semua [permissions] diminta dan semua [signals] terpenuhi. */
data class Combo(
    val permissions: Set<String>,
    val signals: Set<Signal>,
    val points: Int,
    val text: String,
)

data class KnownBad(val packageName: String, val family: String)

/** Ciri yang boleh dipakai oleh kriteria tambahan di rules.json. */
enum class Signal(val matches: (AppFacts) -> Boolean) {
    SIDELOADED({ !it.fromOfficialStore }),
    HIDDEN_ICON({ !it.hasLauncherIcon }),
    ACCESSIBILITY_ACTIVE({ it.accessibilityActive }),
    DEVICE_ADMIN_ACTIVE({ it.deviceAdminActive }),
    NOTIFICATION_ACCESS_ACTIVE({ it.notificationAccessActive }),
    SMS_GRANTED({ it.smsGranted }),
}

class InvalidRulesException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Kriteria dari rules/rules.json. Berkas ini bisa datang dari internet, jadi semua nilai dibatasi.
 * Batas level dan daftar toko resmi sengaja tetap di kode agar tidak bisa dilonggarkan dari jauh.
 */
class Rules private constructor(
    val version: Int,
    val updated: String,
    val points: Map<String, Int>,
    val imitatedNames: List<String>,
    val imitatedExactNames: Set<String>,
    val combos: List<Combo>,
    val knownBad: Map<String, KnownBad>,
) {
    companion object {
        const val MAX_POINTS = 40
        private const val MAX_ITEMS = 2_000
        private val pointIds = setOf(
            "accessibility_sideloaded", "imitates_system", "device_admin", "accessibility_overlay",
            "sms_overlay", "hidden_icon", "sideloaded", "notification_access", "install_packages",
            "overlay", "boot",
        )
        private val packagePattern = Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+")
        private val datePattern = Regex("\\d{4}-\\d{2}-\\d{2}")

        @Throws(InvalidRulesException::class)
        fun parse(text: String): Rules = try {
            read(JSONObject(text))
        } catch (e: JSONException) {
            throw InvalidRulesException("Format JSON salah", e)
        }

        private fun read(json: JSONObject): Rules {
            check(json.getInt("schema") == 1, "schema tidak dikenal")
            val version = json.getInt("version")
            check(version >= 1, "version harus positif")
            val updated = json.getString("updated")
            check(datePattern.matches(updated), "updated harus berupa tanggal")

            val pointsJson = json.getJSONObject("points")
            check(pointsJson.keys().asSequence().toSet() == pointIds, "daftar points tidak sesuai")
            val points = pointIds.associateWith { pointsIn(pointsJson, it) }

            val combos = json.getJSONArray("combos").objects().map { item ->
                val signals = item.getJSONArray("signals").strings().map { name ->
                    Signal.entries.find { it.name == name }
                        ?: throw InvalidRulesException("signal tidak dikenal: $name")
                }.toSet()
                val permissions = item.getJSONArray("permissions").strings().toSet()
                check(signals.size + permissions.size >= 2, "combo perlu minimal dua ciri")
                Combo(permissions, signals, pointsIn(item, "points"), textIn(item, "text"))
            }
            val knownBad = json.getJSONArray("knownBad").objects().map { item ->
                val name = textIn(item, "package")
                check(packagePattern.matches(name), "nama paket salah: $name")
                KnownBad(name, textIn(item, "family"))
            }
            return Rules(
                version, updated, points,
                json.getJSONArray("imitatedNames").strings().map { it.lowercase() }
                    .onEach { check(it.length >= 4, "imitatedNames terlalu pendek: $it") },
                json.getJSONArray("imitatedExactNames").strings().map { it.lowercase() }.toSet(),
                combos,
                knownBad.associateBy { it.packageName },
            )
        }

        private fun pointsIn(json: JSONObject, key: String): Int = json.getInt(key).also {
            check(it in 0..MAX_POINTS, "$key harus 0 sampai $MAX_POINTS")
        }

        private fun textIn(json: JSONObject, key: String): String = json.getString(key).also {
            check(it.isNotBlank() && it.length <= 300, "$key kosong atau terlalu panjang")
        }

        private fun JSONArray.objects(): List<JSONObject> {
            check(length() <= MAX_ITEMS, "daftar terlalu panjang")
            return List(length()) { getJSONObject(it) }
        }

        private fun JSONArray.strings(): List<String> {
            check(length() <= MAX_ITEMS, "daftar terlalu panjang")
            return List(length()) { getString(it).trim() }
                .onEach { check(it.isNotEmpty(), "teks kosong di dalam daftar") }
        }

        private fun check(valid: Boolean, message: String) {
            if (!valid) throw InvalidRulesException(message)
        }
    }
}