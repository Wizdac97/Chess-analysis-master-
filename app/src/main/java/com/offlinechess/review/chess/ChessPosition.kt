package com.offlinechess.review.chess

import kotlin.math.abs
import kotlin.math.max

class ChessPosition private constructor(
    private val board: Array<Piece?>,
    val sideToMove: PieceColor,
    val castlingRights: CastlingRights,
    val enPassantSquare: Int?,
    val halfMoveClock: Int,
    val fullMoveNumber: Int
) {
    @Volatile
    private var cachedLegalMoves: List<ChessMove>? = null

    fun pieceAt(square: Int): Piece? = if (square in 0..63) board[square] else null

    fun pieceAt(file: Int, rank: Int): Piece? {
        if (file !in 0..7 || rank !in 0..7) return null
        return board[Square.of(file, rank)]
    }

    fun kingSquare(color: PieceColor): Int {
        for (sq in 0..63) {
            val p = board[sq]
            if (p != null && p.color == color && p.type == PieceType.KING) return sq
        }
        return -1
    }

    fun isInCheck(color: PieceColor = sideToMove): Boolean {
        val kSq = kingSquare(color)
        if (kSq < 0) return false
        return isSquareAttackedBy(kSq, color.opposite())
    }

    fun legalMoves(): List<ChessMove> {
        cachedLegalMoves?.let { return it }
        val pseudo = generatePseudoLegalMoves(sideToMove)
        val legal = ArrayList<ChessMove>(pseudo.size)
        for (move in pseudo) {
            if (!leavesOwnKingInCheck(move)) {
                legal.add(move)
            }
        }
        cachedLegalMoves = legal
        return legal
    }

    fun isLegalMove(move: ChessMove): Boolean = legalMoves().any {
        it.from == move.from && it.to == move.to && it.promotion == move.promotion
    }

    fun applyMove(move: ChessMove): ChessPosition {
        val moving = board[move.from]
            ?: throw IllegalArgumentException("No piece on ${Square.toAlgebraic(move.from)}")
        val nextBoard = board.copyOf()
        val capturedOnTarget = nextBoard[move.to]

        nextBoard[move.from] = null
        nextBoard[move.to] = if (move.promotion != null) {
            Piece(moving.color, move.promotion)
        } else {
            moving
        }

        if (move.isEnPassant) {
            val capturedPawnSq = Square.of(Square.fileOf(move.to), Square.rankOf(move.from))
            nextBoard[capturedPawnSq] = null
        }

        if (move.isCastling) {
            val rank = Square.rankOf(move.from)
            if (Square.fileOf(move.to) == 6) {
                nextBoard[Square.of(5, rank)] = nextBoard[Square.of(7, rank)]
                nextBoard[Square.of(7, rank)] = null
            } else if (Square.fileOf(move.to) == 2) {
                nextBoard[Square.of(3, rank)] = nextBoard[Square.of(0, rank)]
                nextBoard[Square.of(0, rank)] = null
            }
        }

        var nextCastling = castlingRights
        if (moving.type == PieceType.KING) {
            nextCastling = if (moving.color == PieceColor.WHITE) {
                nextCastling.copy(whiteKingSide = false, whiteQueenSide = false)
            } else {
                nextCastling.copy(blackKingSide = false, blackQueenSide = false)
            }
        }
        if (move.from == Square.H1 || move.to == Square.H1) {
            nextCastling = nextCastling.copy(whiteKingSide = false)
        }
        if (move.from == Square.A1 || move.to == Square.A1) {
            nextCastling = nextCastling.copy(whiteQueenSide = false)
        }
        if (move.from == Square.H8 || move.to == Square.H8) {
            nextCastling = nextCastling.copy(blackKingSide = false)
        }
        if (move.from == Square.A8 || move.to == Square.A8) {
            nextCastling = nextCastling.copy(blackQueenSide = false)
        }

        val nextEnPassant = if (
            moving.type == PieceType.PAWN &&
            abs(Square.rankOf(move.to) - Square.rankOf(move.from)) == 2
        ) {
            val midRank = (Square.rankOf(move.from) + Square.rankOf(move.to)) / 2
            Square.of(Square.fileOf(move.from), midRank)
        } else {
            null
        }

        val isCaptureOrPawn = moving.type == PieceType.PAWN || capturedOnTarget != null || move.isEnPassant
        val nextHalfMove = if (isCaptureOrPawn) 0 else halfMoveClock + 1
        val nextFullMove = if (sideToMove == PieceColor.BLACK) fullMoveNumber + 1 else fullMoveNumber

        return ChessPosition(
            board = nextBoard,
            sideToMove = sideToMove.opposite(),
            castlingRights = nextCastling,
            enPassantSquare = nextEnPassant,
            halfMoveClock = nextHalfMove,
            fullMoveNumber = nextFullMove
        )
    }

    fun uciToMove(uci: String): ChessMove? {
        val trimmed = uci.trim()
        if (trimmed.length < 4) return null
        val from = Square.fromAlgebraic(trimmed.substring(0, 2)) ?: return null
        val to = Square.fromAlgebraic(trimmed.substring(2, 4)) ?: return null
        val promo = if (trimmed.length >= 5) PieceType.fromPromotionChar(trimmed[4]) else null
        return legalMoves().firstOrNull {
            it.from == from && it.to == to && it.promotion == promo
        }
    }

    fun moveToSan(move: ChessMove): String {
        val moving = board[move.from] ?: return move.toUci()
        val after = applyMove(move)
        val checkSuffix = when {
            after.isInCheck(after.sideToMove) && after.legalMoves().isEmpty() -> "#"
            after.isInCheck(after.sideToMove) -> "+"
            else -> ""
        }

        if (move.isCastling) {
            val base = if (Square.fileOf(move.to) == 6) "O-O" else "O-O-O"
            return "$base$checkSuffix"
        }

        val isCapture = board[move.to] != null || move.isEnPassant
        val toAlg = Square.toAlgebraic(move.to)

        if (moving.type == PieceType.PAWN) {
            val sb = StringBuilder()
            if (isCapture) {
                sb.append(('a'.code + Square.fileOf(move.from)).toChar())
                sb.append('x')
            }
            sb.append(toAlg)
            if (move.promotion != null) {
                sb.append('=')
                sb.append(move.promotion.sanLetter)
            }
            sb.append(checkSuffix)
            return sb.toString()
        }

        val ambiguous = legalMoves().filter { candidate ->
            candidate.to == move.to &&
                candidate.from != move.from &&
                board[candidate.from]?.type == moving.type
        }
        val sb = StringBuilder()
        sb.append(moving.type.sanLetter)
        if (ambiguous.isNotEmpty()) {
            val sameFile = ambiguous.any { Square.fileOf(it.from) == Square.fileOf(move.from) }
            val sameRank = ambiguous.any { Square.rankOf(it.from) == Square.rankOf(move.from) }
            if (!sameFile) {
                sb.append(('a'.code + Square.fileOf(move.from)).toChar())
            } else if (!sameRank) {
                sb.append(('1'.code + Square.rankOf(move.from)).toChar())
            } else {
                sb.append(Square.toAlgebraic(move.from))
            }
        }
        if (isCapture) sb.append('x')
        sb.append(toAlg)
        sb.append(checkSuffix)
        return sb.toString()
    }

    fun sanToMove(rawSan: String): ChessMove? {
        var clean = rawSan.trim()
            .replace("\u200B", "")
            .trimEnd('+', '#', '!', '?')
        if (clean.isEmpty()) return null

        val normalizedCastle = clean.uppercase().replace('0', 'O')
        if (normalizedCastle == "O-O" || normalizedCastle == "O-O-O") {
            val targetFile = if (normalizedCastle == "O-O") 6 else 2
            return legalMoves().firstOrNull {
                it.isCastling && Square.fileOf(it.to) == targetFile
            }
        }

        var promo: PieceType? = null
        val eqIdx = clean.indexOf('=')
        if (eqIdx >= 0 && eqIdx + 1 < clean.length) {
            promo = PieceType.fromPromotionChar(clean[eqIdx + 1])
            clean = clean.substring(0, eqIdx)
        } else if (clean.length >= 3 && clean.last() in listOf('Q', 'R', 'B', 'N', 'q', 'r', 'b', 'n')) {
            val prev = clean[clean.length - 2]
            if (prev == '1' || prev == '8') {
                promo = PieceType.fromPromotionChar(clean.last())
                clean = clean.dropLast(1)
            }
        }
        clean = clean.replace("(", "").replace(")", "")
        if (clean.isEmpty()) return null

        var idx = 0
        val expectedType = when (clean[0]) {
            'N', 'B', 'R', 'Q', 'K' -> {
                idx = 1
                PieceType.fromFenChar(clean[0])!!
            }
            else -> PieceType.PAWN
        }

        val body = clean.substring(idx).replace("x", "").replace(":", "")
        if (body.length < 2) return null
        val targetAlg = body.takeLast(2)
        val targetSq = Square.fromAlgebraic(targetAlg) ?: return null
        val disambig = body.dropLast(2)

        var reqFile: Int? = null
        var reqRank: Int? = null
        for (ch in disambig) {
            when (ch) {
                in 'a'..'h' -> reqFile = ch - 'a'
                in '1'..'8' -> reqRank = ch - '1'
            }
        }

        return legalMoves().firstOrNull { move ->
            val piece = board[move.from] ?: return@firstOrNull false
            piece.type == expectedType &&
                move.to == targetSq &&
                move.promotion == promo &&
                (reqFile == null || Square.fileOf(move.from) == reqFile) &&
                (reqRank == null || Square.rankOf(move.from) == reqRank)
        }
    }

    fun evaluateGameStatus(historyKeys: List<String> = emptyList()): GameStatus {
        val moves = legalMoves()
        if (moves.isEmpty()) {
            return if (isInCheck(sideToMove)) GameStatus.CHECKMATE else GameStatus.STALEMATE
        }
        if (halfMoveClock >= 100) return GameStatus.FIFTY_MOVE_RULE
        if (isInsufficientMaterial()) return GameStatus.INSUFFICIENT_MATERIAL
        if (historyKeys.isNotEmpty()) {
            val current = repetitionKey()
            if (historyKeys.count { it == current } >= 3) {
                return GameStatus.THREEFOLD_REPETITION
            }
        }
        return GameStatus.IN_PROGRESS
    }

    fun isInsufficientMaterial(): Boolean {
        val whitePieces = mutableListOf<Pair<Int, PieceType>>()
        val blackPieces = mutableListOf<Pair<Int, PieceType>>()
        for (sq in 0..63) {
            val p = board[sq] ?: continue
            if (p.type == PieceType.KING) continue
            if (p.type == PieceType.PAWN || p.type == PieceType.ROOK || p.type == PieceType.QUEEN) {
                return false
            }
            if (p.color == PieceColor.WHITE) whitePieces += sq to p.type else blackPieces += sq to p.type
        }
        if (whitePieces.isEmpty() && blackPieces.isEmpty()) return true
        if (whitePieces.size == 1 && blackPieces.isEmpty()) return true
        if (blackPieces.size == 1 && whitePieces.isEmpty()) return true
        if (whitePieces.size == 1 && blackPieces.size == 1 &&
            whitePieces[0].second == PieceType.BISHOP && blackPieces[0].second == PieceType.BISHOP
        ) {
            val sq1 = whitePieces[0].first
            val sq2 = blackPieces[0].first
            val color1 = (Square.fileOf(sq1) + Square.rankOf(sq1)) and 1
            val color2 = (Square.fileOf(sq2) + Square.rankOf(sq2)) and 1
            return color1 == color2
        }
        return false
    }

    fun materialScore(color: PieceColor): Int {
        var total = 0
        for (sq in 0..63) {
            val p = board[sq] ?: continue
            if (p.color == color && p.type != PieceType.KING) {
                total += p.type.materialValue
            }
        }
        return total
    }

    /**
     * Static Exchange Evaluation (SEE) from the mover's perspective for [move].
     * Negative values indicate a material-losing exchange / sacrifice on the target square.
     */
    fun staticExchangeEval(move: ChessMove): Int {
        val movingPiece = board[move.from] ?: return 0
        val initialCapturedValue = when {
            move.isEnPassant -> PieceType.PAWN.materialValue
            else -> board[move.to]?.type?.materialValue ?: 0
        }
        val promotionBonus = if (move.promotion != null) {
            move.promotion.materialValue - PieceType.PAWN.materialValue
        } else {
            0
        }

        val simBoard = board.copyOf()
        simBoard[move.from] = null
        if (move.isEnPassant) {
            simBoard[Square.of(Square.fileOf(move.to), Square.rankOf(move.from))] = null
        }

        val placedType = move.promotion ?: movingPiece.type
        simBoard[move.to] = Piece(movingPiece.color, placedType)

        return runSeeExchangeLoop(
            simBoard = simBoard,
            targetSq = move.to,
            initialGain = initialCapturedValue + promotionBonus,
            occupantValue = placedType.materialValue,
            nextToCapture = movingPiece.color.opposite()
        )
    }

    /**
     * Evaluates how much material [defenderColor] loses if the opponent immediately initiates
     * the best Static Exchange capture sequence on [targetSq].
     */
    fun defenderExposureOnSquare(targetSq: Int, defenderColor: PieceColor): Int {
        val piece = board[targetSq] ?: return 0
        if (piece.color != defenderColor || piece.type == PieceType.KING) return 0

        val simBoard = board.copyOf()
        val attackerColor = defenderColor.opposite()
        val firstAttackerSq = findLeastValuableAttacker(simBoard, targetSq, attackerColor)
            ?: return 0
        val firstAttacker = simBoard[firstAttackerSq]!!
        simBoard[firstAttackerSq] = null
        simBoard[targetSq] = firstAttacker

        val attackerGain = runSeeExchangeLoop(
            simBoard = simBoard,
            targetSq = targetSq,
            initialGain = piece.type.materialValue,
            occupantValue = firstAttacker.type.materialValue,
            nextToCapture = defenderColor
        )
        return max(0, attackerGain)
    }

    private fun runSeeExchangeLoop(
        simBoard: Array<Piece?>,
        targetSq: Int,
        initialGain: Int,
        occupantValue: Int,
        nextToCapture: PieceColor
    ): Int {
        val gain = IntArray(32)
        gain[0] = initialGain
        var depth = 0
        var side = nextToCapture
        var currentValue = occupantValue

        while (depth < 30) {
            val attackerSq = findLeastValuableAttacker(simBoard, targetSq, side) ?: break
            val attacker = simBoard[attackerSq] ?: break
            depth++
            gain[depth] = currentValue - gain[depth - 1]
            if (max(-gain[depth - 1], gain[depth]) < 0) {
                break
            }
            simBoard[attackerSq] = null
            simBoard[targetSq] = attacker
            currentValue = attacker.type.materialValue
            side = side.opposite()
        }

        while (depth > 0) {
            gain[depth - 1] = -max(-gain[depth - 1], gain[depth])
            depth--
        }
        return gain[0]
    }

    private fun findLeastValuableAttacker(
        simBoard: Array<Piece?>,
        targetSq: Int,
        attackerColor: PieceColor
    ): Int? {
        val tf = Square.fileOf(targetSq)
        val tr = Square.rankOf(targetSq)

        // 1. Pawns
        val pawnSourceRank = if (attackerColor == PieceColor.WHITE) tr - 1 else tr + 1
        if (pawnSourceRank in 0..7) {
            for (df in intArrayOf(-1, 1)) {
                val pf = tf + df
                if (pf in 0..7) {
                    val sq = Square.of(pf, pawnSourceRank)
                    val p = simBoard[sq]
                    if (p != null && p.color == attackerColor && p.type == PieceType.PAWN) return sq
                }
            }
        }

        // 2. Knights
        for (i in KNIGHT_DF.indices) {
            val nf = tf + KNIGHT_DF[i]
            val nr = tr + KNIGHT_DR[i]
            if (nf in 0..7 && nr in 0..7) {
                val sq = Square.of(nf, nr)
                val p = simBoard[sq]
                if (p != null && p.color == attackerColor && p.type == PieceType.KNIGHT) return sq
            }
        }

        // 3. Bishops (diagonal rays)
        for (i in DIAG_DF.indices) {
            val sq = findFirstRayPiece(simBoard, tf, tr, DIAG_DF[i], DIAG_DR[i]) ?: continue
            val p = simBoard[sq]!!
            if (p.color == attackerColor && p.type == PieceType.BISHOP) return sq
        }

        // 4. Rooks (orthogonal rays)
        for (i in ORTHO_DF.indices) {
            val sq = findFirstRayPiece(simBoard, tf, tr, ORTHO_DF[i], ORTHO_DR[i]) ?: continue
            val p = simBoard[sq]!!
            if (p.color == attackerColor && p.type == PieceType.ROOK) return sq
        }

        // 5. Queens (diagonal + orthogonal rays)
        for (i in ALL_DF.indices) {
            val sq = findFirstRayPiece(simBoard, tf, tr, ALL_DF[i], ALL_DR[i]) ?: continue
            val p = simBoard[sq]!!
            if (p.color == attackerColor && p.type == PieceType.QUEEN) return sq
        }

        // 6. King
        for (i in ALL_DF.indices) {
            val kf = tf + ALL_DF[i]
            val kr = tr + ALL_DR[i]
            if (kf in 0..7 && kr in 0..7) {
                val sq = Square.of(kf, kr)
                val p = simBoard[sq]
                if (p != null && p.color == attackerColor && p.type == PieceType.KING) return sq
            }
        }
        return null
    }

    private fun findFirstRayPiece(
        simBoard: Array<Piece?>,
        startF: Int,
        startR: Int,
        df: Int,
        dr: Int
    ): Int? {
        var f = startF + df
        var r = startR + dr
        while (f in 0..7 && r in 0..7) {
            val sq = Square.of(f, r)
            if (simBoard[sq] != null) return sq
            f += df
            r += dr
        }
        return null
    }

    fun toFen(): String {
        val sb = StringBuilder(80)
        for (rank in 7 downTo 0) {
            var empty = 0
            for (file in 0..7) {
                val p = board[Square.of(file, rank)]
                if (p == null) {
                    empty++
                } else {
                    if (empty > 0) {
                        sb.append(empty)
                        empty = 0
                    }
                    sb.append(p.toFenChar())
                }
            }
            if (empty > 0) sb.append(empty)
            if (rank > 0) sb.append('/')
        }
        sb.append(' ')
        sb.append(if (sideToMove == PieceColor.WHITE) 'w' else 'b')
        sb.append(' ')
        sb.append(castlingRights.toFenString())
        sb.append(' ')
        sb.append(if (enPassantSquare != null) Square.toAlgebraic(enPassantSquare) else "-")
        sb.append(' ')
        sb.append(halfMoveClock)
        sb.append(' ')
        sb.append(fullMoveNumber)
        return sb.toString()
    }

    fun repetitionKey(): String {
        val parts = toFen().split(' ')
        if (parts.size < 4) return toFen()
        val epPart = if (enPassantSquare != null && legalMoves().any { it.isEnPassant }) {
            parts[3]
        } else {
            "-"
        }
        return "${parts[0]} ${parts[1]} ${parts[2]} $epPart"
    }

    fun placementKey(): String = toFen().substringBefore(' ')

    private fun leavesOwnKingInCheck(move: ChessMove): Boolean {
        val next = applyMove(move)
        return next.isInCheck(sideToMove)
    }

    fun isSquareAttackedBy(square: Int, attackerColor: PieceColor): Boolean {
        val tf = Square.fileOf(square)
        val tr = Square.rankOf(square)

        // Pawn attacks
        val pawnSrcRank = if (attackerColor == PieceColor.WHITE) tr - 1 else tr + 1
        if (pawnSrcRank in 0..7) {
            for (df in intArrayOf(-1, 1)) {
                val pf = tf + df
                if (pf in 0..7) {
                    val p = board[Square.of(pf, pawnSrcRank)]
                    if (p != null && p.color == attackerColor && p.type == PieceType.PAWN) return true
                }
            }
        }

        // Knight attacks
        for (i in KNIGHT_DF.indices) {
            val nf = tf + KNIGHT_DF[i]
            val nr = tr + KNIGHT_DR[i]
            if (nf in 0..7 && nr in 0..7) {
                val p = board[Square.of(nf, nr)]
                if (p != null && p.color == attackerColor && p.type == PieceType.KNIGHT) return true
            }
        }

        // King attacks
        for (i in ALL_DF.indices) {
            val kf = tf + ALL_DF[i]
            val kr = tr + ALL_DR[i]
            if (kf in 0..7 && kr in 0..7) {
                val p = board[Square.of(kf, kr)]
                if (p != null && p.color == attackerColor && p.type == PieceType.KING) return true
            }
        }

        // Diagonal sliders (Bishop / Queen)
        for (i in DIAG_DF.indices) {
            val sq = findFirstRayPiece(board, tf, tr, DIAG_DF[i], DIAG_DR[i]) ?: continue
            val p = board[sq]!!
            if (p.color == attackerColor && (p.type == PieceType.BISHOP || p.type == PieceType.QUEEN)) {
                return true
            }
        }

        // Orthogonal sliders (Rook / Queen)
        for (i in ORTHO_DF.indices) {
            val sq = findFirstRayPiece(board, tf, tr, ORTHO_DF[i], ORTHO_DR[i]) ?: continue
            val p = board[sq]!!
            if (p.color == attackerColor && (p.type == PieceType.ROOK || p.type == PieceType.QUEEN)) {
                return true
            }
        }

        return false
    }

    private fun generatePseudoLegalMoves(color: PieceColor): List<ChessMove> {
        val moves = ArrayList<ChessMove>(48)
        for (sq in 0..63) {
            val piece = board[sq] ?: continue
            if (piece.color != color) continue
            when (piece.type) {
                PieceType.PAWN -> addPawnMoves(sq, color, moves)
                PieceType.KNIGHT -> addJumpMoves(sq, color, KNIGHT_DF, KNIGHT_DR, moves)
                PieceType.BISHOP -> addSliderMoves(sq, color, DIAG_DF, DIAG_DR, moves)
                PieceType.ROOK -> addSliderMoves(sq, color, ORTHO_DF, ORTHO_DR, moves)
                PieceType.QUEEN -> addSliderMoves(sq, color, ALL_DF, ALL_DR, moves)
                PieceType.KING -> {
                    addJumpMoves(sq, color, ALL_DF, ALL_DR, moves)
                    addCastlingMoves(sq, color, moves)
                }
            }
        }
        return moves
    }

    private fun addPawnMoves(sq: Int, color: PieceColor, out: MutableList<ChessMove>) {
        val file = Square.fileOf(sq)
        val rank = Square.rankOf(sq)
        val dir = if (color == PieceColor.WHITE) 1 else -1
        val startRank = if (color == PieceColor.WHITE) 1 else 6
        val promoRank = if (color == PieceColor.WHITE) 7 else 0

        val oneStepRank = rank + dir
        if (oneStepRank in 0..7) {
            val oneStepSq = Square.of(file, oneStepRank)
            if (board[oneStepSq] == null) {
                addPawnTarget(sq, oneStepSq, oneStepRank == promoRank, false, out)
                if (rank == startRank) {
                    val twoStepSq = Square.of(file, rank + dir * 2)
                    if (board[twoStepSq] == null) {
                        out.add(ChessMove(sq, twoStepSq))
                    }
                }
            }

            for (df in intArrayOf(-1, 1)) {
                val capFile = file + df
                if (capFile !in 0..7) continue
                val capSq = Square.of(capFile, oneStepRank)
                val target = board[capSq]
                if (target != null && target.color != color) {
                    addPawnTarget(sq, capSq, oneStepRank == promoRank, false, out)
                } else if (enPassantSquare == capSq) {
                    val adjacentPawn = board[Square.of(capFile, rank)]
                    if (adjacentPawn != null && adjacentPawn.color != color && adjacentPawn.type == PieceType.PAWN) {
                        out.add(ChessMove(sq, capSq, isEnPassant = true))
                    }
                }
            }
        }
    }

    private fun addPawnTarget(
        from: Int,
        to: Int,
        isPromotion: Boolean,
        isEnPassant: Boolean,
        out: MutableList<ChessMove>
    ) {
        if (isPromotion) {
            out.add(ChessMove(from, to, promotion = PieceType.QUEEN))
            out.add(ChessMove(from, to, promotion = PieceType.ROOK))
            out.add(ChessMove(from, to, promotion = PieceType.BISHOP))
            out.add(ChessMove(from, to, promotion = PieceType.KNIGHT))
        } else {
            out.add(ChessMove(from, to, isEnPassant = isEnPassant))
        }
    }

    private fun addJumpMoves(
        sq: Int,
        color: PieceColor,
        dfs: IntArray,
        drs: IntArray,
        out: MutableList<ChessMove>
    ) {
        val f = Square.fileOf(sq)
        val r = Square.rankOf(sq)
        for (i in dfs.indices) {
            val nf = f + dfs[i]
            val nr = r + drs[i]
            if (nf !in 0..7 || nr !in 0..7) continue
            val targetSq = Square.of(nf, nr)
            val target = board[targetSq]
            if (target == null || target.color != color) {
                out.add(ChessMove(sq, targetSq))
            }
        }
    }

    private fun addSliderMoves(
        sq: Int,
        color: PieceColor,
        dfs: IntArray,
        drs: IntArray,
        out: MutableList<ChessMove>
    ) {
        val startF = Square.fileOf(sq)
        val startR = Square.rankOf(sq)
        for (i in dfs.indices) {
            var f = startF + dfs[i]
            var r = startR + drs[i]
            while (f in 0..7 && r in 0..7) {
                val targetSq = Square.of(f, r)
                val target = board[targetSq]
                if (target == null) {
                    out.add(ChessMove(sq, targetSq))
                } else {
                    if (target.color != color) {
                        out.add(ChessMove(sq, targetSq))
                    }
                    break
                }
                f += dfs[i]
                r += drs[i]
            }
        }
    }

    private fun addCastlingMoves(kingSq: Int, color: PieceColor, out: MutableList<ChessMove>) {
        val rank = if (color == PieceColor.WHITE) 0 else 7
        if (kingSq != Square.of(4, rank)) return
        val opp = color.opposite()
        if (isSquareAttackedBy(kingSq, opp)) return

        val canKingSide = if (color == PieceColor.WHITE) castlingRights.whiteKingSide else castlingRights.blackKingSide
        if (canKingSide) {
            val fSq = Square.of(5, rank)
            val gSq = Square.of(6, rank)
            val hRook = board[Square.of(7, rank)]
            if (hRook?.color == color && hRook.type == PieceType.ROOK &&
                board[fSq] == null && board[gSq] == null &&
                !isSquareAttackedBy(fSq, opp) && !isSquareAttackedBy(gSq, opp)
            ) {
                out.add(ChessMove(kingSq, gSq, isCastling = true))
            }
        }

        val canQueenSide = if (color == PieceColor.WHITE) castlingRights.whiteQueenSide else castlingRights.blackQueenSide
        if (canQueenSide) {
            val dSq = Square.of(3, rank)
            val cSq = Square.of(2, rank)
            val bSq = Square.of(1, rank)
            val aRook = board[Square.of(0, rank)]
            if (aRook?.color == color && aRook.type == PieceType.ROOK &&
                board[dSq] == null && board[cSq] == null && board[bSq] == null &&
                !isSquareAttackedBy(dSq, opp) && !isSquareAttackedBy(cSq, opp)
            ) {
                out.add(ChessMove(kingSq, cSq, isCastling = true))
            }
        }
    }

    companion object {
        const val INITIAL_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"

        private val KNIGHT_DF = intArrayOf(-2, -1, 1, 2, 2, 1, -1, -2)
        private val KNIGHT_DR = intArrayOf(1, 2, 2, 1, -1, -2, -2, -1)
        private val DIAG_DF = intArrayOf(-1, 1, 1, -1)
        private val DIAG_DR = intArrayOf(1, 1, -1, -1)
        private val ORTHO_DF = intArrayOf(0, 1, 0, -1)
        private val ORTHO_DR = intArrayOf(1, 0, -1, 0)
        private val ALL_DF = intArrayOf(0, 1, 1, 1, 0, -1, -1, -1)
        private val ALL_DR = intArrayOf(1, 1, 0, -1, -1, -1, 0, 1)

        fun initial(): ChessPosition = fromFen(INITIAL_FEN)

        fun fromFen(fen: String): ChessPosition {
            val parts = fen.trim().split(Regex("\\s+"))
            require(parts.size >= 4) { "Invalid FEN: $fen" }

            val board = arrayOfNulls<Piece>(64)
            val ranks = parts[0].split('/')
            require(ranks.size == 8) { "Invalid FEN board ranks: $fen" }

            for (fenRankIdx in 0..7) {
                val rank = 7 - fenRankIdx
                var file = 0
                for (ch in ranks[fenRankIdx]) {
                    if (ch in '1'..'8') {
                        file += ch - '0'
                    } else {
                        val piece = Piece.fromFenChar(ch)
                            ?: throw IllegalArgumentException("Invalid FEN char '$ch' in $fen")
                        require(file in 0..7) { "FEN file overflow in $fen" }
                        board[Square.of(file, rank)] = piece
                        file++
                    }
                }
                require(file == 8) { "Incomplete FEN rank in $fen" }
            }

            val side = when (parts[1]) {
                "w" -> PieceColor.WHITE
                "b" -> PieceColor.BLACK
                else -> throw IllegalArgumentException("Invalid FEN side to move in $fen")
            }
            val castling = CastlingRights.fromFen(parts[2])
            val ep = if (parts[3] == "-") null else Square.fromAlgebraic(parts[3])
            val halfMove = parts.getOrNull(4)?.toIntOrNull()?.coerceAtLeast(0) ?: 0
            val fullMove = parts.getOrNull(5)?.toIntOrNull()?.coerceAtLeast(1) ?: 1

            return ChessPosition(board, side, castling, ep, halfMove, fullMove)
        }
    }
}
