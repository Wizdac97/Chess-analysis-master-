package com.offlinechess.review.analysis

import com.offlinechess.review.chess.ChessMove
import com.offlinechess.review.chess.ChessPosition
import com.offlinechess.review.chess.Piece
import com.offlinechess.review.chess.PieceColor
import com.offlinechess.review.chess.PieceType
import com.offlinechess.review.chess.Square
import com.offlinechess.review.engine.PositionEvaluation
import kotlin.math.abs

/**
 * Generates clear, concrete, board-grounded Chess.com-style explanations telling
 * WHY a move is good, best, brilliant, book, inaccurate, a mistake, a miss, or a blunder.
 * Every reason derives strictly from verified board geometry and Stockfish lines.
 */
object MoveReasoner {

    fun explain(
        positionBefore: ChessPosition,
        positionAfter: ChessPosition,
        move: ChessMove,
        san: String,
        classification: MoveClassification,
        evalBefore: PositionEvaluation?,
        evalAfter: PositionEvaluation?,
        bestMove: ChessMove?,
        bestSan: String?,
        playedBest: Boolean,
        sacrificeCp: Int,
        cpWhiteAfter: Int?,
        mateWhiteAfter: Int?,
        epLoss: Double
    ): String {
        val mover = positionBefore.sideToMove
        val legalAfter = positionAfter.legalMoves()
        val isCheckmateAfter = legalAfter.isEmpty() && positionAfter.isInCheck(positionAfter.sideToMove)
        if (isCheckmateAfter) {
            return "Delivers checkmate with $san# to win the game immediately!"
        }

        val movedPiece = positionBefore.pieceAt(move.from)
        val capturedPiece = when {
            move.isEnPassant -> Piece(mover.opposite(), PieceType.PAWN)
            else -> positionBefore.pieceAt(move.to)
        }
        val givesCheck = positionAfter.isInCheck(positionAfter.sideToMove)
        val see = positionBefore.staticExchangeEval(move)
        val evalTag = formatEvalTag(cpWhiteAfter, mateWhiteAfter)

        val refutationMove = evalAfter?.topLine?.pvUci?.firstOrNull()?.let { positionAfter.uciToMove(it) }
        val refutationSan = refutationMove?.let { positionAfter.moveToSan(it) }
        val refutationTarget = refutationMove?.let {
            if (it.isEnPassant) Piece(mover, PieceType.PAWN) else positionAfter.pieceAt(it.to)
        }
        val refutationGivesCheck = refutationMove?.let {
            positionAfter.applyMove(it).isInCheck(mover)
        } == true

        val mateAfterMover = mateWhiteAfter?.times(mover.sign)
        val mateBeforeMover = evalBefore?.mateWhite?.times(mover.sign)

        // 1. Opening Book Move Explanations
        if (classification == MoveClassification.BOOK) {
            return explainBookMove(positionBefore, positionAfter, move, san, movedPiece, capturedPiece)
        }

        // 2. Brilliant / Great / Best / Excellent / Good
        if (classification == MoveClassification.BRILLIANT) {
            val sacStr = "%.1f".format(sacrificeCp / 100.0)
            val tactic = when {
                mateAfterMover != null && mateAfterMover > 0 -> "forcing checkmate in $mateAfterMover"
                givesCheck -> "giving check and seizing a decisive initiative"
                else -> "leaving material en prise because Stockfish's best attack wins cleanly"
            }
            return "A brilliant sacrifice! $san gives up ~$sacStr pawns while $tactic."
        }

        if (classification == MoveClassification.GREAT) {
            val detail = positiveMoveReason(
                positionBefore, positionAfter, move, san, movedPiece, capturedPiece, givesCheck, see
            )
            return if (detail != null) {
                "$san is the only strong move — $detail."
            } else {
                "$san is a critical only move; alternatives surrender the advantage."
            }
        }

        if (classification == MoveClassification.BEST ||
            classification == MoveClassification.EXCELLENT ||
            classification == MoveClassification.GOOD
        ) {
            val positive = positiveMoveReason(
                positionBefore, positionAfter, move, san, movedPiece, capturedPiece, givesCheck, see
            )
            return when (classification) {
                MoveClassification.BEST -> {
                    if (positive != null) {
                        "${positive.replaceFirstChar { it.uppercaseChar() }} ($san is the engine's top move)."
                    } else {
                        "$san is Stockfish's strongest move in this position."
                    }
                }
                MoveClassification.EXCELLENT -> {
                    if (positive != null) {
                        val suffix = if (!playedBest && bestSan != null && epLoss >= 0.012) " $bestSan was slightly sharper." else ""
                        "${positive.replaceFirstChar { it.uppercaseChar() }}.$suffix"
                    } else if (!playedBest && bestSan != null) {
                        "$san is a strong, accurate move. $bestSan was slightly more precise."
                    } else {
                        "$san keeps strong control over the position."
                    }
                }
                else -> {
                    val hint = if (!playedBest && bestSan != null) " Playing $bestSan offered a bit more." else ""
                    if (positive != null) {
                        "${positive.replaceFirstChar { it.uppercaseChar() }}.$hint"
                    } else {
                        "$san is playable and keeps the game balanced.$hint"
                    }
                }
            }
        }

        // 3. Miss Explanations
        if (classification == MoveClassification.MISS) {
            if (mateBeforeMover != null && mateBeforeMover > 0 && mateAfterMover == null) {
                val bestPart = bestSan?.let { " starting with $it" } ?: ""
                return "You missed a forced checkmate in $mateBeforeMover$bestPart."
            }
            val missedCapture = bestMove?.let { positionBefore.pieceAt(it.to) }
            val bestDesc = when {
                bestMove != null && missedCapture != null ->
                    "winning the ${pieceName(missedCapture.type)} with ${bestSan ?: bestMove.toUci()}"
                bestMove != null && positionBefore.applyMove(bestMove).isInCheck(mover.opposite()) ->
                    "a strong check with ${bestSan ?: bestMove.toUci()}"
                bestSan != null -> "playing $bestSan to convert the advantage"
                else -> "a tactical knockout"
            }
            return "$san misses $bestDesc, letting your opponent stay in the game."
        }

        // 4. Inaccuracy / Mistake / Blunder Explanations
        if (mateAfterMover != null && mateAfterMover < 0) {
            val bestHint = bestSan?.let { " Playing $it defended the king." } ?: ""
            return "$san walks into a forced checkmate in ${abs(mateAfterMover)} moves.$bestHint"
        }

        // Check if moved piece or another friendly piece was left hanging
        val newlyHanging = findNewlyHangingPiece(positionBefore, positionAfter, move, mover)
        val bestHint = bestSan?.let { " $it was much stronger." } ?: ""

        if (newlyHanging != null && !playedBest) {
            val (sq, piece) = newlyHanging
            val allowRef = if (refutationSan != null && refutationTarget != null) {
                ", allowing $refutationSan to capture it"
            } else if (refutationSan != null) {
                ", allowing $refutationSan"
            } else {
                ""
            }
            return "Leaves your ${pieceName(piece.type)} on ${Square.toAlgebraic(sq)} undefended$allowRef.$bestHint"
        }

        if (movedPiece != null && movedPiece.type != PieceType.PAWN && movedPiece.type != PieceType.KING && see < -90) {
            val allowRef = if (refutationSan != null) " after $refutationSan" else ""
            return "Gives up material by moving the ${pieceName(movedPiece.type)} to an attacked square$allowRef.$bestHint"
        }

        if (refutationSan != null) {
            return when {
                refutationTarget != null -> {
                    val evalPart = if (evalTag.isNotEmpty()) " ($evalTag)" else ""
                    "Allows $refutationSan to win your ${pieceName(refutationTarget.type)}$evalPart.$bestHint"
                }
                refutationGivesCheck -> {
                    "Allows a strong counterattack starting with the check $refutationSan.$bestHint"
                }
                else -> {
                    val severity = when (classification) {
                        MoveClassification.BLUNDER -> "Costs the game"
                        MoveClassification.MISTAKE -> "Surrenders significant control"
                        else -> "Slightly weakens the position"
                    }
                    "$severity by allowing $refutationSan.$bestHint"
                }
            }
        }

        val severityFallback = when (classification) {
            MoveClassification.BLUNDER -> "$san is a serious blunder that swings the evaluation sharply"
            MoveClassification.MISTAKE -> "$san is a mistake that drops clear ground"
            else -> "$san is slightly inaccurate"
        }
        return "$severityFallback.$bestHint"
    }

    private fun explainBookMove(
        before: ChessPosition,
        after: ChessPosition,
        move: ChessMove,
        san: String,
        movedPiece: Piece?,
        capturedPiece: Piece?
    ): String {
        val mover = before.sideToMove
        if (move.isCastling) {
            return "Tucking the king safely away and bringing a rook toward the center."
        }
        if (capturedPiece != null) {
            return "Recapturing on ${Square.toAlgebraic(move.to)} while staying in well-known opening theory."
        }
        if (movedPiece?.type == PieceType.PAWN) {
            val file = Square.fileOf(move.to)
            val openedBishop = freesBishopDiagonal(before, move, mover)
            if (openedBishop != null) {
                return "Making room for the $openedBishop bishop, getting ready to bring it to the action."
            }
            if (file in 3..4) {
                return "Claiming a stake in the center and fighting for key central squares."
            }
            if (file == 2 || file == 5) {
                return "Adding flexible central tension and supporting key pawn breaks."
            }
            return "Standard opening theory preparing piece coordination on the flank."
        }
        if (movedPiece?.type == PieceType.KNIGHT || movedPiece?.type == PieceType.BISHOP) {
            val targetSq = Square.toAlgebraic(move.to)
            return "Developing the ${pieceName(movedPiece.type)} to an active square on $targetSq."
        }
        return "$san follows standard opening theory and keeps the position balanced."
    }

    private fun positiveMoveReason(
        before: ChessPosition,
        after: ChessPosition,
        move: ChessMove,
        san: String,
        movedPiece: Piece?,
        capturedPiece: Piece?,
        givesCheck: Boolean,
        see: Int
    ): String? {
        val mover = before.sideToMove
        if (move.isCastling) {
            return "tucks the king to safety and connects the rooks"
        }
        if (capturedPiece != null) {
            val targetSq = Square.toAlgebraic(move.to)
            return if (see >= 100) {
                "wins the ${pieceName(capturedPiece.type)} on $targetSq cleanly"
            } else {
                "trades down on $targetSq to keep an active position"
            }
        }
        if (movedPiece != null && movedPiece.type != PieceType.KING) {
            val forked = countDirectHighValueTargets(after, move.to, mover, movedPiece)
            if (forked >= 2) {
                return "creates a dangerous double attack on enemy pieces"
            }
        }
        if (givesCheck) {
            return "delivers a strong check and keeps the opponent under pressure"
        }
        if (movedPiece != null && movedPiece.type != PieceType.KING && movedPiece.type != PieceType.PAWN) {
            val exposureBefore = before.defenderExposureOnSquare(move.from, mover)
            val exposureAfter = after.defenderExposureOnSquare(move.to, mover)
            if (exposureBefore >= 200 && exposureAfter == 0) {
                return "rescues the attacked ${pieceName(movedPiece.type)} and moves it to safety"
            }
        }
        if (movedPiece?.type == PieceType.PAWN) {
            val rank = Square.rankOf(move.to)
            if (move.promotion != null) {
                return "promotes the pawn to a ${pieceName(move.promotion)} for a decisive advantage"
            }
            if (isPassedPawn(after, move.to, mover) &&
                ((mover == PieceColor.WHITE && rank >= 4) || (mover == PieceColor.BLACK && rank <= 3))
            ) {
                return "advances a dangerous passed pawn closer to promotion"
            }
            val openedBishop = freesBishopDiagonal(before, move, mover)
            if (openedBishop != null && before.fullMoveNumber <= 12) {
                return "opens the diagonal for the $openedBishop bishop"
            }
            if (Square.fileOf(move.to) in 3..4 && before.fullMoveNumber <= 10) {
                return "claims strong central control with $san"
            }
        }
        if (movedPiece?.type == PieceType.ROOK && isOpenOrSemiOpenFile(after, Square.fileOf(move.to), mover)) {
            return "places the rook actively on an open file"
        }
        if (movedPiece?.type == PieceType.KNIGHT || movedPiece?.type == PieceType.BISHOP) {
            val f = Square.fileOf(move.to)
            val r = Square.rankOf(move.to)
            if (f in 2..5 && r in 2..5) {
                return "centralizes the ${pieceName(movedPiece.type)} to an active outpost"
            }
        }
        if (movedPiece?.type == PieceType.KING && before.materialScore(PieceColor.WHITE) + before.materialScore(PieceColor.BLACK) <= 2600) {
            return "activates the king for the endgame"
        }
        return null
    }

    private fun freesBishopDiagonal(before: ChessPosition, move: ChessMove, mover: PieceColor): String? {
        val fromFile = Square.fileOf(move.from)
        val homeRank = if (mover == PieceColor.WHITE) 0 else 7
        val pawnHomeRank = if (mover == PieceColor.WHITE) 1 else 6
        if (Square.rankOf(move.from) != pawnHomeRank) return null
        if (fromFile == 3) {
            val p = before.pieceAt(2, homeRank)
            if (p?.color == mover && p.type == PieceType.BISHOP) return "dark-squared"
        }
        if (fromFile == 4) {
            val p = before.pieceAt(5, homeRank)
            if (p?.color == mover && p.type == PieceType.BISHOP) return "light-squared"
        }
        return null
    }

    private fun findNewlyHangingPiece(
        before: ChessPosition,
        after: ChessPosition,
        move: ChessMove,
        mover: PieceColor
    ): Pair<Int, Piece>? {
        var worst: Pair<Int, Piece>? = null
        var worstValue = 0
        for (sq in 0..63) {
            val pAfter = after.pieceAt(sq) ?: continue
            if (pAfter.color != mover || pAfter.type == PieceType.KING) continue
            val expAfter = after.defenderExposureOnSquare(sq, mover)
            if (expAfter < 200) continue
            val expBefore = if (sq == move.to) 0 else before.defenderExposureOnSquare(sq, mover)
            if (sq == move.to || expAfter > expBefore) {
                if (expAfter > worstValue) {
                    worstValue = expAfter
                    worst = sq to pAfter
                }
            }
        }
        return worst
    }

    private fun isPassedPawn(pos: ChessPosition, sq: Int, color: PieceColor): Boolean {
        val f = Square.fileOf(sq)
        val r = Square.rankOf(sq)
        val opp = color.opposite()
        val aheadRange = if (color == PieceColor.WHITE) (r + 1)..7 else (r - 1) downTo 0
        for (df in -1..1) {
            val checkFile = f + df
            if (checkFile !in 0..7) continue
            for (checkRank in aheadRange) {
                val p = pos.pieceAt(checkFile, checkRank)
                if (p != null && p.color == opp && p.type == PieceType.PAWN) return false
            }
        }
        return true
    }

    private fun isOpenOrSemiOpenFile(pos: ChessPosition, file: Int, mover: PieceColor): Boolean {
        for (r in 0..7) {
            val p = pos.pieceAt(file, r)
            if (p != null && p.color == mover && p.type == PieceType.PAWN) return false
        }
        return true
    }

    private fun countDirectHighValueTargets(
        posAfter: ChessPosition,
        fromSq: Int,
        mover: PieceColor,
        movedPiece: Piece
    ): Int {
        val opp = mover.opposite()
        val attacked = mutableListOf<Int>()
        val f = Square.fileOf(fromSq)
        val r = Square.rankOf(fromSq)
        when (movedPiece.type) {
            PieceType.KNIGHT -> {
                val dfs = intArrayOf(-2, -1, 1, 2, 2, 1, -1, -2)
                val drs = intArrayOf(1, 2, 2, 1, -1, -2, -2, -1)
                for (i in dfs.indices) {
                    val nf = f + dfs[i]
                    val nr = r + drs[i]
                    if (nf in 0..7 && nr in 0..7) {
                        val sq = Square.of(nf, nr)
                        val t = posAfter.pieceAt(sq)
                        if (t != null && t.color == opp && t.type.materialValue >= 320) attacked += sq
                    }
                }
            }
            PieceType.BISHOP, PieceType.ROOK, PieceType.QUEEN -> {
                val dirs = when (movedPiece.type) {
                    PieceType.BISHOP -> arrayOf(1 to 1, 1 to -1, -1 to 1, -1 to -1)
                    PieceType.ROOK -> arrayOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
                    else -> arrayOf(1 to 1, 1 to -1, -1 to 1, -1 to -1, 1 to 0, -1 to 0, 0 to 1, 0 to -1)
                }
                for ((df, dr) in dirs) {
                    var nf = f + df
                    var nr = r + dr
                    while (nf in 0..7 && nr in 0..7) {
                        val sq = Square.of(nf, nr)
                        val t = posAfter.pieceAt(sq)
                        if (t != null) {
                            if (t.color == opp && (t.type.materialValue > movedPiece.type.materialValue || !posAfter.isSquareAttackedBy(sq, opp))) {
                                attacked += sq
                            }
                            break
                        }
                        nf += df
                        nr += dr
                    }
                }
            }
            PieceType.PAWN -> {
                val dr = if (mover == PieceColor.WHITE) 1 else -1
                val nr = r + dr
                if (nr in 0..7) {
                    for (df in intArrayOf(-1, 1)) {
                        val nf = f + df
                        if (nf in 0..7) {
                            val sq = Square.of(nf, nr)
                            val t = posAfter.pieceAt(sq)
                            if (t != null && t.color == opp && t.type != PieceType.PAWN) attacked += sq
                        }
                    }
                }
            }
            PieceType.KING -> Unit
        }
        return attacked.size
    }

    private fun pieceName(type: PieceType): String = when (type) {
        PieceType.PAWN -> "pawn"
        PieceType.KNIGHT -> "knight"
        PieceType.BISHOP -> "bishop"
        PieceType.ROOK -> "rook"
        PieceType.QUEEN -> "queen"
        PieceType.KING -> "king"
    }

    private fun formatEvalTag(cpWhiteAfter: Int?, mateWhiteAfter: Int?): String {
        if (mateWhiteAfter != null) {
            return if (mateWhiteAfter > 0) "M$mateWhiteAfter" else "-M${abs(mateWhiteAfter)}"
        }
        val cp = cpWhiteAfter ?: return ""
        val sign = if (cp > 0) "+" else ""
        return "$sign${"%.2f".format(cp / 100.0)}"
    }
}
