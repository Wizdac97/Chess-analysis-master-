package com.offlinechess.review.analysis

import java.util.Locale

enum class MoveClassification(
    val displayName: String,
    val symbol: String,
    val badgeArgb: Long,
    val textArgb: Long = 0xFFFFFFFF
) {
    BRILLIANT("Brilliant", "!!", 0xFF1BACA6),
    GREAT("Great", "!", 0xFF5C8BB0),
    BEST("Best", "★", 0xFF81B64C),
    EXCELLENT("Excellent", "✓", 0xFF96BC4B),
    GOOD("Good", "✓", 0xFF96AF8B),
    BOOK("Book", "📖", 0xFFA88865),
    INACCURACY("Inaccuracy", "?!", 0xFFF7C631, 0xFF1E1E1E),
    MISTAKE("Mistake", "?", 0xFFE6912C),
    MISS("Miss", "✕", 0xFFEE6B55),
    BLUNDER("Blunder", "??", 0xFFCA3431)
}

data class MoveEvaluationResult(
    val ply: Int,
    val san: String,
    val uci: String,
    val isWhiteMove: Boolean,
    val classification: MoveClassification,
    val winProbBeforeMover: Double,
    val winProbAfterMover: Double,
    val winProbLoss: Double,
    val evalDepth: Int,
    val scoreCpWhiteAfter: Int?,
    val mateWhiteAfter: Int?,
    val bestMoveUci: String?,
    val bestMoveSan: String?,
    val explanation: String,
    val moveAccuracy: Double,
    val bestPvUci: List<String> = emptyList(),
    val refutationPvUci: List<String> = emptyList()
) {
    fun formatEvalAfter(): String {
        mateWhiteAfter?.let { m ->
            return if (m > 0) "M$m" else "-M${kotlin.math.abs(m)}"
        }
        val cp = scoreCpWhiteAfter ?: return "0.0"
        val sign = if (cp > 0) "+" else ""
        return "$sign${String.format(Locale.US, "%.2f", cp / 100.0)}"
    }
}

data class GameReviewSummary(
    val whiteAccuracy: Double,
    val blackAccuracy: Double,
    val whiteCounts: Map<MoveClassification, Int>,
    val blackCounts: Map<MoveClassification, Int>,
    val analyzedPlies: Int,
    val totalPlies: Int
)
