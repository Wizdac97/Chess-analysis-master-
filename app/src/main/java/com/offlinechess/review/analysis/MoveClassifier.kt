package com.offlinechess.review.analysis

import com.offlinechess.review.chess.ChessMove
import com.offlinechess.review.chess.ChessPosition
import com.offlinechess.review.chess.PieceColor
import com.offlinechess.review.chess.PieceType
import com.offlinechess.review.engine.EngineLine
import com.offlinechess.review.engine.PositionEvaluation
import kotlin.math.abs
import kotlin.math.exp

/**
 * Classifies chess moves strictly following Stockfish's evaluation and best-move choice:
 * - BEST / GREAT / BRILLIANT strictly require matching Stockfish's top engine choice (or immediate checkmate)
 * - Inaccuracies, Mistakes, Misses, and Blunders follow Expected Points (win probability) loss
 *   between Stockfish's evaluation before the move (pv1) and after the move.
 */
object MoveClassifier {

    private const val WIN_PROB_K = 0.00368208

    fun expectedPointsFromWhiteScore(
        scoreCpWhite: Int?,
        mateWhite: Int?,
        perspective: PieceColor
    ): Double {
        val sign = perspective.sign
        if (mateWhite != null) {
            val m = mateWhite * sign
            return if (m > 0) {
                (1.0 - m.coerceIn(1, 30) * 0.0005).coerceIn(0.95, 1.0)
            } else {
                (abs(m).coerceIn(1, 30) * 0.0005).coerceIn(0.0, 0.05)
            }
        }
        val cp = (scoreCpWhite ?: 0) * sign
        return 1.0 / (1.0 + exp(-WIN_PROB_K * cp.toDouble()))
    }

    fun expectedPointsForLine(line: EngineLine?, perspective: PieceColor): Double {
        if (line == null) return 0.5
        return expectedPointsFromWhiteScore(line.scoreCpWhite, line.mateWhite, perspective)
    }

    fun classifyMove(
        ply: Int,
        positionBefore: ChessPosition,
        move: ChessMove,
        san: String,
        evalBefore: PositionEvaluation?,
        evalAfter: PositionEvaluation?,
        isBookMove: Boolean,
        previousMoveToSquare: Int? = null
    ): MoveEvaluationResult {
        val mover = positionBefore.sideToMove
        val positionAfter = positionBefore.applyMove(move)
        val uci = move.toUci()

        val legalAfter = positionAfter.legalMoves()
        val isCheckmateAfter = legalAfter.isEmpty() && positionAfter.isInCheck(positionAfter.sideToMove)
        val isStalemateAfter = legalAfter.isEmpty() && !positionAfter.isInCheck(positionAfter.sideToMove)

        val cpWhiteBefore = evalBefore?.scoreCpWhite
        val mateWhiteBefore = evalBefore?.mateWhite
        val wpBefore = if (evalBefore != null && evalBefore.lines.isNotEmpty()) {
            expectedPointsFromWhiteScore(cpWhiteBefore, mateWhiteBefore, mover)
        } else {
            0.5
        }

        val cpWhiteAfter = when {
            isCheckmateAfter -> null
            isStalemateAfter -> 0
            else -> evalAfter?.scoreCpWhite
        }
        val mateWhiteAfter = when {
            isCheckmateAfter -> if (mover == PieceColor.WHITE) 1 else -1
            isStalemateAfter -> null
            else -> evalAfter?.mateWhite
        }

        val wpAfter = when {
            isCheckmateAfter -> 1.0
            isStalemateAfter -> 0.5
            evalAfter != null && evalAfter.lines.isNotEmpty() -> {
                expectedPointsFromWhiteScore(cpWhiteAfter, mateWhiteAfter, mover)
            }
            else -> wpBefore
        }

        val bestUci = evalBefore?.bestMoveUci
        val bestMoveObj = bestUci?.let { positionBefore.uciToMove(it) }
        val bestSan = bestMoveObj?.let { positionBefore.moveToSan(it) } ?: bestUci
        val playedEngineBest = bestUci != null && bestUci == uci

        val cpBeforeMover = (cpWhiteBefore ?: 0) * mover.sign
        val cpAfterMover = (cpWhiteAfter ?: 0) * mover.sign

        val rawLoss = (wpBefore - wpAfter).coerceAtLeast(0.0)
        val epLoss = if (playedEngineBest) 0.0 else rawLoss
        val evalDepth = maxOf(evalBefore?.depth ?: 0, evalAfter?.depth ?: 0)

        // Strict Book check: only classify as Book when Stockfish agrees it is sound (epLoss <= 0.035)
        if (isBookMove && (playedEngineBest || epLoss <= 0.035)) {
            return MoveEvaluationResult(
                ply = ply,
                san = san,
                uci = uci,
                isWhiteMove = mover == PieceColor.WHITE,
                classification = MoveClassification.BOOK,
                winProbBeforeMover = wpBefore,
                winProbAfterMover = wpAfter,
                winProbLoss = epLoss,
                evalDepth = evalDepth,
                scoreCpWhiteAfter = cpWhiteAfter,
                mateWhiteAfter = mateWhiteAfter,
                bestMoveUci = bestUci,
                bestMoveSan = bestSan,
                explanation = "$san is a standard opening book move.",
                moveAccuracy = 100.0
            )
        }

        val sacrificeCp = detectSacrificeValue(positionBefore, positionAfter, move, mover)
        val mateBeforeMover = mateWhiteBefore?.times(mover.sign)
        val mateAfterMover = mateWhiteAfter?.times(mover.sign)

        // Strict Brilliant (!!): must match Stockfish's top choice (or immediate checkmate) AND be a genuine sacrifice
        val isMateSacrifice = (playedEngineBest || isCheckmateAfter) &&
            sacrificeCp >= 300 &&
            mateAfterMover != null &&
            mateAfterMover in 1..4
        val isSoundSacrifice = playedEngineBest &&
            sacrificeCp >= 115 &&
            wpAfter >= 0.45 &&
            (wpBefore < 0.96 || cpBeforeMover < 650)

        val secondLine = evalBefore?.secondLine
        val wpSecond = if (secondLine != null) expectedPointsForLine(secondLine, mover) else wpBefore
        val topMoveGap = (wpBefore - wpSecond).coerceAtLeast(0.0)
        val legalBeforeCount = positionBefore.legalMoves().size
        val isRoutineRecapture = previousMoveToSquare != null &&
            move.to == previousMoveToSquare &&
            positionBefore.pieceAt(move.to) != null &&
            (positionBefore.pieceAt(move.to)!!.type.materialValue >=
                (positionBefore.pieceAt(move.from)?.type?.materialValue ?: 0) - 30)

        val classification = when {
            isMateSacrifice || isSoundSacrifice -> {
                MoveClassification.BRILLIANT
            }
            // Strict Great (!): must be Stockfish's #1 move when #2 loses >= 12% expected points
            playedEngineBest &&
                legalBeforeCount >= 3 &&
                secondLine != null &&
                topMoveGap >= 0.12 &&
                (!isRoutineRecapture || topMoveGap >= 0.25) &&
                wpAfter >= 0.35 -> {
                MoveClassification.GREAT
            }
            // Strict Best (★): strictly follows Stockfish's #1 best move (or immediate checkmate)
            playedEngineBest || isCheckmateAfter -> {
                MoveClassification.BEST
            }
            // Missed a forced mate or clear tactical refutation while staying roughly equal
            ((mateBeforeMover != null && mateBeforeMover in 1..6 && mateAfterMover == null && wpAfter >= 0.48) ||
                (wpBefore >= 0.80 && wpAfter in 0.45..0.60 && topMoveGap >= 0.15)) -> {
                MoveClassification.MISS
            }
            // Walking into a forced mate or worsening an existing mate against
            (mateAfterMover != null && mateAfterMover < 0 &&
                (mateBeforeMover == null || mateBeforeMover > 0 || abs(mateBeforeMover) > abs(mateAfterMover) + 2)) -> {
                MoveClassification.BLUNDER
            }
            // Missing a forced mate and losing the advantage
            (mateBeforeMover != null && mateBeforeMover > 0 && mateAfterMover == null && cpAfterMover < 100) -> {
                if (cpAfterMover < -50) MoveClassification.BLUNDER else MoveClassification.MISTAKE
            }
            epLoss <= 0.020 -> MoveClassification.EXCELLENT
            epLoss <= 0.050 -> MoveClassification.GOOD
            epLoss <= 0.100 -> MoveClassification.INACCURACY
            epLoss <= 0.200 -> MoveClassification.MISTAKE
            else -> MoveClassification.BLUNDER
        }

        val moveAccuracy = computeMoveAccuracy(epLoss)
        val explanation = buildCoachExplanation(
            san = san,
            classification = classification,
            bestSan = bestSan,
            playedBest = playedEngineBest,
            sacrificeCp = sacrificeCp,
            cpWhiteAfter = cpWhiteAfter,
            mateWhiteAfter = mateWhiteAfter
        )

        return MoveEvaluationResult(
            ply = ply,
            san = san,
            uci = uci,
            isWhiteMove = mover == PieceColor.WHITE,
            classification = classification,
            winProbBeforeMover = wpBefore,
            winProbAfterMover = wpAfter,
            winProbLoss = epLoss,
            evalDepth = evalDepth,
            scoreCpWhiteAfter = cpWhiteAfter,
            mateWhiteAfter = mateWhiteAfter,
            bestMoveUci = bestUci,
            bestMoveSan = bestSan,
            explanation = explanation,
            moveAccuracy = moveAccuracy
        )
    }

    /**
     * Detects whether [move] genuinely sacrifices material either directly on its target square
     * (via Static Exchange Evaluation) or by leaving another friendly piece newly hanging.
     */
    fun detectSacrificeValue(
        before: ChessPosition,
        after: ChessPosition,
        move: ChessMove,
        mover: PieceColor
    ): Int {
        val movedPiece = before.pieceAt(move.from) ?: return 0
        var maxSacrifice = 0

        if (movedPiece.type != PieceType.PAWN && movedPiece.type != PieceType.KING) {
            val see = before.staticExchangeEval(move)
            if (see < 0) {
                maxSacrifice = maxOf(maxSacrifice, -see)
            }
        }

        for (sq in 0..63) {
            if (sq == move.from || sq == move.to) continue
            val pAfter = after.pieceAt(sq) ?: continue
            if (pAfter.color != mover || pAfter.type == PieceType.PAWN || pAfter.type == PieceType.KING) continue
            val expBefore = before.defenderExposureOnSquare(sq, mover)
            val expAfter = after.defenderExposureOnSquare(sq, mover)
            val newExposure = expAfter - expBefore
            if (newExposure >= 200) {
                maxSacrifice = maxOf(maxSacrifice, newExposure)
            }
        }

        return maxSacrifice
    }

    fun computeMoveAccuracy(winProbLoss: Double): Double {
        val pctLoss = (winProbLoss * 100.0).coerceAtLeast(0.0)
        val raw = 103.1668 * exp(-0.04354 * pctLoss) - 3.1669
        return raw.coerceIn(0.0, 100.0)
    }

    fun computeGameSummary(
        results: List<MoveEvaluationResult>,
        totalPlies: Int
    ): GameReviewSummary {
        val whiteMoves = results.filter { it.isWhiteMove }
        val blackMoves = results.filter { !it.isWhiteMove }

        val whiteAcc = if (whiteMoves.isEmpty()) 100.0 else whiteMoves.map { it.moveAccuracy }.average()
        val blackAcc = if (blackMoves.isEmpty()) 100.0 else blackMoves.map { it.moveAccuracy }.average()

        val whiteCounts = MoveClassification.values().associateWith { cls ->
            whiteMoves.count { it.classification == cls }
        }
        val blackCounts = MoveClassification.values().associateWith { cls ->
            blackMoves.count { it.classification == cls }
        }

        return GameReviewSummary(
            whiteAccuracy = whiteAcc,
            blackAccuracy = blackAcc,
            whiteCounts = whiteCounts,
            blackCounts = blackCounts,
            analyzedPlies = results.size,
            totalPlies = totalPlies
        )
    }

    private fun buildCoachExplanation(
        san: String,
        classification: MoveClassification,
        bestSan: String?,
        playedBest: Boolean,
        sacrificeCp: Int,
        cpWhiteAfter: Int?,
        mateWhiteAfter: Int?
    ): String {
        val evalTag = when {
            mateWhiteAfter != null -> if (mateWhiteAfter > 0) "M$mateWhiteAfter" else "-M${abs(mateWhiteAfter)}"
            cpWhiteAfter != null -> {
                val sign = if (cpWhiteAfter > 0) "+" else ""
                "$sign${"%.2f".format(cpWhiteAfter / 100.0)}"
            }
            else -> ""
        }
        val evalSuffix = if (evalTag.isNotEmpty()) " ($evalTag)" else ""
        val altHint = if (!playedBest && !bestSan.isNullOrBlank()) " Engine best was $bestSan." else ""

        return when (classification) {
            MoveClassification.BRILLIANT ->
                "$san!! is Brilliant — engine top choice sacrificing ~${"%.1f".format(sacrificeCp / 100.0)} pawns$evalSuffix."
            MoveClassification.GREAT ->
                "$san! is a Great move — the critical engine move in a sharp position$evalSuffix."
            MoveClassification.BEST ->
                "$san is the engine's best move$evalSuffix."
            MoveClassification.EXCELLENT ->
                "$san is an Excellent move$evalSuffix.$altHint"
            MoveClassification.GOOD ->
                "$san is a Good playable move$evalSuffix.$altHint"
            MoveClassification.BOOK ->
                "$san is an opening book move."
            MoveClassification.INACCURACY ->
                "$san?! is an Inaccuracy$evalSuffix.$altHint"
            MoveClassification.MISTAKE ->
                "$san? is a Mistake$evalSuffix.$altHint"
            MoveClassification.MISS ->
                "$san is a Missed Win$evalSuffix.$altHint"
            MoveClassification.BLUNDER ->
                "$san?? is a Blunder$evalSuffix.$altHint"
        }
    }
}
