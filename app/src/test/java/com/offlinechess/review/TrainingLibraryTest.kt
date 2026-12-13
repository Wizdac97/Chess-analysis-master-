package com.offlinechess.review

import com.offlinechess.review.chess.ChessPosition
import com.offlinechess.review.chess.GameStatus
import com.offlinechess.review.training.MiddlegameTacticsLibrary
import com.offlinechess.review.training.OpeningLineType
import com.offlinechess.review.training.OpeningsLibrary
import com.offlinechess.review.training.PuzzleEloTier
import com.offlinechess.review.training.PuzzleTheme
import com.offlinechess.review.training.PuzzlesLibrary
import com.offlinechess.review.training.TacticCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TrainingLibraryTest {

    @Test
    fun allOpeningsHaveUniqueIdsDeepLinesStrategicPlansAnd100PercentLegalMoves() {
        val families = OpeningsLibrary.families
        val openings = OpeningsLibrary.all
        assertTrue("Expected at least 15 opening families, found ${families.size}", families.size >= 15)
        assertTrue("Expected at least 60 opening variations, found ${openings.size}", openings.size >= 60)
        assertEquals("Duplicate family IDs found", families.size, families.map { it.id }.toSet().size)
        assertEquals("Duplicate opening IDs found", openings.size, openings.map { it.id }.toSet().size)

        val errors = mutableListOf<String>()
        for (family in families) {
            if (family.variations.size < 3) {
                errors += "Family ${family.id} has fewer than 3 variations (${family.variations.size})"
            }
            for (opening in family.variations) {
                if (opening.familyId != family.id) {
                    errors += "Opening ${opening.id} familyId='${opening.familyId}' != '${family.id}'"
                }
                val minPlies = when (opening.lineType) {
                    OpeningLineType.MAINLINE -> 18
                    OpeningLineType.SIDELINE -> 16
                    OpeningLineType.TRAP -> 14
                }
                if (opening.moves.size < minPlies) {
                    errors += "Opening ${opening.id} (${opening.lineType}) has only ${opening.moves.size} plies (expected >= $minPlies)"
                }
                if (opening.strategicPlans.size < 3 || opening.strategicPlans.any { it.isBlank() }) {
                    errors += "Opening ${opening.id} must have at least 3 non-blank strategic plans"
                }
                var pos = ChessPosition.initial()
                for ((idx, ply) in opening.moves.withIndex()) {
                    val move = pos.sanToMove(ply.san)
                    if (move == null) {
                        errors += "Illegal move '${ply.san}' at ply ${idx + 1} in '${opening.fullTitle}' (${opening.id}, pos=${pos.toFen()})"
                        break
                    }
                    if (ply.tip.isBlank()) {
                        errors += "Blank tip at ply ${idx + 1} in ${opening.id}"
                    }
                    pos = pos.applyMove(move)
                }
            }
        }
        assertTrue("Opening validation errors (${errors.size}):\n${errors.joinToString("\n")}", errors.isEmpty())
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

    @Test
    fun allMiddlegameTacticsCoverAll16MotifsWithSignalsAnd100PercentLegalMoves() {
        val motifs = MiddlegameTacticsLibrary.motifs
        val drills = MiddlegameTacticsLibrary.allDrills

        assertEquals("Expected 16 middlegame tactical motifs, found ${motifs.size}", 16, motifs.size)
        assertTrue("Expected at least 64 middlegame tactic drills, found ${drills.size}", drills.size >= 64)
        assertEquals("Duplicate motif IDs found", motifs.size, motifs.map { it.id }.toSet().size)
        assertEquals("Duplicate drill IDs found", drills.size, drills.map { it.id }.toSet().size)

        for (category in TacticCategory.values()) {
            val count = motifs.count { it.category == category }
            assertTrue("Expected at least 4 motifs in ${category.label}, found $count", count >= 4)
        }

        val errors = mutableListOf<String>()
        for (motif in motifs) {
            if (motif.guideOverview.isBlank()) {
                errors += "Motif ${motif.id} has blank guideOverview"
            }
            if (motif.recognitionSignals.size < 3 || motif.recognitionSignals.any { it.isBlank() }) {
                errors += "Motif ${motif.id} must have at least 3 non-blank recognitionSignals"
            }
            if (motif.drills.size < 4) {
                errors += "Motif ${motif.id} has fewer than 4 drills (${motif.drills.size})"
            }
            for (drill in motif.drills) {
                if (drill.motifId != motif.id) {
                    errors += "Drill ${drill.id} motifId='${drill.motifId}' != '${motif.id}'"
                }
                if (drill.signalHint.isBlank() || drill.takeaway.isBlank()) {
                    errors += "Drill ${drill.id} must have non-blank signalHint and takeaway"
                }
                if (drill.solutionSan.isEmpty() || drill.solutionSan.size % 2 != 1) {
                    errors += "Drill ${drill.id}: must have odd number of solution plies (${drill.solutionSan.size})"
                    continue
                }
                var pos = try {
                    ChessPosition.fromFen(drill.fen)
                } catch (e: Exception) {
                    errors += "Drill ${drill.id}: invalid FEN (${drill.fen}) - ${e.message}"
                    continue
                }
                if (pos.isInCheck(pos.sideToMove.opposite())) {
                    errors += "Drill ${drill.id}: opponent king already in check at start (FEN=${drill.fen})"
                    continue
                }
                var failed = false
                for ((idx, san) in drill.solutionSan.withIndex()) {
                    val mv = pos.sanToMove(san)
                    if (mv == null) {
                        errors += "Drill ${drill.id} (${drill.title}): illegal move '$san' at step ${idx + 1} (pos=${pos.toFen()})"
                        failed = true
                        break
                    }
                    val canonical = pos.moveToSan(mv)
                    pos = pos.applyMove(mv)
                    if (san.endsWith("+") && !canonical.endsWith("+") && !canonical.endsWith("#")) {
                        errors += "Drill ${drill.id}: move '$san' at step ${idx + 1} did not give check (canonical='$canonical')"
                    }
                    if (san.endsWith("#") && pos.evaluateGameStatus() != GameStatus.CHECKMATE) {
                        errors += "Drill ${drill.id} (${drill.title}): expected CHECKMATE after '$san' at step ${idx + 1}, got ${pos.evaluateGameStatus()} (pos=${pos.toFen()})"
                    }
                }
                if (!failed && drill.solutionSan.last().endsWith("#")) {
                    if (pos.evaluateGameStatus() != GameStatus.CHECKMATE) {
                        errors += "Drill ${drill.id}: final position is not CHECKMATE"
                    }
                }
            }
        }
        assertTrue(
            "Middlegame tactics validation errors (${errors.size}):\n${errors.joinToString("\n")}",
            errors.isEmpty()
        )
    }
}
