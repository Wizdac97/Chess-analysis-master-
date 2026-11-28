package com.offlinechess.review.chess

enum class PieceColor {
    WHITE,
    BLACK;

    fun opposite(): PieceColor = if (this == WHITE) BLACK else WHITE

    val sign: Int
        get() = if (this == WHITE) 1 else -1
}

enum class PieceType(
    val sanLetter: Char,
    val uciPromoLetter: Char?,
    val materialValue: Int
) {
    PAWN('P', null, 100),
    KNIGHT('N', 'n', 320),
    BISHOP('B', 'b', 330),
    ROOK('R', 'r', 500),
    QUEEN('Q', 'q', 900),
    KING('K', null, 20000);

    companion object {
        fun fromFenChar(c: Char): PieceType? = when (c.uppercaseChar()) {
            'P' -> PAWN
            'N' -> KNIGHT
            'B' -> BISHOP
            'R' -> ROOK
            'Q' -> QUEEN
            'K' -> KING
            else -> null
        }

        fun fromPromotionChar(c: Char): PieceType? = when (c.lowercaseChar()) {
            'q' -> QUEEN
            'r' -> ROOK
            'b' -> BISHOP
            'n' -> KNIGHT
            else -> null
        }
    }
}

data class Piece(
    val color: PieceColor,
    val type: PieceType
) {
    fun toFenChar(): Char {
        val ch = type.sanLetter
        return if (color == PieceColor.WHITE) ch.uppercaseChar() else ch.lowercaseChar()
    }

    companion object {
        fun fromFenChar(c: Char): Piece? {
            val type = PieceType.fromFenChar(c) ?: return null
            val color = if (c.isUpperCase()) PieceColor.WHITE else PieceColor.BLACK
            return Piece(color, type)
        }
    }
}

object Square {
    fun of(file: Int, rank: Int): Int = rank * 8 + file
    fun fileOf(sq: Int): Int = sq and 7
    fun rankOf(sq: Int): Int = sq ushr 3

    fun toAlgebraic(sq: Int): String {
        val file = ('a'.code + fileOf(sq)).toChar()
        val rank = ('1'.code + rankOf(sq)).toChar()
        return "$file$rank"
    }

    fun fromAlgebraic(str: String): Int? {
        if (str.length != 2) return null
        val file = str[0].lowercaseChar() - 'a'
        val rank = str[1] - '1'
        if (file !in 0..7 || rank !in 0..7) return null
        return of(file, rank)
    }

    const val A1 = 0
    const val B1 = 1
    const val C1 = 2
    const val D1 = 3
    const val E1 = 4
    const val F1 = 5
    const val G1 = 6
    const val H1 = 7

    const val A8 = 56
    const val B8 = 57
    const val C8 = 58
    const val D8 = 59
    const val E8 = 60
    const val F8 = 61
    const val G8 = 62
    const val H8 = 63
}

data class CastlingRights(
    val whiteKingSide: Boolean = true,
    val whiteQueenSide: Boolean = true,
    val blackKingSide: Boolean = true,
    val blackQueenSide: Boolean = true
) {
    fun toFenString(): String {
        val sb = StringBuilder(4)
        if (whiteKingSide) sb.append('K')
        if (whiteQueenSide) sb.append('Q')
        if (blackKingSide) sb.append('k')
        if (blackQueenSide) sb.append('q')
        return if (sb.isEmpty()) "-" else sb.toString()
    }

    companion object {
        val NONE = CastlingRights(false, false, false, false)

        fun fromFen(str: String): CastlingRights {
            if (str == "-") return NONE
            return CastlingRights(
                whiteKingSide = 'K' in str,
                whiteQueenSide = 'Q' in str,
                blackKingSide = 'k' in str,
                blackQueenSide = 'q' in str
            )
        }
    }
}

data class ChessMove(
    val from: Int,
    val to: Int,
    val promotion: PieceType? = null,
    val isEnPassant: Boolean = false,
    val isCastling: Boolean = false
) {
    fun toUci(): String {
        val base = Square.toAlgebraic(from) + Square.toAlgebraic(to)
        val promo = promotion?.uciPromoLetter
        return if (promo != null) "$base$promo" else base
    }
}

enum class GameStatus {
    IN_PROGRESS,
    CHECKMATE,
    STALEMATE,
    INSUFFICIENT_MATERIAL,
    FIFTY_MOVE_RULE,
    THREEFOLD_REPETITION
}
