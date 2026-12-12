package com.offlinechess.review.analysis

import com.offlinechess.review.chess.ChessMove
import com.offlinechess.review.chess.ChessPosition
import com.offlinechess.review.chess.Piece
import com.offlinechess.review.chess.PieceColor
import com.offlinechess.review.chess.PieceType
import com.offlinechess.review.chess.Square
import com.offlinechess.review.engine.StockfishUciGuard
import kotlin.math.abs

/**
 * Deterministic chess tactics & positional pattern detector built on top of Stockfish 19
 * principal variation (PV) lines. Every detected motif is strictly verified against legal
 * board geometry and SEE/PV simulation so commentary always references real pieces and squares.
 */
object TacticalPatternAnalyzer {

    sealed class TacticalMotif(val priority: Int) {
        data class BackRankMate(val mateIn: Int, val triggerSan: String, val square: Int) : TacticalMotif(100)
        data class ForcedMate(val mateIn: Int, val triggerSan: String) : TacticalMotif(96)
        data class Fork(
            val attackerType: PieceType,
            val square: Int,
            val triggerSan: String,
            val target1: Pair<PieceType, Int>,
            val target2: Pair<PieceType, Int>,
            val wonTarget: PieceType? = null
        ) : TacticalMotif(90)

        data class DiscoveredAttack(
            val sliderType: PieceType,
            val targetType: PieceType,
            val targetSquare: Int,
            val isCheck: Boolean,
            val triggerSan: String
        ) : TacticalMotif(86)

        data class Skewer(
            val attackerType: PieceType,
            val frontType: PieceType,
            val frontSquare: Int,
            val rearType: PieceType,
            val rearSquare: Int,
            val triggerSan: String
        ) : TacticalMotif(84)

        data class Pin(
            val pinnerType: PieceType,
            val pinnedType: PieceType,
            val pinnedSquare: Int,
            val behindType: PieceType,
            val behindSquare: Int,
            val isAbsolute: Boolean,
            val triggerSan: String
        ) : TacticalMotif(80)

        data class OverloadedDefender(
            val defenderType: PieceType,
            val defenderSquare: Int,
            val lostPieceType: PieceType,
            val lostSquare: Int,
            val triggerSan: String
        ) : TacticalMotif(78)

        data class RemovingDefender(
            val removedType: PieceType,
            val removedSquare: Int,
            val exposedType: PieceType,
            val exposedSquare: Int,
            val triggerSan: String
        ) : TacticalMotif(76)

        data class TrappedPiece(
            val trappedType: PieceType,
            val trappedSquare: Int,
            val triggerSan: String
        ) : TacticalMotif(74)

        data class BackRankThreat(
            val attackerType: PieceType,
            val targetSquare: Int,
            val triggerSan: String
        ) : TacticalMotif(72)

        data class HangingPiece(
            val pieceType: PieceType,
            val square: Int,
            val captureSan: String?
        ) : TacticalMotif(70)

        data class CleanMaterialWin(
            val capturedType: PieceType,
            val square: Int,
            val triggerSan: String,
            val seeGainCp: Int
        ) : TacticalMotif(62)

        data class PromotionThreat(
            val promoType: PieceType,
            val square: Int,
            val triggerSan: String
        ) : TacticalMotif(66)
    }

    sealed class PositionalMotif(val priority: Int) {
        data class CastlingSafety(val isKingside: Boolean) : PositionalMotif(58)
        data class RookOnSeventh(val square: Int) : PositionalMotif(56)
        data class PassedPawnPush(val square: Int, val rankToPromote: Int) : PositionalMotif(54)
        data class SimplificationWhenAhead(val tradedType: PieceType, val square: Int) : PositionalMotif(52)
        data class RescueAttackedPiece(val pieceType: PieceType, val fromSq: Int, val toSq: Int) : PositionalMotif(51)
        data class OpenFileControl(val fileChar: Char, val isFullyOpen: Boolean) : PositionalMotif(48)
        data class EndgameKingActivity(val square: Int) : PositionalMotif(47)
        data class OpeningDevelopment(val pieceType: PieceType, val square: Int, val freesBishop: String? = null) : PositionalMotif(45)
        data class CenterControl(val pieceType: PieceType, val square: Int) : PositionalMotif(43)
        data class InflictsPawnWeakness(val weakness: String, val square: Int) : PositionalMotif(42)
        data class SelfPawnWeakness(val weakness: String, val square: Int) : PositionalMotif(41)
        data class WeakensKingShield(val pawnSq: Int) : PositionalMotif(44)
        data class ActiveOutpost(val pieceType: PieceType, val square: Int) : PositionalMotif(38)
        data class SpaceGain(val square: Int) : PositionalMotif(34)
    }

    /**
     * Analyzes a single move AND its Stockfish 19 continuation [pvUci] (whose first token may
     * match [move] or start immediately after [move]) to find the sharpest concrete tactical motif.
     */
    fun detectPrimaryTactic(
        posBefore: ChessPosition,
        move: ChessMove,
        pvUci: List<String>,
        mateForMover: Int? = null
    ): TacticalMotif? {
        val mover = posBefore.sideToMove
        val opp = mover.opposite()
        val movedPiece = posBefore.pieceAt(move.from) ?: return null
        val san = posBefore.moveToSan(move)
        val posAfter = posBefore.applyMove(move)
        val motifs = mutableListOf<TacticalMotif>()

        // Simulate Stockfish 19's PV starting from posBefore (if pv starts with move) or posAfter
        val pvSteps: List<Pair<ChessMove, ChessPosition>> = if (pvUci.firstOrNull() == move.toUci()) {
            StockfishUciGuard.simulateValidPv(posBefore, pvUci, maxPlies = 6)
        } else {
            listOf(move to posAfter) + StockfishUciGuard.simulateValidPv(posAfter, pvUci, maxPlies = 5)
        }

        // 1. Forced Mate & Back-Rank Mate Detection
        val isDirectMate = posAfter.legalMoves().isEmpty() && posAfter.isInCheck(opp)
        if (isDirectMate || (mateForMover != null && mateForMover in 1..6)) {
            val mateIn = if (isDirectMate) 1 else mateForMover!!
            val lastStep = pvSteps.lastOrNull()
            val posBeforeLastStep = if (pvSteps.size >= 2) pvSteps[pvSteps.lastIndex - 1].second else posBefore
            val isBackRank = isBackRankMateGeometry(posAfter, opp, movedPiece.type, move.to) ||
                (lastStep != null && isBackRankMateGeometry(
                    lastStep.second,
                    opp,
                    posBeforeLastStep.pieceAt(lastStep.first.from)?.type ?: movedPiece.type,
                    lastStep.first.to
                ))
            if (isBackRank) {
                motifs += TacticalMotif.BackRankMate(mateIn, san, move.to)
            } else {
                motifs += TacticalMotif.ForcedMate(mateIn, san)
            }
        }

        // 2. Promotion / Immediate Queening in Move or PV
        if (move.promotion != null) {
            motifs += TacticalMotif.PromotionThreat(move.promotion, move.to, san)
        }

        // 3. Direct Fork / Double Attack (on move 1, or on mover's second PV move!)
        detectFork(posBefore, posAfter, move, san, pvSteps)?.let { motifs += it }
        if (pvSteps.size >= 3) {
            val step2Before = pvSteps[1].second
            val step2Move = pvSteps[2].first
            val step2After = pvSteps[2].second
            if (step2Before.sideToMove == mover) {
                detectFork(step2Before, step2After, step2Move, step2Before.moveToSan(step2Move), pvSteps.drop(2))
                    ?.let { motifs += it }
            }
        }

        // 4. Discovered Attack / Discovered Check
        detectDiscoveredAttack(posBefore, posAfter, move, san)?.let { motifs += it }

        // 5. Skewer (higher-value piece in front of valuable rear piece)
        detectSkewer(posBefore, posAfter, move, san, pvSteps)?.let { motifs += it }

        // 6. Pin (absolute pin to King or high-value relative pin)
        detectPin(posBefore, posAfter, move, san)?.let { motifs += it }

        // 7. Overloaded Defender & Removing the Defender
        detectOverloadedDefender(posBefore, posAfter, move, san, pvSteps)?.let { motifs += it }
        detectRemovingDefender(posBefore, posAfter, move, san, pvSteps)?.let { motifs += it }

        // 8. Back-Rank Threat (heavy piece penetrates rank 1/8 giving check to boxed-in king)
        if (isBackRankMateGeometry(posAfter, opp, movedPiece.type, move.to)) {
            motifs += TacticalMotif.BackRankThreat(movedPiece.type, move.to, san)
        }

        // 9. Trapped Opponent Piece
        detectTrappedEnemyPiece(posBefore, posAfter, move, san)?.let { motifs += it }

        // 10. Clean Material Win via SEE (direct capture)
        val captured = if (move.isEnPassant) Piece(opp, PieceType.PAWN) else posBefore.pieceAt(move.to)
        if (captured != null) {
            val see = posBefore.staticExchangeEval(move)
            if (see >= 150 || (captured.type != PieceType.PAWN && see >= 90)) {
                motifs += TacticalMotif.CleanMaterialWin(captured.type, move.to, san, see)
            }
        }

        return motifs.maxByOrNull { it.priority }
    }

    /**
     * Checks what Stockfish 19's refutation PV (played by the opponent starting from [posAfter])
     * accomplishes against [mover] — forks allowed, pins walked into, hanging pieces snatched,
     * trapped friendly pieces, overloaded defenders, or forced mate!
     */
    fun detectRefutationTactic(
        posBefore: ChessPosition,
        posAfter: ChessPosition,
        playedMove: ChessMove,
        refutationPvUci: List<String>,
        mateAgainstMover: Int?
    ): TacticalMotif? {
        val mover = posBefore.sideToMove
        val firstRefMove = refutationPvUci.firstOrNull()?.let { posAfter.uciToMove(it) }
        val firstRefSan = firstRefMove?.let { posAfter.moveToSan(it) }

        // 1. Check if Stockfish 19's refutation itself executes a sharp motif (fork, pin, skewer, discovered, mate, removing defender)
        val refMotif = if (firstRefMove != null) {
            detectPrimaryTactic(
                posBefore = posAfter,
                move = firstRefMove,
                pvUci = refutationPvUci,
                mateForMover = mateAgainstMover
            )
        } else if (mateAgainstMover != null && mateAgainstMover > 0) {
            TacticalMotif.ForcedMate(mateAgainstMover, "")
        } else {
            null
        }

        // 2. Check if the played move walked a piece into being trapped or left a piece newly hanging
        val newlyHanging = findWorstNewlyHangingPiece(posBefore, posAfter, playedMove, mover)
        val trappedOwn = detectSelfTrappedPiece(posBefore, posAfter, playedMove, mover, firstRefSan ?: "")

        val candidates = mutableListOf<TacticalMotif>()
        if (refMotif != null) candidates += refMotif
        if (trappedOwn != null) candidates += trappedOwn
        if (newlyHanging != null) {
            val (sq, piece) = newlyHanging
            // If refutation immediately captures that exact hanging piece, boost HangingPiece specificity
            val refCapturesIt = firstRefMove != null && firstRefMove.to == sq
            candidates += TacticalMotif.HangingPiece(
                pieceType = piece.type,
                square = sq,
                captureSan = if (refCapturesIt) firstRefSan else null
            )
        }

        // Prefer concrete named tactical motifs (Mate/Fork/Discovered/Skewer/Pin/Overloaded/Removing/Trapped)
        // over generic CleanMaterialWin, and prefer HangingPiece when a piece was blatantly dropped en prise!
        val best = candidates.maxByOrNull { motif ->
            when (motif) {
                is TacticalMotif.HangingPiece -> if (motif.captureSan != null) 83 else 75
                else -> motif.priority
            }
        }
        return best
    }

    /**
     * Detects concrete positional, structural, and game-phase concepts for [move].
     */
    fun detectPositionalMotif(
        posBefore: ChessPosition,
        posAfter: ChessPosition,
        move: ChessMove,
        cpMoverBefore: Int?,
        isBadMove: Boolean
    ): PositionalMotif? {
        val mover = posBefore.sideToMove
        val opp = mover.opposite()
        val movedPiece = posBefore.pieceAt(move.from) ?: return null
        val captured = if (move.isEnPassant) Piece(opp, PieceType.PAWN) else posBefore.pieceAt(move.to)
        val totalMaterial = posBefore.materialScore(PieceColor.WHITE) + posBefore.materialScore(PieceColor.BLACK)
        val isEndgame = totalMaterial <= 2600
        val isOpening = posBefore.fullMoveNumber <= 12

        val motifs = mutableListOf<PositionalMotif>()

        // Bad positional mistakes: weakening king shelter or ruining own pawn structure
        if (isBadMove) {
            if (movedPiece.type == PieceType.PAWN && weakensCastledKingShield(posBefore, move, mover)) {
                motifs += PositionalMotif.WeakensKingShield(move.to)
            }
            if (movedPiece.type == PieceType.PAWN) {
                val createdDoubled = countPawnsOnFile(posAfter, Square.fileOf(move.to), mover) >
                    countPawnsOnFile(posBefore, Square.fileOf(move.to), mover) &&
                    countPawnsOnFile(posAfter, Square.fileOf(move.to), mover) >= 2
                val createdIsolated = isIsolatedPawn(posAfter, move.to, mover) &&
                    !isIsolatedPawn(posBefore, move.from, mover)
                when {
                    createdDoubled -> motifs += PositionalMotif.SelfPawnWeakness("doubled pawns", move.to)
                    createdIsolated -> motifs += PositionalMotif.SelfPawnWeakness("an isolated pawn", move.to)
                }
            }
            return motifs.maxByOrNull { it.priority }
        }

        // 1. Castling for king safety
        if (move.isCastling) {
            val kingside = Square.fileOf(move.to) == 6
            motifs += PositionalMotif.CastlingSafety(kingside)
        }

        // 2. Smart simplification when clearly ahead in material
        val materialLead = posBefore.materialScore(mover) - posBefore.materialScore(opp)
        if (captured != null &&
            captured.type != PieceType.PAWN &&
            (materialLead >= 200 || (cpMoverBefore != null && cpMoverBefore >= 220)) &&
            abs(captured.type.materialValue - movedPiece.type.materialValue) <= 50
        ) {
            motifs += PositionalMotif.SimplificationWhenAhead(captured.type, move.to)
        }

        // 3. Rook landing on the 7th rank (or 2nd rank for Black)
        if (movedPiece.type == PieceType.ROOK) {
            val seventhRank = if (mover == PieceColor.WHITE) 6 else 1
            if (Square.rankOf(move.to) == seventhRank && Square.rankOf(move.from) != seventhRank) {
                motifs += PositionalMotif.RookOnSeventh(move.to)
            } else {
                val file = Square.fileOf(move.to)
                val ownPawns = countPawnsOnFile(posAfter, file, mover)
                val oppPawns = countPawnsOnFile(posAfter, file, opp)
                if (ownPawns == 0 && Square.fileOf(move.from) != file) {
                    motifs += PositionalMotif.OpenFileControl(('a'.code + file).toChar(), oppPawns == 0)
                }
            }
        }

        // 4. Rescuing an attacked piece
        if (movedPiece.type != PieceType.KING && movedPiece.type != PieceType.PAWN) {
            val expBefore = posBefore.defenderExposureOnSquare(move.from, mover)
            val expAfter = posAfter.defenderExposureOnSquare(move.to, mover)
            if (expBefore >= 200 && expAfter < 100) {
                motifs += PositionalMotif.RescueAttackedPiece(movedPiece.type, move.from, move.to)
            }
        }

        // 5. Passed pawn creation / advance
        if (movedPiece.type == PieceType.PAWN && isPassedPawn(posAfter, move.to, mover)) {
            val r = Square.rankOf(move.to)
            val dist = if (mover == PieceColor.WHITE) 7 - r else r
            if (dist <= 4) {
                motifs += PositionalMotif.PassedPawnPush(move.to, dist)
            }
        }

        // 6. Inflicting doubled or isolated pawns via capture
        if (captured != null && captured.type != PieceType.PAWN) {
            // Check if opponent's only reasonable recapture creates doubled pawns
            val oppRecaptures = posAfter.legalMoves().filter { it.to == move.to && posAfter.pieceAt(it.from)?.type == PieceType.PAWN }
            if (oppRecaptures.isNotEmpty()) {
                val afterRecap = posAfter.applyMove(oppRecaptures.first())
                if (countPawnsOnFile(afterRecap, Square.fileOf(move.to), opp) >= 2) {
                    motifs += PositionalMotif.InflictsPawnWeakness("doubled pawns", move.to)
                }
            }
        }

        // 7. Endgame king centralization / activity
        if (movedPiece.type == PieceType.KING && isEndgame) {
            val distBefore = centerDistance(move.from)
            val distAfter = centerDistance(move.to)
            if (distAfter < distBefore || distAfter <= 2.5f) {
                motifs += PositionalMotif.EndgameKingActivity(move.to)
            }
        }

        // 8. Opening development & freeing bishops
        val homeRank = if (mover == PieceColor.WHITE) 0 else 7
        if (isOpening && (movedPiece.type == PieceType.KNIGHT || movedPiece.type == PieceType.BISHOP) &&
            Square.rankOf(move.from) == homeRank
        ) {
            motifs += PositionalMotif.OpeningDevelopment(movedPiece.type, move.to)
        }
        if (isOpening && movedPiece.type == PieceType.PAWN) {
            val openedBishop = freesBishopDiagonal(posBefore, move, mover)
            if (openedBishop != null) {
                motifs += PositionalMotif.OpeningDevelopment(PieceType.PAWN, move.to, freesBishop = openedBishop)
            } else if (Square.fileOf(move.to) in 3..4) {
                motifs += PositionalMotif.CenterControl(PieceType.PAWN, move.to)
            }
        }

        // 9. Active minor-piece outpost / central square control
        if (movedPiece.type == PieceType.KNIGHT || movedPiece.type == PieceType.BISHOP || movedPiece.type == PieceType.QUEEN) {
            val f = Square.fileOf(move.to)
            val r = Square.rankOf(move.to)
            if (f in 2..5 && r in 2..5) {
                if (movedPiece.type == PieceType.KNIGHT && isOutpostSquare(posAfter, move.to, mover)) {
                    motifs += PositionalMotif.ActiveOutpost(PieceType.KNIGHT, move.to)
                } else {
                    motifs += PositionalMotif.CenterControl(movedPiece.type, move.to)
                }
            }
        }

        // 10. Flank/central pawn space gain
        if (movedPiece.type == PieceType.PAWN) {
            val r = Square.rankOf(move.to)
            val advanced = (mover == PieceColor.WHITE && r >= 3) || (mover == PieceColor.BLACK && r <= 4)
            if (advanced) {
                motifs += PositionalMotif.SpaceGain(move.to)
            }
        }

        return motifs.maxByOrNull { it.priority }
    }

    // ===================================================== TACTICAL DETECTORS

    private fun detectFork(
        posBefore: ChessPosition,
        posAfter: ChessPosition,
        move: ChessMove,
        san: String,
        pvSteps: List<Pair<ChessMove, ChessPosition>>
    ): TacticalMotif.Fork? {
        val mover = posBefore.sideToMove
        val opp = mover.opposite()
        val piece = posAfter.pieceAt(move.to) ?: return null
        if (piece.type == PieceType.KING) return null

        // Moving piece shouldn't simply be immediately captured for free unless it's a check/forcing sac
        val moverSee = posBefore.staticExchangeEval(move)
        if (moverSee < -250 && !posAfter.isInCheck(opp)) return null

        val attackedSquares = directAttacksFrom(posAfter, move.to, piece)
        val valuableTargets = mutableListOf<Pair<PieceType, Int>>()

        for (sq in attackedSquares) {
            val target = posAfter.pieceAt(sq) ?: continue
            if (target.color != opp) continue
            val isKing = target.type == PieceType.KING
            val higherValue = target.type.materialValue > piece.type.materialValue + 40
            val undefended = !posAfter.isSquareAttackedBy(sq, opp)
            val capturedLaterInPv = pvSteps.drop(1).any { (m, _) -> m.to == sq }
            if (isKing || (target.type != PieceType.PAWN && (higherValue || undefended || capturedLaterInPv))) {
                valuableTargets += target.type to sq
            }
        }

        if (valuableTargets.size < 2) return null

        // Sort targets by prestige (King > Queen > Rook > Bishop > Knight)
        val sorted = valuableTargets.sortedByDescending { targetSortRank(it.first) }
        val t1 = sorted[0]
        val t2 = sorted[1]

        // Require at least one high-value target (King/Queen/Rook) or both undefended/higher-value
        val strongFork = t1.first == PieceType.KING ||
            t1.first == PieceType.QUEEN ||
            t1.first == PieceType.ROOK ||
            piece.type == PieceType.PAWN ||
            piece.type == PieceType.KNIGHT
        if (!strongFork) return null

        // Check if Stockfish PV captures one of the forked pieces shortly after
        val wonTarget = pvSteps.drop(1).firstOrNull { (m, _) ->
            m.to == t1.second || m.to == t2.second
        }?.let { (m, _) ->
            if (m.to == t1.second) t1.first else t2.first
        }

        return TacticalMotif.Fork(
            attackerType = piece.type,
            square = move.to,
            triggerSan = san,
            target1 = t1,
            target2 = t2,
            wonTarget = wonTarget
        )
    }

    private fun detectDiscoveredAttack(
        posBefore: ChessPosition,
        posAfter: ChessPosition,
        move: ChessMove,
        san: String
    ): TacticalMotif.DiscoveredAttack? {
        val mover = posBefore.sideToMove
        val opp = mover.opposite()
        val fromF = Square.fileOf(move.from)
        val fromR = Square.rankOf(move.from)

        var best: TacticalMotif.DiscoveredAttack? = null
        var bestScore = 0

        for (dirIdx in ALL_DF.indices) {
            val df = ALL_DF[dirIdx]
            val dr = ALL_DR[dirIdx]
            val isDiag = df != 0 && dr != 0

            // Look backward along (-df, -dr) from move.from for a friendly slider that was blocked by move.from
            val sliderSq = firstPieceAlongRay(posAfter, fromF, fromR, -df, -dr) ?: continue
            val slider = posAfter.pieceAt(sliderSq) ?: continue
            if (slider.color != mover) continue
            val matchesRay = when (slider.type) {
                PieceType.BISHOP -> isDiag
                PieceType.ROOK -> !isDiag
                PieceType.QUEEN -> true
                else -> false
            }
            if (!matchesRay) continue

            // Look forward along (+df, +dr) from move.from in posAfter (if moved piece stayed on ray, it's still blocked!)
            val targetSq = firstPieceAlongRay(posAfter, fromF, fromR, df, dr) ?: continue
            if (targetSq == move.to) continue
            val target = posAfter.pieceAt(targetSq) ?: continue
            if (target.color != opp) continue

            val isDiscoveredCheck = target.type == PieceType.KING
            val valuableHit = target.type.materialValue >= 320 &&
                (target.type.materialValue > slider.type.materialValue || !posAfter.isSquareAttackedBy(targetSq, opp))

            if (isDiscoveredCheck || valuableHit) {
                val score = if (isDiscoveredCheck) 10_000 else target.type.materialValue
                if (score > bestScore) {
                    bestScore = score
                    best = TacticalMotif.DiscoveredAttack(
                        sliderType = slider.type,
                        targetType = target.type,
                        targetSquare = targetSq,
                        isCheck = isDiscoveredCheck,
                        triggerSan = san
                    )
                }
            }
        }
        return best
    }

    private fun detectPin(
        posBefore: ChessPosition,
        posAfter: ChessPosition,
        move: ChessMove,
        san: String
    ): TacticalMotif.Pin? {
        val mover = posBefore.sideToMove
        val opp = mover.opposite()
        val piece = posAfter.pieceAt(move.to) ?: return null
        if (piece.type != PieceType.BISHOP && piece.type != PieceType.ROOK && piece.type != PieceType.QUEEN) return null

        val dirs = sliderDirectionsFor(piece.type)
        val f0 = Square.fileOf(move.to)
        val r0 = Square.rankOf(move.to)

        var bestPin: TacticalMotif.Pin? = null
        var bestScore = 0

        for ((df, dr) in dirs) {
            val firstSq = firstPieceAlongRay(posAfter, f0, r0, df, dr) ?: continue
            val firstPiece = posAfter.pieceAt(firstSq) ?: continue
            if (firstPiece.color != opp || firstPiece.type == PieceType.KING) continue

            val secondSq = firstPieceAlongRay(posAfter, Square.fileOf(firstSq), Square.rankOf(firstSq), df, dr) ?: continue
            val secondPiece = posAfter.pieceAt(secondSq) ?: continue
            if (secondPiece.color != opp) continue

            val isAbsolute = secondPiece.type == PieceType.KING
            val isStrongRelative = secondPiece.type.materialValue >= firstPiece.type.materialValue + 180 &&
                secondPiece.type.materialValue >= PieceType.ROOK.materialValue

            if (isAbsolute || isStrongRelative) {
                val score = if (isAbsolute) 10_000 + firstPiece.type.materialValue else secondPiece.type.materialValue
                if (score > bestScore) {
                    bestScore = score
                    bestPin = TacticalMotif.Pin(
                        pinnerType = piece.type,
                        pinnedType = firstPiece.type,
                        pinnedSquare = firstSq,
                        behindType = secondPiece.type,
                        behindSquare = secondSq,
                        isAbsolute = isAbsolute,
                        triggerSan = san
                    )
                }
            }
        }
        return bestPin
    }

    private fun detectSkewer(
        posBefore: ChessPosition,
        posAfter: ChessPosition,
        move: ChessMove,
        san: String,
        pvSteps: List<Pair<ChessMove, ChessPosition>>
    ): TacticalMotif.Skewer? {
        val mover = posBefore.sideToMove
        val opp = mover.opposite()
        val piece = posAfter.pieceAt(move.to) ?: return null
        if (piece.type != PieceType.BISHOP && piece.type != PieceType.ROOK && piece.type != PieceType.QUEEN) return null

        val dirs = sliderDirectionsFor(piece.type)
        val f0 = Square.fileOf(move.to)
        val r0 = Square.rankOf(move.to)

        for ((df, dr) in dirs) {
            val frontSq = firstPieceAlongRay(posAfter, f0, r0, df, dr) ?: continue
            val frontPiece = posAfter.pieceAt(frontSq) ?: continue
            if (frontPiece.color != opp) continue
            val forcesRetreat = frontPiece.type == PieceType.KING ||
                frontPiece.type.materialValue > piece.type.materialValue + 100
            if (!forcesRetreat) continue

            val rearSq = firstPieceAlongRay(posAfter, Square.fileOf(frontSq), Square.rankOf(frontSq), df, dr) ?: continue
            val rearPiece = posAfter.pieceAt(rearSq) ?: continue
            if (rearPiece.color != opp || rearPiece.type == PieceType.PAWN || rearPiece.type == PieceType.KING) continue

            val rearCapturedInPv = pvSteps.drop(1).any { (m, _) -> m.to == rearSq }
            val rearExposed = !posAfter.isSquareAttackedBy(rearSq, opp) || rearPiece.type.materialValue >= piece.type.materialValue
            if (rearCapturedInPv || rearExposed) {
                return TacticalMotif.Skewer(
                    attackerType = piece.type,
                    frontType = frontPiece.type,
                    frontSquare = frontSq,
                    rearType = rearPiece.type,
                    rearSquare = rearSq,
                    triggerSan = san
                )
            }
        }
        return null
    }

    private fun detectOverloadedDefender(
        posBefore: ChessPosition,
        posAfter: ChessPosition,
        move: ChessMove,
        san: String,
        pvSteps: List<Pair<ChessMove, ChessPosition>>
    ): TacticalMotif.OverloadedDefender? {
        if (pvSteps.size < 3) return null
        val mover = posBefore.sideToMove
        val opp = mover.opposite()
        val replyMove = pvSteps[1].first
        val replyPiece = posAfter.pieceAt(replyMove.from) ?: return null
        val followUpMove = pvSteps[2].first
        val posAfterReply = pvSteps[1].second

        // Classic overload pattern: mover captures on S1, defender D moves from D_sq to recapture S1,
        // and mover immediately captures an exposed target S2 that D was previously defending!
        if (replyMove.to != move.to || replyPiece.color != opp) return null
        val secondTarget = posAfterReply.pieceAt(followUpMove.to) ?: return null
        if (secondTarget.color != opp || secondTarget.type == PieceType.PAWN) return null
        if (followUpMove.to == move.to) return null

        // Check if replyPiece on replyMove.from was defending followUpMove.to in posAfter
        val wasDefendingSecondTarget = directAttacksFrom(posAfter, replyMove.from, replyPiece)
            .contains(followUpMove.to)
        if (!wasDefendingSecondTarget) return null

        val seeFollowUp = posAfterReply.staticExchangeEval(followUpMove)
        if (seeFollowUp < 150) return null

        return TacticalMotif.OverloadedDefender(
            defenderType = replyPiece.type,
            defenderSquare = replyMove.from,
            lostPieceType = secondTarget.type,
            lostSquare = followUpMove.to,
            triggerSan = san
        )
    }

    private fun detectRemovingDefender(
        posBefore: ChessPosition,
        posAfter: ChessPosition,
        move: ChessMove,
        san: String,
        pvSteps: List<Pair<ChessMove, ChessPosition>>
    ): TacticalMotif.RemovingDefender? {
        val mover = posBefore.sideToMove
        val opp = mover.opposite()
        val captured = posBefore.pieceAt(move.to) ?: return null
        if (captured.color != opp) return null

        // Find any OTHER opponent piece that became sharply exposed once [captured] was removed
        val protectedByCaptured = directAttacksFrom(posBefore, move.to, captured)
        var bestTarget: Pair<Int, Piece>? = null
        var bestGain = 0

        for (sq in protectedByCaptured) {
            val t = posAfter.pieceAt(sq) ?: continue
            if (t.color != opp || t.type == PieceType.KING || t.type == PieceType.PAWN) continue
            val expBefore = posBefore.defenderExposureOnSquare(sq, opp)
            val expAfter = posAfter.defenderExposureOnSquare(sq, opp)
            val delta = expAfter - expBefore
            val takenInPv = pvSteps.drop(1).any { (m, _) -> m.to == sq }
            if (delta >= 200 || (takenInPv && expAfter >= 200)) {
                if (expAfter > bestGain) {
                    bestGain = expAfter
                    bestTarget = sq to t
                }
            }
        }
        val (exposedSq, exposedPiece) = bestTarget ?: return null
        return TacticalMotif.RemovingDefender(
            removedType = captured.type,
            removedSquare = move.to,
            exposedType = exposedPiece.type,
            exposedSquare = exposedSq,
            triggerSan = san
        )
    }

    private fun detectTrappedEnemyPiece(
        posBefore: ChessPosition,
        posAfter: ChessPosition,
        move: ChessMove,
        san: String
    ): TacticalMotif.TrappedPiece? {
        val mover = posBefore.sideToMove
        val opp = mover.opposite()
        val oppLegal = posAfter.legalMoves()
        if (oppLegal.isEmpty()) return null

        var bestPiece: Pair<Int, Piece>? = null
        for (sq in 0..63) {
            val p = posAfter.pieceAt(sq) ?: continue
            if (p.color != opp || p.type == PieceType.PAWN || p.type == PieceType.KING) continue
            val expAfter = posAfter.defenderExposureOnSquare(sq, opp)
            if (expAfter < 200) continue
            val expBefore = posBefore.defenderExposureOnSquare(sq, opp)
            if (expBefore >= 200) continue // only flag pieces newly trapped by this move

            val escapeMoves = oppLegal.filter { it.from == sq }
            val hasSafeEscape = escapeMoves.any { esc -> posAfter.staticExchangeEval(esc) >= -80 }
            if (!hasSafeEscape) {
                if (bestPiece == null || p.type.materialValue > bestPiece.second.type.materialValue) {
                    bestPiece = sq to p
                }
            }
        }
        val (tSq, tPiece) = bestPiece ?: return null
        return TacticalMotif.TrappedPiece(tPiece.type, tSq, san)
    }

    private fun detectSelfTrappedPiece(
        posBefore: ChessPosition,
        posAfter: ChessPosition,
        playedMove: ChessMove,
        mover: PieceColor,
        refSan: String
    ): TacticalMotif.TrappedPiece? {
        val movedPiece = posAfter.pieceAt(playedMove.to) ?: return null
        if (movedPiece.color != mover || movedPiece.type == PieceType.PAWN || movedPiece.type == PieceType.KING) return null
        // Check if after opponent's likely attack or right now the piece has zero safe squares
        val expNow = posAfter.defenderExposureOnSquare(playedMove.to, mover)
        if (expNow < 200) return null
        // Check safe squares from playedMove.to if mover had a free move
        val escapes = directAttacksFrom(posAfter, playedMove.to, movedPiece)
            .filter { dest ->
                val occ = posAfter.pieceAt(dest)
                occ == null || occ.color != mover
            }
        val anySafe = escapes.any { dest ->
            !posAfter.isSquareAttackedBy(dest, mover.opposite())
        }
        return if (!anySafe) {
            TacticalMotif.TrappedPiece(movedPiece.type, playedMove.to, refSan)
        } else {
            null
        }
    }

    private fun isBackRankMateGeometry(
        pos: ChessPosition,
        defender: PieceColor,
        attackerType: PieceType,
        attackerSq: Int
    ): Boolean {
        if (attackerType != PieceType.ROOK && attackerType != PieceType.QUEEN) return false
        val backRank = if (defender == PieceColor.WHITE) 0 else 7
        val shieldRank = if (defender == PieceColor.WHITE) 1 else 6
        val kSq = pos.kingSquare(defender)
        if (kSq < 0 || Square.rankOf(kSq) != backRank) return false
        if (Square.rankOf(attackerSq) != backRank) return false
        if (!pos.isInCheck(defender)) return false

        val kf = Square.fileOf(kSq)
        var ownPawnsBlocking = 0
        for (df in -1..1) {
            val nf = kf + df
            if (nf !in 0..7) continue
            val p = pos.pieceAt(nf, shieldRank)
            if (p != null && p.color == defender && p.type == PieceType.PAWN) ownPawnsBlocking++
        }
        return ownPawnsBlocking >= 2
    }

    fun findWorstNewlyHangingPiece(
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
            if (sq == move.to || expAfter > expBefore + 120) {
                if (expAfter > worstValue) {
                    worstValue = expAfter
                    worst = sq to pAfter
                }
            }
        }
        return worst
    }

    // ===================================================== GEOMETRY HELPERS

    private fun directAttacksFrom(pos: ChessPosition, fromSq: Int, piece: Piece): List<Int> {
        val out = mutableListOf<Int>()
        val f = Square.fileOf(fromSq)
        val r = Square.rankOf(fromSq)
        when (piece.type) {
            PieceType.PAWN -> {
                val dr = if (piece.color == PieceColor.WHITE) 1 else -1
                val nr = r + dr
                if (nr in 0..7) {
                    for (df in intArrayOf(-1, 1)) {
                        val nf = f + df
                        if (nf in 0..7) out += Square.of(nf, nr)
                    }
                }
            }
            PieceType.KNIGHT -> {
                for (i in KNIGHT_DF.indices) {
                    val nf = f + KNIGHT_DF[i]
                    val nr = r + KNIGHT_DR[i]
                    if (nf in 0..7 && nr in 0..7) out += Square.of(nf, nr)
                }
            }
            PieceType.KING -> {
                for (i in ALL_DF.indices) {
                    val nf = f + ALL_DF[i]
                    val nr = r + ALL_DR[i]
                    if (nf in 0..7 && nr in 0..7) out += Square.of(nf, nr)
                }
            }
            PieceType.BISHOP, PieceType.ROOK, PieceType.QUEEN -> {
                for ((df, dr) in sliderDirectionsFor(piece.type)) {
                    var nf = f + df
                    var nr = r + dr
                    while (nf in 0..7 && nr in 0..7) {
                        val sq = Square.of(nf, nr)
                        out += sq
                        if (pos.pieceAt(sq) != null) break
                        nf += df
                        nr += dr
                    }
                }
            }
        }
        return out
    }

    private fun firstPieceAlongRay(pos: ChessPosition, startF: Int, startR: Int, df: Int, dr: Int): Int? {
        var f = startF + df
        var r = startR + dr
        while (f in 0..7 && r in 0..7) {
            val sq = Square.of(f, r)
            if (pos.pieceAt(sq) != null) return sq
            f += df
            r += dr
        }
        return null
    }

    private fun sliderDirectionsFor(type: PieceType): Array<Pair<Int, Int>> = when (type) {
        PieceType.BISHOP -> DIAG_DIRS
        PieceType.ROOK -> ORTHO_DIRS
        else -> ALL_DIRS
    }

    private fun targetSortRank(type: PieceType): Int = when (type) {
        PieceType.KING -> 10_000
        PieceType.QUEEN -> 900
        PieceType.ROOK -> 500
        PieceType.BISHOP -> 330
        PieceType.KNIGHT -> 320
        PieceType.PAWN -> 100
    }

    private fun isPassedPawn(pos: ChessPosition, sq: Int, color: PieceColor): Boolean {
        val f = Square.fileOf(sq)
        val r = Square.rankOf(sq)
        val opp = color.opposite()
        val aheadRange = if (color == PieceColor.WHITE) (r + 1)..7 else (r - 1) downTo 0
        for (df in -1..1) {
            val cf = f + df
            if (cf !in 0..7) continue
            for (cr in aheadRange) {
                val p = pos.pieceAt(cf, cr)
                if (p != null && p.color == opp && p.type == PieceType.PAWN) return false
            }
        }
        return true
    }

    private fun isIsolatedPawn(pos: ChessPosition, sq: Int, color: PieceColor): Boolean {
        val f = Square.fileOf(sq)
        for (df in intArrayOf(-1, 1)) {
            val adj = f + df
            if (adj in 0..7 && countPawnsOnFile(pos, adj, color) > 0) return false
        }
        return true
    }

    private fun countPawnsOnFile(pos: ChessPosition, file: Int, color: PieceColor): Int {
        var count = 0
        for (r in 0..7) {
            val p = pos.pieceAt(file, r)
            if (p != null && p.color == color && p.type == PieceType.PAWN) count++
        }
        return count
    }

    private fun weakensCastledKingShield(posBefore: ChessPosition, move: ChessMove, mover: PieceColor): Boolean {
        val kSq = posBefore.kingSquare(mover)
        if (kSq < 0) return false
        val homeRank = if (mover == PieceColor.WHITE) 0 else 7
        val shieldRank = if (mover == PieceColor.WHITE) 1 else 6
        if (Square.rankOf(kSq) != homeRank) return false
        val kf = Square.fileOf(kSq)
        if (kf in 3..4) return false // king not castled
        val pf = Square.fileOf(move.from)
        val pr = Square.rankOf(move.from)
        return pr == shieldRank && abs(pf - kf) <= 1
    }

    private fun isOutpostSquare(pos: ChessPosition, sq: Int, mover: PieceColor): Boolean {
        val f = Square.fileOf(sq)
        val r = Square.rankOf(sq)
        val opp = mover.opposite()
        val deepEnough = if (mover == PieceColor.WHITE) r in 4..5 else r in 2..3
        if (!deepEnough) return false
        val behindRank = if (mover == PieceColor.WHITE) r - 1 else r + 1
        val supportedByPawn = intArrayOf(-1, 1).any { df ->
            val pf = f + df
            pf in 0..7 && pos.pieceAt(pf, behindRank) == Piece(mover, PieceType.PAWN)
        }
        if (!supportedByPawn) return false
        val aheadRange = if (mover == PieceColor.WHITE) (r + 1)..6 else (r - 1) downTo 1
        for (df in intArrayOf(-1, 1)) {
            val ef = f + df
            if (ef !in 0..7) continue
            for (er in aheadRange) {
                if (pos.pieceAt(ef, er) == Piece(opp, PieceType.PAWN)) return false
            }
        }
        return true
    }

    private fun centerDistance(sq: Int): Float {
        val f = Square.fileOf(sq).toFloat()
        val r = Square.rankOf(sq).toFloat()
        return abs(f - 3.5f) + abs(r - 3.5f)
    }

    private fun freesBishopDiagonal(before: ChessPosition, move: ChessMove, mover: PieceColor): String? {
        val fromFile = Square.fileOf(move.from)
        val homeRank = if (mover == PieceColor.WHITE) 0 else 7
        val pawnHomeRank = if (mover == PieceColor.WHITE) 1 else 6
        if (Square.rankOf(move.from) != pawnHomeRank) return null
        val bishopFile = when (fromFile) {
            3 -> 2 // c1 (White dark-squared) or c8 (Black light-squared)
            4 -> 5 // f1 (White light-squared) or f8 (Black dark-squared)
            else -> return null
        }
        if (before.pieceAt(bishopFile, homeRank) != Piece(mover, PieceType.BISHOP)) return null
        val isLightSquare = ((bishopFile + homeRank) and 1) == 1
        return if (isLightSquare) "light-squared" else "dark-squared"
    }

    private val KNIGHT_DF = intArrayOf(-2, -1, 1, 2, 2, 1, -1, -2)
    private val KNIGHT_DR = intArrayOf(1, 2, 2, 1, -1, -2, -2, -1)
    private val ALL_DF = intArrayOf(0, 1, 1, 1, 0, -1, -1, -1)
    private val ALL_DR = intArrayOf(1, 1, 0, -1, -1, -1, 0, 1)
    private val DIAG_DIRS = arrayOf(1 to 1, 1 to -1, -1 to 1, -1 to -1)
    private val ORTHO_DIRS = arrayOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
    private val ALL_DIRS = arrayOf(1 to 1, 1 to -1, -1 to 1, -1 to -1, 1 to 0, -1 to 0, 0 to 1, 0 to -1)
}
