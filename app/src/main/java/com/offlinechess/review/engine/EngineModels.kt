package com.offlinechess.review.engine

import com.offlinechess.review.chess.PieceColor

data class WdlProbabilities(
    val winPerMille: Int,
    val drawPerMille: Int,
    val lossPerMille: Int
) {
    fun expectedPointsForSideToMove(): Double =
        (winPerMille + 0.5 * drawPerMille) / 1000.0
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
        val cp = scoreCpWhite ?: return "0.0"
        val pawns = cp / 100.0
        val sign = if (cp > 0) "+" else ""
        return "$sign${"%.2f".format(pawns)}"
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
