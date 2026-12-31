package id.pembersihhp.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import id.pembersihhp.ScanProgress
import id.pembersihhp.scan.RiskLevel
import id.pembersihhp.scan.ScannedApp

@Composable
fun ScanScreen(progress: ScanProgress) {
    val finished = progress.total > 0 && progress.done == progress.total
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            if (finished) "ANALISIS SELESAI" else "MEMINDAI SISTEM",
            color = Neon,
            fontFamily = FontFamily.Monospace,
            style = MaterialTheme.typography.titleLarge,
        )
        Reactor(
            progress = progress.fraction,
            flagged = progress.flagged,
            modifier = Modifier.widthIn(max = 380.dp).fillMaxWidth().aspectRatio(1f),
        ) {
            Text(
                "${(progress.fraction * 100).toInt()}%",
                color = Color.White,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.displaySmall,
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Stat("dari ${progress.total}", "${progress.done}", Neon, Modifier.weight(1f))
            Stat(
                "Perlu dicek", "${progress.flagged.count { it.risk.level == RiskLevel.CHECK }}",
                Caution, Modifier.weight(1f),
            )
            Stat(
                "Mencurigakan", "${progress.flagged.count { it.risk.level == RiskLevel.SUSPICIOUS }}",
                Danger, Modifier.weight(1f),
            )
        }
        Column(
            Modifier.fillMaxWidth().hudPanel().heightIn(min = 168.dp).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            progress.recent.forEach { LogLine(it) }
        }
    }
}

@Composable
private fun Stat(label: String, value: String, color: Color, modifier: Modifier) {
    Column(
        modifier.hudPanel(color).padding(horizontal = 6.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            value,
            color = color,
            maxLines = 1,
            fontFamily = FontFamily.Monospace,
            style = MaterialTheme.typography.titleLarge,
        )
        Text(label, maxLines = 1, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun LogLine(app: ScannedApp) {
    val rated = !app.facts.isSystem
    val color = if (rated) levelColor(app.risk.level) else MaterialTheme.colorScheme.onSurfaceVariant
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "> ${app.facts.label}",
            Modifier.weight(1f),
            color = color,
            fontFamily = FontFamily.Monospace,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodySmall,
        )
        Text(
            if (rated) "skor ${app.risk.score}" else "sistem",
            color = color,
            fontFamily = FontFamily.Monospace,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}