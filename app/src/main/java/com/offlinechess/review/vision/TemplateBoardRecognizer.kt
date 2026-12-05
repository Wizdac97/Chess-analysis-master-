package com.offlinechess.review.vision

import com.offlinechess.review.chess.Piece
import com.offlinechess.review.chess.PieceColor
import com.offlinechess.review.chess.PieceType
import kotlin.math.abs
import kotlin.math.max

/**
 * Pure-Kotlin multi-style two-pass BoardRecognizer calibrated for Chess.com (Neo/Classic),
 * Lichess (cburnett/Merida), and custom 2D boards across arbitrary light/dark themes.
 */
class TemplateBoardRecognizer : BoardRecognizer {

    private companion object {
        const val TILE_SIZE = 64
        const val TILE_PIXELS = TILE_SIZE * TILE_SIZE
    }

    private data class TileExtraction(
        val idx: Int,
        val features: PieceTemplates.TileShapeFeatures,
        val bodyLuma: Float
    )

    override fun detectBoard(image: PixelImage): DetectedBoardRegion? {
        return AutoBoardDetector.detectBoard(image)
    }

    override fun recognizeBoard(
        image: PixelImage,
        cropRegion: BoardCropRegion,
        overrideFlipped: Boolean?
    ): RecognizedBoardResult {
        val alignedCrop = AutoBoardDetector.snapManualCrop(image, cropRegion)
        val tiles = BoardGridSlicer.sliceBoard(image, alignedCrop, tileSize = TILE_SIZE)

        // 1. Estimate unobstructed background RGB per tile and global checkerboard theme
        val tileBgColors = IntArray(64)
        val evenColors = ArrayList<Int>(32)
        val oddColors = ArrayList<Int>(32)

        for (tile in tiles) {
            val idx = tile.row * 8 + tile.col
            val bg = estimateTileBackground(tile.image)
            tileBgColors[idx] = bg
            if (((tile.row + tile.col) and 1) == 0) evenColors += bg else oddColors += bg
        }

        val evenMedian = AutoBoardDetector.medianRgb(evenColors.toIntArray())
        val oddMedian = AutoBoardDetector.medianRgb(oddColors.toIntArray())
        val lightBgLuma = max(PixelImage.rgbLuma(evenMedian), PixelImage.rgbLuma(oddMedian))

        // Detect highlighted squares (solid yellow/green fill above board's natural texture variance, or colored frames)
        val bgDists = FloatArray(64)
        for (i in 0..63) {
            val r = i / 8
            val c = i % 8
            val expectedBg = if (((r + c) and 1) == 0) evenMedian else oddMedian
            bgDists[i] = PixelImage.colorDistance(tileBgColors[i], expectedBg)
        }
        val sortedDists = bgDists.sortedArray()
        val highlightDistThresh = max(28f, sortedDists[54] + 12f)

        val highlightIndices = mutableSetOf<Int>()
        for (i in 0..63) {
            if (bgDists[i] > highlightDistThresh ||
                hasHighlightFrameBorder(tiles[i].image, tileBgColors[i], evenMedian, oddMedian)
            ) {
                highlightIndices.add(i)
            }
        }

        // 2. Pass 1: Segment foreground shapes & extract structural features on all 64 tiles
        val extractions = arrayOfNulls<TileExtraction>(64)
        val emptyConfidences = FloatArray(64)
        val occupiedBodies = ArrayList<Float>(32)
        val occupiedHeights = ArrayList<Float>(32)

        for (tile in tiles) {
            val idx = tile.row * 8 + tile.col
            val bgRgb = tileBgColors[idx]
            val oppBgRgb = if (((tile.row + tile.col) and 1) == 0) oddMedian else evenMedian
            val ext = extractTileFeatures(idx, tile.image, bgRgb, oppBgRgb)
            if (ext == null) {
                emptyConfidences[idx] = 0.92f
            } else {
                extractions[idx] = ext
                occupiedBodies += ext.bodyLuma
                occupiedHeights += ext.features.heightRatio
            }
        }

        // 3. Adaptive board-wide piece color threshold & tall-piece height calibration
        val whiteBlackThreshold = computeAdaptiveColorThreshold(occupiedBodies, lightBgLuma)
        val boardTallHeightRatio = computeBoardTallHeightRatio(occupiedHeights)

        // 4. Pass 2A: Compute raw scores against all styles & vote for dominant board piece theme
        val templates = PieceTemplates.allTemplates
        val rawScores = arrayOfNulls<FloatArray>(64)
        val styleVotes = FloatArray(PieceTemplates.Style.values().size)

        for (idx in 0..63) {
            val ext = extractions[idx] ?: continue
            val tileScores = FloatArray(templates.size)
            val bestPerType = FloatArray(PieceType.values().size) { Float.NEGATIVE_INFINITY }
            var bestOverall = Float.NEGATIVE_INFINITY
            var bestTypeIdx = 0
            var bestStyleIdx = 0

            for (tIdx in templates.indices) {
                val tmpl = templates[tIdx]
                val s = PieceTemplates.scoreMatch(ext.features, tmpl, boardTallHeightRatio)
                tileScores[tIdx] = s
                val ord = tmpl.type.ordinal
                if (s > bestPerType[ord]) bestPerType[ord] = s
                if (s > bestOverall) {
                    bestOverall = s
                    bestTypeIdx = ord
                    bestStyleIdx = tmpl.style.ordinal
                }
            }
            rawScores[idx] = tileScores

            var secondBest = Float.NEGATIVE_INFINITY
            for (ord in bestPerType.indices) {
                if (ord != bestTypeIdx && bestPerType[ord] > secondBest) secondBest = bestPerType[ord]
            }
            val margin = (bestOverall - secondBest).coerceAtLeast(0f)
            if (margin >= 0.025f) {
                styleVotes[bestStyleIdx] += bestOverall * margin.coerceAtMost(0.18f)
            }
        }

        var dominantStyleOrdinal = -1
        var topVote = 0f
        for (sIdx in styleVotes.indices) {
            if (styleVotes[sIdx] > topVote) {
                topVote = styleVotes[sIdx]
                dominantStyleOrdinal = sIdx
            }
        }

        // 5. Pass 2B: Classify every occupied tile with calibrated theme-consistency bonus
        val visualPieces = arrayListOfNulls64()
        val confidences = FloatArray(64)
        var confidenceSum = 0f

        // Store per-tile best type scores for conservative chess-rule tie resolution
        val typeScoresByIdx = arrayOfNulls<FloatArray>(64)
        var occupiedCount = 0

        for (idx in 0..63) {
            val ext = extractions[idx]
            val tileScores = rawScores[idx]
            if (ext == null || tileScores == null) {
                visualPieces[idx] = null
                confidences[idx] = emptyConfidences[idx]
                continue
            }

            occupiedCount++
            val pieceColor = if (ext.bodyLuma >= whiteBlackThreshold) PieceColor.WHITE else PieceColor.BLACK
            var bestType = PieceType.PAWN
            var bestScore = Float.NEGATIVE_INFINITY
            val bestPerType = FloatArray(PieceType.values().size) { Float.NEGATIVE_INFINITY }

            for (tIdx in templates.indices) {
                val tmpl = templates[tIdx]
                val styleBonus = if (tmpl.style.ordinal == dominantStyleOrdinal) 0.028f else 0f
                val s = tileScores[tIdx] + styleBonus
                val ord = tmpl.type.ordinal
                if (s > bestPerType[ord]) bestPerType[ord] = s
                if (s > bestScore) {
                    bestScore = s
                    bestType = tmpl.type
                }
            }
            if (bestScore < 0.54f) {
                visualPieces[idx] = null
                confidences[idx] = 0.85f
                continue
            }

            typeScoresByIdx[idx] = bestPerType

            var secondBest = Float.NEGATIVE_INFINITY
            for (ord in bestPerType.indices) {
                if (ord != bestType.ordinal && bestPerType[ord] > secondBest) {
                    secondBest = bestPerType[ord]
                }
            }
            val margin = (bestScore - secondBest).coerceIn(0f, 0.25f)
            val confidence = (0.55f * bestScore + 1.8f * margin).coerceIn(0.35f, 0.99f)

            visualPieces[idx] = Piece(pieceColor, bestType)
            confidences[idx] = confidence
        }

        // 6. Conservative chess-rule tie-resolution (never overrides confident classifications!)
        resolveChessConstraintTies(visualPieces, typeScoresByIdx, confidences, occupiedCount)

        for (idx in 0..63) {
            confidenceSum += confidences[idx]
        }

        val orientationFlipped = overrideFlipped ?: inferOrientationFlipped(visualPieces)
        val suggestedTurn = inferTurnFromHighlights(visualPieces, highlightIndices)

        return RecognizedBoardResult(
            visualPieces = visualPieces,
            orientationFlipped = orientationFlipped,
            suggestedSideToMove = suggestedTurn,
            highlightVisualIndices = highlightIndices,
            confidences = confidences,
            meanConfidence = confidenceSum / 64f
        )
    }

    private fun resolveChessConstraintTies(
        visualPieces: MutableList<Piece?>,
        typeScoresByIdx: Array<FloatArray?>,
        confidences: FloatArray,
        occupiedCount: Int
    ) {
        if (occupiedCount < 2) return

        // A. No Pawns on outer rank rows (row 0 or row 7) when a strong non-pawn runner-up sits within <= 0.06
        for (row in intArrayOf(0, 7)) {
            for (col in 0..7) {
                val idx = row * 8 + col
                val p = visualPieces[idx] ?: continue
                val scores = typeScoresByIdx[idx] ?: continue
                if (p.type == PieceType.PAWN) {
                    val pawnScore = scores[PieceType.PAWN.ordinal]
                    var bestAltType: PieceType? = null
                    var bestAltScore = Float.NEGATIVE_INFINITY
                    for (pt in PieceType.values()) {
                        if (pt == PieceType.PAWN || pt == PieceType.KING) continue
                        val s = scores[pt.ordinal]
                        if (s > bestAltScore) {
                            bestAltScore = s
                            bestAltType = pt
                        }
                    }
                    if (bestAltType != null && (pawnScore - bestAltScore) <= 0.06f) {
                        visualPieces[idx] = Piece(p.color, bestAltType)
                        confidences[idx] = (confidences[idx] * 0.92f).coerceIn(0.35f, 0.95f)
                    }
                }
            }
        }

        // B. Single King per color: demote narrow-margin duplicate Kings OR promote near-tied missing King
        for (color in PieceColor.values()) {
            val kingIndices = ArrayList<Int>(3)
            for (idx in 0..63) {
                val p = visualPieces[idx] ?: continue
                if (p.color == color && p.type == PieceType.KING) {
                    kingIndices.add(idx)
                }
            }

            if (kingIndices.size > 1) {
                var keeperIdx = kingIndices[0]
                var keeperStrength = Float.NEGATIVE_INFINITY
                for (kIdx in kingIndices) {
                    val scores = typeScoresByIdx[kIdx] ?: continue
                    val ks = scores[PieceType.KING.ordinal]
                    var bestOther = Float.NEGATIVE_INFINITY
                    for (pt in PieceType.values()) {
                        if (pt != PieceType.KING && scores[pt.ordinal] > bestOther) bestOther = scores[pt.ordinal]
                    }
                    val strength = ks + (ks - bestOther)
                    if (strength > keeperStrength) {
                        keeperStrength = strength
                        keeperIdx = kIdx
                    }
                }

                for (kIdx in kingIndices) {
                    if (kIdx == keeperIdx) continue
                    val scores = typeScoresByIdx[kIdx] ?: continue
                    val ks = scores[PieceType.KING.ordinal]
                    val row = kIdx / 8
                    var bestAltType: PieceType? = null
                    var bestAltScore = Float.NEGATIVE_INFINITY
                    for (pt in PieceType.values()) {
                        if (pt == PieceType.KING) continue
                        if (pt == PieceType.PAWN && (row == 0 || row == 7)) continue
                        if (scores[pt.ordinal] > bestAltScore) {
                            bestAltScore = scores[pt.ordinal]
                            bestAltType = pt
                        }
                    }
                    if (bestAltType != null && (ks - bestAltScore) <= 0.065f) {
                        visualPieces[kIdx] = Piece(color, bestAltType)
                        confidences[kIdx] = (confidences[kIdx] * 0.90f).coerceIn(0.35f, 0.95f)
                    }
                }
            } else if (kingIndices.isEmpty() && occupiedCount >= 3) {
                var promoIdx = -1
                var smallestGap = Float.POSITIVE_INFINITY
                for (idx in 0..63) {
                    val p = visualPieces[idx] ?: continue
                    if (p.color != color) continue
                    val scores = typeScoresByIdx[idx] ?: continue
                    val winnerScore = scores[p.type.ordinal]
                    val kingScore = scores[PieceType.KING.ordinal]
                    val gap = winnerScore - kingScore
                    if (kingScore >= 0.62f && gap <= 0.045f && gap < smallestGap) {
                        smallestGap = gap
                        promoIdx = idx
                    }
                }
                if (promoIdx >= 0) {
                    visualPieces[promoIdx] = Piece(color, PieceType.KING)
                    confidences[promoIdx] = (confidences[promoIdx] * 0.90f).coerceIn(0.35f, 0.95f)
                }
            }
        }
    }

    private fun estimateTileBackground(tile: PixelImage): Int {
        // Sample 6 unobstructed inner-margin points clear of cyan/colored outer highlight boxes (0..6, 57..63),
        // corner coordinate labels, and piece silhouettes.
        val s = TILE_SIZE
        val samples = intArrayOf(
            tile.pixelAt((s * 0.15f).toInt(), (s * 0.26f).toInt()),
            tile.pixelAt((s * 0.85f).toInt(), (s * 0.26f).toInt()),
            tile.pixelAt((s * 0.15f).toInt(), (s * 0.72f).toInt()),
            tile.pixelAt((s * 0.85f).toInt(), (s * 0.72f).toInt()),
            tile.pixelAt((s * 0.28f).toInt(), (s * 0.12f).toInt()),
            tile.pixelAt((s * 0.72f).toInt(), (s * 0.12f).toInt())
        )
        return AutoBoardDetector.medianRgb(samples)
    }

    private fun computeAdaptiveColorThreshold(bodyLumas: List<Float>, lightBgLuma: Float): Float {
        val fallback = (lightBgLuma * 0.70f).coerceIn(115f, 165f)
        if (bodyLumas.size < 2) return fallback

        val sorted = bodyLumas.sorted()
        var bestGap = 0f
        var bestMid = fallback
        for (i in 0 until sorted.size - 1) {
            val lo = sorted[i]
            val hi = sorted[i + 1]
            val mid = (lo + hi) * 0.5f
            val gap = hi - lo
            if (mid in 95f..185f && gap > bestGap) {
                bestGap = gap
                bestMid = mid
            }
        }
        return if (bestGap >= 30f) bestMid else fallback
    }

    private fun computeBoardTallHeightRatio(heights: List<Float>): Float {
        if (heights.isEmpty()) return 0.80f
        val sorted = heights.sorted()
        val p85Idx = ((sorted.size - 1) * 0.85f).toInt().coerceIn(0, sorted.size - 1)
        val p85 = sorted[p85Idx]
        return if (p85 >= 0.66f) p85.coerceIn(0.66f, 0.90f) else 0.78f
    }

    private fun extractTileFeatures(
        idx: Int,
        tile: PixelImage,
        bgRgb: Int,
        oppBgRgb: Int
    ): TileExtraction? {
        val roiStart = 3
        val roiEnd = TILE_SIZE - 4 // inclusive [3..60]

        // 1. Strip 1-6px opposite-square bleed or hollow streamer highlight frames along outer borders
        // Only strips edge lines whose full corner-to-corner span deviates uniformly from bgRgb
        var minYBound = roiStart
        var maxYBound = roiEnd
        var minXBound = roiStart
        var maxXBound = roiEnd
        for (pass in 0 until 6) {
            if (minYBound < 10 && isEdgeFrameOrBleedRow(tile, minYBound, bgRgb, oppBgRgb)) minYBound++ else break
        }
        for (pass in 0 until 6) {
            if (maxYBound > TILE_SIZE - 11 && isEdgeFrameOrBleedRow(tile, maxYBound, bgRgb, oppBgRgb)) maxYBound-- else break
        }
        for (pass in 0 until 6) {
            if (minXBound < 10 && isEdgeFrameOrBleedCol(tile, minXBound, bgRgb, oppBgRgb)) minXBound++ else break
        }
        for (pass in 0 until 6) {
            if (maxXBound > TILE_SIZE - 11 && isEdgeFrameOrBleedCol(tile, maxXBound, bgRgb, oppBgRgb)) maxXBound-- else break
        }

        // 2. Adapt thresholds to textured boards (e.g. walnut wood grain) via outer safe margin noise spread
        val marginDistP75 = estimateOuterMarginNoiseP75(tile, minXBound, maxXBound, minYBound, maxYBound, bgRgb)
        val isTexturedWood = marginDistP75 >= 9f
        val weakDistThresh = if (isTexturedWood) {
            max(28f, marginDistP75 + 14f).coerceAtMost(42f)
        } else {
            14f
        }
        val strongDistThresh = if (isTexturedWood) {
            max(38f, weakDistThresh + 8f).coerceAtMost(50f)
        } else {
            21f
        }
        val bgR = (bgRgb ushr 16) and 0xFF
        val bgG = (bgRgb ushr 8) and 0xFF
        val bgB = bgRgb and 0xFF
        val bgSat = max(bgR, max(bgG, bgB)) - min(bgR, min(bgG, bgB))
        val isPaleNearWhiteBg = PixelImage.rgbLuma(bgRgb) >= 210f && bgSat <= 38

        // Precompute vertical background grain column profiles across top & extreme-bottom outer margins
        // (y = TILE_SIZE - 2..3 sits below piece plinth shadows so shadows never mask vertical grain columns)
        val hasUniformColMargins = BooleanArray(TILE_SIZE)
        val colGrainRgb = IntArray(TILE_SIZE)
        val botGrainY0 = (TILE_SIZE - 3).coerceAtLeast(maxYBound)
        val botGrainY1 = (TILE_SIZE - 2).coerceAtLeast(maxYBound)
        for (x in minXBound..maxXBound) {
            val topP = AutoBoardDetector.medianRgb(
                intArrayOf(
                    tile.argb[(minYBound + 1) * TILE_SIZE + x],
                    tile.argb[(minYBound + 2) * TILE_SIZE + x]
                )
            )
            val botP = AutoBoardDetector.medianRgb(
                intArrayOf(
                    tile.argb[botGrainY0 * TILE_SIZE + x],
                    tile.argb[botGrainY1 * TILE_SIZE + x]
                )
            )
            if (PixelImage.colorDistance(topP, botP) < 18f && PixelImage.colorDistance(topP, bgRgb) > 9f) {
                hasUniformColMargins[x] = true
                colGrainRgb[x] = AutoBoardDetector.medianRgb(intArrayOf(topP, botP))
            }
        }

        val strongFg = BooleanArray(TILE_PIXELS)
        val weakFg = BooleanArray(TILE_PIXELS)
        val pixIsSharp28 = BooleanArray(TILE_PIXELS)
        val pixIsHighContrast = BooleanArray(TILE_PIXELS)
        var sharpEdgeCount = 0

        for (y in minYBound..maxYBound) {
            val rowOff = y * TILE_SIZE
            val leftMarginP = tile.argb[rowOff + minXBound + 1]
            val rightMarginP = tile.argb[rowOff + maxXBound - 1]
            val hasUniformRowMargins = PixelImage.colorDistance(leftMarginP, rightMarginP) < 16f &&
                PixelImage.colorDistance(leftMarginP, bgRgb) > 9f
            val rowGrainRgb = if (hasUniformRowMargins) leftMarginP else bgRgb

            for (x in minXBound..maxXBound) {
                val p = tile.argb[rowOff + x]
                val dist = PixelImage.colorDistance(p, bgRgb)
                val luma = PixelImage.rgbLuma(p)
                val rightLuma = PixelImage.rgbLuma(tile.argb[rowOff + x + 1])
                val downLuma = PixelImage.rgbLuma(tile.argb[(y + 1) * TILE_SIZE + x])
                val diagLuma = PixelImage.rgbLuma(tile.argb[(y + 1) * TILE_SIZE + x + 1])
                val localGrad = max(
                    abs(luma - rightLuma),
                    max(abs(luma - downLuma), abs(luma - diagLuma))
                )

                // Ignore smooth saturated red check radial glows & border-to-border wood grain streaks
                val r = (p ushr 16) and 0xFF
                val g = (p ushr 8) and 0xFF
                val b = p and 0xFF
                val isSmoothRedGlow = (r - g > 38 && r - b > 38 && localGrad < 16f)
                val isHorizontalGrain = hasUniformRowMargins &&
                    localGrad < 26f &&
                    PixelImage.colorDistance(p, rowGrainRgb) < 17f
                val isVerticalGrain = hasUniformColMargins[x] &&
                    localGrad < 26f &&
                    PixelImage.colorDistance(p, colGrainRgb[x]) < 17f
                if (isSmoothRedGlow || isHorizontalGrain || isVerticalGrain) continue

                val i = rowOff + x
                if (dist > 36f) pixIsHighContrast[i] = true
                if (localGrad > 28f && x in 11..52 && y in 9..54) pixIsSharp28[i] = true

                val minGradDist = if (isTexturedWood) 18f else 6f
                if (dist > weakDistThresh || (localGrad > 24f && dist > minGradDist)) {
                    weakFg[i] = true
                    if (dist > strongDistThresh || (localGrad > 30f && dist > minGradDist + 4f)) {
                        strongFg[i] = true
                    }
                    if (localGrad > 24f) {
                        sharpEdgeCount++
                    }
                }
            }
        }

        // 1-px pinhole closing ONLY on pale near-white squares (prevents Queen crown valley sealing on wood/dark)
        val bridgeFg = BooleanArray(TILE_PIXELS)
        for (y in minYBound..maxYBound) {
            val rowOff = y * TILE_SIZE
            for (x in minXBound..maxXBound) {
                val i = rowOff + x
                if (weakFg[i]) {
                    bridgeFg[i] = true
                } else if (isPaleNearWhiteBg && y >= 18 && x > minXBound && x < maxXBound && y < maxYBound) {
                    val hBridge = weakFg[i - 1] && weakFg[i + 1]
                    val vBridge = weakFg[i - TILE_SIZE] && weakFg[i + TILE_SIZE]
                    val d1Bridge = weakFg[i - TILE_SIZE - 1] && weakFg[i + TILE_SIZE + 1]
                    val d2Bridge = weakFg[i - TILE_SIZE + 1] && weakFg[i + TILE_SIZE - 1]
                    if (hBridge || vBridge || d1Bridge || d2Bridge) {
                        bridgeFg[i] = true
                    }
                }
            }
        }

        // 8-connected hysteresis BFS seeded in the central piece zone (avoids corner labels & edge chrome)
        val coreFg = BooleanArray(TILE_PIXELS)
        val queue = IntArray(TILE_PIXELS)
        var head = 0
        var tail = 0

        val seedX0 = max(minXBound, 16)
        val seedX1 = min(maxXBound, 47)
        val seedY0 = max(minYBound, 13)
        val seedY1 = min(maxYBound, 52)
        for (y in seedY0..seedY1) {
            val rowOff = y * TILE_SIZE
            for (x in seedX0..seedX1) {
                val i = rowOff + x
                if (strongFg[i] && !coreFg[i]) {
                    coreFg[i] = true
                    queue[tail++] = i
                }
            }
        }

        while (head < tail) {
            val cur = queue[head++]
            val cx = cur % TILE_SIZE
            val cy = cur / TILE_SIZE
            for (dy in -1..1) {
                val ny = cy + dy
                if (ny < minYBound || ny > maxYBound) continue
                for (dx in -1..1) {
                    if (dx == 0 && dy == 0) continue
                    val nx = cx + dx
                    if (nx < minXBound || nx > maxXBound) continue
                    val n = ny * TILE_SIZE + nx
                    if (bridgeFg[n] && !coreFg[n]) {
                        coreFg[n] = true
                        queue[tail++] = n
                    }
                }
            }
        }

        // Direct 4-connected exterior flood-fill (Jordan dual of 8-connected foreground) preserves all concave bays
        val exteriorBg = BooleanArray(TILE_PIXELS)
        head = 0
        tail = 0
        for (x in 0 until TILE_SIZE) {
            if (!coreFg[x]) {
                exteriorBg[x] = true
                queue[tail++] = x
            }
            val bot = (TILE_SIZE - 1) * TILE_SIZE + x
            if (!coreFg[bot] && !exteriorBg[bot]) {
                exteriorBg[bot] = true
                queue[tail++] = bot
            }
        }
        for (y in 1 until TILE_SIZE - 1) {
            val left = y * TILE_SIZE
            if (!coreFg[left] && !exteriorBg[left]) {
                exteriorBg[left] = true
                queue[tail++] = left
            }
            val right = y * TILE_SIZE + TILE_SIZE - 1
            if (!coreFg[right] && !exteriorBg[right]) {
                exteriorBg[right] = true
                queue[tail++] = right
            }
        }
        while (head < tail) {
            val cur = queue[head++]
            val cx = cur % TILE_SIZE
            val cy = cur / TILE_SIZE
            if (cx > 0 && !coreFg[cur - 1] && !exteriorBg[cur - 1]) {
                exteriorBg[cur - 1] = true
                queue[tail++] = cur - 1
            }
            if (cx < TILE_SIZE - 1 && !coreFg[cur + 1] && !exteriorBg[cur + 1]) {
                exteriorBg[cur + 1] = true
                queue[tail++] = cur + 1
            }
            if (cy > 0 && !coreFg[cur - TILE_SIZE] && !exteriorBg[cur - TILE_SIZE]) {
                exteriorBg[cur - TILE_SIZE] = true
                queue[tail++] = cur - TILE_SIZE
            }
            if (cy < TILE_SIZE - 1 && !coreFg[cur + TILE_SIZE] && !exteriorBg[cur + TILE_SIZE]) {
                exteriorBg[cur + TILE_SIZE] = true
                queue[tail++] = cur + TILE_SIZE
            }
        }

        // Label 8-connected components inside !exteriorBg & keep primary piece component ONLY
        // (strips disconnected wood slivers, blue-box fragments & corner coordinates a-h/1-8)
        val compId = IntArray(TILE_PIXELS)
        var nextComp = 0
        var bestComp = 0
        var bestCompArea = 0

        for (y in minYBound..maxYBound) {
            val rowOff = y * TILE_SIZE
            for (x in minXBound..maxXBound) {
                val startIdx = rowOff + x
                if (exteriorBg[startIdx] || compId[startIdx] != 0) continue
                nextComp++
                val cid = nextComp
                compId[startIdx] = cid
                var cHead = 0
                var cTail = 0
                queue[cTail++] = startIdx
                var cArea = 0

                while (cHead < cTail) {
                    val cur = queue[cHead++]
                    val cx = cur % TILE_SIZE
                    val cy = cur / TILE_SIZE
                    cArea++
                    for (dy in -1..1) {
                        val ny = cy + dy
                        if (ny < minYBound || ny > maxYBound) continue
                        for (dx in -1..1) {
                            if (dx == 0 && dy == 0) continue
                            val nx = cx + dx
                            if (nx < minXBound || nx > maxXBound) continue
                            val n = ny * TILE_SIZE + nx
                            if (!exteriorBg[n] && compId[n] == 0) {
                                compId[n] = cid
                                queue[cTail++] = n
                            }
                        }
                    }
                }
                if (cArea > bestCompArea) {
                    bestCompArea = cArea
                    bestComp = cid
                }
            }
        }

        val maskFloat = FloatArray(TILE_PIXELS)
        var fgArea = 0
        var interiorSharpInComp = 0
        var highContrastInComp = 0
        var minX = TILE_SIZE
        var maxX = -1
        var minY = TILE_SIZE
        var maxY = -1

        for (y in minYBound..maxYBound) {
            val rowOff = y * TILE_SIZE
            for (x in minXBound..maxXBound) {
                val i = rowOff + x
                if (compId[i] == bestComp && bestComp != 0) {
                    maskFloat[i] = 1f
                    fgArea++
                    if (pixIsSharp28[i]) interiorSharpInComp++
                    if (pixIsHighContrast[i]) highContrastInComp++
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }

        // Prune thin protruding wood-grain wisps (1-3px streaks) at extreme top/bottom/side edges
        while (maxY - minY > 28 && (
            (rowMaxRunLength(maskFloat, minY, minX, maxX) <= 3 && rowForegroundCount(maskFloat, minY, minX, maxX) <= 7) ||
                (maxY - minY > 36 &&
                    rowForegroundCount(maskFloat, minY, minX, maxX) <= 4 &&
                    rowForegroundCount(maskFloat, minY + 1, minX, maxX) <= 4)
            )
        ) {
            for (x in minX..maxX) {
                if (maskFloat[minY * TILE_SIZE + x] > 0.5f) {
                    maskFloat[minY * TILE_SIZE + x] = 0f
                    fgArea--
                }
            }
            minY++
        }
        while (maxY - minY > 28 && rowForegroundCount(maskFloat, maxY, minX, maxX) <= 3) {
            for (x in minX..maxX) {
                if (maskFloat[maxY * TILE_SIZE + x] > 0.5f) {
                    maskFloat[maxY * TILE_SIZE + x] = 0f
                    fgArea--
                }
            }
            maxY--
        }
        while (maxX - minX > 18 && colForegroundCount(maskFloat, minX, minY, maxY) <= 2) {
            for (y in minY..maxY) {
                if (maskFloat[y * TILE_SIZE + minX] > 0.5f) {
                    maskFloat[y * TILE_SIZE + minX] = 0f
                    fgArea--
                }
            }
            minX++
        }
        while (maxX - minX > 18 && colForegroundCount(maskFloat, maxX, minY, maxY) <= 2) {
            for (y in minY..maxY) {
                if (maskFloat[y * TILE_SIZE + maxX] > 0.5f) {
                    maskFloat[y * TILE_SIZE + maxX] = 0f
                    fgArea--
                }
            }
            maxX--
        }

        val bw = if (maxX >= minX) maxX - minX + 1 else 0
        val bh = if (maxY >= minY) maxY - minY + 1 else 0
        val aspect = if (bh > 0) bw.toFloat() / bh.toFloat() else 0f

        // Reject empty squares, textured wood streaks, empty highlight frames & legal dots
        if (fgArea < 240 || bh < 24 || bw < 14 || aspect < 0.45f ||
            (interiorSharpInComp < 12 && highContrastInComp < 180) ||
            (sharpEdgeCount < 16 && highContrastInComp < 180) ||
            (fgArea < 400 && sharpEdgeCount < 28) ||
            (maxY < 42 && bh < 30 && sharpEdgeCount < 45)
        ) {
            return null
        }

        // Measure interior fill luminance using eroded interior pixels (immune to dark outer contours)
        val interiorLumas = FloatArray(fgArea)
        var lumaCount = 0
        for (y in (minY + 1) until maxY) {
            val rowOff = y * TILE_SIZE
            for (x in (minX + 1) until maxX) {
                val i = rowOff + x
                if (maskFloat[i] > 0.5f &&
                    maskFloat[i - 1] > 0.5f &&
                    maskFloat[i + 1] > 0.5f &&
                    maskFloat[i - TILE_SIZE] > 0.5f &&
                    maskFloat[i + TILE_SIZE] > 0.5f
                ) {
                    interiorLumas[lumaCount++] = PixelImage.rgbLuma(tile.argb[i])
                }
            }
        }
        if (lumaCount < 30) {
            lumaCount = 0
            for (y in minY..maxY) {
                val rowOff = y * TILE_SIZE
                for (x in minX..maxX) {
                    val i = rowOff + x
                    if (maskFloat[i] > 0.5f) {
                        interiorLumas[lumaCount++] = PixelImage.rgbLuma(tile.argb[i])
                    }
                }
            }
        }
        interiorLumas.sort(0, lumaCount)
        // Use p50 & p65 so heavy white highlight strokes (20-25%) on dark cburnett/Merida pieces cannot tip black -> white
        val p50Luma = interiorLumas[(lumaCount - 1) / 2]
        val p65Luma = interiorLumas[((lumaCount - 1) * 0.65f).toInt().coerceIn(0, lumaCount - 1)]
        val bodyLuma = 0.60f * p50Luma + 0.40f * p65Luma

        val features = PieceTemplates.extractFeatures(maskFloat, minX, minY, maxX, maxY, tileSize = TILE_SIZE)
        return TileExtraction(idx = idx, features = features, bodyLuma = bodyLuma)
    }

    private fun rowForegroundCount(mask: FloatArray, y: Int, x0: Int, x1: Int): Int {
        var c = 0
        val rowOff = y * TILE_SIZE
        for (x in x0..x1) if (mask[rowOff + x] > 0.5f) c++
        return c
    }

    private fun rowMaxRunLength(mask: FloatArray, y: Int, x0: Int, x1: Int): Int {
        var best = 0
        var cur = 0
        val rowOff = y * TILE_SIZE
        for (x in x0..x1) {
            if (mask[rowOff + x] > 0.5f) {
                cur++
                if (cur > best) best = cur
            } else {
                cur = 0
            }
        }
        return best
    }

    private fun colForegroundCount(mask: FloatArray, x: Int, y0: Int, y1: Int): Int {
        var c = 0
        for (y in y0..y1) if (mask[y * TILE_SIZE + x] > 0.5f) c++
        return c
    }

    private fun hasHighlightFrameBorder(tile: PixelImage, tileBg: Int, evenBg: Int, oddBg: Int): Boolean {
        val pts = intArrayOf(
            tile.pixelAt(TILE_SIZE / 2, 2),
            tile.pixelAt(TILE_SIZE / 2, TILE_SIZE - 3),
            tile.pixelAt(2, TILE_SIZE / 2),
            tile.pixelAt(TILE_SIZE - 3, TILE_SIZE / 2)
        )
        val med = AutoBoardDetector.medianRgb(pts)
        val r = (med ushr 16) and 0xFF
        val g = (med ushr 8) and 0xFF
        val b = med and 0xFF
        val sat = max(r, max(g, b)) - min(r, min(g, b))
        if (sat < 65) return false
        var consistentSides = 0
        for (p in pts) {
            if (PixelImage.colorDistance(p, med) < 35f && PixelImage.colorDistance(p, tileBg) > 48f) {
                consistentSides++
            }
        }
        return consistentSides >= 3 &&
            PixelImage.colorDistance(med, evenBg) > 55f &&
            PixelImage.colorDistance(med, oddBg) > 55f
    }

    private fun estimateOuterMarginNoiseP75(
        tile: PixelImage,
        minX: Int,
        maxX: Int,
        minY: Int,
        maxY: Int,
        bgRgb: Int
    ): Float {
        // Measure background texture variance along unobstructed vertical/horizontal edge margins
        val dists = FloatArray(40)
        var k = 0
        val ySteps = intArrayOf(minY + 1, minY + 2, maxY - 2, maxY - 1)
        val xSafe = intArrayOf(minX + 2, minX + 4, maxX - 4, maxX - 2, minX + 10, maxX - 10)
        for (y in ySteps) {
            for (x in xSafe) {
                if (k < dists.size) {
                    dists[k++] = PixelImage.colorDistance(tile.argb[y * TILE_SIZE + x], bgRgb)
                }
            }
        }
        val yMidSteps = intArrayOf(18, 24, 30, 36)
        for (y in yMidSteps) {
            for (x in intArrayOf(minX + 2, minX + 4, maxX - 4, maxX - 2)) {
                if (k < dists.size) {
                    dists[k++] = PixelImage.colorDistance(tile.argb[y * TILE_SIZE + x], bgRgb)
                }
            }
        }
        if (k == 0) return 0f
        dists.sort(0, k)
        return dists[((k - 1) * 0.75f).toInt().coerceIn(0, k - 1)]
    }

    private fun isEdgeFrameOrBleedRow(
        tile: PixelImage,
        y: Int,
        bgRgb: Int,
        oppBgRgb: Int
    ): Boolean {
        val rowOff = y * TILE_SIZE
        val sampleRef = tile.argb[rowOff + TILE_SIZE / 2]
        // Piece bases never occupy both far-left corners (4..10) and far-right corners (53..59)
        var cornerHits = 0
        for (x in intArrayOf(4, 6, 8, 55, 57, 59)) {
            val p = tile.argb[rowOff + x]
            if (PixelImage.colorDistance(p, bgRgb) > 18f) cornerHits++
        }
        if (cornerHits < 4) return false

        var hits = 0
        var oppHits = 0
        val hasOpp = PixelImage.colorDistance(bgRgb, oppBgRgb) >= 12f
        for (x in 4 until TILE_SIZE - 4) {
            val p = tile.argb[rowOff + x]
            if (PixelImage.colorDistance(p, sampleRef) < 28f && PixelImage.colorDistance(p, bgRgb) > 18f) {
                hits++
            }
            if (hasOpp && PixelImage.colorDistance(p, oppBgRgb) < 28f && PixelImage.colorDistance(p, bgRgb) > 16f) {
                oppHits++
            }
        }
        return oppHits >= 36 || hits >= 38
    }

    private fun isEdgeFrameOrBleedCol(
        tile: PixelImage,
        x: Int,
        bgRgb: Int,
        oppBgRgb: Int
    ): Boolean {
        val sampleRef = tile.argb[(TILE_SIZE / 2) * TILE_SIZE + x]
        var cornerHits = 0
        for (y in intArrayOf(4, 6, 8, 55, 57, 59)) {
            val p = tile.argb[y * TILE_SIZE + x]
            if (PixelImage.colorDistance(p, bgRgb) > 18f) cornerHits++
        }
        if (cornerHits < 4) return false

        var hits = 0
        var oppHits = 0
        val hasOpp = PixelImage.colorDistance(bgRgb, oppBgRgb) >= 12f
        for (y in 4 until TILE_SIZE - 4) {
            val p = tile.argb[y * TILE_SIZE + x]
            if (PixelImage.colorDistance(p, sampleRef) < 28f && PixelImage.colorDistance(p, bgRgb) > 18f) {
                hits++
            }
            if (hasOpp && PixelImage.colorDistance(p, oppBgRgb) < 28f && PixelImage.colorDistance(p, bgRgb) > 16f) {
                oppHits++
            }
        }
        return oppHits >= 36 || hits >= 38
    }

    private fun inferOrientationFlipped(visualPieces: List<Piece?>): Boolean {
        var wRowSum = 0f
        var wCount = 0
        var bRowSum = 0f
        var bCount = 0
        var wKingRow = -1
        var bKingRow = -1

        for (row in 0..7) {
            for (col in 0..7) {
                val p = visualPieces[row * 8 + col] ?: continue
                if (p.color == PieceColor.WHITE) {
                    wRowSum += row
                    wCount++
                    if (p.type == PieceType.KING) wKingRow = row
                } else {
                    bRowSum += row
                    bCount++
                    if (p.type == PieceType.KING) bKingRow = row
                }
            }
        }

        if (wKingRow in 0..1 && bKingRow in 6..7) return true
        if (wKingRow in 6..7 && bKingRow in 0..1) return false

        if (wCount > 0 && bCount > 0) {
            val wAvg = wRowSum / wCount
            val bAvg = bRowSum / bCount
            if (wAvg < bAvg - 0.6f) return true
        }
        return false
    }

    private fun inferTurnFromHighlights(
        visualPieces: List<Piece?>,
        highlightIndices: Set<Int>
    ): PieceColor {
        if (highlightIndices.isEmpty()) return PieceColor.WHITE
        val occupiedHighlights = highlightIndices.mapNotNull { idx -> visualPieces.getOrNull(idx) }
        val distinctColors = occupiedHighlights.map { it.color }.distinct()
        return if (distinctColors.size == 1) {
            distinctColors.first().opposite()
        } else {
            PieceColor.WHITE
        }
    }

    private fun min(a: Int, b: Int): Int = if (a < b) a else b

    private fun arrayListOfNulls64(): MutableList<Piece?> = MutableList(64) { null }
}
