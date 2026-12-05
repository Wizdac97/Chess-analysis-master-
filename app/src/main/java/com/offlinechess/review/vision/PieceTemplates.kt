package com.offlinechess.review.vision

import com.offlinechess.review.chess.PieceType
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure-Kotlin multi-style (Chess.com Neo, ChessPieceRenderer Neo, Lichess cburnett,
 * and Classic/Merida) aspect-preserved 2D piece silhouette templates and structural shape
 * descriptors for offline 64-square piece classification.
 */
object PieceTemplates {

    enum class Style {
        CHESSCOM_NEO,
        NEO,
        CBURNETT,
        CLASSIC
    }

    data class TemplateFeature(
        val type: PieceType,
        val style: Style,
        val mirrored: Boolean,
        val mask32: FloatArray,
        val softMask32: FloatArray,
        val softWeightedNorm: Float,
        val weightedUpperMaskNorm: Float,
        val widthProfile16: FloatArray,
        val spanProfile16: FloatArray,
        val upperSymmetry: Float,
        val comShiftX: Float,
        val topRunsAvg: Float,
        val topSpanAvg: Float,
        val topSolidityAvg: Float,
        val midWidthAvg: Float,
        val shoulderJump: Float,
        val aspectRatio: Float,
        val heightRatio: Float
    )

    data class TileShapeFeatures(
        val mask32: FloatArray,
        val softMask32: FloatArray,
        val softWeightedNorm: Float,
        val weightedUpperMaskNorm: Float,
        val widthProfile16: FloatArray,
        val spanProfile16: FloatArray,
        val upperSymmetry: Float,
        val comShiftX: Float,
        val topRunsAvg: Float,
        val topSpanAvg: Float,
        val topSolidityAvg: Float,
        val midWidthAvg: Float,
        val shoulderJump: Float,
        val aspectRatio: Float,
        val heightRatio: Float
    )

    val allTemplates: List<TemplateFeature> by lazy {
        buildList {
            for (style in Style.values()) {
                for (type in PieceType.values()) {
                    add(buildTemplate(type, style, mirrored = false))
                    if (type == PieceType.KNIGHT) {
                        add(buildTemplate(type, style, mirrored = true))
                    }
                }
            }
        }
    }

    fun extractFeatures(
        maskTile: FloatArray,
        minX: Int,
        minY: Int,
        maxX: Int,
        maxY: Int,
        tileSize: Int = 64
    ): TileShapeFeatures {
        val bw = (maxX - minX + 1).coerceAtLeast(1)
        val bh = (maxY - minY + 1).coerceAtLeast(1)

        // Isotropic aspect-preserved mapping into 32x32 so narrow Bishops keep slim silhouette
        // vs broad Kings and Queens.
        val normSide = max(bh, bw).toFloat()
        val xCenter = (minX + maxX) * 0.5f
        val yCenter = (minY + maxY) * 0.5f

        val mask32 = FloatArray(32 * 32)
        for (dy in 0 until 32) {
            val sy = yCenter + ((dy + 0.5f) / 32f - 0.5f) * normSide
            if (sy < minY - 0.5f || sy > maxY + 0.5f) continue
            val y0 = sy.toInt().coerceIn(0, tileSize - 1)
            val y1 = (y0 + 1).coerceAtMost(tileSize - 1)
            val fy = (sy - y0).coerceIn(0f, 1f)

            for (dx in 0 until 32) {
                val sx = xCenter + ((dx + 0.5f) / 32f - 0.5f) * normSide
                if (sx < minX - 0.5f || sx > maxX + 0.5f) continue
                val x0 = sx.toInt().coerceIn(0, tileSize - 1)
                val x1 = (x0 + 1).coerceAtMost(tileSize - 1)
                val fx = (sx - x0).coerceIn(0f, 1f)

                val v00 = maskTile[y0 * tileSize + x0]
                val v10 = maskTile[y0 * tileSize + x1]
                val v01 = maskTile[y1 * tileSize + x0]
                val v11 = maskTile[y1 * tileSize + x1]
                val v = ((v00 + (v10 - v00) * fx) * (1f - fy)) + ((v01 + (v11 - v01) * fx) * fy)
                mask32[dy * 32 + dx] = v
            }
        }

        val softMask32 = blurSeparable3x3(mask32, 32, 32)

        val widthProfile = FloatArray(16)
        val spanProfile = FloatArray(16)
        var symMatch = 0f
        var symWeight = 0f
        var upperMass = 0f
        var upperWeightedX = 0f
        var weightedUpperSq = 0f
        var softWeightedSq = 0f
        var topRunsSum = 0f
        var topRunsCount = 0

        for (band in 0 until 16) {
            val yStart = band * 2
            var occupiedSum = 0f
            var spanSum = 0f

            for (y in yStart until yStart + 2) {
                val rowOff = y * 32
                val rowWeight = if (y < 18) 2.2f else 1.0f
                var rowOccupied = 0f
                var firstActive = -1
                var lastActive = -1
                var inRun = false
                var runsInRow = 0

                for (x in 0 until 32) {
                    val v = mask32[rowOff + x]
                    val sv = softMask32[rowOff + x]
                    rowOccupied += v
                    weightedUpperSq += (v * rowWeight) * (v * rowWeight)
                    softWeightedSq += (sv * rowWeight) * (sv * rowWeight)

                    val active = v > 0.38f
                    if (active) {
                        if (firstActive < 0) firstActive = x
                        lastActive = x
                    }
                    if (active && !inRun) {
                        runsInRow++
                        inRun = true
                    } else if (!active) {
                        inRun = false
                    }
                    if (y < 20) {
                        upperMass += v
                        upperWeightedX += v * (x / 31f)
                    }
                    if (y < 22 && x < 16) {
                        val vr = mask32[rowOff + (31 - x)]
                        symMatch += min(v, vr)
                        symWeight += max(v, vr)
                    }
                }

                if (y in 2..9) {
                    topRunsSum += runsInRow
                    topRunsCount++
                }
                occupiedSum += rowOccupied / 32f
                val span = if (firstActive >= 0) (lastActive - firstActive + 1) / 32f else 0f
                spanSum += span
            }
            widthProfile[band] = occupiedSum / 2f
            spanProfile[band] = spanSum / 2f
        }

        var topSpanAcc = 0f
        var topWidthAcc = 0f
        for (b in 1..4) {
            topSpanAcc += spanProfile[b]
            topWidthAcc += widthProfile[b]
        }
        val topSpanAvg = topSpanAcc / 4f
        val topSolidityAvg = if (topSpanAcc > 0.05f) (topWidthAcc / topSpanAcc).coerceIn(0f, 1f) else 1f
        val midWidthAvg = (widthProfile[5] + widthProfile[6] + widthProfile[7] + widthProfile[8]) / 4f
        // Shoulder step-out separates King's cross->wide lobes (~0.55-0.70) from Bishop's smooth teardrop (~0.25-0.34)
        val crossBandWidth = (widthProfile[1] + widthProfile[2]) * 0.5f
        val lobeBandWidth = (widthProfile[5] + widthProfile[6] + widthProfile[7]) / 3f
        val shoulderJump = (lobeBandWidth - crossBandWidth).coerceAtLeast(0f)

        val upperSymmetry = if (symWeight > 1e-3f) symMatch / symWeight else 1f
        val comShiftX = if (upperMass > 1e-3f) abs((upperWeightedX / upperMass) - 0.5f) else 0f

        return TileShapeFeatures(
            mask32 = mask32,
            softMask32 = softMask32,
            softWeightedNorm = sqrt(softWeightedSq.coerceAtLeast(1e-6f)),
            weightedUpperMaskNorm = sqrt(weightedUpperSq.coerceAtLeast(1e-6f)),
            widthProfile16 = widthProfile,
            spanProfile16 = spanProfile,
            upperSymmetry = upperSymmetry,
            comShiftX = comShiftX,
            topRunsAvg = if (topRunsCount > 0) topRunsSum / topRunsCount.toFloat() else 1f,
            topSpanAvg = topSpanAvg,
            topSolidityAvg = topSolidityAvg,
            midWidthAvg = midWidthAvg,
            shoulderJump = shoulderJump,
            aspectRatio = bw.toFloat() / bh.toFloat(),
            heightRatio = bh.toFloat() / tileSize.toFloat()
        )
    }

    fun scoreMatch(
        tile: TileShapeFeatures,
        template: TemplateFeature,
        boardTallHeightRatio: Float = 0.80f
    ): Float {
        // 1. Check slight (+-1px) 5-point stencil shift on softMask32 for maximum real-font alignment
        var bestSoftCosine = 0f
        var upperIntersection = 0f
        var upperUnion = 0f

        for (shiftIdx in 0..4) {
            val dx = when (shiftIdx) {
                1 -> -1
                2 -> 1
                else -> 0
            }
            val dy = when (shiftIdx) {
                3 -> -1
                4 -> 1
                else -> 0
            }
            var dotSoft = 0f
            for (y in 0 until 32) {
                val ty = y + dy
                if (ty !in 0 until 32) continue
                val rw = if (y < 18) 2.2f else 1.0f
                val kOff = y * 32
                val tOff = ty * 32
                for (x in 0 until 32) {
                    val tx = x + dx
                    if (tx !in 0 until 32) continue
                    val tSoft = tile.softMask32[tOff + tx]
                    val kSoft = template.softMask32[kOff + x]
                    dotSoft += (tSoft * rw) * (kSoft * rw)
                    if (shiftIdx == 0 && y < 18) {
                        val tHard = tile.mask32[tOff + tx]
                        val kHard = template.mask32[kOff + x]
                        upperIntersection += min(tHard, kHard) * rw
                        upperUnion += max(tHard, kHard) * rw
                    }
                }
            }
            val cos = (dotSoft / (tile.softWeightedNorm * template.softWeightedNorm)).coerceIn(0f, 1f)
            if (cos > bestSoftCosine) bestSoftCosine = cos
        }

        val upperIoU = if (upperUnion > 1e-3f) (upperIntersection / upperUnion).coerceIn(0f, 1f) else 0f

        // 2. Width & outer-span profiles across all 16 vertical slices
        var l1Width = 0f
        var l1Span = 0f
        for (i in 0 until 16) {
            val w = if (i < 10) 1.55f else 0.75f
            l1Width += abs(tile.widthProfile16[i] - template.widthProfile16[i]) * w
            if (i in 1..9) {
                l1Span += abs(tile.spanProfile16[i] - template.spanProfile16[i])
            }
        }
        val profileSim = (1f - (l1Width * 0.72f + l1Span * 0.45f) / 6.2f).coerceIn(0f, 1f)

        // 3. Structural invariants: symmetry, Knight asymmetry, crown spikes, mid-width & King shoulder jump
        val symDiff = abs(tile.upperSymmetry - template.upperSymmetry)
        val comDiff = abs(tile.comShiftX - template.comShiftX)
        val runsDiff = abs(tile.topRunsAvg - template.topRunsAvg)
        val topSpanDiff = abs(tile.topSpanAvg - template.topSpanAvg)
        val topSolDiff = abs(tile.topSolidityAvg - template.topSolidityAvg)
        val midWidthDiff = abs(tile.midWidthAvg - template.midWidthAvg)
        val jumpDiff = abs(tile.shoulderJump - template.shoulderJump)

        val structScore = (1f - (
            symDiff * 1.0f +
                comDiff * 2.8f +
                runsDiff * 0.25f +
                topSpanDiff * 0.85f +
                topSolDiff * 0.60f +
                midWidthDiff * 1.10f +
                jumpDiff * 0.90f
            )).coerceIn(0f, 1f)

        // 4. Relative height against board's own tall pieces + aspect ratio
        val effectiveBoardTall = boardTallHeightRatio.coerceIn(0.60f, 0.92f)
        val tileRelH = (tile.heightRatio / effectiveBoardTall).coerceIn(0.55f, 1.15f)
        val tmplRelH = (template.heightRatio / 0.80f).coerceIn(0.55f, 1.15f)
        val hDiff = abs(tileRelH - tmplRelH)
        val aDiff = abs(tile.aspectRatio - template.aspectRatio)
        val scaleScore = (1f - (hDiff * 1.45f + aDiff * 1.15f)).coerceIn(0f, 1f)

        return 0.33f * bestSoftCosine +
            0.18f * upperIoU +
            0.19f * profileSim +
            0.20f * structScore +
            0.10f * scaleScore
    }

    private fun blurSeparable3x3(src: FloatArray, w: Int, h: Int): FloatArray {
        val tmp = FloatArray(w * h)
        for (y in 0 until h) {
            val rowOff = y * w
            for (x in 0 until w) {
                val c0 = if (x > 0) src[rowOff + x - 1] else 0f
                val c1 = src[rowOff + x]
                val c2 = if (x + 1 < w) src[rowOff + x + 1] else 0f
                tmp[rowOff + x] = 0.22f * c0 + 0.56f * c1 + 0.22f * c2
            }
        }
        val dst = FloatArray(w * h)
        for (y in 0 until h) {
            val rPrev = if (y > 0) (y - 1) * w else -1
            val rCur = y * w
            val rNext = if (y + 1 < h) (y + 1) * w else -1
            for (x in 0 until w) {
                val c0 = if (rPrev >= 0) tmp[rPrev + x] else 0f
                val c1 = tmp[rCur + x]
                val c2 = if (rNext >= 0) tmp[rNext + x] else 0f
                dst[rCur + x] = 0.22f * c0 + 0.56f * c1 + 0.22f * c2
            }
        }
        return dst
    }

    private fun buildTemplate(type: PieceType, style: Style, mirrored: Boolean): TemplateFeature {
        val rawCanvas = FloatArray(64 * 64)
        drawCanonicalPiece(rawCanvas, type, style, size = 64)

        val canvas = if (!mirrored) {
            rawCanvas
        } else {
            FloatArray(64 * 64).also { m ->
                for (y in 0 until 64) {
                    val rowOff = y * 64
                    for (x in 0 until 64) {
                        m[rowOff + x] = rawCanvas[rowOff + (63 - x)]
                    }
                }
            }
        }

        var minX = 64
        var minY = 64
        var maxX = -1
        var maxY = -1
        for (y in 0 until 64) {
            for (x in 0 until 64) {
                if (canvas[y * 64 + x] > 0.35f) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }

        val features = extractFeatures(canvas, minX, minY, maxX, maxY, tileSize = 64)
        return TemplateFeature(
            type = type,
            style = style,
            mirrored = mirrored,
            mask32 = features.mask32,
            softMask32 = features.softMask32,
            softWeightedNorm = features.softWeightedNorm,
            weightedUpperMaskNorm = features.weightedUpperMaskNorm,
            widthProfile16 = features.widthProfile16,
            spanProfile16 = features.spanProfile16,
            upperSymmetry = features.upperSymmetry,
            comShiftX = features.comShiftX,
            topRunsAvg = features.topRunsAvg,
            topSpanAvg = features.topSpanAvg,
            topSolidityAvg = features.topSolidityAvg,
            midWidthAvg = features.midWidthAvg,
            shoulderJump = features.shoulderJump,
            aspectRatio = features.aspectRatio,
            heightRatio = features.heightRatio
        )
    }

    private fun drawCanonicalPiece(canvas: FloatArray, type: PieceType, style: Style, size: Int) {
        when (type) {
            PieceType.PAWN -> {
                val headR = when (style) {
                    Style.CHESSCOM_NEO -> 0.116f
                    Style.NEO -> 0.125f
                    Style.CBURNETT -> 0.106f
                    Style.CLASSIC -> 0.122f
                }
                val headY = when (style) {
                    Style.CHESSCOM_NEO -> 0.315f
                    Style.NEO -> 0.295f
                    Style.CBURNETT -> 0.335f
                    Style.CLASSIC -> 0.305f
                }
                fillCircle(canvas, size, 0.50f, headY, headR)
                val bodyTop = if (style == Style.CBURNETT) 0.435f else 0.415f
                val bodyBot = if (style == Style.CBURNETT) 0.875f else 0.885f
                fillHorizontalWidthRows(canvas, size, bodyTop, bodyBot) { t ->
                    when {
                        style == Style.CHESSCOM_NEO && t < 0.20f -> {
                            // Rounded Neo collar ring flare -> pinch -> curved skirt
                            val u = t / 0.20f
                            0.12f + sin(u * Math.PI).toFloat() * 0.065f
                        }
                        t < 0.09f -> when (style) {
                            Style.CHESSCOM_NEO -> 0.165f
                            Style.NEO -> 0.165f
                            Style.CBURNETT -> 0.175f
                            Style.CLASSIC -> 0.155f
                        }
                        t < 0.68f -> {
                            val u = (t - 0.09f) / 0.59f
                            val flare = when (style) {
                                Style.CHESSCOM_NEO -> 0.135f
                                Style.NEO -> 0.130f
                                Style.CBURNETT -> 0.120f
                                Style.CLASSIC -> 0.135f
                            }
                            0.118f + u * u * flare
                        }
                        else -> when (style) {
                            Style.CHESSCOM_NEO -> 0.270f
                            Style.NEO -> 0.255f
                            Style.CBURNETT -> 0.270f
                            Style.CLASSIC -> 0.265f
                        }
                    }
                }
            }

            PieceType.ROOK -> {
                val topY = when (style) {
                    Style.CHESSCOM_NEO -> 0.19f
                    Style.NEO -> 0.16f
                    Style.CBURNETT -> 0.18f
                    Style.CLASSIC -> 0.155f
                }
                val merlonBottom = topY + when (style) {
                    Style.CHESSCOM_NEO -> 0.065f
                    Style.CLASSIC -> 0.105f
                    else -> 0.095f
                }
                val outerHalf = if (style == Style.CBURNETT || style == Style.CHESSCOM_NEO) 0.27f else 0.25f
                fillRect(canvas, size, 0.50f - outerHalf, topY, 0.50f - outerHalf + 0.12f, merlonBottom)
                fillRect(canvas, size, 0.435f, topY, 0.565f, merlonBottom)
                fillRect(canvas, size, 0.50f + outerHalf - 0.12f, topY, 0.50f + outerHalf, merlonBottom)
                fillRect(canvas, size, 0.50f - outerHalf, merlonBottom - 0.01f, 0.50f + outerHalf, 0.365f)
                fillPolygon(
                    canvas,
                    size,
                    floatArrayOf(0.50f - outerHalf, 0.50f + outerHalf, 0.675f, 0.325f),
                    floatArrayOf(0.355f, 0.355f, 0.42f, 0.42f)
                )
                val shaftHalf = when (style) {
                    Style.CHESSCOM_NEO -> 0.17f
                    Style.NEO -> 0.165f
                    Style.CBURNETT -> 0.160f
                    Style.CLASSIC -> 0.145f
                }
                fillPolygon(
                    canvas,
                    size,
                    floatArrayOf(0.50f - shaftHalf, 0.50f + shaftHalf, 0.50f + shaftHalf + 0.03f, 0.50f - shaftHalf - 0.03f),
                    floatArrayOf(0.415f, 0.415f, 0.745f, 0.745f)
                )
                fillRect(canvas, size, 0.22f, 0.745f, 0.78f, 0.89f)
            }

            PieceType.KNIGHT -> {
                val xs = when (style) {
                    Style.CHESSCOM_NEO -> floatArrayOf(0.21f, 0.78f, 0.76f, 0.80f, 0.72f, 0.50f, 0.44f, 0.36f, 0.22f, 0.155f, 0.22f, 0.365f, 0.475f, 0.37f, 0.24f)
                    Style.NEO -> floatArrayOf(0.215f, 0.785f, 0.765f, 0.79f, 0.71f, 0.50f, 0.46f, 0.39f, 0.255f, 0.175f, 0.24f, 0.355f, 0.475f, 0.365f, 0.245f)
                    Style.CBURNETT -> floatArrayOf(0.21f, 0.79f, 0.77f, 0.80f, 0.71f, 0.53f, 0.46f, 0.39f, 0.26f, 0.18f, 0.23f, 0.345f, 0.455f, 0.355f, 0.24f)
                    Style.CLASSIC -> floatArrayOf(0.22f, 0.78f, 0.75f, 0.76f, 0.68f, 0.50f, 0.45f, 0.38f, 0.24f, 0.165f, 0.22f, 0.36f, 0.48f, 0.37f, 0.25f)
                }
                val ys = when (style) {
                    Style.CHESSCOM_NEO -> floatArrayOf(0.89f, 0.89f, 0.77f, 0.50f, 0.26f, 0.185f, 0.10f, 0.195f, 0.31f, 0.44f, 0.52f, 0.505f, 0.44f, 0.61f, 0.78f)
                    Style.NEO -> floatArrayOf(0.89f, 0.89f, 0.78f, 0.51f, 0.275f, 0.19f, 0.105f, 0.195f, 0.295f, 0.43f, 0.515f, 0.515f, 0.445f, 0.61f, 0.78f)
                    Style.CBURNETT -> floatArrayOf(0.89f, 0.89f, 0.78f, 0.495f, 0.265f, 0.18f, 0.115f, 0.195f, 0.285f, 0.42f, 0.505f, 0.515f, 0.445f, 0.61f, 0.78f)
                    Style.CLASSIC -> floatArrayOf(0.89f, 0.89f, 0.77f, 0.50f, 0.27f, 0.18f, 0.10f, 0.19f, 0.30f, 0.435f, 0.52f, 0.515f, 0.45f, 0.62f, 0.78f)
                }
                fillPolygon(canvas, size, xs, ys)
            }

            PieceType.BISHOP -> {
                if (style == Style.CHESSCOM_NEO) {
                    // Chess.com Neo Bishop: smooth conical mitre without extreme neck pinch + flared ribbon collar
                    fillCircle(canvas, size, 0.50f, 0.135f, 0.055f)
                    fillHorizontalWidthRows(canvas, size, 0.16f, 0.70f) { t ->
                        when {
                            t < 0.48f -> {
                                val u = t / 0.48f
                                0.068f + sinHalfPi(u) * 0.148f
                            }
                            else -> {
                                val u = (t - 0.48f) / 0.52f
                                0.216f * (1f - 0.32f * u)
                            }
                        }
                    }
                    fillPolygon(
                        canvas,
                        size,
                        floatArrayOf(0.35f, 0.65f, 0.76f, 0.78f, 0.22f, 0.24f),
                        floatArrayOf(0.68f, 0.68f, 0.79f, 0.89f, 0.89f, 0.79f)
                    )
                } else {
                    fillCircle(canvas, size, 0.50f, 0.145f, 0.056f)
                    fillHorizontalWidthRows(canvas, size, 0.20f, 0.70f) { t ->
                        val maxHalf = when (style) {
                            Style.NEO -> 0.21f
                            Style.CBURNETT -> 0.205f
                            else -> 0.195f
                        }
                        when {
                            t < 0.36f -> {
                                val u = t / 0.36f
                                0.048f + sinHalfPi(u) * (maxHalf - 0.048f)
                            }
                            t < 0.84f -> {
                                val u = (t - 0.36f) / 0.48f
                                val pinch = if (style == Style.CBURNETT) 0.50f else 0.40f
                                maxHalf * (1f - pinch * u)
                            }
                            else -> if (style == Style.CBURNETT) 0.175f else 0.145f
                        }
                    }
                    fillPolygon(
                        canvas,
                        size,
                        floatArrayOf(0.355f, 0.645f, 0.775f, 0.775f, 0.225f, 0.225f),
                        floatArrayOf(0.685f, 0.685f, 0.80f, 0.89f, 0.89f, 0.80f)
                    )
                }
            }

            PieceType.QUEEN -> {
                if (style == Style.CHESSCOM_NEO) {
                    // Chess.com Neo Queen: 4-spire flared crown (twin high center arches + splayed side wings + tapered bowl)
                    fillCircle(canvas, size, 0.37f, 0.16f, 0.052f)
                    fillCircle(canvas, size, 0.63f, 0.16f, 0.052f)
                    fillCircle(canvas, size, 0.14f, 0.31f, 0.048f)
                    fillCircle(canvas, size, 0.86f, 0.31f, 0.048f)
                    val qPolyX = floatArrayOf(
                        0.23f, 0.105f, 0.185f, 0.275f,
                        0.32f, 0.42f, 0.50f,
                        0.58f, 0.68f, 0.725f,
                        0.815f, 0.895f, 0.77f,
                        0.79f, 0.21f
                    )
                    val qPolyY = floatArrayOf(
                        0.755f, 0.325f, 0.30f, 0.43f,
                        0.17f, 0.17f, 0.415f,
                        0.17f, 0.17f, 0.43f,
                        0.30f, 0.325f, 0.755f,
                        0.89f, 0.89f
                    )
                    fillPolygon(canvas, size, qPolyX, qPolyY)
                    fillHorizontalWidthRows(canvas, size, 0.46f, 0.75f) { t ->
                        0.32f - t * 0.09f
                    }
                } else {
                    val outerY = if (style == Style.CLASSIC) 0.275f else 0.295f
                    val tipsX = floatArrayOf(0.145f, 0.335f, 0.50f, 0.665f, 0.855f)
                    val tipsY = floatArrayOf(outerY, 0.19f, 0.15f, 0.19f, outerY)
                    val ballR = if (style == Style.CLASSIC) 0.036f else 0.046f
                    for (i in tipsX.indices) {
                        fillCircle(canvas, size, tipsX[i], tipsY[i], ballR)
                    }
                    val polyX = floatArrayOf(
                        0.24f, 0.135f, 0.185f, 0.31f,
                        0.315f, 0.36f, 0.435f,
                        0.475f, 0.525f,
                        0.565f, 0.64f, 0.685f,
                        0.69f, 0.815f, 0.865f, 0.76f,
                        0.78f, 0.22f
                    )
                    val polyY = floatArrayOf(
                        0.755f, outerY + 0.015f, outerY + 0.005f, 0.545f,
                        0.205f, 0.205f, 0.52f,
                        0.165f, 0.165f,
                        0.52f, 0.205f, 0.205f,
                        0.545f, outerY + 0.005f, outerY + 0.015f, 0.755f,
                        0.89f, 0.89f
                    )
                    fillPolygon(canvas, size, polyX, polyY)
                    if (style == Style.CBURNETT) {
                        fillHorizontalWidthRows(canvas, size, 0.56f, 0.76f) { t ->
                            0.265f + t * 0.025f
                        }
                    }
                }
            }

            PieceType.KING -> {
                val crossTop = if (style == Style.CLASSIC) 0.095f else 0.105f
                fillRect(canvas, size, 0.455f, crossTop, 0.545f, 0.295f)
                fillRect(canvas, size, 0.405f, crossTop + 0.045f, 0.595f, crossTop + 0.125f)
                // Prominent wide rounded crown lobes across all styles (clearly wider & steeper than Bishop mitre)
                val lobeMax = when (style) {
                    Style.CHESSCOM_NEO -> 0.390f
                    Style.NEO -> 0.365f
                    Style.CBURNETT -> 0.355f
                    Style.CLASSIC -> 0.335f
                }
                fillHorizontalWidthRows(canvas, size, 0.28f, 0.73f) { t ->
                    when {
                        t < 0.24f -> 0.125f + (t / 0.24f) * (lobeMax - 0.125f)
                        t < 0.64f -> lobeMax - ((t - 0.24f) / 0.40f) * 0.085f
                        else -> (lobeMax - 0.085f) - ((t - 0.64f) / 0.36f) * 0.055f
                    }
                }
                fillPolygon(
                    canvas,
                    size,
                    floatArrayOf(0.245f, 0.755f, 0.79f, 0.79f, 0.21f, 0.21f),
                    floatArrayOf(0.715f, 0.715f, 0.80f, 0.89f, 0.89f, 0.80f)
                )
            }
        }
    }

    private fun sinHalfPi(u: Float): Float = sin((u * Math.PI / 2.0)).toFloat()

    private fun fillCircle(canvas: FloatArray, size: Int, cxNorm: Float, cyNorm: Float, rNorm: Float) {
        val cx = cxNorm * size
        val cy = cyNorm * size
        val r = rNorm * size
        val x0 = max(0, (cx - r - 1).toInt())
        val x1 = min(size - 1, (cx + r + 1).toInt())
        val y0 = max(0, (cy - r - 1).toInt())
        val y1 = min(size - 1, (cy + r + 1).toInt())
        for (y in y0..y1) {
            val dy = y + 0.5f - cy
            for (x in x0..x1) {
                val dx = x + 0.5f - cx
                val d = sqrt(dx * dx + dy * dy)
                val cov = (r + 0.5f - d).coerceIn(0f, 1f)
                val idx = y * size + x
                if (cov > canvas[idx]) canvas[idx] = cov
            }
        }
    }

    private fun fillRect(canvas: FloatArray, size: Int, leftNorm: Float, topNorm: Float, rightNorm: Float, bottomNorm: Float) {
        val x0 = max(0, (leftNorm * size).roundToInt())
        val x1 = min(size - 1, (rightNorm * size).roundToInt() - 1)
        val y0 = max(0, (topNorm * size).roundToInt())
        val y1 = min(size - 1, (bottomNorm * size).roundToInt() - 1)
        for (y in y0..y1) {
            for (x in x0..x1) {
                canvas[y * size + x] = 1f
            }
        }
    }

    private fun fillHorizontalWidthRows(
        canvas: FloatArray,
        size: Int,
        topNorm: Float,
        bottomNorm: Float,
        halfWidthAtT: (Float) -> Float
    ) {
        val y0 = max(0, (topNorm * size).roundToInt())
        val y1 = min(size - 1, (bottomNorm * size).roundToInt())
        val span = (y1 - y0).coerceAtLeast(1).toFloat()
        for (y in y0..y1) {
            val t = ((y - y0) / span).coerceIn(0f, 1f)
            val hw = halfWidthAtT(t) * size
            val cx = 0.5f * size
            val x0 = max(0, (cx - hw).toInt())
            val x1 = min(size - 1, (cx + hw).toInt())
            for (x in x0..x1) {
                val leftCov = (x + 1f - (cx - hw)).coerceIn(0f, 1f)
                val rightCov = ((cx + hw) - x).coerceIn(0f, 1f)
                val cov = min(leftCov, rightCov)
                val idx = y * size + x
                if (cov > canvas[idx]) canvas[idx] = cov
            }
        }
    }

    private fun fillPolygon(canvas: FloatArray, size: Int, xsNorm: FloatArray, ysNorm: FloatArray) {
        val n = xsNorm.size
        val xs = FloatArray(n) { xsNorm[it] * size }
        val ys = FloatArray(n) { ysNorm[it] * size }
        var minY = size - 1
        var maxY = 0
        for (v in ys) {
            val yi = v.toInt()
            if (yi < minY) minY = yi
            if (yi > maxY) maxY = yi
        }
        minY = max(0, minY - 1)
        maxY = min(size - 1, maxY + 1)

        val intersections = FloatArray(n)
        for (y in minY..maxY) {
            val py = y + 0.5f
            var count = 0
            for (i in 0 until n) {
                val j = (i + 1) % n
                val y0 = ys[i]
                val y1 = ys[j]
                if ((y0 <= py && y1 > py) || (y1 <= py && y0 > py)) {
                    val x = xs[i] + (py - y0) / (y1 - y0) * (xs[j] - xs[i])
                    intersections[count++] = x
                }
            }
            intersections.sort(0, count)
            var i = 0
            while (i + 1 < count) {
                val xStart = max(0, intersections[i].toInt())
                val xEnd = min(size - 1, intersections[i + 1].toInt())
                for (x in xStart..xEnd) {
                    canvas[y * size + x] = 1f
                }
                i += 2
            }
        }
    }
}
