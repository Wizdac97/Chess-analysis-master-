package com.offlinechess.review.training

import com.offlinechess.review.chess.PieceColor

enum class OpeningCategory(val label: String) {
    OPEN_1E4("Open 1.e4"),
    SEMI_OPEN("Semi-Open"),
    CLOSED_1D4("Closed 1.d4"),
    INDIAN("Indian"),
    FLANK("Flank"),
    GAMBIT("Gambits")
}

enum class OpeningDifficulty(val label: String) {
    BEGINNER("Beginner"),
    INTERMEDIATE("Club"),
    ADVANCED("Master")
}

enum class OpeningLineType(val label: String) {
    MAINLINE("Mainline"),
    SIDELINE("Sideline"),
    TRAP("Trap / Gambit")
}

data class OpeningPly(
    val san: String,
    val tip: String
)

data class OpeningLesson(
    val id: String,
    val familyId: String,
    val eco: String,
    val name: String,
    val variation: String,
    val category: OpeningCategory,
    val side: PieceColor,
    val difficulty: OpeningDifficulty,
    val lineType: OpeningLineType = OpeningLineType.MAINLINE,
    val summary: String,
    val moves: List<OpeningPly>,
    val strategicPlans: List<String> = emptyList()
) {
    val fullTitle: String
        get() = if (variation.isBlank()) name else "$name: $variation"

    val fullMoveCount: Int
        get() = (moves.size + 1) / 2

    val depthLabel: String
        get() = "$fullMoveCount moves • ${moves.size} ply"

    val previewLine: String
        get() = buildString {
            moves.forEachIndexed { idx, ply ->
                if (idx % 2 == 0) {
                    if (idx > 0) append(' ')
                    append("${idx / 2 + 1}. ")
                } else {
                    append(' ')
                }
                append(ply.san)
            }
        }
}

data class OpeningFamilyGroup(
    val id: String,
    val name: String,
    val ecoRange: String,
    val category: OpeningCategory,
    val tagline: String,
    val variations: List<OpeningLesson>
) {
    val sides: Set<PieceColor>
        get() = variations.map { it.side }.toSet()

    fun masteredCount(masteredIds: Set<String>): Int =
        variations.count { it.id in masteredIds }
}

enum class PuzzleEloTier(
    val label: String,
    val shortTitle: String,
    val minElo: Int,
    val maxElo: Int
) {
    BEGINNER("600–999", "Beginner", 600, 999),
    NOVICE("1000–1299", "Club Novice", 1000, 1299),
    INTERMEDIATE("1300–1599", "Intermediate", 1300, 1599),
    ADVANCED("1600–1899", "Advanced", 1600, 1899),
    EXPERT("1900–2199", "Expert", 1900, 2199),
    MASTER("2200–2400", "Master", 2200, 2400);

    fun matches(elo: Int): Boolean = elo in minElo..maxElo

    companion object {
        fun forElo(elo: Int): PuzzleEloTier =
            values().firstOrNull { elo in it.minElo..it.maxElo }
                ?: if (elo < 600) BEGINNER else MASTER
    }
}

enum class PuzzleTheme(val label: String) {
    MATE("Checkmate"),
    FORK("Fork"),
    PIN_SKEWER("Pin & Skewer"),
    SACRIFICE("Sacrifice"),
    DISCOVERED("Discovery"),
    DEFLECTION("Deflection"),
    ENDGAME("Endgame")
}

data class ChessPuzzle(
    val id: String,
    val title: String,
    val elo: Int,
    val theme: PuzzleTheme,
    val fen: String,
    val solutionSan: List<String>,
    val explanation: String
) {
    val tier: PuzzleEloTier
        get() = PuzzleEloTier.forElo(elo)
}

enum class TacticCategory(val label: String) {
    DIRECT_ATTACKS("Direct Attacks"),
    DISRUPTING_DEFENDERS("Defenders"),
    GEOMETRY_TEMPO("Geometry & Tempo"),
    KING_ATTACKS("King Attacks")
}

enum class TacticDifficulty(val label: String) {
    CLUB("Club"),
    ADVANCED("Advanced"),
    MASTER("Master")
}

data class MiddlegameTacticDrill(
    val id: String,
    val motifId: String,
    val title: String,
    val difficulty: TacticDifficulty,
    val fen: String,
    val solutionSan: List<String>,
    val signalHint: String,
    val takeaway: String
) {
    val sideToMove: PieceColor
        get() = if (fen.split(' ').getOrNull(1) == "b") PieceColor.BLACK else PieceColor.WHITE
}

data class TacticMotifGroup(
    val id: String,
    val name: String,
    val category: TacticCategory,
    val tagline: String,
    val guideOverview: String,
    val recognitionSignals: List<String>,
    val drills: List<MiddlegameTacticDrill>
) {
    fun masteredCount(masteredIds: Set<String>): Int =
        drills.count { it.id in masteredIds }
}

data class TrainingProgress(
    val masteredOpeningIds: Set<String> = emptySet(),
    val masteredTacticDrillIds: Set<String> = emptySet(),
    val solvedPuzzleIds: Set<String> = emptySet(),
    val currentPuzzleStreak: Int = 0,
    val bestPuzzleStreak: Int = 0,
    val userPuzzleElo: Int = 1000
)
