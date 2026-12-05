package com.offlinechess.review.ui

import android.graphics.Paint
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.offlinechess.review.analysis.MoveClassification
import com.offlinechess.review.analysis.MoveClassifier
import com.offlinechess.review.analysis.MoveEvaluationResult
import com.offlinechess.review.chess.ChessPosition
import com.offlinechess.review.chess.PieceColor
import com.offlinechess.review.engine.PositionEvaluation
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Edge-to-edge Chess.com-style vertical evaluation bar.
 */
@Composable
fun EvaluationBar(
    scoreCpWhite: Int?,
    mateWhite: Int?,
    isFlipped: Boolean,
    modifier: Modifier = Modifier
) {
    val whiteFraction = MoveClassifier.expectedPointsFromWhiteScore(
        scoreCpWhite = scoreCpWhite,
        mateWhite = mateWhite,
        perspective = PieceColor.WHITE
    ).toFloat().coerceIn(0.04f, 0.96f)

    val animatedWhiteFraction by animateFloatAsState(
        targetValue = whiteFraction,
        animationSpec = tween(durationMillis = ChessDesignTokens.EVAL_BAR_MS)
    )

    val evalLabel = formatCompactEval(scoreCpWhite, mateWhite)
    val whiteLeads = (mateWhite != null && mateWhite > 0) ||
        (mateWhite == null && (scoreCpWhite ?: 0) >= 0)

    Box(
        modifier = modifier
            .width(22.dp)
            .clip(RoundedCornerShape(4.dp))
            .border(1.dp, ChessDesignTokens.BorderSubtle, RoundedCornerShape(4.dp))
            .background(ChessDesignTokens.EvalDarkBar)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (isFlipped) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(animatedWhiteFraction)
                        .background(ChessDesignTokens.EvalWhiteBar)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f - animatedWhiteFraction)
                        .background(ChessDesignTokens.EvalDarkBar)
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f - animatedWhiteFraction)
                        .background(ChessDesignTokens.EvalDarkBar)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(animatedWhiteFraction)
                        .background(ChessDesignTokens.EvalWhiteBar)
                )
            }
        }

        val showAtBottom = if (isFlipped) !whiteLeads else whiteLeads
        Text(
            text = evalLabel,
            color = if (whiteLeads) ChessDesignTokens.BgApp else ChessDesignTokens.TextPrimary,
            fontSize = 8.sp,
            fontWeight = FontWeight.ExtraBold,
            style = ChessDesignTokens.TabularStyle,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier
                .align(if (showAtBottom) Alignment.BottomCenter else Alignment.TopCenter)
                .padding(vertical = 3.dp)
        )
    }
}

/**
 * Exact Chess.com Coach Avatar + White Speech Bubble above the board, showing
 * classification badge, signed evaluation pill, and real board-grounded reason why
 * the move was good or bad.
 */
@Composable
fun MoveCoachBanner(
    currentMoveSan: String?,
    currentPly: Int,
    moveEval: MoveEvaluationResult?,
    liveEval: PositionEvaluation?,
    position: ChessPosition,
    onPlayBestMove: ((uci: String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.Bottom,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp)
    ) {
        ChessCoachAvatar(
            modifier = Modifier
                .size(width = 72.dp, height = 82.dp)
        )

        // Small speech pointer triangle connecting avatar to white bubble
        Canvas(
            modifier = Modifier
                .size(width = 10.dp, height = 18.dp)
                .offset(y = (-22).dp)
        ) {
            val pointer = Path().apply {
                moveTo(size.width, 0f)
                lineTo(0f, size.height * 0.5f)
                lineTo(size.width, size.height)
                close()
            }
            drawPath(pointer, color = Color(0xFFFFFFFF))
        }

        Surface(
            color = ChessDesignTokens.CoachBubbleBg,
            shape = ChessDesignTokens.CardShape,
            shadowElevation = 3.dp,
            modifier = Modifier
                .weight(1f)
                .padding(bottom = 6.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        if (moveEval != null) {
                            ClassificationBadgePill(
                                classification = moveEval.classification,
                                size = 24.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = coachHeadline(moveEval.classification),
                                color = Color(0xFF23211E),
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else if (currentMoveSan != null) {
                            Text(
                                text = "Analyzing $currentMoveSan…",
                                color = Color(0xFF23211E),
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            Text(
                                text = "Free Analysis Board",
                                color = Color(0xFF23211E),
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.sp
                            )
                        }
                    }

                    val evalText = liveEval?.topLine?.formatScore()
                        ?: moveEval?.formatEvalAfter()
                        ?: "0.00"
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        color = Color(0xFFEAE8E3),
                        shape = ChessDesignTokens.ChipShape
                    ) {
                        Text(
                            text = evalText,
                            color = ChessDesignTokens.CoachBubbleText,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.sp,
                            style = ChessDesignTokens.TabularStyle,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                val bodyText = when {
                    moveEval != null -> moveEval.explanation
                    currentMoveSan != null -> "Evaluating candidate tactics and positional ideas with Stockfish."
                    currentPly == 0 -> "Play moves on the board with live Stockfish analysis, or tap + above to import a PGN game."
                    else -> "Step forward with Next or tap any move to inspect Stockfish's reasoning."
                }
                Text(
                    text = bodyText,
                    color = Color(0xFF2D2B28),
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                    lineHeight = 18.sp
                )

                val showBestPill = moveEval != null &&
                    !moveEval.bestMoveSan.isNullOrBlank() &&
                    moveEval.classification !in listOf(
                        MoveClassification.BRILLIANT,
                        MoveClassification.GREAT,
                        MoveClassification.BEST,
                        MoveClassification.BOOK
                    )
                val liveBest = liveEval?.bestMoveUci?.takeIf { position.uciToMove(it) != null }
                if (showBestPill || (liveBest != null && moveEval == null && onPlayBestMove != null)) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (showBestPill) {
                            Surface(
                                color = Color(0xFFF1F5EC),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.border(1.dp, Color(0xFFC8DDB3), RoundedCornerShape(6.dp))
                            ) {
                                Text(
                                    text = "Best was ${moveEval!!.bestMoveSan}",
                                    color = Color(0xFF477220),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                        if (liveBest != null && onPlayBestMove != null) {
                            TactilePressBox(
                                onClick = { onPlayBestMove(liveBest) },
                                pressedScale = 0.94f,
                                shape = ChessDesignTokens.ChipShape,
                                modifier = Modifier
                                    .background(Color(0xFFE7F0DC), ChessDesignTokens.ChipShape)
                                    .border(1.dp, Color(0xFFC8DDB3), ChessDesignTokens.ChipShape)
                            ) {
                                Text(
                                    text = "Play Best →",
                                    color = Color(0xFF3F681B),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Custom vector Chess Coach illustration matching the bearded coach with glasses & crimson hoodie.
 */
@Composable
fun ChessCoachAvatar(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Shoulders / hoodie
        val hoodie = Path().apply {
            moveTo(w * 0.08f, h)
            quadraticBezierTo(w * 0.14f, h * 0.72f, w * 0.50f, h * 0.70f)
            quadraticBezierTo(w * 0.86f, h * 0.72f, w * 0.92f, h)
            close()
        }
        drawPath(hoodie, color = Color(0xFF8E2428))

        // Hoodie collar shadow
        val vNeck = Path().apply {
            moveTo(w * 0.34f, h * 0.72f)
            lineTo(w * 0.50f, h * 0.88f)
            lineTo(w * 0.66f, h * 0.72f)
            close()
        }
        drawPath(vNeck, color = Color(0xFF5D1418))

        // Neck
        drawRoundRect(
            color = Color(0xFFE5B396),
            topLeft = Offset(w * 0.40f, h * 0.58f),
            size = Size(w * 0.20f, h * 0.19f),
            cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
        )

        // Ears
        drawCircle(color = Color(0xFFDFAA8B), radius = w * 0.075f, center = Offset(w * 0.24f, h * 0.41f))
        drawCircle(color = Color(0xFFDFAA8B), radius = w * 0.075f, center = Offset(w * 0.76f, h * 0.41f))

        // Hair back/top
        drawOval(
            color = Color(0xFF3E2920),
            topLeft = Offset(w * 0.23f, h * 0.10f),
            size = Size(w * 0.54f, h * 0.36f)
        )

        // Face
        drawRoundRect(
            color = Color(0xFFF3C7AE),
            topLeft = Offset(w * 0.26f, h * 0.22f),
            size = Size(w * 0.48f, h * 0.42f),
            cornerRadius = CornerRadius(w * 0.22f, w * 0.22f)
        )

        // Swept hair tuft on forehead
        val hairTop = Path().apply {
            moveTo(w * 0.25f, h * 0.33f)
            cubicTo(w * 0.25f, h * 0.14f, w * 0.75f, h * 0.10f, w * 0.75f, h * 0.32f)
            quadraticBezierTo(w * 0.62f, h * 0.23f, w * 0.50f, h * 0.24f)
            quadraticBezierTo(w * 0.34f, h * 0.24f, w * 0.25f, h * 0.33f)
            close()
        }
        drawPath(hairTop, color = Color(0xFF472F24))

        // Beard & goatee
        val beard = Path().apply {
            moveTo(w * 0.28f, h * 0.48f)
            quadraticBezierTo(w * 0.31f, h * 0.66f, w * 0.50f, h * 0.67f)
            quadraticBezierTo(w * 0.69f, h * 0.66f, w * 0.72f, h * 0.48f)
            quadraticBezierTo(w * 0.63f, h * 0.55f, w * 0.50f, h * 0.53f)
            quadraticBezierTo(w * 0.37f, h * 0.55f, w * 0.28f, h * 0.48f)
            close()
        }
        drawPath(beard, color = Color(0xFF4E3429))

        // Friendly smile inside beard
        drawArc(
            color = Color(0xFFFFFFFF),
            startAngle = 15f,
            sweepAngle = 150f,
            useCenter = false,
            topLeft = Offset(w * 0.41f, h * 0.52f),
            size = Size(w * 0.18f, h * 0.08f),
            style = Stroke(width = w * 0.032f, cap = StrokeCap.Round)
        )

        // Eyes
        drawCircle(color = Color(0xFF28201C), radius = w * 0.03f, center = Offset(w * 0.39f, h * 0.39f))
        drawCircle(color = Color(0xFF28201C), radius = w * 0.03f, center = Offset(w * 0.61f, h * 0.39f))

        // Crisp white-rimmed glasses matching Chess.com coach
        val frameStroke = Stroke(width = w * 0.028f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawRoundRect(
            color = Color(0xFFFFFFFF),
            topLeft = Offset(w * 0.29f, h * 0.33f),
            size = Size(w * 0.19f, h * 0.13f),
            cornerRadius = CornerRadius(w * 0.04f, w * 0.04f),
            style = frameStroke
        )
        drawRoundRect(
            color = Color(0xFFFFFFFF),
            topLeft = Offset(w * 0.52f, h * 0.33f),
            size = Size(w * 0.19f, h * 0.13f),
            cornerRadius = CornerRadius(w * 0.04f, w * 0.04f),
            style = frameStroke
        )
        drawLine(
            color = Color(0xFFFFFFFF),
            start = Offset(w * 0.48f, h * 0.38f),
            end = Offset(w * 0.52f, h * 0.38f),
            strokeWidth = w * 0.025f
        )
    }
}

/**
 * Shared crisp Chess.com classification badge used across Coach Bubble, Move Strip,
 * Game Report table, and chessboard squares.
 */
@Composable
fun ClassificationBadgePill(
    classification: MoveClassification,
    size: Dp = 24.dp
) {
    val labelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
        }
    }
    Canvas(modifier = Modifier.size(size)) {
        drawClassificationBadge(
            classification = classification,
            center = Offset(this.size.width / 2f, this.size.height / 2f),
            radius = this.size.minDimension / 2f,
            textPaint = labelPaint,
            drawHalo = false
        )
    }
}

/**
 * Canvas vector renderer for all 10 move classification icons (including Star for Best,
 * Thumbs-up for Excellent, Checkmark for Good, Open Book for Book, Cross for Miss).
 */
fun DrawScope.drawClassificationBadge(
    classification: MoveClassification,
    center: Offset,
    radius: Float,
    textPaint: Paint,
    drawHalo: Boolean = true
) {
    if (drawHalo) {
        drawCircle(
            color = Color(0xFF1E1C19),
            radius = radius * 1.13f,
            center = center
        )
    }
    drawCircle(
        color = Color(classification.badgeArgb),
        radius = radius,
        center = center
    )

    val fg = Color(classification.textArgb)
    when (classification) {
        MoveClassification.BEST -> drawStarGlyph(center, radius * 0.62f, fg)
        MoveClassification.EXCELLENT -> drawThumbsUpGlyph(center, radius, fg)
        MoveClassification.GOOD -> drawCheckmarkGlyph(center, radius, fg)
        MoveClassification.BOOK -> drawOpenBookGlyph(center, radius, fg)
        MoveClassification.MISS -> drawCrossGlyph(center, radius * 0.46f, fg)
        else -> {
            textPaint.color = fg.toArgb()
            textPaint.textSize = when {
                classification.symbol.length >= 2 -> radius * 1.06f
                else -> radius * 1.24f
            }
            val fm = textPaint.fontMetrics
            val y = center.y - (fm.ascent + fm.descent) / 2f
            drawIntoCanvas { canvas ->
                canvas.nativeCanvas.drawText(classification.symbol, center.x, y, textPaint)
            }
        }
    }
}

private fun DrawScope.drawStarGlyph(center: Offset, outerR: Float, color: Color) {
    val innerR = outerR * 0.45f
    val path = Path()
    for (i in 0 until 10) {
        val angle = -Math.PI / 2.0 + i * Math.PI / 5.0
        val r = if (i % 2 == 0) outerR else innerR
        val x = (center.x + cos(angle) * r).toFloat()
        val y = (center.y + sin(angle) * r).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, color = color, style = Fill)
}

private fun DrawScope.drawThumbsUpGlyph(center: Offset, r: Float, color: Color) {
    // Cuff rectangle on left
    drawRoundRect(
        color = color,
        topLeft = Offset(center.x - r * 0.48f, center.y - r * 0.04f),
        size = Size(r * 0.26f, r * 0.50f),
        cornerRadius = CornerRadius(r * 0.06f, r * 0.06f)
    )
    // Fist + upward thumb silhouette
    val thumb = Path().apply {
        moveTo(center.x - r * 0.16f, center.y - r * 0.02f)
        lineTo(center.x - r * 0.02f, center.y - r * 0.46f)
        quadraticBezierTo(center.x + r * 0.14f, center.y - r * 0.48f, center.x + r * 0.12f, center.y - r * 0.14f)
        lineTo(center.x + r * 0.42f, center.y - r * 0.14f)
        quadraticBezierTo(center.x + r * 0.52f, center.y - r * 0.10f, center.x + r * 0.46f, center.y + r * 0.10f)
        lineTo(center.x + r * 0.40f, center.y + r * 0.36f)
        quadraticBezierTo(center.x + r * 0.34f, center.y + r * 0.46f, center.x + r * 0.18f, center.y + r * 0.46f)
        lineTo(center.x - r * 0.16f, center.y + r * 0.46f)
        close()
    }
    drawPath(thumb, color = color, style = Fill)
}

private fun DrawScope.drawCheckmarkGlyph(center: Offset, r: Float, color: Color) {
    val p = Path().apply {
        moveTo(center.x - r * 0.42f, center.y + r * 0.04f)
        lineTo(center.x - r * 0.12f, center.y + r * 0.36f)
        lineTo(center.x + r * 0.44f, center.y - r * 0.30f)
    }
    drawPath(p, color = color, style = Stroke(width = r * 0.24f, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

private fun DrawScope.drawCrossGlyph(center: Offset, half: Float, color: Color) {
    val w = half * 0.48f
    drawLine(
        color = color,
        start = Offset(center.x - half, center.y - half),
        end = Offset(center.x + half, center.y + half),
        strokeWidth = w,
        cap = StrokeCap.Round
    )
    drawLine(
        color = color,
        start = Offset(center.x + half, center.y - half),
        end = Offset(center.x - half, center.y + half),
        strokeWidth = w,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawOpenBookGlyph(center: Offset, r: Float, color: Color) {
    val leftPage = Path().apply {
        moveTo(center.x - r * 0.03f, center.y - r * 0.28f)
        quadraticBezierTo(center.x - r * 0.28f, center.y - r * 0.38f, center.x - r * 0.52f, center.y - r * 0.24f)
        lineTo(center.x - r * 0.52f, center.y + r * 0.34f)
        quadraticBezierTo(center.x - r * 0.28f, center.y + r * 0.22f, center.x - r * 0.03f, center.y + r * 0.34f)
        close()
    }
    val rightPage = Path().apply {
        moveTo(center.x + r * 0.03f, center.y - r * 0.28f)
        quadraticBezierTo(center.x + r * 0.28f, center.y - r * 0.38f, center.x + r * 0.52f, center.y - r * 0.24f)
        lineTo(center.x + r * 0.52f, center.y + r * 0.34f)
        quadraticBezierTo(center.x + r * 0.28f, center.y + r * 0.22f, center.x + r * 0.03f, center.y + r * 0.34f)
        close()
    }
    drawPath(leftPage, color = color, style = Fill)
    drawPath(rightPage, color = color, style = Fill)
}

/**
 * Chess.com-style split dark/white evaluation graph card with key-moment dots.
 */
@Composable
fun EvaluationSparklineGraph(
    totalPlies: Int,
    currentPly: Int,
    cpTimeline: Map<Int, Int?>,
    mateTimeline: Map<Int, Int?>,
    evaluationsByPly: Map<Int, MoveEvaluationResult>,
    onSelectPly: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (totalPlies <= 0) return

    Surface(
        color = Color(0xFF3E3B37),
        shape = ChessDesignTokens.CardShape,
        modifier = modifier
            .fillMaxWidth()
            .height(68.dp)
            .border(1.dp, ChessDesignTokens.BorderSubtle, ChessDesignTokens.CardShape)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(totalPlies) {
                    detectTapGestures { offset ->
                        val ratio = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        val ply = (ratio * totalPlies).toInt().coerceIn(0, totalPlies)
                        onSelectPly(ply)
                    }
                }
        ) {
            val midY = size.height / 2f
            val points = mutableListOf<Offset>()
            val whiteFillPath = Path()
            val edgePath = Path()

            for (ply in 0..totalPlies) {
                val cp = cpTimeline[ply]
                val mate = mateTimeline[ply]
                if (cp == null && mate == null && ply > 0 && !evaluationsByPly.containsKey(ply)) continue
                val wp = MoveClassifier.expectedPointsFromWhiteScore(cp, mate, PieceColor.WHITE).toFloat()
                val x = (ply.toFloat() / totalPlies.toFloat()) * size.width
                val y = (1f - wp) * size.height
                points += Offset(x, y)
            }

            if (points.size >= 2) {
                whiteFillPath.moveTo(points.first().x, size.height)
                edgePath.moveTo(points.first().x, points.first().y)
                for (pt in points) {
                    whiteFillPath.lineTo(pt.x, pt.y)
                    edgePath.lineTo(pt.x, pt.y)
                }
                whiteFillPath.lineTo(points.last().x, size.height)
                whiteFillPath.close()

                drawPath(whiteFillPath, color = Color(0xFFF3F2EE))
                drawPath(
                    edgePath,
                    color = Color(0xFFDAD7D0),
                    style = Stroke(width = 2.0f, cap = StrokeCap.Round)
                )
            } else {
                drawRect(
                    color = Color(0xFFF3F2EE),
                    topLeft = Offset(0f, midY),
                    size = Size(size.width, size.height / 2f)
                )
            }

            // Center equal-evaluation guide line
            drawLine(
                color = Color(0xFF9C9890).copy(alpha = 0.6f),
                start = Offset(0f, midY),
                end = Offset(size.width, midY),
                strokeWidth = 1.4f
            )

            // Key-moment dots on the curve (Brilliant, Great, Mistake, Miss, Blunder, Inaccuracy)
            for ((ply, result) in evaluationsByPly) {
                if (result.classification in listOf(
                        MoveClassification.BRILLIANT,
                        MoveClassification.GREAT,
                        MoveClassification.INACCURACY,
                        MoveClassification.MISTAKE,
                        MoveClassification.MISS,
                        MoveClassification.BLUNDER
                    )
                ) {
                    val wp = MoveClassifier.expectedPointsFromWhiteScore(
                        result.scoreCpWhiteAfter,
                        result.mateWhiteAfter,
                        PieceColor.WHITE
                    ).toFloat()
                    val x = (ply.toFloat() / totalPlies.toFloat()) * size.width
                    val y = (1f - wp) * size.height
                    drawCircle(
                        color = Color(result.classification.badgeArgb),
                        radius = 5.5f,
                        center = Offset(x, y)
                    )
                }
            }

            if (currentPly > 0) {
                val cursorX = (currentPly.toFloat() / totalPlies.toFloat()) * size.width
                drawLine(
                    color = Color(0xFF81B64C),
                    start = Offset(cursorX, 0f),
                    end = Offset(cursorX, size.height),
                    strokeWidth = 2.6f
                )
            }
        }
    }
}

private fun coachHeadline(classification: MoveClassification): String = when (classification) {
    MoveClassification.BOOK -> "Book Move"
    MoveClassification.BRILLIANT -> "Brilliant!"
    MoveClassification.GREAT -> "Great Move"
    MoveClassification.BEST -> "Best"
    MoveClassification.EXCELLENT -> "Excellent"
    MoveClassification.GOOD -> "Good"
    MoveClassification.INACCURACY -> "Inaccuracy"
    MoveClassification.MISTAKE -> "Mistake"
    MoveClassification.MISS -> "Miss"
    MoveClassification.BLUNDER -> "Blunder"
}

private fun formatCompactEval(cpWhite: Int?, mateWhite: Int?): String {
    if (mateWhite != null) {
        return "M${abs(mateWhite)}"
    }
    val cp = cpWhite ?: return "0.0"
    val pawns = abs(cp) / 100.0
    return if (pawns >= 10.0) "%.0f".format(pawns) else "%.1f".format(pawns)
}
