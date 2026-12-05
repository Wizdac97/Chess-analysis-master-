package com.offlinechess.review.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

enum class ChessSoundEffect {
    MOVE,
    CAPTURE,
    CHECK,
    CASTLE,
    PROMOTE,
    GAME_START,
    GAME_END,
    GAME_END_WIN,
    GAME_END_DRAW,
    ILLEGAL_MOVE
}

/**
 * Zero-latency SoundPool audio engine preloaded at startup with studio-clean
 * synthesized tournament wood and acoustic cues (zero external asset bloat).
 */
class ChessSoundPlayer(context: Context) {

    private val sampleRate = 44100
    private val cacheDir = File(context.cacheDir, "chess_sfx_v2")
    private val preloadExecutor = Executors.newSingleThreadExecutor()
    private val soundIds = ConcurrentHashMap<ChessSoundEffect, Int>()
    private val loadedIds = ConcurrentHashMap.newKeySet<Int>()

    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(5)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()
        .apply {
            setOnLoadCompleteListener { _, sampleId, status ->
                if (status == 0) {
                    loadedIds.add(sampleId)
                }
            }
        }

    @Volatile
    var isEnabled: Boolean = true

    @Volatile
    private var released: Boolean = false

    init {
        preloadAllSounds()
    }

    private fun preloadAllSounds() {
        preloadExecutor.execute {
            try {
                if (!cacheDir.exists()) cacheDir.mkdirs()
                val clips = mapOf(
                    ChessSoundEffect.MOVE to synthesizeWoodTap(
                        durationMs = 56,
                        startFreq = 182.0,
                        endFreq = 92.0,
                        noiseLevel = 0.16,
                        seed = 42
                    ),
                    ChessSoundEffect.CAPTURE to synthesizeCaptureImpact(),
                    ChessSoundEffect.CHECK to synthesizeCheckAccent(),
                    ChessSoundEffect.CASTLE to synthesizeCastleDoubleTap(),
                    ChessSoundEffect.PROMOTE to synthesizePromoteChime(),
                    ChessSoundEffect.GAME_START to synthesizeAcousticChord(
                        freqs = doubleArrayOf(261.63, 329.63, 392.00),
                        durationMs = 240,
                        gain = 0.56
                    ),
                    ChessSoundEffect.GAME_END to synthesizeAcousticChord(
                        freqs = doubleArrayOf(293.66, 369.99, 440.00),
                        durationMs = 280,
                        gain = 0.58
                    ),
                    ChessSoundEffect.GAME_END_WIN to synthesizeAcousticChord(
                        freqs = doubleArrayOf(261.63, 329.63, 392.00, 523.25),
                        durationMs = 310,
                        gain = 0.60
                    ),
                    ChessSoundEffect.GAME_END_DRAW to synthesizeAcousticChord(
                        freqs = doubleArrayOf(293.66, 349.23, 440.00),
                        durationMs = 260,
                        gain = 0.52
                    ),
                    ChessSoundEffect.ILLEGAL_MOVE to synthesizeIllegalKnock()
                )

                for ((effect, pcm) in clips) {
                    if (released) break
                    val wavFile = File(cacheDir, "${effect.name.lowercase()}.wav")
                    writeWavFile(wavFile, pcm, sampleRate)
                    val id = soundPool.load(wavFile.absolutePath, 1)
                    soundIds[effect] = id
                }
            } catch (_: Throwable) {
            }
        }
    }

    fun play(effect: ChessSoundEffect) {
        if (!isEnabled || released) return
        val id = soundIds[effect] ?: return
        if (!loadedIds.contains(id)) return
        try {
            soundPool.play(id, 0.92f, 0.92f, 1, 0, 1.0f)
        } catch (_: Throwable) {
        }
    }

    fun release() {
        released = true
        preloadExecutor.shutdownNow()
        try {
            soundPool.release()
        } catch (_: Throwable) {
        }
    }

    private fun synthesizeWoodTap(
        durationMs: Int,
        startFreq: Double,
        endFreq: Double,
        noiseLevel: Double,
        seed: Int,
        gain: Double = 0.72
    ): ShortArray {
        val count = sampleRate * durationMs / 1000
        val out = ShortArray(count)
        val rng = Random(seed)
        var phase = 0.0
        val fadeInSamples = (sampleRate * 0.0015).toInt().coerceAtLeast(1)
        val fadeOutSamples = (sampleRate * 0.008).toInt().coerceAtLeast(1)

        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val progress = i.toDouble() / count
            val freq = startFreq + (endFreq - startFreq) * progress
            phase += 2.0 * PI * freq / sampleRate

            val bodyEnv = exp(-t * 62.0)
            val clickEnv = exp(-t * 360.0)
            val noise = (rng.nextDouble() * 2.0 - 1.0) * noiseLevel * clickEnv
            // Wooden body fundamental + warm resonant cavity partials
            val tone = (0.72 * sin(phase) + 0.20 * sin(phase * 1.52) + 0.08 * sin(phase * 2.38)) * bodyEnv

            var edgeFade = 1.0
            if (i < fadeInSamples) edgeFade *= i.toDouble() / fadeInSamples
            if (i > count - fadeOutSamples) edgeFade *= (count - i).toDouble() / fadeOutSamples

            val shaped = tanh((tone + noise) * gain * 1.25) * edgeFade
            out[i] = (shaped * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }
        return out
    }

    private fun synthesizeCaptureImpact(): ShortArray {
        val count = sampleRate * 86 / 1000
        val out = ShortArray(count)
        val rng = Random(99)
        var phase = 0.0
        var subPhase = 0.0
        val fadeInSamples = (sampleRate * 0.0012).toInt().coerceAtLeast(1)
        val fadeOutSamples = (sampleRate * 0.010).toInt().coerceAtLeast(1)

        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val progress = i.toDouble() / count
            val freq = 265.0 - 175.0 * progress
            phase += 2.0 * PI * freq / sampleRate
            subPhase += 2.0 * PI * (112.0 - 38.0 * progress) / sampleRate

            val env = exp(-t * 44.0)
            val subEnv = exp(-t * 52.0)
            val snapEnv = exp(-t * 240.0)
            val snap = (rng.nextDouble() * 2.0 - 1.0) * 0.34 * snapEnv
            val body = (0.60 * sin(phase) + 0.25 * sin(phase * 1.65)) * env + 0.35 * sin(subPhase) * subEnv

            var edgeFade = 1.0
            if (i < fadeInSamples) edgeFade *= i.toDouble() / fadeInSamples
            if (i > count - fadeOutSamples) edgeFade *= (count - i).toDouble() / fadeOutSamples

            val shaped = tanh((body + snap) * 0.88) * edgeFade
            out[i] = (shaped * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }
        return out
    }

    private fun synthesizeCastleDoubleTap(): ShortArray {
        val kingTap = synthesizeWoodTap(48, 174.0, 86.0, 0.15, seed = 17, gain = 0.66)
        val rookTap = synthesizeWoodTap(58, 206.0, 96.0, 0.18, seed = 29, gain = 0.78)
        val gapSamples = sampleRate * 68 / 1000
        val out = ShortArray(gapSamples + rookTap.size)
        for (i in kingTap.indices) {
            if (i < out.size) out[i] = kingTap[i]
        }
        for (i in rookTap.indices) {
            val idx = gapSamples + i
            val mixed = out[idx].toInt() + rookTap[i].toInt()
            out[idx] = mixed.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun synthesizeCheckAccent(): ShortArray {
        val wood = synthesizeWoodTap(58, 196.0, 94.0, 0.18, seed = 7, gain = 0.68)
        val count = sampleRate * 165 / 1000
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val attack = (t / 0.005).coerceIn(0.0, 1.0)
            val ringEnv = exp(-t * 21.0) * attack
            val ring = (0.55 * sin(2.0 * PI * 740.0 * t) + 0.30 * sin(2.0 * PI * 1108.73 * t)) * ringEnv * 0.45
            val base = if (i < wood.size) wood[i].toDouble() / Short.MAX_VALUE else 0.0
            val mixed = tanh((base + ring) * 0.95)
            out[i] = (mixed * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }
        return out
    }

    private fun synthesizePromoteChime(): ShortArray {
        val count = sampleRate * 185 / 1000
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val (freq, localT) = when {
                t < 0.055 -> 523.25 to t
                t < 0.110 -> 659.25 to (t - 0.055)
                else -> 783.99 to (t - 0.110)
            }
            val env = exp(-localT * 24.0) * (localT / 0.005).coerceIn(0.0, 1.0)
            val note = (0.68 * sin(2.0 * PI * freq * localT) + 0.24 * sin(2.0 * PI * freq * 2.0 * localT)) * env
            val sample = (tanh(note * 0.72) * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            out[i] = sample.toShort()
        }
        return out
    }

    private fun synthesizeAcousticChord(
        freqs: DoubleArray,
        durationMs: Int,
        gain: Double
    ): ShortArray {
        val count = sampleRate * durationMs / 1000
        val out = ShortArray(count)
        val fadeOut = (sampleRate * 0.025).toInt().coerceAtLeast(1)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val attack = (t / 0.012).coerceIn(0.0, 1.0)
            val env = exp(-t * 10.5) * attack
            var sum = 0.0
            for (idx in freqs.indices) {
                val f = freqs[idx]
                val w = 1.0 - idx * 0.12
                sum += w * (0.78 * sin(2.0 * PI * f * t) + 0.18 * sin(2.0 * PI * f * 2.0 * t))
            }
            sum /= freqs.size.coerceAtLeast(1)
            var edgeFade = 1.0
            if (i > count - fadeOut) edgeFade = (count - i).toDouble() / fadeOut
            val sample = (tanh(sum * env * gain * 1.35) * edgeFade * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            out[i] = sample.toShort()
        }
        return out
    }

    private fun synthesizeIllegalKnock(): ShortArray {
        return synthesizeWoodTap(
            durationMs = 64,
            startFreq = 122.0,
            endFreq = 68.0,
            noiseLevel = 0.08,
            seed = 11,
            gain = 0.48
        )
    }

    private fun writeWavFile(file: File, samples: ShortArray, sampleRate: Int) {
        val dataSize = samples.size * 2
        val byteStream = ByteArrayOutputStream(44 + dataSize)

        fun writeStr(s: String) {
            for (ch in s) byteStream.write(ch.code)
        }
        fun writeIntLe(v: Int) {
            byteStream.write(v and 0xFF)
            byteStream.write((v shr 8) and 0xFF)
            byteStream.write((v shr 16) and 0xFF)
            byteStream.write((v shr 24) and 0xFF)
        }
        fun writeShortLe(v: Int) {
            byteStream.write(v and 0xFF)
            byteStream.write((v shr 8) and 0xFF)
        }

        writeStr("RIFF")
        writeIntLe(36 + dataSize)
        writeStr("WAVE")
        writeStr("fmt ")
        writeIntLe(16)
        writeShortLe(1) // PCM
        writeShortLe(1) // Mono
        writeIntLe(sampleRate)
        writeIntLe(sampleRate * 2)
        writeShortLe(2)
        writeShortLe(16)
        writeStr("data")
        writeIntLe(dataSize)
        for (s in samples) {
            writeShortLe(s.toInt())
        }

        FileOutputStream(file).use { fos ->
            fos.write(byteStream.toByteArray())
        }
    }
}
