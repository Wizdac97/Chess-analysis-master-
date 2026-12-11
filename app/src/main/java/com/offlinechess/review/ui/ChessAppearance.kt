package com.offlinechess.review.ui

/**
 * Premium appearance catalogue: board finishes, piece sets and sound packs.
 *
 * This file is intentionally free of Android / Compose types so the same specs drive the
 * on-device renderers and the offline asset preview tooling.
 */

enum class SquareMaterial {
    /** Clean flat colour with an imperceptible paper micro-texture (anti-banding). */
    FLAT,
    /** Plank-sawn hardwood: growth rings, warped figure, fibres and open pores. */
    WOOD,
    /** Polished marble: turbulent veining over cloudy mineral body. */
    MARBLE,
    /** Satin brushed metal: anisotropic micro-scratches with a soft sheen. */
    BRUSHED_METAL,
    /** Honed stone / slate: low-contrast mottling with sparse mineral flecks. */
    STONE
}

enum class FrameStyle { NONE, WOOD, METAL, STONE }

/**
 * Surface recipe for one colour of square.
 * @param base dominant body colour
 * @param accent grain / vein / scratch colour
 * @param accent2 secondary figure colour (latewood highlight, fine veins, flecks)
 * @param intensity 0..1 strength of the figure over the base colour
 */
class SquareFinish(
    val material: SquareMaterial,
    val base: Int,
    val accent: Int,
    val accent2: Int,
    val intensity: Float = 1f
)

enum class BoardTheme(
    val displayName: String,
    val lightSquareArgb: Long,
    val darkSquareArgb: Long,
    val highlightArgb: Long,
    val light: SquareFinish,
    val dark: SquareFinish,
    val selectedArgb: Long,
    val frame: FrameStyle,
    val frameOuterArgb: Long,
    val frameInnerArgb: Long,
    val frameInlayArgb: Long,
    /** 0..1 polished lacquer / stone gloss sheen. */
    val gloss: Float,
    /** Inlaid-tile bevel on each square edge. */
    val bevel: Boolean,
    /** Colour of the dust ring kicked up when a piece lands. */
    val impactArgb: Long,
    val seed: Int
) {
    WOOD_BROWN(
        displayName = "Royal Walnut",
        lightSquareArgb = 0xFFE6C99C,
        darkSquareArgb = 0xFF8A5A36,
        highlightArgb = 0xFFE9C454,
        light = SquareFinish(SquareMaterial.WOOD, 0xFFE8CB9C.toInt(), 0xFFC49A62.toInt(), 0xFFF6E1BA.toInt(), 0.85f),
        dark = SquareFinish(SquareMaterial.WOOD, 0xFF8C5B37.toInt(), 0xFF57331C.toInt(), 0xFFAA744B.toInt(), 1f),
        selectedArgb = 0xFFF1D46B,
        frame = FrameStyle.WOOD,
        frameOuterArgb = 0xFF2E1A0F,
        frameInnerArgb = 0xFF5A3720,
        frameInlayArgb = 0xFFD4AE6E,
        gloss = 0.32f,
        bevel = true,
        impactArgb = 0xFFFFF1D2,
        seed = 1907
    ),
    ROSEWOOD(
        displayName = "Rosewood",
        lightSquareArgb = 0xFFF0D7A6,
        darkSquareArgb = 0xFF6E2C1F,
        highlightArgb = 0xFFEDBB4C,
        light = SquareFinish(SquareMaterial.WOOD, 0xFFF1D8A7.toInt(), 0xFFD2AB6D.toInt(), 0xFFFBEACB.toInt(), 0.7f),
        dark = SquareFinish(SquareMaterial.WOOD, 0xFF6F2D1F.toInt(), 0xFF35110A.toInt(), 0xFF8E3F2B.toInt(), 1f),
        selectedArgb = 0xFFF4CB61,
        frame = FrameStyle.WOOD,
        frameOuterArgb = 0xFF1F0B06,
        frameInnerArgb = 0xFF461A10,
        frameInlayArgb = 0xFFDDB574,
        gloss = 0.4f,
        bevel = true,
        impactArgb = 0xFFFFEBD0,
        seed = 4421
    ),
    CARRARA_MARBLE(
        displayName = "Carrara Marble",
        lightSquareArgb = 0xFFECEAE6,
        darkSquareArgb = 0xFF5D6167,
        highlightArgb = 0xFFE6D27C,
        light = SquareFinish(SquareMaterial.MARBLE, 0xFFEEECE8.toInt(), 0xFF8F949B.toInt(), 0xFFC9CBCF.toInt(), 0.9f),
        dark = SquareFinish(SquareMaterial.MARBLE, 0xFF5B5F66.toInt(), 0xFFDADCDF.toInt(), 0xFF777C84.toInt(), 0.85f),
        selectedArgb = 0xFFF0DF8E,
        frame = FrameStyle.STONE,
        frameOuterArgb = 0xFF232528,
        frameInnerArgb = 0xFF43464C,
        frameInlayArgb = 0xFFD5D8DD,
        gloss = 0.55f,
        bevel = true,
        impactArgb = 0xFFFFFFFF,
        seed = 1504
    ),
    EMERALD_MARBLE(
        displayName = "Verde Imperiale",
        lightSquareArgb = 0xFFEFE8DA,
        darkSquareArgb = 0xFF1F5443,
        highlightArgb = 0xFFE5CF6C,
        light = SquareFinish(SquareMaterial.MARBLE, 0xFFF0E9DB.toInt(), 0xFFB3A78F.toInt(), 0xFFD9CFBD.toInt(), 0.75f),
        dark = SquareFinish(SquareMaterial.MARBLE, 0xFF1E5343.toInt(), 0xFFA6D6C1.toInt(), 0xFF2F6E59.toInt(), 0.9f),
        selectedArgb = 0xFFEED97E,
        frame = FrameStyle.STONE,
        frameOuterArgb = 0xFF0C231B,
        frameInnerArgb = 0xFF1A4134,
        frameInlayArgb = 0xFFD8B86C,
        gloss = 0.55f,
        bevel = true,
        impactArgb = 0xFFFFFBEA,
        seed = 2718
    ),
    OBSIDIAN_GOLD(
        displayName = "Obsidian & Gold",
        lightSquareArgb = 0xFFCBB07B,
        darkSquareArgb = 0xFF18191C,
        highlightArgb = 0xFFF3D37A,
        light = SquareFinish(SquareMaterial.BRUSHED_METAL, 0xFFCDB27D.toInt(), 0xFFEAD6A6.toInt(), 0xFFA78A55.toInt(), 1f),
        dark = SquareFinish(SquareMaterial.STONE, 0xFF18191C.toInt(), 0xFF2F3238.toInt(), 0xFFD8C08A.toInt(), 1f),
        selectedArgb = 0xFFF7DC8C,
        frame = FrameStyle.METAL,
        frameOuterArgb = 0xFF09090B,
        frameInnerArgb = 0xFF1D1E22,
        frameInlayArgb = 0xFFD9BC7A,
        gloss = 0.6f,
        bevel = true,
        impactArgb = 0xFFFFE6A8,
        seed = 999
    ),
    CLASSIC_GREEN(
        displayName = "Tournament Green",
        lightSquareArgb = 0xFFEEEED2,
        darkSquareArgb = 0xFF769656,
        highlightArgb = 0xFFF5F682,
        light = SquareFinish(SquareMaterial.FLAT, 0xFFEEEED2.toInt(), 0xFFE2E2C4.toInt(), 0xFFF6F6E0.toInt(), 1f),
        dark = SquareFinish(SquareMaterial.FLAT, 0xFF769656.toInt(), 0xFF6C8C4D.toInt(), 0xFF7FA05E.toInt(), 1f),
        selectedArgb = 0xFFECEE5A,
        frame = FrameStyle.NONE,
        frameOuterArgb = 0xFF000000,
        frameInnerArgb = 0xFF000000,
        frameInlayArgb = 0xFF000000,
        gloss = 0f,
        bevel = false,
        impactArgb = 0xFFFFFFFF,
        seed = 7
    ),
    MIDNIGHT_BLUE(
        displayName = "Nordic Slate",
        lightSquareArgb = 0xFFDEE3E6,
        darkSquareArgb = 0xFF62819A,
        highlightArgb = 0xFFA9CF57,
        light = SquareFinish(SquareMaterial.STONE, 0xFFDFE4E7.toInt(), 0xFFC8D0D6.toInt(), 0xFFF2F5F7.toInt(), 0.6f),
        dark = SquareFinish(SquareMaterial.STONE, 0xFF62819A.toInt(), 0xFF4F6C84.toInt(), 0xFF86A2B8.toInt(), 0.75f),
        selectedArgb = 0xFFC2DC6E,
        frame = FrameStyle.NONE,
        frameOuterArgb = 0xFF000000,
        frameInnerArgb = 0xFF000000,
        frameInlayArgb = 0xFF000000,
        gloss = 0.12f,
        bevel = false,
        impactArgb = 0xFFFFFFFF,
        seed = 6060
    );

    val hasFrame: Boolean get() = frame != FrameStyle.NONE

    companion object {
        val DEFAULT = WOOD_BROWN
        fun fromName(name: String?): BoardTheme = values().firstOrNull { it.name == name } ?: DEFAULT
    }
}

enum class PieceSet(val displayName: String, val tagline: String) {
    ROYAL_STAUNTON("Royal Staunton", "Boxwood & ebony"),
    MARBLE("Carrara & Nero", "Polished marble"),
    GILDED("Gilded", "Gold & black chrome"),
    PORCELAIN("Porcelain", "Matte ceramic"),
    NEO("Neo Classic", "Flat vector");

    companion object {
        val DEFAULT = ROYAL_STAUNTON
        fun fromName(name: String?): PieceSet = values().firstOrNull { it.name == name } ?: DEFAULT
    }
}

enum class SoundPack(
    val displayName: String,
    val tagline: String,
    val isSilent: Boolean = false
) {
    WOOD("Walnut Wood", "Felted boxwood on walnut"),
    TOURNAMENT("Tournament Classic", "Weighted plastic on vinyl"),
    VELVET_FELT("Velvet Felt", "Soft baize & muted felt thump"),
    GRANDMASTER_IVORY("Grandmaster Ivory", "Crisp weighted ivory snap");

    companion object {
        val DEFAULT = WOOD

        fun fromName(name: String?): SoundPack = when (name) {
            "WOOD" -> WOOD
            "TOURNAMENT" -> TOURNAMENT
            "VELVET_FELT" -> VELVET_FELT
            "GRANDMASTER_IVORY" -> GRANDMASTER_IVORY
            // Graceful fallback for users upgrading from removed legacy sound packs
            "ZEN" -> VELVET_FELT
            "STONE", "GLASS", "METAL", "MECHANICAL" -> GRANDMASTER_IVORY
            else -> DEFAULT
        }
    }
}
