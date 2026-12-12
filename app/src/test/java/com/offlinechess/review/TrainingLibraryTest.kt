package com.offlinechess.review

import com.offlinechess.review.chess.ChessPosition
import com.offlinechess.review.chess.GameStatus
import com.offlinechess.review.chess.OpeningCatalog
import com.offlinechess.review.chess.PuzzleCatalog
import com.offlinechess.review.pgn.PgnParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrainingLibraryTest {

    @Test
    fun openingCatalogContainsKingsIndianAndScandinavianWithLegalLines() {
        val familyIds = OpeningCatalog.families.map { it.id }.toSet()
        assertTrue("Expected King's Indian Defense", "kings_indian" in familyIds)
        assertTrue("Expected Scandinavian Defense", "scandinavian" in familyIds)

        for (family in OpeningCatalog.families) {
            assertTrue("Family ${family.name} should have variations", family.variations.isNotEmpty())
            for (variation in family.variations) {
                var pos = ChessPosition.initial()
                for (san in variation.movesSan) {
                    val move = pos.sanToMove(san)
                    assertNotNull("Illegal SAN '$san' in ${family.name}: ${variation.name}", move)
                    pos = pos.applyMove(move!!)
                }
                val parsed = PgnParser.parseFirst(variation.toPgn(family.name))
                assertNotNull("PGN failed to parse for ${variation.name}", parsed)
                assertEquals(
                    "Parsed ply count mismatch for ${variation.name}",
                    variation.movesSan.size,
                    parsed!!.mainline.size
                )
            }
        }
    }

    @Test
    fun puzzleCatalogSolutionsAreLegalAndAchieveExpectedOutcome() {
        assertTrue("Expected curated puzzles", PuzzleCatalog.puzzles.size >= 8)
        for (puzzle in PuzzleCatalog.puzzles) {
            var pos = ChessPosition.fromFen(puzzle.fen)
            assertTrue("Solution must be non-empty for ${puzzle.id}", puzzle.solutionUci.isNotEmpty())
            assertTrue(
                "Solution should end on player's move (odd ply count) for ${puzzle.id}",
                puzzle.solutionUci.size % 2 == 1
            )
            for (uci in puzzle.solutionUci) {
                val move = pos.uciToMove(uci)
                assertNotNull("Illegal solution UCI '$uci' in puzzle ${puzzle.id}", move)
                pos = pos.applyMove(move!!)
            }
            if (puzzle.theme.contains("Mate", ignoreCase = true)) {
                assertEquals(
                    "Mate puzzle ${puzzle.id} must end in CHECKMATE",
                    GameStatus.CHECKMATE,
                    pos.evaluateGameStatus()
                )
            }
            val parsed = PgnParser.parseFirst(puzzle.toPgn())
            assertNotNull("Puzzle PGN failed to parse for ${puzzle.id}", parsed)
            assertEquals(puzzle.fen, parsed!!.initialFen)
        }
    }
}
