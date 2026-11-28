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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.offlinechess.review.chess.GameStatus
import com.offlinechess.review.chess.PieceColor
import com.offlinechess.review.chess.PieceType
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

    val topClock = lastClockForSide(state.moves, state.currentPly, topIsWhite)
    val bottomClock = lastClockForSide(state.moves, state.currentPly, !topIsWhite)

    val topCaptured = if (topIsWhite) state.capturedMaterial.capturedByWhite else state.capturedMaterial.capturedByBlack
    val bottomCaptured = if (topIsWhite) state.capturedMaterial.capturedByBlack else state.capturedMaterial.capturedByWhite
    val lead = state.capturedMaterial.whiteMaterialLeadPawns
    val topLead = if (topIsWhite && lead > 0) lead else if (!topIsWhite && lead < 0) -lead else 0
    val bottomLead = if (!topIsWhite && lead > 0) lead else if (topIsWhite && lead < 0) -lead else 0

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF161512))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 1. Dedicated Chess.com-style Top App Bar (safely below Android status bar)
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
                            } ?: "Offline Game Review"
                            Text(
                                text = openingText,
                                color = Color(0xFFA7A197),
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            HeaderActionChip(
                                label = if (state.engineAvailability is EngineAvailability.Available) "SF" else "No SF",
                                accentColor = if (state.engineAvailability is EngineAvailability.Available) {
                                    Color(0xFF546E3C)
                                } else {
                                    Color(0xFFE6912C)
                                },
                                onClick = { showEngineDialog = true }
                            )
                            HeaderActionChip(
                                label = if (state.isSoundEnabled) "SFX" else "Mute",
                                accentColor = if (state.isSoundEnabled) Color(0xFF2D2A26) else Color(0xFF3A2825),
                                onClick = { viewModel.toggleSound() }
                            )
                            HeaderActionChip(
                                label = "Games",
                                onClick = { showSamplesDialog = true }
                            )
                            HeaderActionChip(
                                label = "Import",
                                accentColor = Color(0xFF81B64C),
                                textColor = Color(0xFFFFFFFF),
                                onClick = { showImportDialog = true }
                            )
                        }
                    }
                    Divider(color = Color(0xFF2A2723), thickness = 1.dp)
                }
            }

            // 2. Scrollable Review Body
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                if (state.statusBannerMessage != null || state.isBranchedVariation) {
                    Surface(
                        color = Color(0xFF2B2720),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, Color(0xFF3E382E), RoundedCornerShape(8.dp))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = state.statusBannerMessage
                                    ?: "Exploring custom line from move ${(state.currentPly + 1) / 2}",
                                color = Color(0xFFE7DFCF),
                                fontSize = 11.sp,
                                modifier = Modifier.weight(1f)
                            )
                            if (state.isBranchedVariation) {
                                Text(
                                    text = "Back to Game",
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

                // Top Player Bar with captured pieces & material advantage
                PlayerHeaderBar(
                    name = topName,
                    elo = topElo,
                    isWhite = topIsWhite,
                    isTurn = (state.currentPosition.sideToMove == PieceColor.WHITE) == topIsWhite,
                    capturedPieces = topCaptured,
                    materialLead = topLead,
                    clockText = topClock,
                    statusBadge = if (state.gameStatus != GameStatus.IN_PROGRESS &&
                        (state.currentPosition.sideToMove == PieceColor.WHITE) == topIsWhite
                    ) statusLabel(state.gameStatus) else null
                )

                // Board + Smooth Evaluation Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.095f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    EvaluationBar(
                        scoreCpWhite = state.liveEval?.scoreCpWhite ?: state.lastDisplayedCpWhite,
                        mateWhite = if (state.liveEval?.lines?.isNotEmpty() == true) {
                            state.liveEval?.mateWhite
                        } else {
                            state.lastDisplayedMateWhite
                        },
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

                // Bottom Player Bar
                PlayerHeaderBar(
                    name = bottomName,
                    elo = bottomElo,
                    isWhite = !topIsWhite,
                    isTurn = (state.currentPosition.sideToMove == PieceColor.WHITE) != topIsWhite,
                    capturedPieces = bottomCaptured,
                    materialLead = bottomLead,
                    clockText = bottomClock,
                    statusBadge = if (state.gameStatus != GameStatus.IN_PROGRESS &&
                        (state.currentPosition.sideToMove == PieceColor.WHITE) != topIsWhite
                    ) statusLabel(state.gameStatus) else null
                )

                // Chess.com Coach & Classification Card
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

                // Game Review Progress Bar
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
                            text = "Reviewing game with Stockfish 19: ${state.reviewProgressPly} / ${state.reviewTotalPlies} plies",
                            color = Color(0xFF9AC76B),
                            fontSize = 11.sp
                        )
                    }
                }

                // Evaluation Graph
                EvaluationSparklineGraph(
                    totalPlies = state.moves.size,
                    currentPly = state.currentPly,
                    cpTimeline = state.evalWhiteCpTimeline,
                    mateTimeline = state.evalMateTimeline,
                    evaluationsByPly = state.evaluationsByPly,
                    onSelectPly = { viewModel.jumpToPly(it) }
                )

                // Badged Move Strip
                MoveListStrip(
                    moves = state.moves,
                    currentPly = state.currentPly,
                    evaluationsByPly = state.evaluationsByPly,
                    onSelectPly = { viewModel.jumpToPly(it) }
                )

                // Vector Playback Controls
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    NavGlyphButton(
                        glyph = NavGlyph.FIRST,
                        enabled = state.currentPly > 0,
                        modifier = Modifier.weight(1f)
                    ) { viewModel.jumpToStart() }
                    NavGlyphButton(
                        glyph = NavGlyph.PREV,
                        enabled = state.currentPly > 0,
                        modifier = Modifier.weight(1f)
                    ) { viewModel.stepBackward() }
                    NavGlyphButton(
                        glyph = if (state.isAutoPlaying) NavGlyph.PAUSE else NavGlyph.PLAY,
                        enabled = state.moves.isNotEmpty(),
                        highlighted = state.isAutoPlaying,
                        modifier = Modifier.weight(1.25f)
                    ) { viewModel.toggleAutoPlay() }
                    NavGlyphButton(
                        glyph = NavGlyph.NEXT,
                        enabled = state.currentPly < state.moves.size,
                        modifier = Modifier.weight(1f)
                    ) { viewModel.stepForward() }
                    NavGlyphButton(
                        glyph = NavGlyph.LAST,
                        enabled = state.currentPly < state.moves.size,
                        modifier = Modifier.weight(1f)
                    ) { viewModel.jumpToEnd() }
                }

                // Single-line Action Bar (no wrapping)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = { viewModel.startFullGameReview() },
                        enabled = state.moves.isNotEmpty() && !state.isFullReviewRunning,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF81B64C)),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1.3f)
                            .height(38.dp)
                    ) {
                        Text(
                            text = if (state.isFullReviewRunning) "Analyzing" else "Review",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            maxLines = 1,
                            softWrap = false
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
                        modifier = Modifier.weight(0.95f)
                    ) { viewModel.toggleBestMoveArrow() }
                    ToggleToolButton(
                        label = "vs SF",
                        active = state.playVsEngine,
                        modifier = Modifier.weight(0.85f)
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
                        label = "Import PGN",
                        active = false,
                        modifier = Modifier.weight(1f)
                    ) { showImportDialog = true }
                    ToggleToolButton(
                        label = if (showSummaryPanel) "Hide Report" else "Report",
                        active = showSummaryPanel,
                        modifier = Modifier.weight(1f)
                    ) { showSummaryPanel = !showSummaryPanel }
                }

                val summary = state.reviewSummary
                if ((showSummaryPanel || (!state.isFullReviewRunning && summary != null && summary.analyzedPlies == state.moves.size && state.moves.isNotEmpty())) && summary != null) {
                    ReviewSummaryCard(
                        summary = summary,
                        whiteName = state.whitePlayer,
                        blackName = state.blackPlayer
                    )
                }
            }
        }
    }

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

private enum class NavGlyph {
    FIRST, PREV, PLAY, PAUSE, NEXT, LAST
}

@Composable
private fun NavGlyphButton(
    glyph: NavGlyph,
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
            .height(40.dp)
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            val iconColor = if (enabled) Color(0xFFF3EFE8) else Color(0xFF5D5850)
            Canvas(modifier = Modifier.size(16.dp)) {
                val w = size.width
                val h = size.height
                val stroke = Stroke(width = 2.4f, cap = StrokeCap.Round)
                when (glyph) {
                    NavGlyph.FIRST -> {
                        drawLine(iconColor, Offset(w * 0.22f, h * 0.18f), Offset(w * 0.22f, h * 0.82f), 2.6f, StrokeCap.Round)
                        val p = Path().apply {
                            moveTo(w * 0.78f, h * 0.18f)
                            lineTo(w * 0.34f, h * 0.50f)
                            lineTo(w * 0.78f, h * 0.82f)
                            close()
                        }
                        drawPath(p, iconColor)
                    }
                    NavGlyph.PREV -> {
                        val p = Path().apply {
                            moveTo(w * 0.70f, h * 0.18f)
                            lineTo(w * 0.25f, h * 0.50f)
                            lineTo(w * 0.70f, h * 0.82f)
                        }
                        drawPath(p, iconColor, style = stroke)
                    }
                    NavGlyph.PLAY -> {
                        val p = Path().apply {
                            moveTo(w * 0.26f, h * 0.15f)
                            lineTo(w * 0.82f, h * 0.50f)
                            lineTo(w * 0.26f, h * 0.85f)
                            close()
                        }
                        drawPath(p, iconColor)
                    }
                    NavGlyph.PAUSE -> {
                        drawLine(iconColor, Offset(w * 0.34f, h * 0.18f), Offset(w * 0.34f, h * 0.82f), 3.4f, StrokeCap.Round)
                        drawLine(iconColor, Offset(w * 0.66f, h * 0.18f), Offset(w * 0.66f, h * 0.82f), 3.4f, StrokeCap.Round)
                    }
                    NavGlyph.NEXT -> {
                        val p = Path().apply {
                            moveTo(w * 0.30f, h * 0.18f)
                            lineTo(w * 0.75f, h * 0.50f)
                            lineTo(w * 0.30f, h * 0.82f)
                        }
                        drawPath(p, iconColor, style = stroke)
                    }
                    NavGlyph.LAST -> {
                        drawLine(iconColor, Offset(w * 0.78f, h * 0.18f), Offset(w * 0.78f, h * 0.82f), 2.6f, StrokeCap.Round)
                        val p = Path().apply {
                            moveTo(w * 0.22f, h * 0.18f)
                            lineTo(w * 0.66f, h * 0.50f)
                            lineTo(w * 0.22f, h * 0.82f)
                            close()
                        }
                        drawPath(p, iconColor)
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderActionChip(
    label: String,
    accentColor: Color = Color(0xFF2D2A26),
    textColor: Color = Color(0xFFF5F3EE),
    onClick: () -> Unit
) {
    Surface(
        color = accentColor,
        shape = RoundedCornerShape(7.dp),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            color = textColor,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun PlayerHeaderBar(
    name: String,
    elo: String?,
    isWhite: Boolean,
    isTurn: Boolean,
    capturedPieces: List<PieceType>,
    materialLead: Int,
    clockText: String?,
    statusBadge: String?
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF211F1C))
            .border(
                width = if (isTurn) 1.dp else 0.dp,
                color = if (isTurn) Color(0xFF566E3E) else Color.Transparent,
                shape = RoundedCornerShape(8.dp)
            )
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (isWhite) Color(0xFFF2EFE9) else Color(0xFF33312E))
                    .border(1.dp, Color(0xFF545049), RoundedCornerShape(4.dp))
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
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
                if (capturedPieces.isNotEmpty() || materialLead > 0) {
                    val pieceGlyphs = capturedPieces.joinToString("") { capturedSymbol(it) }
                    val leadStr = if (materialLead > 0) " +$materialLead" else ""
                    Text(
                        text = "$pieceGlyphs$leadStr",
                        color = Color(0xFFA7A197),
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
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
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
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
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                )
            }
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
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

private fun capturedSymbol(type: PieceType): String = when (type) {
    PieceType.QUEEN -> "♛"
    PieceType.ROOK -> "♜"
    PieceType.BISHOP -> "♝"
    PieceType.KNIGHT -> "♞"
    PieceType.PAWN -> "♟"
    PieceType.KING -> ""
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
