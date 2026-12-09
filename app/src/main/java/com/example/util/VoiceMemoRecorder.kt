package com.example.util

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.util.Log
import java.io.File

private const val AUDIO_TAG = "VoiceMemoRecorder"

class VoiceMemoRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var player: MediaPlayer? = null
    private var activeOutputFile: File? = null
    private var recordStartMs: Long = 0L

    fun startRecording(): Result<File> {
        return try {
            stopPlayback()
            stopRecordingInternal()
            val dir = File(context.filesDir, "expedition_media").apply { mkdirs() }
            val outFile = File(dir, "memo_${System.currentTimeMillis()}.m4a")
            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mr.setAudioSource(MediaRecorder.AudioSource.MIC)
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mr.setAudioEncodingBitRate(96_000)
            mr.setAudioSamplingRate(44_100)
            mr.setOutputFile(outFile.absolutePath)
            mr.prepare()
            mr.start()
            recorder = mr
            activeOutputFile = outFile
            recordStartMs = System.currentTimeMillis()
            Result.success(outFile)
        } catch (e: Exception) {
            Log.e(AUDIO_TAG, "Failed to start voice recording", e)
            stopRecordingInternal()
            Result.failure(e)
        }
    }

    fun getMaxAmplitudeNormalized(): Float {
        return try {
            val amp = recorder?.maxAmplitude ?: 0
            (amp / 22000f).coerceIn(0.05f, 1f)
        } catch (_: Exception) {
            0.05f
        }
    }

    fun stopRecording(): Pair<File?, Long> {
        val file = activeOutputFile
        val elapsedSec = ((System.currentTimeMillis() - recordStartMs) / 1000L).coerceAtLeast(1L)
        stopRecordingInternal()
        return if (file != null && file.exists() && file.length() > 0L) {
            file to elapsedSec
        } else {
            null to 0L
        }
    }

    private fun stopRecordingInternal() {
        try {
            recorder?.stop()
        } catch (_: Exception) {
        }
        try {
            recorder?.release()
        } catch (_: Exception) {
        }
        recorder = null
        activeOutputFile = null
    }

    fun playFile(path: String, onCompletion: () -> Unit): Result<Unit> {
        return try {
            stopPlayback()
            val file = File(path)
            if (!file.exists()) {
                return Result.failure(IllegalStateException("Voice memo file not found on this device."))
            }
            val mp = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                setOnCompletionListener {
                    stopPlayback()
                    onCompletion()
                }
                prepare()
                start()
            }
            player = mp
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(AUDIO_TAG, "Failed to play voice memo", e)
            stopPlayback()
            Result.failure(e)
        }
    }

    fun stopPlayback() {
        try {
            player?.stop()
        } catch (_: Exception) {
        }
        try {
            player?.release()
        } catch (_: Exception) {
        }
        player = null
    }

    fun release() {
        stopRecordingInternal()
        stopPlayback()
    }
}
