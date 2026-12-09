package com.offlinechess.review.engine

import com.offlinechess.review.chess.CastlingRights
import com.offlinechess.review.chess.ChessMove
import com.offlinechess.review.chess.ChessPosition
import com.offlinechess.review.chess.Piece
import com.offlinechess.review.chess.PieceColor
import com.offlinechess.review.chess.PieceType
import com.offlinechess.review.chess.Square
import kotlin.math.abs

data class ValidatedPosition(
    val canonicalFen: String,
    val position: ChessPosition
)

/**
 * Strict FEN, position, and UCI command validator tailored for Stockfish 19's strict
 * position integrity checks. Ensures malformed FENs, phantom castling rights, invalid
 * en-passant targets, adjacent kings, or control characters never reach the Stockfish 19
 * stdin pipe and terminate the engine process.
 */
object StockfishUciGuard {

    private val UCI_MOVE_REGEX = Regex("^[a-h][1-8][a-h][1-8][qrbn]?$")

    fun isValidUciMoveSyntax(uci: String?): Boolean =
        uci != null && UCI_MOVE_REGEX.matches(uci.trim())

    fun sanitizeUciCommand(cmd: String): String? {
        val trimmed = cmd.trim()
        if (trimmed.isEmpty()) return null
        for (ch in trimmed) {
            if (ch == '\n' || ch == '\r' || ch.code < 0x20 || ch.code > 0x7E) {
                return null
            }
        }
        return trimmed
    }

    /**
     * Strictly validates and canonicalizes [rawFen] for Stockfish 19.
     * Returns null if the position violates fundamental chess legality invariants.
     */
    fun sanitizeAndValidateFen(rawFen: String): ValidatedPosition? {
        val clean = sanitizeUciCommand(rawFen) ?: return null
        val parts = clean.split(Regex("\\s+"))
        if (parts.size < 4 || parts.size > 6) return null

        val placement = parts[0]
        val turnToken = parts[1]
        val castlingToken = parts[2]
        val epToken = parts[3]
        val halfMove = (parts.getOrNull(4)?.toIntOrNull() ?: 0).coerceIn(0, 200)
        val fullMove = (parts.getOrNull(5)?.toIntOrNull() ?: 1).coerceIn(1, 9999)

        if (turnToken != "w" && turnToken != "b") return null
        val sideToMove = if (turnToken == "w") PieceColor.WHITE else PieceColor.BLACK

        val ranks = placement.split('/')
        if (ranks.size != 8) return null

        val board = arrayOfNulls<Piece>(64)
        var whiteKingSq = -1
        var blackKingSq = -1
        var whiteKingCount = 0
        var blackKingCount = 0

        for (fenRankIdx in 0..7) {
            val rank = 7 - fenRankIdx
            var file = 0
            for (ch in ranks[fenRankIdx]) {
                if (ch in '1'..'8') {
                    file += ch - '0'
                } else {
                    val piece = Piece.fromFenChar(ch) ?: return null
                    if (file !in 0..7) return null
                    if (piece.type == PieceType.PAWN && (rank == 0 || rank == 7)) return null
                    val sq = Square.of(file, rank)
                    board[sq] = piece
                    if (piece.type == PieceType.KING) {
                        if (piece.color == PieceColor.WHITE) {
                            whiteKingCount++
                            whiteKingSq = sq
                        } else {
                            blackKingCount++
                            blackKingSq = sq
                        }
                    }
                    file++
                }
            }
            if (file != 8) return null
        }

        // Strict king legality: exactly 1 king per side, never adjacent
        if (whiteKingCount != 1 || blackKingCount != 1) return null
        if (abs(Square.fileOf(whiteKingSq) - Square.fileOf(blackKingSq)) <= 1 &&
            abs(Square.rankOf(whiteKingSq) - Square.rankOf(blackKingSq)) <= 1
        ) {
            return null
        }

        // Sanitize castling rights strictly against actual King/Rook home squares
        val reqCastling = CastlingRights.fromFen(castlingToken)
        val wK = board[Square.E1] == Piece(PieceColor.WHITE, PieceType.KING)
        val bK = board[Square.E8] == Piece(PieceColor.BLACK, PieceType.KING)
        val safeCastling = CastlingRights(
            whiteKingSide = reqCastling.whiteKingSide && wK && board[Square.H1] == Piece(PieceColor.WHITE, PieceType.ROOK),
            whiteQueenSide = reqCastling.whiteQueenSide && wK && board[Square.A1] == Piece(PieceColor.WHITE, PieceType.ROOK),
            blackKingSide = reqCastling.blackKingSide && bK && board[Square.H8] == Piece(PieceColor.BLACK, PieceType.ROOK),
            blackQueenSide = reqCastling.blackQueenSide && bK && board[Square.A8] == Piece(PieceColor.BLACK, PieceType.ROOK)
        )

        // Sanitize en passant square strictly: valid target rank, empty path, double-pushed opponent pawn present
        val safeEpSq: Int? = if (epToken == "-") {
            null
        } else {
            val candidate = Square.fromAlgebraic(epToken)
            if (candidate == null) {
                null
            } else {
                val epFile = Square.fileOf(candidate)
                val epRank = Square.rankOf(candidate)
                val expectedEpRank = if (sideToMove == PieceColor.WHITE) 5 else 2
                val originRank = if (sideToMove == PieceColor.WHITE) 6 else 1
                val pushedPawnRank = if (sideToMove == PieceColor.WHITE) 4 else 3
                val opp = sideToMove.opposite()
                val pushedPawn = board[Square.of(epFile, pushedPawnRank)]
                val pathValid = epRank == expectedEpRank &&
                    board[candidate] == null &&
                    board[Square.of(epFile, originRank)] == null &&
                    pushedPawn == Piece(opp, PieceType.PAWN)
                if (pathValid) candidate else null
            }
        }

        val epStr = safeEpSq?.let { Square.toAlgebraic(it) } ?: "-"
        val candidateFen = "$placement $turnToken ${safeCastling.toFenString()} $epStr $halfMove $fullMove"

        val pos = try {
            ChessPosition.fromFen(candidateFen)
        } catch (_: Exception) {
            return null
        }

        // Stockfish 19 strictly rejects positions where the side NOT to move is already in check
        if (pos.isInCheck(sideToMove.opposite())) return null

        // If an ep square was kept, verify at least one legal ep capture exists (otherwise canonicalize to "-")
        val finalFen = if (safeEpSq != null && pos.legalMoves().none { it.isEnPassant }) {
            "$placement $turnToken ${safeCastling.toFenString()} - $halfMove $fullMove"
        } else {
            candidateFen
        }
        val finalPos = if (finalFen == candidateFen) pos else ChessPosition.fromFen(finalFen)

        return ValidatedPosition(canonicalFen = finalFen, position = finalPos)
    }

    /**
     * Builds a safe UCI `position` command. When [initialFen] and [historyUciMoves] legally
     * replay to the exact board state of [targetFen], emits `position fen <init> moves ...`
     * so Stockfish accurately tracks twofold/threefold repetitions and 50-move history.
     * Falls back cleanly to `position fen <canonicalTargetFen>` otherwise.
     */
    fun buildPositionCommand(
        targetFen: String,
        initialFen: String? = null,
        historyUciMoves: List<String> = emptyList()
    ): Pair<ValidatedPosition, String>? {
        val validatedTarget = sanitizeAndValidateFen(targetFen) ?: return null
        if (initialFen.isNullOrBlank() || historyUciMoves.isEmpty()) {
            return validatedTarget to "position fen ${validatedTarget.canonicalFen}"
        }
        val validatedInit = sanitizeAndValidateFen(initialFen)
            ?: return validatedTarget to "position fen ${validatedTarget.canonicalFen}"

        var cur = validatedInit.position
        val cleanMoves = ArrayList<String>(historyUciMoves.size)
        for (rawMove in historyUciMoves) {
            val uci = rawMove.trim().lowercase()
            if (!isValidUciMoveSyntax(uci)) {
                return validatedTarget to "position fen ${validatedTarget.canonicalFen}"
            }
            val parsed = cur.uciToMove(uci)
                ?: return validatedTarget to "position fen ${validatedTarget.canonicalFen}"
            cur = cur.applyMove(parsed)
            cleanMoves += uci
        }

        val matchesTarget = cur.placementKey() == validatedTarget.position.placementKey() &&
            cur.sideToMove == validatedTarget.position.sideToMove &&
            cur.castlingRights == validatedTarget.position.castlingRights
        if (!matchesTarget) {
            return validatedTarget to "position fen ${validatedTarget.canonicalFen}"
        }

        val cmd = "position fen ${validatedInit.canonicalFen} moves ${cleanMoves.joinToString(" ")}"
        val safeCmd = sanitizeUciCommand(cmd) ?: "position fen ${validatedTarget.canonicalFen}"
        return validatedTarget to safeCmd
    }

    /**
     * Safely simulates a Stockfish PV UCI sequence on [startPos], halting cleanly at the first
     * illegal or malformed token so PV analysis never throws.
     */
    fun simulateValidPv(
        startPos: ChessPosition,
        pvUci: List<String>,
        maxPlies: Int = 6
    ): List<Pair<ChessMove, ChessPosition>> {
        val result = mutableListOf<Pair<ChessMove, ChessPosition>>()
        var cur = startPos
        for (token in pvUci) {
            if (result.size >= maxPlies) break
            if (!isValidUciMoveSyntax(token)) break
            val move = cur.uciToMove(token) ?: break
            cur = cur.applyMove(move)
            result += move to cur
        }
        return result
    }
}
