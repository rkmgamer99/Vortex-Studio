package com.vortexstudio.ai.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import android.media.ToneGenerator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.sin

enum class SfxType {
    APP_LAUNCH,
    BUTTON_TAP,
    TAB_SWITCH,
    BUILD_START,
    WARNING_ERROR,
    BUILD_SUCCESS
}

class SoundEffectsManager(
    private val context: Context,
    private val isEnabledProvider: () -> Boolean
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val soundIds = ConcurrentHashMap<SfxType, Int>()
    private val loadedIds = ConcurrentHashMap.newKeySet<Int>()

    private var soundPool: SoundPool? = null
    private var toneGenerator: ToneGenerator? = null

    init {
        initAudioEngine()
    }

    private fun initAudioEngine() {
        try {
            val attributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()

            val pool = SoundPool.Builder()
                .setMaxStreams(4)
                .setAudioAttributes(attributes)
                .build()

            pool.setOnLoadCompleteListener { _, sampleId, status ->
                if (status == 0) {
                    loadedIds.add(sampleId)
                }
            }
            soundPool = pool
        } catch (_: Throwable) {
            soundPool = null
        }

        try {
            toneGenerator = ToneGenerator(AudioManager.STREAM_MUSIC, 65)
        } catch (_: Throwable) {
            toneGenerator = null
        }

        scope.launch {
            generateAndLoadAllSounds()
        }
    }

    private fun generateAndLoadAllSounds() {
        val dir = File(context.cacheDir, "vortex_sfx").apply { mkdirs() }
        val definitions = mapOf(
            SfxType.APP_LAUNCH to listOf(
                ToneNote(523.25, 0.08, 0.24),
                ToneNote(659.25, 0.08, 0.26),
                ToneNote(783.99, 0.10, 0.28),
                ToneNote(1046.50, 0.18, 0.30)
            ),
            SfxType.BUTTON_TAP to listOf(
                ToneNote(980.0, 0.022, 0.20, 620.0)
            ),
            SfxType.TAB_SWITCH to listOf(
                ToneNote(540.0, 0.045, 0.16, 780.0)
            ),
            SfxType.BUILD_START to listOf(
                ToneNote(440.0, 0.06, 0.25),
                ToneNote(659.25, 0.06, 0.28),
                ToneNote(880.0, 0.12, 0.30)
            ),
            SfxType.WARNING_ERROR to listOf(
                ToneNote(330.0, 0.09, 0.30, 290.0),
                ToneNote(0.0, 0.03, 0.0),
                ToneNote(240.0, 0.14, 0.32, 195.0)
            ),
            SfxType.BUILD_SUCCESS to listOf(
                ToneNote(523.25, 0.075, 0.28),
                ToneNote(659.25, 0.075, 0.30),
                ToneNote(783.99, 0.085, 0.32),
                ToneNote(1046.50, 0.22, 0.34)
            )
        )

        val pool = soundPool ?: return
        definitions.forEach { (type, notes) ->
            try {
                val file = File(dir, "${type.name.lowercase()}.wav")
                if (!file.exists() || file.length() == 0L) {
                    val wavBytes = synthesizeWav(notes, sampleRate = 22050)
                    FileOutputStream(file).use { it.write(wavBytes) }
                }
                val id = pool.load(file.absolutePath, 1)
                if (id > 0) {
                    soundIds[type] = id
                }
            } catch (_: Throwable) {
                // ToneGenerator fallback remains available
            }
        }
    }

    fun play(type: SfxType, force: Boolean = false) {
        if (!force && !isEnabledProvider()) return

        val pool = soundPool
        val sampleId = soundIds[type]
        if (pool != null && sampleId != null && loadedIds.contains(sampleId)) {
            try {
                val stream = pool.play(sampleId, 0.9f, 0.9f, 1, 0, 1f)
                if (stream != 0) return
            } catch (_: Throwable) {
                // Fall back to ToneGenerator below
            }
        }

        playFallbackTone(type)
    }

    fun playTestSound() {
        scope.launch {
            play(SfxType.BUILD_SUCCESS, force = true)
            delay(280L)
            play(SfxType.BUTTON_TAP, force = true)
        }
    }

    private fun playFallbackTone(type: SfxType) {
        val tg = toneGenerator ?: return
        try {
            when (type) {
                SfxType.APP_LAUNCH -> tg.startTone(ToneGenerator.TONE_PROP_BEEP2, 160)
                SfxType.BUTTON_TAP -> tg.startTone(ToneGenerator.TONE_PROP_BEEP, 35)
                SfxType.TAB_SWITCH -> tg.startTone(ToneGenerator.TONE_SUP_PIP, 45)
                SfxType.BUILD_START -> tg.startTone(ToneGenerator.TONE_PROP_ACK, 130)
                SfxType.WARNING_ERROR -> tg.startTone(ToneGenerator.TONE_PROP_NACK, 200)
                SfxType.BUILD_SUCCESS -> tg.startTone(ToneGenerator.TONE_PROP_BEEP2, 220)
            }
        } catch (_: Throwable) {
            // Ignore audio hardware failures cleanly
        }
    }

    fun release() {
        scope.cancel()
        try {
            soundPool?.release()
        } catch (_: Throwable) {
        }
        try {
            toneGenerator?.release()
        } catch (_: Throwable) {
        }
        soundPool = null
        toneGenerator = null
    }

    private data class ToneNote(
        val startFreqHz: Double,
        val durationSec: Double,
        val volume: Double,
        val endFreqHz: Double = startFreqHz
    )

    private fun synthesizeWav(notes: List<ToneNote>, sampleRate: Int): ByteArray {
        val pcm = ByteArrayOutputStream()
        var phase = 0.0

        notes.forEach { note ->
            val totalSamples = (note.durationSec * sampleRate).toInt().coerceAtLeast(1)
            val attackSamples = (totalSamples * 0.08).toInt().coerceAtLeast(1)
            val releaseSamples = (totalSamples * 0.30).toInt().coerceAtLeast(1)

            for (i in 0 until totalSamples) {
                val progress = i.toDouble() / totalSamples
                val freq = note.startFreqHz + (note.endFreqHz - note.startFreqHz) * progress
                val sample = if (freq <= 1.0 || note.volume <= 0.0) {
                    0.0
                } else {
                    val env = when {
                        i < attackSamples -> i.toDouble() / attackSamples
                        i > totalSamples - releaseSamples ->
                            ((totalSamples - i).toDouble() / releaseSamples).coerceAtLeast(0.0)
                        else -> 1.0
                    }
                    phase += (2.0 * PI * freq) / sampleRate
                    val fundamental = sin(phase)
                    val harmonic = sin(phase * 2.0) * 0.18
                    (fundamental + harmonic) * note.volume * env
                }

                val intSample = (sample.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt()
                pcm.write(intSample and 0xFF)
                pcm.write((intSample shr 8) and 0xFF)
            }
        }

        val pcmBytes = pcm.toByteArray()
        val totalDataLen = pcmBytes.size + 36
        val byteRate = sampleRate * 2
        val out = ByteArrayOutputStream(pcmBytes.size + 44)

        fun writeAscii(text: String) {
            out.write(text.toByteArray(Charsets.US_ASCII))
        }

        fun writeIntLE(v: Int) {
            out.write(v and 0xFF)
            out.write((v shr 8) and 0xFF)
            out.write((v shr 16) and 0xFF)
            out.write((v shr 24) and 0xFF)
        }

        fun writeShortLE(v: Int) {
            out.write(v and 0xFF)
            out.write((v shr 8) and 0xFF)
        }

        writeAscii("RIFF")
        writeIntLE(totalDataLen)
        writeAscii("WAVE")
        writeAscii("fmt ")
        writeIntLE(16)
        writeShortLE(1)
        writeShortLE(1)
        writeIntLE(sampleRate)
        writeIntLE(byteRate)
        writeShortLE(2)
        writeShortLE(16)
        writeAscii("data")
        writeIntLE(pcmBytes.size)
        out.write(pcmBytes)
        return out.toByteArray()
    }
}
