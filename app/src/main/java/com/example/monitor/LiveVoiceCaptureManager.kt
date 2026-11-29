package com.example.monitor

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.log10
import kotlin.math.sqrt

data class VoiceCaptureState(
    val isCapturing: Boolean = false,
    val decibels: Float = -60f,
    val normalizedLevel: Float = 0f,
    val waveformBars: List<Float> = List(24) { 0.08f },
    val errorMessage: String? = null
)

class LiveVoiceCaptureManager(private val context: Context) {

    private val appContext = context.applicationContext
    private val _state = MutableStateFlow(VoiceCaptureState())
    val state: StateFlow<VoiceCaptureState> = _state.asStateFlow()

    private var captureJob: Job? = null

    @SuppressLint("MissingPermission")
    fun start(scope: CoroutineScope): Boolean {
        if (ContextCompat.checkSelfPermission(appContext, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            _state.value = VoiceCaptureState(
                isCapturing = false,
                errorMessage = "Microphone permission is required to capture live voice."
            )
            return false
        }

        if (captureJob?.isActive == true) return true

        captureJob = scope.launch(Dispatchers.IO) {
            val sampleRates = listOf(44100, 16000, 8000)
            var audioRecord: AudioRecord? = null
            var chosenBufferSize = 0

            for (rate in sampleRates) {
                val minBuf = AudioRecord.getMinBufferSize(
                    rate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
                if (minBuf > 0) {
                    val bufSize = (minBuf * 2).coerceAtLeast(2048)
                    val candidate = runCatching {
                        AudioRecord(
                            MediaRecorder.AudioSource.MIC,
                            rate,
                            AudioFormat.CHANNEL_IN_MONO,
                            AudioFormat.ENCODING_PCM_16BIT,
                            bufSize
                        )
                    }.getOrNull()
                    if (candidate != null && candidate.state == AudioRecord.STATE_INITIALIZED) {
                        audioRecord = candidate
                        chosenBufferSize = bufSize
                        break
                    } else {
                        candidate?.release()
                    }
                }
            }

            if (audioRecord == null) {
                _state.value = VoiceCaptureState(
                    isCapturing = false,
                    errorMessage = "Unable to initialize microphone hardware on this device."
                )
                return@launch
            }

            val buffer = ShortArray((chosenBufferSize / 2).coerceAtLeast(512))
            val bars = ArrayDeque<Float>(24).apply {
                repeat(24) { addLast(0.08f) }
            }

            try {
                audioRecord.startRecording()
                _state.value = VoiceCaptureState(isCapturing = true)

                while (isActive && audioRecord.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    val read = audioRecord.read(buffer, 0, buffer.size)
                    if (read > 0) {
                        var sumSquares = 0.0
                        for (i in 0 until read) {
                            val s = buffer[i].toDouble()
                            sumSquares += s * s
                        }
                        val rms = sqrt(sumSquares / read).coerceAtLeast(1.0)
                        val db = (20.0 * log10(rms / 32767.0)).toFloat().coerceIn(-60f, 0f)
                        val norm = ((db + 55f) / 55f).coerceIn(0.05f, 1f)

                        if (bars.size >= 24) bars.removeFirst()
                        bars.addLast(norm)

                        _state.value = VoiceCaptureState(
                            isCapturing = true,
                            decibels = db,
                            normalizedLevel = norm,
                            waveformBars = bars.toList(),
                            errorMessage = null
                        )
                    }
                }
            } catch (e: SecurityException) {
                _state.value = VoiceCaptureState(
                    isCapturing = false,
                    errorMessage = "Microphone access denied by system policy."
                )
            } catch (e: Exception) {
                _state.value = VoiceCaptureState(
                    isCapturing = false,
                    errorMessage = e.localizedMessage ?: "Audio capture interrupted."
                )
            } finally {
                runCatching {
                    if (audioRecord.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                        audioRecord.stop()
                    }
                }
                runCatching { audioRecord.release() }
                _state.value = VoiceCaptureState(isCapturing = false)
            }
        }
        return true
    }

    fun stop() {
        captureJob?.cancel()
        captureJob = null
        _state.value = VoiceCaptureState(isCapturing = false)
    }
}
