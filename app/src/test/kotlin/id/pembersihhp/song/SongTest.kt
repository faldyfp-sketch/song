package id.pembersihhp.song

import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SongTest {
    @Test fun `perintah Indonesia dan Inggris dikenali`() {
        val expected = mapOf(
            "Tolong pindai HP saya" to SongCommand.SCAN,
            "scan my phone" to SongCommand.SCAN,
            "cek aplikasi di hp" to SongCommand.SCAN,
            "bacakan hasil pindai" to SongCommand.RESULTS,
            "ada aplikasi berbahaya?" to SongCommand.RESULTS,
            "scan results" to SongCommand.RESULTS,
            "Baca pesan WhatsApp" to SongCommand.READ_WHATSAPP,
            "any WhatsApp messages?" to SongCommand.READ_WHATSAPP,
            "lupakan pesan WA" to SongCommand.FORGET_WHATSAPP,
            "kamu bisa apa" to SongCommand.HELP,
            "berhenti" to SongCommand.STOP,
        )
        expected.forEach { (text, command) -> assertEquals(text, command, SongCommands.parse(text)) }
    }

    @Test fun `nama aplikasi yang ingin dihapus dikenali`() {
        assertEquals("Senter Super", SongCommands.appToRemove("Tolong hapus aplikasi Senter Super"))
        assertEquals("Torch Pro", SongCommands.appToRemove("uninstall Torch Pro."))
        assertNull(SongCommands.appToRemove("hapus pesan WhatsApp"))
        assertNull(SongCommands.appToRemove("bagaimana cara hapus virus"))
    }

    @Test fun `obrolan biasa bukan perintah`() {
        listOf("apa itu malware", "cek cuaca besok", "tell me a story", "").forEach {
            assertNull(it, SongCommands.parse(it))
        }
    }

    @Test fun `mulut mengikuti huruf lalu menutup`() {
        val cue = MouthCue("am", startMs = 1_000)
        assertEquals(Mouth.shapeOf('a'), Mouth.at(cue, 1_000))
        assertEquals(Mouth.shapeOf('m'), Mouth.at(cue, 1_000 + Mouth.LETTER_MS))
        assertEquals(MouthShape.Rest, Mouth.at(cue, 1_000 + 2 * Mouth.LETTER_MS))
        assertTrue(Mouth.shapeOf('a').open > Mouth.shapeOf('i').open)
        assertTrue(Mouth.shapeOf('i').width > Mouth.shapeOf('u').width)
    }

    @Test fun `kotak pesan tidak menggandakan dan membatasi jumlah`() {
        WhatsAppInbox.clear()
        repeat(60) { WhatsAppInbox.add(ChatMessage("Contoh", "Pesan $it", it.toLong())) }
        WhatsAppInbox.add(ChatMessage("Contoh", "Pesan 59", 59))
        assertEquals(50, WhatsAppInbox.latest(100).size)
        assertEquals("Pesan 59", WhatsAppInbox.latest(1).single().text)
        WhatsAppInbox.clear()
    }

    private fun ask(response: MockResponse, check: (JSONObject, String?) -> Unit = { _, _ -> }): String {
        val server = MockWebServer()
        server.enqueue(response)
        server.start()
        try {
            val answer = SongBrain(server.url("/").toString().trimEnd('/'))
                .reply("kunci-uji", listOf(SongLine(true, "Halo")), SongLanguage.INDONESIAN)
            val request = server.takeRequest()
            check(JSONObject(request.body.readUtf8()), request.getHeader("x-api-key") ?: request.getHeader("Authorization"))
            return answer
        } finally {
            server.shutdown()
        }
    }

    private fun message(stopReason: String, content: String) = MockResponse()
        .setHeader("Content-Type", "application/json")
        .setBody(
            """{"id":"msg_uji","type":"message","role":"assistant","model":"claude-opus-5-6",
            "content":$content,"stop_reason":"$stopReason","stop_sequence":null,
            "usage":{"input_tokens":1,"output_tokens":1}}""",
        )

    @Test fun `jawaban AI dibaca dan permintaannya benar`() {
        val answer = ask(message("end_turn", """[{"type":"text","text":"Halo juga."}]""")) { body, key ->
            assertEquals("claude-opus-5-6", body.getString("model"))
            assertEquals("low", body.getJSONObject("output_config").getString("effort"))
            assertFalse(body.has("thinking"))
            // Tanpa mencetak nilainya, agar kredensial lain di komputer ini tidak pernah muncul di laporan.
            assertTrue("kunci pengguna harus dipakai", key == "kunci-uji" || key == "Bearer kunci-uji")
        }
        assertEquals("Halo juga.", answer)
    }

    @Test fun `penolakan dan kunci salah dijelaskan`() {
        assertTrue(ask(message("refusal", "[]")).contains("tidak bisa membantu"))
        val unauthorized = MockResponse().setResponseCode(401)
            .setHeader("Content-Type", "application/json")
            .setBody("""{"type":"error","error":{"type":"authentication_error","message":"x"}}""")
        assertTrue(ask(unauthorized).contains("Kunci API ditolak"))
    }
}