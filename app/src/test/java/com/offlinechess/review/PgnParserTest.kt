package com.offlinechess.review

import com.offlinechess.review.pgn.PgnParser
import com.offlinechess.review.pgn.SampleGames
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PgnParserTest {

    @Test
    fun parsesNoisyChessComShareWithClockAndEvalComments() {
        val shared = """
            Check out this chess game: https://www.chess.com/game/live/123456789

            [Event "Live Chess"]
            [Site "Chess.com"]
            [White "Alice \"Tac\""]
            [Black "Bob"]
            [Result "1-0"]
            [ECO "C50"]

            1. e4 {[%clk 0:09:58.4] [%eval 0.25]} 1...e5 {[%clk 0:09:57.1]}
            2.Nf3 Nc6 3.Bc4! Nf6 (3...Bc5 4.c3) 4.Ng5 $1 d5 5.exd5 Nxd5?? 6.Nxf7!! 1-0
        """.trimIndent()

        val games = PgnParser.parseAll(shared)
        assertEquals(1, games.size)
        val g = games.first()
        assertEquals("Alice \"Tac\"", g.white)
        assertEquals("Bob", g.black)
        assertEquals("1-0", g.result)
        assertEquals(11, g.mainline.size)
        assertEquals("0:09:58.4", g.mainline[0].clockText)
        assertEquals("0.25", g.mainline[0].pgnEvalText)
        assertEquals(1, g.mainline[5].variations.size) // 3...Bc5 sideline
        assertEquals("Bc5", g.mainline[5].variations[0][0].san)
        assertTrue(g.mainline[9].nags.contains(4)) // ??
        assertTrue(g.mainline[10].nags.contains(3)) // !!
    }

    @Test
    fun parsesCustomFenAndMultiGamePgn() {
        val multi = """
            [Event "Puzzle 1"]
            [FEN "6k1/5ppp/8/8/8/8/5PPP/4R1K1 w - - 0 1"]
            [SetUp "1"]
            [Result "1-0"]

            1. Re8# 1-0

            [Event "Short 2"]
            [Result "*"]

            1. d4 d5 2. c4 *
        """.trimIndent()

        val games = PgnParser.parseAll(multi)
        assertEquals(2, games.size)
        assertEquals("Re8#", games[0].mainline[0].san)
        assertEquals(3, games[1].mainline.size)
    }

    @Test
    fun parsesAllBuiltInSampleGamesCleanly() {
        for (sample in SampleGames.all) {
            val parsed = PgnParser.parseFirst(sample.pgn)
            assertNotNull("Failed to parse ${sample.title}", parsed)
            assertTrue("Expected moves in ${sample.title}", parsed!!.mainline.isNotEmpty())
            assertTrue("Unexpected warnings in ${sample.title}: ${parsed.warnings}", parsed.warnings.isEmpty())
        }
    }

    @Test
    fun parsesGluedNagsGluedTagsStrayBracesAndBracketedSharePrefix() {
        val raw = """
            [Shared via Mobile] Check out my games:
            [Event "Game One"]
            [Result "1-0"]

            1. e4$1 e5$2 } 2. Nf3 1-0[Event "Game Two"]
            [Result "*"]
            1. d4$3 d5 *
        """.trimIndent()

        val games = PgnParser.parseAll(raw)
        assertEquals(2, games.size)

        val g1 = games[0]
        assertEquals("Game One", g1.event)
        assertEquals("1-0", g1.result)
        assertEquals(listOf("e4", "e5", "Nf3"), g1.mainline.map { it.san })
        assertTrue(g1.mainline[0].nags.contains(1))
        assertTrue(g1.mainline[1].nags.contains(2))

        val g2 = games[1]
        assertEquals("Game Two", g2.event)
        assertEquals(listOf("d4", "d5"), g2.mainline.map { it.san })
        assertTrue(g2.mainline[0].nags.contains(3))
    }
}
