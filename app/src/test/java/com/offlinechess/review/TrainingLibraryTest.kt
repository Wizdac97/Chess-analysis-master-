package com.offlinechess.review

import com.offlinechess.review.chess.ChessPosition
import com.offlinechess.review.chess.GameStatus
import com.offlinechess.review.training.OpeningsLibrary
import com.offlinechess.review.training.PuzzleEloTier
import com.offlinechess.review.training.PuzzleTheme
import com.offlinechess.review.training.PuzzlesLibrary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrainingLibraryTest {

    @Test
    fun allOpeningsHaveUniqueIdsAnd100PercentLegalMoves() {
        val openings = OpeningsLibrary.all
        assertTrue("Expected at least 30 openings, found ${openings.size}", openings.size >= 30)
        assertEquals("Duplicate opening IDs found", openings.size, openings.map { it.id }.toSet().size)

        for (opening in openings) {
            assertTrue("Opening ${opening.id} should have at least 6 plies", opening.moves.size >= 6)
            var pos = ChessPosition.initial()
            for ((idx, ply) in opening.moves.withIndex()) {
                val move = pos.sanToMove(ply.san)
                assertNotNull(
                    "Illegal move '${ply.san}' at ply ${idx + 1} in opening '${opening.fullTitle}' (${opening.id})",
                    move
                )
                assertTrue("Tip should not be blank in ${opening.id} ply ${idx + 1}", ply.tip.isNotBlank())
                pos = pos.applyMove(move!!)
            }
        }
    }

    @Test
    fun allPuzzlesAreStrictlySortedByEloCoverAllTiersAndHaveLegalForcingSolutions() {
        val puzzles = PuzzlesLibrary.all
        assertTrue("Expected at least 60 puzzles, found ${puzzles.size}", puzzles.size >= 60)
        assertEquals("Duplicate puzzle IDs found", puzzles.size, puzzles.map { it.id }.toSet().size)

        // Strictly non-decreasing Elo ordering
        for (i in 1 until puzzles.size) {
            assertTrue(
                "Puzzles not ordered by Elo: ${puzzles[i - 1].id} (${puzzles[i - 1].elo}) > ${puzzles[i].id} (${puzzles[i].elo})",
                puzzles[i - 1].elo <= puzzles[i].elo
            )
        }

        // Every Elo tier must have strong coverage
        for (tier in PuzzleEloTier.values()) {
            val count = puzzles.count { it.tier == tier }
            assertTrue("Expected at least 10 puzzles in tier ${tier.label}, found $count", count >= 10)
        }

        // Validate every puzzle's FEN, legality, check/mate accuracy across all puzzles
        val errors = mutableListOf<String>()
        for (puzzle in puzzles) {
            if (puzzle.solutionSan.size % 2 != 1) {
                errors += "${puzzle.id}: must have odd number of solution plies (${puzzle.solutionSan.size})"
                continue
            }
            var pos = try {
                ChessPosition.fromFen(puzzle.fen)
            } catch (e: Exception) {
                errors += "${puzzle.id}: invalid FEN (${puzzle.fen}) - ${e.message}"
                continue
            }
            if (pos.isInCheck(pos.sideToMove.opposite())) {
                errors += "${puzzle.id}: opponent king already in check at start (FEN=${puzzle.fen})"
                continue
            }
            var failed = false
            for ((idx, san) in puzzle.solutionSan.withIndex()) {
                val mv = pos.sanToMove(san)
                if (mv == null) {
                    errors += "${puzzle.id} (${puzzle.title}): illegal move '$san' at step ${idx + 1} (pos=${pos.toFen()})"
                    failed = true
                    break
                }
                val canonical = pos.moveToSan(mv)
                pos = pos.applyMove(mv)
                if (san.endsWith("+") && !canonical.endsWith("+") && !canonical.endsWith("#")) {
                    errors += "${puzzle.id}: move '$san' at step ${idx + 1} did not give check (canonical='$canonical')"
                }
            }
            if (!failed) {
                val finalSan = puzzle.solutionSan.last()
                if (finalSan.endsWith("#") || puzzle.theme == PuzzleTheme.MATE) {
                    if (pos.evaluateGameStatus() != GameStatus.CHECKMATE) {
                        errors += "${puzzle.id} (${puzzle.title}): expected CHECKMATE after '$finalSan', got ${pos.evaluateGameStatus()} (pos=${pos.toFen()})"
                    }
                }
            }
        }
        assertTrue("Puzzle validation errors (${errors.size}):\n${errors.joinToString("\n")}", errors.isEmpty())
    }
}
