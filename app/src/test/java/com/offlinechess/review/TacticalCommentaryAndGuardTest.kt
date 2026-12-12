package com.offlinechess.review

import com.offlinechess.review.analysis.MoveClassification
import com.offlinechess.review.analysis.MoveReasoner
import com.offlinechess.review.analysis.TacticalPatternAnalyzer
import com.offlinechess.review.audio.ChessSoundEffect
import com.offlinechess.review.audio.ChessSoundSynthesizer
import com.offlinechess.review.chess.ChessPosition
import com.offlinechess.review.engine.EngineLine
import com.offlinechess.review.engine.PositionEvaluation
import com.offlinechess.review.engine.StockfishUciGuard
import com.offlinechess.review.ui.SoundPack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class TacticalCommentaryAndGuardTest {

    @Test
    fun stockfish19FenGuardSanitizesPhantomCastlingAndInvalidEp() {
        // Phantom KQkq rights when white rooks are gone, plus impossible ep square e6 with no black pawn on e5
        val messyFen = "r3k2r/pppppppp/8/8/8/8/PPPPPPPP/4K3 w KQkq e6 0 1"
        val validated = StockfishUciGuard.sanitizeAndValidateFen(messyFen)
        assertNotNull(validated)
        assertEquals("r3k2r/pppppppp/8/8/8/8/PPPPPPPP/4K3 w kq - 0 1", validated!!.canonicalFen)

        // Illegal: non-moving side (White) is already in check while it's Black's turn
        val illegalOppInCheck = "4k3/8/8/8/8/8/4r3/4K3 b - - 0 1"
        assertNull(StockfishUciGuard.sanitizeAndValidateFen(illegalOppInCheck))

        // Illegal: adjacent kings
        assertNull(StockfishUciGuard.sanitizeAndValidateFen("8/8/8/3kK3/8/8/8/8 w - - 0 1"))

        // Illegal: pawn on rank 8
        assertNull(StockfishUciGuard.sanitizeAndValidateFen("4k1P1/8/8/8/8/8/8/4K3 w - - 0 1"))

        // Control-char UCI injection rejected
        assertNull(StockfishUciGuard.sanitizeUciCommand("position fen 8/8/8/8/8/8/8/8\nquit"))
    }

    @Test
    fun detectsKnightForkAllowedAndMissed() {
        // Black plays a blunder allowing White's Nc7+ royal fork on King e8 & Rook a8
        val posBeforeBlackMove = ChessPosition.fromFen("r3k2r/ppp2ppp/2n5/1N1p4/8/8/PPP2PPP/R3K2R b KQkq - 0 10")
        val blunder = posBeforeBlackMove.sanToMove("a6")!!
        val posAfterBlunder = posBeforeBlackMove.applyMove(blunder)
        val refPv = listOf("b5c7", "e8d7", "c7a8")
        val evalAfter = PositionEvaluation(
            fen = posAfterBlunder.toFen(),
            depth = 16,
            lines = listOf(EngineLine(1, 16, 20, 520, null, null, refPv)),
            bestMoveUci = "b5c7"
        )
        val bestDefense = posBeforeBlackMove.sanToMove("Kd7")!!
        val evalBefore = PositionEvaluation(
            fen = posBeforeBlackMove.toFen(),
            depth = 16,
            lines = listOf(EngineLine(1, 16, 20, 30, null, null, listOf("e8d7"))),
            bestMoveUci = "e8d7"
        )

        val reason = MoveReasoner.explain(
            positionBefore = posBeforeBlackMove,
            positionAfter = posAfterBlunder,
            move = blunder,
            san = "a6",
            classification = MoveClassification.BLUNDER,
            evalBefore = evalBefore,
            evalAfter = evalAfter,
            bestMove = bestDefense,
            bestSan = "Kd7",
            playedBest = false,
            sacrificeCp = 0,
            cpWhiteAfter = 520,
            mateWhiteAfter = null,
            epLoss = 0.42
        )
        assertTrue("Expected knight fork callout, got: $reason", reason.lowercase().contains("fork"))
        assertTrue("Expected Nxc7+ mention, got: $reason", reason.contains("Nxc7+"))
    }

    @Test
    fun detectsAbsolutePinAndSkewerAndBackRankMate() {
        // Pin: Bb5 pins Nc6 straight to Ke8 (d-pawn already moved to d6)
        val pinPos = ChessPosition.fromFen("r1bqkbnr/ppp2ppp/2np4/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R w KQkq - 0 4")
        val bb5 = pinPos.sanToMove("Bb5")!!
        val pinMotif = TacticalPatternAnalyzer.detectPrimaryTactic(pinPos, bb5, listOf("f1b5"))
        assertTrue("Expected Pin motif, got: $pinMotif", pinMotif is TacticalPatternAnalyzer.TacticalMotif.Pin)

        // Skewer: Re1+ skewers Ke5 to Qe8
        val skewerPos = ChessPosition.fromFen("4q3/8/8/4k3/8/8/8/3R2K1 w - - 0 40")
        val re1 = skewerPos.sanToMove("Re1+")!!
        val skewerMotif = TacticalPatternAnalyzer.detectPrimaryTactic(skewerPos, re1, listOf("d1e1", "e5d6", "e1e8"))
        assertTrue("Expected Skewer motif, got: $skewerMotif", skewerMotif is TacticalPatternAnalyzer.TacticalMotif.Skewer)

        // Back-rank mate: Rd8#
        val matePos = ChessPosition.fromFen("6k1/5ppp/8/8/8/8/5PPP/3R2K1 w - - 0 30")
        val rd8 = matePos.sanToMove("Rd8#")!!
        val mateMotif = TacticalPatternAnalyzer.detectPrimaryTactic(matePos, rd8, listOf("d1d8"), mateForMover = 1)
        assertTrue("Expected BackRankMate motif, got: $mateMotif", mateMotif is TacticalPatternAnalyzer.TacticalMotif.BackRankMate)
    }

    @Test
    fun allFourSoundPacksSynthesizeCleanlyAndMigrateLegacyNames() {
        assertEquals(4, SoundPack.values().size)
        assertEquals(SoundPack.WOOD, SoundPack.fromName("WOOD"))
        assertEquals(SoundPack.TOURNAMENT, SoundPack.fromName("TOURNAMENT"))
        assertEquals(SoundPack.VELVET_FELT, SoundPack.fromName("ZEN"))
        assertEquals(SoundPack.GRANDMASTER_IVORY, SoundPack.fromName("STONE"))
        assertEquals(SoundPack.GRANDMASTER_IVORY, SoundPack.fromName("GLASS"))
        assertEquals(SoundPack.GRANDMASTER_IVORY, SoundPack.fromName("METAL"))
        assertEquals(SoundPack.GRANDMASTER_IVORY, SoundPack.fromName("MECHANICAL"))
        assertEquals(SoundPack.DEFAULT, SoundPack.fromName("SILENT"))
        assertEquals(SoundPack.DEFAULT, SoundPack.fromName(null))

        for (pack in SoundPack.values()) {
            for (fx in ChessSoundEffect.values()) {
                val pcm = ChessSoundSynthesizer.synthesize(pack, fx, 0)
                assertTrue("$pack/$fx must be non-empty", pcm.isNotEmpty())
                val peak = pcm.maxOf { abs(it.toInt()) }
                assertTrue("$pack/$fx peak out of range: $peak", peak in 1200..32766)
            }
        }
    }

    @Test
    fun blackOpeningPawnMovesReportAccurateBishopDiagonalColor() {
        val afterE4 = ChessPosition.initial().let { it.applyMove(it.sanToMove("e4")!!) }

        // Black plays 1...d5 -> frees c8 bishop (light-squared!)
        val d5 = afterE4.sanToMove("d5")!!
        val d5Motif = TacticalPatternAnalyzer.detectPositionalMotif(
            posBefore = afterE4,
            posAfter = afterE4.applyMove(d5),
            move = d5,
            cpMoverBefore = 0,
            isBadMove = false
        ) as? TacticalPatternAnalyzer.PositionalMotif.OpeningDevelopment
        assertNotNull("Expected OpeningDevelopment motif for 1...d5", d5Motif)
        assertTrue(
            "Expected d5 to free light-squared bishop, got: ${d5Motif?.freesBishop}",
            d5Motif!!.freesBishop?.contains("light-squared") == true
        )

        // Black plays 1...e5 -> frees f8 bishop (dark-squared!)
        val e5 = afterE4.sanToMove("e5")!!
        val e5Motif = TacticalPatternAnalyzer.detectPositionalMotif(
            posBefore = afterE4,
            posAfter = afterE4.applyMove(e5),
            move = e5,
            cpMoverBefore = 0,
            isBadMove = false
        ) as? TacticalPatternAnalyzer.PositionalMotif.OpeningDevelopment
        assertNotNull("Expected OpeningDevelopment motif for 1...e5", e5Motif)
        assertTrue(
            "Expected e5 to free dark-squared bishop, got: ${e5Motif?.freesBishop}",
            e5Motif!!.freesBishop?.contains("dark-squared") == true
        )
    }
}
