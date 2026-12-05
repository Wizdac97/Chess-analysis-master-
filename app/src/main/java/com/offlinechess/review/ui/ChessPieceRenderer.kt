package com.offlinechess.review.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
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
 * Vector Canvas renderer for Chess.com Neo-inspired Staunton chess pieces.
 * Proportions occupy 82%–86% of each square with optical centering, multi-tone depth,
 * crisp outlines, and dynamic contact/elevation drop shadows.
 */
object ChessPieceRenderer {

    private val WhiteTop = Color(0xFFFFFFFF)
    private val WhiteBottom = Color(0xFFE7E3D7)
    private val WhiteOutline = Color(0xFF33302C)
    private val WhiteDetail = Color(0xFF45413B)
    private val WhiteBaseShade = Color(0xFFDAD5C6)

    private val BlackTop = Color(0xFF5D5A54)
    private val BlackBottom = Color(0xFF34322E)
    private val BlackOutline = Color(0xFF171614)
    private val BlackDetail = Color(0xFFDAD6CC)
    private val BlackBaseShade = Color(0xFF282623)

    fun DrawScope.drawPiece(
        piece: Piece,
        topLeft: Offset,
        squareSize: Float,
        alpha: Float = 1f,
        scale: Float = 1f,
        elevationFraction: Float = 0f
    ) {
        val scaledSize = squareSize * scale
        val offsetX = topLeft.x - (scaledSize - squareSize) / 2f
        val offsetY = topLeft.y - (scaledSize - squareSize) / 2f
        val tl = Offset(offsetX, offsetY)

        val isWhite = piece.color == PieceColor.WHITE
        val fillBrush = Brush.verticalGradient(
            colors = if (isWhite) {
                listOf(WhiteTop.copy(alpha = alpha), WhiteBottom.copy(alpha = alpha))
            } else {
                listOf(BlackTop.copy(alpha = alpha), BlackBottom.copy(alpha = alpha))
            },
            startY = tl.y + scaledSize * 0.12f,
            endY = tl.y + scaledSize * 0.90f
        )
        val strokeColor = (if (isWhite) WhiteOutline else BlackOutline).copy(alpha = alpha)
        val detailColor = (if (isWhite) WhiteDetail else BlackDetail).copy(alpha = alpha)
        val baseShade = (if (isWhite) WhiteBaseShade else BlackBaseShade).copy(alpha = alpha)
        val stroke = Stroke(width = scaledSize * 0.038f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val thinStroke = Stroke(width = scaledSize * 0.025f, cap = StrokeCap.Round, join = StrokeJoin.Round)

        // Soft contact shadow directly under base (drops slightly lower & wider when lifted)
        val shadowLiftY = scaledSize * elevationFraction * 0.12f
        val shadowWidth = scaledSize * (0.58f + elevationFraction * 0.10f)
        val shadowHeight = scaledSize * (0.09f + elevationFraction * 0.03f)
        drawOval(
            color = Color.Black.copy(alpha = (0.24f - elevationFraction * 0.06f).coerceIn(0.10f, 0.28f) * alpha),
            topLeft = Offset(
                tl.x + (scaledSize - shadowWidth) / 2f,
                tl.y + scaledSize * 0.855f + shadowLiftY
            ),
            size = Size(shadowWidth, shadowHeight)
        )

        when (piece.type) {
            PieceType.PAWN -> drawPawn(tl, scaledSize, fillBrush, baseShade, strokeColor, detailColor, stroke, thinStroke)
            PieceType.ROOK -> drawRook(tl, scaledSize, fillBrush, baseShade, strokeColor, detailColor, stroke, thinStroke)
            PieceType.KNIGHT -> drawKnight(tl, scaledSize, fillBrush, baseShade, strokeColor, detailColor, stroke, thinStroke)
            PieceType.BISHOP -> drawBishop(tl, scaledSize, fillBrush, baseShade, strokeColor, detailColor, stroke, thinStroke)
            PieceType.QUEEN -> drawQueen(tl, scaledSize, fillBrush, baseShade, strokeColor, detailColor, stroke, thinStroke)
            PieceType.KING -> drawKing(tl, scaledSize, fillBrush, baseShade, strokeColor, detailColor, stroke, thinStroke)
        }
    }

    private fun DrawScope.drawPawn(
        tl: Offset,
        s: Float,
        fillBrush: Brush,
        baseShade: Color,
        strokeColor: Color,
        detailColor: Color,
        stroke: Stroke,
        thinStroke: Stroke
    ) {
        // Optically balanced Neo Pawn (~72% height, centered cleanly over base)
        val headCenter = Offset(tl.x + s * 0.50f, tl.y + s * 0.295f)
        val headR = s * 0.125f

        val body = Path().apply {
            moveTo(tl.x + s * 0.37f, tl.y + s * 0.435f)
            lineTo(tl.x + s * 0.63f, tl.y + s * 0.435f)
            cubicTo(
                tl.x + s * 0.585f, tl.y + s * 0.54f,
                tl.x + s * 0.655f, tl.y + s * 0.70f,
                tl.x + s * 0.74f, tl.y + s * 0.775f
            )
            cubicTo(
                tl.x + s * 0.765f, tl.y + s * 0.80f,
                tl.x + s * 0.765f, tl.y + s * 0.855f,
                tl.x + s * 0.745f, tl.y + s * 0.885f
            )
            lineTo(tl.x + s * 0.255f, tl.y + s * 0.885f)
            cubicTo(
                tl.x + s * 0.235f, tl.y + s * 0.855f,
                tl.x + s * 0.235f, tl.y + s * 0.80f,
                tl.x + s * 0.26f, tl.y + s * 0.775f
            )
            cubicTo(
                tl.x + s * 0.345f, tl.y + s * 0.70f,
                tl.x + s * 0.415f, tl.y + s * 0.54f,
                tl.x + s * 0.37f, tl.y + s * 0.435f
            )
            close()
        }
        drawPath(body, brush = fillBrush, style = Fill)

        // Plinth shading band
        drawLine(
            color = baseShade,
            start = Offset(tl.x + s * 0.27f, tl.y + s * 0.845f),
            end = Offset(tl.x + s * 0.73f, tl.y + s * 0.845f),
            strokeWidth = s * 0.045f,
            cap = StrokeCap.Round
        )
        drawPath(body, color = strokeColor, style = stroke)

        // Collar ring
        drawLine(
            color = strokeColor,
            start = Offset(tl.x + s * 0.33f, tl.y + s * 0.435f),
            end = Offset(tl.x + s * 0.67f, tl.y + s * 0.435f),
            strokeWidth = s * 0.042f,
            cap = StrokeCap.Round
        )

        drawCircle(brush = fillBrush, radius = headR, center = headCenter, style = Fill)
        drawCircle(color = strokeColor, radius = headR, center = headCenter, style = stroke)

        drawLine(
            color = detailColor,
            start = Offset(tl.x + s * 0.31f, tl.y + s * 0.79f),
            end = Offset(tl.x + s * 0.69f, tl.y + s * 0.79f),
            strokeWidth = thinStroke.width,
            cap = StrokeCap.Round
        )
    }

    private fun DrawScope.drawRook(
        tl: Offset,
        s: Float,
        fillBrush: Brush,
        baseShade: Color,
        strokeColor: Color,
        detailColor: Color,
        stroke: Stroke,
        thinStroke: Stroke
    ) {
        val rook = Path().apply {
            moveTo(tl.x + s * 0.25f, tl.y + s * 0.16f)
            lineTo(tl.x + s * 0.36f, tl.y + s * 0.16f)
            lineTo(tl.x + s * 0.36f, tl.y + s * 0.25f)
            lineTo(tl.x + s * 0.445f, tl.y + s * 0.25f)
            lineTo(tl.x + s * 0.445f, tl.y + s * 0.16f)
            lineTo(tl.x + s * 0.555f, tl.y + s * 0.16f)
            lineTo(tl.x + s * 0.555f, tl.y + s * 0.25f)
            lineTo(tl.x + s * 0.64f, tl.y + s * 0.25f)
            lineTo(tl.x + s * 0.64f, tl.y + s * 0.16f)
            lineTo(tl.x + s * 0.75f, tl.y + s * 0.16f)
            lineTo(tl.x + s * 0.75f, tl.y + s * 0.34f)
            lineTo(tl.x + s * 0.665f, tl.y + s * 0.405f)
            cubicTo(
                tl.x + s * 0.665f, tl.y + s * 0.55f,
                tl.x + s * 0.68f, tl.y + s * 0.67f,
                tl.x + s * 0.70f, tl.y + s * 0.745f
            )
            lineTo(tl.x + s * 0.775f, tl.y + s * 0.80f)
            lineTo(tl.x + s * 0.775f, tl.y + s * 0.89f)
            lineTo(tl.x + s * 0.225f, tl.y + s * 0.89f)
            lineTo(tl.x + s * 0.225f, tl.y + s * 0.80f)
            lineTo(tl.x + s * 0.30f, tl.y + s * 0.745f)
            cubicTo(
                tl.x + s * 0.32f, tl.y + s * 0.67f,
                tl.x + s * 0.335f, tl.y + s * 0.55f,
                tl.x + s * 0.335f, tl.y + s * 0.405f
            )
            lineTo(tl.x + s * 0.25f, tl.y + s * 0.34f)
            close()
        }
        drawPath(rook, brush = fillBrush, style = Fill)
        drawLine(
            color = baseShade,
            start = Offset(tl.x + s * 0.25f, tl.y + s * 0.855f),
            end = Offset(tl.x + s * 0.75f, tl.y + s * 0.855f),
            strokeWidth = s * 0.045f,
            cap = StrokeCap.Round
        )
        drawPath(rook, color = strokeColor, style = stroke)
        drawLine(
            color = detailColor,
            start = Offset(tl.x + s * 0.34f, tl.y + s * 0.405f),
            end = Offset(tl.x + s * 0.66f, tl.y + s * 0.405f),
            strokeWidth = thinStroke.width,
            cap = StrokeCap.Round
        )
        drawLine(
            color = detailColor,
            start = Offset(tl.x + s * 0.31f, tl.y + s * 0.745f),
            end = Offset(tl.x + s * 0.69f, tl.y + s * 0.745f),
            strokeWidth = thinStroke.width,
            cap = StrokeCap.Round
        )
    }

    private fun DrawScope.drawKnight(
        tl: Offset,
        s: Float,
        fillBrush: Brush,
        baseShade: Color,
        strokeColor: Color,
        detailColor: Color,
        stroke: Stroke,
        thinStroke: Stroke
    ) {
        val knight = Path().apply {
            moveTo(tl.x + s * 0.215f, tl.y + s * 0.89f)
            lineTo(tl.x + s * 0.785f, tl.y + s * 0.89f)
            lineTo(tl.x + s * 0.765f, tl.y + s * 0.79f)
            cubicTo(
                tl.x + s * 0.81f, tl.y + s * 0.47f,
                tl.x + s * 0.71f, tl.y + s * 0.22f,
                tl.x + s * 0.50f, tl.y + s * 0.19f
            )
            // Distinct Neo ear & forehead transition
            lineTo(tl.x + s * 0.46f, tl.y + s * 0.105f)
            lineTo(tl.x + s * 0.39f, tl.y + s * 0.195f)
            cubicTo(
                tl.x + s * 0.31f, tl.y + s * 0.23f,
                tl.x + s * 0.23f, tl.y + s * 0.32f,
                tl.x + s * 0.185f, tl.y + s * 0.405f
            )
            cubicTo(
                tl.x + s * 0.165f, tl.y + s * 0.445f,
                tl.x + s * 0.185f, tl.y + s * 0.505f,
                tl.x + s * 0.24f, tl.y + s * 0.515f
            )
            lineTo(tl.x + s * 0.35f, tl.y + s * 0.515f)
            lineTo(tl.x + s * 0.475f, tl.y + s * 0.445f)
            cubicTo(
                tl.x + s * 0.42f, tl.y + s * 0.575f,
                tl.x + s * 0.265f, tl.y + s * 0.65f,
                tl.x + s * 0.235f, tl.y + s * 0.79f
            )
            close()
        }
        drawPath(knight, brush = fillBrush, style = Fill)
        drawLine(
            color = baseShade,
            start = Offset(tl.x + s * 0.245f, tl.y + s * 0.855f),
            end = Offset(tl.x + s * 0.755f, tl.y + s * 0.855f),
            strokeWidth = s * 0.045f,
            cap = StrokeCap.Round
        )
        drawPath(knight, color = strokeColor, style = stroke)

        // Sleek mane arc detail along neck curve
        val mane = Path().apply {
            moveTo(tl.x + s * 0.58f, tl.y + s * 0.27f)
            cubicTo(
                tl.x + s * 0.68f, tl.y + s * 0.36f,
                tl.x + s * 0.70f, tl.y + s * 0.54f,
                tl.x + s * 0.66f, tl.y + s * 0.71f
            )
        }
        drawPath(mane, color = detailColor, style = thinStroke)

        // Almond Neo eye and subtle nostril
        drawCircle(
            color = detailColor,
            radius = s * 0.025f,
            center = Offset(tl.x + s * 0.355f, tl.y + s * 0.325f)
        )
        drawCircle(
            color = detailColor,
            radius = s * 0.017f,
            center = Offset(tl.x + s * 0.235f, tl.y + s * 0.435f)
        )
        drawLine(
            color = detailColor,
            start = Offset(tl.x + s * 0.25f, tl.y + s * 0.785f),
            end = Offset(tl.x + s * 0.75f, tl.y + s * 0.785f),
            strokeWidth = thinStroke.width,
            cap = StrokeCap.Round
        )
    }

    private fun DrawScope.drawBishop(
        tl: Offset,
        s: Float,
        fillBrush: Brush,
        baseShade: Color,
        strokeColor: Color,
        detailColor: Color,
        stroke: Stroke,
        thinStroke: Stroke
    ) {
        val finial = Offset(tl.x + s * 0.50f, tl.y + s * 0.145f)
        val body = Path().apply {
            moveTo(tl.x + s * 0.50f, tl.y + s * 0.205f)
            cubicTo(
                tl.x + s * 0.715f, tl.y + s * 0.32f,
                tl.x + s * 0.695f, tl.y + s * 0.54f,
                tl.x + s * 0.61f, tl.y + s * 0.665f
            )
            lineTo(tl.x + s * 0.70f, tl.y + s * 0.775f)
            lineTo(tl.x + s * 0.775f, tl.y + s * 0.89f)
            lineTo(tl.x + s * 0.225f, tl.y + s * 0.89f)
            lineTo(tl.x + s * 0.30f, tl.y + s * 0.775f)
            lineTo(tl.x + s * 0.39f, tl.y + s * 0.665f)
            cubicTo(
                tl.x + s * 0.305f, tl.y + s * 0.54f,
                tl.x + s * 0.285f, tl.y + s * 0.32f,
                tl.x + s * 0.50f, tl.y + s * 0.205f
            )
            close()
        }
        drawPath(body, brush = fillBrush, style = Fill)
        drawLine(
            color = baseShade,
            start = Offset(tl.x + s * 0.25f, tl.y + s * 0.855f),
            end = Offset(tl.x + s * 0.75f, tl.y + s * 0.855f),
            strokeWidth = s * 0.045f,
            cap = StrokeCap.Round
        )
        drawPath(body, color = strokeColor, style = stroke)

        drawCircle(brush = fillBrush, radius = s * 0.056f, center = finial, style = Fill)
        drawCircle(color = strokeColor, radius = s * 0.056f, center = finial, style = stroke)

        // Iconic diagonal mitre cleft & subtle cross bar
        drawLine(
            color = detailColor,
            start = Offset(tl.x + s * 0.425f, tl.y + s * 0.38f),
            end = Offset(tl.x + s * 0.585f, tl.y + s * 0.525f),
            strokeWidth = s * 0.036f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = detailColor,
            start = Offset(tl.x + s * 0.36f, tl.y + s * 0.68f),
            end = Offset(tl.x + s * 0.64f, tl.y + s * 0.68f),
            strokeWidth = thinStroke.width,
            cap = StrokeCap.Round
        )
        drawLine(
            color = detailColor,
            start = Offset(tl.x + s * 0.29f, tl.y + s * 0.79f),
            end = Offset(tl.x + s * 0.71f, tl.y + s * 0.79f),
            strokeWidth = thinStroke.width,
            cap = StrokeCap.Round
        )
    }

    private fun DrawScope.drawQueen(
        tl: Offset,
        s: Float,
        fillBrush: Brush,
        baseShade: Color,
        strokeColor: Color,
        detailColor: Color,
        stroke: Stroke,
        thinStroke: Stroke
    ) {
        val crown = Path().apply {
            moveTo(tl.x + s * 0.245f, tl.y + s * 0.76f)
            lineTo(tl.x + s * 0.145f, tl.y + s * 0.32f)
            lineTo(tl.x + s * 0.335f, tl.y + s * 0.53f)
            lineTo(tl.x + s * 0.34f, tl.y + s * 0.215f)
            lineTo(tl.x + s * 0.455f, tl.y + s * 0.495f)
            lineTo(tl.x + s * 0.50f, tl.y + s * 0.175f)
            lineTo(tl.x + s * 0.545f, tl.y + s * 0.495f)
            lineTo(tl.x + s * 0.66f, tl.y + s * 0.215f)
            lineTo(tl.x + s * 0.665f, tl.y + s * 0.53f)
            lineTo(tl.x + s * 0.855f, tl.y + s * 0.32f)
            lineTo(tl.x + s * 0.755f, tl.y + s * 0.76f)
            lineTo(tl.x + s * 0.785f, tl.y + s * 0.89f)
            lineTo(tl.x + s * 0.215f, tl.y + s * 0.89f)
            close()
        }
        drawPath(crown, brush = fillBrush, style = Fill)
        drawLine(
            color = baseShade,
            start = Offset(tl.x + s * 0.24f, tl.y + s * 0.855f),
            end = Offset(tl.x + s * 0.76f, tl.y + s * 0.855f),
            strokeWidth = s * 0.045f,
            cap = StrokeCap.Round
        )
        drawPath(crown, color = strokeColor, style = stroke)

        val tips = listOf(
            Offset(tl.x + s * 0.145f, tl.y + s * 0.295f),
            Offset(tl.x + s * 0.34f, tl.y + s * 0.19f),
            Offset(tl.x + s * 0.50f, tl.y + s * 0.15f),
            Offset(tl.x + s * 0.66f, tl.y + s * 0.19f),
            Offset(tl.x + s * 0.855f, tl.y + s * 0.295f)
        )
        for (tip in tips) {
            drawCircle(brush = fillBrush, radius = s * 0.042f, center = tip, style = Fill)
            drawCircle(color = strokeColor, radius = s * 0.042f, center = tip, style = thinStroke)
        }
        drawLine(
            color = detailColor,
            start = Offset(tl.x + s * 0.265f, tl.y + s * 0.75f),
            end = Offset(tl.x + s * 0.735f, tl.y + s * 0.75f),
            strokeWidth = thinStroke.width,
            cap = StrokeCap.Round
        )
        drawLine(
            color = detailColor,
            start = Offset(tl.x + s * 0.245f, tl.y + s * 0.81f),
            end = Offset(tl.x + s * 0.755f, tl.y + s * 0.81f),
            strokeWidth = thinStroke.width,
            cap = StrokeCap.Round
        )
    }

    private fun DrawScope.drawKing(
        tl: Offset,
        s: Float,
        fillBrush: Brush,
        baseShade: Color,
        strokeColor: Color,
        detailColor: Color,
        stroke: Stroke,
        thinStroke: Stroke
    ) {
        // Crown cross
        drawLine(
            color = strokeColor,
            start = Offset(tl.x + s * 0.50f, tl.y + s * 0.105f),
            end = Offset(tl.x + s * 0.50f, tl.y + s * 0.285f),
            strokeWidth = s * 0.056f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = strokeColor,
            start = Offset(tl.x + s * 0.415f, tl.y + s * 0.18f),
            end = Offset(tl.x + s * 0.585f, tl.y + s * 0.18f),
            strokeWidth = s * 0.056f,
            cap = StrokeCap.Round
        )

        val body = Path().apply {
            moveTo(tl.x + s * 0.50f, tl.y + s * 0.285f)
            cubicTo(
                tl.x + s * 0.65f, tl.y + s * 0.26f,
                tl.x + s * 0.845f, tl.y + s * 0.39f,
                tl.x + s * 0.74f, tl.y + s * 0.70f
            )
            lineTo(tl.x + s * 0.775f, tl.y + s * 0.79f)
            lineTo(tl.x + s * 0.785f, tl.y + s * 0.89f)
            lineTo(tl.x + s * 0.215f, tl.y + s * 0.89f)
            lineTo(tl.x + s * 0.225f, tl.y + s * 0.79f)
            lineTo(tl.x + s * 0.26f, tl.y + s * 0.70f)
            cubicTo(
                tl.x + s * 0.155f, tl.y + s * 0.39f,
                tl.x + s * 0.35f, tl.y + s * 0.26f,
                tl.x + s * 0.50f, tl.y + s * 0.285f
            )
            close()
        }
        drawPath(body, brush = fillBrush, style = Fill)
        drawLine(
            color = baseShade,
            start = Offset(tl.x + s * 0.24f, tl.y + s * 0.855f),
            end = Offset(tl.x + s * 0.76f, tl.y + s * 0.855f),
            strokeWidth = s * 0.045f,
            cap = StrokeCap.Round
        )
        drawPath(body, color = strokeColor, style = stroke)

        // Sculpted Neo crown inner lobes & collar ribs
        val crownLine = Path().apply {
            moveTo(tl.x + s * 0.50f, tl.y + s * 0.31f)
            lineTo(tl.x + s * 0.50f, tl.y + s * 0.70f)
        }
        drawPath(crownLine, color = detailColor, style = thinStroke)
        drawLine(
            color = detailColor,
            start = Offset(tl.x + s * 0.275f, tl.y + s * 0.715f),
            end = Offset(tl.x + s * 0.725f, tl.y + s * 0.715f),
            strokeWidth = thinStroke.width,
            cap = StrokeCap.Round
        )
        drawLine(
            color = detailColor,
            start = Offset(tl.x + s * 0.255f, tl.y + s * 0.785f),
            end = Offset(tl.x + s * 0.745f, tl.y + s * 0.785f),
            strokeWidth = thinStroke.width,
            cap = StrokeCap.Round
        )
    }
}
