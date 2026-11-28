package com.offlinechess.review.pgn

import com.offlinechess.review.chess.ChessMove
import com.offlinechess.review.chess.ChessPosition

data class PgnMoveNode(
    val ply: Int,
    val moveNumber: Int,
    val isWhiteMove: Boolean,
    val san: String,
    val uci: String,
    val move: ChessMove,
    val fenBefore: String,
    val fenAfter: String,
    val nags: List<Int> = emptyList(),
    val comment: String? = null,
    val clockText: String? = null,
    val pgnEvalText: String? = null,
    val variations: List<List<PgnMoveNode>> = emptyList()
)

data class ParsedPgnGame(
    val tags: Map<String, String>,
    val initialFen: String,
    val mainline: List<PgnMoveNode>,
    val result: String,
    val warnings: List<String> = emptyList()
) {
    val event: String get() = tags["Event"]?.takeIf { it != "?" } ?: "Imported Game"
    val site: String get() = tags["Site"]?.takeIf { it != "?" } ?: "Offline"
    val date: String get() = tags["Date"]?.takeIf { it != "????.??.??" } ?: ""
    val white: String get() = tags["White"]?.takeIf { it != "?" } ?: "White"
    val black: String get() = tags["Black"]?.takeIf { it != "?" } ?: "Black"
    val whiteElo: String? get() = tags["WhiteElo"]?.takeIf { it.isNotBlank() && it != "?" }
    val blackElo: String? get() = tags["BlackElo"]?.takeIf { it.isNotBlank() && it != "?" }
    val eco: String? get() = tags["ECO"]?.takeIf { it.isNotBlank() && it != "?" }
    val opening: String? get() = tags["Opening"]?.takeIf { it.isNotBlank() && it != "?" }

    fun positionAtPly(ply: Int): ChessPosition {
        if (ply <= 0 || mainline.isEmpty()) return ChessPosition.fromFen(initialFen)
        val clamped = ply.coerceAtMost(mainline.size)
        return ChessPosition.fromFen(mainline[clamped - 1].fenAfter)
    }
}
