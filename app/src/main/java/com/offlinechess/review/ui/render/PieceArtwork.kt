package com.offlinechess.review.ui.render

import com.offlinechess.review.chess.PieceColor
import com.offlinechess.review.chess.PieceType
import com.offlinechess.review.ui.PieceSet

/**
 * Platform-neutral luxury chess piece artwork engine.
 *
 * All coordinates are authored in a normalized 100×100 square space (base sitting at y=89.5)
 * and rendered onto any [RenderSurface] — Android Canvas on-device (cached as crisp mip-scaled
 * Bitmaps per square size + PieceSet for 60–120fps physics animations) or Java2D offline for
 * design inspection.
 */
object PieceArtwork {

    private data class PieceMaterial(
        val keyLight: Int,        // upper-left lit face
        val midTone: Int,         // cylindrical front-center body
        val coreShadow: Int,      // deep shadow band on right flank
        val rimBounce: Int,       // subtle bounce light along right edge
        val specular: Int,        // crisp sheen highlight ribbon
        val specularAlpha: Float,
        val plinthDark: Int,      // recessed groove / collar underside
        val outline: Int,         // crisp outer contour
        val detail: Int,          // carved interior lines / eyes / crown band
        val accentMetal: Int?,    // optional gold/silver inlay band (e.g. Gilded Black)
        val outerRimLight: Int?,  // subtle studio back-rim light separating dark pieces on dark squares
        val strokeWidth: Float,
        val detailWidth: Float,
        val sheenWidth: Float,
        val isFlatNeo: Boolean = false,
        val isPorcelain: Boolean = false,
        val isMarble: Boolean = false
    )

    private fun materialFor(set: PieceSet, color: PieceColor): PieceMaterial {
        val isWhite = color == PieceColor.WHITE
        return when (set) {
            PieceSet.ROYAL_STAUNTON -> if (isWhite) {
                // Warm antique English Boxwood
                PieceMaterial(
                    keyLight = 0xFFFFFBF0.toInt(),
                    midTone = 0xFFF3E2BE.toInt(),
                    coreShadow = 0xFFC49E66.toInt(),
                    rimBounce = 0xFFE3C998.toInt(),
                    specular = 0xFFFFFFFF.toInt(),
                    specularAlpha = 0.62f,
                    plinthDark = 0xFFA27C46.toInt(),
                    outline = 0xFF362516.toInt(),
                    detail = 0xFF5A3F25.toInt(),
                    accentMetal = null,
                    outerRimLight = null,
                    strokeWidth = 2.55f,
                    detailWidth = 1.65f,
                    sheenWidth = 4.5f
                )
            } else {
                // Hand-rubbed Macassar Ebony
                PieceMaterial(
                    keyLight = 0xFF726359.toInt(),
                    midTone = 0xFF3D342E.toInt(),
                    coreShadow = 0xFF1A1614.toInt(),
                    rimBounce = 0xFF5C5048.toInt(),
                    specular = 0xFFEEE0CE.toInt(),
                    specularAlpha = 0.36f,
                    plinthDark = 0xFF0E0C0B.toInt(),
                    outline = 0xFF0E0B09.toInt(),
                    detail = 0xFFD2BEA3.toInt(),
                    accentMetal = null,
                    outerRimLight = Argb.withAlpha(0xFFEBD9C3.toInt(), 0.22f),
                    strokeWidth = 2.45f,
                    detailWidth = 1.55f,
                    sheenWidth = 4.2f
                )
            }

            PieceSet.MARBLE -> if (isWhite) {
                // Polished Italian Carrara Alabaster
                PieceMaterial(
                    keyLight = 0xFFFFFFFF.toInt(),
                    midTone = 0xFFECEAE6.toInt(),
                    coreShadow = 0xFFAEB0B5.toInt(),
                    rimBounce = 0xFFDADCDF.toInt(),
                    specular = 0xFFFFFFFF.toInt(),
                    specularAlpha = 0.85f,
                    plinthDark = 0xFF8C8F96.toInt(),
                    outline = 0xFF33363C.toInt(),
                    detail = 0xFF5A5E66.toInt(),
                    accentMetal = null,
                    outerRimLight = null,
                    strokeWidth = 2.4f,
                    detailWidth = 1.55f,
                    sheenWidth = 5.2f,
                    isMarble = true
                )
            } else {
                // Honed Nero Marquina Stone
                PieceMaterial(
                    keyLight = 0xFF747B86.toInt(),
                    midTone = 0xFF353A42.toInt(),
                    coreShadow = 0xFF15181C.toInt(),
                    rimBounce = 0xFF666E7A.toInt(),
                    specular = 0xFFEEF3FA.toInt(),
                    specularAlpha = 0.50f,
                    plinthDark = 0xFF0B0C0F.toInt(),
                    outline = 0xFF0A0B0E.toInt(),
                    detail = 0xFFD9E0E8.toInt(),
                    accentMetal = null,
                    outerRimLight = Argb.withAlpha(0xFFE2E8F0.toInt(), 0.26f),
                    strokeWidth = 2.4f,
                    detailWidth = 1.55f,
                    sheenWidth = 5.0f,
                    isMarble = true
                )
            }

            PieceSet.GILDED -> if (isWhite) {
                // 24K Brushed & Burnished Champagne Gold
                PieceMaterial(
                    keyLight = 0xFFFFF8DC.toInt(),
                    midTone = 0xFFE5C169.toInt(),
                    coreShadow = 0xFF8C621D.toInt(),
                    rimBounce = 0xFFF2D68A.toInt(),
                    specular = 0xFFFFFFFF.toInt(),
                    specularAlpha = 0.88f,
                    plinthDark = 0xFF6B4711.toInt(),
                    outline = 0xFF382408.toInt(),
                    detail = 0xFF593B0E.toInt(),
                    accentMetal = 0xFFFFF0B8.toInt(),
                    outerRimLight = null,
                    strokeWidth = 2.4f,
                    detailWidth = 1.55f,
                    sheenWidth = 5.6f
                )
            } else {
                // Smoked Black Chrome with 24K Gold Inlay
                PieceMaterial(
                    keyLight = 0xFF848B96.toInt(),
                    midTone = 0xFF323740.toInt(),
                    coreShadow = 0xFF13161B.toInt(),
                    rimBounce = 0xFF727A87.toInt(),
                    specular = 0xFFF6F8FC.toInt(),
                    specularAlpha = 0.54f,
                    plinthDark = 0xFF090A0D.toInt(),
                    outline = 0xFF07080A.toInt(),
                    detail = 0xFFE5C26E.toInt(),
                    accentMetal = 0xFFDDB55E.toInt(),
                    outerRimLight = Argb.withAlpha(0xFFF3DDA2.toInt(), 0.30f),
                    strokeWidth = 2.4f,
                    detailWidth = 1.75f,
                    sheenWidth = 5.4f
                )
            }

            PieceSet.PORCELAIN -> if (isWhite) {
                // Matte Nordic Bone Bisque
                PieceMaterial(
                    keyLight = 0xFFFCFBF8.toInt(),
                    midTone = 0xFFF0ECE3.toInt(),
                    coreShadow = 0xFFCBC4B7.toInt(),
                    rimBounce = 0xFFE3DDD1.toInt(),
                    specular = 0xFFFFFFFF.toInt(),
                    specularAlpha = 0.35f,
                    plinthDark = 0xFFB4ACA0.toInt(),
                    outline = 0xFF4C4842.toInt(),
                    detail = 0xFF7A746B.toInt(),
                    accentMetal = null,
                    outerRimLight = null,
                    strokeWidth = 2.15f,
                    detailWidth = 1.35f,
                    sheenWidth = 3.2f,
                    isPorcelain = true
                )
            } else {
                // Matte Charcoal Stoneware
                PieceMaterial(
                    keyLight = 0xFF6A6F78.toInt(),
                    midTone = 0xFF40444C.toInt(),
                    coreShadow = 0xFF25282E.toInt(),
                    rimBounce = 0xFF5A5F68.toInt(),
                    specular = 0xFFD9DEE6.toInt(),
                    specularAlpha = 0.24f,
                    plinthDark = 0xFF1A1B1F.toInt(),
                    outline = 0xFF17181C.toInt(),
                    detail = 0xFFC5CAD3.toInt(),
                    accentMetal = null,
                    outerRimLight = Argb.withAlpha(0xFFE0E4EB.toInt(), 0.22f),
                    strokeWidth = 2.15f,
                    detailWidth = 1.35f,
                    sheenWidth = 3.0f,
                    isPorcelain = true
                )
            }

            PieceSet.NEO -> if (isWhite) {
                PieceMaterial(
                    keyLight = 0xFFFFFFFF.toInt(),
                    midTone = 0xFFF7F5EE.toInt(),
                    coreShadow = 0xFFDFDACB.toInt(),
                    rimBounce = 0xFFEAE6DA.toInt(),
                    specular = 0xFFFFFFFF.toInt(),
                    specularAlpha = 0.22f,
                    plinthDark = 0xFFCFC9B7.toInt(),
                    outline = 0xFF2D2A26.toInt(),
                    detail = 0xFF45403A.toInt(),
                    accentMetal = null,
                    outerRimLight = null,
                    strokeWidth = 2.95f,
                    detailWidth = 1.9f,
                    sheenWidth = 0f,
                    isFlatNeo = true
                )
            } else {
                PieceMaterial(
                    keyLight = 0xFF63605A.toInt(),
                    midTone = 0xFF403E3A.toInt(),
                    coreShadow = 0xFF2B2926.toInt(),
                    rimBounce = 0xFF4E4B46.toInt(),
                    specular = 0xFFE0DDD5.toInt(),
                    specularAlpha = 0.14f,
                    plinthDark = 0xFF1E1D1A.toInt(),
                    outline = 0xFF141311.toInt(),
                    detail = 0xFFDBD6CA.toInt(),
                    accentMetal = null,
                    outerRimLight = Argb.withAlpha(0xFFEAE6DC.toInt(), 0.20f),
                    strokeWidth = 2.95f,
                    detailWidth = 1.9f,
                    sheenWidth = 0f,
                    isFlatNeo = true
                )
            }
        }
    }

    /**
     * Draws a chess piece in the 100×100 local coordinate frame (caller scales to target px).
     * When [drawContactShadow] is true, draws the grounded ambient-occlusion contact oval
     * under the pedestal.
     */
    fun drawPiece(
        s: RenderSurface,
        set: PieceSet,
        color: PieceColor,
        type: PieceType,
        drawContactShadow: Boolean = true
    ) {
        val mat = materialFor(set, color)
        if (drawContactShadow) {
            drawBaseShadow(s, type, mat.isFlatNeo)
        }
        when (type) {
            PieceType.PAWN -> drawPawn(s, mat)
            PieceType.ROOK -> drawRook(s, mat)
            PieceType.KNIGHT -> drawKnight(s, mat)
            PieceType.BISHOP -> drawBishop(s, mat)
            PieceType.QUEEN -> drawQueen(s, mat)
            PieceType.KING -> drawKing(s, mat)
        }
    }

    /**
     * Draws a dynamic cast shadow beneath a piece (separated so elevated/jumping pieces cast
     * a realistic offset shadow onto the board while the piece floats above it).
     */
    fun drawDynamicShadow(
        s: RenderSurface,
        type: PieceType,
        elevation: Float // 0 = seated, 1 = full drag lift
    ) {
        val baseRx = when (type) {
            PieceType.PAWN -> 27f
            PieceType.ROOK -> 30f
            PieceType.KNIGHT -> 31f
            PieceType.BISHOP -> 30f
            PieceType.QUEEN -> 32f
            PieceType.KING -> 33f
        }
        val lift = elevation.coerceIn(0f, 1.5f)
        val cx = 50f + lift * 6.5f
        val cy = 90.2f + lift * 7.5f
        val rx = baseRx * (1f + lift * 0.14f)
        val ry = 5.4f * (1f + lift * 0.45f)
        val coreAlpha = (0.34f - lift * 0.10f).coerceIn(0.12f, 0.36f)
        val midAlpha = (0.16f - lift * 0.05f).coerceIn(0.05f, 0.18f)

        val shadowPath = VPath.ellipse(cx, cy, rx, ry)
        s.fill(
            shadowPath,
            VPaint.Radial(
                cx = cx,
                cy = cy,
                radius = rx,
                colors = intArrayOf(
                    Argb.withAlpha(0xFF000000.toInt(), coreAlpha),
                    Argb.withAlpha(0xFF000000.toInt(), midAlpha),
                    0x00000000
                ),
                stops = floatArrayOf(0f, 0.62f, 1f)
            )
        )
    }

    private fun drawBaseShadow(s: RenderSurface, type: PieceType, isFlat: Boolean) {
        val rx = when (type) {
            PieceType.PAWN -> 26.5f
            PieceType.ROOK -> 29.5f
            PieceType.KNIGHT -> 30.5f
            PieceType.BISHOP -> 29.5f
            PieceType.QUEEN -> 31.5f
            PieceType.KING -> 32.5f
        }
        val alpha = if (isFlat) 0.22f else 0.34f
        val oval = VPath.ellipse(51f, 90.2f, rx, 4.8f)
        s.fill(
            oval,
            VPaint.Radial(
                cx = 51f,
                cy = 90.2f,
                radius = rx,
                colors = intArrayOf(
                    Argb.withAlpha(0xFF000000.toInt(), alpha),
                    Argb.withAlpha(0xFF000000.toInt(), alpha * 0.42f),
                    0x00000000
                ),
                stops = floatArrayOf(0f, 0.64f, 1f)
            )
        )
    }

    // --------------------------------------------------------- shading engine

    /**
     * Fills a turned or sculpted shape with 3D studio lighting:
     * 1. Horizontal cylindrical gradient (key -> mid -> deep core shadow -> subtle right bounce)
     * 2. Soft vertical top-to-bottom ambient grounding gradient
     * 3. Optional left-of-center specular highlight ribbon clipped inside the form
     * 4. Crisp outer contour stroke
     */
    private fun shadeBody(
        s: RenderSurface,
        path: VPath,
        mat: PieceMaterial,
        x0: Float = path.minX,
        x1: Float = path.maxX,
        y0: Float = path.minY,
        y1: Float = path.maxY,
        addSheen: Boolean = true,
        stroke: Boolean = true
    ) {
        // Subtle studio back-rim light behind dark silhouettes so dark pieces pop cleanly on Obsidian / dark marble
        if (stroke && mat.outerRimLight != null) {
            s.stroke(path, mat.strokeWidth + 2.1f, VPaint.Solid(mat.outerRimLight))
        }

        if (mat.isFlatNeo) {
            // Crisp clean vertical gradient + subtle right half-shade
            s.fill(
                path,
                VPaint.Linear(
                    x0 = x0, y0 = y0, x1 = x0, y1 = y1,
                    colors = intArrayOf(mat.keyLight, mat.midTone, mat.coreShadow),
                    stops = floatArrayOf(0f, 0.62f, 1f)
                )
            )
            s.save()
            s.clipPath(path)
            val rightShadow = VPath.roundRect(x0 + (x1 - x0) * 0.56f, y0 - 2f, x1 + 4f, y1 + 4f, 0f)
            s.fill(rightShadow, VPaint.Solid(Argb.withAlpha(mat.coreShadow, 0.24f)))
            s.restore()
            if (stroke) s.stroke(path, mat.strokeWidth, VPaint.Solid(mat.outline))
            return
        }

        // 1. Cylindrical studio key-to-core-to-rim gradient
        s.fill(
            path,
            VPaint.Linear(
                x0 = x0, y0 = (y0 + y1) * 0.5f,
                x1 = x1, y1 = (y0 + y1) * 0.5f,
                colors = intArrayOf(
                    mat.midTone,
                    mat.keyLight,
                    mat.midTone,
                    mat.coreShadow,
                    mat.rimBounce
                ),
                stops = floatArrayOf(0.0f, 0.25f, 0.56f, 0.85f, 1.0f)
            )
        )

        s.save()
        s.clipPath(path)

        // 1b. Delicate mineral veins inside Carrara & Nero Marble pieces
        if (mat.isMarble) {
            val vColor = Argb.withAlpha(mat.detail, 0.16f)
            val w = (x1 - x0).coerceAtLeast(10f)
            val h = (y1 - y0).coerceAtLeast(10f)
            val vein1 = VPath().apply {
                moveTo(x0 + w * 0.15f, y0 + h * 0.22f)
                cubicTo(x0 + w * 0.42f, y0 + h * 0.34f, x0 + w * 0.52f, y0 + h * 0.54f, x0 + w * 0.84f, y0 + h * 0.68f)
            }
            val vein2 = VPath().apply {
                moveTo(x0 + w * 0.28f, y0 + h * 0.62f)
                cubicTo(x0 + w * 0.48f, y0 + h * 0.68f, x0 + w * 0.66f, y0 + h * 0.80f, x0 + w * 0.88f, y0 + h * 0.90f)
            }
            s.stroke(vein1, 1.35f, VPaint.Solid(vColor))
            s.stroke(vein2, 0.95f, VPaint.Solid(vColor))
        }

        // 2. Vertical overhead illumination + grounded bottom ambient occlusion
        s.fill(
            path,
            VPaint.Linear(
                x0 = (x0 + x1) * 0.5f, y0 = y0,
                x1 = (x0 + x1) * 0.5f, y1 = y1,
                colors = intArrayOf(
                    Argb.withAlpha(mat.specular, if (mat.isPorcelain) 0.14f else 0.22f),
                    0x00000000,
                    Argb.withAlpha(mat.plinthDark, 0.28f)
                ),
                stops = floatArrayOf(0f, 0.42f, 1f)
            )
        )

        // 3. Turned specular highlight ribbon on the lit left flank
        if (addSheen && mat.sheenWidth > 0f && !mat.isPorcelain) {
            val w = (x1 - x0).coerceAtLeast(8f)
            val h = (y1 - y0).coerceAtLeast(8f)
            val sx = x0 + w * 0.27f
            val ribbon = VPath.ellipse(sx, y0 + h * 0.44f, mat.sheenWidth * 0.72f, h * 0.36f)
            s.fill(
                ribbon,
                VPaint.Radial(
                    cx = sx,
                    cy = y0 + h * 0.36f,
                    radius = h * 0.42f,
                    colors = intArrayOf(
                        Argb.withAlpha(mat.specular, mat.specularAlpha * 0.78f),
                        Argb.withAlpha(mat.specular, mat.specularAlpha * 0.22f),
                        0x00000000
                    ),
                    stops = floatArrayOf(0f, 0.52f, 1f)
                )
            )
        }

        // 4. Crisp rim-light kiss along the outer right edge (separates dark pieces on dark squares!)
        val rimW = (x1 - x0) * 0.08f
        val rimOverlay = VPath.roundRect(x1 - rimW * 1.4f, y0, x1 + 1f, y1, 0f)
        s.fill(
            rimOverlay,
            VPaint.Linear(
                x0 = x1 - rimW * 1.4f, y0 = y0, x1 = x1, y1 = y0,
                colors = intArrayOf(0x00000000, Argb.withAlpha(mat.specular, if (mat.isPorcelain) 0.12f else 0.20f)),
                stops = floatArrayOf(0f, 1f)
            )
        )

        s.restore()

        if (stroke) {
            s.stroke(path, mat.strokeWidth, VPaint.Solid(mat.outline))
        }
    }

    /** Shades a turned spherical orb / finial with a crisp 3D upper-left highlight spot. */
    private fun shadeSphere(s: RenderSurface, cx: Float, cy: Float, r: Float, mat: PieceMaterial) {
        val circle = VPath.circle(cx, cy, r)
        if (mat.outerRimLight != null) {
            s.stroke(circle, mat.strokeWidth + 1.8f, VPaint.Solid(mat.outerRimLight))
        }
        if (mat.isFlatNeo) {
            s.fill(
                circle,
                VPaint.Linear(
                    cx, cy - r, cx, cy + r,
                    intArrayOf(mat.keyLight, mat.midTone, mat.coreShadow),
                    floatArrayOf(0f, 0.65f, 1f)
                )
            )
            s.stroke(circle, mat.strokeWidth, VPaint.Solid(mat.outline))
            return
        }
        s.fill(
            circle,
            VPaint.Radial(
                cx = cx - r * 0.30f,
                cy = cy - r * 0.32f,
                radius = r * 1.38f,
                colors = intArrayOf(mat.keyLight, mat.midTone, mat.coreShadow, mat.rimBounce),
                stops = floatArrayOf(0f, 0.42f, 0.84f, 1f)
            )
        )
        if (!mat.isPorcelain) {
            val glint = VPath.ellipse(cx - r * 0.30f, cy - r * 0.32f, r * 0.28f, r * 0.20f)
            s.fill(glint, VPaint.Solid(Argb.withAlpha(mat.specular, mat.specularAlpha * 0.85f)))
        }
        s.stroke(circle, mat.strokeWidth, VPaint.Solid(mat.outline))
    }

    /** Draws a recessed collar groove with upper dark line + subtle bottom lit bevel. */
    private fun drawCollarGroove(s: RenderSurface, x0: Float, x1: Float, y: Float, mat: PieceMaterial) {
        val grooveColor = mat.accentMetal ?: mat.detail
        if (!mat.isFlatNeo) {
            // Subtle lit highlight edge just beneath the carved collar groove
            s.line(
                x0 + 1.5f, y + mat.detailWidth * 0.85f,
                x1 - 1.5f, y + mat.detailWidth * 0.85f,
                mat.detailWidth * 0.62f,
                Argb.withAlpha(mat.specular, mat.specularAlpha * 0.55f)
            )
        }
        s.line(x0, y, x1, y, mat.detailWidth, grooveColor)
    }

    /** Draws a raised turned collar torus (classic Staunton neck ring or base moulding). */
    private fun drawTurnedRing(
        s: RenderSurface,
        cx: Float,
        cy: Float,
        halfW: Float,
        halfH: Float,
        mat: PieceMaterial,
        useAccentMetal: Boolean = false
    ) {
        val pill = VPath.pill(cx - halfW, cy - halfH, cx + halfW, cy + halfH)
        if (useAccentMetal && mat.accentMetal != null) {
            s.fill(
                pill,
                VPaint.Linear(
                    cx - halfW, cy, cx + halfW, cy,
                    intArrayOf(
                        Argb.shade(mat.accentMetal, 0.75f),
                        0xFFFFF5D0.toInt(),
                        mat.accentMetal,
                        Argb.shade(mat.accentMetal, 0.55f),
                        Argb.shade(mat.accentMetal, 0.85f)
                    ),
                    floatArrayOf(0f, 0.26f, 0.52f, 0.85f, 1f)
                )
            )
            s.stroke(pill, mat.strokeWidth * 0.80f, VPaint.Solid(mat.outline))
        } else {
            shadeBody(s, pill, mat, addSheen = false, stroke = true)
            if (!mat.isFlatNeo) {
                s.line(
                    cx - halfW * 0.65f, cy - halfH * 0.28f,
                    cx + halfW * 0.15f, cy - halfH * 0.28f,
                    halfH * 0.45f,
                    Argb.withAlpha(mat.specular, mat.specularAlpha * 0.58f)
                )
            }
        }
    }

    /** Draws the shared multi-tier Staunton circular plinth detail lines on the base. */
    private fun drawPlinthDetails(s: RenderSurface, halfW: Float, yTop: Float, yBottom: Float, mat: PieceMaterial) {
        val midY = yTop + (yBottom - yTop) * 0.42f
        if (!mat.isFlatNeo) {
            // Recessed plinth undercut band
            val band = VPath.roundRect(50f - halfW + 1.8f, midY, 50f + halfW - 1.8f, yBottom - 1.5f, 1.5f)
            s.fill(band, VPaint.Solid(Argb.withAlpha(mat.plinthDark, 0.28f)))
        }
        drawCollarGroove(s, 50f - halfW * 0.88f, 50f + halfW * 0.88f, yTop, mat)
        if (!mat.isPorcelain) {
            drawCollarGroove(s, 50f - halfW * 0.94f, 50f + halfW * 0.94f, midY, mat)
        }
    }

    // =============================================================== PIECES

    private fun drawPawn(s: RenderSurface, mat: PieceMaterial) {
        // Tapered concave Staunton pawn stem & heavy stepped circular plinth
        val body = LatheBuilder(50f)
            .start(41.5f)
            .line(58.5f, 41.5f)
            .curve(57.2f, 50.5f, 61.5f, 63.5f, 68.5f, 71.5f)
            .curve(73.2f, 74.0f, 75.5f, 78.2f, 75.5f, 82.8f)
            .line(76.8f, 85.2f)
            .curve(77.2f, 87.8f, 76.0f, 89.5f, 73.8f, 89.5f)
            .line(50f, 89.5f)
            .build()

        shadeBody(s, body, mat)
        drawPlinthDetails(s, 24.5f, 74.5f, 89.5f, mat)

        // Turned Staunton neck collar
        if (mat.isPorcelain) {
            drawCollarGroove(s, 37.5f, 62.5f, 43.2f, mat)
        } else {
            drawTurnedRing(s, 50f, 42.2f, 14.5f, 3.0f, mat, useAccentMetal = true)
        }

        // Spherical finial head
        shadeSphere(s, 50f, 29.2f, 11.4f, mat)
    }

    private fun drawRook(s: RenderSurface, mat: PieceMaterial) {
        // Monumental fortress rook with stepped cornice and deep battlements
        val rook = LatheBuilder(50f)
            .start(16.0f)
            .line(56.0f, 16.0f)  // center merlon right corner
            .line(56.0f, 23.8f)  // embrasure floor
            .line(63.8f, 23.8f)  // embrasure right wall
            .line(63.8f, 16.0f)  // outer merlon inner edge
            .line(74.8f, 16.0f)  // outer merlon outer corner
            .line(74.8f, 31.2f)  // turret side
            .curve(74.8f, 34.0f, 71.5f, 36.2f, 67.5f, 38.2f) // turret corbel
            .line(66.2f, 41.2f)
            .curve(66.2f, 52.5f, 68.2f, 64.5f, 71.2f, 72.2f) // tapered masonry shaft
            .curve(75.5f, 75.0f, 78.0f, 79.0f, 78.0f, 83.2f) // plinth upper step
            .line(79.4f, 85.6f)
            .curve(79.8f, 88.2f, 78.4f, 89.5f, 76.0f, 89.5f)
            .line(50f, 89.5f)
            .build()

        shadeBody(s, rook, mat)

        // Subtle recessed shadow inside embrasures & beneath turret overhang
        if (!mat.isFlatNeo) {
            s.save()
            s.clipPath(rook)
            val underCornice = VPath.roundRect(24f, 37.5f, 76f, 43.2f, 0f)
            s.fill(
                underCornice,
                VPaint.Linear(
                    50f, 37.5f, 50f, 43.2f,
                    intArrayOf(Argb.withAlpha(mat.plinthDark, 0.45f), 0x00000000),
                    floatArrayOf(0f, 1f)
                )
            )
            s.restore()
            s.stroke(rook, mat.strokeWidth, VPaint.Solid(mat.outline))
        }

        // Turret collar & plinth mouldings
        drawCollarGroove(s, 27.5f, 72.5f, 32.5f, mat)
        if (!mat.isPorcelain) {
            drawTurnedRing(s, 50f, 39.2f, 17.5f, 2.3f, mat, useAccentMetal = true)
        } else {
            drawCollarGroove(s, 33.5f, 66.5f, 39.2f, mat)
        }
        drawPlinthDetails(s, 27.0f, 73.2f, 89.5f, mat)
    }

    private fun drawKnight(s: RenderSurface, mat: PieceMaterial) {
        // 1. Back ear peeking slightly behind the sculpted foreground ear (adds instant depth!)
        val backEar = VPath().apply {
            moveTo(45.5f, 21.5f)
            lineTo(49.5f, 12.2f)
            cubicTo(52.0f, 14.5f, 54.5f, 18.8f, 55.2f, 22.8f)
            close()
        }
        shadeBody(s, backEar, mat, addSheen = false)

        // 2. Sculpted Staunton Stallion Head, Arched Mane, Sweeping Chest & Turned Pedestal
        val knight = VPath().apply {
            // Base bottom-left -> bottom-right
            moveTo(22.5f, 89.5f)
            lineTo(77.5f, 89.5f)
            curveToPoint(79.6f, 89.5f, 80.5f, 87.6f, 79.8f, 85.2f)
            lineTo(78.0f, 81.8f)
            curveToPoint(77.6f, 77.6f, 75.0f, 74.2f, 71.2f, 72.4f)
            // Sweeping arched stallion mane & muscular back neck
            cubicTo(76.8f, 58.2f, 78.2f, 41.2f, 71.2f, 28.8f)
            cubicTo(66.2f, 20.0f, 57.6f, 16.5f, 47.6f, 16.8f)
            // Foreground sculpted ear
            lineTo(42.2f, 11.2f)
            cubicTo(39.8f, 14.6f, 38.6f, 18.4f, 38.6f, 21.4f)
            // Forehead brow ridge sloping into noble bridge of nose
            cubicTo(32.5f, 25.0f, 26.8f, 31.8f, 21.4f, 39.2f)
            // Sculpted muzzle tip
            cubicTo(18.2f, 43.4f, 18.5f, 48.2f, 22.2f, 50.6f)
            // Subtle mouth notch & lower lip
            cubicTo(24.8f, 52.2f, 28.2f, 52.0f, 31.2f, 50.2f)
            // Jawline & sculpted cheekbone tucking into throat
            cubicTo(35.8f, 47.6f, 40.8f, 44.2f, 46.2f, 43.2f)
            // Graceful concave throat curving into proud chest
            cubicTo(44.2f, 51.5f, 36.2f, 57.6f, 30.2f, 65.0f)
            cubicTo(27.2f, 68.8f, 26.2f, 71.2f, 26.2f, 72.6f)
            // Plinth left side
            cubicTo(22.6f, 74.8f, 20.6f, 78.2f, 20.6f, 82.4f)
            lineTo(19.6f, 85.4f)
            cubicTo(19.0f, 87.8f, 20.4f, 89.5f, 22.5f, 89.5f)
            close()
        }

        if (mat.outerRimLight != null) {
            s.stroke(knight, mat.strokeWidth + 2.1f, VPaint.Solid(mat.outerRimLight))
        }
        shadeBody(s, knight, mat, x0 = 19f, x1 = 79f, y0 = 12f, y1 = 89.5f, addSheen = true, stroke = false)

        // Sculptural interior plane shading clipped inside the knight
        if (!mat.isFlatNeo) {
            s.save()
            s.clipPath(knight)

            // Carved shadow under jawline & throat hollow
            val throatShadow = VPath().apply {
                moveTo(28f, 51f)
                cubicTo(36f, 47f, 44f, 43f, 48.5f, 42.5f)
                cubicTo(48f, 52f, 41f, 59f, 33f, 67f)
                lineTo(25f, 64f)
                close()
            }
            s.fill(
                throatShadow,
                VPaint.Linear(
                    45f, 44f, 33f, 62f,
                    intArrayOf(Argb.withAlpha(mat.plinthDark, 0.36f), 0x00000000),
                    floatArrayOf(0f, 1f)
                )
            )

            // Raised mane crest ridge shading along the right curve
            val manePlane = VPath().apply {
                moveTo(52.5f, 18.0f)
                cubicTo(65.5f, 21.5f, 72.5f, 34.0f, 72.5f, 52.0f)
                cubicTo(72.5f, 61.5f, 70.0f, 68.5f, 66.5f, 73.5f)
                lineTo(79.0f, 74.0f)
                lineTo(80.0f, 22.0f)
                lineTo(54.0f, 14.0f)
                close()
            }
            s.fill(
                manePlane,
                VPaint.Linear(
                    58f, 30f, 76f, 45f,
                    intArrayOf(Argb.withAlpha(mat.plinthDark, 0.24f), Argb.withAlpha(mat.rimBounce, 0.22f)),
                    floatArrayOf(0f, 1f)
                )
            )

            // Specular highlight kiss along forehead & bridge of nose
            val noseGleam = VPath().apply {
                moveTo(41.2f, 21.2f)
                cubicTo(34.8f, 25.4f, 29.0f, 32.0f, 24.4f, 39.0f)
                lineTo(27.8f, 40.4f)
                cubicTo(32.4f, 33.4f, 38.0f, 27.6f, 44.2f, 23.6f)
                close()
            }
            s.fill(noseGleam, VPaint.Solid(Argb.withAlpha(mat.specular, mat.specularAlpha * 0.55f)))

            s.restore()
        }

        // Crisp outer silhouette stroke
        s.stroke(knight, mat.strokeWidth, VPaint.Solid(mat.outline))

        // Carved mane flowing contour line & subtle mane lock grooves
        val maneLine = VPath().apply {
            moveTo(53.5f, 23.2f)
            cubicTo(64.5f, 28.5f, 69.5f, 43.0f, 66.2f, 67.5f)
        }
        s.stroke(maneLine, mat.detailWidth, VPaint.Solid(mat.accentMetal ?: mat.detail))

        if (!mat.isPorcelain && !mat.isFlatNeo) {
            // Two delicate carved mane locks along the upper crest
            val lock1 = VPath().apply {
                moveTo(64.2f, 32.5f)
                quadTo(68.2f, 36.2f, 70.4f, 41.2f)
            }
            val lock2 = VPath().apply {
                moveTo(66.5f, 44.2f)
                quadTo(69.8f, 48.2f, 70.6f, 53.5f)
            }
            s.stroke(lock1, mat.detailWidth * 0.78f, VPaint.Solid(Argb.withAlpha(mat.detail, 0.72f)))
            s.stroke(lock2, mat.detailWidth * 0.78f, VPaint.Solid(Argb.withAlpha(mat.detail, 0.72f)))
        }

        // Sculpted almond eye + slight brow accent
        val eye = VPath.ellipse(36.2f, 30.8f, 2.5f, 1.85f)
        s.save()
        s.rotate(-22f, 36.2f, 30.8f)
        s.fill(eye, VPaint.Solid(mat.detail))
        if (!mat.isFlatNeo) {
            s.fill(VPath.circle(35.5f, 30.2f, 0.75f), VPaint.Solid(Argb.withAlpha(mat.specular, 0.85f)))
        }
        s.restore()

        // Refined nostril
        val nostril = VPath.ellipse(23.8f, 43.8f, 1.6f, 1.15f)
        s.save()
        s.rotate(-35f, 23.8f, 43.8f)
        s.fill(nostril, VPaint.Solid(mat.detail))
        s.restore()

        // Subtle jaw curve line
        if (!mat.isPorcelain) {
            val jaw = VPath().apply {
                moveTo(45.5f, 43.2f)
                quadTo(49.2f, 40.5f, 50.8f, 36.8f)
            }
            s.stroke(jaw, mat.detailWidth * 0.82f, VPaint.Solid(Argb.withAlpha(mat.detail, 0.78f)))
        }

        // Turned pedestal collar & plinth
        if (!mat.isPorcelain) {
            drawTurnedRing(s, 50f, 73.2f, 23.2f, 2.4f, mat, useAccentMetal = true)
        }
        drawPlinthDetails(s, 27.5f, 75.5f, 89.5f, mat)
    }

    private fun drawBishop(s: RenderSurface, mat: PieceMaterial) {
        // Elegant pointed mitre with graceful concave stem & turned pedestal
        val body = LatheBuilder(50f)
            .start(19.5f)
            .curve(63.5f, 26.2f, 69.5f, 41.0f, 64.2f, 55.8f) // sculpted mitre dome
            .curve(62.2f, 60.2f, 61.5f, 62.5f, 62.5f, 64.5f) // neck taper
            .curve(64.8f, 68.5f, 67.8f, 71.2f, 71.2f, 73.5f) // lower flare
            .curve(75.5f, 76.0f, 77.6f, 79.4f, 77.6f, 83.2f) // plinth step
            .line(79.0f, 85.6f)
            .curve(79.4f, 88.2f, 78.0f, 89.5f, 75.5f, 89.5f)
            .line(50f, 89.5f)
            .build()

        shadeBody(s, body, mat)

        // Iconic carved diagonal mitre cleft with subtle depth highlight
        val cleftColor = mat.accentMetal ?: mat.detail
        if (!mat.isFlatNeo) {
            s.line(
                52.0f, 31.8f, 63.4f, 44.8f,
                mat.detailWidth * 1.15f,
                Argb.withAlpha(mat.specular, mat.specularAlpha * 0.45f)
            )
        }
        s.line(50.8f, 30.8f, 62.4f, 44.0f, mat.detailWidth * 1.65f, cleftColor)

        // Subtle miniature cross emblem on the mitre chest
        if (!mat.isPorcelain) {
            val crossColor = Argb.withAlpha(cleftColor, 0.88f)
            s.line(44.0f, 42.5f, 44.0f, 51.0f, mat.detailWidth * 0.92f, crossColor)
            s.line(40.2f, 46.2f, 47.8f, 46.2f, mat.detailWidth * 0.92f, crossColor)
        }

        // Turned mitre collar & plinth
        if (mat.isPorcelain) {
            drawCollarGroove(s, 36.8f, 63.2f, 60.8f, mat)
        } else {
            drawTurnedRing(s, 50f, 60.5f, 15.8f, 2.7f, mat, useAccentMetal = true)
        }
        drawPlinthDetails(s, 26.8f, 74.2f, 89.5f, mat)

        // Mitre crown orb finial
        shadeSphere(s, 50f, 14.5f, 5.2f, mat)
    }

    private fun drawQueen(s: RenderSurface, mat: PieceMaterial) {
        // Regal 5-spire coronet sweeping down into a narrow waisted royal column & plinth
        val body = LatheBuilder(50f)
            .start(19.0f)
            // Center spire down to first valley
            .line(55.5f, 44.5f)
            // Inner-right spire
            .line(66.2f, 22.8f)
            .line(65.5f, 47.8f)
            // Outer-right spire
            .line(83.5f, 30.8f)
            // Sweeping waisted coronet rim -> column
            .curve(79.5f, 47.5f, 74.5f, 58.2f, 70.8f, 65.5f)
            .curve(71.5f, 69.2f, 73.2f, 71.8f, 75.5f, 74.0f)
            .curve(78.6f, 76.5f, 80.0f, 79.8f, 80.0f, 83.4f)
            .line(81.2f, 85.8f)
            .curve(81.5f, 88.2f, 80.0f, 89.5f, 77.6f, 89.5f)
            .line(50f, 89.5f)
            .build()

        shadeBody(s, body, mat)

        // Subtle coronet depth arc & jeweled diadem band
        val bandColor = mat.accentMetal ?: mat.detail
        val diadem = VPath().apply {
            moveTo(28.5f, 62.5f)
            quadTo(50f, 58.2f, 71.5f, 62.5f)
        }
        s.stroke(diadem, mat.detailWidth * 1.1f, VPaint.Solid(bandColor))

        // Three subtle faceted crown jewels along the diadem band
        if (!mat.isFlatNeo && !mat.isPorcelain) {
            val jewelColor = mat.accentMetal ?: mat.detail
            for (jx in floatArrayOf(38.5f, 50.0f, 61.5f)) {
                val jy = if (jx == 50f) 59.8f else 60.8f
                val diamond = VPath().apply {
                    moveTo(jx, jy - 2.3f)
                    lineTo(jx + 2.0f, jy)
                    lineTo(jx, jy + 2.3f)
                    lineTo(jx - 2.0f, jy)
                    close()
                }
                s.fill(diamond, VPaint.Solid(jewelColor))
            }
        }

        // Turned royal collar & heavy plinth
        if (mat.isPorcelain) {
            drawCollarGroove(s, 29.0f, 71.0f, 68.5f, mat)
        } else {
            drawTurnedRing(s, 50f, 68.2f, 22.8f, 2.7f, mat, useAccentMetal = true)
        }
        drawPlinthDetails(s, 28.8f, 75.2f, 89.5f, mat)

        // Five lustrous pearl orbs crowning the spires
        val pearls = arrayOf(
            floatArrayOf(16.5f, 28.5f, 4.1f),
            floatArrayOf(33.8f, 20.5f, 4.3f),
            floatArrayOf(50.0f, 15.8f, 4.7f),
            floatArrayOf(66.2f, 20.5f, 4.3f),
            floatArrayOf(83.5f, 28.5f, 4.1f)
        )
        for (p in pearls) {
            shadeSphere(s, p[0], p[1], p[2], mat)
        }
    }

    private fun drawKing(s: RenderSurface, mat: PieceMaterial) {
        // 1. Imperial Maltese-inspired Crown Cross Finial (sculpted polygon rather than plain stick)
        val cross = LatheBuilder(50f)
            .start(8.2f)
            .line(53.4f, 8.2f)
            .line(52.8f, 13.8f)
            .line(58.4f, 13.4f)
            .line(58.4f, 18.6f)
            .line(52.8f, 18.2f)
            .line(53.2f, 26.8f)
            .line(50f, 26.8f)
            .build()
        if (mat.accentMetal != null) {
            s.fill(
                cross,
                VPaint.Linear(
                    42f, 8f, 58f, 26f,
                    intArrayOf(0xFFFFF5D0.toInt(), mat.accentMetal, Argb.shade(mat.accentMetal, 0.62f)),
                    floatArrayOf(0f, 0.5f, 1f)
                )
            )
            s.stroke(cross, mat.strokeWidth * 0.85f, VPaint.Solid(mat.outline))
        } else {
            shadeBody(s, cross, mat, addSheen = false)
        }

        // 2. Majestic Domed Imperial Crown & Heavy Turned Pedestal
        val body = LatheBuilder(50f)
            .start(26.8f)
            .curve(56.5f, 24.5f, 65.5f, 25.0f, 72.5f, 30.2f)
            .curve(81.5f, 37.0f, 82.8f, 50.8f, 74.2f, 64.2f) // majestic crown side lobe
            .curve(73.2f, 67.5f, 74.2f, 71.0f, 76.5f, 73.6f)
            .curve(79.5f, 76.4f, 81.2f, 79.8f, 81.2f, 83.4f)
            .line(82.4f, 85.8f)
            .curve(82.8f, 88.2f, 81.2f, 89.5f, 78.6f, 89.5f)
            .line(50f, 89.5f)
            .build()

        shadeBody(s, body, mat)

        // Sculpted central crown rib & arched interior lobes
        val detailColor = mat.accentMetal ?: mat.detail
        if (!mat.isFlatNeo) {
            s.save()
            s.clipPath(body)
            // Subtle central vertical valley shadow giving two-lobe imperial crown relief
            val valley = VPath.ellipse(50f, 47.5f, 5.2f, 16.5f)
            s.fill(
                valley,
                VPaint.Radial(
                    50f, 47.5f, 16f,
                    intArrayOf(Argb.withAlpha(mat.plinthDark, 0.25f), 0x00000000),
                    floatArrayOf(0f, 1f)
                )
            )
            s.restore()
            s.stroke(body, mat.strokeWidth, VPaint.Solid(mat.outline))
        }

        // Central sculpted arch rib + symmetrical crown lobe contours
        s.line(50f, 29.0f, 50f, 63.2f, mat.detailWidth * 1.15f, detailColor)
        if (!mat.isPorcelain) {
            val leftArch = VPath().apply {
                moveTo(31.2f, 61.5f)
                cubicTo(25.2f, 48.0f, 30.2f, 34.0f, 43.2f, 31.8f)
            }
            val rightArch = VPath().apply {
                moveTo(68.8f, 61.5f)
                cubicTo(74.8f, 48.0f, 69.8f, 34.0f, 56.8f, 31.8f)
            }
            s.stroke(leftArch, mat.detailWidth * 0.9f, VPaint.Solid(Argb.withAlpha(detailColor, 0.78f)))
            s.stroke(rightArch, mat.detailWidth * 0.9f, VPaint.Solid(Argb.withAlpha(detailColor, 0.78f)))
        }

        // Regal double collar & heavy plinth
        if (mat.isPorcelain) {
            drawCollarGroove(s, 26.5f, 73.5f, 66.8f, mat)
        } else {
            drawTurnedRing(s, 50f, 66.2f, 24.4f, 2.8f, mat, useAccentMetal = true)
        }
        drawPlinthDetails(s, 29.6f, 74.5f, 89.5f, mat)
    }

    private fun VPath.curveToPoint(x1: Float, y1: Float, x2: Float, y2: Float, x: Float, y: Float) =
        cubicTo(x1, y1, x2, y2, x, y)
}
