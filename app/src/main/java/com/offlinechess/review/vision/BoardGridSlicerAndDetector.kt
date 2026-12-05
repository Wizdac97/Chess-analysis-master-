package com.offlinechess.review.vision

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Slices an aligned square chessboard crop into 64 equal tiles using
 * box/supersampled downsampling when shrinking high-resolution boards so thin
 * piece outlines remain intact.
 */
object BoardGridSlicer {

    data class TileSample(
        val row: Int,
        val col: Int,
        val image: PixelImage
    )

    fun sliceBoard(
        image: PixelImage,
        crop: BoardCropRegion,
        tileSize: Int = 48
    ): List<TileSample> {
        val clamped = crop.clampedTo(image.width, image.height)
        val out = ArrayList<TileSample>(64)
        for (row in 0..7) {
            for (col in 0..7) {
                out.add(
                    TileSample(
                        row = row,
                        col = col,
                        image = extractTile(image, clamped, row, col, tileSize)
                    )
                )
            }
        }
        return out
    }

    fun extractTile(
        image: PixelImage,
        crop: BoardCropRegion,
        row: Int,
        col: Int,
        tileSize: Int = 48
    ): PixelImage {
        val clamped = crop.clampedTo(image.width, image.height)
        val tileSide = clamped.sidePx / 8.0f
        val xStart = clamped.leftPx + col * tileSide
        val yStart = clamped.topPx + row * tileSide
        val dst = IntArray(tileSize * tileSize)

        val scale = tileSide / tileSize.toFloat()
        if (scale > 1.2f) {
            // Supersampled area box filter preserves thin 1-2px dark outlines on high-res screenshots
            val sub = ceil(scale).toInt().coerceIn(2, 5)
            val invSub2 = 1.0f / (sub * sub).toFloat()
            for (dy in 0 until tileSize) {
                val cellY0 = yStart + (dy.toFloat() / tileSize) * tileSide
                val cellYStep = scale / sub.toFloat()
                for (dx in 0 until tileSize) {
                    val cellX0 = xStart + (dx.toFloat() / tileSize) * tileSide
                    val cellXStep = scale / sub.toFloat()
                    var rAcc = 0f
                    var gAcc = 0f
                    var bAcc = 0f
                    for (syIdx in 0 until sub) {
                        val sy = (cellY0 + (syIdx + 0.5f) * cellYStep).toInt().coerceIn(0, image.height - 1)
                        val rOff = sy * image.width
                        for (sxIdx in 0 until sub) {
                            val sx = (cellX0 + (sxIdx + 0.5f) * cellXStep).toInt().coerceIn(0, image.width - 1)
                            val argb = image.argb[rOff + sx]
                            rAcc += (argb ushr 16) and 0xFF
                            gAcc += (argb ushr 8) and 0xFF
                            bAcc += argb and 0xFF
                        }
                    }
                    val r = (rAcc * invSub2).roundToInt().coerceIn(0, 255)
                    val g = (gAcc * invSub2).roundToInt().coerceIn(0, 255)
                    val b = (bAcc * invSub2).roundToInt().coerceIn(0, 255)
                    dst[dy * tileSize + dx] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                }
            }
            return PixelImage(tileSize, tileSize, dst)
        }

        for (dy in 0 until tileSize) {
            val sy = (yStart + ((dy + 0.5f) / tileSize) * tileSide - 0.5f)
                .coerceIn(0f, (image.height - 1).toFloat())
            val y0 = sy.toInt()
            val y1 = (y0 + 1).coerceAtMost(image.height - 1)
            val fy = sy - y0
            val r0 = y0 * image.width
            val r1 = y1 * image.width

            for (dx in 0 until tileSize) {
                val sx = (xStart + ((dx + 0.5f) / tileSize) * tileSide - 0.5f)
                    .coerceIn(0f, (image.width - 1).toFloat())
                val x0 = sx.toInt()
                val x1 = (x0 + 1).coerceAtMost(image.width - 1)
                val fx = sx - x0

                val p00 = image.argb[r0 + x0]
                val p10 = image.argb[r0 + x1]
                val p01 = image.argb[r1 + x0]
                val p11 = image.argb[r1 + x1]

                val r = bilerp((p00 ushr 16) and 0xFF, (p10 ushr 16) and 0xFF, (p01 ushr 16) and 0xFF, (p11 ushr 16) and 0xFF, fx, fy)
                val g = bilerp((p00 ushr 8) and 0xFF, (p10 ushr 8) and 0xFF, (p01 ushr 8) and 0xFF, (p11 ushr 8) and 0xFF, fx, fy)
                val b = bilerp(p00 and 0xFF, p10 and 0xFF, p01 and 0xFF, p11 and 0xFF, fx, fy)
                dst[dy * tileSize + dx] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        return PixelImage(tileSize, tileSize, dst)
    }

    private fun bilerp(c00: Int, c10: Int, c01: Int, c11: Int, fx: Float, fy: Float): Int {
        val top = c00 + (c10 - c00) * fx
        val bot = c01 + (c11 - c01) * fx
        return (top + (bot - top) * fy).roundToInt().coerceIn(0, 255)
    }
}

/**
 * Automatic 8x8 square chessboard localizer designed for arbitrary mobile/desktop
 * screenshots across light, dark, slate, and wood themes (ignoring headers, clocks,
 * eval bars, captured trays, and navigation chrome).
 */
object AutoBoardDetector {

    private data class Candidate(
        val left: Int,
        val top: Int,
        val side: Int,
        val lineScore: Float
    )

    fun detectBoard(image: PixelImage): DetectedBoardRegion? {
        if (image.width < 64 || image.height < 64) return null

        val work = image.scaledToMaxDimension(480)
        val w = work.width
        val h = work.height
        val minDim = min(w, h)
        if (minDim < 48) return null

        val prefColDx = FloatArray(w * h)
        val prefRowDy = FloatArray(w * h)

        for (y in 0 until h) {
            val rowOff = y * w
            var rowSum = 0f
            for (x in 0 until w) {
                val xl = (x - 1).coerceAtLeast(0)
                val xr = (x + 1).coerceAtMost(w - 1)
                val gx = maxChannelDiff(work.argb[rowOff + xr], work.argb[rowOff + xl]).coerceAtMost(32f)
                val prevCol = if (y > 0) prefColDx[(y - 1) * w + x] else 0f
                prefColDx[rowOff + x] = prevCol + gx

                val yu = (y - 1).coerceAtLeast(0)
                val yd = (y + 1).coerceAtMost(h - 1)
                val gy = maxChannelDiff(work.argb[yd * w + x], work.argb[yu * w + x]).coerceAtMost(32f)
                rowSum += gy
                prefRowDy[rowOff + x] = rowSum
            }
        }

        val minSide = max(48, (minDim * 0.35f).roundToInt())
        val sideStep = max(2, minDim / 56)
        val xStep = max(2, w / 64)
        val yStep = max(2, h / 72)

        val rawCandidates = ArrayList<Candidate>(2400)

        // 1. Explicit full-width / symmetric-margin sweeps (common mobile portrait screenshots)
        if (w <= h) {
            val maxMargin = (w * 0.10f).roundToInt().coerceAtMost(max(0, (w - minSide) / 2))
            for (margin in 0..maxMargin step max(1, maxMargin / 6)) {
                val baseSide = w - 2 * margin
                for (delta in intArrayOf(0, -2, 2)) {
                    val s = (baseSide + delta).coerceIn(minSide, minDim)
                    val l = ((w - s) / 2).coerceIn(0, w - s)
                    val maxTop = (h - s).coerceAtLeast(0)
                    var top = 0
                    val stepT = max(2, h / 110)
                    while (top <= maxTop) {
                        rawCandidates += Candidate(l, top, s, gridLineScore(w, prefColDx, prefRowDy, l, top, s))
                        top += stepT
                    }
                    if (maxTop > 0) {
                        rawCandidates += Candidate(l, maxTop, s, gridLineScore(w, prefColDx, prefRowDy, l, maxTop, s))
                    }
                }
            }
        }

        // 2. Explicit full-square candidate if image itself is nearly square
        if (abs(w - h) <= 8) {
            val s = minDim
            rawCandidates += Candidate(0, 0, s, gridLineScore(w, prefColDx, prefRowDy, 0, 0, s))
        }

        // 3. General 2D sliding sweep (landscape, tablets, side-paneled web boards, cropped views)
        var side = minDim
        while (side >= minSide) {
            val maxLeft = (w - side).coerceAtLeast(0)
            val maxTop = (h - side).coerceAtLeast(0)

            var left = 0
            while (left <= maxLeft) {
                var top = 0
                while (top <= maxTop) {
                    val ls = gridLineScore(w, prefColDx, prefRowDy, left, top, side)
                    rawCandidates += Candidate(left, top, side, ls)
                    top += yStep
                }
                if (maxTop > 0 && top - yStep != maxTop) {
                    rawCandidates += Candidate(left, maxTop, side, gridLineScore(w, prefColDx, prefRowDy, left, maxTop, side))
                }
                left += xStep
            }
            if (maxLeft > 0 && left - xStep != maxLeft) {
                var top = 0
                while (top <= maxTop) {
                    rawCandidates += Candidate(maxLeft, top, side, gridLineScore(w, prefColDx, prefRowDy, maxLeft, top, side))
                    top += yStep
                }
            }
            side -= sideStep
        }

        rawCandidates.sortByDescending { it.lineScore }

        // Keep up to 120 diverse non-overlapping candidates so bright chrome bars cannot crowd out boards
        val evalPool = ArrayList<Candidate>(120)
        for (c in rawCandidates) {
            if (evalPool.size >= 120) break
            val tol = max(4, c.side / 16)
            val redundant = evalPool.any {
                abs(it.left - c.left) <= tol && abs(it.top - c.top) <= tol && abs(it.side - c.side) <= tol
            }
            if (!redundant || evalPool.size < 12) {
                evalPool += c
            }
        }

        var bestRegion: DetectedBoardRegion? = null
        var bestTotalScore = Float.NEGATIVE_INFINITY
        val scaleToOrig = image.width.toFloat() / w.toFloat()

        for (cand in evalPool) {
            val eval = evaluateCheckerboard(work, cand.left, cand.top, cand.side)
            if (eval.interColorDist < 9f || eval.consistentTiles < 36 || eval.alternationRatio < 0.56f) continue
            val totalScore = cand.lineScore * (0.40f + 0.60f * (eval.consistentTiles / 64f)) +
                eval.interColorDist.coerceAtMost(90f) * 0.20f +
                eval.consistentTiles * 0.70f +
                eval.consistentBorderTiles * 1.40f +
                eval.alternationRatio * 24f

            if (totalScore > bestTotalScore) {
                bestTotalScore = totalScore
                val rawCrop = BoardCropRegion(
                    leftPx = (cand.left * scaleToOrig).roundToInt(),
                    topPx = (cand.top * scaleToOrig).roundToInt(),
                    sidePx = (cand.side * scaleToOrig).roundToInt()
                ).clampedTo(image.width, image.height)
                val confidence = ((eval.consistentTiles / 64f) * 0.50f +
                    eval.alternationRatio * 0.25f +
                    (eval.interColorDist / 95f).coerceIn(0f, 1f) * 0.25f).coerceIn(0f, 1f)
                bestRegion = DetectedBoardRegion(
                    crop = rawCrop,
                    confidence = confidence,
                    lightSquareRgb = eval.lightRgb,
                    darkSquareRgb = eval.darkRgb
                )
            }
        }

        val initial = bestRegion ?: return null
        val shiftedCrop = recenterByOneSquare(image, initial.crop)
        val refinedCrop = refineGridEdges(image, shiftedCrop)
        val finalParity = evaluateCheckerboard(image, refinedCrop.leftPx, refinedCrop.topPx, refinedCrop.sidePx)
        if (finalParity.interColorDist < 9f || finalParity.consistentTiles < 36 || finalParity.alternationRatio < 0.54f) {
            return null
        }

        val finalConf = ((finalParity.consistentTiles / 64f) * 0.50f +
            finalParity.alternationRatio * 0.25f +
            (finalParity.interColorDist / 95f).coerceIn(0f, 1f) * 0.25f).coerceIn(0f, 1f)

        return DetectedBoardRegion(
            crop = refinedCrop,
            confidence = finalConf,
            lightSquareRgb = finalParity.lightRgb,
            darkSquareRgb = finalParity.darkRgb
        )
    }

    /**
     * Checks +/-1 square horizontal and vertical shifts in case the initial grid comb
     * included 1 border row/column of high-contrast UI chrome alongside 7 true rows/columns.
     */
    private fun recenterByOneSquare(image: PixelImage, crop: BoardCropRegion): BoardCropRegion {
        val baseEval = evaluateCheckerboard(image, crop.leftPx, crop.topPx, crop.sidePx)
        if (baseEval.consistentTiles >= 63 && baseEval.consistentBorderTiles >= 27) {
            return crop
        }
        val tileStep = (crop.sidePx / 8.0f).roundToInt()
        var bestCrop = crop
        var bestScore = checkerboardRankScore(image, crop, baseEval)

        for (dyTile in -1..1) {
            for (dxTile in -1..1) {
                if (dxTile == 0 && dyTile == 0) continue
                val nl = crop.leftPx + dxTile * tileStep
                val nt = crop.topPx + dyTile * tileStep
                if (nl < -4 || nt < -4 || nl + crop.sidePx > image.width + 4 || nt + crop.sidePx > image.height + 4) {
                    continue
                }
                val cand = BoardCropRegion(nl, nt, crop.sidePx).clampedTo(image.width, image.height)
                val ev = evaluateCheckerboard(image, cand.leftPx, cand.topPx, cand.sidePx)
                val sc = checkerboardRankScore(image, cand, ev)
                if (sc > bestScore) {
                    bestScore = sc
                    bestCrop = cand
                }
            }
        }
        return bestCrop
    }

    private fun checkerboardRankScore(image: PixelImage, crop: BoardCropRegion, ev: CheckerEval): Float {
        if (ev.interColorDist < 9f || ev.consistentTiles < 36) return Float.NEGATIVE_INFINITY
        return ev.consistentTiles * 1.5f +
            ev.consistentBorderTiles * 2.2f +
            ev.alternationRatio * 20f +
            scoreFullResGrid(image, crop) * 0.30f
    }

    /**
     * Gently snaps a user-adjusted crop box within a small +-3.5% margin onto exact
     * 1-pixel full-resolution grid boundaries if doing so improves boundary sharpness
     * without losing checkerboard structure.
     */
    fun snapManualCrop(image: PixelImage, crop: BoardCropRegion): BoardCropRegion {
        val clamped = crop.clampedTo(image.width, image.height)
        val tol = max(6, clamped.sidePx / 28).coerceAtMost(36)
        val best = refineGridEdges1D(image, clamped, tol)
        val origScore = scoreFullResGrid(image, clamped)
        val newScore = scoreFullResGrid(image, best)
        if (newScore <= origScore * 1.03f) return clamped
        val check = evaluateCheckerboard(image, best.leftPx, best.topPx, best.sidePx)
        return if (check.consistentTiles >= 34 && check.alternationRatio >= 0.52f) best else clamped
    }

    private fun refineGridEdges(image: PixelImage, coarse: BoardCropRegion): BoardCropRegion {
        val searchRadius = max(8, coarse.sidePx / 18)
        return refineGridEdges1D(image, coarse, searchRadius)
    }

    /**
     * Decouples 1D vertical and horizontal boundary profiles at exact 1-pixel stride so
     * ultra-sharp 1-2px checkerboard grid lines can never be stepped over.
     */
    private fun refineGridEdges1D(
        image: PixelImage,
        coarse: BoardCropRegion,
        radius: Int
    ): BoardCropRegion {
        val w = image.width
        val h = image.height
        val center = coarse.clampedTo(w, h)
        val minSide = min(64, min(w, h))
        val maxSide = min(w, h)

        val xMinRange = max(1, center.leftPx - radius)
        val xMaxRange = min(w - 2, center.leftPx + center.sidePx + radius)
        val yMinRange = max(1, center.topPx - radius)
        val yMaxRange = min(h - 2, center.topPx + center.sidePx + radius)

        val colEnergy = FloatArray(w)
        val rowSamples = 32
        for (x in xMinRange..xMaxRange) {
            var sum = 0f
            for (s in 0 until rowSamples) {
                val y = (center.topPx + ((s + 0.5f) / rowSamples) * center.sidePx).toInt().coerceIn(0, h - 1)
                val rowOff = y * w
                sum += maxChannelDiff(image.argb[rowOff + x + 1], image.argb[rowOff + x - 1]).coerceAtMost(36f)
            }
            colEnergy[x] = sum / rowSamples
        }

        val rowEnergy = FloatArray(h)
        val colSamples = 32
        for (y in yMinRange..yMaxRange) {
            var sum = 0f
            val rUp = (y - 1) * w
            val rDn = (y + 1) * w
            for (s in 0 until colSamples) {
                val x = (center.leftPx + ((s + 0.5f) / colSamples) * center.sidePx).toInt().coerceIn(0, w - 1)
                sum += maxChannelDiff(image.argb[rDn + x], image.argb[rUp + x]).coerceAtMost(36f)
            }
            rowEnergy[y] = sum / colSamples
        }

        var best = center
        var bestComb = Float.NEGATIVE_INFINITY

        val sLo = (center.sidePx - radius).coerceIn(minSide, maxSide)
        val sHi = (center.sidePx + radius).coerceIn(minSide, maxSide)

        for (candSide in sLo..sHi) {
            val lLo = (center.leftPx - radius).coerceIn(0, (w - candSide).coerceAtLeast(0))
            val lHi = (center.leftPx + radius).coerceIn(0, (w - candSide).coerceAtLeast(0))
            var bestLeft = center.leftPx.coerceIn(lLo, lHi)
            var bestV = Float.NEGATIVE_INFINITY

            for (candLeft in lLo..lHi) {
                var eSum = 0f
                var mSum = 0f
                for (k in 1..7) {
                    val kx = (candLeft + (k * candSide) / 8f).roundToInt().coerceIn(1, w - 2)
                    eSum += max(colEnergy[kx], max(colEnergy[kx - 1], colEnergy[kx + 1])) * 0.35f + colEnergy[kx] * 0.65f
                }
                for (k in 0..7) {
                    val mx = (candLeft + ((k + 0.5f) * candSide) / 8f).roundToInt().coerceIn(1, w - 2)
                    mSum += colEnergy[mx]
                }
                val vScore = (eSum / 7f - 0.45f * (mSum / 8f))
                if (vScore > bestV) {
                    bestV = vScore
                    bestLeft = candLeft
                }
            }

            val tLo = (center.topPx - radius).coerceIn(0, (h - candSide).coerceAtLeast(0))
            val tHi = (center.topPx + radius).coerceIn(0, (h - candSide).coerceAtLeast(0))
            var bestTop = center.topPx.coerceIn(tLo, tHi)
            var bestH = Float.NEGATIVE_INFINITY

            for (candTop in tLo..tHi) {
                var eSum = 0f
                var mSum = 0f
                for (k in 1..7) {
                    val ky = (candTop + (k * candSide) / 8f).roundToInt().coerceIn(1, h - 2)
                    eSum += max(rowEnergy[ky], max(rowEnergy[ky - 1], rowEnergy[ky + 1])) * 0.35f + rowEnergy[ky] * 0.65f
                }
                for (k in 0..7) {
                    val my = (candTop + ((k + 0.5f) * candSide) / 8f).roundToInt().coerceIn(1, h - 2)
                    mSum += rowEnergy[my]
                }
                val hScore = (eSum / 7f - 0.45f * (mSum / 8f))
                if (hScore > bestH) {
                    bestH = hScore
                    bestTop = candTop
                }
            }

            val comb = sqrt(bestV.coerceAtLeast(0f) * bestH.coerceAtLeast(0f)) + 0.14f * (bestV + bestH)
            if (comb > bestComb) {
                bestComb = comb
                best = BoardCropRegion(bestLeft, bestTop, candSide)
            }
        }

        // Tiny +-2px exact full-res polish around the 1D peak
        return refineGridEdgesWindow(image, best, radius = 2, step = 1)
    }

    private fun refineGridEdgesWindow(
        image: PixelImage,
        centerCrop: BoardCropRegion,
        radius: Int,
        step: Int
    ): BoardCropRegion {
        val w = image.width
        val h = image.height
        val center = centerCrop.clampedTo(w, h)
        var best = center
        var bestScore = scoreFullResGrid(image, best)

        var ds = -radius
        while (ds <= radius) {
            val candSide = (center.sidePx + ds).coerceIn(min(64, min(w, h)), min(w, h))
            var dl = -radius
            while (dl <= radius) {
                val candLeft = (center.leftPx + dl).coerceIn(0, (w - candSide).coerceAtLeast(0))
                var dt = -radius
                while (dt <= radius) {
                    val candTop = (center.topPx + dt).coerceIn(0, (h - candSide).coerceAtLeast(0))
                    val cand = BoardCropRegion(candLeft, candTop, candSide)
                    val s = scoreFullResGrid(image, cand)
                    if (s > bestScore) {
                        bestScore = s
                        best = cand
                    }
                    dt += step
                }
                dl += step
            }
            ds += step
        }
        return best.clampedTo(w, h)
    }

    private fun scoreFullResGrid(image: PixelImage, crop: BoardCropRegion): Float {
        val stepPx = crop.sidePx / 8.0f
        var vEdge = 0f
        var hEdge = 0f
        var vMid = 0f
        var hMid = 0f
        val samples = 24

        for (k in 1..7) {
            val x = (crop.leftPx + (k * stepPx).roundToInt()).coerceIn(1, image.width - 2)
            var sumV = 0f
            for (s in 0 until samples) {
                val y = (crop.topPx + ((s + 0.5f) / samples) * crop.sidePx).toInt().coerceIn(0, image.height - 1)
                val rowOff = y * image.width
                sumV += maxChannelDiff(image.argb[rowOff + x + 1], image.argb[rowOff + x - 1]).coerceAtMost(36f)
            }
            vEdge += sumV / samples

            val y = (crop.topPx + (k * stepPx).roundToInt()).coerceIn(1, image.height - 2)
            var sumH = 0f
            for (s in 0 until samples) {
                val sx = (crop.leftPx + ((s + 0.5f) / samples) * crop.sidePx).toInt().coerceIn(0, image.width - 1)
                sumH += maxChannelDiff(image.argb[(y + 1) * image.width + sx], image.argb[(y - 1) * image.width + sx]).coerceAtMost(36f)
            }
            hEdge += sumH / samples
        }

        // Sample mid-tile horizontal/vertical background noise along empty edge bands (avoiding center piece bodies)
        for (c in 0..7) {
            val xm = (crop.leftPx + ((c + 0.14f) * stepPx).roundToInt()).coerceIn(1, image.width - 2)
            var sumMv = 0f
            for (r in 0..7) {
                val y = (crop.topPx + ((r + 0.5f) * stepPx).roundToInt()).coerceIn(0, image.height - 1)
                val rowOff = y * image.width
                sumMv += maxChannelDiff(image.argb[rowOff + xm + 1], image.argb[rowOff + xm - 1]).coerceAtMost(36f)
            }
            vMid += sumMv / 8f

            val ym = (crop.topPx + ((c + 0.10f) * stepPx).roundToInt()).coerceIn(1, image.height - 2)
            var sumMh = 0f
            for (r in 0..7) {
                val x = (crop.leftPx + ((r + 0.5f) * stepPx).roundToInt()).coerceIn(0, image.width - 1)
                sumMh += maxChannelDiff(image.argb[(ym + 1) * image.width + x], image.argb[(ym - 1) * image.width + x]).coerceAtMost(36f)
            }
            hMid += sumMh / 8f
        }

        val vc = (vEdge / 7f - 0.45f * (vMid / 8f)).coerceAtLeast(0f)
        val hc = (hEdge / 7f - 0.45f * (hMid / 8f)).coerceAtLeast(0f)
        return sqrt(vc * hc) + 0.12f * (vEdge + hEdge) / 14f
    }

    private fun gridLineScore(
        w: Int,
        prefColDx: FloatArray,
        prefRowDy: FloatArray,
        left: Int,
        top: Int,
        side: Int
    ): Float {
        val h = prefColDx.size / w
        val right = (left + side - 1).coerceAtMost(w - 1)
        val bottom = (top + side - 1).coerceAtMost(h - 1)
        val norm = max(side.toFloat(), 1f)

        var vSum = 0f
        var hSum = 0f
        var vMidSum = 0f
        var hMidSum = 0f

        for (k in 1..7) {
            val x = (left + (k * side) / 8f).roundToInt().coerceIn(0, w - 1)
            vSum += maxLineCol(prefColDx, w, x, top, bottom, halfWin = 2) / norm

            val y = (top + (k * side) / 8f).roundToInt().coerceIn(0, h - 1)
            hSum += maxLineRow(prefRowDy, w, h, y, left, right, halfWin = 2) / norm
        }

        // Mid-square interiors should have much lower step gradient than tile borders
        for (k in 0..7) {
            val xm = (left + ((k + 0.5f) * side) / 8f).roundToInt().coerceIn(0, w - 1)
            vMidSum += maxLineCol(prefColDx, w, xm, top, bottom, halfWin = 0) / norm

            val ym = (top + ((k + 0.5f) * side) / 8f).roundToInt().coerceIn(0, h - 1)
            hMidSum += maxLineRow(prefRowDy, w, h, ym, left, right, halfWin = 0) / norm
        }

        val vMean = vSum / 7f
        val hMean = hSum / 7f
        val vContrast = (vMean - 0.52f * (vMidSum / 8f)).coerceAtLeast(0f)
        val hContrast = (hMean - 0.52f * (hMidSum / 8f)).coerceAtLeast(0f)

        val outerV = min(
            maxLineCol(prefColDx, w, left, top, bottom),
            maxLineCol(prefColDx, w, right, top, bottom)
        ) / norm
        val outerH = min(
            maxLineRow(prefRowDy, w, h, top, left, right),
            maxLineRow(prefRowDy, w, h, bottom, left, right)
        ) / norm

        return sqrt(vContrast * hContrast) + 0.16f * min(vMean, hMean) + 0.10f * min(outerV, outerH)
    }

    private fun maxLineCol(
        prefColDx: FloatArray,
        w: Int,
        x: Int,
        top: Int,
        bottom: Int,
        halfWin: Int = 1
    ): Float {
        val x0 = (x - halfWin).coerceAtLeast(0)
        val x1 = (x + halfWin).coerceAtMost(w - 1)
        var best = 0f
        for (xx in x0..x1) {
            val topVal = if (top > 0) prefColDx[(top - 1) * w + xx] else 0f
            val v = prefColDx[bottom * w + xx] - topVal
            if (v > best) best = v
        }
        return best
    }

    private fun maxLineRow(
        prefRowDy: FloatArray,
        w: Int,
        h: Int,
        y: Int,
        left: Int,
        right: Int,
        halfWin: Int = 1
    ): Float {
        val y0 = (y - halfWin).coerceAtLeast(0)
        val y1 = (y + halfWin).coerceAtMost(h - 1)
        var best = 0f
        for (yy in y0..y1) {
            val rowOff = yy * w
            val leftVal = if (left > 0) prefRowDy[rowOff + left - 1] else 0f
            val v = prefRowDy[rowOff + right] - leftVal
            if (v > best) best = v
        }
        return best
    }

    private data class CheckerEval(
        val interColorDist: Float,
        val consistentTiles: Int,
        val consistentBorderTiles: Int,
        val alternationRatio: Float,
        val lightRgb: Int,
        val darkRgb: Int
    )

    private fun evaluateCheckerboard(
        image: PixelImage,
        left: Int,
        top: Int,
        side: Int
    ): CheckerEval {
        val tileSide = side / 8f
        val tileColors = IntArray(64)
        val evenColors = ArrayList<Int>(32)
        val oddColors = ArrayList<Int>(32)

        for (r in 0..7) {
            for (c in 0..7) {
                val tx = left + c * tileSide
                val ty = top + r * tileSide
                // Sample 6 unobstructed border-margin points clear of center pieces & corner labels
                val samples = intArrayOf(
                    image.pixelAt((tx + tileSide * 0.08f).roundToInt(), (ty + tileSide * 0.44f).roundToInt()),
                    image.pixelAt((tx + tileSide * 0.08f).roundToInt(), (ty + tileSide * 0.70f).roundToInt()),
                    image.pixelAt((tx + tileSide * 0.92f).roundToInt(), (ty + tileSide * 0.44f).roundToInt()),
                    image.pixelAt((tx + tileSide * 0.92f).roundToInt(), (ty + tileSide * 0.70f).roundToInt()),
                    image.pixelAt((tx + tileSide * 0.34f).roundToInt(), (ty + tileSide * 0.06f).roundToInt()),
                    image.pixelAt((tx + tileSide * 0.68f).roundToInt(), (ty + tileSide * 0.06f).roundToInt())
                )
                val tileBg = medianRgb(samples)
                val idx = r * 8 + c
                tileColors[idx] = tileBg
                if (((r + c) and 1) == 0) evenColors += tileBg else oddColors += tileBg
            }
        }

        val evenMed = medianRgb(evenColors.toIntArray())
        val oddMed = medianRgb(oddColors.toIntArray())
        val dist = PixelImage.colorDistance(evenMed, oddMed)
        val evenIsLighter = PixelImage.rgbLuma(evenMed) >= PixelImage.rgbLuma(oddMed)

        var consistent = 0
        var consistentBorder = 0
        for (r in 0..7) {
            for (c in 0..7) {
                val idx = r * 8 + c
                val expected = if (((r + c) and 1) == 0) evenMed else oddMed
                if (PixelImage.colorDistance(tileColors[idx], expected) <= 42f) {
                    consistent++
                    if (r == 0 || r == 7 || c == 0 || c == 7) {
                        consistentBorder++
                    }
                }
            }
        }

        // Local checkerboard alternation check (all 112 orthogonal neighbor pairs)
        var alternatingPairs = 0
        val totalPairs = 112
        for (r in 0..7) {
            for (c in 0..7) {
                val idx = r * 8 + c
                val l1 = PixelImage.rgbLuma(tileColors[idx])
                val isEven = ((r + c) and 1) == 0
                if (c < 7) {
                    val cNext = tileColors[idx + 1]
                    val l2 = PixelImage.rgbLuma(cNext)
                    val pairDist = PixelImage.colorDistance(tileColors[idx], cNext)
                    val expectedDiff = if (isEven == evenIsLighter) (l1 > l2 + 3f) else (l2 > l1 + 3f)
                    if (pairDist >= 7f && (expectedDiff || pairDist >= 16f)) {
                        alternatingPairs++
                    }
                }
                if (r < 7) {
                    val cDown = tileColors[idx + 8]
                    val l2 = PixelImage.rgbLuma(cDown)
                    val pairDist = PixelImage.colorDistance(tileColors[idx], cDown)
                    val expectedDiff = if (isEven == evenIsLighter) (l1 > l2 + 3f) else (l2 > l1 + 3f)
                    if (pairDist >= 7f && (expectedDiff || pairDist >= 16f)) {
                        alternatingPairs++
                    }
                }
            }
        }

        val (light, dark) = if (evenIsLighter) evenMed to oddMed else oddMed to evenMed
        return CheckerEval(
            interColorDist = dist,
            consistentTiles = consistent,
            consistentBorderTiles = consistentBorder,
            alternationRatio = alternatingPairs.toFloat() / totalPairs.toFloat(),
            lightRgb = light,
            darkRgb = dark
        )
    }

    internal fun medianRgb(colors: IntArray): Int {
        if (colors.isEmpty()) return 0xFF808080.toInt()
        val n = colors.size
        val rs = IntArray(n)
        val gs = IntArray(n)
        val bs = IntArray(n)
        for (i in 0 until n) {
            rs[i] = (colors[i] ushr 16) and 0xFF
            gs[i] = (colors[i] ushr 8) and 0xFF
            bs[i] = colors[i] and 0xFF
        }
        rs.sort()
        gs.sort()
        bs.sort()
        val mid = n / 2
        return (0xFF shl 24) or (rs[mid] shl 16) or (gs[mid] shl 8) or bs[mid]
    }

    private fun maxChannelDiff(c1: Int, c2: Int): Float {
        val dr = abs(((c1 ushr 16) and 0xFF) - ((c2 ushr 16) and 0xFF))
        val dg = abs(((c1 ushr 8) and 0xFF) - ((c2 ushr 8) and 0xFF))
        val db = abs((c1 and 0xFF) - (c2 and 0xFF))
        return max(dr, max(dg, db)).toFloat()
    }
}
