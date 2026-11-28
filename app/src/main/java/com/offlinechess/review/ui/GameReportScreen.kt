package com.offlinechess.review.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.offlinechess.review.analysis.GameReviewSummary
import com.offlinechess.review.analysis.MoveClassification
import com.offlinechess.review.analysis.MoveEvaluationResult
import com.offlinechess.review.engine.EngineAvailability

/**
 * Dedicated full-page Chess.com-style Game Report screen showing:
 * - Whole-game accuracy for White and Black
 * - Full per-player count breakdown for every classification (Brilliant, Great, Best,
 *   Excellent, Good, Book, Inaccuracy, Mistake, Miss, Blunder)
 * - Opening / Middlegame / Endgame phase accuracy per player
 * - Evaluation graph and clickable Key Moments to jump straight to any move on the board
 */
@Composable
fun GameReportScreen(
    state: ReviewUiState,
    onBackToBoard: () -> Unit,
    onRunFullReview: () -> Unit,
    onJumpToMove: (Int) -> Unit
) {
    val sortedResults = state.evaluationsByPly.values.sortedBy { it.ply }
    val summary: GameReviewSummary? = state.reviewSummary

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF161512))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Navigation Bar
            Surface(
                color = Color(0xFF1D1B18),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Surface(
                            color = Color(0xFF2B2824),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.clickable(onClick = onBackToBoard)
                        ) {
                            Text(
                                text = "← Board",
                                color = Color(0xFFF3EFE8),
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 8.dp)
                        ) {
                            Text(
                                text = "BRILLIANT ANALYSER",
                                color = Color(0xFF5EC2B6),
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 9.sp,
                                letterSpacing = 0.8.sp,
                                maxLines = 1
                            )
                            Text(
                                text = "Game Report",
                                color = Color(0xFFF5F3EE),
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                maxLines = 1
                            )
                            Text(
                                text = state.openingInfo?.let { "${it.eco} • ${it.name}" } ?: state.gameTitle,
                                color = Color(0xFFA7A197),
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Button(
                            onClick = onRunFullReview,
                            enabled = state.moves.isNotEmpty() && !state.isFullReviewRunning,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF81B64C)),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Text(
                                text = if (state.isFullReviewRunning) "Running" else "Re-Analyze",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                    Divider(color = Color(0xFF2A2723), thickness = 1.dp)
                }
            }

            // Scrollable Report Content
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (state.isFullReviewRunning) {
                    Surface(
                        color = Color(0xFF24221F),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, Color(0xFF3A4D2A), RoundedCornerShape(10.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val progress = if (state.reviewTotalPlies > 0) {
                                state.reviewProgressPly.toFloat() / state.reviewTotalPlies.toFloat()
                            } else 0f
                            Text(
                                text = "Analyzing full game with Stockfish 19: ${state.reviewProgressPly} / ${state.reviewTotalPlies} plies",
                                color = Color(0xFF9AC76B),
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp
                            )
                            LinearProgressIndicator(
                                progress = progress,
                                color = Color(0xFF81B64C),
                                trackColor = Color(0xFF181714),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                            )
                        }
                    }
                }

                if (state.moves.isEmpty() || summary == null) {
                    Surface(
                        color = Color(0xFF24221F),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(24.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "No moves analyzed yet",
                                color = Color(0xFFF3EFE8),
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                            Text(
                                text = "Play moves on the board or import a PGN game, then run analysis to inspect player accuracy and move statistics.",
                                color = Color(0xFFA7A197),
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    // 1. Player Accuracy Comparison Card
                    Surface(
                        color = Color(0xFF24221F),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, Color(0xFF33302B), RoundedCornerShape(12.dp))
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "WHOLE-GAME ACCURACY",
                                color = Color(0xFF9E988E),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                PlayerAccuracyHeroCard(
                                    playerName = state.whitePlayer,
                                    elo = state.whiteElo,
                                    isWhite = true,
                                    accuracy = summary.whiteAccuracy,
                                    moveCount = sortedResults.count { it.isWhiteMove },
                                    modifier = Modifier.weight(1f)
                                )
                                PlayerAccuracyHeroCard(
                                    playerName = state.blackPlayer,
                                    elo = state.blackElo,
                                    isWhite = false,
                                    accuracy = summary.blackAccuracy,
                                    moveCount = sortedResults.count { !it.isWhiteMove },
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            val engineLabel = when (val avail = state.engineAvailability) {
                                is EngineAvailability.Available -> avail.engineName
                                else -> "Offline Engine"
                            }
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(Color(0xFF1A1816))
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = "Result: ${state.resultTag}",
                                    color = Color(0xFFEAE6DC),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "$engineLabel • d${state.analysisSpeed.depth}",
                                    color = Color(0xFF9AC76B),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${summary.analyzedPlies}/${summary.totalPlies} plies",
                                    color = Color(0xFFA7A197),
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }

                    // 2. Game Evaluation Curve
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "EVALUATION TIMELINE (TAP TO JUMP)",
                            color = Color(0xFF9E988E),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        EvaluationSparklineGraph(
                            totalPlies = state.moves.size,
                            currentPly = state.currentPly,
                            cpTimeline = state.evalWhiteCpTimeline,
                            mateTimeline = state.evalMateTimeline,
                            evaluationsByPly = state.evaluationsByPly,
                            onSelectPly = onJumpToMove,
                            modifier = Modifier.height(64.dp)
                        )
                    }

                    // 3. Per-Player Move Classification Breakdown Table
                    Surface(
                        color = Color(0xFF24221F),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, Color(0xFF33302B), RoundedCornerShape(12.dp))
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "CLASSIFICATION",
                                    color = Color(0xFF9E988E),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1.7f)
                                )
                                Text(
                                    text = "White",
                                    color = Color(0xFFF3EFE8),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.weight(0.65f)
                                )
                                Text(
                                    text = "Black",
                                    color = Color(0xFFC5C0B6),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.weight(0.65f)
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            Divider(color = Color(0xFF322F2A), thickness = 1.dp)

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

                            allCategories.forEachIndexed { idx, cls ->
                                val wCount = summary.whiteCounts[cls] ?: 0
                                val bCount = summary.blackCounts[cls] ?: 0
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1.7f)
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(22.dp)
                                                .clip(CircleShape)
                                                .background(Color(cls.badgeArgb))
                                        ) {
                                            Text(
                                                text = cls.symbol,
                                                color = Color(cls.textArgb),
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = cls.displayName,
                                            color = Color(0xFFF0EDE6),
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 13.sp
                                        )
                                    }

                                    Text(
                                        text = wCount.toString(),
                                        color = if (wCount > 0) Color(cls.badgeArgb) else Color(0xFF6B665E),
                                        fontWeight = if (wCount > 0) FontWeight.ExtraBold else FontWeight.Normal,
                                        fontSize = 14.sp,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.weight(0.65f)
                                    )

                                    Text(
                                        text = bCount.toString(),
                                        color = if (bCount > 0) Color(cls.badgeArgb) else Color(0xFF6B665E),
                                        fontWeight = if (bCount > 0) FontWeight.ExtraBold else FontWeight.Normal,
                                        fontSize = 14.sp,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.weight(0.65f)
                                    )
                                }
                                if (idx < allCategories.lastIndex) {
                                    Divider(color = Color(0xFF2B2824), thickness = 0.75.dp)
                                }
                            }
                        }
                    }

                    // 4. Phase Accuracy Breakdown (Opening / Middlegame / Endgame)
                    PhaseAccuracyCard(results = sortedResults)

                    // 5. Key Moments List (Brilliant, Great, Mistakes, Misses, Blunders)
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
                            color = Color(0xFF24221F),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, Color(0xFF33302B), RoundedCornerShape(12.dp))
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "KEY MOMENTS (TAP TO REVIEW)",
                                    color = Color(0xFF9E988E),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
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
    }
}

@Composable
private fun PlayerAccuracyHeroCard(
    playerName: String,
    elo: String?,
    isWhite: Boolean,
    accuracy: Double,
    moveCount: Int,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (isWhite) Color(0xFFF2EFE9) else Color(0xFF181714),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier.border(
            1.dp,
            if (isWhite) Color(0xFFDAD4C8) else Color(0xFF3B3732),
            RoundedCornerShape(10.dp)
        )
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = if (isWhite) "WHITE" else "BLACK",
                color = if (isWhite) Color(0xFF6B655B) else Color(0xFF9A948A),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (elo != null) "$playerName ($elo)" else playerName,
                color = if (isWhite) Color(0xFF1B1A18) else Color(0xFFF5F3EE),
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${"%.1f".format(accuracy)}%",
                color = accuracyAccentColor(accuracy, isWhite),
                fontWeight = FontWeight.ExtraBold,
                fontSize = 25.sp
            )
            LinearProgressIndicator(
                progress = (accuracy / 100.0).toFloat().coerceIn(0f, 1f),
                color = accuracyAccentColor(accuracy, isWhite),
                trackColor = if (isWhite) Color(0xFFDAD4C8) else Color(0xFF2B2823),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp))
            )
            Text(
                text = "${accuracyDescriptor(accuracy)} • $moveCount moves",
                color = if (isWhite) Color(0xFF5A554C) else Color(0xFFA7A197),
                fontSize = 11.sp
            )
        }
    }
}

@Composable
private fun PhaseAccuracyCard(results: List<MoveEvaluationResult>) {
    val opening = results.filter { it.ply <= 16 }
    val middlegame = results.filter { it.ply in 17..48 }
    val endgame = results.filter { it.ply > 48 }

    val phases = listOfNotNull(
        opening.takeIf { it.isNotEmpty() }?.let { "Opening" to it },
        middlegame.takeIf { it.isNotEmpty() }?.let { "Middlegame" to it },
        endgame.takeIf { it.isNotEmpty() }?.let { "Endgame" to it }
    )
    if (phases.isEmpty()) return

    Surface(
        color = Color(0xFF24221F),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Color(0xFF33302B), RoundedCornerShape(12.dp))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "PHASE ACCURACY",
                color = Color(0xFF9E988E),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
            phases.forEach { (label, phaseMoves) ->
                val wMoves = phaseMoves.filter { it.isWhiteMove }
                val bMoves = phaseMoves.filter { !it.isWhiteMove }
                val wText = if (wMoves.isEmpty()) "—" else "${"%.1f".format(wMoves.map { it.moveAccuracy }.average())}%"
                val bText = if (bMoves.isEmpty()) "—" else "${"%.1f".format(bMoves.map { it.moveAccuracy }.average())}%"

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = label,
                        color = Color(0xFFDCD8CE),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1.4f)
                    )
                    Text(
                        text = wText,
                        color = Color(0xFFF3EFE8),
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
}

@Composable
private fun KeyMomentRow(
    item: MoveEvaluationResult,
    onClick: () -> Unit
) {
    val moveNum = (item.ply + 1) / 2
    val prefix = if (item.isWhiteMove) "$moveNum." else "$moveNum..."

    Surface(
        color = Color(0xFF1A1816),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            ClassificationBadgePill(item.classification)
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

private fun accuracyAccentColor(accuracy: Double, isWhite: Boolean): Color = when {
    accuracy >= 90.0 -> Color(0xFF5C9A34)
    accuracy >= 75.0 -> if (isWhite) Color(0xFF2E5C27) else Color(0xFF9AC76B)
    accuracy >= 60.0 -> Color(0xFFD98B26)
    else -> Color(0xFFCA3431)
}

private fun accuracyDescriptor(accuracy: Double): String = when {
    accuracy >= 93.0 -> "Brilliant precision"
    accuracy >= 85.0 -> "Strong play"
    accuracy >= 72.0 -> "Solid game"
    accuracy >= 58.0 -> "Mixed tactics"
    else -> "Critical errors"
}
