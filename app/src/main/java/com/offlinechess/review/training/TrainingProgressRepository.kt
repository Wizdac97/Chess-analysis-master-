package com.offlinechess.review.training

import android.content.Context
import android.content.SharedPreferences

/**
 * Lightweight offline SharedPreferences persistence for opening mastery,
 * solved puzzles, solve streaks, and adaptive puzzle Elo rating.
 */
class TrainingProgressRepository(context: Context) {

    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    fun load(): TrainingProgress {
        val mastered = prefs.getStringSet(KEY_MASTERED_OPENINGS, emptySet())?.toSet() ?: emptySet()
        val masteredTactics = prefs.getStringSet(KEY_MASTERED_TACTICS, emptySet())?.toSet() ?: emptySet()
        val solved = prefs.getStringSet(KEY_SOLVED_PUZZLES, emptySet())?.toSet() ?: emptySet()
        val streak = prefs.getInt(KEY_CURRENT_STREAK, 0).coerceAtLeast(0)
        val bestStreak = prefs.getInt(KEY_BEST_STREAK, 0).coerceAtLeast(streak)
        val elo = prefs.getInt(KEY_USER_PUZZLE_ELO, DEFAULT_ELO).coerceIn(400, 2800)
        return TrainingProgress(
            masteredOpeningIds = mastered,
            masteredTacticDrillIds = masteredTactics,
            solvedPuzzleIds = solved,
            currentPuzzleStreak = streak,
            bestPuzzleStreak = bestStreak,
            userPuzzleElo = elo
        )
    }

    fun markOpeningMastered(openingId: String): TrainingProgress {
        val current = load()
        val updated = current.masteredOpeningIds + openingId
        prefs.edit().putStringSet(KEY_MASTERED_OPENINGS, updated).apply()
        return current.copy(masteredOpeningIds = updated)
    }

    fun markTacticDrillMastered(drillId: String): TrainingProgress {
        val current = load()
        val updated = current.masteredTacticDrillIds + drillId
        prefs.edit().putStringSet(KEY_MASTERED_TACTICS, updated).apply()
        return current.copy(masteredTacticDrillIds = updated)
    }

    fun recordPuzzleSolved(
        puzzleId: String,
        puzzleElo: Int,
        cleanFirstTry: Boolean
    ): TrainingProgress {
        val current = load()
        val alreadySolved = puzzleId in current.solvedPuzzleIds
        val updatedSolved = current.solvedPuzzleIds + puzzleId
        val nextStreak = if (cleanFirstTry) current.currentPuzzleStreak + 1 else current.currentPuzzleStreak
        val nextBest = maxOf(current.bestPuzzleStreak, nextStreak)
        val nextElo = if (!alreadySolved && cleanFirstTry) {
            computeNextElo(current.userPuzzleElo, puzzleElo, won = true)
        } else {
            current.userPuzzleElo
        }
        prefs.edit()
            .putStringSet(KEY_SOLVED_PUZZLES, updatedSolved)
            .putInt(KEY_CURRENT_STREAK, nextStreak)
            .putInt(KEY_BEST_STREAK, nextBest)
            .putInt(KEY_USER_PUZZLE_ELO, nextElo)
            .apply()
        return current.copy(
            solvedPuzzleIds = updatedSolved,
            currentPuzzleStreak = nextStreak,
            bestPuzzleStreak = nextBest,
            userPuzzleElo = nextElo
        )
    }

    fun recordPuzzleMistake(puzzleElo: Int, alreadySolved: Boolean): TrainingProgress {
        val current = load()
        val nextElo = if (!alreadySolved) {
            computeNextElo(current.userPuzzleElo, puzzleElo, won = false)
        } else {
            current.userPuzzleElo
        }
        prefs.edit()
            .putInt(KEY_CURRENT_STREAK, 0)
            .putInt(KEY_USER_PUZZLE_ELO, nextElo)
            .apply()
        return current.copy(
            currentPuzzleStreak = 0,
            userPuzzleElo = nextElo
        )
    }

    private fun computeNextElo(playerElo: Int, puzzleElo: Int, won: Boolean): Int {
        val expected = 1.0 / (1.0 + Math.pow(10.0, (puzzleElo - playerElo) / 400.0))
        val actual = if (won) 1.0 else 0.0
        val k = 32.0
        val delta = Math.round(k * (actual - expected)).toInt()
        val adjustedDelta = when {
            won && delta < 4 -> 4
            !won && delta > -4 -> -4
            else -> delta
        }
        return (playerElo + adjustedDelta).coerceIn(400, 2800)
    }

    companion object {
        private const val PREFS_NAME = "brilliant_training_progress_v1"
        private const val KEY_MASTERED_OPENINGS = "mastered_openings"
        private const val KEY_MASTERED_TACTICS = "mastered_tactic_drills"
        private const val KEY_SOLVED_PUZZLES = "solved_puzzles"
        private const val KEY_CURRENT_STREAK = "current_puzzle_streak"
        private const val KEY_BEST_STREAK = "best_puzzle_streak"
        private const val KEY_USER_PUZZLE_ELO = "user_puzzle_elo"
        const val DEFAULT_ELO = 1000
    }
}
