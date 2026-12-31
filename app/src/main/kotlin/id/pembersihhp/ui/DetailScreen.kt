package id.pembersihhp.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import id.pembersihhp.remove.RemovalHelper
import id.pembersihhp.scan.RiskLevel
import id.pembersihhp.scan.ScannedApp

@Composable
fun DetailScreen(
    app: ScannedApp,
    isTrusted: Boolean,
    removalFailed: Boolean,
    onBack: () -> Unit,
    onUninstallClosed: () -> Unit,
    onTrustedChange: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val facts = app.facts
    val color = if (facts.isSystem) Neon else levelColor(app.risk.level)
    val uninstall = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { onUninstallClosed() }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TextButton(onClick = onBack) { Text("< Kembali") }
        Text(facts.label, color = color, style = MaterialTheme.typography.headlineMedium)
        Text(
            facts.packageName,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )

        if (facts.isSystem) {
            Text(
                "Ini aplikasi bawaan HP. Aplikasi ini tidak dinilai dan tidak bisa dihapus dari sini, " +
                    "karena menghapusnya bisa merusak sistem.",
            )
        } else {
            Text(
                when (app.risk.level) {
                    RiskLevel.SUSPICIOUS -> "Mencurigakan"
                    RiskLevel.CHECK -> "Perlu dicek"
                    RiskLevel.SAFE -> "Risiko rendah"
                } + " (skor ${app.risk.score} dari 100)",
                color = color,
                style = MaterialTheme.typography.titleLarge,
            )
            if (app.risk.level != RiskLevel.SAFE) {
                Text("Ini dugaan. Jika Anda mengenal dan memakai aplikasi ini, bisa jadi aman.")
            }
            if (app.risk.reasons.isNotEmpty()) {
                Column(
                    Modifier.fillMaxWidth().hudPanel(color).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    app.risk.reasons.forEach { reason ->
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                "+${reason.points}",
                                Modifier.widthIn(min = 36.dp),
                                color = color,
                                fontFamily = FontFamily.Monospace,
                            )
                            Text(reason.text, Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        if (facts.adSdks.isNotEmpty()) {
            Text(
                "Info: memuat iklan dari ${facts.adSdks.joinToString()}. " +
                    "Ini umum pada aplikasi gratis dan tidak menambah skor.",
                style = MaterialTheme.typography.bodySmall,
            )
        }

        if (!facts.isSystem) {
            if (facts.accessibilityActive || facts.deviceAdminActive) {
                Box(Modifier.fillMaxWidth().hudPanel()) {
                    Column(
                        Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            "Sebelum menghapus, matikan dulu:",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        if (facts.accessibilityActive) {
                            OutlinedButton(
                                shape = HudShape,
                                onClick = { RemovalHelper.openAccessibilitySettings(context) },
                            ) { Text("Buka setelan Aksesibilitas") }
                        }
                        if (facts.deviceAdminActive) {
                            OutlinedButton(
                                shape = HudShape,
                                onClick = { RemovalHelper.openDeviceAdminSettings(context) },
                            ) { Text("Buka setelan admin perangkat") }
                        }
                        Text("Cari \"${facts.label}\", matikan, lalu kembali ke sini.")
                    }
                }
            }
            Button(
                onClick = {
                    uninstall.launch(RemovalHelper.uninstallIntent(facts.packageName))
                },
                shape = HudShape,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Hapus aplikasi") }

            if (removalFailed) RemovalFailedCard()

            OutlinedButton(
                onClick = { onTrustedChange(!isTrusted) },
                shape = HudShape,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (isTrusted) "Batalkan kepercayaan" else "Saya percaya aplikasi ini") }
        }
        TextButton(onClick = { RemovalHelper.openAppInfo(context, facts.packageName) }) {
            Text("Buka info aplikasi")
        }
    }
}

@Composable
private fun RemovalFailedCard() {
    Box(Modifier.fillMaxWidth().hudPanel()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Aplikasi masih terpasang", style = MaterialTheme.typography.titleMedium)
            Text("Jika tadi Anda memilih Batal, tekan Hapus aplikasi lagi. Jika penghapusan ditolak:")
            Text("1. Matikan Aksesibilitas dan admin perangkat untuk aplikasi ini.")
            Text(
                "2. Masuk ke Safe Mode: tahan tombol daya, lalu tekan lama pilihan Matikan. " +
                    "Caranya bisa berbeda di tiap merek. Hapus aplikasinya dari Setelan.",
            )
            Text(
                "3. Pilihan terakhir: cadangkan foto dan kontak, lalu reset pabrik. " +
                    "Reset menghapus semua data di HP.",
            )
        }
    }
}