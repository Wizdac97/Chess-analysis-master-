package com.offlinechess.review.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.offlinechess.review.chess.GameStatus
import com.offlinechess.review.chess.PieceColor
import com.offlinechess.review.engine.EngineAvailability

@Composable
fun ChessReviewScreen(
    viewModel: ChessReviewViewModel,
    onPasteFromClipboard: () -> String?,
    onPickPgnFile: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()

    var showImportDialog by remember { mutableStateOf(false) }
    var showSamplesDialog by remember { mutableStateOf(false) }
    var showEngineDialog by remember { mutableStateOf(false) }
    var showSummaryPanel by remember { mutableStateOf(false) }

    val activeNode = state.moves.getOrNull(state.currentPly - 1)
    val activeEval = if (state.currentPly > 0) state.evaluationsByPly[state.currentPly] else null

    val topIsWhite = state.isFlipped
    val topName = if (topIsWhite) state.whitePlayer else state.blackPlayer
    val topElo = if (topIsWhite) state.whiteElo else state.blackElo
    val bottomName = if (topIsWhite) state.blackPlayer else state.whitePlayer
    val bottomElo = if (topIsWhite) state.blackElo else state.whiteElo

    val topClock = if (topIsWhite) {
        lastClockForSide(state.moves, state.currentPly, true)
    } else {
        lastClockForSide(state.moves, state.currentPly, false)
    }
    val bottomClock = if (topIsWhite) {
        lastClockForSide(state.moves, state.currentPly, false)
    } else {
        lastClockForSide(state.moves, state.currentPly, true)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF161512))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // 1. Header Bar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = state.gameTitle,
                    color = Color(0xFFF5F3EE),
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val openingText = state.openingInfo?.let {
                    listOf(it.eco, it.name).filter { part -> part.isNotBlank() }.joinToString(" • ")
                } ?: "Offline Chess Analyzer"
                Text(
                    text = openingText,
                    color = Color(0xFFA7A197),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(6.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                HeaderActionChip(
                    label = when (state.engineAvailability) {
                        is EngineAvailability.Available -> "SF"
                        is EngineAvailability.Unavailable -> "No SF"
                        null -> "..."
                    },
                    accentColor = if (state.engineAvailability is EngineAvailability.Available) {
                        Color(0xFF769656)
                    } else {
                        Color(0xFFE6912C)
                    },
                    onClick = { showEngineDialog = true }
                )
                HeaderActionChip(
                    label = "Samples",
                    onClick = { showSamplesDialog = true }
                )
                HeaderActionChip(
                    label = "Import PGN",
                    accentColor = Color(0xFF426A8C),
                    onClick = { showImportDialog = true }
                )
            }
        }

        // Optional status / warning / variation banner
        if (state.statusBannerMessage != null || state.isBranchedVariation) {
            Surface(
                color = Color(0xFF2B2720),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = state.statusBannerMessage
                            ?: "Exploring custom variation from move ${(state.currentPly + 1) / 2}",
                        color = Color(0xFFE7DFCF),
                        fontSize = 11.sp,
                        modifier = Modifier.weight(1f)
                    )
                    if (state.isBranchedVariation) {
                        Text(
                            text = "Return to Game",
                            color = Color(0xFF9AC76B),
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            modifier = Modifier
                                .clickable { viewModel.returnToMainlineGame() }
                                .padding(start = 8.dp)
                        )
                    } else {
                        Text(
                            text = "Dismiss",
                            color = Color(0xFFA7A197),
                            fontSize = 11.sp,
                            modifier = Modifier
                                .clickable { viewModel.dismissBanner() }
                                .padding(start = 8.dp)
                        )
                    }
                }
            }
        }

        // 2. Top Player Strip
        PlayerHeaderBar(
            name = topName,
            elo = topElo,
            isWhite = topIsWhite,
            isTurn = (state.currentPosition.sideToMove == PieceColor.WHITE) == topIsWhite,
            clockText = topClock,
            statusBadge = if (state.gameStatus != GameStatus.IN_PROGRESS &&
                (state.currentPosition.sideToMove == PieceColor.WHITE) == topIsWhite
            ) statusLabel(state.gameStatus) else null
        )

        // 3. Board + Real-Time Evaluation Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.085f),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            EvaluationBar(
                scoreCpWhite = state.liveEval?.scoreCpWhite ?: activeEval?.scoreCpWhiteAfter,
                mateWhite = state.liveEval?.mateWhite ?: activeEval?.mateWhiteAfter,
                isFlipped = state.isFlipped,
                modifier = Modifier.fillMaxHeight()
            )

            ChessBoardView(
                position = state.currentPosition,
                lastMove = activeNode?.move,
                lastMoveClassification = activeEval?.classification,
                bestMoveUci = state.liveEval?.bestMoveUci,
                secondMoveUci = state.liveEval?.secondLine?.bestMoveUci,
                showBestMoveArrow = state.showBestMoveArrow,
                isFlipped = state.isFlipped,
                boardTheme = state.boardTheme,
                onMoveAttempt = { from, to -> viewModel.tryUserMove(from, to) },
                modifier = Modifier.weight(1f)
            )
        }

        // 4. Bottom Player Strip
        PlayerHeaderBar(
            name = bottomName,
            elo = bottomElo,
            isWhite = !topIsWhite,
            isTurn = (state.currentPosition.sideToMove == PieceColor.WHITE) != topIsWhite,
            clockText = bottomClock,
            statusBadge = if (state.gameStatus != GameStatus.IN_PROGRESS &&
                (state.currentPosition.sideToMove == PieceColor.WHITE) != topIsWhite
            ) statusLabel(state.gameStatus) else null
        )

        // 5. Real-Time Coach & Classification Explanation Banner
        MoveCoachBanner(
            currentMoveSan = activeNode?.san,
            currentPly = state.currentPly,
            moveEval = activeEval,
            liveEval = state.liveEval,
            position = state.currentPosition,
            onPlayBestMove = { bestUci ->
                val mv = state.currentPosition.uciToMove(bestUci)
                if (mv != null) viewModel.tryUserMove(mv.from, mv.to)
            }
        )

        // 6. Full-Game Review Progress Bar (when active)
        if (state.isFullReviewRunning) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                val progress = if (state.reviewTotalPlies > 0) {
                    state.reviewProgressPly.toFloat() / state.reviewTotalPlies.toFloat()
                } else 0f
                LinearProgressIndicator(
                    progress = progress,
                    color = Color(0xFF81B64C),
                    trackColor = Color(0xFF2D2A26),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                )
                Text(
                    text = "Analyzing game with Stockfish: ${state.reviewProgressPly} / ${state.reviewTotalPlies} plies",
                    color = Color(0xFF9AC76B),
                    fontSize = 11.sp
                )
            }
        }

        // 7. Evaluation Graph across the game
        EvaluationSparklineGraph(
            totalPlies = state.moves.size,
            currentPly = state.currentPly,
            cpTimeline = state.evalWhiteCpTimeline,
            mateTimeline = state.evalMateTimeline,
            evaluationsByPly = state.evaluationsByPly,
            onSelectPly = { viewModel.jumpToPly(it) }
        )

        // 8. Horizontal Move List with Inline Classification Badges
        MoveListStrip(
            moves = state.moves,
            currentPly = state.currentPly,
            evaluationsByPly = state.evaluationsByPly,
            onSelectPly = { viewModel.jumpToPly(it) }
        )

        // 9. Navigation & Playback Controls
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            NavButton(label = "|<", enabled = state.currentPly > 0, modifier = Modifier.weight(1f)) {
                viewModel.jumpToStart()
            }
            NavButton(label = "<", enabled = state.currentPly > 0, modifier = Modifier.weight(1f)) {
                viewModel.stepBackward()
            }
            NavButton(
                label = if (state.isAutoPlaying) "Pause" else "Play",
                enabled = state.moves.isNotEmpty(),
                highlighted = state.isAutoPlaying,
                modifier = Modifier.weight(1.2f)
            ) {
                viewModel.toggleAutoPlay()
            }
            NavButton(label = ">", enabled = state.currentPly < state.moves.size, modifier = Modifier.weight(1f)) {
                viewModel.stepForward()
            }
            NavButton(label = ">|", enabled = state.currentPly < state.moves.size, modifier = Modifier.weight(1f)) {
                viewModel.jumpToEnd()
            }
        }

        // 10. Review Actions Row
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Button(
                onClick = { viewModel.startFullGameReview() },
                enabled = state.moves.isNotEmpty() && !state.isFullReviewRunning,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF769656)),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.weight(1.4f)
            ) {
                Text(
                    text = if (state.isFullReviewRunning) "Analyzing…" else "Game Review",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }
            ToggleToolButton(
                label = "Flip",
                active = state.isFlipped,
                modifier = Modifier.weight(0.8f)
            ) { viewModel.toggleFlipBoard() }
            ToggleToolButton(
                label = "Arrows",
                active = state.showBestMoveArrow,
                modifier = Modifier.weight(0.9f)
            ) { viewModel.toggleBestMoveArrow() }
            ToggleToolButton(
                label = if (state.playVsEngine) "vs SF" else "Board",
                active = state.playVsEngine,
                modifier = Modifier.weight(0.9f)
            ) { viewModel.togglePlayVsEngine() }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            ToggleToolButton(
                label = "New Board",
                active = false,
                modifier = Modifier.weight(1f)
            ) { viewModel.startNewFreeBoard() }
            ToggleToolButton(
                label = if (showSummaryPanel) "Hide Report" else "Accuracy Report",
                active = showSummaryPanel,
                modifier = Modifier.weight(1.4f)
            ) { showSummaryPanel = !showSummaryPanel }
        }

        // 11. Collapsible Chess.com-style Game Review Report
        val summary = state.reviewSummary
        if ((showSummaryPanel || (!state.isFullReviewRunning && summary != null && summary.analyzedPlies == state.moves.size && state.moves.isNotEmpty())) && summary != null) {
            ReviewSummaryCard(
                summary = summary,
                whiteName = state.whitePlayer,
                blackName = state.blackPlayer
            )
        }
    }

    // Dialogs
    state.pendingPromotion?.let {
        PromotionPickerDialog(
            color = state.currentPosition.sideToMove,
            onSelect = { viewModel.confirmPromotion(it) },
            onDismiss = { viewModel.cancelPromotion() }
        )
    }

    if (showImportDialog) {
        ImportPgnDialog(
            onDismiss = { showImportDialog = false },
            onImportText = { viewModel.importPgnText(it, "Pasted PGN") },
            onPasteFromClipboard = onPasteFromClipboard,
            onPickPgnFile = onPickPgnFile
        )
    }

    if (showSamplesDialog) {
        SamplesDialog(
            onDismiss = { showSamplesDialog = false },
            onSelectSample = { viewModel.loadSampleGame(it.pgn) }
        )
    }

    if (state.pendingImportedGames.isNotEmpty()) {
        MultiGamePickerDialog(
            games = state.pendingImportedGames,
            onSelect = { viewModel.selectPendingImportedGame(it) },
            onDismiss = { viewModel.dismissPendingGamesPicker() }
        )
    }

    if (showEngineDialog) {
        EngineInfoDialog(
            availability = state.engineAvailability,
            analysisSpeed = state.analysisSpeed,
            onCycleSpeed = { viewModel.cycleAnalysisSpeed() },
            onCycleTheme = { viewModel.cycleBoardTheme() },
            onDismiss = { showEngineDialog = false }
        )
    }
}

@Composable
private fun HeaderActionChip(
    label: String,
    accentColor: Color = Color(0xFF2D2A26),
    onClick: () -> Unit
) {
    Surface(
        color = accentColor,
        shape = RoundedCornerShape(7.dp),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            color = Color(0xFFF5F3EE),
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun PlayerHeaderBar(
    name: String,
    elo: String?,
    isWhite: Boolean,
    isTurn: Boolean,
    clockText: String?,
    statusBadge: String?
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(7.dp))
            .background(Color(0xFF211F1C))
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(if (isWhite) Color(0xFFF2EFE9) else Color(0xFF33312E))
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (elo != null) "$name ($elo)" else name,
                color = if (isTurn) Color(0xFFF7F4EC) else Color(0xFFB3ADA2),
                fontWeight = if (isTurn) FontWeight.Bold else FontWeight.Medium,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (isTurn && statusBadge == null) {
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF81B64C))
                )
            }
        }

        if (statusBadge != null) {
            Surface(
                color = Color(0xFFCA3431),
                shape = RoundedCornerShape(5.dp)
            ) {
                Text(
                    text = statusBadge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        } else if (clockText != null) {
            Surface(
                color = Color(0xFF161512),
                shape = RoundedCornerShape(5.dp)
            ) {
                Text(
                    text = clockText,
                    color = Color(0xFFEAE6DC),
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun NavButton(
    label: String,
    enabled: Boolean,
    highlighted: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        color = when {
            highlighted -> Color(0xFF556B3D)
            enabled -> Color(0xFF2B2824)
            else -> Color(0xFF1D1B18)
        },
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
            .height(38.dp)
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                color = if (enabled) Color(0xFFF3EFE8) else Color(0xFF635E55),
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp
            )
        }
    }
}

@Composable
private fun ToggleToolButton(
    label: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        color = if (active) Color(0xFF3E4E34) else Color(0xFF262421),
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
            .height(38.dp)
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                color = if (active) Color(0xFFC8EC9D) else Color(0xFFD5D1C8),
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                maxLines = 1
            )
        }
    }
}

private fun lastClockForSide(
    moves: List<com.offlinechess.review.pgn.PgnMoveNode>,
    currentPly: Int,
    whiteSide: Boolean
): String? {
    val limit = currentPly.coerceAtMost(moves.size)
    for (idx in (limit - 1) downTo 0) {
        val node = moves[idx]
        if (node.isWhiteMove == whiteSide && node.clockText != null) {
            return node.clockText
        }
    }
    return null
}

private fun statusLabel(status: GameStatus): String = when (status) {
    GameStatus.CHECKMATE -> "Checkmate"
    GameStatus.STALEMATE -> "Stalemate"
    GameStatus.INSUFFICIENT_MATERIAL -> "Draw (Material)"
    GameStatus.FIFTY_MOVE_RULE -> "Draw (50 Moves)"
    GameStatus.THREEFOLD_REPETITION -> "Draw (Repetition)"
    GameStatus.IN_PROGRESS -> ""
}
