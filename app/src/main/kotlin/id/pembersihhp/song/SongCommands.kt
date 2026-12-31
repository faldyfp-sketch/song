package id.pembersihhp.song

import java.util.Locale

enum class SongLanguage(val tag: String, val label: String) {
    INDONESIAN("id-ID", "Indonesia"),
    ENGLISH("en-US", "English");

    val locale: Locale get() = Locale.forLanguageTag(tag)

    fun pick(id: String, en: String): String = if (this == INDONESIAN) id else en
}

/** Perintah yang dijawab di HP, tanpa AI dan tanpa internet. */
enum class SongCommand { SCAN, RESULTS, READ_WHATSAPP, FORGET_WHATSAPP, HELP }

object SongCommands {
    private val phone = setOf("hp", "handphone", "ponsel", "aplikasi", "phone", "app", "apps")
    private val whatsapp = setOf("wa", "whatsapp", "whatsap")
    private val readWords = setOf(
        "baca", "bacakan", "pesan", "chat", "cek", "ada", "read", "message", "messages", "check", "any",
    )

    /** null berarti bukan perintah, jadi diteruskan ke obrolan. */
    fun parse(text: String): SongCommand? {
        val words = text.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }.toSet()
        fun any(vararg options: String) = options.any { it in words }
        val aboutPhone = words.any { it in phone }
        val aboutWhatsApp = words.any { it in whatsapp }
        return when {
            aboutWhatsApp && any("hapus", "lupakan", "forget", "delete", "clear") ->
                SongCommand.FORGET_WHATSAPP
            aboutWhatsApp && words.any { it in readWords } -> SongCommand.READ_WHATSAPP
            any("hasil", "results", "result") && (aboutPhone || any("pindai", "pemindaian", "scan")) ->
                SongCommand.RESULTS
            aboutPhone && any("mencurigakan", "berbahaya", "suspicious", "dangerous") ->
                SongCommand.RESULTS
            any("pindai", "scan") -> SongCommand.SCAN
            aboutPhone && any("periksa", "cek", "check") -> SongCommand.SCAN
            any("bantuan", "help") || words.containsAll(setOf("bisa", "apa", "kamu")) ->
                SongCommand.HELP
            else -> null
        }
    }
}