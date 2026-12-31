package id.pembersihhp.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import id.pembersihhp.scan.RiskLevel
import id.pembersihhp.scan.ScannedApp

@Composable
fun ListScreen(
    apps: List<ScannedApp>?,
    trustedPackages: Set<String>,
    removedLabel: String?,
    scanFailed: Boolean,
    rulesInfo: String,
    onScan: () -> Unit,
    onSelect: (String) -> Unit,
) {
    var showSafe by rememberSaveable { mutableStateOf(false) }
    var showSystem by rememberSaveable { mutableStateOf(false) }

    val (system, user) = apps.orEmpty().partition { it.facts.isSystem }
    val (trusted, rated) = user.partition { it.facts.packageName in trustedPackages }
    val byLevel = rated.groupBy { it.risk.level }
    val suspicious = byLevel[RiskLevel.SUSPICIOUS].orEmpty()
    val check = byLevel[RiskLevel.CHECK].orEmpty()
    val safe = byLevel[RiskLevel.SAFE].orEmpty()

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Header(apps != null, suspicious, check, removedLabel, scanFailed, rulesInfo, onScan)
        }
        section("Mencurigakan", suspicious, onSelect)
        section("Perlu dicek", check, onSelect)
        section("Anda percayai", trusted, onSelect)
        collapsible("Risiko rendah", safe, showSafe, { showSafe = !showSafe }, onSelect)
        collapsible(
            "Aplikasi sistem (tidak dinilai)", system, showSystem,
            { showSystem = !showSystem }, onSelect,
        )
    }
}

@Composable
private fun Header(
    scanned: Boolean,
    suspicious: List<ScannedApp>,
    check: List<ScannedApp>,
    removedLabel: String?,
    scanFailed: Boolean,
    rulesInfo: String,
    onScan: () -> Unit,
) {
    val color = when {
        suspicious.isNotEmpty() -> Danger
        check.isNotEmpty() -> Caution
        else -> Neon
    }
    val flagged = suspicious + check
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            "PEMBERSIH HP",
            color = Neon,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleLarge,
        )
        Reactor(
            progress = null,
            flagged = flagged,
            color = color,
            modifier = Modifier
                .widthIn(max = if (scanned) 220.dp else 320.dp)
                .fillMaxWidth()
                .aspectRatio(1f),
        ) {
            Text(
                if (scanned) "${flagged.size}" else "SIAP",
                color = Color.White,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.displaySmall,
            )
        }
        Text(
            when {
                !scanned -> "Periksa aplikasi di HP ini"
                flagged.isEmpty() -> "Tidak ada ciri mencurigakan"
                else -> "${flagged.size} aplikasi perlu perhatian"
            },
            color = color,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.headlineSmall,
        )
        if (!scanned) {
            Text(
                "Pemindaian dilakukan di HP ini, dan daftar aplikasi Anda tidak dikirim. " +
                    "Hasilnya berupa dugaan berdasarkan ciri aplikasi, bukan kepastian.",
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        removedLabel?.let { Text("$it sudah dihapus.", color = Neon) }
        if (scanFailed) Text("Pemindaian gagal. Coba lagi.", color = Danger)
        Button(
            onClick = onScan,
            shape = HudShape,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) {
            Text(if (scanned) "Pindai ulang" else "Mulai pindai", fontWeight = FontWeight.Bold)
        }
        Text(
            rulesInfo,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

private fun LazyListScope.section(
    title: String,
    apps: List<ScannedApp>,
    onSelect: (String) -> Unit,
) {
    if (apps.isEmpty()) return
    item {
        Text(
            "$title (${apps.size})",
            Modifier.padding(top = 10.dp),
            style = MaterialTheme.typography.titleMedium,
        )
    }
    appRows(apps, onSelect)
}

private fun LazyListScope.collapsible(
    title: String,
    apps: List<ScannedApp>,
    expanded: Boolean,
    onToggle: () -> Unit,
    onSelect: (String) -> Unit,
) {
    if (apps.isEmpty()) return
    item {
        TextButton(onClick = onToggle) {
            Text("${if (expanded) "Sembunyikan" else "Tampilkan"}: $title (${apps.size})")
        }
    }
    if (expanded) appRows(apps, onSelect)
}

private fun LazyListScope.appRows(apps: List<ScannedApp>, onSelect: (String) -> Unit) {
    items(apps, key = { it.facts.packageName }) { app ->
        val color = if (app.facts.isSystem) Neon else levelColor(app.risk.level)
        Row(
            Modifier
                .fillMaxWidth()
                .clip(HudShape)
                .clickable { onSelect(app.facts.packageName) }
                .hudPanel(color)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(app.facts.label, style = MaterialTheme.typography.titleMedium)
                Text(
                    app.facts.packageName,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (!app.facts.isSystem) {
                Text(
                    "${app.risk.score}",
                    color = color,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.headlineSmall,
                )
            }
        }
    }
}