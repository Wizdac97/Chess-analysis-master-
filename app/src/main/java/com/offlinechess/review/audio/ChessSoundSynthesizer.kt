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
 * Physical-modeling acoustic synthesizer supporting 7 distinct tactile soundscapes
 * (Walnut Wood, Marble Stone, Tournament Classic, Obsidian Glass, Gilded Metal,
 * Minimalist Zen, and Mechanical Tactile) plus Silent / Haptic Only.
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
            SoundPack.STONE -> synthesizeForStone(effect, variant)
            SoundPack.TOURNAMENT -> synthesizeForTournament(effect, variant)
            SoundPack.GLASS -> synthesizeForGlass(effect, variant)
            SoundPack.METAL -> synthesizeForMetal(effect, variant)
            SoundPack.ZEN -> synthesizeForZen(effect, variant)
            SoundPack.MECHANICAL -> synthesizeForMechanical(effect, variant)
            SoundPack.SILENT -> DoubleArray(0)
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

    // ===================================================== 2. MARBLE STONE

    private fun synthesizeForStone(effect: ChessSoundEffect, variant: Int): DoubleArray = when (effect) {
        ChessSoundEffect.MOVE -> {
            val pitch = pitchVariant(variant)
            val bright = crispVariant(variant)
            addSubtleRoomTail(synthStoneImpact(82, pitch, 0.82, bright, 211 + variant * 31), 34, 0.18)
        }
        ChessSoundEffect.CAPTURE -> {
            val clink = synthStoneImpact(58, 1.54, 0.78, 1.45, 313)
            val plant = synthStoneImpact(104, 0.86, 0.92, 1.15, 337)
            addSubtleRoomTail(mixWithOffset(clink, plant, 16), 42, 0.20)
        }
        ChessSoundEffect.CASTLE -> {
            val king = synthStoneImpact(74, 0.91, 0.78, 0.95, 401)
            val rook = synthStoneImpact(86, 1.12, 0.88, 1.18, 419)
            addSubtleRoomTail(mixWithOffset(king, rook, 92), 38, 0.18)
        }
        ChessSoundEffect.CHECK -> layerCheckOvertone(
            synthStoneImpact(82, 1.08, 0.80, 1.22, 503),
            doubleArrayOf(880.00, 1318.51, 1760.00), 230, 15.5, 0.30
        )
        ChessSoundEffect.PROMOTE -> synthPromoteArpeggio(
            synthStoneImpact(72, 1.05, 0.72, 1.10, 601),
            doubleArrayOf(523.25, 659.25, 783.99, 1046.50), brightness = 0.34, decay = 13.0
        )
        ChessSoundEffect.GAME_START -> synthHarmonicChord(doubleArrayOf(293.66, 369.99, 440.00, 587.33), 340, 0.60, 0.30)
        ChessSoundEffect.GAME_END -> synthHarmonicChord(doubleArrayOf(261.63, 329.63, 392.00), 360, 0.62, 0.30)
        ChessSoundEffect.GAME_END_WIN -> synthWinCadence(doubleArrayOf(293.66, 369.99, 440.00, 587.33), 0.30)
        ChessSoundEffect.GAME_END_DRAW -> synthHarmonicChord(doubleArrayOf(293.66, 349.23, 440.00), 320, 0.54, 0.26)
        ChessSoundEffect.ILLEGAL_MOVE -> mixWithOffset(
            synthStoneImpact(46, 0.72, 0.50, 0.50, 701),
            synthStoneImpact(52, 0.62, 0.44, 0.40, 719),
            48
        )
    }

    private fun synthStoneImpact(durationMs: Int, pitchMult: Double, gain: Double, brightness: Double, seed: Int): DoubleArray {
        val modes = listOf(
            Mode(215.0 * pitchMult, 196.0 * pitchMult, 64.0, 0.36, 0.0),
            Mode(685.0 * pitchMult, 665.0 * pitchMult, 88.0, 0.42, 0.5),
            Mode(1390.0 * pitchMult, 1365.0 * pitchMult, 128.0, 0.38 * brightness, 1.3),
            Mode(2540.0 * pitchMult, 2505.0 * pitchMult, 195.0, 0.30 * brightness, 0.2),
            Mode(3920.0 * pitchMult, 3870.0 * pitchMult, 290.0, 0.17 * brightness, 1.9)
        )
        return runModalImpact(
            durationMs = durationMs,
            modes = modes,
            attackSec = 0.0004,
            lpHz = 520.0,
            lpDecay = 170.0,
            lpAmp = 0.22,
            bpHz = 3150.0 * pitchMult,
            bpQ = 2.2,
            bpDecay = 520.0,
            bpAmp = 0.78 * brightness,
            gain = gain,
            seed = seed
        )
    }

    // ============================================== 3. TOURNAMENT CLASSIC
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

    // ================================================== 4. OBSIDIAN GLASS
    // Clean, crystalline tap with subtle translucent shimmer resonance

    private fun synthesizeForGlass(effect: ChessSoundEffect, variant: Int): DoubleArray = when (effect) {
        ChessSoundEffect.MOVE -> {
            val pitch = pitchVariant(variant)
            val sheen = crispVariant(variant)
            addSubtleRoomTail(synthGlassImpact(96, pitch, 0.78, sheen, 1009 + variant * 23), 42, 0.22)
        }
        ChessSoundEffect.CAPTURE -> {
            val chimeClink = synthGlassImpact(68, 1.48, 0.74, 1.38, 1021)
            val crystalDrop = synthGlassImpact(118, 0.89, 0.88, 1.15, 1033)
            addSubtleRoomTail(mixWithOffset(chimeClink, crystalDrop, 17), 48, 0.24)
        }
        ChessSoundEffect.CASTLE -> {
            val king = synthGlassImpact(86, 0.92, 0.74, 0.96, 1049)
            val rook = synthGlassImpact(98, 1.12, 0.84, 1.16, 1061)
            addSubtleRoomTail(mixWithOffset(king, rook, 94), 44, 0.22)
        }
        ChessSoundEffect.CHECK -> layerCheckOvertone(
            synthGlassImpact(92, 1.08, 0.76, 1.18, 1069),
            doubleArrayOf(1046.50, 1567.98, 2093.00), 250, 13.5, 0.28
        )
        ChessSoundEffect.PROMOTE -> synthPromoteArpeggio(
            synthGlassImpact(84, 1.06, 0.70, 1.10, 1087),
            doubleArrayOf(659.25, 880.00, 1046.50, 1318.51), brightness = 0.42, decay = 11.5
        )
        ChessSoundEffect.GAME_START -> synthHarmonicChord(doubleArrayOf(392.00, 493.88, 587.33, 783.99), 360, 0.56, 0.38)
        ChessSoundEffect.GAME_END -> synthHarmonicChord(doubleArrayOf(329.63, 440.00, 523.25), 370, 0.56, 0.38)
        ChessSoundEffect.GAME_END_WIN -> synthWinCadence(doubleArrayOf(392.00, 493.88, 587.33, 783.99), 0.38)
        ChessSoundEffect.GAME_END_DRAW -> synthHarmonicChord(doubleArrayOf(349.23, 440.00, 523.25), 340, 0.50, 0.34)
        ChessSoundEffect.ILLEGAL_MOVE -> mixWithOffset(
            synthGlassImpact(50, 0.74, 0.46, 0.48, 1097),
            synthGlassImpact(56, 0.64, 0.42, 0.38, 1109),
            50
        )
    }

    private fun synthGlassImpact(durationMs: Int, pitchMult: Double, gain: Double, sheen: Double, seed: Int): DoubleArray {
        // Tempered glass high-Q crystalline harmonic shimmer + grounded low-mid base cushion
        val modes = listOf(
            Mode(235.0 * pitchMult, 224.0 * pitchMult, 72.0, 0.28, 0.0),
            Mode(1140.0 * pitchMult, 1136.0 * pitchMult, 66.0, 0.38, 0.3),
            Mode(2285.0 * pitchMult, 2280.0 * pitchMult, 82.0, 0.34 * sheen, 1.2),
            Mode(3510.0 * pitchMult, 3502.0 * pitchMult, 118.0, 0.22 * sheen, 2.1),
            Mode(4920.0 * pitchMult, 4910.0 * pitchMult, 175.0, 0.12 * sheen, 0.7)
        )
        return runModalImpact(
            durationMs = durationMs,
            modes = modes,
            attackSec = 0.0003,
            lpHz = 440.0,
            lpDecay = 185.0,
            lpAmp = 0.16,
            bpHz = 4150.0 * pitchMult,
            bpQ = 3.2,
            bpDecay = 620.0,
            bpAmp = 0.64 * sheen,
            gain = gain,
            seed = seed
        )
    }

    // =================================================== 5. GILDED METAL
    // Heavy, refined solid-brass / brushed-steel metallic clink

    private fun synthesizeForMetal(effect: ChessSoundEffect, variant: Int): DoubleArray = when (effect) {
        ChessSoundEffect.MOVE -> {
            val pitch = pitchVariant(variant)
            val luster = crispVariant(variant)
            addSubtleRoomTail(synthMetalImpact(105, pitch, 0.84, luster, 1201 + variant * 29), 40, 0.20)
        }
        ChessSoundEffect.CAPTURE -> {
            val brassClink = synthMetalImpact(74, 1.44, 0.78, 1.36, 1217)
            val heavyPlant = synthMetalImpact(126, 0.82, 0.94, 1.12, 1231)
            val out = mixWithOffset(brassClink, heavyPlant, 17)
            addSubPunch(out, 78, 118.0, 32.0, 0.26)
            addSubtleRoomTail(out, 46, 0.22)
        }
        ChessSoundEffect.CASTLE -> {
            val king = synthMetalImpact(92, 0.89, 0.80, 0.95, 1249)
            val rook = synthMetalImpact(106, 1.11, 0.88, 1.15, 1259)
            addSubtleRoomTail(mixWithOffset(king, rook, 98), 42, 0.20)
        }
        ChessSoundEffect.CHECK -> layerCheckOvertone(
            synthMetalImpact(98, 1.07, 0.82, 1.20, 1277),
            doubleArrayOf(740.00, 1108.73, 1479.98), 245, 13.0, 0.34
        )
        ChessSoundEffect.PROMOTE -> synthPromoteArpeggio(
            synthMetalImpact(88, 1.04, 0.76, 1.08, 1289),
            doubleArrayOf(523.25, 659.25, 783.99, 1046.50), brightness = 0.38, decay = 11.8
        )
        ChessSoundEffect.GAME_START -> synthHarmonicChord(doubleArrayOf(220.00, 277.18, 329.63, 440.00), 360, 0.62, 0.34)
        ChessSoundEffect.GAME_END -> synthHarmonicChord(doubleArrayOf(246.94, 311.13, 369.99), 370, 0.62, 0.34)
        ChessSoundEffect.GAME_END_WIN -> synthWinCadence(doubleArrayOf(220.00, 277.18, 329.63, 440.00), 0.34)
        ChessSoundEffect.GAME_END_DRAW -> synthHarmonicChord(doubleArrayOf(246.94, 293.66, 369.99), 340, 0.54, 0.30)
        ChessSoundEffect.ILLEGAL_MOVE -> mixWithOffset(
            synthMetalImpact(56, 0.70, 0.50, 0.45, 1301),
            synthMetalImpact(60, 0.62, 0.45, 0.36, 1319),
            52
        )
    }

    private fun synthMetalImpact(durationMs: Int, pitchMult: Double, gain: Double, luster: Double, seed: Int): DoubleArray {
        // Forged brass weight (deep solid core + refined inharmonic bell-like partials)
        val modes = listOf(
            Mode(175.0 * pitchMult, 162.0 * pitchMult, 52.0, 0.46, 0.0),
            Mode(895.0 * pitchMult, 888.0 * pitchMult, 58.0, 0.36, 0.8),
            Mode(1740.0 * pitchMult, 1732.0 * pitchMult, 74.0, 0.30 * luster, 1.5),
            Mode(2960.0 * pitchMult, 2950.0 * pitchMult, 105.0, 0.22 * luster, 0.4),
            Mode(4580.0 * pitchMult, 4565.0 * pitchMult, 165.0, 0.14 * luster, 2.3)
        )
        return runModalImpact(
            durationMs = durationMs,
            modes = modes,
            attackSec = 0.00035,
            lpHz = 480.0,
            lpDecay = 155.0,
            lpAmp = 0.24,
            bpHz = 3450.0 * pitchMult,
            bpQ = 2.8,
            bpDecay = 540.0,
            bpAmp = 0.58 * luster,
            gain = gain,
            seed = seed
        )
    }

    // ================================================== 6. MINIMALIST ZEN
    // Soft, muted hollow bamboo & warm wool felt acoustic taps

    private fun synthesizeForZen(effect: ChessSoundEffect, variant: Int): DoubleArray = when (effect) {
        ChessSoundEffect.MOVE -> {
            val pitch = pitchVariant(variant)
            val warmth = crispVariant(variant)
            addSubtleRoomTail(synthZenImpact(88, pitch, 0.80, warmth, 1409 + variant * 17), 36, 0.18)
        }
        ChessSoundEffect.CAPTURE -> {
            val softTap = synthZenImpact(58, 1.32, 0.66, 1.15, 1423)
            val warmBody = synthZenImpact(104, 0.88, 0.86, 1.00, 1439)
            addSubtleRoomTail(mixWithOffset(softTap, warmBody, 18), 44, 0.20)
        }
        ChessSoundEffect.CASTLE -> {
            val king = synthZenImpact(78, 0.93, 0.74, 0.92, 1451)
            val rook = synthZenImpact(88, 1.09, 0.80, 1.05, 1471)
            addSubtleRoomTail(mixWithOffset(king, rook, 105), 40, 0.18)
        }
        ChessSoundEffect.CHECK -> layerCheckOvertone(
            synthZenImpact(84, 1.05, 0.76, 1.05, 1481),
            doubleArrayOf(523.25, 783.99, 1046.50), 240, 14.0, 0.26
        )
        ChessSoundEffect.PROMOTE -> synthPromoteArpeggio(
            synthZenImpact(76, 1.04, 0.68, 1.00, 1489),
            doubleArrayOf(440.00, 523.25, 659.25, 880.00), brightness = 0.12, decay = 13.5
        )
        ChessSoundEffect.GAME_START -> synthHarmonicChord(doubleArrayOf(261.63, 293.66, 392.00, 523.25), 360, 0.52, 0.10)
        ChessSoundEffect.GAME_END -> synthHarmonicChord(doubleArrayOf(220.00, 293.66, 392.00), 380, 0.54, 0.10)
        ChessSoundEffect.GAME_END_WIN -> synthWinCadence(doubleArrayOf(261.63, 329.63, 392.00, 523.25), 0.10)
        ChessSoundEffect.GAME_END_DRAW -> synthHarmonicChord(doubleArrayOf(220.00, 261.63, 329.63), 340, 0.48, 0.10)
        ChessSoundEffect.ILLEGAL_MOVE -> mixWithOffset(
            synthZenImpact(50, 0.78, 0.46, 0.50, 1499),
            synthZenImpact(56, 0.68, 0.40, 0.40, 1511),
            56
        )
    }

    private fun synthZenImpact(durationMs: Int, pitchMult: Double, gain: Double, warmth: Double, seed: Int): DoubleArray {
        // Gentle rounded-attack hollow bamboo resonance + soft wool felt brush (zero harsh highs)
        val modes = listOf(
            Mode(295.0 * pitchMult, 276.0 * pitchMult, 46.0, 0.58, 0.0),
            Mode(585.0 * pitchMult, 565.0 * pitchMult, 68.0, 0.34, 0.4),
            Mode(960.0 * pitchMult, 935.0 * pitchMult, 120.0, 0.14 * warmth, 1.2)
        )
        return runModalImpact(
            durationMs = durationMs,
            modes = modes,
            attackSec = 0.0026,
            lpHz = 560.0 * pitchMult,
            lpDecay = 125.0,
            lpAmp = 0.34,
            bpHz = 880.0 * pitchMult,
            bpQ = 1.4,
            bpDecay = 290.0,
            bpAmp = 0.14 * warmth,
            gain = gain,
            seed = seed
        )
    }

    // ============================================== 7. MECHANICAL TACTILE
    // Sharp, satisfying custom tactile switch clicks + thocky PBT bottom-out

    private fun synthesizeForMechanical(effect: ChessSoundEffect, variant: Int): DoubleArray = when (effect) {
        ChessSoundEffect.MOVE -> {
            val pitch = pitchVariant(variant)
            val snap = crispVariant(variant)
            addSubtleRoomTail(synthMechanicalImpact(56, pitch, 0.88, snap, 1601 + variant * 23), 16, 0.08)
        }
        ChessSoundEffect.CAPTURE -> {
            val switchClick = synthMechanicalImpact(36, 1.38, 0.80, 1.45, 1613)
            val thockDown = synthMechanicalImpact(68, 0.86, 0.96, 1.25, 1627)
            val out = mixWithOffset(switchClick, thockDown, 13)
            addSubPunch(out, 46, 148.0, 48.0, 0.22)
            addSubtleRoomTail(out, 18, 0.10)
        }
        ChessSoundEffect.CASTLE -> {
            val king = synthMechanicalImpact(52, 0.94, 0.84, 1.0, 1637)
            val rook = synthMechanicalImpact(58, 1.12, 0.90, 1.2, 1657)
            addSubtleRoomTail(mixWithOffset(king, rook, 78), 18, 0.09)
        }
        ChessSoundEffect.CHECK -> layerCheckOvertone(
            synthMechanicalImpact(60, 1.12, 0.86, 1.28, 1667),
            doubleArrayOf(783.99, 1174.66, 1567.98), 190, 21.0, 0.30
        )
        ChessSoundEffect.PROMOTE -> synthPromoteArpeggio(
            synthMechanicalImpact(56, 1.08, 0.80, 1.18, 1693),
            doubleArrayOf(587.33, 783.99, 987.77, 1174.66), brightness = 0.32, decay = 19.0
        )
        ChessSoundEffect.GAME_START -> synthHarmonicChord(doubleArrayOf(293.66, 369.99, 440.00), 260, 0.60, 0.28)
        ChessSoundEffect.GAME_END -> synthHarmonicChord(doubleArrayOf(261.63, 329.63, 392.00), 290, 0.60, 0.28)
        ChessSoundEffect.GAME_END_WIN -> synthWinCadence(doubleArrayOf(293.66, 369.99, 440.00, 587.33), 0.28)
        ChessSoundEffect.GAME_END_DRAW -> synthHarmonicChord(doubleArrayOf(293.66, 349.23, 440.00), 270, 0.54, 0.24)
        ChessSoundEffect.ILLEGAL_MOVE -> mixWithOffset(
            synthMechanicalImpact(36, 0.72, 0.56, 0.70, 1709),
            synthMechanicalImpact(40, 0.62, 0.50, 0.55, 1721),
            42
        )
    }

    private fun synthMechanicalImpact(durationMs: Int, pitchMult: Double, gain: Double, snap: Double, seed: Int): DoubleArray {
        // Ultra-fast tactile leaf actuation snap + dense thocky PBT bottom-out housing
        val modes = listOf(
            Mode(248.0 * pitchMult, 198.0 * pitchMult, 88.0, 0.52, 0.0),
            Mode(580.0 * pitchMult, 540.0 * pitchMult, 128.0, 0.36, 0.5),
            Mode(2150.0 * pitchMult, 2090.0 * pitchMult, 310.0, 0.28 * snap, 1.1),
            Mode(4450.0 * pitchMult, 4380.0 * pitchMult, 520.0, 0.24 * snap, 0.2)
        )
        return runModalImpact(
            durationMs = durationMs,
            modes = modes,
            attackSec = 0.00022,
            lpHz = 640.0,
            lpDecay = 190.0,
            lpAmp = 0.26,
            bpHz = 4100.0 * pitchMult,
            bpQ = 2.6,
            bpDecay = 720.0,
            bpAmp = 0.92 * snap,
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
