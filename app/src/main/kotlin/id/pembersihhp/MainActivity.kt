package id.pembersihhp

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import id.pembersihhp.song.SongViewModel
import id.pembersihhp.ui.PembersihApp

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()
    private val song: SongViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dark = SystemBarStyle.dark(Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = dark, navigationBarStyle = dark)
        // Kedua ViewModel hidup bersama, jadi aman saling dihubungkan di sini.
        val scanner = viewModel
        song.flaggedApps = scanner::flaggedApps
        song.startScan = scanner::startScan
        song.findApps = scanner::findRemovable
        setContent { PembersihApp(scanner, song) }
    }

    override fun onResume() {
        super.onResume()
        viewModel.onResume()
        song.refresh()
    }

    override fun onStop() {
        super.onStop()
        // Jangan mendengar atau berbicara saat aplikasi tidak terlihat.
        song.halt()
    }
}