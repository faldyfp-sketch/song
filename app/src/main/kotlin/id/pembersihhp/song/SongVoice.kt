package id.pembersihhp.song

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener

/** Mendengar dan berbicara memakai layanan suara bawaan HP. Panggil dari thread utama. */
class SongVoice(private val context: Context, private val events: Events) {
    interface Events {
        fun onHeard(text: String)
        fun onHearingFailed(permissionMissing: Boolean)
        fun onMouthCue(cue: MouthCue)
        fun onSpeechEnded()
        fun onVoiceMissing()
    }

    private val main = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var pending: Pair<String, SongLanguage>? = null
    private var ready = false
    private var utterance = 0
    private var spoken = ""

    private val tts: TextToSpeech = TextToSpeech(context) { status ->
        main.post {
            ready = status == TextToSpeech.SUCCESS
            val waiting = pending
            pending = null
            if (waiting != null) speak(waiting.first, waiting.second)
        }
    }

    init {
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String) = ifCurrent(id) {
                events.onMouthCue(MouthCue(spoken, SystemClock.uptimeMillis()))
            }
            override fun onRangeStart(id: String, start: Int, end: Int, frame: Int) = ifCurrent(id) {
                val word = spoken.substring(start.coerceIn(0, spoken.length), end.coerceIn(0, spoken.length))
                events.onMouthCue(MouthCue(word, SystemClock.uptimeMillis()))
            }
            override fun onDone(id: String) = ifCurrent(id) { events.onSpeechEnded() }
            override fun onStop(id: String, interrupted: Boolean) = Unit
            @Deprecated("Diperlukan oleh kelas induk")
            override fun onError(id: String) = ifCurrent(id) { events.onSpeechEnded() }
        })
    }

    /** Abaikan kabar dari ucapan lama yang sudah dihentikan. */
    private fun ifCurrent(id: String, action: () -> Unit) {
        main.post { if (id == utterance.toString()) action() }
    }

    fun speak(text: String, language: SongLanguage) {
        if (!ready) {
            pending = text to language
            return
        }
        val available = tts.setLanguage(language.locale)
        if (available == TextToSpeech.LANG_MISSING_DATA || available == TextToSpeech.LANG_NOT_SUPPORTED) {
            events.onVoiceMissing()
            events.onSpeechEnded()
            return
        }
        spoken = text.take(TextToSpeech.getMaxSpeechInputLength() - 1)
        utterance++
        val result = tts.speak(spoken, TextToSpeech.QUEUE_FLUSH, null, utterance.toString())
        if (result != TextToSpeech.SUCCESS) events.onSpeechEnded()
    }

    fun listen(language: SongLanguage) {
        stop()
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            events.onHearingFailed(permissionMissing = false)
            return
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.tag)
        recognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onResults(results: Bundle) {
                    val text = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull().orEmpty()
                    if (text.isBlank()) events.onHearingFailed(false) else events.onHeard(text)
                }
                override fun onError(error: Int) = events.onHearingFailed(
                    error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS,
                )
                override fun onReadyForSpeech(params: Bundle?) = Unit
                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() = Unit
                override fun onPartialResults(partialResults: Bundle?) = Unit
                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })
            startListening(intent)
        }
    }

    /** Hentikan mikrofon dan suara. */
    fun stop() {
        pending = null
        utterance++
        recognizer?.destroy()
        recognizer = null
        tts.stop()
    }

    fun release() {
        stop()
        tts.shutdown()
    }
}