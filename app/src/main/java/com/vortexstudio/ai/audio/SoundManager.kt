package com.vortexstudio.ai.audio

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class SoundManager(context: Context) {

    private val audioManager: AudioManager? =
        context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val executor: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "vortex-sound-fx").apply { isDaemon = true }
    }

    @Volatile
    private var toneGenerator: ToneGenerator? = null

    @Volatile
    private var released: Boolean = false

    fun playTap() {
        playTone(ToneGenerator.TONE_PROP_BEEP, durationMs = 28)
    }

    fun playTabSwitch() {
        playTone(ToneGenerator.TONE_PROP_ACK, durationMs = 34)
    }

    fun playAppLaunch() {
        playTone(ToneGenerator.TONE_PROP_BEEP2, durationMs = 45)
    }

    fun playBuildStart() {
        if (!canPlayAudio()) return
        executor.execute {
            try {
                val gen = obtainGenerator() ?: return@execute
                gen.startTone(ToneGenerator.TONE_PROP_BEEP, 38)
                Thread.sleep(55)
                if (!released) {
                    gen.startTone(ToneGenerator.TONE_PROP_BEEP2, 58)
                }
            } catch (_: Throwable) {
            }
        }
    }

    fun playBuildSuccess() {
        if (!canPlayAudio()) return
        executor.execute {
            try {
                val gen = obtainGenerator() ?: return@execute
                gen.startTone(ToneGenerator.TONE_PROP_ACK, 48)
                Thread.sleep(68)
                if (!released) {
                    gen.startTone(ToneGenerator.TONE_SUP_CONFIRM, 95)
                }
            } catch (_: Throwable) {
            }
        }
    }

    fun playError() {
        playTone(ToneGenerator.TONE_PROP_NACK, durationMs = 95)
    }

    private fun playTone(toneType: Int, durationMs: Int) {
        if (!canPlayAudio()) return
        executor.execute {
            try {
                obtainGenerator()?.startTone(toneType, durationMs)
            } catch (_: Throwable) {
            }
        }
    }

    private fun canPlayAudio(): Boolean {
        if (released) return false
        return try {
            val mgr = audioManager ?: return false
            mgr.ringerMode == AudioManager.RINGER_MODE_NORMAL
        } catch (_: Throwable) {
            false
        }
    }

    @Synchronized
    private fun obtainGenerator(): ToneGenerator? {
        if (released) return null
        val existing = toneGenerator
        if (existing != null) return existing
        return try {
            ToneGenerator(AudioManager.STREAM_SYSTEM, TONE_VOLUME).also {
                toneGenerator = it
            }
        } catch (_: Throwable) {
            null
        }
    }

    fun release() {
        released = true
        try {
            executor.shutdownNow()
        } catch (_: Throwable) {
        }
        synchronized(this) {
            try {
                toneGenerator?.release()
            } catch (_: Throwable) {
            }
            toneGenerator = null
        }
    }

    companion object {
        private const val TONE_VOLUME = 32
    }
}
