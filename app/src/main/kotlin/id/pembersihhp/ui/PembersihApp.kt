package id.pembersihhp.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import id.pembersihhp.MainViewModel
import id.pembersihhp.song.SongViewModel

@Composable
fun PembersihApp(vm: MainViewModel, song: SongViewModel) = HudTheme {
    var songOpen by rememberSaveable { mutableStateOf(false) }
    val progress = vm.progress
    val selected = vm.apps?.find { it.facts.packageName == vm.selectedPackage }
    BackHandler(enabled = songOpen) { songOpen = false }
    BackHandler(enabled = !songOpen && selected != null) { vm.select(null) }

    LaunchedEffect(songOpen) { if (songOpen) song.open() else song.halt() }
    LaunchedEffect(song.requestedPackage) {
        song.requestedPackage?.let {
            vm.select(it)
            songOpen = false
            song.requestHandled()
        }
    }
    LaunchedEffect(progress == null) { if (progress == null) song.onScanFinished() }

    Scaffold(
        Modifier.hudBackground(),
        containerColor = Color.Transparent,
        bottomBar = {
            if (progress == null) MenuBar(songOpen) { songOpen = it }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                progress != null -> ScanScreen(progress)
                songOpen -> SongScreen(
                    state = song.state,
                    mouth = song::mouthNow,
                    onMic = song::toggleListening,
                    onMicDenied = song::microphoneDenied,
                    onSubmit = song::submit,
                    onLanguage = song::setLanguage,
                    onSaveKey = song::saveApiKey,
                    onRemoveKey = song::removeApiKey,
                )
                selected != null -> DetailScreen(
                    app = selected,
                    isTrusted = selected.facts.packageName in vm.trusted,
                    removalFailed = vm.removalFailed,
                    onBack = { vm.select(null) },
                    onUninstallClosed = { vm.checkRemoval(selected) },
                    onTrustedChange = { vm.setTrusted(selected, it) },
                )
                else -> ListScreen(
                    apps = vm.apps,
                    trustedPackages = vm.trusted,
                    removedLabel = vm.removedLabel,
                    scanFailed = vm.scanFailed,
                    rulesInfo = "Kriteria versi ${vm.rules.version}, ${vm.rules.updated}",
                    onScan = vm::startScan,
                    onSelect = vm::select,
                )
            }
        }
    }
}

@Composable
private fun MenuBar(songOpen: Boolean, onChange: (Boolean) -> Unit) {
    PrimaryTabRow(
        selectedTabIndex = if (songOpen) 1 else 0,
        modifier = Modifier.navigationBarsPadding(),
    ) {
        Tab(selected = !songOpen, onClick = { onChange(false) }, text = { Text("Pemindai") })
        Tab(selected = songOpen, onClick = { onChange(true) }, text = { Text("Song") })
    }
}