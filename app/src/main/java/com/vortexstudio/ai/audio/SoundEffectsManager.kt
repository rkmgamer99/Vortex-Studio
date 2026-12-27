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
import kotlin.math.min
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
            }
        }

        playToneFallback(type)
    }

    private fun playToneFallback(type: SfxType) {
        scope.launch {
            val tg = toneGenerator ?: return@launch
            try {
                when (type) {
                    SfxType.APP_LAUNCH -> {
                        tg.startTone(ToneGenerator.TONE_PROP_BEEP, 70)
                        delay(90L)
                        tg.startTone(ToneGenerator.TONE_PROP_ACK, 120)
                    }
                    SfxType.BUTTON_TAP -> {
                        tg.startTone(ToneGenerator.TONE_PROP_BEEP, 28)
                    }
                    SfxType.TAB_SWITCH -> {
                        tg.startTone(ToneGenerator.TONE_PROP_BEEP2, 42)
                    }
                    SfxType.BUILD_START -> {
                        tg.startTone(ToneGenerator.TONE_PROP_ACK, 90)
                        delay(110L)
                        tg.startTone(ToneGenerator.TONE_PROP_BEEP2, 90)
                    }
                    SfxType.WARNING_ERROR -> {
                        tg.startTone(ToneGenerator.TONE_PROP_NACK, 170)
                    }
                    SfxType.BUILD_SUCCESS -> {
                        tg.startTone(ToneGenerator.TONE_PROP_BEEP, 70)
                        delay(85L)
                        tg.startTone(ToneGenerator.TONE_PROP_BEEP2, 75)
                        delay(90L)
                        tg.startTone(ToneGenerator.TONE_PROP_ACK, 150)
                    }
                }
            } catch (_: Throwable) {
            }
        }
    }

    fun release() {
        try {
            soundPool?.release()
        } catch (_: Throwable) {
        }
        soundPool = null
        try {
            toneGenerator?.release()
        } catch (_: Throwable) {
        }
        toneGenerator = null
        scope.cancel()
    }

    private data class ToneNote(
        val startFreqHz: Double,
        val durationSec: Double,
        val amplitude: Double,
        val endFreqHz: Double = startFreqHz
    )

    private fun synthesizeWav(notes: List<ToneNote>, sampleRate: Int): ByteArray {
        val pcmStream = ByteArrayOutputStream()
        var phase = 0.0

        for (note in notes) {
            val numSamples = (note.durationSec * sampleRate).toInt().coerceAtLeast(1)
            val attackSamples = min(numSamples / 5, (sampleRate * 0.008).toInt()).coerceAtLeast(1)
            val releaseSamples = min(numSamples / 2, (sampleRate * 0.035).toInt()).coerceAtLeast(1)

            for (i in 0 until numSamples) {
                val progress = i.toDouble() / numSamples.toDouble()
                val freq = note.startFreqHz + (note.endFreqHz - note.startFreqHz) * progress
                val env = when {
                    i < attackSamples -> i.toDouble() / attackSamples.toDouble()
                    i >= numSamples - releaseSamples -> ((numSamples - i).toDouble() / releaseSamples.toDouble()).coerceAtLeast(0.0)
                    else -> 1.0
                }
                val sampleDouble = if (freq <= 1.0 || note.amplitude <= 0.0) {
                    0.0
                } else {
                    val fundamental = sin(phase)
                    val harmonic = 0.2 * sin(phase * 2.0)
                    phase += (2.0 * PI * freq) / sampleRate
                    (fundamental + harmonic) * note.amplitude * env
                }
                val sampleShort = (sampleDouble * Short.MAX_VALUE)
                    .toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    .toShort()
                pcmStream.write(sampleShort.toInt() and 0xFF)
                pcmStream.write((sampleShort.toInt() shr 8) and 0xFF)
            }
        }

        val pcmBytes = pcmStream.toByteArray()
        val totalDataLen = pcmBytes.size + 36
        val byteRate = sampleRate * 2
        val out = ByteArrayOutputStream(44 + pcmBytes.size)

        fun writeAscii(s: String) {
            s.forEach { out.write(it.code) }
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
