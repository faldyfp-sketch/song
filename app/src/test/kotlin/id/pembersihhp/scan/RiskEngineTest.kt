package id.pembersihhp.scan

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

class RiskEngineTest {
    // Skor tetap untuk uji ini, supaya pembaruan rules.json tidak mengubah arti ujinya.
    private val engine = RiskEngine(Rules.parse(File("src/test/resources/rules-uji.json").readText()))
    private val clean = AppFacts(packageName = "com.contoh", label = "Contoh")
    private fun score(app: AppFacts) = engine.evaluate(app).score
    private fun level(app: AppFacts) = engine.evaluate(app).level

    @Test fun `aplikasi bersih bernilai nol`() = assertEquals(0, score(clean))

    @Test fun `tiap ciri memberi skor sesuai tabel`() {
        assertEquals(15, score(clean.copy(fromOfficialStore = false)))
        assertEquals(55, score(clean.copy(fromOfficialStore = false, accessibilityActive = true)))
        assertEquals(25, score(clean.copy(deviceAdminActive = true)))
        assertEquals(20, score(clean.copy(hasLauncherIcon = false)))
        assertEquals(15, score(clean.copy(notificationAccessActive = true)))
        assertEquals(10, score(clean.copy(requestsInstallPackages = true)))
        assertEquals(10, score(clean.copy(requestsOverlay = true)))
        assertEquals(5, score(clean.copy(startsOnBoot = true)))
    }

    @Test fun `kombinasi menambah skor`() {
        assertEquals(30, score(clean.copy(accessibilityActive = true, requestsOverlay = true)))
        assertEquals(30, score(clean.copy(smsGranted = true, requestsOverlay = true)))
        assertEquals(20, score(clean.copy(smsGranted = true, accessibilityActive = true)))
        assertEquals(0, score(clean.copy(smsGranted = true)))
        assertEquals(0, score(clean.copy(accessibilityActive = true)))
    }

    @Test fun `nama tiruan hanya dihitung di luar toko resmi dan bukan sistem`() {
        val fake = clean.copy(label = "Google Play Services", fromOfficialStore = false)
        assertEquals(45, score(fake))
        assertEquals(15, score(fake.copy(isSystem = true)))
        assertEquals(0, score(fake.copy(fromOfficialStore = true)))
        assertEquals(45, score(fake.copy(label = " Chrome ")))
        assertEquals(15, score(fake.copy(label = "Chromecast Remote")))
    }

    @Test fun `batas level`() {
        assertEquals(RiskLevel.SAFE, level(clean.copy(deviceAdminActive = true)))
        assertEquals(
            RiskLevel.CHECK,
            level(clean.copy(deviceAdminActive = true, startsOnBoot = true)),
        )
        val fiftyFive = clean.copy(fromOfficialStore = false, accessibilityActive = true)
        assertEquals(RiskLevel.CHECK, level(fiftyFive))
        assertEquals(RiskLevel.SUSPICIOUS, level(fiftyFive.copy(startsOnBoot = true)))
    }

    @Test fun `skor maksimal seratus`() = assertEquals(
        100,
        score(
            clean.copy(
                fromOfficialStore = false, hasLauncherIcon = false, accessibilityActive = true,
                deviceAdminActive = true, requestsOverlay = true, smsGranted = true,
            ),
        ),
    )

    @Test fun `aplikasi pesan dari toko resmi tetap aman`() = assertEquals(
        RiskLevel.SAFE,
        level(
            clean.copy(requestsOverlay = true, requestsInstallPackages = true, startsOnBoot = true),
        ),
    )

    @Test fun `kriteria tambahan perlu semua ciri`() {
        val camera = clean.copy(requestedPermissions = setOf("android.permission.CAMERA"))
        assertEquals(0, score(camera))
        assertEquals(27, score(camera.copy(fromOfficialStore = false)))
    }

    @Test fun `paket malware dikenal ditandai kecuali dari toko resmi`() {
        val bad = clean.copy(packageName = "com.contoh.jahat")
        assertEquals(RiskLevel.SUSPICIOUS, level(bad.copy(fromOfficialStore = false)))
        assertEquals(0, score(bad))
    }

    @Test fun `SDK iklan tidak menambah skor`() =
        assertEquals(0, score(clean.copy(adSdks = listOf("Google AdMob"))))
}