package com.scooterintercom.ui

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.os.Bundle
import android.os.IBinder
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.scooterintercom.domain.NoiseGate
import com.scooterintercom.music.MusicPlaylistManager
import com.scooterintercom.music.MusicService
import com.scooterintercom.ui.components.*
import com.scooterintercom.webrtc.WebRTCManager
import kotlinx.coroutines.launch
import java.io.File

// ⚠️ CAMBIA ESTA URL por tu servidor de señalización WebSocket
private const val SIGNALING_URL = "wss://scooter-intercom-server.onrender.com"
private const val ROOM_ID = "scooter-room-001"

class MainActivity : ComponentActivity() {
    private lateinit var webrtcManager: WebRTCManager
    private lateinit var noiseGate: NoiseGate
    private var musicService: MusicService? = null
    private var isMusicBound = false
    private lateinit var playlistManager: MusicPlaylistManager

    private var connectionState by mutableStateOf(WebRTCManager.ConnectionState.DISCONNECTED)
    private var noiseGateThreshold by mutableStateOf(-40.0)

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { perms -> if (perms.values.all { it }) setupApp() else finish() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        checkPermissions()
        playlistManager = MusicPlaylistManager(filesDir)

        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                primary = Color(0xFF00FF41),
                background = Color.Black,
                surface = Color(0xFF0A0A0A)
            )) {
                MainScreen(
                    connectionState = connectionState,
                    onConnect = { webrtcManager.connect(SIGNALING_URL, ROOM_ID) },
                    noiseGateThreshold = noiseGateThreshold,
                    onThresholdChange = { noiseGateThreshold = it; noiseGate.setThreshold(it) },
                    playlistManager = playlistManager,
                    musicService = musicService,
                    onUploadMp3 = { copyMp3ToLocal(it) }
                )
            }
        }
    }

    private fun checkPermissions() {
        val needed = arrayOf(
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.MODIFY_AUDIO_SETTINGS,
            Manifest.permission.BLUETOOTH_CONNECT
        ).filter { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }
        if (needed.isEmpty()) setupApp() else permissionLauncher.launch(needed.toTypedArray())
    }

    private fun setupApp() {
        webrtcManager = WebRTCManager(
            context = this,
            onConnectionState = { state -> connectionState = state },
            onRemoteAudioActive = { active ->
                if (active) musicService?.startDucking() else musicService?.stopDucking()
            }
        )
        noiseGate = NoiseGate { isOpen ->
            webrtcManager.setNoiseGateOpen(isOpen)
            if (isOpen) musicService?.startDucking() else musicService?.stopDucking()
        }
        noiseGate.setThreshold(noiseGateThreshold)
        noiseGate.start()

        val intent = Intent(this, MusicService::class.java)
        startService(intent)
        bindService(intent, musicConnection, Context.BIND_AUTO_CREATE)

        (getSystemService(AUDIO_SERVICE) as AudioManager).apply {
            mode = AudioManager.MODE_IN_COMMUNICATION
            isSpeakerphoneOn = false
        }

        webrtcManager.connect(SIGNALING_URL, ROOM_ID)
    }

    private val musicConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            musicService = (service as MusicService.MusicBinder).getService()
            isMusicBound = true
            if (playlistManager.files.isNotEmpty()) musicService?.loadPlaylist(playlistManager.files)
        }
        override fun onServiceDisconnected(name: ComponentName?) { isMusicBound = false }
    }

    private fun copyMp3ToLocal(uri: Uri) {
        contentResolver.openInputStream(uri)?.use { input ->
            val fileName = "track_${System.currentTimeMillis()}.mp3"
            val destFile = File(filesDir, fileName)
            destFile.outputStream().use { input.copyTo(it) }
            playlistManager.refreshPlaylist()
            lifecycleScope.launch {
                musicService?.loadPlaylist(playlistManager.files, playlistManager.files.size - 1)
            }
        }
    }

    override fun onDestroy() {
        webrtcManager.release()
        noiseGate.stop()
        if (isMusicBound) unbindService(musicConnection)
        super.onDestroy()
    }
}

@Composable
fun MainScreen(
    connectionState: WebRTCManager.ConnectionState,
    onConnect: () -> Unit,
    noiseGateThreshold: Double,
    onThresholdChange: (Double) -> Unit,
    playlistManager: MusicPlaylistManager,
    musicService: MusicService?,
    onUploadMp3: (Uri) -> Unit
) {
    val context = LocalContext.current
    val files by playlistManager.filesState

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { onUploadMp3(it) }
    }

    var scoEnabled by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Header
        Text(
            "◈ SCOOTER INTERCOM",
            color = Color(0xFF00FF41),
            fontSize = 18.sp,
            fontWeight = FontWeight.Black,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 3.sp,
            modifier = Modifier.padding(vertical = 8.dp)
        )

        Divider(color = Color(0xFF00FF41).copy(alpha = 0.3f))
        Spacer(Modifier.height(8.dp))

        // Status button
        StatusButton(state = connectionState, onClick = onConnect)
        Spacer(Modifier.height(8.dp))

        // Bluetooth SCO toggle
        Surface(
            color = Color(0xFF0A0A0A),
            shape = RoundedCornerShape(4.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("BLUETOOTH SCO", color = Color(0xFF00FF41), fontFamily = FontFamily.Monospace, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text("Mic externo (earbuds)", color = Color.Gray, fontSize = 12.sp)
                }
                Switch(
                    checked = scoEnabled,
                    onCheckedChange = { enabled ->
                        scoEnabled = enabled
                        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                        if (enabled) {
                            am.startBluetoothSco()
                            am.isBluetoothScoOn = true
                        } else {
                            am.stopBluetoothSco()
                            am.isBluetoothScoOn = false
                        }
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.Black,
                        checkedTrackColor = Color(0xFF00FF41)
                    )
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        Divider(color = Color(0xFF00FF41).copy(alpha = 0.2f))
        Spacer(Modifier.height(8.dp))

        // Noise Gate slider
        NoiseGateSlider(threshold = noiseGateThreshold, onThresholdChange = onThresholdChange)

        Spacer(Modifier.height(8.dp))
        Divider(color = Color(0xFF00FF41).copy(alpha = 0.2f))
        Spacer(Modifier.height(8.dp))

        // Upload MP3
        CyberButton(
            text = "▲  SUBIR MP3",
            onClick = { filePicker.launch("audio/*") },
            color = Color(0xFFFF00AA)
        )

        Spacer(Modifier.height(8.dp))

        // Music controls
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            IconButton(onClick = { musicService?.previousTrack() }) {
                Icon(Icons.Default.PlayArrow, contentDescription = "Prev", tint = Color(0xFF00FFFF), modifier = Modifier.size(36.dp))
            }
            IconButton(onClick = { musicService?.playPause() }) {
                Icon(Icons.Default.PlayArrow, contentDescription = "Play/Pause", tint = Color(0xFF00FF41), modifier = Modifier.size(48.dp))
            }
            IconButton(onClick = { musicService?.nextTrack() }) {
                Icon(Icons.Default.PlayArrow, contentDescription = "Next", tint = Color(0xFF00FFFF), modifier = Modifier.size(36.dp))
            }
        }

        Spacer(Modifier.height(4.dp))

        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.MusicNote, contentDescription = null, tint = Color(0xFF00FF41), modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("PLAYLIST (${files.size})", color = Color(0xFF00FF41), fontSize = 14.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
        }

        // Playlist
        LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f)) {
            items(files) { file ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        file.nameWithoutExtension,
                        color = Color.White,
                        fontSize = 13.sp,
                        modifier = Modifier.weight(1f),
                        maxLines = 1
                    )
                    IconButton(onClick = { musicService?.loadPlaylist(files, files.indexOf(file)) }) {
                        Icon(Icons.Default.PlayArrow, contentDescription = "Play", tint = Color(0xFF00FF41), modifier = Modifier.size(24.dp))
                    }
                    IconButton(onClick = { playlistManager.deleteTrack(file) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFFF0033), modifier = Modifier.size(24.dp))
                    }
                }
                Divider(color = Color(0xFF111111))
            }
        }
    }
}
