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
import java.util.Locale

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
    onOpenSettings: () -> Unit,
    onOpenAppearance: (() -> Unit)? = null,
    onSaveGame: (() -> Unit)? = null,
    onCancelReview: (() -> Unit)? = null,
    onShareReport: (() -> Unit)? = null
) {
    val sortedResults = state.evaluationsByPly.values.sortedBy { it.ply }
    val summary: GameReviewSummary? = state.reviewSummary
    var showExtraDetails by remember { mutableStateOf(false) }
    val activeEngineName = (state.engineAvailability as? EngineAvailability.Available)?.engineName ?: "Stockfish"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ChessDesignTokens.BgApp)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top Navigation Bar matching ChessReviewScreen
        ChessComTopBar(
            title = "Game Review",
            onBack = onBackToBoard,
            onOpenGames = onOpenGames,
            onOpenSettings = onOpenSettings,
            onOpenAppearance = onOpenAppearance,
            showSaveAction = state.canSaveCurrentGame && onSaveGame != null,
            isSaved = state.isCurrentGameSaved,
            onSaveGame = onSaveGame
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
                        color = ChessDesignTokens.AccentGreen,
                        trackColor = ChessDesignTokens.SurfaceRecessed,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Analyzing with $activeEngineName (d${state.analysisSpeed.depth}): ${state.reviewProgressPly} / ${state.reviewTotalPlies} plies",
                            color = ChessDesignTokens.AccentGreenHighlight,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            style = ChessDesignTokens.TabularStyle,
                            modifier = Modifier.weight(1f)
                        )
                        if (onCancelReview != null) {
                            Text(
                                text = "Pause",
                                color = ChessDesignTokens.TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clickable(onClick = onCancelReview)
                                    .padding(start = 10.dp)
                            )
                        }
                    }
                }
            }

            if (state.moves.isEmpty() || summary == null) {
                Surface(
                    color = ChessDesignTokens.SurfaceElevated,
                    shape = ChessDesignTokens.CardShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ChessDesignTokens.BorderSubtle, ChessDesignTokens.CardShape)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "No moves analyzed yet",
                            color = ChessDesignTokens.TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        Text(
                            text = "Play moves on the board or load a PGN game, then tap Start Review to calculate accuracy and move classifications.",
                            color = ChessDesignTokens.TextSecondary,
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
                        pieceSet = state.pieceSet,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    PlayerAvatarColumn(
                        name = state.blackPlayer,
                        isWhite = false,
                        highlighted = blackHighlight,
                        pieceSet = state.pieceSet,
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
                        color = ChessDesignTokens.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1.05f)
                    )
                    Surface(
                        color = ChessDesignTokens.TextWhite,
                        shape = ChessDesignTokens.ButtonShape,
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = String.format(Locale.US, "%.1f", summary.whiteAccuracy),
                                color = ChessDesignTokens.CoachBubbleText,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 18.sp,
                                style = ChessDesignTokens.TabularStyle
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Surface(
                        color = ChessDesignTokens.SurfaceElevated,
                        shape = ChessDesignTokens.ButtonShape,
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .border(1.dp, ChessDesignTokens.BorderSubtle, ChessDesignTokens.ButtonShape)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = String.format(Locale.US, "%.1f", summary.blackAccuracy),
                                color = ChessDesignTokens.TextWhite,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 18.sp,
                                style = ChessDesignTokens.TabularStyle
                            )
                        }
                    }
                }

                Divider(color = ChessDesignTokens.BorderSubtle, thickness = 1.dp)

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
                                color = ChessDesignTokens.TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                modifier = Modifier.weight(1.1f)
                            )
                            Text(
                                text = wCount.toString(),
                                color = Color(cls.badgeArgb),
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 17.sp,
                                style = ChessDesignTokens.TabularStyle,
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
                                style = ChessDesignTokens.TabularStyle,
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
                        color = ChessDesignTokens.SurfaceRecessed,
                        shape = ChessDesignTokens.CardShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, ChessDesignTokens.BorderSubtle, ChessDesignTokens.CardShape)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = state.openingInfo?.let { "${it.eco} • ${it.name}" } ?: state.gameTitle,
                                color = ChessDesignTokens.TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            Text(
                                text = "$engineLabel (d${state.analysisSpeed.depth}) • Result: ${state.resultTag} • ${summary.analyzedPlies}/${summary.totalPlies} plies",
                                color = ChessDesignTokens.AccentGreenHighlight,
                                fontSize = 11.sp,
                                style = ChessDesignTokens.TabularStyle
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
                            color = ChessDesignTokens.SurfaceRecessed,
                            shape = ChessDesignTokens.CardShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, ChessDesignTokens.BorderSubtle, ChessDesignTokens.CardShape)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Key Moments (Tap to Review)",
                                    color = ChessDesignTokens.TextSecondary,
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

        // Sticky Bottom Prominent Green "Start Review" + Optional "Share" CTA
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .background(ChessDesignTokens.BgApp)
                .border(0.5.dp, ChessDesignTokens.BorderSubtle.copy(alpha = 0.6f))
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            if (onShareReport != null && state.moves.isNotEmpty()) {
                TactileBevelButton(
                    onClick = onShareReport,
                    isPrimary = false,
                    height = 50.dp,
                    bevelDepth = 2.5.dp,
                    borderStroke = androidx.compose.foundation.BorderStroke(1.dp, ChessDesignTokens.BorderSubtle),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "Share",
                        color = ChessDesignTokens.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        maxLines = 1
                    )
                }
            }
            TactileBevelButton(
                onClick = onStartReview,
                enabled = state.moves.isNotEmpty(),
                isPrimary = true,
                height = 50.dp,
                bevelDepth = 3.5.dp,
                contentPadding = PaddingValues(vertical = 8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = if (state.isFullReviewRunning) "Analyzing Game…" else "Start Review",
                    color = ChessDesignTokens.TextWhite,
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
    pieceSet: PieceSet = PieceSet.DEFAULT,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
    ) {
        Text(
            text = name,
            color = ChessDesignTokens.TextPrimary,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(72.dp)
                .clip(ChessDesignTokens.ButtonShape)
                .background(if (isWhite) Color(0xFF332F2A) else ChessDesignTokens.SurfaceElevated)
                .border(
                    width = if (highlighted) 2.5.dp else 1.dp,
                    color = if (highlighted) ChessDesignTokens.AccentGold else ChessDesignTokens.BorderSubtle,
                    shape = ChessDesignTokens.ButtonShape
                )
        ) {
            Canvas(modifier = Modifier.size(56.dp)) {
                drawPiece(
                    piece = Piece(
                        color = if (isWhite) PieceColor.WHITE else PieceColor.BLACK,
                        type = PieceType.KING
                    ),
                    topLeft = Offset.Zero,
                    squareSize = size.minDimension,
                    pieceSet = pieceSet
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
        Divider(color = ChessDesignTokens.BorderSubtle, thickness = 0.75.dp)
        Text(
            text = "Phase Accuracy (White / Black)",
            color = ChessDesignTokens.TextSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
        phases.forEach { (label, phaseMoves) ->
            val wMoves = phaseMoves.filter { it.isWhiteMove }
            val bMoves = phaseMoves.filter { !it.isWhiteMove }
            val wText = if (wMoves.isEmpty()) "—" else String.format(Locale.US, "%.1f", wMoves.map { it.moveAccuracy }.average())
            val bText = if (bMoves.isEmpty()) "—" else String.format(Locale.US, "%.1f", bMoves.map { it.moveAccuracy }.average())
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = label,
                    color = ChessDesignTokens.SecondaryButtonText,
                    fontSize = 12.sp,
                    modifier = Modifier.weight(1.4f)
                )
                Text(
                    text = wText,
                    color = ChessDesignTokens.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    style = ChessDesignTokens.TabularStyle,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(0.8f)
                )
                Text(
                    text = bText,
                    color = ChessDesignTokens.TextSecondary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    style = ChessDesignTokens.TabularStyle,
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
    val haptics = rememberChessHaptics()
    val moveNum = (item.ply + 1) / 2
    val prefix = if (item.isWhiteMove) "$moveNum." else "$moveNum..."

    Surface(
        color = ChessDesignTokens.SurfaceElevated,
        shape = ChessDesignTokens.ButtonShape,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ChessDesignTokens.BorderSubtle, ChessDesignTokens.ButtonShape)
            .clickable {
                haptics.tap()
                onClick()
            }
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
                    color = ChessDesignTokens.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    style = ChessDesignTokens.TabularStyle
                )
                Text(
                    text = item.explanation,
                    color = ChessDesignTokens.TextSecondary,
                    fontSize = 11.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
