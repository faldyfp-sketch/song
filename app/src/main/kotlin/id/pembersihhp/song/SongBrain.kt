package id.pembersihhp.song

import com.anthropic.client.okhttp.AnthropicOkHttpClient
import com.anthropic.errors.AnthropicException
import com.anthropic.errors.AnthropicIoException
import com.anthropic.errors.AnthropicServiceException
import com.anthropic.errors.RateLimitException
import com.anthropic.errors.UnauthorizedException
import com.anthropic.models.beta.AnthropicBeta
import com.anthropic.models.beta.messages.BetaOutputConfig
import com.anthropic.models.beta.messages.BetaStopReason
import com.anthropic.models.beta.messages.MessageCreateParams
import java.time.Duration

data class SongLine(val fromUser: Boolean, val text: String)

/** Obrolan bebas lewat Claude API. Panggil di luar thread utama. */
class SongBrain(private val baseUrl: String? = null) {

    /** [conversation] hanya berisi obrolan bebas, bukan pesan WhatsApp atau hasil pemindaian. */
    fun reply(apiKey: String, conversation: List<SongLine>, language: SongLanguage): String {
        val client = AnthropicOkHttpClient.builder()
            .apiKey(apiKey)
            .timeout(Duration.ofSeconds(45))
            .maxRetries(1)
            .apply { baseUrl?.let { baseUrl(it) } }
            .build()
        return try {
            val params = MessageCreateParams.builder()
                .model(MODEL)
                .maxTokens(16_000L)
                .system(systemPrompt(language))
                .outputConfig(BetaOutputConfig.builder().effort(BetaOutputConfig.Effort.LOW).build())
                .fallbacksDefault()
                .addBeta(AnthropicBeta.SERVER_SIDE_FALLBACK_2026_07_01)
            conversation.forEach {
                if (it.fromUser) params.addUserMessage(it.text) else params.addAssistantMessage(it.text)
            }
            val message = client.beta().messages().create(params.build())
            val text = message.content().mapNotNull { it.text().orElse(null)?.text() }
                .joinToString(" ").trim()
            when {
                message.stopReason().orElse(null) == BetaStopReason.REFUSAL -> language.pick(
                    "Maaf, saya tidak bisa membantu untuk hal itu.",
                    "Sorry, I can't help with that.",
                )
                text.isEmpty() -> language.pick(
                    "Maaf, jawabannya kosong. Coba tanya lagi.",
                    "Sorry, I got an empty answer. Please ask again.",
                )
                else -> text
            }
        } catch (_: UnauthorizedException) {
            language.pick(
                "Kunci API ditolak. Periksa lagi di Setelan Song.",
                "The API key was rejected. Check it in Song settings.",
            )
        } catch (_: RateLimitException) {
            language.pick(
                "Batas pemakaian AI tercapai. Coba lagi sebentar lagi.",
                "The AI usage limit was reached. Try again shortly.",
            )
        } catch (e: AnthropicServiceException) {
            language.pick(
                "Layanan AI menolak permintaan, kode ${e.statusCode()}. Periksa saldo akun API Anda atau coba lagi nanti.",
                "The AI service returned error ${e.statusCode()}. Check your API account balance or try again later.",
            )
        } catch (_: AnthropicIoException) {
            language.pick(
                "Saya tidak bisa terhubung ke internet.",
                "I can't connect to the internet.",
            )
        } catch (_: AnthropicException) {
            language.pick("Ada gangguan pada AI. Coba lagi.", "The AI had a problem. Try again.")
        } finally {
            client.close()
        }
    }

    private fun systemPrompt(language: SongLanguage) = """
        You are Song, a friendly voice assistant inside "Pembersih HP", an Android app that looks for
        adware and malware. Your replies are read aloud, so answer in one to three short spoken
        sentences, with no markdown, lists, links or emoji. Reply in ${language.pick("Indonesian", "English")}.
        You cannot see the user's scan results, installed apps or WhatsApp messages. If asked about
        them, say the user can tell you "${language.pick("pindai HP", "scan my phone")}",
        "${language.pick("hasil pindai", "scan results")}" or
        "${language.pick("baca pesan WhatsApp", "read my WhatsApp messages")}", which the phone handles itself.
        Say so when you are not sure of something.
    """.trimIndent()

    private companion object {
        const val MODEL = "claude-opus-5-6"
    }
}