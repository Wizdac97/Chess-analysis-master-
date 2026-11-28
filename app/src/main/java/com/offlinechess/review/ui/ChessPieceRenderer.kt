package com.offlinechess.review.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import com.offlinechess.review.chess.Piece
import com.offlinechess.review.chess.PieceColor
import com.offlinechess.review.chess.PieceType

/**
 * Vector Canvas renderer for crisp Staunton-inspired chess pieces across any screen density,
 * avoiding inconsistent system Unicode glyph rendering.
 */
object ChessPieceRenderer {

    private val WhiteFill = Color(0xFFFFFDF7)
    private val WhiteStroke = Color(0xFF1A1816)
    private val BlackFill = Color(0xFF22201E)
    private val BlackStroke = Color(0xFF0E0D0C)
    private val BlackDetail = Color(0xFFDDD7CB)
    private val PieceShadow = Color(0x40000000)

    fun DrawScope.drawPiece(piece: Piece, topLeft: Offset, squareSize: Float, alpha: Float = 1f) {
        val fill = (if (piece.color == PieceColor.WHITE) WhiteFill else BlackFill).copy(alpha = alpha)
        val strokeColor = (if (piece.color == PieceColor.WHITE) WhiteStroke else BlackStroke).copy(alpha = alpha)
        val detailColor = (if (piece.color == PieceColor.WHITE) WhiteStroke else BlackDetail).copy(alpha = alpha)
        val shadowOffset = Offset(squareSize * 0.022f, squareSize * 0.036f)
        val shadowTl = topLeft + shadowOffset
        val shadowFill = PieceShadow.copy(alpha = 0.28f * alpha)
        val stroke = Stroke(width = squareSize * 0.040f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val thinStroke = Stroke(width = squareSize * 0.028f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val noStroke = Stroke(width = 0.0f)

        // Subtle soft ground shadow so pieces lift cleanly off any board square
        when (piece.type) {
            PieceType.PAWN -> drawPawn(shadowTl, squareSize, shadowFill, Color.Transparent, Color.Transparent, noStroke)
            PieceType.ROOK -> drawRook(shadowTl, squareSize, shadowFill, Color.Transparent, Color.Transparent, noStroke, noStroke)
            PieceType.KNIGHT -> drawKnight(shadowTl, squareSize, shadowFill, Color.Transparent, Color.Transparent, noStroke, noStroke)
            PieceType.BISHOP -> drawBishop(shadowTl, squareSize, shadowFill, Color.Transparent, Color.Transparent, noStroke, noStroke)
            PieceType.QUEEN -> drawQueen(shadowTl, squareSize, shadowFill, Color.Transparent, Color.Transparent, noStroke, noStroke)
            PieceType.KING -> drawKing(shadowTl, squareSize, shadowFill, Color.Transparent, Color.Transparent, noStroke, noStroke)
        }

        when (piece.type) {
            PieceType.PAWN -> drawPawn(topLeft, squareSize, fill, strokeColor, detailColor, stroke)
            PieceType.ROOK -> drawRook(topLeft, squareSize, fill, strokeColor, detailColor, stroke, thinStroke)
            PieceType.KNIGHT -> drawKnight(topLeft, squareSize, fill, strokeColor, detailColor, stroke, thinStroke)
            PieceType.BISHOP -> drawBishop(topLeft, squareSize, fill, strokeColor, detailColor, stroke, thinStroke)
            PieceType.QUEEN -> drawQueen(topLeft, squareSize, fill, strokeColor, detailColor, stroke, thinStroke)
            PieceType.KING -> drawKing(topLeft, squareSize, fill, strokeColor, detailColor, stroke, thinStroke)
        }
    }

    private fun DrawScope.drawPawn(
        tl: Offset,
        s: Float,
        fill: Color,
        strokeColor: Color,
        detailColor: Color,
        stroke: Stroke
    ) {
        val headCenter = Offset(tl.x + s * 0.50f, tl.y + s * 0.30f)
        val headR = s * 0.135f

        val body = Path().apply {
            moveTo(tl.x + s * 0.36f, tl.y + s * 0.44f)
            lineTo(tl.x + s * 0.64f, tl.y + s * 0.44f)
            cubicTo(
                tl.x + s * 0.60f, tl.y + s * 0.56f,
                tl.x + s * 0.68f, tl.y + s * 0.72f,
                tl.x + s * 0.75f, tl.y + s * 0.78f
            )
            lineTo(tl.x + s * 0.77f, tl.y + s * 0.87f)
            lineTo(tl.x + s * 0.23f, tl.y + s * 0.87f)
            lineTo(tl.x + s * 0.25f, tl.y + s * 0.78f)
            cubicTo(
                tl.x + s * 0.32f, tl.y + s * 0.72f,
                tl.x + s * 0.40f, tl.y + s * 0.56f,
                tl.x + s * 0.36f, tl.y + s * 0.44f
            )
            close()
        }
        drawPath(body, color = fill, style = Fill)
        drawPath(body, color = strokeColor, style = stroke)

        drawCircle(color = fill, radius = headR, center = headCenter, style = Fill)
        drawCircle(color = strokeColor, radius = headR, center = headCenter, style = stroke)
        drawLine(
            color = detailColor,
            start = Offset(tl.x + s * 0.30f, tl.y + s * 0.79f),
            end = Offset(tl.x + s * 0.70f, tl.y + s * 0.79f),
            strokeWidth = s * 0.03f
        )
    }

    private fun DrawScope.drawRook(
        tl: Offset,
        s: Float,
        fill: Color,
        strokeColor: Color,
        detailColor: Color,
        stroke: Stroke,
        thinStroke: Stroke
    ) {
        val rook = Path().apply {
            moveTo(tl.x + s * 0.27f, tl.y + s * 0.20f)
            lineTo(tl.x + s * 0.37f, tl.y + s * 0.20f)
            lineTo(tl.x + s * 0.37f, tl.y + s * 0.28f)
            lineTo(tl.x + s * 0.45f, tl.y + s * 0.28f)
            lineTo(tl.x + s * 0.45f, tl.y + s * 0.20f)
            lineTo(tl.x + s * 0.55f, tl.y + s * 0.20f)
            lineTo(tl.x + s * 0.55f, tl.y + s * 0.28f)
            lineTo(tl.x + s * 0.63f, tl.y + s * 0.28f)
            lineTo(tl.x + s * 0.63f, tl.y + s * 0.20f)
            lineTo(tl.x + s * 0.73f, tl.y + s * 0.20f)
            lineTo(tl.x + s * 0.73f, tl.y + s * 0.36f)
            lineTo(tl.x + s * 0.66f, tl.y + s * 0.42f)
            lineTo(tl.x + s * 0.68f, tl.y + s * 0.74f)
            lineTo(tl.x + s * 0.76f, tl.y + s * 0.79f)
            lineTo(tl.x + s * 0.76f, tl.y + s * 0.87f)
            lineTo(tl.x + s * 0.24f, tl.y + s * 0.87f)
            lineTo(tl.x + s * 0.24f, tl.y + s * 0.79f)
            lineTo(tl.x + s * 0.32f, tl.y + s * 0.74f)
            lineTo(tl.x + s * 0.34f, tl.y + s * 0.42f)
            lineTo(tl.x + s * 0.27f, tl.y + s * 0.36f)
            close()
        }
        drawPath(rook, color = fill, style = Fill)
        drawPath(rook, color = strokeColor, style = stroke)
        drawLine(
            color = detailColor,
            start = Offset(tl.x + s * 0.34f, tl.y + s * 0.42f),
            end = Offset(tl.x + s * 0.66f, tl.y + s * 0.42f),
            strokeWidth = thinStroke.width
        )
        drawLine(
            color = detailColor,
            start = Offset(tl.x + s * 0.32f, tl.y + s * 0.74f),
            end = Offset(tl.x + s * 0.68f, tl.y + s * 0.74f),
            strokeWidth = thinStroke.width
        )
    }

    private fun DrawScope.drawKnight(
        tl: Offset,
        s: Float,
        fill: Color,
        strokeColor: Color,
        detailColor: Color,
        stroke: Stroke,
        thinStroke: Stroke
    ) {
        val knight = Path().apply {
            moveTo(tl.x + s * 0.24f, tl.y + s * 0.87f)
            lineTo(tl.x + s * 0.76f, tl.y + s * 0.87f)
            lineTo(tl.x + s * 0.74f, tl.y + s * 0.77f)
            cubicTo(
                tl.x + s * 0.77f, tl.y + s * 0.48f,
                tl.x + s * 0.68f, tl.y + s * 0.26f,
                tl.x + s * 0.50f, tl.y + s * 0.22f
            )
            lineTo(tl.x + s * 0.46f, tl.y + s * 0.14f)
            lineTo(tl.x + s * 0.40f, tl.y + s * 0.22f)
            lineTo(tl.x + s * 0.23f, tl.y + s * 0.38f)
            lineTo(tl.x + s * 0.25f, tl.y + s * 0.48f)
            lineTo(tl.x + s * 0.36f, tl.y + s * 0.49f)
            lineTo(tl.x + s * 0.49f, tl.y + s * 0.43f)
            cubicTo(
                tl.x + s * 0.43f, tl.y + s * 0.55f,
                tl.x + s * 0.30f, tl.y + s * 0.63f,
                tl.x + s * 0.27f, tl.y + s * 0.77f
            )
            close()
        }
        drawPath(knight, color = fill, style = Fill)
        drawPath(knight, color = strokeColor, style = stroke)
        // Eye + base line
        drawCircle(
            color = detailColor,
            radius = s * 0.025f,
            center = Offset(tl.x + s * 0.38f, tl.y + s * 0.34f)
        )
        drawLine(
            color = detailColor,
            start = Offset(tl.x + s * 0.27f, tl.y + s * 0.77f),
            end = Offset(tl.x + s * 0.74f, tl.y + s * 0.77f),
            strokeWidth = thinStroke.width
        )
    }

    private fun DrawScope.drawBishop(
        tl: Offset,
        s: Float,
        fill: Color,
        strokeColor: Color,
        detailColor: Color,
        stroke: Stroke,
        thinStroke: Stroke
    ) {
        val finial = Offset(tl.x + s * 0.50f, tl.y + s * 0.17f)
        val body = Path().apply {
            moveTo(tl.x + s * 0.50f, tl.y + s * 0.22f)
            cubicTo(
                tl.x + s * 0.69f, tl.y + s * 0.33f,
                tl.x + s * 0.68f, tl.y + s * 0.54f,
                tl.x + s * 0.60f, tl.y + s * 0.66f
            )
            lineTo(tl.x + s * 0.68f, tl.y + s * 0.77f)
            lineTo(tl.x + s * 0.76f, tl.y + s * 0.87f)
            lineTo(tl.x + s * 0.24f, tl.y + s * 0.87f)
            lineTo(tl.x + s * 0.32f, tl.y + s * 0.77f)
            lineTo(tl.x + s * 0.40f, tl.y + s * 0.66f)
            cubicTo(
                tl.x + s * 0.32f, tl.y + s * 0.54f,
                tl.x + s * 0.31f, tl.y + s * 0.33f,
                tl.x + s * 0.50f, tl.y + s * 0.22f
            )
            close()
        }
        drawPath(body, color = fill, style = Fill)
        drawPath(body, color = strokeColor, style = stroke)
        drawCircle(color = fill, radius = s * 0.055f, center = finial, style = Fill)
        drawCircle(color = strokeColor, radius = s * 0.055f, center = finial, style = stroke)

        // Mitre slash + collar
        drawLine(
            color = detailColor,
            start = Offset(tl.x + s * 0.43f, tl.y + s * 0.39f),
            end = Offset(tl.x + s * 0.57f, tl.y + s * 0.51f),
            strokeWidth = thinStroke.width
        )
        drawLine(
            color = detailColor,
            start = Offset(tl.x + s * 0.37f, tl.y + s * 0.72f),
            end = Offset(tl.x + s * 0.63f, tl.y + s * 0.72f),
            strokeWidth = thinStroke.width
        )
    }

    private fun DrawScope.drawQueen(
        tl: Offset,
        s: Float,
        fill: Color,
        strokeColor: Color,
        detailColor: Color,
        stroke: Stroke,
        thinStroke: Stroke
    ) {
        val crown = Path().apply {
            moveTo(tl.x + s * 0.27f, tl.y + s * 0.76f)
            lineTo(tl.x + s * 0.18f, tl.y + s * 0.34f)
            lineTo(tl.x + s * 0.35f, tl.y + s * 0.54f)
            lineTo(tl.x + s * 0.36f, tl.y + s * 0.24f)
            lineTo(tl.x + s * 0.46f, tl.y + s * 0.50f)
            lineTo(tl.x + s * 0.50f, tl.y + s * 0.20f)
            lineTo(tl.x + s * 0.54f, tl.y + s * 0.50f)
            lineTo(tl.x + s * 0.64f, tl.y + s * 0.24f)
            lineTo(tl.x + s * 0.65f, tl.y + s * 0.54f)
            lineTo(tl.x + s * 0.82f, tl.y + s * 0.34f)
            lineTo(tl.x + s * 0.73f, tl.y + s * 0.76f)
            lineTo(tl.x + s * 0.76f, tl.y + s * 0.87f)
            lineTo(tl.x + s * 0.24f, tl.y + s * 0.87f)
            close()
        }
        drawPath(crown, color = fill, style = Fill)
        drawPath(crown, color = strokeColor, style = stroke)

        val tips = listOf(
            Offset(tl.x + s * 0.18f, tl.y + s * 0.31f),
            Offset(tl.x + s * 0.36f, tl.y + s * 0.21f),
            Offset(tl.x + s * 0.50f, tl.y + s * 0.17f),
            Offset(tl.x + s * 0.64f, tl.y + s * 0.21f),
            Offset(tl.x + s * 0.82f, tl.y + s * 0.31f)
        )
        for (tip in tips) {
            drawCircle(color = fill, radius = s * 0.042f, center = tip, style = Fill)
            drawCircle(color = strokeColor, radius = s * 0.042f, center = tip, style = thinStroke)
        }
        drawLine(
            color = detailColor,
            start = Offset(tl.x + s * 0.28f, tl.y + s * 0.77f),
            end = Offset(tl.x + s * 0.72f, tl.y + s * 0.77f),
            strokeWidth = thinStroke.width
        )
    }

    private fun DrawScope.drawKing(
        tl: Offset,
        s: Float,
        fill: Color,
        strokeColor: Color,
        detailColor: Color,
        stroke: Stroke,
        thinStroke: Stroke
    ) {
        // Cross finial
        drawLine(
            color = strokeColor,
            start = Offset(tl.x + s * 0.50f, tl.y + s * 0.12f),
            end = Offset(tl.x + s * 0.50f, tl.y + s * 0.30f),
            strokeWidth = s * 0.055f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = strokeColor,
            start = Offset(tl.x + s * 0.42f, tl.y + s * 0.19f),
            end = Offset(tl.x + s * 0.58f, tl.y + s * 0.19f),
            strokeWidth = s * 0.055f,
            cap = StrokeCap.Round
        )

        val body = Path().apply {
            moveTo(tl.x + s * 0.50f, tl.y + s * 0.30f)
            cubicTo(
                tl.x + s * 0.64f, tl.y + s * 0.28f,
                tl.x + s * 0.82f, tl.y + s * 0.40f,
                tl.x + s * 0.72f, tl.y + s * 0.69f
            )
            lineTo(tl.x + s * 0.75f, tl.y + s * 0.78f)
            lineTo(tl.x + s * 0.76f, tl.y + s * 0.87f)
            lineTo(tl.x + s * 0.24f, tl.y + s * 0.87f)
            lineTo(tl.x + s * 0.25f, tl.y + s * 0.78f)
            lineTo(tl.x + s * 0.28f, tl.y + s * 0.69f)
            cubicTo(
                tl.x + s * 0.18f, tl.y + s * 0.40f,
                tl.x + s * 0.36f, tl.y + s * 0.28f,
                tl.x + s * 0.50f, tl.y + s * 0.30f
            )
            close()
        }
        drawPath(body, color = fill, style = Fill)
        drawPath(body, color = strokeColor, style = stroke)
        drawLine(
            color = detailColor,
            start = Offset(tl.x + s * 0.50f, tl.y + s * 0.32f),
            end = Offset(tl.x + s * 0.50f, tl.y + s * 0.68f),
            strokeWidth = thinStroke.width
        )
        drawLine(
            color = detailColor,
            start = Offset(tl.x + s * 0.29f, tl.y + s * 0.76f),
            end = Offset(tl.x + s * 0.71f, tl.y + s * 0.76f),
            strokeWidth = thinStroke.width
        )
    }
}
