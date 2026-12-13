package com.offlinechess.review.training

/**
 * Combined offline catalog of 66 verified tactical chess puzzles strictly ordered
 * from 600 Elo (Beginner) to 2400 Elo (Master).
 */
object PuzzlesLibrary {

    val all: List<ChessPuzzle> by lazy {
        (PuzzlesLibraryBasic.puzzles + PuzzlesLibraryMaster.puzzles)
            .sortedBy { it.elo }
    }

    fun findById(id: String): ChessPuzzle? = all.firstOrNull { it.id == id }

    fun nextAfter(currentId: String): ChessPuzzle? {
        val list = all
        val idx = list.indexOfFirst { it.id == currentId }
        if (idx < 0 || idx + 1 >= list.size) return list.firstOrNull()
        return list[idx + 1]
    }

    fun nextUnsolved(solvedIds: Set<String>, afterId: String? = null): ChessPuzzle? {
        val list = all
        if (afterId != null) {
            val idx = list.indexOfFirst { it.id == afterId }
            if (idx >= 0) {
                for (i in (idx + 1) until list.size) {
                    if (list[i].id !in solvedIds) return list[i]
                }
            }
        }
        return list.firstOrNull { it.id !in solvedIds } ?: list.firstOrNull()
    }
}
