package com.offlinechess.review

import com.offlinechess.review.analysis.MoveClassification
import com.offlinechess.review.analysis.MoveClassifier
import com.offlinechess.review.chess.ChessPosition
import com.offlinechess.review.chess.PieceColor
import com.offlinechess.review.engine.EngineLine
import com.offlinechess.review.engine.PositionEvaluation
import com.offlinechess.review.engine.UciProtocolParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoveClassifierAndUciTest {

    @Test
    fun parsesUciInfoLinesForBlackAndWhitePerspectives() {
        val whiteInfo = "info depth 16 seldepth 22 multipv 1 score cp 145 wdl 610 340 50 nodes 12345 nps 50000 pv e2e4 e7e5"
        val parsedW = UciProtocolParser.parseInfoLine(whiteInfo, PieceColor.WHITE)!!
        assertEquals(16, parsedW.depth)
        assertEquals(145, parsedW.scoreCpWhite)
        assertEquals(610, parsedW.wdlWhite?.winPerMille)

        val blackInfo = "info depth 14 seldepth 19 multipv 2 score cp -180 pv d7d5 c2c4"
        val parsedB = UciProtocolParser.parseInfoLine(blackInfo, PieceColor.BLACK)!!
        assertEquals(2, parsedB.multiPvIndex)
        assertEquals(180, parsedB.scoreCpWhite) // -180 for Black = +180 for White

        assertNull(UciProtocolParser.parseInfoLine("info string NNUE loaded", PieceColor.WHITE))
        assertNull(UciProtocolParser.parseInfoLine("info depth 10 score cp 50 lowerbound pv e2e4", PieceColor.WHITE))
        assertNull(UciProtocolParser.parseInfoLine("info depth 12 seldepth 20 multipv 3 score cp -18 upperbound wdl 8 957 35 nodes 90604 nps 302013 hashfull 22 tbhits 0 time 300 pv c8g4 f1e2", PieceColor.BLACK))

        val sf19Line = UciProtocolParser.parseInfoLine("info depth 12 seldepth 20 multipv 1 score cp 2 wdl 18 966 16 nodes 90604 nps 302013 hashfull 22 tbhits 0 time 300 pv d8d5 b1c3", PieceColor.BLACK)!!
        assertEquals(12, sf19Line.depth)
        assertEquals(-2, sf19Line.scoreCpWhite)
        assertEquals("d8d5", sf19Line.bestMoveUci)

        assertEquals("e2e4", UciProtocolParser.parseBestMove("bestmove e2e4 ponder e7e5"))
    }

    @Test
    fun classifiesBrilliantSacrificeCorrectly() {
        val posBefore = ChessPosition.fromFen("rn1qkb1r/p4ppp/2p2n2/1p2p1B1/2B1P3/1QN5/PPP2PPP/R3K2R w KQkq - 0 10")
        val move = posBefore.sanToMove("Nxb5")!!
        val fenAfter = posBefore.applyMove(move).toFen()

        val evalBefore = evalWithLines(
            posBefore.toFen(),
            line(1, cpWhite = 180, pv = listOf("c3b5", "c6b5")),
            line(2, cpWhite = 90, pv = listOf("c4e2"))
        )
        val evalAfter = evalWithLines(
            fenAfter,
            line(1, cpWhite = 180, pv = listOf("c6b5"))
        )

        val result = MoveClassifier.classifyMove(
            ply = 19,
            positionBefore = posBefore,
            move = move,
            san = "Nxb5",
            evalBefore = evalBefore,
            evalAfter = evalAfter,
            isBookMove = false
        )
        assertEquals(MoveClassification.BRILLIANT, result.classification)
    }

    @Test
    fun classifiesGreatOnlyMoveCorrectly() {
        val posBefore = ChessPosition.fromFen("r1bqk2r/pppp1ppp/2n2n2/2b1p3/2B1P3/2N2N2/PPPP1PPP/R1BQK2R w KQkq - 4 5")
        val move = posBefore.sanToMove("O-O")!!
        val evalBefore = evalWithLines(
            posBefore.toFen(),
            line(1, cpWhite = 250, pv = listOf("e1g1")),
            line(2, cpWhite = 20, pv = listOf("d2d3"))
        )
        val evalAfter = evalWithLines(
            posBefore.applyMove(move).toFen(),
            line(1, cpWhite = 250, pv = listOf("d7d6"))
        )

        val result = MoveClassifier.classifyMove(
            ply = 9,
            positionBefore = posBefore,
            move = move,
            san = "O-O",
            evalBefore = evalBefore,
            evalAfter = evalAfter,
            isBookMove = false
        )
        assertEquals(MoveClassification.GREAT, result.classification)
    }

    @Test
    fun classifiesBestGoodMistakeAndBlunderAcrossEvalLosses() {
        val start = ChessPosition.initial()
        val e4 = start.sanToMove("e4")!!
        val bestRes = MoveClassifier.classifyMove(
            ply = 1,
            positionBefore = start,
            move = e4,
            san = "e4",
            evalBefore = evalWithLines(start.toFen(), line(1, 30, listOf("e2e4")), line(2, 20, listOf("d2d4"))),
            evalAfter = evalWithLines(start.applyMove(e4).toFen(), line(1, 30, listOf("e7e5"))),
            isBookMove = false
        )
        assertEquals(MoveClassification.BEST, bestRes.classification)

        val f3 = start.sanToMove("f3")!!
        val goodRes = MoveClassifier.classifyMove(
            ply = 1,
            positionBefore = start,
            move = f3,
            san = "f3",
            evalBefore = evalWithLines(start.toFen(), line(1, 30, listOf("e2e4"))),
            evalAfter = evalWithLines(start.applyMove(f3).toFen(), line(1, -15, listOf("e7e5"))),
            isBookMove = false
        )
        assertEquals(MoveClassification.GOOD, goodRes.classification)

        val mistakeRes = MoveClassifier.classifyMove(
            ply = 1,
            positionBefore = start,
            move = f3,
            san = "f3",
            evalBefore = evalWithLines(start.toFen(), line(1, 30, listOf("e2e4"))),
            evalAfter = evalWithLines(start.applyMove(f3).toFen(), line(1, -135, listOf("e7e5"))),
            isBookMove = false
        )
        assertEquals(MoveClassification.MISTAKE, mistakeRes.classification)

        val blunderRes = MoveClassifier.classifyMove(
            ply = 1,
            positionBefore = start,
            move = f3,
            san = "f3",
            evalBefore = evalWithLines(start.toFen(), line(1, 30, listOf("e2e4"))),
            evalAfter = evalWithLines(start.applyMove(f3).toFen(), line(1, -350, listOf("e7e5"))),
            isBookMove = false
        )
        assertEquals(MoveClassification.BLUNDER, blunderRes.classification)

        // Losing 200cp when already up +12.00 should remain EXCELLENT (1.27% EP loss), not a blunder
        val crushingRes = MoveClassifier.classifyMove(
            ply = 41,
            positionBefore = start,
            move = f3,
            san = "f3",
            evalBefore = evalWithLines(start.toFen(), line(1, 1200, listOf("e2e4"))),
            evalAfter = evalWithLines(start.applyMove(f3).toFen(), line(1, 1000, listOf("e7e5"))),
            isBookMove = false
        )
        assertEquals(MoveClassification.EXCELLENT, crushingRes.classification)
    }

    @Test
    fun nonTopEngineMovesNeverReceiveBestGreatOrBrilliant() {
        val start = ChessPosition.initial()
        val d4 = start.sanToMove("d4")!!
        // Engine prefers e2e4 at +30 cp; playing d2d4 must NOT receive BEST even if evalAfter reads +35 cp
        val nonBestWithTinyGain = MoveClassifier.classifyMove(
            ply = 1,
            positionBefore = start,
            move = d4,
            san = "d4",
            evalBefore = evalWithLines(
                start.toFen(),
                line(1, 30, listOf("e2e4")),
                line(2, 22, listOf("d2d4"))
            ),
            evalAfter = evalWithLines(start.applyMove(d4).toFen(), line(1, 35, listOf("d7d5"))),
            isBookMove = false
        )
        assertEquals(MoveClassification.EXCELLENT, nonBestWithTinyGain.classification)

        // Sacrifice that is not the engine's top move must NOT receive BRILLIANT or GREAT
        val posBefore = ChessPosition.fromFen("rn1qkb1r/p4ppp/2p2n2/1p2p1B1/2B1P3/1QN5/PPP2PPP/R3K2R w KQkq - 0 10")
        val nxb5 = posBefore.sanToMove("Nxb5")!!
        val sacNotEngineTop = MoveClassifier.classifyMove(
            ply = 19,
            positionBefore = posBefore,
            move = nxb5,
            san = "Nxb5",
            evalBefore = evalWithLines(
                posBefore.toFen(),
                line(1, cpWhite = 220, pv = listOf("c4e2")),
                line(2, cpWhite = 180, pv = listOf("c3b5", "c6b5"))
            ),
            evalAfter = evalWithLines(posBefore.applyMove(nxb5).toFen(), line(1, cpWhite = 180, pv = listOf("c6b5"))),
            isBookMove = false
        )
        assertEquals(MoveClassification.GOOD, sacNotEngineTop.classification)
    }

    @Test
    fun endgamePawnPushAndTerminalCheckmateClassifyAccurately() {
        // Exact K+R+P vs K endgame from user report: 60. c5 is Stockfish's #1 best move (+1560 cp)
        val posBefore = ChessPosition.fromFen("8/1K6/4k3/8/2P5/8/8/3R4 w - - 0 60")
        val c5 = posBefore.sanToMove("c5")!!
        val posAfter = posBefore.applyMove(c5)
        val parsedBefore = UciProtocolParser.parseInfoLine(
            "info depth 15 multipv 1 score cp 1560 pv c4c5 e6f6",
            PieceColor.WHITE
        )!!
        val parsedAfter = UciProtocolParser.parseInfoLine(
            "info depth 15 multipv 1 score cp -1524 pv e6f7 c5c6",
            PieceColor.BLACK
        )!!
        assertEquals(1560, parsedBefore.scoreCpWhite)
        assertEquals(1524, parsedAfter.scoreCpWhite)

        val c5Result = MoveClassifier.classifyMove(
            ply = 119,
            positionBefore = posBefore,
            move = c5,
            san = "c5",
            evalBefore = evalWithLines(posBefore.toFen(), parsedBefore),
            evalAfter = evalWithLines(posAfter.toFen(), parsedAfter),
            isBookMove = false
        )
        assertEquals(MoveClassification.BEST, c5Result.classification)
        assertEquals(1524, c5Result.scoreCpWhiteAfter)

        // Forced checkmate on final move must preserve mateWhiteAfter = +1 even with empty engine lines
        val mateBefore = ChessPosition.fromFen("6k1/5ppp/8/8/8/8/8/3R2K1 w - - 0 1")
        val rd8 = mateBefore.sanToMove("Rd8#")!!
        val mateResult = MoveClassifier.classifyMove(
            ply = 1,
            positionBefore = mateBefore,
            move = rd8,
            san = "Rd8#",
            evalBefore = evalWithLines(mateBefore.toFen(), line(1, 2000, listOf("d1d8"))),
            evalAfter = PositionEvaluation(fen = mateBefore.applyMove(rd8).toFen(), depth = 99, isSearching = false),
            isBookMove = false
        )
        assertEquals(MoveClassification.BEST, mateResult.classification)
        assertEquals(1, mateResult.mateWhiteAfter)
    }

    @Test
    fun reasonerExplainsWhyBookBestAndBlunderMovesAreGoodOrBad() {
        // 1. Opening book pawn move d6 after 1.e4 e5 2.Nf3 Nc6 3.Bc4 Bc5 4.d3 d6 opens bishop diagonal
        val start = ChessPosition.initial()
        var pos = start
        for (san in listOf("e4", "e5", "Nf3", "Nc6", "Bc4", "Bc5", "d3")) {
            pos = pos.applyMove(pos.sanToMove(san)!!)
        }
        val d6 = pos.sanToMove("d6")!!
        val bookRes = MoveClassifier.classifyMove(
            ply = 8,
            positionBefore = pos,
            move = d6,
            san = "d6",
            evalBefore = evalWithLines(pos.toFen(), line(1, 26, listOf("d7d6"))),
            evalAfter = evalWithLines(pos.applyMove(d6).toFen(), line(1, 26, listOf("b1c3"))),
            isBookMove = true
        )
        assertEquals(MoveClassification.BOOK, bookRes.classification)
        org.junit.Assert.assertTrue(
            "Expected bishop explanation, got: ${bookRes.explanation}",
            bookRes.explanation.contains("bishop", ignoreCase = true)
        )

        // 2. Blunder leaving knight on f3/e5 hanging: Scholar's / Fried Liver error allowing Qxf7# or knight loss
        val blPos = ChessPosition.fromFen("r1bqkbnr/pppp1ppp/2n5/4p3/2B1P3/5N2/PPPP1PPP/RNBQK2R b KQkq - 3 3")
        val h6 = blPos.sanToMove("h6")!!
        val blunderRes = MoveClassifier.classifyMove(
            ply = 6,
            positionBefore = blPos,
            move = h6,
            san = "h6",
            evalBefore = evalWithLines(blPos.toFen(), line(1, 35, listOf("g8f6"))),
            evalAfter = evalWithLines(blPos.applyMove(h6).toFen(), line(1, 320, listOf("d2d4"))),
            isBookMove = false
        )
        org.junit.Assert.assertTrue(
            "Expected refutation or improvement hint, got: ${blunderRes.explanation}",
            blunderRes.explanation.contains("d4") || blunderRes.explanation.contains("Nf6")
        )
    }

    private fun evalWithLines(fen: String, vararg lines: EngineLine) = PositionEvaluation(
        fen = fen,
        depth = 16,
        lines = lines.toList(),
        bestMoveUci = lines.firstOrNull()?.bestMoveUci,
        isSearching = false,
        engineName = "Stockfish 19"
    )

    private fun line(idx: Int, cpWhite: Int, pv: List<String>) = EngineLine(
        multiPvIndex = idx,
        depth = 16,
        selDepth = 20,
        scoreCpWhite = cpWhite,
        mateWhite = null,
        wdlWhite = null,
        pvUci = pv
    )
}
