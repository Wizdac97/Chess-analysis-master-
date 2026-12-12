package com.offlinechess.review.vision

import com.offlinechess.review.chess.CastlingRights
import com.offlinechess.review.chess.ChessPosition
import com.offlinechess.review.chess.Piece
import com.offlinechess.review.chess.PieceColor
import com.offlinechess.review.chess.PieceType
import com.offlinechess.review.chess.Square
import kotlin.math.abs

data class PositionValidationResult(
    val isValid: Boolean,
    val errors: List<String>,
    val fen: String?
)

/**
 * Builds canonical FEN strings from edited 8x8 boards, auto-infers castling rights
 * from King/Rook starting squares, and validates chess legality invariants prior
 * to opening Stockfish analysis.
 */
object FenPositionValidator {

    fun inferCastlingRights(board: Array<Piece?>): CastlingRights {
        val wK = board[Square.E1] == Piece(PieceColor.WHITE, PieceType.KING)
        val bK = board[Square.E8] == Piece(PieceColor.BLACK, PieceType.KING)
        return CastlingRights(
            whiteKingSide = wK && board[Square.H1] == Piece(PieceColor.WHITE, PieceType.ROOK),
            whiteQueenSide = wK && board[Square.A1] == Piece(PieceColor.WHITE, PieceType.ROOK),
            blackKingSide = bK && board[Square.H8] == Piece(PieceColor.BLACK, PieceType.ROOK),
            blackQueenSide = bK && board[Square.A8] == Piece(PieceColor.BLACK, PieceType.ROOK)
        )
    }

    fun sanitizeCastlingRights(board: Array<Piece?>, requested: CastlingRights): CastlingRights {
        val available = inferCastlingRights(board)
        return CastlingRights(
            whiteKingSide = requested.whiteKingSide && available.whiteKingSide,
            whiteQueenSide = requested.whiteQueenSide && available.whiteQueenSide,
            blackKingSide = requested.blackKingSide && available.blackKingSide,
            blackQueenSide = requested.blackQueenSide && available.blackQueenSide
        )
    }

    fun buildFen(
        board: Array<Piece?>,
        sideToMove: PieceColor,
        castlingRights: CastlingRights
    ): String {
        val placement = StringBuilder()
        for (rank in 7 downTo 0) {
            var emptyRun = 0
            for (file in 0..7) {
                val piece = board[Square.of(file, rank)]
                if (piece == null) {
                    emptyRun++
                } else {
                    if (emptyRun > 0) {
                        placement.append(emptyRun)
                        emptyRun = 0
                    }
                    placement.append(piece.toFenChar())
                }
            }
            if (emptyRun > 0) placement.append(emptyRun)
            if (rank > 0) placement.append('/')
        }

        val sanitizedCastling = sanitizeCastlingRights(board, castlingRights)
        val turn = if (sideToMove == PieceColor.WHITE) "w" else "b"
        return "$placement $turn ${sanitizedCastling.toFenString()} - 0 1"
    }

    fun validate(
        board: Array<Piece?>,
        sideToMove: PieceColor,
        castlingRights: CastlingRights
    ): PositionValidationResult {
        val errors = mutableListOf<String>()

        var whiteKings = 0
        var blackKings = 0
        var whiteKingSq = -1
        var blackKingSq = -1
        var pawnOnEndRank = false

        for (sq in 0..63) {
            val piece = board[sq] ?: continue
            if (piece.type == PieceType.KING) {
                if (piece.color == PieceColor.WHITE) {
                    whiteKings++
                    whiteKingSq = sq
                } else {
                    blackKings++
                    blackKingSq = sq
                }
            }
            if (piece.type == PieceType.PAWN) {
                val rank = Square.rankOf(sq)
                if (rank == 0 || rank == 7) {
                    pawnOnEndRank = true
                }
            }
        }

        when {
            whiteKings == 0 -> errors += "Position must contain 1 White King."
            whiteKings > 1 -> errors += "Position cannot contain $whiteKings White Kings."
        }
        when {
            blackKings == 0 -> errors += "Position must contain 1 Black King."
            blackKings > 1 -> errors += "Position cannot contain $blackKings Black Kings."
        }
        if (pawnOnEndRank) {
            errors += "Pawns cannot remain on the 1st or 8th rank."
        }

        val candidateFen = buildFen(board, sideToMove, castlingRights)
        if (errors.isEmpty()) {
            val kingsAdjacent = whiteKingSq >= 0 &&
                blackKingSq >= 0 &&
                abs(Square.fileOf(whiteKingSq) - Square.fileOf(blackKingSq)) <= 1 &&
                abs(Square.rankOf(whiteKingSq) - Square.rankOf(blackKingSq)) <= 1
            if (kingsAdjacent) {
                errors += "Kings cannot be adjacent."
            } else {
                try {
                    val pos = ChessPosition.fromFen(candidateFen)
                    val opponent = sideToMove.opposite()
                    if (pos.isInCheck(opponent)) {
                        val oppName = if (opponent == PieceColor.WHITE) "White" else "Black"
                        val moverName = if (sideToMove == PieceColor.WHITE) "White" else "Black"
                        errors += "$oppName King is already in check on $moverName's turn."
                    }
                } catch (e: Exception) {
                    errors += "Invalid position: ${e.message ?: "unparseable FEN"}"
                }
            }
        }

        return PositionValidationResult(
            isValid = errors.isEmpty(),
            errors = errors,
            fen = if (errors.isEmpty()) candidateFen else null
        )
    }
}
