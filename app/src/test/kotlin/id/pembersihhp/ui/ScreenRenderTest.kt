package id.pembersihhp.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import id.pembersihhp.MainActivity
import id.pembersihhp.ScanProgress
import id.pembersihhp.scan.AppFacts
import id.pembersihhp.scan.RiskEngine
import id.pembersihhp.scan.Rules
import id.pembersihhp.scan.ScannedApp
import id.pembersihhp.song.Mouth
import id.pembersihhp.song.SongLine
import id.pembersihhp.song.SongPhase
import id.pembersihhp.song.SongState
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Merender layar dengan data contoh ke build/layar/ agar tampilannya bisa diperiksa tanpa HP. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
// SDK 35 gagal dimuat Robolectric bila jalur folder pengguna mengandung spasi.
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xhdpi")
class ScreenRenderTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private val engine = RiskEngine(Rules.parse(File("../rules/rules.json").readText()))
    private val rulesInfo = "Kriteria versi 1, 2026-12-31"

    private fun app(facts: AppFacts) = ScannedApp(facts, engine.evaluate(facts), 1L)

    private val apps = listOf(
        app(
            AppFacts(
                "com.contoh.hadiah", "Contoh Hadiah Gratis", fromOfficialStore = false,
                hasLauncherIcon = false, accessibilityActive = true, requestsOverlay = true,
            ),
        ),
        app(
            AppFacts(
                "com.contoh.senter", "Contoh Senter Super", fromOfficialStore = false,
                hasLauncherIcon = false, startsOnBoot = true,
            ),
        ),
        app(AppFacts("com.contoh.catatan", "Contoh Catatan")),
        app(AppFacts("com.contoh.sistem", "Contoh Sistem", isSystem = true)),
    )

    private fun render(name: String, expectedText: String, content: @Composable () -> Unit) {
        rule.mainClock.autoAdvance = false
        rule.runOnUiThread {
            rule.activity.setContent {
                HudTheme {
                    Box(Modifier.fillMaxSize().hudBackground()) { content() }
                }
            }
        }
        rule.mainClock.advanceTimeBy(1_500)
        rule.onNodeWithText(expectedText).assertExists()
        rule.runOnUiThread {
            val view = rule.activity.window.decorView
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
            val file = File("build/layar/$name.png").apply { parentFile?.mkdirs() }
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    @Test fun awal() = render("awal", "SIAP") { ListScreen(null, emptySet(), null, false, rulesInfo, {}, {}) }

    @Test fun memindai() = render("memindai", "64%") {
        ScanScreen(ScanProgress(128, 200, apps, apps.take(2)))
    }

    @Test fun hasil() = render("hasil", "2 aplikasi perlu perhatian") {
        ListScreen(apps, emptySet(), null, false, rulesInfo, {}, {})
    }

    @Test fun song() = render("song", "Berbicara...") {
        val lines = listOf(SongLine(true, "Apa itu adware?"), SongLine(false, "Adware adalah aplikasi yang memunculkan iklan mengganggu."))
        SongScreen(
            SongState(SongPhase.SPEAKING, lines = lines), { Mouth.shapeOf('a') },
            {}, {}, {}, {}, {}, {},
        )
    }

    @Test fun detail() = render("detail", "Hapus aplikasi") {
        DetailScreen(apps[0], false, false, {}, {}, {})
    }
}