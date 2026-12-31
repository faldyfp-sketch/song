package id.pembersihhp

import android.content.Context
import android.util.AtomicFile
import id.pembersihhp.scan.InvalidRulesException
import id.pembersihhp.scan.Rules
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Menyimpan kriteria: bawaan APK, atau versi lebih baru yang sudah diunduh. */
class RulesStore(private val context: Context) {
    private val file = AtomicFile(File(context.filesDir, "rules.json"))
    private val prefs = context.getSharedPreferences("kriteria", Context.MODE_PRIVATE)

    fun load(): Rules {
        val bundled = Rules.parse(
            context.assets.open("rules.json").bufferedReader().use { it.readText() },
        )
        val downloaded = try {
            Rules.parse(file.readFully().decodeToString())
        } catch (_: IOException) {
            null
        } catch (_: InvalidRulesException) {
            null
        }
        return if (downloaded != null && downloaded.version > bundled.version) downloaded else bundled
    }

    fun isCheckDue(now: Long = System.currentTimeMillis()): Boolean =
        BuildConfig.RULES_URL.isNotEmpty() && now - prefs.getLong(LAST_CHECK, 0L) !in 0 until DAY_MS

    /** Mengunduh kriteria. Hanya meminta satu berkas; tidak mengirim data tentang HP. */
    @Throws(IOException::class, InvalidRulesException::class)
    fun update(current: Rules): Rules {
        val text = download(BuildConfig.RULES_URL)
        val fresh = Rules.parse(text)
        prefs.edit().putLong(LAST_CHECK, System.currentTimeMillis()).apply()
        // Versi lama ditolak agar kriteria tidak bisa dimundurkan.
        if (fresh.version <= current.version) return current
        val out = file.startWrite()
        try {
            out.write(text.encodeToByteArray())
            file.finishWrite(out)
        } catch (e: IOException) {
            file.failWrite(out)
            throw e
        }
        return fresh
    }

    private fun download(address: String): String {
        val url = URL(address)
        if (url.protocol != "https") throw IOException("Alamat kriteria harus HTTPS")
        val connection = url.openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                throw IOException("Server menjawab ${connection.responseCode}")
            }
            val result = ByteArrayOutputStream()
            connection.inputStream.use { input ->
                val buffer = ByteArray(8_192)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    result.write(buffer, 0, read)
                    if (result.size() > MAX_BYTES) throw IOException("Berkas kriteria terlalu besar")
                }
            }
            return result.toByteArray().decodeToString()
        } finally {
            connection.disconnect()
        }
    }

    private companion object {
        const val LAST_CHECK = "terakhir_dicek"
        const val DAY_MS = 24 * 60 * 60 * 1_000L
        const val TIMEOUT_MS = 4_000
        const val MAX_BYTES = 512 * 1_024
    }
}