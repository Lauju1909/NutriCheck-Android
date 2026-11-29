package com.nutricheck.app.util

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import java.io.File

/**
 * Einfacher, absturzsicherer Sprachrekorder (M4A / AAC, 16 kHz Mono).
 * Nimmt lokal im App-Cache auf, damit der Nutzer frei ohne Zeitlimit sprechen
 * und erst per "Stoppen & senden" die Aufnahme an die Gemini-KI übergeben kann.
 */
class VoiceAudioRecorder(private val context: Context) {

    private var recorder: MediaRecorder? = null
    private var currentFile: File? = null

    fun start(): Result<File> = runCatching {
        cancel()
        val file = File(context.cacheDir, "voice_meal_${System.currentTimeMillis()}.m4a")
        val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        mr.apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setAudioChannels(1)
            setAudioSamplingRate(16000)
            setAudioEncodingBitRate(32000)
            setOutputFile(file.absolutePath)
            prepare()
            start()
        }
        recorder = mr
        currentFile = file
        file
    }.onFailure {
        cancel()
    }

    fun stopAndGetFile(): File? {
        val mr = recorder ?: return null
        val file = currentFile
        recorder = null
        currentFile = null
        return try {
            mr.stop()
            mr.release()
            if (file != null && file.exists() && file.length() > 512) {
                file
            } else {
                file?.delete()
                null
            }
        } catch (_: Exception) {
            runCatching { mr.release() }
            file?.delete()
            null
        }
    }

    fun cancel() {
        val mr = recorder
        val file = currentFile
        recorder = null
        currentFile = null
        if (mr != null) {
            runCatching { mr.stop() }
            runCatching { mr.release() }
        }
        file?.delete()
    }
}
