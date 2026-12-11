package com.offlinechess.review.audio

import com.offlinechess.review.ui.SoundPack
import kotlin.math.PI
import kotlin.math.cos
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
 * Physical-modeling acoustic synthesizer supporting 4 distinct tactile soundscapes:
 * Walnut Wood, Tournament Classic, Velvet Felt, and Grandmaster Ivory.
 *
 * Uses coupled modal resonator banks, sculpted contact noise transients, and tailored
 * acoustic event cues across standard moves, captures, castling, check, promotion,
 * illegal moves, and game start/end. Pure Kotlin with zero Android dependencies.
 */
object ChessSoundSynthesizer {

    const val SAMPLE_RATE = 44100

    private data class Mode(
        val freqStart: Double,
        val freqEnd: Double,
        val decayRate: Double,
        val amp: Double,
        val phaseOffset: Double = 0.0
    )

    private class BandpassFilter(centerHz: Double, q: Double, sampleRate: Int) {
        private val w0 = 2.0 * PI * centerHz / sampleRate
        private val alpha = sin(w0) / (2.0 * q)
        private val cosW0 = cos(w0)
        private val a0 = 1.0 + alpha
        private val b0 = alpha / a0
        private val b2 = -alpha / a0
        private val a1 = (-2.0 * cosW0) / a0
        private val a2 = (1.0 - alpha) / a0

        private var x1 = 0.0
        private var x2 = 0.0
        private var y1 = 0.0
        private var y2 = 0.0

        fun process(x: Double): Double {
            val y = b0 * x + b2 * x2 - a1 * y1 - a2 * y2
            x2 = x1; x1 = x
            y2 = y1; y1 = y
            return y
        }
    }

    private class LowpassFilter(cutoffHz: Double, sampleRate: Int) {
        private val alpha = 1.0 - exp(-2.0 * PI * cutoffHz / sampleRate)
        private var state = 0.0
        fun process(x: Double): Double {
            state += alpha * (x - state)
            return state
        }
    }

    fun synthesize(pack: SoundPack, effect: ChessSoundEffect, variant: Int = 0): ShortArray {
        if (pack.isSilent) return ShortArray(0)
        val raw = when (pack) {
            SoundPack.WOOD -> synthesizeForWood(effect, variant)
            SoundPack.TOURNAMENT -> synthesizeForTournament(effect, variant)
            SoundPack.VELVET_FELT -> synthesizeForVelvetFelt(effect, variant)
            SoundPack.GRANDMASTER_IVORY -> synthesizeForGrandmasterIvory(effect, variant)
        }
        return toPcm16(raw)
    }

    // ===================================================== 1. WALNUT WOOD

    private fun synthesizeForWood(effect: ChessSoundEffect, variant: Int): DoubleArray = when (effect) {
        ChessSoundEffect.MOVE -> {
            val pitch = pitchVariant(variant)
            val crisp = crispVariant(variant)
            addSubtleRoomTail(synthWoodImpact(74, pitch, 0.88, crisp, 41 + variant * 17), 26, 0.14)
        }
        ChessSoundEffect.CAPTURE -> {
            val clack = synthWoodImpact(46, 1.62, 0.72, 1.65, 91)
            val plant = synthWoodImpact(96, 0.84, 0.96, 1.15, 107)
            val out = mixWithOffset(clack, plant, 15)
            addSubPunch(out, 72, 108.0, 34.0, 0.24)
            addSubtleRoomTail(out, 34, 0.16)
        }
        ChessSoundEffect.CASTLE -> {
            val king = synthWoodImpact(68, 0.92, 0.80, 0.95, 23)
            val rook = synthWoodImpact(78, 1.10, 0.92, 1.18, 59)
            addSubtleRoomTail(mixWithOffset(king, rook, 96), 30, 0.14)
        }
        ChessSoundEffect.CHECK -> layerCheckOvertone(
            synthWoodImpact(76, 1.08, 0.85, 1.25, 77),
            doubleArrayOf(587.33, 880.00, 1174.66), 210, 17.5, 0.34
        )
        ChessSoundEffect.PROMOTE -> synthPromoteArpeggio(
            synthWoodImpact(68, 1.05, 0.74, 1.05, 607),
            doubleArrayOf(523.25, 659.25, 783.99, 1046.50), brightness = 0.20, decay = 16.5
        )
        ChessSoundEffect.GAME_START -> synthHarmonicChord(doubleArrayOf(261.63, 329.63, 392.00, 493.88), 320, 0.62, 0.18)
        ChessSoundEffect.GAME_END -> synthHarmonicChord(doubleArrayOf(293.66, 369.99, 440.00), 340, 0.64, 0.18)
        ChessSoundEffect.GAME_END_WIN -> synthWinCadence(doubleArrayOf(261.63, 329.63, 392.00, 523.25), 0.18)
        ChessSoundEffect.GAME_END_DRAW -> synthHarmonicChord(doubleArrayOf(261.63, 311.13, 392.00), 320, 0.56, 0.16)
        ChessSoundEffect.ILLEGAL_MOVE -> mixWithOffset(
            synthWoodImpact(46, 0.76, 0.52, 0.45, 709),
            synthWoodImpact(52, 0.66, 0.46, 0.35, 727),
            48
        )
    }

    private fun synthWoodImpact(durationMs: Int, pitchMult: Double, gain: Double, crispness: Double, seed: Int): DoubleArray {
        val modes = listOf(
            Mode(158.0 * pitchMult, 118.0 * pitchMult, 48.0, 0.62, 0.0),
            Mode(285.0 * pitchMult, 232.0 * pitchMult, 64.0, 0.34, 0.4),
            Mode(520.0 * pitchMult, 465.0 * pitchMult, 115.0, 0.22 * crispness, 1.1),
            Mode(1180.0 * pitchMult, 1050.0 * pitchMult, 230.0, 0.14 * crispness, 0.7),
            Mode(2150.0 * pitchMult, 1980.0 * pitchMult, 360.0, 0.06 * crispness, 2.0)
        )
        return runModalImpact(
            durationMs = durationMs,
            modes = modes,
            attackSec = 0.0012,
            lpHz = 920.0 * pitchMult,
            lpDecay = 145.0,
            lpAmp = 0.42,
            bpHz = 1350.0 * pitchMult,
            bpQ = 1.8,
            bpDecay = 420.0,
            bpAmp = 0.30 * crispness,
            gain = gain,
            seed = seed
        )
    }

    // ============================================== 2. TOURNAMENT CLASSIC
    // Crisp, punchy weighted plastic-on-vinyl club chess feel

    private fun synthesizeForTournament(effect: ChessSoundEffect, variant: Int): DoubleArray = when (effect) {
        ChessSoundEffect.MOVE -> {
            val pitch = pitchVariant(variant)
            val punch = crispVariant(variant)
            addSubtleRoomTail(synthTournamentImpact(64, pitch, 0.90, punch, 811 + variant * 19), 20, 0.10)
        }
        ChessSoundEffect.CAPTURE -> {
            val plasticKnock = synthTournamentImpact(40, 1.72, 0.76, 1.55, 829)
            val vinylSlam = synthTournamentImpact(82, 0.88, 0.98, 1.25, 853)
            val out = mixWithOffset(plasticKnock, vinylSlam, 14)
            addSubPunch(out, 58, 132.0, 44.0, 0.28)
            addSubtleRoomTail(out, 22, 0.12)
        }
        ChessSoundEffect.CASTLE -> {
            val king = synthTournamentImpact(58, 0.94, 0.84, 1.0, 863)
            val rook = synthTournamentImpact(66, 1.14, 0.92, 1.2, 877)
            addSubtleRoomTail(mixWithOffset(king, rook, 88), 22, 0.11)
        }
        ChessSoundEffect.CHECK -> layerCheckOvertone(
            synthTournamentImpact(68, 1.10, 0.88, 1.30, 883),
            doubleArrayOf(659.25, 987.77, 1318.51), 195, 20.0, 0.34
        )
        ChessSoundEffect.PROMOTE -> synthPromoteArpeggio(
            synthTournamentImpact(62, 1.06, 0.78, 1.15, 907),
            doubleArrayOf(587.33, 739.99, 880.00, 1174.66), brightness = 0.26, decay = 18.0
        )
        ChessSoundEffect.GAME_START -> synthHarmonicChord(doubleArrayOf(261.63, 329.63, 392.00), 280, 0.64, 0.24)
        ChessSoundEffect.GAME_END -> synthHarmonicChord(doubleArrayOf(329.63, 392.00, 493.88), 310, 0.64, 0.24)
        ChessSoundEffect.GAME_END_WIN -> synthWinCadence(doubleArrayOf(261.63, 329.63, 392.00, 523.25), 0.24)
        ChessSoundEffect.GAME_END_DRAW -> synthHarmonicChord(doubleArrayOf(261.63, 311.13, 392.00), 290, 0.56, 0.20)
        ChessSoundEffect.ILLEGAL_MOVE -> mixWithOffset(
            synthTournamentImpact(42, 0.74, 0.54, 0.55, 919),
            synthTournamentImpact(46, 0.64, 0.48, 0.45, 929),
            44
        )
    }

    private fun synthTournamentImpact(durationMs: Int, pitchMult: Double, gain: Double, punch: Double, seed: Int): DoubleArray {
        // Folding-table low punch + weighted hollow ABS shell cavity + snappy matte vinyl slap
        val modes = listOf(
            Mode(192.0 * pitchMult, 138.0 * pitchMult, 62.0, 0.56, 0.0),
            Mode(455.0 * pitchMult, 412.0 * pitchMult, 96.0, 0.44, 0.6),
            Mode(895.0 * pitchMult, 845.0 * pitchMult, 148.0, 0.32 * punch, 1.4),
            Mode(1760.0 * pitchMult, 1680.0 * pitchMult, 250.0, 0.20 * punch, 0.3)
        )
        return runModalImpact(
            durationMs = durationMs,
            modes = modes,
            attackSec = 0.0005,
            lpHz = 780.0 * pitchMult,
            lpDecay = 165.0,
            lpAmp = 0.36,
            bpHz = 1850.0 * pitchMult,
            bpQ = 1.6,
            bpDecay = 470.0,
            bpAmp = 0.62 * punch,
            gain = gain,
            seed = seed
        )
    }

    // ================================================== 3. VELVET FELT
    // Soft baize & muted felt thump: warm plush acoustic cushion with zero harsh highs

    private fun synthesizeForVelvetFelt(effect: ChessSoundEffect, variant: Int): DoubleArray = when (effect) {
        ChessSoundEffect.MOVE -> {
            val pitch = pitchVariant(variant)
            val warmth = crispVariant(variant)
            addSubtleRoomTail(synthVelvetFeltImpact(88, pitch, 0.90, warmth, 1409 + variant * 19), 34, 0.16)
        }
        ChessSoundEffect.CAPTURE -> {
            val feltBrush = synthVelvetFeltImpact(56, 1.32, 0.72, 1.18, 1423)
            val plushPlant = synthVelvetFeltImpact(104, 0.86, 0.96, 1.04, 1439)
            val out = mixWithOffset(feltBrush, plushPlant, 18)
            addSubPunch(out, 68, 96.0, 28.0, 0.24)
            addSubtleRoomTail(out, 42, 0.18)
        }
        ChessSoundEffect.CASTLE -> {
            val king = synthVelvetFeltImpact(80, 0.92, 0.84, 0.94, 1451)
            val rook = synthVelvetFeltImpact(90, 1.08, 0.90, 1.06, 1471)
            addSubtleRoomTail(mixWithOffset(king, rook, 102), 38, 0.16)
        }
        ChessSoundEffect.CHECK -> layerCheckOvertone(
            synthVelvetFeltImpact(86, 1.04, 0.86, 1.08, 1481),
            doubleArrayOf(493.88, 739.99, 987.77), 235, 14.5, 0.28
        )
        ChessSoundEffect.PROMOTE -> synthPromoteArpeggio(
            synthVelvetFeltImpact(78, 1.04, 0.78, 1.02, 1489),
            doubleArrayOf(440.00, 554.37, 659.25, 880.00), brightness = 0.12, decay = 13.5
        )
        ChessSoundEffect.GAME_START -> synthHarmonicChord(doubleArrayOf(220.00, 277.18, 329.63, 440.00), 350, 0.58, 0.10)
        ChessSoundEffect.GAME_END -> synthHarmonicChord(doubleArrayOf(246.94, 293.66, 369.99), 360, 0.58, 0.10)
        ChessSoundEffect.GAME_END_WIN -> synthWinCadence(doubleArrayOf(261.63, 329.63, 392.00, 523.25), 0.12)
        ChessSoundEffect.GAME_END_DRAW -> synthHarmonicChord(doubleArrayOf(220.00, 261.63, 329.63), 330, 0.52, 0.10)
        ChessSoundEffect.ILLEGAL_MOVE -> mixWithOffset(
            synthVelvetFeltImpact(52, 0.76, 0.54, 0.52, 1499),
            synthVelvetFeltImpact(58, 0.66, 0.48, 0.44, 1511),
            54
        )
    }

    private fun synthVelvetFeltImpact(durationMs: Int, pitchMult: Double, gain: Double, warmth: Double, seed: Int): DoubleArray {
        // Rounded plush wool-felt base settling softly onto a green baize chess table
        val modes = listOf(
            Mode(118.0 * pitchMult, 86.0 * pitchMult, 44.0, 0.62, 0.0),
            Mode(226.0 * pitchMult, 184.0 * pitchMult, 64.0, 0.42, 0.5),
            Mode(445.0 * pitchMult, 410.0 * pitchMult, 110.0, 0.18 * warmth, 1.1)
        )
        return runModalImpact(
            durationMs = durationMs,
            modes = modes,
            attackSec = 0.0024,
            lpHz = 490.0 * pitchMult,
            lpDecay = 125.0,
            lpAmp = 0.42,
            bpHz = 780.0 * pitchMult,
            bpQ = 1.3,
            bpDecay = 280.0,
            bpAmp = 0.16 * warmth,
            gain = gain,
            seed = seed
        )
    }

    // ============================================== 4. GRANDMASTER IVORY
    // Crisp, authoritative weighted ivory-on-ebony luxury Staunton snap

    private fun synthesizeForGrandmasterIvory(effect: ChessSoundEffect, variant: Int): DoubleArray = when (effect) {
        ChessSoundEffect.MOVE -> {
            val pitch = pitchVariant(variant)
            val snap = crispVariant(variant)
            addSubtleRoomTail(synthGrandmasterIvoryImpact(78, pitch, 0.88, snap, 1601 + variant * 23), 30, 0.16)
        }
        ChessSoundEffect.CAPTURE -> {
            val ivoryClack = synthGrandmasterIvoryImpact(50, 1.54, 0.80, 1.48, 1613)
            val weightedDrop = synthGrandmasterIvoryImpact(98, 0.85, 0.96, 1.18, 1627)
            val out = mixWithOffset(ivoryClack, weightedDrop, 15)
            addSubPunch(out, 66, 128.0, 36.0, 0.24)
            addSubtleRoomTail(out, 38, 0.18)
        }
        ChessSoundEffect.CASTLE -> {
            val king = synthGrandmasterIvoryImpact(72, 0.92, 0.82, 0.98, 1637)
            val rook = synthGrandmasterIvoryImpact(84, 1.12, 0.90, 1.18, 1657)
            addSubtleRoomTail(mixWithOffset(king, rook, 90), 34, 0.16)
        }
        ChessSoundEffect.CHECK -> layerCheckOvertone(
            synthGrandmasterIvoryImpact(82, 1.09, 0.84, 1.24, 1667),
            doubleArrayOf(698.46, 1046.50, 1396.91), 220, 16.5, 0.32
        )
        ChessSoundEffect.PROMOTE -> synthPromoteArpeggio(
            synthGrandmasterIvoryImpact(76, 1.06, 0.78, 1.14, 1693),
            doubleArrayOf(587.33, 739.99, 880.00, 1174.66), brightness = 0.30, decay = 15.0
        )
        ChessSoundEffect.GAME_START -> synthHarmonicChord(doubleArrayOf(293.66, 369.99, 440.00, 587.33), 320, 0.62, 0.28)
        ChessSoundEffect.GAME_END -> synthHarmonicChord(doubleArrayOf(261.63, 329.63, 392.00), 330, 0.62, 0.28)
        ChessSoundEffect.GAME_END_WIN -> synthWinCadence(doubleArrayOf(293.66, 369.99, 440.00, 587.33), 0.28)
        ChessSoundEffect.GAME_END_DRAW -> synthHarmonicChord(doubleArrayOf(293.66, 349.23, 440.00), 310, 0.56, 0.24)
        ChessSoundEffect.ILLEGAL_MOVE -> mixWithOffset(
            synthGrandmasterIvoryImpact(46, 0.72, 0.56, 0.62, 1709),
            synthGrandmasterIvoryImpact(50, 0.63, 0.50, 0.52, 1721),
            46
        )
    }

    private fun synthGrandmasterIvoryImpact(durationMs: Int, pitchMult: Double, gain: Double, snap: Double, seed: Int): DoubleArray {
        // Dense weighted ivory body + articulate ebony table snap + subtle polished click
        val modes = listOf(
            Mode(184.0 * pitchMult, 146.0 * pitchMult, 58.0, 0.54, 0.0),
            Mode(545.0 * pitchMult, 505.0 * pitchMult, 82.0, 0.44, 0.4),
            Mode(1185.0 * pitchMult, 1140.0 * pitchMult, 132.0, 0.30 * snap, 1.1),
            Mode(2140.0 * pitchMult, 2080.0 * pitchMult, 205.0, 0.20 * snap, 1.9),
            Mode(3280.0 * pitchMult, 3210.0 * pitchMult, 310.0, 0.12 * snap, 0.6)
        )
        return runModalImpact(
            durationMs = durationMs,
            modes = modes,
            attackSec = 0.00045,
            lpHz = 620.0 * pitchMult,
            lpDecay = 160.0,
            lpAmp = 0.30,
            bpHz = 2420.0 * pitchMult,
            bpQ = 2.0,
            bpDecay = 500.0,
            bpAmp = 0.68 * snap,
            gain = gain,
            seed = seed
        )
    }

    // ===================================================== CORE MODAL DSP ENGINE

    private fun runModalImpact(
        durationMs: Int,
        modes: List<Mode>,
        attackSec: Double,
        lpHz: Double,
        lpDecay: Double,
        lpAmp: Double,
        bpHz: Double,
        bpQ: Double,
        bpDecay: Double,
        bpAmp: Double,
        gain: Double,
        seed: Int
    ): DoubleArray {
        val n = SAMPLE_RATE * durationMs / 1000
        val out = DoubleArray(n)
        val rng = Random(seed)
        val phases = DoubleArray(modes.size) { modes[it].phaseOffset }
        val lp = LowpassFilter(lpHz.coerceIn(120.0, 8000.0), SAMPLE_RATE)
        val bp = BandpassFilter(bpHz.coerceIn(250.0, 10000.0), bpQ, SAMPLE_RATE)

        for (i in 0 until n) {
            val t = i.toDouble() / SAMPLE_RATE
            val prog = i.toDouble() / n
            val attack = (t / attackSec).coerceIn(0.0, 1.0)

            var modal = 0.0
            for (m in modes.indices) {
                val mode = modes[m]
                val f = mode.freqStart + (mode.freqEnd - mode.freqStart) * (1.0 - exp(-prog * 4.5))
                phases[m] += 2.0 * PI * f / SAMPLE_RATE
                modal += mode.amp * sin(phases[m]) * exp(-t * mode.decayRate)
            }

            val white = rng.nextDouble() * 2.0 - 1.0
            val bodyNoise = lp.process(white) * exp(-t * lpDecay) * lpAmp
            val transient = bp.process(white) * exp(-t * bpDecay) * bpAmp

            out[i] = (modal + bodyNoise + transient) * attack * gain
        }
        applyEdgeFades(out, fadeInMs = attackSec * 600.0, fadeOutMs = minOf(12.0, durationMs * 0.18))
        return out
    }

    private fun layerCheckOvertone(
        hit: DoubleArray,
        freqs: DoubleArray,
        totalMs: Int,
        decay: Double,
        ringGain: Double
    ): DoubleArray {
        val total = SAMPLE_RATE * totalMs / 1000
        val out = DoubleArray(total)
        for (i in hit.indices) if (i < out.size) out[i] += hit[i]
        for (i in 0 until total) {
            val t = i.toDouble() / SAMPLE_RATE
            val att = (t / 0.005).coerceIn(0.0, 1.0)
            val env = exp(-t * decay) * att
            var ring = 0.0
            if (freqs.isNotEmpty()) ring += 0.56 * sin(2.0 * PI * freqs[0] * t)
            if (freqs.size > 1) ring += 0.28 * sin(2.0 * PI * freqs[1] * t)
            if (freqs.size > 2) ring += 0.16 * sin(2.0 * PI * freqs[2] * t) * exp(-t * 12.0)
            out[i] += ring * env * ringGain
        }
        applyEdgeFades(out, fadeInMs = 0.5, fadeOutMs = 22.0)
        return out
    }

    private fun synthPromoteArpeggio(
        impact: DoubleArray,
        notes: DoubleArray,
        brightness: Double,
        decay: Double
    ): DoubleArray {
        val stepMs = 46
        val total = SAMPLE_RATE * 320 / 1000
        val out = DoubleArray(total)
        for (i in impact.indices) if (i < out.size) out[i] += impact[i]

        for (idx in notes.indices) {
            val startSample = SAMPLE_RATE * (idx * stepMs + 12) / 1000
            val freq = notes[idx]
            val noteGain = if (idx == notes.lastIndex) 0.36 else 0.28
            for (i in startSample until total) {
                val lt = (i - startSample).toDouble() / SAMPLE_RATE
                val att = (lt / 0.005).coerceIn(0.0, 1.0)
                val env = exp(-lt * decay) * att
                val tone = (1.0 - brightness) * sin(2.0 * PI * freq * lt) +
                    (brightness * 0.68) * sin(2.0 * PI * freq * 2.0 * lt) * exp(-lt * 11.0) +
                    (brightness * 0.32) * sin(2.0 * PI * freq * 3.0 * lt) * exp(-lt * 18.0)
                out[i] += tone * env * noteGain
            }
        }
        applyEdgeFades(out, fadeInMs = 0.5, fadeOutMs = 32.0)
        return out
    }

    private fun synthWinCadence(notes: DoubleArray, brightness: Double): DoubleArray {
        val total = SAMPLE_RATE * 410 / 1000
        val out = DoubleArray(total)
        for (idx in notes.indices) {
            val offsetSamples = SAMPLE_RATE * (idx * 36) / 1000
            val f = notes[idx]
            for (i in offsetSamples until total) {
                val lt = (i - offsetSamples).toDouble() / SAMPLE_RATE
                val att = (lt / 0.012).coerceIn(0.0, 1.0)
                val env = exp(-lt * 7.8) * att
                val p2 = brightness.coerceIn(0.08, 0.36)
                out[i] += 0.28 * (
                    (1.0 - p2) * sin(2.0 * PI * f * lt) +
                    p2 * sin(2.0 * PI * f * 2.0 * lt) * exp(-lt * 9.0)
                ) * env
            }
        }
        applyEdgeFades(out, fadeInMs = 2.0, fadeOutMs = 45.0)
        return out
    }

    private fun synthHarmonicChord(freqs: DoubleArray, durationMs: Int, gain: Double, brightness: Double): DoubleArray {
        val total = SAMPLE_RATE * durationMs / 1000
        val out = DoubleArray(total)
        val p2 = brightness.coerceIn(0.08, 0.38)
        for (idx in freqs.indices) {
            val f = freqs[idx]
            val offset = SAMPLE_RATE * (idx * 16) / 1000
            val w = (1.0 - idx * 0.09) / freqs.size
            for (i in offset until total) {
                val lt = (i - offset).toDouble() / SAMPLE_RATE
                val att = (lt / 0.010).coerceIn(0.0, 1.0)
                val env = exp(-lt * 9.2) * att
                out[i] += w * (
                    (1.0 - p2) * sin(2.0 * PI * f * lt) +
                    (p2 * 0.72) * sin(2.0 * PI * f * 2.0 * lt) * exp(-lt * 11.0) +
                    (p2 * 0.28) * sin(2.0 * PI * f * 3.0 * lt) * exp(-lt * 18.0)
                ) * env * gain * 1.42
            }
        }
        applyEdgeFades(out, fadeInMs = 1.8, fadeOutMs = 36.0)
        return out
    }

    private fun addSubPunch(out: DoubleArray, durationMs: Int, startHz: Double, dropHz: Double, amp: Double) {
        val subN = minOf(out.size, SAMPLE_RATE * durationMs / 1000)
        var phase = 0.0
        for (i in 0 until subN) {
            val t = i.toDouble() / SAMPLE_RATE
            val f = startHz - dropHz * (i.toDouble() / subN)
            phase += 2.0 * PI * f / SAMPLE_RATE
            out[i] += amp * sin(phase) * exp(-t * 54.0) * (t / 0.002).coerceIn(0.0, 1.0)
        }
    }

    private fun pitchVariant(v: Int): Double = when (v % 3) {
        0 -> 1.00
        1 -> 1.055
        else -> 0.945
    }

    private fun crispVariant(v: Int): Double = when (v % 3) {
        0 -> 1.00
        1 -> 1.12
        else -> 0.89
    }

    private fun mixWithOffset(a: DoubleArray, b: DoubleArray, offsetMs: Int): DoubleArray {
        val offsetSamples = SAMPLE_RATE * offsetMs / 1000
        val out = DoubleArray(maxOf(a.size, offsetSamples + b.size))
        for (i in a.indices) out[i] += a[i]
        for (i in b.indices) out[offsetSamples + i] += b[i]
        return out
    }

    private fun addSubtleRoomTail(dry: DoubleArray, decayMs: Int, level: Double): DoubleArray {
        val tailSamples = SAMPLE_RATE * decayMs / 1000
        val out = DoubleArray(dry.size + tailSamples)
        for (i in dry.indices) out[i] = dry[i]
        val taps = intArrayOf(
            SAMPLE_RATE * 6 / 1000,
            SAMPLE_RATE * 13 / 1000,
            SAMPLE_RATE * 21 / 1000
        )
        val gains = doubleArrayOf(level * 0.62, level * 0.38, level * 0.22)
        val lp = LowpassFilter(2300.0, SAMPLE_RATE)
        for (i in dry.indices) {
            val filtered = lp.process(dry[i])
            for (k in taps.indices) {
                val idx = i + taps[k]
                if (idx < out.size) out[idx] += filtered * gains[k]
            }
        }
        applyEdgeFades(out, fadeInMs = 0.0, fadeOutMs = 10.0)
        return out
    }

    private fun applyEdgeFades(samples: DoubleArray, fadeInMs: Double, fadeOutMs: Double) {
        val inN = (SAMPLE_RATE * fadeInMs / 1000.0).toInt()
        val outN = (SAMPLE_RATE * fadeOutMs / 1000.0).toInt()
        for (i in 0 until minOf(inN, samples.size)) {
            samples[i] *= i.toDouble() / inN
        }
        for (i in 0 until minOf(outN, samples.size)) {
            val idx = samples.size - 1 - i
            samples[idx] *= i.toDouble() / outN
        }
    }

    private fun toPcm16(samples: DoubleArray): ShortArray {
        val out = ShortArray(samples.size)
        for (i in samples.indices) {
            val shaped = tanh(samples[i] * 1.15) * 0.94
            out[i] = (shaped * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }
        return out
    }
}
