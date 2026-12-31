package id.pembersihhp.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import id.pembersihhp.remove.RemovalHelper
import id.pembersihhp.song.MouthShape
import id.pembersihhp.song.SongLanguage
import id.pembersihhp.song.SongPhase
import id.pembersihhp.song.SongState
import id.pembersihhp.song.WhatsAppInbox

@Composable
fun SongScreen(
    state: SongState,
    mouth: () -> MouthShape,
    onMic: () -> Unit,
    onMicDenied: () -> Unit,
    onSubmit: (String) -> Unit,
    onLanguage: (SongLanguage) -> Unit,
    onSaveKey: (String) -> Unit,
    onRemoveKey: () -> Unit,
) {
    val context = LocalContext.current
    var typed by rememberSaveable { mutableStateOf("") }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    val askMicrophone = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted -> if (granted) onMic() else onMicDenied() }
    val pick = state.language::pick

    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            "SONG",
            color = Neon,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleLarge,
        )
        SongFace(
            mouth = mouth,
            active = state.phase != SongPhase.IDLE,
            modifier = Modifier.widthIn(max = 300.dp).fillMaxWidth().aspectRatio(1f),
        )
        Text(
            when (state.phase) {
                SongPhase.IDLE -> pick("Siap membantu", "Ready to help")
                SongPhase.LISTENING -> pick("Mendengarkan...", "Listening...")
                SongPhase.THINKING -> pick("Berpikir...", "Thinking...")
                SongPhase.SPEAKING -> pick("Berbicara...", "Speaking...")
            },
            color = Neon,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SongLanguage.entries.forEach { language ->
                FilterChip(
                    selected = state.language == language,
                    onClick = { onLanguage(language) },
                    label = { Text(language.label) },
                )
            }
        }
        Button(
            onClick = {
                val allowed = context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) ==
                    PackageManager.PERMISSION_GRANTED
                if (allowed || state.phase != SongPhase.IDLE) onMic()
                else askMicrophone.launch(Manifest.permission.RECORD_AUDIO)
            },
            shape = HudShape,
            colors = if (state.phase == SongPhase.IDLE) ButtonDefaults.buttonColors()
            else ButtonDefaults.buttonColors(containerColor = Danger),
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) {
            Text(
                if (state.phase == SongPhase.IDLE) pick("Bicara dengan Song", "Talk to Song")
                else pick("Berhenti", "Stop"),
                fontWeight = FontWeight.Bold,
            )
        }
        state.notice?.let { Text(it, color = Caution) }

        if (state.lines.isNotEmpty()) {
            Column(
                Modifier.fillMaxWidth().hudPanel().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                state.lines.takeLast(6).forEach { line ->
                    Column {
                        Text(
                            if (line.fromUser) pick("Anda", "You") else "Song",
                            color = if (line.fromUser) MaterialTheme.colorScheme.onSurfaceVariant else Neon,
                            style = MaterialTheme.typography.labelMedium,
                        )
                        Text(line.text)
                    }
                }
            }
        }
        val send = {
            onSubmit(typed)
            typed = ""
        }
        OutlinedTextField(
            value = typed,
            onValueChange = { typed = it },
            label = { Text(pick("Atau ketik di sini", "Or type here")) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { send() }),
            trailingIcon = {
                TextButton(onClick = send, enabled = typed.isNotBlank()) { Text(pick("Kirim", "Send")) }
            },
            modifier = Modifier.fillMaxWidth(),
        )
        TextButton(onClick = { showSettings = !showSettings }) {
            Text(
                if (showSettings) pick("Tutup setelan Song", "Close Song settings")
                else pick("Setelan Song", "Song settings"),
            )
        }
        if (showSettings) SongSettings(state, context, onSaveKey, onRemoveKey)
    }
}

@Composable
private fun SongSettings(
    state: SongState,
    context: Context,
    onSaveKey: (String) -> Unit,
    onRemoveKey: () -> Unit,
) {
    // Tidak memakai rememberSaveable agar kunci tidak ikut tersimpan di status layar.
    var key by remember { mutableStateOf("") }
    val pick = state.language::pick

    Column(
        Modifier.fillMaxWidth().hudPanel().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(pick("Obrolan AI", "AI chat"), style = MaterialTheme.typography.titleMedium)
        Text(
            pick(
                "Obrolan bebas dikirim ke Claude dan biayanya masuk ke akun API Anda. Hasil pindai dan pesan WhatsApp tidak dikirim.",
                "Free conversation is sent to Claude and billed to your API account. Scan results and WhatsApp messages are not sent.",
            ),
        )
        if (state.hasApiKey) {
            OutlinedButton(onClick = onRemoveKey, shape = HudShape) {
                Text(pick("Hapus kunci API", "Remove API key"))
            }
        } else {
            OutlinedTextField(
                value = key,
                onValueChange = { key = it },
                label = { Text(pick("Kunci API Claude", "Claude API key")) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedButton(
                onClick = {
                    onSaveKey(key)
                    key = ""
                },
                enabled = key.isNotBlank(),
                shape = HudShape,
            ) { Text(pick("Simpan kunci", "Save key")) }
        }
    }
    Column(
        Modifier.fillMaxWidth().hudPanel().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            if (state.whatsAppAllowed) pick("Pesan WhatsApp: aktif", "WhatsApp messages: on")
            else pick("Pesan WhatsApp: tidak aktif", "WhatsApp messages: off"),
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            pick(
                "Song membaca notifikasi WhatsApp yang masuk, hanya saat Anda memintanya dibacakan. Pesan tidak disimpan ke berkas. Android akan memberi akses ke semua notifikasi, tetapi Song mengabaikan yang bukan dari WhatsApp.",
                "Song reads incoming WhatsApp notifications aloud only when you ask. Messages are not saved to a file. Android grants access to all notifications, but Song ignores those from other apps.",
            ),
        )
        OutlinedButton(onClick = { openNotificationAccess(context) }, shape = HudShape) {
            Text(pick("Atur izin notifikasi", "Manage notification access"))
        }
        if (!state.whatsAppAllowed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Text(
                pick(
                    "Jika pilihannya terkunci, buka info aplikasi, ketuk menu tiga titik, lalu Izinkan setelan terbatas.",
                    "If the option is locked, open app info, tap the three-dot menu, then Allow restricted settings.",
                ),
                style = MaterialTheme.typography.bodySmall,
            )
            TextButton(onClick = { RemovalHelper.openAppInfo(context, context.packageName) }) {
                Text(pick("Buka info aplikasi", "Open app info"))
            }
        }
    }
}

private fun openNotificationAccess(context: Context) {
    val list = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
    try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            context.startActivity(
                Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(
                    Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                    WhatsAppInbox.listenerComponent(context).flattenToString(),
                ),
            )
        } else {
            context.startActivity(list)
        }
    } catch (_: ActivityNotFoundException) {
        try {
            context.startActivity(list)
        } catch (_: ActivityNotFoundException) {
            context.startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }
}