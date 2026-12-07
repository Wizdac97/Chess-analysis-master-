package com.offlinechess.review.analysis

import com.offlinechess.review.analysis.TacticalPatternAnalyzer.PositionalMotif
import com.offlinechess.review.analysis.TacticalPatternAnalyzer.TacticalMotif
import com.offlinechess.review.chess.ChessMove
import com.offlinechess.review.chess.ChessPosition
import com.offlinechess.review.chess.Piece
import com.offlinechess.review.chess.PieceColor
import com.offlinechess.review.chess.PieceType
import com.offlinechess.review.chess.Square
import com.offlinechess.review.engine.PositionEvaluation
import com.offlinechess.review.engine.StockfishUciGuard
import kotlin.math.abs

/**
 * Context-aware chess coach commentary engine powered by Stockfish 19 principal variations
 * and [TacticalPatternAnalyzer]. Produces punchy, human 1–2 sentence explanations referencing
 * concrete tactical motifs, exact pieces and squares, missed opportunities, and positional
 * game-phase ideas in an engaging GothamChess-inspired coaching voice.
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
            val backRank = TacticalPatternAnalyzer.detectPrimaryTactic(
                positionBefore, move, listOf(move.toUci()), mateForMover = 1
            ) is TacticalMotif.BackRankMate
            return if (backRank) {
                "Checkmate on the back rank! $san seals the king behind its own pawns — game over."
            } else {
                "Checkmate! $san finishes the game on the spot."
            }
        }

        val movedPiece = positionBefore.pieceAt(move.from)
        val capturedPiece = if (move.isEnPassant) Piece(mover.opposite(), PieceType.PAWN) else positionBefore.pieceAt(move.to)
        val givesCheck = positionAfter.isInCheck(positionAfter.sideToMove)

        val cpMoverBefore = evalBefore?.scoreCpWhite?.times(mover.sign)
        val cpMoverAfter = cpWhiteAfter?.times(mover.sign)
        val mateBeforeMover = evalBefore?.mateWhite?.times(mover.sign)
        val mateAfterMover = mateWhiteAfter?.times(mover.sign)
        val cpSwing = if (cpMoverBefore != null && cpMoverAfter != null) cpMoverBefore - cpMoverAfter else null

        val bestPvUci = evalBefore?.topLine?.pvUci.orEmpty()
        val refutationPvUci = evalAfter?.topLine?.pvUci.orEmpty()
        val refutationMove = refutationPvUci.firstOrNull()?.let { positionAfter.uciToMove(it) }
        val refutationSan = refutationMove?.let { positionAfter.moveToSan(it) }

        // Analyze tactics executed by the played move
        val playedPvForAnalyzer = if (playedBest && bestPvUci.isNotEmpty()) bestPvUci else listOf(move.toUci()) + refutationPvUci
        val playedTactic = TacticalPatternAnalyzer.detectPrimaryTactic(
            posBefore = positionBefore,
            move = move,
            pvUci = playedPvForAnalyzer,
            mateForMover = mateAfterMover
        )

        // Analyze positional & game-phase context of the played move
        val isBadMove = classification in listOf(
            MoveClassification.INACCURACY,
            MoveClassification.MISTAKE,
            MoveClassification.MISS,
            MoveClassification.BLUNDER
        )
        val playedPositional = TacticalPatternAnalyzer.detectPositionalMotif(
            posBefore = positionBefore,
            posAfter = positionAfter,
            move = move,
            cpMoverBefore = cpMoverBefore,
            isBadMove = isBadMove
        )

        // Analyze what Stockfish 19's recommended best move would have achieved
        val bestTactic = if (!playedBest && bestMove != null) {
            TacticalPatternAnalyzer.detectPrimaryTactic(
                posBefore = positionBefore,
                move = bestMove,
                pvUci = bestPvUci,
                mateForMover = mateBeforeMover
            )
        } else {
            null
        }

        // Analyze what Stockfish 19's refutation line does against the played move
        val refutationTactic = if (isBadMove) {
            val mateAgainst = mateAfterMover?.takeIf { it < 0 }?.let { abs(it) }
            TacticalPatternAnalyzer.detectRefutationTactic(
                posBefore = positionBefore,
                posAfter = positionAfter,
                playedMove = move,
                refutationPvUci = refutationPvUci,
                mateAgainstMover = mateAgainst
            )
        } else {
            null
        }

        // 1. Opening Book Move
        if (classification == MoveClassification.BOOK) {
            return explainBookMove(positionBefore, move, san, movedPiece, capturedPiece, playedPositional)
        }

        // 2. Brilliant (!!)
        if (classification == MoveClassification.BRILLIANT) {
            val sacStr = "%.1f".format(sacrificeCp / 100.0)
            val pieceWord = movedPiece?.let { pieceName(it.type) } ?: "piece"
            val hook = when (playedTactic) {
                is TacticalMotif.BackRankMate ->
                    "unleashing a forced back-rank checkmate in ${playedTactic.mateIn}!"
                is TacticalMotif.ForcedMate ->
                    "forcing a crushing checkmate in ${playedTactic.mateIn}!"
                is TacticalMotif.Fork ->
                    "setting up a brutal fork on ${sq(playedTactic.square)} hitting the ${pieceName(playedTactic.target1.first)} and ${pieceName(playedTactic.target2.first)}!"
                is TacticalMotif.DiscoveredAttack -> if (playedTactic.isCheck) {
                    "unleashing a devastating discovered check from the ${pieceName(playedTactic.sliderType)}!"
                } else {
                    "uncovering a deadly discovered attack on the ${pieceName(playedTactic.targetType)} on ${sq(playedTactic.targetSquare)}!"
                }
                is TacticalMotif.RemovingDefender ->
                    "eliminating the defender on ${sq(playedTactic.removedSquare)} so the ${pieceName(playedTactic.exposedType)} on ${sq(playedTactic.exposedSquare)} collapses!"
                is TacticalMotif.OverloadedDefender ->
                    "overloading the ${pieceName(playedTactic.defenderType)} on ${sq(playedTactic.defenderSquare)} to win the ${pieceName(playedTactic.lostPieceType)}!"
                else -> if (givesCheck) {
                    "sacrificing the $pieceWord (~$sacStr pawns) with check to rip open the enemy king!"
                } else {
                    "sacrificing the $pieceWord (~$sacStr pawns) — if they take it, Stockfish's attack crashes straight through."
                }
            }
            return "Brilliant sacrifice! $san is fearless — $hook"
        }

        // 3. Great Move (!)
        if (classification == MoveClassification.GREAT) {
            val tacticClause = describePlayedTactic(playedTactic)
            val posClause = describePositionalPositive(playedPositional, san)
            return when {
                tacticClause != null -> "Clutch find! $san is the only winning move — $tacticClause."
                posClause != null -> "Ice-cold precision! $san is the sole move that works, $posClause."
                givesCheck -> "What a find! $san is the only move that keeps the attack alive with check."
                else -> "Critical only move! $san threads the needle — every alternative drops the advantage."
            }
        }

        // 4. Best / Excellent / Good
        if (classification == MoveClassification.BEST ||
            classification == MoveClassification.EXCELLENT ||
            classification == MoveClassification.GOOD
        ) {
            val tacticClause = describePlayedTactic(playedTactic)
            val posClause = describePositionalPositive(playedPositional, san)
            val bestAltSnippet = buildMissedBestHint(bestSan, bestTactic, concise = true)

            return when (classification) {
                MoveClassification.BEST -> when {
                    tacticClause != null -> "Spot on! $san ${ensureClauseVerb(tacticClause)}."
                    posClause != null -> "Clean play — $san $posClause."
                    else -> buildQuietBestCommentary(positionBefore, positionAfter, move, san, movedPiece, cpMoverAfter, bestPvUci)
                }
                MoveClassification.EXCELLENT -> when {
                    tacticClause != null -> "Sharp choice — $san ${ensureClauseVerb(tacticClause)}.$bestAltSnippet"
                    posClause != null -> "Very accurate — $san $posClause.$bestAltSnippet"
                    !playedBest && bestSan != null -> "$san keeps your position humming, though $bestSan squeezed out a tiny edge."
                    else -> "$san keeps full control and improves your coordination."
                }
                else -> {
                    val hint = if (!playedBest && bestSan != null) {
                        bestAltSnippet.ifEmpty { " $bestSan packed a bit more punch." }
                    } else ""
                    when {
                        tacticClause != null -> "Solid — $san ${ensureClauseVerb(tacticClause)}.$hint"
                        posClause != null -> "Playable — $san $posClause.$hint"
                        else -> "$san keeps things steady without giving away anything major.$hint"
                    }
                }
            }
        }

        // 5. Miss (✕) — Highlight what Stockfish 19's best line would have won!
        if (classification == MoveClassification.MISS) {
            if (mateBeforeMover != null && mateBeforeMover > 0 && mateAfterMover == null) {
                val starter = bestSan?.let { " starting with $it" } ?: ""
                return "You missed a forced checkmate in $mateBeforeMover$starter! $san lets the king slip off the hook."
            }
            val missedDesc = describeMissedOpportunity(bestSan, bestTactic)
            if (missedDesc != null) {
                return "Missed opportunity! $missedDesc"
            }
            val bestLabel = bestSan ?: "the tactical blow"
            return "$san lets a winning chance slip — playing $bestLabel would have taken over the game."
        }

        // 6. Inaccuracy (?!) / Mistake (?) / Blunder (??)
        val isBlunder = classification == MoveClassification.BLUNDER
        val isMistake = classification == MoveClassification.MISTAKE

        // 6a. Walked into forced mate
        if (mateAfterMover != null && mateAfterMover < 0) {
            val m = abs(mateAfterMover)
            val isBackRank = refutationTactic is TacticalMotif.BackRankMate
            val saveHint = bestSan?.let { " Playing $it kept your king alive." } ?: ""
            return if (isBackRank) {
                "Disaster on the back rank! $san walks into a forced mate in $m.$saveHint"
            } else {
                "Ouch — $san walks straight into a forced checkmate in $m moves.$saveHint"
            }
        }

        // 6b. Missed forced mate and threw away the game
        if (mateBeforeMover != null && mateBeforeMover > 0 && mateAfterMover == null) {
            val starter = bestSan?.let { " with $it" } ?: ""
            return "Heartbreaker — you missed forced mate in $mateBeforeMover$starter, and now the evaluation collapses."
        }

        // 6c. Concrete tactical refutation detected from Stockfish 19's PV!
        val refDescription = describeAllowedRefutation(
            san = san,
            refutationTactic = refutationTactic,
            refutationSan = refutationSan,
            isBlunder = isBlunder
        )
        val bestSaveHint = buildBetterAlternativeSentence(bestSan, bestTactic, isBlunder || isMistake)
        if (refDescription != null) {
            return "$refDescription$bestSaveHint"
        }

        // 6d. Concrete missed winning tactic even if no direct hanging piece on board
        if (bestTactic != null && bestSan != null && bestTactic.priority >= 74) {
            val missedDesc = describeMissedOpportunity(bestSan, bestTactic)
            if (missedDesc != null) {
                val leadIn = if (isBlunder) "Big swing! " else ""
                return "$leadIn$missedDesc"
            }
        }

        // 6e. Concrete positional mistake (weakened king shield / self-inflicted pawn weakness)
        when (playedPositional) {
            is PositionalMotif.WeakensKingShield -> {
                return "Risky push — $san weakens the pawn shield around your king on ${sq(playedPositional.pawnSq)}.$bestSaveHint"
            }
            is PositionalMotif.SelfPawnWeakness -> {
                return "$san damages your structure by creating ${playedPositional.weakness} on ${sq(playedPositional.square)}.$bestSaveHint"
            }
            else -> Unit
        }

        // 6f. Refutation check / concrete Stockfish 19 reply with real eval swing context
        val swingStr = formatSwingTag(cpSwing, cpWhiteAfter, mateWhiteAfter)
        if (refutationSan != null && refutationMove != null) {
            val refGivesCheck = positionAfter.applyMove(refutationMove).isInCheck(mover)
            val refTarget = if (refutationMove.isEnPassant) Piece(mover, PieceType.PAWN) else positionAfter.pieceAt(refutationMove.to)
            return when {
                refTarget != null ->
                    "$san allows $refutationSan to snatch your ${pieceName(refTarget.type)} on ${sq(refutationMove.to)}$swingStr.$bestSaveHint"
                refGivesCheck ->
                    "$san surrenders the initiative — opponent strikes back with the check $refutationSan$swingStr.$bestSaveHint"
                isBlunder ->
                    "Rough blunder — $san hands over control after $refutationSan$swingStr.$bestSaveHint"
                isMistake ->
                    "$san loses the thread, letting the opponent seize the initiative with $refutationSan$swingStr.$bestSaveHint"
                else ->
                    "A bit imprecise — $san lets your opponent equalize cleanly with $refutationSan.$bestSaveHint"
            }
        }

        // Final graceful fallback with exact evaluation shift (never robotic)
        return when (classification) {
            MoveClassification.BLUNDER -> "Tough blunder — $san swings the evaluation sharply$swingStr.$bestSaveHint"
            MoveClassification.MISTAKE -> "$san drops a chunk of your advantage$swingStr.$bestSaveHint"
            else -> "$san is slightly passive and gives up a bit of control.$bestSaveHint"
        }
    }

    // ===================================================== VOICE & PHRASE BUILDERS

    private fun explainBookMove(
        before: ChessPosition,
        move: ChessMove,
        san: String,
        movedPiece: Piece?,
        capturedPiece: Piece?,
        positional: PositionalMotif?
    ): String {
        if (move.isCastling) {
            val side = if (Square.fileOf(move.to) == 6) "kingside" else "queenside"
            return "Textbook castling $side — tucking the king safely away and activating the rook."
        }
        if (capturedPiece != null) {
            return "Standard opening theory — recapturing on ${sq(move.to)} to keep your pieces flowing."
        }
        return when (positional) {
            is PositionalMotif.OpeningDevelopment -> if (positional.freesBishop != null) {
                "Classic book move — $san clears the diagonal for your ${positional.freesBishop} bishop."
            } else {
                "Solid development — bringing the ${pieceName(positional.pieceType)} to an active square on ${sq(positional.square)}."
            }
            is PositionalMotif.CenterControl ->
                "Fighting for the center right away with $san — textbook opening play."
            else -> if (movedPiece?.type == PieceType.PAWN) {
                "$san stays right in main-line theory and sets up smooth piece coordination."
            } else {
                "$san follows trusted opening theory and keeps the position balanced."
            }
        }
    }

    private fun describePlayedTactic(motif: TacticalMotif?): String? = when (motif) {
        is TacticalMotif.BackRankMate ->
            "sets up an unstoppable back-rank checkmate in ${motif.mateIn}"
        is TacticalMotif.ForcedMate ->
            "forces checkmate in ${motif.mateIn} moves"
        is TacticalMotif.Fork -> {
            val atk = pieceName(motif.attackerType)
            val t1 = pieceName(motif.target1.first)
            val t2 = pieceName(motif.target2.first)
            val winTail = motif.wonTarget?.let { " to win the ${pieceName(it)}" } ?: ""
            "lands a killer $atk fork on ${sq(motif.square)} hitting the $t1 and $t2$winTail"
        }
        is TacticalMotif.DiscoveredAttack -> if (motif.isCheck) {
            "unleashes a nasty discovered check from the ${pieceName(motif.sliderType)}"
        } else {
            "uncovers a sharp discovered attack on the ${pieceName(motif.targetType)} on ${sq(motif.targetSquare)}"
        }
        is TacticalMotif.Skewer ->
            "skewers the ${pieceName(motif.frontType)} on ${sq(motif.frontSquare)} to win the ${pieceName(motif.rearType)} behind it"
        is TacticalMotif.Pin -> if (motif.isAbsolute) {
            "pins the ${pieceName(motif.pinnedType)} on ${sq(motif.pinnedSquare)} straight to the king"
        } else {
            "pins the ${pieceName(motif.pinnedType)} on ${sq(motif.pinnedSquare)} against the ${pieceName(motif.behindType)}"
        }
        is TacticalMotif.OverloadedDefender ->
            "exploits the overloaded ${pieceName(motif.defenderType)} on ${sq(motif.defenderSquare)} to win the ${pieceName(motif.lostPieceType)}"
        is TacticalMotif.RemovingDefender ->
            "removes the defender on ${sq(motif.removedSquare)}, leaving the ${pieceName(motif.exposedType)} on ${sq(motif.exposedSquare)} defenseless"
        is TacticalMotif.TrappedPiece ->
            "traps the enemy ${pieceName(motif.trappedType)} on ${sq(motif.trappedSquare)} with nowhere safe to run"
        is TacticalMotif.BackRankThreat ->
            "invades the back rank on ${sq(motif.targetSquare)} with a dangerous mating threat"
        is TacticalMotif.PromotionThreat ->
            "promotes to a ${pieceName(motif.promoType)} on ${sq(motif.square)} to seal the deal"
        is TacticalMotif.CleanMaterialWin ->
            "wins the ${pieceName(motif.capturedType)} on ${sq(motif.square)} cleanly"
        is TacticalMotif.HangingPiece, null -> null
    }

    private fun describeAllowedRefutation(
        san: String,
        refutationTactic: TacticalMotif?,
        refutationSan: String?,
        isBlunder: Boolean
    ): String? {
        val prefix = if (isBlunder) "Ouch — $san" else "$san"
        return when (refutationTactic) {
            is TacticalMotif.BackRankMate ->
                "$prefix leaves your back rank wide open to mate in ${refutationTactic.mateIn} starting with ${refutationTactic.triggerSan}."
            is TacticalMotif.ForcedMate ->
                "$prefix walks into a forced checkmate in ${refutationTactic.mateIn} starting with ${refutationTactic.triggerSan}."
            is TacticalMotif.Fork -> {
                val atk = pieceName(refutationTactic.attackerType)
                val t1 = pieceName(refutationTactic.target1.first)
                val t2 = pieceName(refutationTactic.target2.first)
                val winPart = refutationTactic.wonTarget?.let { ", winning the ${pieceName(it)}" } ?: ""
                "$prefix allows a $atk fork with ${refutationTactic.triggerSan} hitting your $t1 and $t2$winPart."
            }
            is TacticalMotif.DiscoveredAttack -> if (refutationTactic.isCheck) {
                "$prefix walks right into a discovered check after ${refutationTactic.triggerSan}."
            } else {
                "$prefix allows a discovered attack with ${refutationTactic.triggerSan} targeting your ${pieceName(refutationTactic.targetType)} on ${sq(refutationTactic.targetSquare)}."
            }
            is TacticalMotif.Skewer ->
                "$prefix allows ${refutationTactic.triggerSan}, skewering your ${pieceName(refutationTactic.frontType)} and winning the ${pieceName(refutationTactic.rearType)} on ${sq(refutationTactic.rearSquare)}."
            is TacticalMotif.Pin -> if (refutationTactic.isAbsolute) {
                "$prefix runs into a nasty pin with ${refutationTactic.triggerSan}, freezing your ${pieceName(refutationTactic.pinnedType)} on ${sq(refutationTactic.pinnedSquare)} to your king."
            } else {
                "$prefix lets ${refutationTactic.triggerSan} pin your ${pieceName(refutationTactic.pinnedType)} on ${sq(refutationTactic.pinnedSquare)} against your ${pieceName(refutationTactic.behindType)}."
            }
            is TacticalMotif.OverloadedDefender ->
                "$prefix leaves your ${pieceName(refutationTactic.defenderType)} on ${sq(refutationTactic.defenderSquare)} overloaded — ${refutationTactic.triggerSan} wins your ${pieceName(refutationTactic.lostPieceType)}."
            is TacticalMotif.RemovingDefender ->
                "$prefix lets ${refutationTactic.triggerSan} remove the defender on ${sq(refutationTactic.removedSquare)}, exposing your ${pieceName(refutationTactic.exposedType)} on ${sq(refutationTactic.exposedSquare)}."
            is TacticalMotif.TrappedPiece ->
                "$prefix traps your ${pieceName(refutationTactic.trappedType)} on ${sq(refutationTactic.trappedSquare)} with no safe escape."
            is TacticalMotif.BackRankThreat ->
                "$prefix invites a dangerous back-rank invasion via ${refutationTactic.triggerSan}."
            is TacticalMotif.HangingPiece -> {
                val pieceWord = pieceName(refutationTactic.pieceType)
                val sqName = sq(refutationTactic.square)
                val cap = refutationTactic.captureSan?.let { " — $it just takes it for free" }
                    ?: refutationSan?.let { " after $it" }
                    ?: ""
                "$prefix hangs your $pieceWord on $sqName$cap."
            }
            is TacticalMotif.PromotionThreat ->
                "$prefix lets the opponent promote with ${refutationTactic.triggerSan}."
            is TacticalMotif.CleanMaterialWin ->
                "$prefix drops your ${pieceName(refutationTactic.capturedType)} on ${sq(refutationTactic.square)} to ${refutationTactic.triggerSan}."
            null -> null
        }
    }

    private fun describeMissedOpportunity(bestSan: String?, bestTactic: TacticalMotif?): String? {
        val mv = bestSan ?: return null
        return when (bestTactic) {
            is TacticalMotif.BackRankMate ->
                "You missed a forced back-rank mate in ${bestTactic.mateIn} starting with $mv!"
            is TacticalMotif.ForcedMate ->
                "You missed a forced checkmate in ${bestTactic.mateIn} — $mv wraps up the game."
            is TacticalMotif.Fork -> {
                val t1 = pieceName(bestTactic.target1.first)
                val t2 = pieceName(bestTactic.target2.first)
                "You missed a winning tactic — playing $mv forks the $t1 and $t2!"
            }
            is TacticalMotif.DiscoveredAttack -> if (bestTactic.isCheck) {
                "You missed a crushing discovered check — $mv unleashes the ${pieceName(bestTactic.sliderType)}!"
            } else {
                "You missed a sharp discovered attack — $mv uncovers an attack on the ${pieceName(bestTactic.targetType)} on ${sq(bestTactic.targetSquare)}."
            }
            is TacticalMotif.Skewer ->
                "You missed a winning skewer — $mv attacks the ${pieceName(bestTactic.frontType)} and picks up the ${pieceName(bestTactic.rearType)} behind it."
            is TacticalMotif.Pin -> if (bestTactic.isAbsolute) {
                "You missed a killer pin — $mv pins the ${pieceName(bestTactic.pinnedType)} on ${sq(bestTactic.pinnedSquare)} to the king."
            } else {
                "You missed a strong pin — $mv ties down the ${pieceName(bestTactic.pinnedType)} on ${sq(bestTactic.pinnedSquare)}."
            }
            is TacticalMotif.OverloadedDefender ->
                "You missed an overload tactic — $mv exploits the overworked ${pieceName(bestTactic.defenderType)} on ${sq(bestTactic.defenderSquare)}."
            is TacticalMotif.RemovingDefender ->
                "You missed removing the defender — $mv knocks out the guard on ${sq(bestTactic.removedSquare)} to win the ${pieceName(bestTactic.exposedType)}."
            is TacticalMotif.TrappedPiece ->
                "You missed a chance to trap their ${pieceName(bestTactic.trappedType)} on ${sq(bestTactic.trappedSquare)} with $mv!"
            is TacticalMotif.BackRankThreat ->
                "You missed a deadly back-rank raid starting with $mv."
            is TacticalMotif.CleanMaterialWin ->
                "You missed winning the ${pieceName(bestTactic.capturedType)} on ${sq(bestTactic.square)} cleanly with $mv."
            is TacticalMotif.PromotionThreat ->
                "You missed promoting immediately with $mv!"
            else -> null
        }
    }

    private fun describePositionalPositive(motif: PositionalMotif?, san: String): String? = when (motif) {
        is PositionalMotif.CastlingSafety ->
            "gets your king out of the center and connects your rooks"
        is PositionalMotif.RookOnSeventh ->
            "plants the rook on the 7th rank at ${sq(motif.square)}, putting serious pressure on enemy pawns"
        is PositionalMotif.PassedPawnPush ->
            if (motif.rankToPromote <= 2) {
                "pushes a dangerous passed pawn to ${sq(motif.square)}, just steps from queening"
            } else {
                "advances your passed pawn to ${sq(motif.square)} to tie down enemy pieces"
            }
        is PositionalMotif.SimplificationWhenAhead ->
            "smartly trades ${pieceName(motif.tradedType)}s on ${sq(motif.square)} while ahead in material to kill counterplay"
        is PositionalMotif.RescueAttackedPiece ->
            "saves the threatened ${pieceName(motif.pieceType)} by relocating it safely to ${sq(motif.toSq)}"
        is PositionalMotif.OpenFileControl ->
            if (motif.isFullyOpen) "seizes the open ${motif.fileChar}-file for your rook"
            else "claims the semi-open ${motif.fileChar}-file to pressure the opponent"
        is PositionalMotif.EndgameKingActivity ->
            "activates your king to ${sq(motif.square)} — a huge asset in the endgame"
        is PositionalMotif.OpeningDevelopment -> if (motif.freesBishop != null) {
            "opens the diagonal for your ${motif.freesBishop} bishop"
        } else {
            "develops the ${pieceName(motif.pieceType)} to an active square on ${sq(motif.square)}"
        }
        is PositionalMotif.CenterControl ->
            "stakes a claim in the center on ${sq(motif.square)}"
        is PositionalMotif.InflictsPawnWeakness ->
            "saddles your opponent with ${motif.weakness} around ${sq(motif.square)}"
        is PositionalMotif.ActiveOutpost ->
            "anchors your ${pieceName(motif.pieceType)} on a dream outpost at ${sq(motif.square)}"
        is PositionalMotif.SpaceGain ->
            "gains useful space on ${sq(motif.square)} and restricts enemy pieces"
        is PositionalMotif.SelfPawnWeakness, is PositionalMotif.WeakensKingShield, null -> null
    }

    private fun buildQuietBestCommentary(
        posBefore: ChessPosition,
        posAfter: ChessPosition,
        move: ChessMove,
        san: String,
        movedPiece: Piece?,
        cpMoverAfter: Int?,
        bestPvUci: List<String>
    ): String {
        val pieceWord = movedPiece?.let { pieceName(it.type) } ?: "piece"
        val dest = sq(move.to)
        val pvFollow = StockfishUciGuard.simulateValidPv(posBefore, bestPvUci, maxPlies = 3)
        val followPlan = if (pvFollow.size >= 3) {
            val thirdMove = pvFollow[2].first
            val thirdPosBefore = pvFollow[1].second
            val thirdSan = thirdPosBefore.moveToSan(thirdMove)
            " preparing ideas like $thirdSan"
        } else ""

        return when {
            posBefore.isInCheck(posBefore.sideToMove) ->
                "Clean escape — $san gets your king out of check safely and keeps you in the fight."
            cpMoverAfter != null && cpMoverAfter >= 220 ->
                "Clinical technique — $san improves your $pieceWord on $dest$followPlan to press the winning edge."
            cpMoverAfter != null && cpMoverAfter <= -180 ->
                "Stubborn defense — $san is the most resilient move on $dest, keeping maximum counterplay alive."
            movedPiece?.type == PieceType.KING ->
                "Smart prophylaxis — $san tucks the king to a safer square on $dest$followPlan."
            else ->
                "Accurate move — $san improves your $pieceWord on $dest$followPlan and keeps the position humming."
        }
    }

    private fun buildMissedBestHint(bestSan: String?, bestTactic: TacticalMotif?, concise: Boolean): String {
        if (bestSan == null) return ""
        return when (bestTactic) {
            is TacticalMotif.Fork -> " $bestSan was sharper, setting up a fork on ${sq(bestTactic.square)}."
            is TacticalMotif.Pin -> " $bestSan was stronger, pinning the ${pieceName(bestTactic.pinnedType)}."
            is TacticalMotif.CleanMaterialWin -> " $bestSan won the ${pieceName(bestTactic.capturedType)} cleanly."
            else -> if (concise) " $bestSan was slightly sharper." else " Playing $bestSan kept much tighter control."
        }
    }

    private fun buildBetterAlternativeSentence(bestSan: String?, bestTactic: TacticalMotif?, severe: Boolean): String {
        if (bestSan == null) return ""
        return when (bestTactic) {
            is TacticalMotif.Fork ->
                " Instead, $bestSan forked the ${pieceName(bestTactic.target1.first)} and ${pieceName(bestTactic.target2.first)}!"
            is TacticalMotif.ForcedMate ->
                " Instead, $bestSan forced mate in ${bestTactic.mateIn}!"
            is TacticalMotif.Pin ->
                " Playing $bestSan pinned the ${pieceName(bestTactic.pinnedType)} instead."
            is TacticalMotif.CleanMaterialWin ->
                " Playing $bestSan won the ${pieceName(bestTactic.capturedType)} instead."
            else -> if (severe) " Playing $bestSan kept everything solid." else " $bestSan was more accurate."
        }
    }

    private fun ensureClauseVerb(clause: String): String = clause

    private fun sq(square: Int): String = Square.toAlgebraic(square)

    private fun pieceName(type: PieceType): String = when (type) {
        PieceType.PAWN -> "pawn"
        PieceType.KNIGHT -> "knight"
        PieceType.BISHOP -> "bishop"
        PieceType.ROOK -> "rook"
        PieceType.QUEEN -> "queen"
        PieceType.KING -> "king"
    }

    private fun formatSwingTag(cpSwing: Int?, cpWhiteAfter: Int?, mateWhiteAfter: Int?): String {
        if (mateWhiteAfter != null) {
            return if (mateWhiteAfter > 0) " (M$mateWhiteAfter)" else " (-M${abs(mateWhiteAfter)})"
        }
        if (cpSwing != null && cpSwing >= 150) {
            return " (dropping ~${"%.1f".format(cpSwing / 100.0)} pawns)"
        }
        val cp = cpWhiteAfter ?: return ""
        val sign = if (cp > 0) "+" else ""
        return " ($sign${"%.2f".format(cp / 100.0)})"
    }
}
