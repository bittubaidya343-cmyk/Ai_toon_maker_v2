package com.example.audio

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.speech.tts.TextToSpeech
import android.util.Log
import java.io.File
import java.util.Locale

private const val TAG = "StudioAudioManager"

class StudioAudioManager(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var player: MediaPlayer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var currentRecordingFile: File? = null

    fun initTts(onReady: (Boolean) -> Unit = {}) {
        if (tts != null) {
            onReady(ttsReady)
            return
        }
        tts = TextToSpeech(context.applicationContext) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
            onReady(ttsReady)
        }
    }

    fun speak(text: String, language: String): Result<String> {
        if (text.isBlank()) return Result.failure(IllegalArgumentException("Enter dialogue text first."))
        val engine = tts ?: return Result.failure(IllegalStateException("TTS engine is still initializing."))
        if (!ttsReady) return Result.failure(IllegalStateException("Device TTS is not ready."))

        val locale = when (language) {
            "Bengali" -> Locale.Builder().setLanguage("bn").setRegion("BD").build()
            "Hindi" -> Locale.Builder().setLanguage("hi").setRegion("IN").build()
            else -> Locale.US
        }
        val langResult = engine.setLanguage(locale)
        val note = if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
            engine.setLanguage(Locale.US)
            "Device lacks $language voice pack; playing with fallback English voice."
        } else {
            "Playing $language TTS voice preview."
        }
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "toonmaker_tts_${System.currentTimeMillis()}")
        return Result.success(note)
    }

    fun stopSpeaking() {
        tts?.stop()
    }

    fun startRecording(): Result<File> = try {
        stopRecording()
        val dir = File(context.filesDir, "studio").apply { mkdirs() }
        val file = File(dir, "voice_${System.currentTimeMillis()}.m4a")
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
        mr.setOutputFile(file.absolutePath)
        mr.prepare()
        mr.start()
        recorder = mr
        currentRecordingFile = file
        Result.success(file)
    } catch (e: Exception) {
        Log.e(TAG, "Failed to start recording", e)
        recorder?.release()
        recorder = null
        Result.failure(e)
    }

    fun getMaxAmplitudeNormalized(): Float {
        return try {
            val raw = recorder?.maxAmplitude ?: 0
            (raw / 32767f).coerceIn(0f, 1f)
        } catch (_: Exception) {
            0f
        }
    }

    fun stopRecording(): File? {
        val file = currentRecordingFile
        try {
            recorder?.stop()
        } catch (e: Exception) {
            Log.w(TAG, "Recorder stop error (recording may have been too short)", e)
        } finally {
            recorder?.release()
            recorder = null
            currentRecordingFile = null
        }
        return file?.takeIf { it.exists() && it.length() > 0L }
    }

    fun playAudio(path: String, volume: Float = 1f, onDone: () -> Unit = {}): Result<Unit> = try {
        stopPlayback()
        val f = File(path)
        if (!f.exists()) return Result.failure(IllegalStateException("Audio file not found on device."))
        val mp = MediaPlayer().apply {
            setDataSource(path)
            setVolume(volume.coerceIn(0f, 1f), volume.coerceIn(0f, 1f))
            setOnCompletionListener {
                stopPlayback()
                onDone()
            }
            prepare()
            start()
        }
        player = mp
        Result.success(Unit)
    } catch (e: Exception) {
        Log.e(TAG, "Audio playback failed", e)
        Result.failure(e)
    }

    fun stopPlayback() {
        try {
            player?.stop()
        } catch (_: Exception) {
        }
        player?.release()
        player = null
    }

    fun release() {
        stopRecording()
        stopPlayback()
        tts?.shutdown()
        tts = null
        ttsReady = false
    }
}
