package com.offlinechess.review.vision

import com.offlinechess.review.chess.Piece
import com.offlinechess.review.chess.PieceColor
import com.offlinechess.review.chess.Square
import kotlin.math.roundToInt

/**
 * Platform-independent ARGB image representation so computer-vision pipelines
 * execute identically on Android Bitmaps and headless JVM unit tests.
 */
class PixelImage(
    val width: Int,
    val height: Int,
    val argb: IntArray
) {
    init {
        require(width > 0 && height > 0) { "PixelImage dimensions must be positive: ${width}x$height" }
        require(argb.size >= width * height) { "ARGB buffer smaller than ${width}x$height" }
    }

    fun pixelAt(x: Int, y: Int): Int {
        val cx = x.coerceIn(0, width - 1)
        val cy = y.coerceIn(0, height - 1)
        return argb[cy * width + cx]
    }

    fun lumaAt(x: Int, y: Int): Float = rgbLuma(pixelAt(x, y))

    fun scaledToMaxDimension(maxDim: Int): PixelImage {
        val currentMax = maxOf(width, height)
        if (currentMax <= maxDim) return this
        val scale = maxDim.toFloat() / currentMax.toFloat()
        val dstW = (width * scale).roundToInt().coerceAtLeast(1)
        val dstH = (height * scale).roundToInt().coerceAtLeast(1)
        return resampleBilinear(dstW, dstH)
    }

    fun resampleBilinear(dstW: Int, dstH: Int): PixelImage {
        val out = IntArray(dstW * dstH)
        val scaleX = width.toFloat() / dstW.toFloat()
        val scaleY = height.toFloat() / dstH.toFloat()
        for (dy in 0 until dstH) {
            val sy = ((dy + 0.5f) * scaleY - 0.5f).coerceIn(0f, (height - 1).toFloat())
            val y0 = sy.toInt()
            val y1 = (y0 + 1).coerceAtMost(height - 1)
            val fy = sy - y0
            val row0 = y0 * width
            val row1 = y1 * width
            for (dx in 0 until dstW) {
                val sx = ((dx + 0.5f) * scaleX - 0.5f).coerceIn(0f, (width - 1).toFloat())
                val x0 = sx.toInt()
                val x1 = (x0 + 1).coerceAtMost(width - 1)
                val fx = sx - x0

                val p00 = argb[row0 + x0]
                val p10 = argb[row0 + x1]
                val p01 = argb[row1 + x0]
                val p11 = argb[row1 + x1]

                val r = bilerp((p00 ushr 16) and 0xFF, (p10 ushr 16) and 0xFF, (p01 ushr 16) and 0xFF, (p11 ushr 16) and 0xFF, fx, fy)
                val g = bilerp((p00 ushr 8) and 0xFF, (p10 ushr 8) and 0xFF, (p01 ushr 8) and 0xFF, (p11 ushr 8) and 0xFF, fx, fy)
                val b = bilerp(p00 and 0xFF, p10 and 0xFF, p01 and 0xFF, p11 and 0xFF, fx, fy)
                out[dy * dstW + dx] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        return PixelImage(dstW, dstH, out)
    }

    private fun bilerp(c00: Int, c10: Int, c01: Int, c11: Int, fx: Float, fy: Float): Int {
        val top = c00 + (c10 - c00) * fx
        val bot = c01 + (c11 - c01) * fx
        return (top + (bot - top) * fy).roundToInt().coerceIn(0, 255)
    }

    companion object {
        fun rgbLuma(color: Int): Float {
            val r = (color ushr 16) and 0xFF
            val g = (color ushr 8) and 0xFF
            val b = color and 0xFF
            return 0.299f * r + 0.587f * g + 0.114f * b
        }

        fun colorDistance(c1: Int, c2: Int): Float {
            val dr = ((c1 ushr 16) and 0xFF) - ((c2 ushr 16) and 0xFF)
            val dg = ((c1 ushr 8) and 0xFF) - ((c2 ushr 8) and 0xFF)
            val db = (c1 and 0xFF) - (c2 and 0xFF)
            return kotlin.math.sqrt((dr * dr + dg * dg + db * db).toFloat())
        }
    }
}

/**
 * Exact 1:1 square crop box in image pixel coordinates.
 */
data class BoardCropRegion(
    val leftPx: Int,
    val topPx: Int,
    val sidePx: Int
) {
    fun clampedTo(imgW: Int, imgH: Int, minSide: Int = 64): BoardCropRegion {
        val maxSide = minOf(imgW, imgH).coerceAtLeast(1)
        val clampedSide = sidePx.coerceIn(minOf(minSide, maxSide), maxSide)
        val maxLeft = (imgW - clampedSide).coerceAtLeast(0)
        val maxTop = (imgH - clampedSide).coerceAtLeast(0)
        return BoardCropRegion(
            leftPx = leftPx.coerceIn(0, maxLeft),
            topPx = topPx.coerceIn(0, maxTop),
            sidePx = clampedSide
        )
    }

    companion object {
        fun centeredDefault(imgW: Int, imgH: Int, fillRatio: Float = 0.92f): BoardCropRegion {
            val minDim = minOf(imgW, imgH)
            val side = (minDim * fillRatio).roundToInt().coerceIn(minOf(64, minDim), minDim)
            val left = ((imgW - side) / 2f).roundToInt()
            val top = ((imgH - side) / 2f).roundToInt()
            return BoardCropRegion(left, top, side).clampedTo(imgW, imgH)
        }
    }
}

data class DetectedBoardRegion(
    val crop: BoardCropRegion,
    val confidence: Float,
    val lightSquareRgb: Int,
    val darkSquareRgb: Int
)

data class RecognizedBoardResult(
    val visualPieces: List<Piece?>,
    val orientationFlipped: Boolean,
    val suggestedSideToMove: PieceColor,
    val highlightVisualIndices: Set<Int>,
    val confidences: FloatArray,
    val meanConfidence: Float
) {
    fun toBoardArray(isFlipped: Boolean = orientationFlipped): Array<Piece?> {
        return visualToBoardArray(visualPieces, isFlipped)
    }

    companion object {
        fun visualToBoardArray(visualPieces: List<Piece?>, isFlipped: Boolean): Array<Piece?> {
            val board = arrayOfNulls<Piece>(64)
            for (row in 0..7) {
                for (col in 0..7) {
                    val piece = visualPieces.getOrNull(row * 8 + col) ?: continue
                    val file = if (isFlipped) 7 - col else col
                    val rank = if (isFlipped) row else 7 - row
                    board[Square.of(file, rank)] = piece
                }
            }
            return board
        }
    }
}

/**
 * Clean abstraction for offline 8x8 chessboard localization and 64-square piece classification.
 */
interface BoardRecognizer {
    fun detectBoard(image: PixelImage): DetectedBoardRegion?

    fun recognizeBoard(
        image: PixelImage,
        cropRegion: BoardCropRegion,
        overrideFlipped: Boolean? = null
    ): RecognizedBoardResult
}
