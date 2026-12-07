package com.offlinechess.review.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.util.LruCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.offlinechess.review.chess.Piece
import com.offlinechess.review.chess.PieceColor
import com.offlinechess.review.chess.PieceType
import com.offlinechess.review.ui.render.AndroidRenderSurface
import com.offlinechess.review.ui.render.PieceArtwork
import kotlin.math.roundToInt

/**
 * High-craft chess piece renderer backed by [PieceArtwork] with high-DPI bitmap caching.
 *
 * Pieces are rasterized once per (PieceSet, Piece, resolution bucket) without contact shadow
 * so the board can project dynamic physics-driven cast shadows underneath lifted, sliding,
 * or bouncing pieces at locked 60–120fps.
 */
object ChessPieceRenderer {

    private data class PieceKey(
        val set: PieceSet,
        val color: PieceColor,
        val type: PieceType,
        val sizePx: Int
    )

    private val bitmapCache = object : LruCache<PieceKey, ImageBitmap>(72) {}

    private fun bucketPx(squareSize: Float): Int = when {
        squareSize <= 56f -> 64
        squareSize <= 112f -> 128
        squareSize <= 176f -> 192
        else -> 256
    }

    fun getPieceBitmap(piece: Piece, pieceSet: PieceSet, sizePx: Int): ImageBitmap {
        val key = PieceKey(pieceSet, piece.color, piece.type, sizePx)
        synchronized(bitmapCache) {
            bitmapCache.get(key)?.let { return it }
        }
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val surface = AndroidRenderSurface(canvas)
        val s = sizePx / 100f
        surface.scale(s, s)
        PieceArtwork.drawPiece(
            s = surface,
            set = pieceSet,
            color = piece.color,
            type = piece.type,
            drawContactShadow = false
        )
        val img = bmp.asImageBitmap()
        synchronized(bitmapCache) {
            bitmapCache.put(key, img)
        }
        return img
    }

    /**
     * Draws a chess piece with full physics transform support:
     * - Detached directional cast shadow driven by [elevationFraction] (0 = seated, 1 = lifted)
     * - Non-uniform [scaleX] / [scaleY] anchored at the piece base for organic drop squash-and-stretch
     * - Subtle [rotationDeg] banking during drag velocity or capture recoil
     * - [verticalLiftPx] for parabolic jump arcs without moving the ground shadow
     */
    fun DrawScope.drawPiece(
        piece: Piece,
        topLeft: Offset,
        squareSize: Float,
        alpha: Float = 1f,
        scale: Float = 1f,
        elevationFraction: Float = 0f,
        pieceSet: PieceSet = PieceSet.DEFAULT,
        scaleX: Float = 1f,
        scaleY: Float = 1f,
        rotationDeg: Float = 0f,
        verticalLiftPx: Float = 0f,
        drawShadow: Boolean = true
    ) {
        if (squareSize <= 0.5f || alpha <= 0.005f) return

        val lift = elevationFraction.coerceIn(0f, 1.5f)
        val clampedAlpha = alpha.coerceIn(0f, 1f)

        // 1. Dynamic grounded cast shadow (stays anchored on the board while piece arcs upward)
        if (drawShadow && squareSize >= 20f) {
            val baseRx = when (piece.type) {
                PieceType.PAWN -> 0.275f
                PieceType.ROOK -> 0.305f
                PieceType.KNIGHT -> 0.315f
                PieceType.BISHOP -> 0.305f
                PieceType.QUEEN -> 0.325f
                PieceType.KING -> 0.335f
            } * squareSize * scale

            val shadowCx = topLeft.x + squareSize * 0.51f + squareSize * lift * 0.075f
            val shadowCy = topLeft.y + squareSize * 0.895f + squareSize * lift * 0.065f
            val rx = baseRx * (1f + lift * 0.16f) * scaleX
            val ry = squareSize * (0.056f + lift * 0.028f) * scale
            val coreAlpha = ((if (pieceSet == PieceSet.NEO) 0.24f else 0.38f) - lift * 0.11f)
                .coerceIn(0.11f, 0.40f) * clampedAlpha

            // Soft feathered ambient shadow oval
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = coreAlpha),
                        Color.Black.copy(alpha = coreAlpha * 0.42f),
                        Color.Transparent
                    ),
                    center = Offset(shadowCx, shadowCy),
                    radius = rx.coerceAtLeast(1f)
                ),
                topLeft = Offset(shadowCx - rx, shadowCy - ry),
                size = Size(rx * 2f, ry * 2f)
            )

            // Tight dark contact occlusion right under the pedestal when seated
            if (lift < 0.35f) {
                val seatFactor = (1f - lift / 0.35f)
                val tightRx = baseRx * 0.86f * scaleX
                val tightRy = squareSize * 0.028f * scale
                drawOval(
                    color = Color.Black.copy(alpha = 0.28f * seatFactor * clampedAlpha),
                    topLeft = Offset(
                        topLeft.x + squareSize * 0.50f - tightRx,
                        topLeft.y + squareSize * 0.885f - tightRy
                    ),
                    size = Size(tightRx * 2f, tightRy * 2f)
                )
            }
        }

        // 2. Cached high-DPI piece sprite with physics transforms anchored at pedestal base
        val bucket = bucketPx(squareSize * scale * maxOf(scaleX, scaleY))
        val bmp = getPieceBitmap(piece, pieceSet, bucket)

        val basePivot = Offset(
            x = topLeft.x + squareSize * 0.50f,
            y = topLeft.y + squareSize * 0.89f
        )
        val totalScaleX = scale * scaleX
        val totalScaleY = scale * scaleY
        val dstW = squareSize.roundToInt().coerceAtLeast(1)
        val dstH = squareSize.roundToInt().coerceAtLeast(1)

        withTransform({
            if (verticalLiftPx != 0f) {
                translate(left = 0f, top = -verticalLiftPx)
            }
            if (rotationDeg != 0f) {
                rotate(degrees = rotationDeg, pivot = basePivot)
            }
            if (totalScaleX != 1f || totalScaleY != 1f) {
                scale(
                    scaleX = totalScaleX,
                    scaleY = totalScaleY,
                    pivot = basePivot
                )
            }
        }) {
            drawImage(
                image = bmp,
                dstOffset = IntOffset(topLeft.x.roundToInt(), topLeft.y.roundToInt()),
                dstSize = IntSize(dstW, dstH),
                alpha = clampedAlpha,
                filterQuality = FilterQuality.High
            )
        }
    }
}
