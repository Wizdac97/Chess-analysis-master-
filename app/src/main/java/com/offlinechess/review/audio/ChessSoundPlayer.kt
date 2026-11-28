package com.offlinechess.review.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

enum class ChessSoundEffect {
    MOVE,
    CAPTURE,
    CHECK,
    CASTLE,
    PROMOTE,
    GAME_END
}

/**
 * Offline procedural PCM sound synthesizer for crisp Chess.com-style board acoustics
 * (move, capture, check, castle, promotion, and game end) without external audio assets.
 */
class ChessSoundPlayer(@Suppress("UNUSED_PARAMETER") context: Context) {

    private val sampleRate = 44100
    private val audioExecutor = Executors.newSingleThreadExecutor()
    @Volatile
    var isEnabled: Boolean = true

    private val clips: Map<ChessSoundEffect, ShortArray> by lazy {
        mapOf(
            ChessSoundEffect.MOVE to synthesizeWoodTap(durationMs = 58, startFreq = 195.0, endFreq = 86.0, noiseLevel = 0.14),
            ChessSoundEffect.CAPTURE to synthesizeCaptureSnap(),
            ChessSoundEffect.CHECK to synthesizeCheckAlert(),
            ChessSoundEffect.CASTLE to synthesizeCastleDoubleTap(),
            ChessSoundEffect.PROMOTE to synthesizePromoteChime(),
            ChessSoundEffect.GAME_END to synthesizeGameEndChord()
        )
    }

    fun play(effect: ChessSoundEffect) {
        if (!isEnabled) return
        audioExecutor.execute {
            try {
                val pcm = clips[effect] ?: return@execute
                playPcm(pcm)
            } catch (_: Throwable) {
            }
        }
    }

    fun release() {
        audioExecutor.shutdownNow()
    }

    private fun playPcm(samples: ShortArray) {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val format = AudioFormat.Builder()
            .setSampleRate(sampleRate)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()
        val bufferBytes = samples.size * 2
        val track = AudioTrack.Builder()
            .setAudioAttributes(attrs)
            .setAudioFormat(format)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(bufferBytes)
            .build()

        try {
            track.write(samples, 0, samples.size)
            track.play()
            val durationMs = (samples.size * 1000L / sampleRate) + 35L
            Thread.sleep(durationMs)
        } finally {
            try {
                track.stop()
            } catch (_: Throwable) {
            }
            track.release()
        }
    }

    private fun synthesizeWoodTap(
        durationMs: Int,
        startFreq: Double,
        endFreq: Double,
        noiseLevel: Double
    ): ShortArray {
        val count = sampleRate * durationMs / 1000
        val out = ShortArray(count)
        val rng = Random(42)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val progress = i.toDouble() / count
            val freq = startFreq + (endFreq - startFreq) * progress
            phase += 2.0 * PI * freq / sampleRate
            val bodyEnv = exp(-t * 58.0)
            val clickEnv = exp(-t * 340.0)
            val noise = (rng.nextDouble() * 2.0 - 1.0) * noiseLevel * clickEnv
            val tone = (0.75 * sin(phase) + 0.25 * sin(phase * 2.1)) * bodyEnv
            val sample = ((tone + noise) * 0.72 * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            out[i] = sample.toShort()
        }
        return out
    }

    private fun synthesizeCaptureSnap(): ShortArray {
        val count = sampleRate * 76 / 1000
        val out = ShortArray(count)
        val rng = Random(99)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val progress = i.toDouble() / count
            val freq = 310.0 - 205.0 * progress
            phase += 2.0 * PI * freq / sampleRate
            val env = exp(-t * 48.0)
            val snapEnv = exp(-t * 210.0)
            val noise = (rng.nextDouble() * 2.0 - 1.0) * 0.36 * snapEnv
            val tone = (0.65 * sin(phase) + 0.35 * sin(phase * 2.6)) * env
            val sample = ((tone + noise) * 0.80 * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            out[i] = sample.toShort()
        }
        return out
    }

    private fun synthesizeCheckAlert(): ShortArray {
        val count = sampleRate * 155 / 1000
        val out = ShortArray(count)
        val rng = Random(7)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val attack = (t / 0.006).coerceIn(0.0, 1.0)
            val chimeEnv = exp(-t * 22.0) * attack
            val tapEnv = exp(-t * 160.0)
            val ping = 0.55 * sin(2.0 * PI * 698.46 * t) + 0.35 * sin(2.0 * PI * 1046.5 * t)
            val click = (rng.nextDouble() * 2.0 - 1.0) * 0.16 * tapEnv
            val sample = ((ping * chimeEnv + click) * 0.65 * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            out[i] = sample.toShort()
        }
        return out
    }

    private fun synthesizeCastleDoubleTap(): ShortArray {
        val first = synthesizeWoodTap(52, 185.0, 82.0, 0.14)
        val second = synthesizeWoodTap(58, 215.0, 92.0, 0.16)
        val gap = sampleRate * 75 / 1000
        val out = ShortArray(gap + second.size)
        for (i in first.indices) {
            if (i < out.size) out[i] = first[i]
        }
        for (i in second.indices) {
            val idx = gap + i
            val mixed = out[idx].toInt() + second[i].toInt()
            out[idx] = mixed.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun synthesizePromoteChime(): ShortArray {
        val count = sampleRate * 165 / 1000
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val freq = if (t < 0.065) 523.25 else 783.99
            val localT = if (t < 0.065) t else t - 0.065
            val env = exp(-localT * 24.0) * (localT / 0.006).coerceIn(0.0, 1.0)
            val wave = 0.65 * sin(2.0 * PI * freq * localT) + 0.25 * sin(2.0 * PI * freq * 2.0 * localT)
            val sample = (wave * env * 0.65 * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            out[i] = sample.toShort()
        }
        return out
    }

    private fun synthesizeGameEndChord(): ShortArray {
        val count = sampleRate * 240 / 1000
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val attack = (t / 0.012).coerceIn(0.0, 1.0)
            val env = exp(-t * 11.0) * attack
            val chord = (
                sin(2.0 * PI * 392.0 * t) +
                    0.8 * sin(2.0 * PI * 493.88 * t) +
                    0.7 * sin(2.0 * PI * 587.33 * t)
                ) / 2.5
            val sample = (chord * env * 0.62 * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            out[i] = sample.toShort()
        }
        return out
    }
}
