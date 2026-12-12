package com.offlinechess.review.ui

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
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
import com.offlinechess.review.engine.EngineLine
import com.offlinechess.review.engine.PositionEvaluation
import com.offlinechess.review.engine.StockfishUciGuard
import com.offlinechess.review.engine.WdlProbabilities
import com.offlinechess.review.ui.render.AndroidRenderSurface
import com.offlinechess.review.ui.render.CoachAvatarArtwork
import com.offlinechess.review.ui.render.CoachMood
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.launch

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
    onShowRecommendedLine: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val mood = moodForClassification(moveEval?.classification)
    val bodyScroll = rememberScrollState()

    LaunchedEffect(currentPly, moveEval?.explanation) {
        bodyScroll.scrollTo(0)
    }

    Row(
        verticalAlignment = Alignment.Bottom,
        modifier = modifier
            .fillMaxWidth()
            .height(104.dp)
            .padding(horizontal = 10.dp)
    ) {
        ChessCoachAvatar(
            mood = mood,
            reactionKey = "${currentPly}_${moveEval?.classification?.name ?: "NONE"}",
            modifier = Modifier
                .size(width = 66.dp, height = 78.dp)
        )

        // Small speech pointer triangle connecting avatar to white bubble
        Canvas(
            modifier = Modifier
                .size(width = 9.dp, height = 16.dp)
                .offset(y = (-24).dp)
        ) {
            val pointer = Path().apply {
                moveTo(size.width, 0f)
                lineTo(0f, size.height * 0.5f)
                lineTo(size.width, size.height)
                close()
            }
            drawPath(pointer, color = ChessDesignTokens.CoachBubbleBg)
        }

        Surface(
            color = ChessDesignTokens.CoachBubbleBg,
            shape = ChessDesignTokens.CardShape,
            shadowElevation = 3.dp,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(top = 4.dp, bottom = 4.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 11.dp, vertical = 7.dp)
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
                                size = 20.dp
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = coachHeadline(moveEval.classification),
                                color = Color(0xFF23211E),
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else if (currentMoveSan != null) {
                            Text(
                                text = "Analyzing $currentMoveSan…",
                                color = Color(0xFF23211E),
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            Text(
                                text = "Free Analysis Board",
                                color = Color(0xFF23211E),
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    val evalText = liveEval?.topLine?.formatScore()
                        ?: moveEval?.formatEvalAfter()
                        ?: "0.00"
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        color = Color(0xFFEAE8E3),
                        shape = ChessDesignTokens.ChipShape
                    ) {
                        Text(
                            text = evalText,
                            color = ChessDesignTokens.CoachBubbleText,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 11.5.sp,
                            style = ChessDesignTokens.TabularStyle,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                val bodyText = when {
                    moveEval != null -> moveEval.explanation
                    currentMoveSan != null -> "Evaluating candidate tactics and positional ideas with Stockfish."
                    currentPly == 0 -> "Play moves on the board with live Stockfish analysis, or tap + above to import a PGN game."
                    else -> "Step forward with Next or tap any move to inspect Stockfish's reasoning."
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(bodyScroll)
                ) {
                    Text(
                        text = bodyText,
                        color = Color(0xFF2D2B28),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        lineHeight = 16.sp
                    )
                }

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
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (showBestPill) {
                            Surface(
                                color = Color(0xFFF1F5EC),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier
                                    .border(1.dp, Color(0xFFC8DDB3), RoundedCornerShape(6.dp))
                                    .clip(RoundedCornerShape(6.dp))
                                    .then(
                                        if (onShowRecommendedLine != null) {
                                            Modifier.clickable(onClick = onShowRecommendedLine)
                                        } else {
                                            Modifier
                                        }
                                    )
                            ) {
                                Text(
                                    text = if (onShowRecommendedLine != null) {
                                        "Best was ${moveEval!!.bestMoveSan} • Show →"
                                    } else {
                                        "Best was ${moveEval!!.bestMoveSan}"
                                    },
                                    color = Color(0xFF477220),
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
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
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private object CoachAvatarBitmapCache {
    private val cache = ConcurrentHashMap<CoachMood, ImageBitmap>()

    fun getPortrait(mood: CoachMood): ImageBitmap {
        return cache.getOrPut(mood) {
            val w = 240
            val h = 274
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = AndroidCanvas(bmp)
            val surface = AndroidRenderSurface(canvas)
            surface.scale(w / CoachAvatarArtwork.VIEW_W, h / CoachAvatarArtwork.VIEW_H)
            CoachAvatarArtwork.drawPortrait(surface, mood)
            bmp.asImageBitmap()
        }
    }
}

private fun moodForClassification(classification: MoveClassification?): CoachMood = when (classification) {
    MoveClassification.BRILLIANT,
    MoveClassification.GREAT -> CoachMood.EXCITED
    MoveClassification.BEST,
    MoveClassification.EXCELLENT,
    MoveClassification.GOOD,
    MoveClassification.BOOK -> CoachMood.CONFIDENT
    MoveClassification.INACCURACY,
    MoveClassification.MISTAKE,
    MoveClassification.MISS -> CoachMood.SKEPTICAL
    MoveClassification.BLUNDER -> CoachMood.SHOCKED
    null -> CoachMood.NEUTRAL
}

/**
 * Modern editorial vector Chess Coach portrait inspired by Levy Rozman (GothamChess),
 * featuring dynamic mood expressions and lightweight physics micro-animations when
 * stepping through Game Review moves.
 */
@Composable
fun ChessCoachAvatar(
    modifier: Modifier = Modifier,
    mood: CoachMood = CoachMood.NEUTRAL,
    reactionKey: Any? = mood
) {
    val bounceY = remember { Animatable(0f) }
    val scalePop = remember { Animatable(1f) }
    val tiltDeg = remember { Animatable(0f) }

    LaunchedEffect(reactionKey, mood) {
        val targetTilt = when (mood) {
            CoachMood.SKEPTICAL -> -3.2f
            CoachMood.CONFIDENT -> 1.8f
            CoachMood.EXCITED -> 2.4f
            else -> 0f
        }
        launch {
            val kickY = when (mood) {
                CoachMood.EXCITED -> -7.5f
                CoachMood.SHOCKED -> -4.5f
                else -> -3.5f
            }
            bounceY.snapTo(kickY)
            bounceY.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    stiffness = Spring.StiffnessMediumLow,
                    dampingRatio = 0.52f
                )
            )
        }
        launch {
            val pop = when (mood) {
                CoachMood.EXCITED -> 1.07f
                CoachMood.SHOCKED -> 1.05f
                else -> 1.03f
            }
            scalePop.snapTo(pop)
            scalePop.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    stiffness = Spring.StiffnessMedium,
                    dampingRatio = 0.62f
                )
            )
        }
        launch {
            if (mood == CoachMood.SHOCKED) {
                // Quick exasperated micro head-shake on Blunder
                tiltDeg.snapTo(-4.8f)
                tiltDeg.animateTo(3.6f, tween(durationMillis = 75))
                tiltDeg.animateTo(-2.2f, tween(durationMillis = 75))
                tiltDeg.animateTo(0f, spring(stiffness = 460f, dampingRatio = 0.58f))
            } else {
                tiltDeg.animateTo(
                    targetValue = targetTilt,
                    animationSpec = spring(stiffness = 380f, dampingRatio = 0.68f)
                )
            }
        }
    }

    Box(
        contentAlignment = Alignment.BottomCenter,
        modifier = modifier.graphicsLayer {
            translationY = bounceY.value
            scaleX = scalePop.value
            scaleY = scalePop.value
            rotationZ = tiltDeg.value
        }
    ) {
        Crossfade(
            targetState = mood,
            animationSpec = tween(durationMillis = 170)
        ) { targetMood ->
            val bitmap = remember(targetMood) { CoachAvatarBitmapCache.getPortrait(targetMood) }
            Image(
                bitmap = bitmap,
                contentDescription = "Chess Coach",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        }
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
    val latestOnSelectPly by rememberUpdatedState(onSelectPly)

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
                        val ply = (ratio * totalPlies).roundToInt().coerceIn(0, totalPlies)
                        latestOnSelectPly(ply)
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

/**
 * Fixed height for [EngineLinesPanel] given the configured MultiPV line count (1..3),
 * keeping the chessboard locked in place across moves and analysis updates.
 */
fun engineLinesPanelHeight(maxLines: Int): Dp = when (maxLines.coerceIn(1, 3)) {
    1 -> 52.dp
    2 -> 76.dp
    else -> 100.dp
}

/**
 * Compact fixed-height MultiPV candidate lines strip showing top 1–3 Stockfish lines
 * with evaluation pills, depth/infinite indicator, optional WDL bar, and tap-to-play.
 * Reserves consistent vertical height even while searching or previewing a PV demo
 * so the chessboard never jumps vertically between moves.
 */
@Composable
fun EngineLinesPanel(
    liveEval: PositionEvaluation?,
    position: ChessPosition,
    isInfinite: Boolean,
    maxLines: Int,
    onPlayUciMove: (String) -> Unit,
    demo: EngineLineDemoState? = null,
    onStopDemo: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val clampedMax = maxLines.coerceIn(1, 3)
    val lines = liveEval?.lines?.take(clampedMax).orEmpty()
    val haptics = rememberChessHaptics()

    Surface(
        color = ChessDesignTokens.SurfaceRecessed,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .height(engineLinesPanelHeight(clampedMax))
            .padding(horizontal = 8.dp)
            .border(
                0.75.dp,
                if (demo != null) ChessDesignTokens.BorderGold else ChessDesignTokens.BorderSubtle,
                RoundedCornerShape(8.dp)
            )
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 5.dp)
        ) {
            if (demo != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(16.dp)
                ) {
                    Text(
                        text = "${demo.label} (${demo.stepIndex}/${demo.totalSteps})",
                        color = ChessDesignTokens.AccentGoldHighlight,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        style = ChessDesignTokens.TabularStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (onStopDemo != null) {
                        Text(
                            text = "Back to Game",
                            color = ChessDesignTokens.AccentGreenHighlight,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clickable {
                                    haptics.tap()
                                    onStopDemo()
                                }
                                .padding(start = 8.dp)
                        )
                    }
                }
                Box(
                    contentAlignment = Alignment.CenterStart,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(5.dp))
                        .background(ChessDesignTokens.AccentGold.copy(alpha = 0.12f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = demo.pvSanLine.ifBlank { "Stepping through recommended line…" },
                        color = ChessDesignTokens.TextPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        style = ChessDesignTokens.TabularStyle,
                        maxLines = if (clampedMax >= 2) 2 else 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(16.dp)
                ) {
                    val headerText = if (liveEval != null && lines.isNotEmpty()) {
                        val depthTag = if (isInfinite) "∞ d${liveEval.depth}" else "d${liveEval.depth}"
                        "${liveEval.engineName} • $depthTag"
                    } else {
                        "Stockfish • Analyzing…"
                    }
                    Text(
                        text = headerText,
                        color = ChessDesignTokens.TextSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        style = ChessDesignTokens.TabularStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    val wdl = lines.firstOrNull()?.wdlWhite
                    if (wdl != null) {
                        CompactWdlBar(wdl = wdl)
                    }
                }

                for (slot in 0 until clampedMax) {
                    val line = lines.getOrNull(slot)
                    if (line != null) {
                        val sanPreview = remember(line.pvUci, position) {
                            formatPvSanPreview(position, line.pvUci, maxPlies = 6)
                        }
                        val firstMove = line.bestMoveUci
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(22.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(ChessDesignTokens.SurfaceElevated.copy(alpha = 0.65f))
                                .clickable(enabled = firstMove != null) {
                                    if (firstMove != null) {
                                        haptics.tap()
                                        onPlayUciMove(firstMove)
                                    }
                                }
                                .padding(horizontal = 6.dp)
                        ) {
                            val whiteGood = (line.mateWhite != null && line.mateWhite > 0) ||
                                (line.mateWhite == null && (line.scoreCpWhite ?: 0) >= 0)
                            Surface(
                                color = if (whiteGood) Color(0xFFECEAE4) else Color(0xFF2B2926),
                                shape = RoundedCornerShape(4.dp)
                            ) {
                                Text(
                                    text = line.formatScore(),
                                    color = if (whiteGood) ChessDesignTokens.BgApp else ChessDesignTokens.TextPrimary,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    style = ChessDesignTokens.TabularStyle,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                            Text(
                                text = sanPreview.ifBlank { line.pvUci.take(5).joinToString(" ") },
                                color = if (line.multiPvIndex == 1) ChessDesignTokens.TextPrimary else ChessDesignTokens.TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = if (line.multiPvIndex == 1) FontWeight.SemiBold else FontWeight.Normal,
                                style = ChessDesignTokens.TabularStyle,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(22.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(ChessDesignTokens.SurfaceElevated.copy(alpha = 0.28f))
                                .padding(horizontal = 6.dp)
                        ) {
                            Text(
                                text = if (slot == 0 && lines.isEmpty()) "Calculating best continuation…" else "—",
                                color = ChessDesignTokens.TextMuted.copy(alpha = 0.7f),
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactWdlBar(wdl: WdlProbabilities) {
    val total = (wdl.winPerMille + wdl.drawPerMille + wdl.lossPerMille).coerceAtLeast(1).toFloat()
    val wFrac = (wdl.winPerMille / total).coerceIn(0f, 1f)
    val dFrac = (wdl.drawPerMille / total).coerceIn(0f, 1f)
    val lFrac = (1f - wFrac - dFrac).coerceIn(0f, 1f)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            text = "${(wFrac * 100).toInt()}/${(dFrac * 100).toInt()}/${(lFrac * 100).toInt()}",
            color = ChessDesignTokens.TextMuted,
            fontSize = 9.5.sp,
            style = ChessDesignTokens.TabularStyle
        )
        Row(
            modifier = Modifier
                .width(54.dp)
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .border(0.5.dp, ChessDesignTokens.BorderSubtle, RoundedCornerShape(3.dp))
        ) {
            if (wFrac > 0.01f) {
                Box(modifier = Modifier.weight(wFrac).fillMaxHeight().background(ChessDesignTokens.EvalWhiteBar))
            }
            if (dFrac > 0.01f) {
                Box(modifier = Modifier.weight(dFrac).fillMaxHeight().background(Color(0xFF8B8882)))
            }
            if (lFrac > 0.01f) {
                Box(modifier = Modifier.weight(lFrac).fillMaxHeight().background(Color(0xFF2B2926)))
            }
        }
    }
}

private fun formatPvSanPreview(startPos: ChessPosition, pvUci: List<String>, maxPlies: Int): String {
    val steps = StockfishUciGuard.simulateValidPv(startPos, pvUci, maxPlies = maxPlies)
    if (steps.isEmpty()) return ""
    val tokens = ArrayList<String>(steps.size)
    var cur = startPos
    for ((idx, pair) in steps.withIndex()) {
        val (move, nextPos) = pair
        val san = cur.moveToSan(move)
        val prefix = when {
            cur.sideToMove == PieceColor.WHITE -> "${cur.fullMoveNumber}."
            idx == 0 -> "${cur.fullMoveNumber}..."
            else -> ""
        }
        tokens += "$prefix$san"
        cur = nextPos
    }
    return tokens.joinToString(" ")
}

private fun formatCompactEval(cpWhite: Int?, mateWhite: Int?): String {
    if (mateWhite != null) {
        return "M${abs(mateWhite)}"
    }
    val cp = cpWhite ?: return "0.0"
    val pawns = abs(cp) / 100.0
    return if (pawns >= 10.0) {
        String.format(Locale.US, "%.0f", pawns)
    } else {
        String.format(Locale.US, "%.1f", pawns)
    }
}
