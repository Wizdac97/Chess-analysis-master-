package com.offlinechess.review.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.offlinechess.review.analysis.GameReviewSummary
import com.offlinechess.review.analysis.MoveClassification
import com.offlinechess.review.analysis.MoveEvaluationResult
import com.offlinechess.review.chess.Piece
import com.offlinechess.review.chess.PieceColor
import com.offlinechess.review.chess.PieceType
import com.offlinechess.review.engine.EngineAvailability
import com.offlinechess.review.ui.ChessPieceRenderer.drawPiece

/**
 * Chess.com-style Game Report overview screen featuring:
 * - Split dark/white Evaluation Timeline at top (tap to jump to move)
 * - Players & Accuracy pill cards with winner green highlight ring
 * - Center-badged 10-category move classification count table
 * - Expandable chevron revealing Phase Accuracy, Engine/Depth params, and Key Moments
 * - Prominent sticky green "Start Review" CTA at bottom
 */
@Composable
fun GameReportScreen(
    state: ReviewUiState,
    onBackToBoard: () -> Unit,
    onStartReview: () -> Unit,
    onJumpToMove: (Int) -> Unit,
    onOpenGames: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val sortedResults = state.evaluationsByPly.values.sortedBy { it.ply }
    val summary: GameReviewSummary? = state.reviewSummary
    var showExtraDetails by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF262421))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top Navigation Bar matching ChessReviewScreen
        ChessComTopBar(
            title = "Game Review",
            onBack = onBackToBoard,
            onOpenGames = onOpenGames,
            onOpenSettings = onOpenSettings
        )

        // Main Scrollable Report Content
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (state.isFullReviewRunning) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    val progress = if (state.reviewTotalPlies > 0) {
                        state.reviewProgressPly.toFloat() / state.reviewTotalPlies.toFloat()
                    } else 0f
                    LinearProgressIndicator(
                        progress = progress,
                        color = Color(0xFF81B64C),
                        trackColor = Color(0xFF1A1816),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                    )
                    Text(
                        text = "Analyzing with Stockfish 19 (d${state.analysisSpeed.depth}): ${state.reviewProgressPly} / ${state.reviewTotalPlies} plies",
                        color = Color(0xFF9AC76B),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (state.moves.isEmpty() || summary == null) {
                Surface(
                    color = Color(0xFF302E2B),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "No moves analyzed yet",
                            color = Color(0xFFF5F3EE),
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        Text(
                            text = "Play moves on the board or load a PGN game, then tap Start Review to calculate accuracy and move classifications.",
                            color = Color(0xFFB3ADA2),
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                // 1. Evaluation Curve Card at Top
                EvaluationSparklineGraph(
                    totalPlies = state.moves.size,
                    currentPly = state.currentPly,
                    cpTimeline = state.evalWhiteCpTimeline,
                    mateTimeline = state.evalMateTimeline,
                    evaluationsByPly = state.evaluationsByPly,
                    onSelectPly = onJumpToMove,
                    modifier = Modifier.height(72.dp)
                )

                val whiteHighlight = when (state.resultTag) {
                    "1-0" -> true
                    "0-1" -> false
                    else -> summary.whiteAccuracy >= summary.blackAccuracy
                }
                val blackHighlight = when (state.resultTag) {
                    "0-1" -> true
                    "1-0" -> false
                    else -> summary.blackAccuracy > summary.whiteAccuracy
                }

                // 2. Players Row (Label left + White & Black Avatars)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Players",
                        color = Color(0xFFDAD6CE),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1.05f)
                    )
                    PlayerAvatarColumn(
                        name = state.whitePlayer,
                        isWhite = true,
                        highlighted = whiteHighlight,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    PlayerAvatarColumn(
                        name = state.blackPlayer,
                        isWhite = false,
                        highlighted = blackHighlight,
                        modifier = Modifier.weight(1f)
                    )
                }

                // 3. Accuracy Row (Label left + White Pill & Black Dark Pill)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Accuracy",
                        color = Color(0xFFDAD6CE),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1.05f)
                    )
                    Surface(
                        color = Color(0xFFFFFFFF),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "%.1f".format(summary.whiteAccuracy),
                                color = Color(0xFF23211E),
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 18.sp
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Surface(
                        color = Color(0xFF3C3935),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "%.1f".format(summary.blackAccuracy),
                                color = Color(0xFFFFFFFF),
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 18.sp
                            )
                        }
                    }
                }

                Divider(color = Color(0xFF383531), thickness = 1.dp)

                // 4. Exact 4-Column Center-Badged Classification Breakdown Table
                val allCategories = listOf(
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
                )

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    allCategories.forEach { cls ->
                        val wCount = summary.whiteCounts[cls] ?: 0
                        val bCount = summary.blackCounts[cls] ?: 0
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = cls.displayName,
                                color = Color(0xFFE7E4DC),
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                modifier = Modifier.weight(1.1f)
                            )
                            Text(
                                text = wCount.toString(),
                                color = Color(cls.badgeArgb),
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 17.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(0.75f)
                            )
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.weight(0.45f)
                            ) {
                                ClassificationBadgePill(classification = cls, size = 25.dp)
                            }
                            Text(
                                text = bCount.toString(),
                                color = Color(cls.badgeArgb),
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 17.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(0.75f)
                            )
                        }
                    }
                }

                // 5. Expandable Chevron for Phase Accuracy, Engine Params & Key Moments
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { showExtraDetails = !showExtraDetails }
                        .padding(vertical = 8.dp)
                ) {
                    Canvas(modifier = Modifier.size(width = 22.dp, height = 12.dp)) {
                        val w = size.width
                        val h = size.height
                        val p = Path().apply {
                            if (showExtraDetails) {
                                moveTo(0f, h * 0.8f)
                                lineTo(w * 0.5f, h * 0.2f)
                                lineTo(w, h * 0.8f)
                            } else {
                                moveTo(0f, h * 0.2f)
                                lineTo(w * 0.5f, h * 0.8f)
                                lineTo(w, h * 0.2f)
                            }
                        }
                        drawPath(
                            p,
                            color = Color(0xFFB3ADA2),
                            style = Stroke(width = 3.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }
                }

                if (showExtraDetails) {
                    val engineLabel = when (val avail = state.engineAvailability) {
                        is EngineAvailability.Available -> avail.engineName
                        else -> "Offline Engine"
                    }
                    Surface(
                        color = Color(0xFF1F1D1A),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = state.openingInfo?.let { "${it.eco} • ${it.name}" } ?: state.gameTitle,
                                color = Color(0xFFF5F3EE),
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            Text(
                                text = "$engineLabel (d${state.analysisSpeed.depth}) • Result: ${state.resultTag} • ${summary.analyzedPlies}/${summary.totalPlies} plies",
                                color = Color(0xFF9AC76B),
                                fontSize = 11.sp
                            )
                            PhaseAccuracySection(results = sortedResults)
                        }
                    }

                    val keyMoments = sortedResults.filter {
                        it.classification in listOf(
                            MoveClassification.BRILLIANT,
                            MoveClassification.GREAT,
                            MoveClassification.MISTAKE,
                            MoveClassification.MISS,
                            MoveClassification.BLUNDER
                        )
                    }
                    if (keyMoments.isNotEmpty()) {
                        Surface(
                            color = Color(0xFF1F1D1A),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Key Moments (Tap to Review)",
                                    color = Color(0xFFBDB7AC),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                                keyMoments.forEach { item ->
                                    KeyMomentRow(item = item, onClick = { onJumpToMove(item.ply) })
                                }
                            }
                        }
                    }
                }
            }
        }

        // Sticky Bottom Prominent Green "Start Review" CTA
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF262421))
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Button(
                onClick = onStartReview,
                enabled = state.moves.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF81B64C)),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(vertical = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text(
                    text = if (state.isFullReviewRunning) "Analyzing Game…" else "Start Review",
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 18.sp,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun PlayerAvatarColumn(
    name: String,
    isWhite: Boolean,
    highlighted: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
    ) {
        Text(
            text = name,
            color = Color(0xFFF3F0EA),
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(72.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFFE7E5E0))
                .border(
                    width = if (highlighted) 3.dp else 0.dp,
                    color = if (highlighted) Color(0xFF81B64C) else Color.Transparent,
                    shape = RoundedCornerShape(8.dp)
                )
        ) {
            Canvas(modifier = Modifier.size(56.dp)) {
                drawPiece(
                    piece = Piece(
                        color = if (isWhite) PieceColor.WHITE else PieceColor.BLACK,
                        type = PieceType.PAWN
                    ),
                    topLeft = Offset.Zero,
                    squareSize = size.minDimension
                )
            }
        }
    }
}

@Composable
private fun PhaseAccuracySection(results: List<MoveEvaluationResult>) {
    val opening = results.filter { it.ply <= 16 }
    val middlegame = results.filter { it.ply in 17..48 }
    val endgame = results.filter { it.ply > 48 }

    val phases = listOfNotNull(
        opening.takeIf { it.isNotEmpty() }?.let { "Opening" to it },
        middlegame.takeIf { it.isNotEmpty() }?.let { "Middlegame" to it },
        endgame.takeIf { it.isNotEmpty() }?.let { "Endgame" to it }
    )
    if (phases.isEmpty()) return

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Divider(color = Color(0xFF33302B), thickness = 0.75.dp)
        Text(
            text = "Phase Accuracy (White / Black)",
            color = Color(0xFFB3ADA2),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
        phases.forEach { (label, phaseMoves) ->
            val wMoves = phaseMoves.filter { it.isWhiteMove }
            val bMoves = phaseMoves.filter { !it.isWhiteMove }
            val wText = if (wMoves.isEmpty()) "—" else "%.1f".format(wMoves.map { it.moveAccuracy }.average())
            val bText = if (bMoves.isEmpty()) "—" else "%.1f".format(bMoves.map { it.moveAccuracy }.average())
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = label,
                    color = Color(0xFFDCD8CE),
                    fontSize = 12.sp,
                    modifier = Modifier.weight(1.4f)
                )
                Text(
                    text = wText,
                    color = Color(0xFFF5F3EE),
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(0.8f)
                )
                Text(
                    text = bText,
                    color = Color(0xFFC5C0B6),
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(0.8f)
                )
            }
        }
    }
}

@Composable
private fun KeyMomentRow(
    item: MoveEvaluationResult,
    onClick: () -> Unit
) {
    val moveNum = (item.ply + 1) / 2
    val prefix = if (item.isWhiteMove) "$moveNum." else "$moveNum..."

    Surface(
        color = Color(0xFF282623),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            ClassificationBadgePill(item.classification, size = 22.dp)
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "$prefix ${item.san} • ${item.classification.displayName}",
                    color = Color(0xFFF5F3EE),
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
                Text(
                    text = item.explanation,
                    color = Color(0xFFA7A197),
                    fontSize = 11.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
