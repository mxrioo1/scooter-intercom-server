package com.scooterintercom.music

import android.app.*
import android.content.Intent
import android.os.Binder
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.google.android.exoplayer2.ExoPlayer
import com.google.android.exoplayer2.MediaItem
import com.google.android.exoplayer2.Player
import kotlinx.coroutines.*
import java.io.File

class MusicService : Service() {
    private lateinit var player: ExoPlayer
    private val binder = MusicBinder()
    private var duckingActive = false
    private var normalVolume = 1.0f
    private val duckVolume = 0.15f
    private var silenceJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    inner class MusicBinder : Binder() {
        fun getService(): MusicService = this@MusicService
    }

    override fun onCreate() {
        super.onCreate()
        player = ExoPlayer.Builder(this).build().apply {
            repeatMode = Player.REPEAT_MODE_ALL
            volume = normalVolume
        }
        createNotificationChannel()
        startForeground(1, createNotification())
    }

    override fun onBind(intent: Intent?): IBinder = binder

    fun loadPlaylist(files: List<File>, startIndex: Int = 0) {
        val mediaItems = files.map { MediaItem.fromUri(it.absolutePath) }
        player.setMediaItems(mediaItems, startIndex, 0)
        player.prepare()
        player.play()
    }

    fun playPause() = if (player.isPlaying) player.pause() else player.play()
    fun nextTrack() = player.seekToNextMediaItem()
    fun previousTrack() = player.seekToPreviousMediaItem()

    fun setVolume(vol: Float) {
        normalVolume = vol.coerceIn(0f, 1f)
        if (!duckingActive) player.volume = normalVolume
    }

    fun startDucking() {
        duckingActive = true
        player.volume = duckVolume
        silenceJob?.cancel()
    }

    fun stopDucking() {
        silenceJob?.cancel()
        silenceJob = scope.launch {
            delay(2000)
            duckingActive = false
            player.volume = normalVolume
        }
    }

    override fun onDestroy() {
        scope.cancel()
        player.release()
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            val channel = NotificationChannel("MUSIC_CHANNEL", "Music Player", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun createNotification(): Notification = NotificationCompat.Builder(this, "MUSIC_CHANNEL")
        .setContentTitle("Scooter Intercom")
        .setContentText("Música de fondo activa")
        .setSmallIcon(android.R.drawable.ic_media_play)
        .build()
}
