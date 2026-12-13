package com.offlinechess.review

import com.offlinechess.review.chess.ChessPosition
import com.offlinechess.review.chess.GameStatus
import com.offlinechess.review.chess.PieceColor
import com.offlinechess.review.chess.Square
import com.offlinechess.review.pgn.PgnParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChessPositionTest {

    @Test
    fun initialPositionHasTwentyLegalMoves() {
        val pos = ChessPosition.initial()
        assertEquals(20, pos.legalMoves().size)
        assertFalse(pos.isInCheck())
        assertEquals(GameStatus.IN_PROGRESS, pos.evaluateGameStatus())
    }

    @Test
    fun kiwipeteLegalMoveCountMatchesExpected() {
        val fen = "r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1"
        val pos = ChessPosition.fromFen(fen)
        assertEquals(48, pos.legalMoves().size)
    }

    @Test
    fun enPassantHorizontalPinToKingIsIllegal() {
        val fen = "8/8/8/K1pP3r/8/8/8/7k w - c6 0 1"
        val pos = ChessPosition.fromFen(fen)
        assertNull(pos.uciToMove("d5c6"))
    }

    @Test
    fun castlingBlockedThroughAttackedSquare() {
        val fen = "4k3/8/8/8/8/8/5r2/4K2R w K - 0 1"
        val pos = ChessPosition.fromFen(fen)
        assertNull(pos.uciToMove("e1g1"))
    }

    @Test
    fun capturingRookRevokesOpponentCastlingRight() {
        val fen = "r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1"
        val pos = ChessPosition.fromFen(fen)
        val move = pos.uciToMove("a1a8")!!
        val after = pos.applyMove(move)
        assertFalse(after.castlingRights.blackQueenSide)
        assertFalse(after.castlingRights.whiteQueenSide)
        assertTrue(after.castlingRights.blackKingSide)
    }

    @Test
    fun staticExchangeEvalDetectsMorphyOperaSacrifices() {
        val operaPgn = """
            [Event "Paris Opera"]
            [White "Paul Morphy"]
            [Black "Duke Karl / Count Isouard"]
            [Result "1-0"]

            1. e4 e5 2. Nf3 d6 3. d4 Bg4 4. dxe5 Bxf3 5. Qxf3 dxe5 6. Bc4 Nf6
            7. Qb3 Qe7 8. Nc3 c6 9. Bg5 b5 10. Nxb5 cxb5 11. Bxb5+ Nbd7
            12. O-O-O Rd8 13. Rxd7 Rxd7 14. Rd1 Qe6 15. Bxd7+ Nxd7
            16. Qb8+ Nxb8 17. Rd8# 1-0
        """.trimIndent()
        val operaGame = PgnParser.parseFirst(operaPgn)!!

        // Ply 19 = 10. Nxb5 (sacrifices Knight for two pawns: SEE = -120)
        val nxb5Node = operaGame.mainline[18]
        val posBeforeNxb5 = ChessPosition.fromFen(nxb5Node.fenBefore)
        assertEquals("Nxb5", nxb5Node.san)
        assertEquals(-120, posBeforeNxb5.staticExchangeEval(nxb5Node.move))

        // Ply 25 = 13. Rxd7 (exchange/rook sacrifice: SEE = -180)
        val rxd7Node = operaGame.mainline[24]
        val posBeforeRxd7 = ChessPosition.fromFen(rxd7Node.fenBefore)
        assertEquals("Rxd7", rxd7Node.san)
        assertTrue(posBeforeRxd7.staticExchangeEval(rxd7Node.move) <= -150)

        // Ply 31 = 16. Qb8+ (Queen sacrifice: SEE = -900)
        val qb8Node = operaGame.mainline[30]
        val posBeforeQb8 = ChessPosition.fromFen(qb8Node.fenBefore)
        assertEquals("Qb8+", qb8Node.san)
        assertTrue(posBeforeQb8.staticExchangeEval(qb8Node.move) <= -800)

        assertEquals(PieceColor.WHITE, posBeforeNxb5.sideToMove)
        assertEquals(Square.fromAlgebraic("b5")!!, nxb5Node.move.to)
    }
}
