package com.scooterintercom.domain

import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.*
import kotlin.math.log10
import kotlin.math.sqrt

class NoiseGate(private val onGateStateChanged: (isOpen: Boolean) -> Unit) {
    private var audioRecord: AudioRecord? = null
    private var isRecording = false
    private var thresholdDB = -40.0
    private var currentState = false
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    fun setThreshold(decibels: Double) {
        thresholdDB = decibels
    }

    fun start() {
        stop()
        val bufferSize = AudioRecord.getMinBufferSize(16000, AudioRecord.CHANNEL_IN_MONO, AudioRecord.ENCODING_PCM_16BIT)
        audioRecord = AudioRecord(
            MediaRecorder.AudioSource.VOICE_COMMUNICATION,
            16000, AudioRecord.CHANNEL_IN_MONO, AudioRecord.ENCODING_PCM_16BIT, bufferSize
        ).apply { startRecording() }
        isRecording = true
        val newScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        newScope.launch {
            val buffer = ShortArray(bufferSize)
            while (isRecording) {
                val read = audioRecord?.read(buffer, 0, buffer.size) ?: 0
                if (read > 0) {
                    val rms = sqrt(buffer.take(read).map { it.toDouble() * it.toDouble() }.average())
                    val db = 20 * log10((rms / 32768.0).coerceAtLeast(1e-6))
                    val isOpen = db > thresholdDB
                    if (isOpen != currentState) {
                        currentState = isOpen
                        withContext(Dispatchers.Main) { onGateStateChanged(isOpen) }
                    }
                }
                delay(50)
            }
        }
    }

    fun stop() {
        isRecording = false
        audioRecord?.stop()
        audioRecord?.release()
        audioRecord = null
    }
}
