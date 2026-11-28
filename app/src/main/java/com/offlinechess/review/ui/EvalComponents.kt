package com.offlinechess.review.ui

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
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.offlinechess.review.analysis.GameReviewSummary
import com.offlinechess.review.analysis.MoveClassification
import com.offlinechess.review.analysis.MoveClassifier
import com.offlinechess.review.analysis.MoveEvaluationResult
import com.offlinechess.review.chess.ChessPosition
import com.offlinechess.review.chess.PieceColor
import com.offlinechess.review.engine.PositionEvaluation
import kotlin.math.abs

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
        animationSpec = tween(durationMillis = 280)
    )

    val evalLabel = formatCompactEval(scoreCpWhite, mateWhite)
    val whiteLeads = (mateWhite != null && mateWhite > 0) ||
        (mateWhite == null && (scoreCpWhite ?: 0) >= 0)

    val darkGradient = Brush.verticalGradient(listOf(Color(0xFF1D1B18), Color(0xFF2D2A26)))
    val lightGradient = Brush.verticalGradient(listOf(Color(0xFFFAF7F0), Color(0xFFE7E1D5)))

    Box(
        modifier = modifier
            .width(30.dp)
            .clip(RoundedCornerShape(8.dp))
            .border(1.5.dp, Color(0xFF3A3630), RoundedCornerShape(8.dp))
            .background(Color(0xFF23201C))
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (isFlipped) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(animatedWhiteFraction)
                        .background(lightGradient)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f - animatedWhiteFraction)
                        .background(darkGradient)
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f - animatedWhiteFraction)
                        .background(darkGradient)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(animatedWhiteFraction)
                        .background(lightGradient)
                )
            }
        }

        // Crisp 0.00 equilibrium tick line at midpoint
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .height(1.dp)
                .background(Color(0x668C867B))
        )

        val showAtBottom = if (isFlipped) !whiteLeads else whiteLeads
        Text(
            text = evalLabel,
            color = if (whiteLeads) Color(0xFF1A1917) else Color(0xFFF5F2EB),
            fontSize = 9.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier
                .align(if (showAtBottom) Alignment.BottomCenter else Alignment.TopCenter)
                .padding(vertical = 4.dp, horizontal = 1.dp)
        )
    }
}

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
    val accentColor = moveEval?.classification?.let { Color(it.badgeArgb) } ?: Color(0xFF81B64C)

    Surface(
        color = Color(0xFF22201D),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, Color(0xFF36322C), RoundedCornerShape(12.dp))
    ) {
        Row(modifier = Modifier.height(IntrinsicSize.Min)) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(accentColor)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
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
                            ClassificationBadgePill(moveEval.classification)
                            Spacer(modifier = Modifier.width(8.dp))
                            val movePrefix = if (moveEval.isWhiteMove) {
                                "${(currentPly + 1) / 2}."
                            } else {
                                "${(currentPly + 1) / 2}..."
                            }
                            Text(
                                text = "$movePrefix ${moveEval.san} • ${moveEval.classification.displayName}",
                                color = Color(0xFFF6F4EE),
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else if (currentMoveSan != null) {
                            val movePrefix = if (currentPly % 2 == 1) {
                                "${(currentPly + 1) / 2}."
                            } else {
                                "${(currentPly + 1) / 2}..."
                            }
                            Text(
                                text = "$movePrefix $currentMoveSan • Evaluating…",
                                color = Color(0xFFDCD8CE),
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            Text(
                                text = "Starting Position • Ready to analyze",
                                color = Color(0xFFDCD8CE),
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp
                            )
                        }
                    }

                    val depthText = liveEval?.takeIf { it.depth > 0 }?.let { "d${it.depth}" } ?: ""
                    val evalText = liveEval?.topLine?.formatScore() ?: moveEval?.formatEvalAfter() ?: ""
                    if (evalText.isNotEmpty() || depthText.isNotEmpty()) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            color = Color(0xFF171613),
                            shape = RoundedCornerShape(7.dp),
                            modifier = Modifier.border(1.dp, Color(0xFF2F2C27), RoundedCornerShape(7.dp))
                        ) {
                            Text(
                                text = listOf(evalText, depthText).filter { it.isNotEmpty() }.joinToString(" • "),
                                color = Color(0xFF9AC76B),
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                if (moveEval != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = moveEval.explanation,
                        color = Color(0xFFC9C4B9),
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )
                }

                val pvPreview = buildPvSanPreview(position, liveEval?.topLine?.pvUci)
                if (pvPreview.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(7.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(7.dp))
                            .background(Color(0xFF191714))
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "Best line: $pvPreview",
                            color = Color(0xFFA9A297),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        val bestUci = liveEval?.bestMoveUci?.takeIf { position.uciToMove(it) != null }
                        if (bestUci != null && onPlayBestMove != null) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                color = Color(0xFF45662B),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.clickable { onPlayBestMove(bestUci) }
                            ) {
                                Text(
                                    text = "Play Best",
                                    color = Color(0xFFE7F7D4),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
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

@Composable
fun ClassificationBadgePill(classification: MoveClassification) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(25.dp)
            .clip(CircleShape)
            .background(Color(classification.badgeArgb))
    ) {
        Text(
            text = classification.symbol,
            color = Color(classification.textArgb),
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold
        )
    }
}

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
        color = Color(0xFF1D1B18),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .border(1.dp, Color(0xFF33302A), RoundedCornerShape(10.dp))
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
            drawLine(
                color = Color(0xFF2B2823),
                start = Offset(0f, size.height * 0.25f),
                end = Offset(size.width, size.height * 0.25f),
                strokeWidth = 1f
            )
            drawLine(
                color = Color(0xFF2B2823),
                start = Offset(0f, size.height * 0.75f),
                end = Offset(size.width, size.height * 0.75f),
                strokeWidth = 1f
            )
            drawLine(
                color = Color(0xFF4F4B44),
                start = Offset(0f, midY),
                end = Offset(size.width, midY),
                strokeWidth = 1.6f
            )

            val points = mutableListOf<Offset>()
            val areaPath = Path()
            val linePath = Path()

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
                areaPath.moveTo(points.first().x, midY)
                linePath.moveTo(points.first().x, points.first().y)
                for (pt in points) {
                    areaPath.lineTo(pt.x, pt.y)
                    linePath.lineTo(pt.x, pt.y)
                }
                areaPath.lineTo(points.last().x, midY)
                areaPath.close()

                drawPath(areaPath, color = Color(0xFFF0EDE5).copy(alpha = 0.24f))
                drawPath(
                    linePath,
                    color = Color(0xFFF0EDE5),
                    style = Stroke(width = 2.6f, cap = StrokeCap.Round)
                )
            }

            for ((ply, result) in evaluationsByPly) {
                if (result.classification in listOf(
                        MoveClassification.BRILLIANT,
                        MoveClassification.GREAT,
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
                        color = Color(0xFF161512),
                        radius = 5.8f,
                        center = Offset(x, y)
                    )
                    drawCircle(
                        color = Color(result.classification.badgeArgb),
                        radius = 4.2f,
                        center = Offset(x, y)
                    )
                }
            }

            val cursorX = (currentPly.toFloat() / totalPlies.toFloat()) * size.width
            drawLine(
                color = Color(0xFF9AC76B),
                start = Offset(cursorX, 0f),
                end = Offset(cursorX, size.height),
                strokeWidth = 2.6f
            )
            drawCircle(
                color = Color(0xFF9AC76B),
                radius = 4f,
                center = Offset(cursorX, 4f)
            )
        }
    }
}

@Composable
fun ReviewSummaryCard(
    summary: GameReviewSummary,
    whiteName: String,
    blackName: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color(0xFF24221F),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, Color(0xFF33302B), RoundedCornerShape(10.dp))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                AccuracyBox(name = whiteName, accuracy = summary.whiteAccuracy, isWhite = true)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "GAME REVIEW",
                        color = Color(0xFF9A948A),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${summary.analyzedPlies}/${summary.totalPlies} plies",
                        color = Color(0xFF7D776D),
                        fontSize = 10.sp
                    )
                }
                AccuracyBox(name = blackName, accuracy = summary.blackAccuracy, isWhite = false)
            }

            Spacer(modifier = Modifier.height(10.dp))

            val displayedClasses = listOf(
                MoveClassification.BRILLIANT,
                MoveClassification.GREAT,
                MoveClassification.BEST,
                MoveClassification.EXCELLENT,
                MoveClassification.GOOD,
                MoveClassification.BOOK,
                MoveClassification.INACCURACY,
                MoveClassification.MISTAKE,
                MoveClassification.MISS,
                MoveClassification.BLUNDER
            ).filter { cls ->
                (summary.whiteCounts[cls] ?: 0) > 0 ||
                    (summary.blackCounts[cls] ?: 0) > 0 ||
                    cls in listOf(
                        MoveClassification.BRILLIANT,
                        MoveClassification.BEST,
                        MoveClassification.MISTAKE,
                        MoveClassification.BLUNDER
                    )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                displayedClasses.chunked(2).forEach { pair ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        pair.forEach { cls ->
                            val wCount = summary.whiteCounts[cls] ?: 0
                            val bCount = summary.blackCounts[cls] ?: 0
                            Surface(
                                color = Color(0xFF1A1816),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(18.dp)
                                                .clip(CircleShape)
                                                .background(Color(cls.badgeArgb))
                                        ) {
                                            Text(
                                                text = cls.symbol,
                                                color = Color(cls.textArgb),
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = cls.displayName,
                                            color = Color(0xFFDCD8CE),
                                            fontSize = 11.sp
                                        )
                                    }
                                    Text(
                                        text = "$wCount / $bCount",
                                        color = Color(0xFF9C968B),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AccuracyBox(name: String, accuracy: Double, isWhite: Boolean) {
    Column(horizontalAlignment = if (isWhite) Alignment.Start else Alignment.End) {
        Text(
            text = name,
            color = Color(0xFFBDB7AC),
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Surface(
            color = if (isWhite) Color(0xFFF0EDE6) else Color(0xFF161512),
            shape = RoundedCornerShape(6.dp),
            modifier = Modifier
                .padding(top = 2.dp)
                .border(1.dp, Color(0xFF3E3B35), RoundedCornerShape(6.dp))
        ) {
            Text(
                text = "${"%.1f".format(accuracy)}%",
                color = if (isWhite) Color(0xFF1B1A18) else Color(0xFFF0EDE6),
                fontWeight = FontWeight.ExtraBold,
                fontSize = 15.sp,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
            )
        }
    }
}

private fun formatCompactEval(cpWhite: Int?, mateWhite: Int?): String {
    if (mateWhite != null) {
        return "M${abs(mateWhite)}"
    }
    val cp = cpWhite ?: return "0.0"
    val pawns = abs(cp) / 100.0
    return if (pawns >= 10.0) "%.0f".format(pawns) else "%.1f".format(pawns)
}

private fun buildPvSanPreview(startPos: ChessPosition, pvUci: List<String>?): String {
    if (pvUci.isNullOrEmpty()) return ""
    val sb = StringBuilder()
    var pos = startPos
    for ((idx, uci) in pvUci.take(5).withIndex()) {
        val move = pos.uciToMove(uci) ?: break
        val san = pos.moveToSan(move)
        if (pos.sideToMove == PieceColor.WHITE) {
            sb.append("${pos.fullMoveNumber}. ")
        } else if (idx == 0) {
            sb.append("${pos.fullMoveNumber}... ")
        }
        sb.append(san).append(' ')
        pos = pos.applyMove(move)
    }
    return sb.toString().trim()
}
