package com.offlinechess.review.training

/**
 * Unified offline repertoire of 16 Opening Families and 68 deep variations
 * spanning all ECO families (A00–E99), combining sharp 16–18 ply traps/gambits
 * with deep 20–24 ply classical and championship mainlines.
 */
object OpeningsLibrary {

    val families: List<OpeningFamilyGroup> =
        OpeningsDataOpenGames.families +
            OpeningsDataSemiOpen.families +
            OpeningsDataClosedGames.families +
            OpeningsDataIndianFlank.families

    val all: List<OpeningLesson> = families.flatMap { it.variations }

    fun findById(id: String): OpeningLesson? = all.firstOrNull { it.id == id }

    fun findFamilyById(familyId: String): OpeningFamilyGroup? =
        families.firstOrNull { it.id == familyId }

    fun familyFor(lesson: OpeningLesson): OpeningFamilyGroup? =
        findFamilyById(lesson.familyId)
}
