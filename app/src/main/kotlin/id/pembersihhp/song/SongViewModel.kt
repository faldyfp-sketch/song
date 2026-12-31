package id.pembersihhp.song

import android.app.Application
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import id.pembersihhp.scan.RiskLevel
import id.pembersihhp.scan.ScannedApp
import java.security.GeneralSecurityException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class SongPhase { IDLE, LISTENING, THINKING, SPEAKING }

data class SongState(
    val phase: SongPhase = SongPhase.IDLE,
    val language: SongLanguage = SongLanguage.INDONESIAN,
    val lines: List<SongLine> = emptyList(),
    val notice: String? = null,
    val hasApiKey: Boolean = false,
    val whatsAppAllowed: Boolean = false,
)

class SongViewModel(application: Application) : AndroidViewModel(application), SongVoice.Events {
    private val keyStore = ApiKeyStore(application)
    private val brain = SongBrain()
    private var voice: SongVoice? = null
    private var thinking: Job? = null
    private var cue: MouthCue? = null
    private var announceScan = false

    /** Hanya obrolan bebas; inilah satu-satunya yang dikirim ke AI. */
    private var conversation = emptyList<SongLine>()

    /** Dihubungkan oleh MainActivity. null berarti HP belum dipindai. */
    var flaggedApps: () -> List<ScannedApp>? = { null }
    var startScan: () -> Unit = {}

    var state by mutableStateOf(SongState())
        private set

    fun open() {
        if (voice == null) voice = SongVoice(getApplication(), this)
        refresh()
    }

    fun refresh() {
        state = state.copy(
            hasApiKey = keyStore.hasKey(),
            whatsAppAllowed = WhatsAppInbox.isAllowed(getApplication()),
        )
    }

    fun mouthNow(): MouthShape =
        if (state.phase == SongPhase.SPEAKING) Mouth.at(cue, SystemClock.uptimeMillis())
        else MouthShape.Rest

    fun setLanguage(language: SongLanguage) {
        halt()
        state = state.copy(language = language, notice = null)
    }

    fun toggleListening() {
        if (state.phase != SongPhase.IDLE) {
            halt()
            return
        }
        state = state.copy(phase = SongPhase.LISTENING, notice = null)
        voice?.listen(state.language)
    }

    /** Hentikan semua kegiatan, misalnya saat aplikasi tidak lagi terlihat. */
    fun halt() {
        thinking?.cancel()
        voice?.stop()
        cue = null
        state = state.copy(phase = SongPhase.IDLE)
    }

    fun submit(text: String) {
        val question = text.trim()
        if (question.isEmpty()) return
        halt()
        state = state.copy(notice = null)
        addLine(SongLine(fromUser = true, text = question))
        when (SongCommands.parse(question)) {
            SongCommand.SCAN -> {
                say(pick("Baik, saya mulai memindai HP ini.", "Okay, scanning this phone now."))
                announceScan = true
                startScan()
            }
            SongCommand.RESULTS -> say(resultsText())
            SongCommand.READ_WHATSAPP -> say(whatsAppText())
            SongCommand.FORGET_WHATSAPP -> {
                WhatsAppInbox.clear()
                say(
                    pick(
                        "Pesan WhatsApp sudah saya lupakan. Chat asli Anda tidak berubah.",
                        "I've forgotten the WhatsApp messages. Your actual chats are unchanged.",
                    ),
                )
            }
            SongCommand.HELP -> say(
                pick(
                    "Saya Song. Katakan pindai HP, hasil pindai, atau baca pesan WhatsApp.",
                    "I'm Song. Say scan my phone, scan results, or read my WhatsApp messages.",
                ),
            )
            null -> chat(question)
        }
    }

    fun onScanFinished() {
        if (!announceScan) return
        announceScan = false
        say(resultsText())
    }

    private fun chat(question: String) {
        val language = state.language
        state = state.copy(phase = SongPhase.THINKING)
        thinking = viewModelScope.launch {
            val key = withContext(Dispatchers.IO) { keyStore.load() }
            if (key == null) {
                say(
                    pick(
                        "Untuk obrolan bebas, isi dulu kunci API di Setelan Song. Tanpa itu saya tetap bisa memindai HP dan membaca pesan.",
                        "For free conversation, add an API key in Song settings first. Without it I can still scan the phone and read messages.",
                    ),
                )
                return@launch
            }
            val asked = (conversation + SongLine(true, question)).takeLast(MAX_CONVERSATION)
                .dropWhile { !it.fromUser }
            val answer = withContext(Dispatchers.IO) { brain.reply(key, asked, language) }
            conversation = asked + SongLine(false, answer)
            say(answer)
        }
    }

    private fun resultsText(): String {
        val flagged = flaggedApps() ?: return pick(
            "HP ini belum dipindai. Katakan pindai HP untuk memulai.",
            "This phone hasn't been scanned yet. Say scan my phone to start.",
        )
        if (flagged.isEmpty()) return pick(
            "Saya tidak menemukan aplikasi dengan ciri mencurigakan.",
            "I found no apps with suspicious traits.",
        )
        val names = flagged.take(3).joinToString { it.facts.label }
        val suspicious = flagged.count { it.risk.level == RiskLevel.SUSPICIOUS }
        return pick(
            "Ada ${flagged.size} aplikasi yang perlu diperhatikan, $suspicious di antaranya mencurigakan. Yang teratas: $names. Buka menu Pemindai untuk melihat alasannya.",
            "${flagged.size} apps need attention, and $suspicious of them look suspicious. At the top: $names. Open the scanner menu to see why.",
        )
    }

    private fun whatsAppText(): String {
        if (!WhatsAppInbox.isAllowed(getApplication())) return pick(
            "Saya belum diizinkan membaca notifikasi. Aktifkan di Setelan Song.",
            "I'm not allowed to read notifications yet. Turn it on in Song settings.",
        )
        val messages = WhatsAppInbox.latest(READ_COUNT)
        if (messages.isEmpty()) return pick(
            "Belum ada pesan WhatsApp baru sejak saya diizinkan.",
            "There are no new WhatsApp messages since I was given access.",
        )
        return messages.joinToString("\n") {
            pick("Dari ${it.sender}: ${it.text}", "From ${it.sender}: ${it.text}")
        }
    }

    fun saveApiKey(value: String) {
        val key = value.trim()
        if (key.isEmpty()) return
        val notice = try {
            keyStore.save(key)
            pick("Kunci API tersimpan di HP ini.", "API key saved on this phone.")
        } catch (_: GeneralSecurityException) {
            pick("Kunci API gagal disimpan.", "The API key could not be saved.")
        }
        state = state.copy(notice = notice)
        refresh()
    }

    fun removeApiKey() {
        keyStore.clear()
        conversation = emptyList()
        refresh()
    }

    fun microphoneDenied() {
        state = state.copy(
            phase = SongPhase.IDLE,
            notice = pick(
                "Izin mikrofon belum diberikan. Anda tetap bisa mengetik.",
                "Microphone permission is off. You can still type.",
            ),
        )
    }

    private fun say(text: String) {
        addLine(SongLine(fromUser = false, text = text))
        state = state.copy(phase = SongPhase.SPEAKING)
        voice?.speak(text, state.language) ?: onSpeechEnded()
    }

    private fun addLine(line: SongLine) {
        state = state.copy(lines = (state.lines + line).takeLast(MAX_LINES))
    }

    private fun pick(id: String, en: String) = state.language.pick(id, en)

    override fun onHeard(text: String) = submit(text)

    override fun onHearingFailed(permissionMissing: Boolean) {
        if (permissionMissing) {
            microphoneDenied()
            return
        }
        state = state.copy(
            phase = SongPhase.IDLE,
            notice = pick(
                "Saya tidak mendengar dengan jelas. Coba lagi atau ketik.",
                "I didn't catch that. Try again or type.",
            ),
        )
    }

    override fun onMouthCue(cue: MouthCue) {
        this.cue = cue
    }

    override fun onSpeechEnded() {
        cue = null
        state = state.copy(phase = SongPhase.IDLE)
    }

    override fun onVoiceMissing() {
        state = state.copy(
            notice = pick(
                "Suara bahasa ini belum terpasang. Pasang di setelan Text-to-speech HP.",
                "This language's voice isn't installed. Add it in the phone's Text-to-speech settings.",
            ),
        )
    }

    override fun onCleared() {
        voice?.release()
    }

    private companion object {
        const val MAX_LINES = 30
        const val MAX_CONVERSATION = 20
        const val READ_COUNT = 5
    }
}