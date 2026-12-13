package com.offlinechess.review.training

import com.offlinechess.review.chess.ChessMove
import com.offlinechess.review.chess.ChessPosition
import com.offlinechess.review.chess.PieceColor

data class OpeningTrainerSession(
    val opening: OpeningLesson,
    val currentPly: Int = 0,
    val position: ChessPosition = ChessPosition.initial(),
    val lastMove: ChessMove? = null,
    val playedMoves: List<ChessMove> = emptyList(),
    val isFlipped: Boolean = opening.side == PieceColor.BLACK,
    val hintLevel: Int = 0,
    val pendingPromotion: Pair<Int, Int>? = null,
    val isAutoReplying: Boolean = false,
    val feedbackMessage: String = opening.summary,
    val isWrongFeedback: Boolean = false,
    val isCompleted: Boolean = false,
    val mistakeCount: Int = 0,
    val familyName: String? = null,
    val familyQueue: List<OpeningLesson> = emptyList(),
    val familyQueueIndex: Int = 0
) {
    val totalPlies: Int get() = opening.moves.size

    val isFamilyMode: Boolean get() = familyQueue.size > 1

    val hasNextInFamily: Boolean get() = isFamilyMode && familyQueueIndex + 1 < familyQueue.size

    val familyProgressLabel: String?
        get() = if (isFamilyMode) "Line ${familyQueueIndex + 1}/${familyQueue.size}" else null

    val expectedMove: ChessMove?
        get() = if (isCompleted || currentPly >= opening.moves.size) {
            null
        } else {
            position.sanToMove(opening.moves[currentPly].san)
        }

    val hintSquare: Int?
        get() = if (hintLevel == 1 && !isCompleted && !isAutoReplying) expectedMove?.from else null

    val hintArrowUci: String?
        get() = if (hintLevel >= 2 && !isCompleted && !isAutoReplying) expectedMove?.toUci() else null

    val isUserTurn: Boolean
        get() = !isCompleted && !isAutoReplying && currentPly < opening.moves.size &&
            position.sideToMove == opening.side
}

enum class PuzzleStatus {
    IN_PROGRESS,
    WRONG_MOVE,
    SOLVED,
    REVEALED
}

data class PuzzleSession(
    val puzzle: ChessPuzzle,
    val stepIndex: Int = 0,
    val position: ChessPosition = ChessPosition.fromFen(puzzle.fen),
    val lastMove: ChessMove? = null,
    val playedMoves: List<ChessMove> = emptyList(),
    val isFlipped: Boolean = ChessPosition.fromFen(puzzle.fen).sideToMove == PieceColor.BLACK,
    val hintLevel: Int = 0,
    val pendingPromotion: Pair<Int, Int>? = null,
    val isAutoReplying: Boolean = false,
    val status: PuzzleStatus = PuzzleStatus.IN_PROGRESS,
    val feedbackMessage: String = defaultPromptFor(ChessPosition.fromFen(puzzle.fen).sideToMove),
    val mistakeCount: Int = 0,
    val eloDelta: Int? = null
) {
    val totalSteps: Int get() = puzzle.solutionSan.size

    val expectedMove: ChessMove?
        get() = if (status == PuzzleStatus.SOLVED || status == PuzzleStatus.REVEALED || stepIndex >= puzzle.solutionSan.size) {
            null
        } else {
            position.sanToMove(puzzle.solutionSan[stepIndex])
        }

    val hintSquare: Int?
        get() = if (hintLevel == 1 && isUserTurn) expectedMove?.from else null

    val hintArrowUci: String?
        get() = if (hintLevel >= 2 && isUserTurn) expectedMove?.toUci() else null

    val isUserTurn: Boolean
        get() = (status == PuzzleStatus.IN_PROGRESS || status == PuzzleStatus.WRONG_MOVE) &&
            !isAutoReplying &&
            stepIndex < puzzle.solutionSan.size &&
            stepIndex % 2 == 0

    companion object {
        fun defaultPromptFor(side: PieceColor): String =
            if (side == PieceColor.WHITE) {
                "White to move — find the winning tactic."
            } else {
                "Black to move — find the winning tactic."
            }
    }
}

data class MiddlegameTacticSession(
    val motif: TacticMotifGroup,
    val drill: MiddlegameTacticDrill,
    val stepIndex: Int = 0,
    val position: ChessPosition = ChessPosition.fromFen(drill.fen),
    val lastMove: ChessMove? = null,
    val playedMoves: List<ChessMove> = emptyList(),
    val isFlipped: Boolean = drill.sideToMove == PieceColor.BLACK,
    val hintLevel: Int = 0,
    val showGuideSignals: Boolean = false,
    val pendingPromotion: Pair<Int, Int>? = null,
    val isAutoReplying: Boolean = false,
    val status: PuzzleStatus = PuzzleStatus.IN_PROGRESS,
    val feedbackMessage: String = defaultPromptFor(drill.sideToMove, motif.name),
    val mistakeCount: Int = 0,
    val motifQueue: List<MiddlegameTacticDrill> = emptyList(),
    val motifQueueIndex: Int = 0
) {
    val totalSteps: Int get() = drill.solutionSan.size

    val isMotifSequentialMode: Boolean get() = motifQueue.size > 1

    val hasNextInMotif: Boolean get() = isMotifSequentialMode && motifQueueIndex + 1 < motifQueue.size

    val motifProgressLabel: String?
        get() = if (isMotifSequentialMode) "Drill ${motifQueueIndex + 1}/${motifQueue.size}" else null

    val expectedMove: ChessMove?
        get() = if (status == PuzzleStatus.SOLVED || status == PuzzleStatus.REVEALED || stepIndex >= drill.solutionSan.size) {
            null
        } else {
            position.sanToMove(drill.solutionSan[stepIndex])
        }

    val hintSquare: Int?
        get() = if (hintLevel == 1 && isUserTurn) expectedMove?.from else null

    val hintArrowUci: String?
        get() = if (hintLevel >= 2 && isUserTurn) expectedMove?.toUci() else null

    val isUserTurn: Boolean
        get() = (status == PuzzleStatus.IN_PROGRESS || status == PuzzleStatus.WRONG_MOVE) &&
            !isAutoReplying &&
            stepIndex < drill.solutionSan.size &&
            stepIndex % 2 == 0

    companion object {
        fun defaultPromptFor(side: PieceColor, motifName: String): String =
            if (side == PieceColor.WHITE) {
                "White to move — spot the $motifName tactic."
            } else {
                "Black to move — spot the $motifName tactic."
            }
    }
}
