package com.offlinechess.review.engine

import com.offlinechess.review.chess.PieceColor
import java.util.Locale

data class EngineConfig(
    val threads: Int = defaultThreads(),
    val hashMb: Int = 64,
    val multiPv: Int = 2,
    val infiniteLiveAnalysis: Boolean = false,
    val limitStrength: Boolean = false,
    val uciElo: Int = 1800
) {
    fun normalized(): EngineConfig = copy(
        threads = threads.coerceIn(MIN_THREADS, maxAvailableThreads()),
        hashMb = hashMb.coerceIn(MIN_HASH_MB, MAX_HASH_MB),
        multiPv = multiPv.coerceIn(MIN_MULTI_PV, MAX_MULTI_PV),
        uciElo = uciElo.coerceIn(MIN_UCI_ELO, MAX_UCI_ELO)
    )

    companion object {
        const val MIN_THREADS = 1
        const val MAX_THREADS = 8
        const val MIN_HASH_MB = 16
        const val MAX_HASH_MB = 256
        const val MIN_MULTI_PV = 1
        const val MAX_MULTI_PV = 3
        const val MIN_UCI_ELO = 1320
        const val MAX_UCI_ELO = 3190

        fun maxAvailableThreads(): Int =
            Runtime.getRuntime().availableProcessors().coerceIn(MIN_THREADS, MAX_THREADS)

        fun defaultThreads(): Int =
            (Runtime.getRuntime().availableProcessors() / 2).coerceIn(1, 2)
    }
}

data class WdlProbabilities(
    val winPerMille: Int,
    val drawPerMille: Int,
    val lossPerMille: Int
) {
    fun expectedPointsForSideToMove(): Double =
        (winPerMille + 0.5 * drawPerMille) / 1000.0

    /**
     * Computes expected points in [0.0, 1.0] for [perspective], assuming this WDL instance
     * is normalized to White's perspective (as produced by [UciProtocolParser.parseInfoLine]).
     */
    fun expectedPointsFor(perspective: PieceColor): Double {
        val total = (winPerMille + drawPerMille + lossPerMille).coerceAtLeast(1)
        val whiteEp = (winPerMille + 0.5 * drawPerMille) / total.toDouble()
        return (if (perspective == PieceColor.WHITE) whiteEp else 1.0 - whiteEp).coerceIn(0.0, 1.0)
    }
}

data class EngineLine(
    val multiPvIndex: Int,
    val depth: Int,
    val selDepth: Int,
    val scoreCpWhite: Int?,
    val mateWhite: Int?,
    val wdlWhite: WdlProbabilities?,
    val pvUci: List<String>,
    val nodes: Long = 0L,
    val nps: Long = 0L
) {
    val bestMoveUci: String? get() = pvUci.firstOrNull()

    fun scoreCpFor(color: PieceColor): Int? =
        scoreCpWhite?.let { if (color == PieceColor.WHITE) it else -it }

    fun mateFor(color: PieceColor): Int? =
        mateWhite?.let { if (color == PieceColor.WHITE) it else -it }

    fun formatScore(): String {
        mateWhite?.let { m ->
            return if (m > 0) "M$m" else "-M${kotlin.math.abs(m)}"
        }
        val cp = scoreCpWhite ?: return "0.00"
        val pawns = cp / 100.0
        val sign = if (cp > 0) "+" else ""
        return "$sign${String.format(Locale.US, "%.2f", pawns)}"
    }
}

data class PositionEvaluation(
    val fen: String,
    val depth: Int = 0,
    val lines: List<EngineLine> = emptyList(),
    val bestMoveUci: String? = null,
    val isSearching: Boolean = false,
    val engineName: String = "Stockfish"
) {
    val topLine: EngineLine? get() = lines.firstOrNull()
    val secondLine: EngineLine? get() = lines.getOrNull(1)
    val scoreCpWhite: Int? get() = topLine?.scoreCpWhite
    val mateWhite: Int? get() = topLine?.mateWhite
}

sealed interface EngineAvailability {
    data class Available(
        val binaryPath: String,
        val abi: String,
        val engineName: String
    ) : EngineAvailability

    data class Unavailable(
        val reason: String,
        val deviceAbis: List<String>
    ) : EngineAvailability
}
