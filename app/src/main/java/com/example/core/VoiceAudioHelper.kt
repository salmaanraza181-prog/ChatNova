package com.example.core

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.media.PlaybackParams
import android.os.Build
import android.util.Base64
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs

class VoiceAudioHelper(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var player: MediaPlayer? = null
    private var progressJob: Job? = null

    fun startRecording(): Boolean {
        return try {
            stopRecording()
            val file = File(context.cacheDir, "voice_${System.currentTimeMillis()}.m4a")
            outputFile = file
            val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            rec.setAudioSource(MediaRecorder.AudioSource.MIC)
            rec.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            rec.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            rec.setAudioEncodingBitRate(32000)
            rec.setAudioSamplingRate(16000)
            rec.setOutputFile(file.absolutePath)
            rec.prepare()
            rec.start()
            recorder = rec
            true
        } catch (e: Exception) {
            Log.e("VoiceAudio", "Failed to start recording", e)
            recorder = null
            false
        }
    }

    fun stopAndEncodeBase64(): Pair<String, Int>? {
        return try {
            recorder?.apply {
                stop()
                release()
            }
            recorder = null
            val file = outputFile ?: return null
            if (!file.exists() || file.length() == 0L) return null
            val bytes = file.readBytes()
            file.delete()
            if (bytes.size > 240_000) return null
            val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            val approxSecs = (bytes.size / 4000).coerceAtLeast(1)
            b64 to approxSecs
        } catch (e: Exception) {
            Log.e("VoiceAudio", "Failed to stop recording", e)
            recorder = null
            null
        }
    }

    fun currentAmplitude(): Float {
        return try {
            val raw = recorder?.maxAmplitude ?: 0
            (raw.toFloat() / 22000f).coerceIn(0.08f, 1.0f)
        } catch (_: Exception) {
            0.12f
        }
    }

    fun stopRecording() {
        try {
            recorder?.release()
        } catch (_: Exception) {
        }
        recorder = null
    }

    fun playBase64Audio(
        base64: String,
        speed: Float = 1.0f,
        scope: CoroutineScope? = null,
        onProgress: (Float) -> Unit = {},
        onCompletion: () -> Unit
    ) {
        stopPlayback()
        try {
            val bytes = Base64.decode(base64, Base64.NO_WRAP)
            val temp = File(context.cacheDir, "play_${System.currentTimeMillis()}.m4a")
            FileOutputStream(temp).use { it.write(bytes) }
            val mp = MediaPlayer().apply {
                setDataSource(temp.absolutePath)
                setOnCompletionListener {
                    progressJob?.cancel()
                    onProgress(0f)
                    temp.delete()
                    onCompletion()
                }
                prepare()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && speed != 1.0f) {
                    runCatching { playbackParams = PlaybackParams().setSpeed(speed) }
                }
                start()
            }
            player = mp
            if (scope != null) {
                progressJob = scope.launch(Dispatchers.Main) {
                    while (player === mp && mp.isPlaying) {
                        val dur = mp.duration.coerceAtLeast(1)
                        onProgress((mp.currentPosition.toFloat() / dur.toFloat()).coerceIn(0f, 1f))
                        delay(80L)
                    }
                }
            }
        } catch (e: Exception) {
            Log.e("VoiceAudio", "Audio playback failed", e)
            onProgress(0f)
            onCompletion()
        }
    }

    fun updatePlaybackSpeed(speed: Float) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching {
                player?.let { mp ->
                    if (mp.isPlaying) {
                        mp.playbackParams = PlaybackParams().setSpeed(speed)
                    }
                }
            }
        }
    }

    fun stopPlayback() {
        progressJob?.cancel()
        progressJob = null
        try {
            player?.stop()
            player?.release()
        } catch (_: Exception) {
        }
        player = null
    }

    companion object {
        const val MAX_RECORDING_SECONDS = 58

        fun sampleWaveform(base64: String?, barCount: Int = 28): List<Float> {
            if (base64.isNullOrBlank()) {
                return List(barCount) { idx ->
                    0.25f + 0.65f * abs(kotlin.math.sin((idx + 1) * 0.65)).toFloat()
                }
            }
            val bytes = runCatching { Base64.decode(base64, Base64.NO_WRAP) }.getOrNull()
            if (bytes == null || bytes.size < barCount) {
                return List(barCount) { idx ->
                    0.28f + 0.62f * abs(kotlin.math.sin((idx + 2) * 0.72)).toFloat()
                }
            }
            val step = (bytes.size / barCount).coerceAtLeast(1)
            return List(barCount) { barIdx ->
                val start = (barIdx * step).coerceAtMost(bytes.lastIndex)
                val end = ((barIdx + 1) * step).coerceAtMost(bytes.size)
                var sum = 0
                for (i in start until end) {
                    sum += abs(bytes[i].toInt())
                }
                val avg = sum.toFloat() / (end - start).coerceAtLeast(1)
                ((avg / 128f) * 0.85f + 0.18f).coerceIn(0.18f, 1.0f)
            }
        }
    }
}
