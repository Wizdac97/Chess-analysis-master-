package com.offlinechess.review.training

/**
 * Complete offline Middlegame Tactics curriculum covering all 16 major tactical motifs
 * across 4 strategic categories (64 verified interactive middlegame drills).
 */
object MiddlegameTacticsLibrary {

    val motifs: List<TacticMotifGroup> =
        MiddlegameTacticsDataPart1.motifs + MiddlegameTacticsDataPart2.motifs

    val allDrills: List<MiddlegameTacticDrill> = motifs.flatMap { it.drills }

    fun findMotifById(motifId: String): TacticMotifGroup? =
        motifs.firstOrNull { it.id == motifId }

    fun findDrillById(drillId: String): MiddlegameTacticDrill? =
        allDrills.firstOrNull { it.id == drillId }

    fun motifFor(drill: MiddlegameTacticDrill): TacticMotifGroup =
        findMotifById(drill.motifId) ?: motifs.first()
}
