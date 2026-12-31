package id.pembersihhp

import android.app.Application
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import id.pembersihhp.remove.RemovalHelper
import id.pembersihhp.scan.AppScanner
import id.pembersihhp.scan.InvalidRulesException
import id.pembersihhp.scan.RiskEngine
import id.pembersihhp.scan.RiskLevel
import id.pembersihhp.scan.ScannedApp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException

data class ScanProgress(
    val done: Int = 0,
    val total: Int = 0,
    /** Aplikasi yang terakhir diperiksa, terbaru di akhir. */
    val recent: List<ScannedApp> = emptyList(),
    val flagged: List<ScannedApp> = emptyList(),
) {
    val fraction: Float get() = if (total == 0) 0f else done.toFloat() / total
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val scanner = AppScanner(application)
    private val trustStore = TrustStore(application)
    private val rulesStore = RulesStore(application)
    private var scanJob: Job? = null

    var rules by mutableStateOf(rulesStore.load())
        private set
    private var updateJob: Job? = null

    /** null berarti belum pernah dipindai. */
    var apps by mutableStateOf<List<ScannedApp>?>(null)
        private set
    var trusted by mutableStateOf<Set<String>>(emptySet())
        private set
    /** Terisi hanya selama pemindaian layar penuh. */
    var progress by mutableStateOf<ScanProgress?>(null)
        private set
    var scanFailed by mutableStateOf(false)
        private set
    var selectedPackage by mutableStateOf<String?>(null)
        private set
    var removedLabel by mutableStateOf<String?>(null)
        private set
    var removalFailed by mutableStateOf(false)
        private set

    init {
        checkForNewRules()
    }

    private fun checkForNewRules() {
        if (updateJob?.isActive == true || !rulesStore.isCheckDue()) return
        updateJob = viewModelScope.launch {
            try {
                rules = withContext(Dispatchers.IO) { rulesStore.update(rules) }
            } catch (_: IOException) {
                // Tanpa internet, kriteria yang sudah ada tetap dipakai.
            } catch (_: InvalidRulesException) {
                // Berkas rusak ditolak; kriteria yang sudah ada tetap dipakai.
            }
        }
    }

    /** Pemindaian dengan tampilan layar penuh. */
    fun startScan() {
        removedLabel = null
        checkForNewRules()
        runScan(visible = true)
    }

    /** Segarkan diam-diam setelah pengguna kembali dari layar setelan. */
    fun onResume() {
        if (apps != null && progress == null) runScan(visible = false)
    }

    private fun runScan(visible: Boolean) {
        scanJob?.cancel()
        progress = if (visible) ScanProgress() else null
        scanFailed = false
        scanJob = viewModelScope.launch {
            try {
                // Beri kesempatan singkat agar pemindaian memakai kriteria terbaru.
                if (visible) withTimeoutOrNull(UPDATE_WAIT_MS) { updateJob?.join() }
                val engine = RiskEngine(rules)
                val (result, trustedNames) = withContext(Dispatchers.Default) {
                    val found = if (visible) visibleScan(engine) else scanner.scan(engine)
                    found to found.filter(trustStore::isTrusted)
                        .map { it.facts.packageName }.toSet()
                }
                apps = result
                trusted = trustedNames
                if (result.none { it.facts.packageName == selectedPackage }) selectedPackage = null
            } catch (e: CancellationException) {
                throw e
            } catch (_: RuntimeException) {
                scanFailed = true
            }
            progress = null
        }
    }

    private suspend fun visibleScan(engine: RiskEngine): List<ScannedApp> {
        val start = SystemClock.elapsedRealtime()
        var state = ScanProgress()
        val result = scanner.scan(engine) { done, total, app ->
            val flagged = !app.facts.isSystem && app.risk.level != RiskLevel.SAFE &&
                !trustStore.isTrusted(app)
            state = ScanProgress(
                done = done,
                total = total,
                recent = (state.recent + app).takeLast(LOG_LINES),
                flagged = if (flagged) state.flagged + app else state.flagged,
            )
            progress = state
            // Pemindaian asli bisa terlalu cepat untuk diikuti; beri jeda agar prosesnya terlihat.
            val target = start + MIN_SCAN_MS * done / total
            val wait = target - SystemClock.elapsedRealtime()
            if (wait > 0) delay(wait)
        }
        progress = state.copy(done = state.total)
        delay(FINISH_HOLD_MS)
        return result
    }

    /** Aplikasi yang perlu perhatian, atau null bila belum dipindai. */
    fun flaggedApps(): List<ScannedApp>? = apps?.filter {
        !it.facts.isSystem && it.risk.level != RiskLevel.SAFE && it.facts.packageName !in trusted
    }

    /** Mencari aplikasi yang boleh dihapus dari namanya, atau null bila belum dipindai. */
    fun findRemovable(name: String): List<ScannedApp>? {
        val removable = apps?.filter { !it.facts.isSystem } ?: return null
        val exact = removable.filter { it.facts.label.equals(name, ignoreCase = true) }
        return exact.ifEmpty { removable.filter { it.facts.label.contains(name, ignoreCase = true) } }
    }

    fun select(packageName: String?) {
        selectedPackage = packageName
        removalFailed = false
        removedLabel = null
    }

    fun setTrusted(app: ScannedApp, value: Boolean) {
        trustStore.setTrusted(app, value)
        trusted = if (value) trusted + app.facts.packageName else trusted - app.facts.packageName
    }

    fun checkRemoval(app: ScannedApp) {
        viewModelScope.launch {
            // Penghapusan bisa selesai sesaat setelah dialog tertutup.
            repeat(6) {
                if (!RemovalHelper.isInstalled(getApplication(), app.facts.packageName)) {
                    select(null)
                    removedLabel = app.facts.label
                    runScan(visible = false)
                    return@launch
                }
                delay(500)
            }
            removalFailed = true
        }
    }

    private companion object {
        const val UPDATE_WAIT_MS = 5_000L
        const val LOG_LINES = 6
        const val MIN_SCAN_MS = 5_000L
        const val FINISH_HOLD_MS = 700L
    }
}