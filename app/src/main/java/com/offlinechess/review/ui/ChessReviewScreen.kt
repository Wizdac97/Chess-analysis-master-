package com.offlinechess.review.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.offlinechess.review.chess.GameStatus
import com.offlinechess.review.chess.PieceColor
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ChessReviewScreen(
    viewModel: ChessReviewViewModel,
    onPasteFromClipboard: () -> String?,
    onPickPgnFile: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()

    var showGamesMenuDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var showSamplesDialog by remember { mutableStateOf(false) }
    var showEngineDialog by remember { mutableStateOf(false) }

    if (state.showReportScreen) {
        BackHandler { viewModel.closeReportScreen() }
        GameReportScreen(
            state = state,
            onBackToBoard = { viewModel.closeReportScreen() },
            onStartReview = { viewModel.startInteractiveReviewFromReport() },
            onJumpToMove = { viewModel.jumpToPlyFromReport(it) },
            onOpenGames = { showGamesMenuDialog = true },
            onOpenSettings = { showEngineDialog = true }
        )
    } else {
        val activeNode = state.moves.getOrNull(state.currentPly - 1)
        val activeEval = if (state.currentPly > 0) state.evaluationsByPly[state.currentPly] else null

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF262421))
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // 1. Clean Chess.com Top Bar
                ChessComTopBar(
                    title = if (state.moves.isEmpty() && activeNode == null) "Analysis Board" else "Game Review",
                    onBack = {
                        if (state.moves.isEmpty()) showGamesMenuDialog = true else viewModel.openReportScreen()
                    },
                    onOpenGames = { showGamesMenuDialog = true },
                    onOpenSettings = { showEngineDialog = true }
                )

                // Slim background review progress indicator
                if (state.isFullReviewRunning) {
                    val progress = if (state.reviewTotalPlies > 0) {
                        state.reviewProgressPly.toFloat() / state.reviewTotalPlies.toFloat()
                    } else 0f
                    LinearProgressIndicator(
                        progress = progress,
                        color = Color(0xFF81B64C),
                        trackColor = Color(0xFF1D1B18),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                    )
                }

                // Variation / Status pill when exploring custom lines or showing warnings
                if (state.statusBannerMessage != null || state.isBranchedVariation) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF312E29))
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = state.statusBannerMessage
                                ?: "Previewing custom continuation",
                            color = Color(0xFFEAE5DB),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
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
                                    .padding(start = 10.dp)
                            )
                        } else {
                            Text(
                                text = "Dismiss",
                                color = Color(0xFFB3ADA2),
                                fontSize = 11.sp,
                                modifier = Modifier
                                    .clickable { viewModel.dismissBanner() }
                                    .padding(start = 10.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.weight(0.3f))

                // 2. Coach Avatar + Crisp White Reasoning Speech Bubble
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

                // 3. Edge-to-Edge Eval Bar + 1:1 Chessboard
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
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
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                    )
                }

                // 4. Compact Match & Material Summary Strip
                MatchInfoStrip(state = state)

                Spacer(modifier = Modifier.weight(0.7f))

                // 5. Chess.com Horizontal Move Carousel
                MoveListStrip(
                    moves = state.moves,
                    currentPly = state.currentPly,
                    evaluationsByPly = state.evaluationsByPly,
                    onSelectPly = { viewModel.jumpToPly(it) },
                    onStepBackward = { viewModel.stepBackward() },
                    onStepForward = { viewModel.stepForward() }
                )

                // 6. Bottom Action Bar (Show, Best, Flip, Report, Next)
                BottomReviewBar(
                    showBestActive = state.showBestMoveArrow,
                    isFlipped = state.isFlipped,
                    canShowLine = state.liveEval?.bestMoveUci != null,
                    hasNextMove = state.currentPly < state.moves.size,
                    hasMoves = state.moves.isNotEmpty(),
                    onShowClick = { viewModel.showBestLineMove() },
                    onBestClick = { viewModel.toggleBestMoveArrow() },
                    onFlipClick = { viewModel.toggleFlipBoard() },
                    onReportClick = { viewModel.openReportScreen() },
                    onNextClick = {
                        when {
                            state.moves.isEmpty() -> showGamesMenuDialog = true
                            state.currentPly < state.moves.size -> viewModel.stepForward()
                            else -> viewModel.openReportScreen()
                        }
                    }
                )
            }
        }
    }

    // Shared Dialogs available from both Board & Report screens
    state.pendingPromotion?.let {
        PromotionPickerDialog(
            color = state.currentPosition.sideToMove,
            onSelect = { viewModel.confirmPromotion(it) },
            onDismiss = { viewModel.cancelPromotion() }
        )
    }

    if (showGamesMenuDialog) {
        GamesMenuDialog(
            onDismiss = { showGamesMenuDialog = false },
            onOpenImport = { showImportDialog = true },
            onOpenSamples = { showSamplesDialog = true },
            onNewBoard = { viewModel.startNewFreeBoard() },
            onJumpToStart = { viewModel.jumpToStart() },
            onJumpToEnd = { viewModel.jumpToEnd() },
            hasMoves = state.moves.isNotEmpty()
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
            boardTheme = state.boardTheme,
            isFlipped = state.isFlipped,
            isSoundEnabled = state.isSoundEnabled,
            playVsEngine = state.playVsEngine,
            onCycleSpeed = { viewModel.cycleAnalysisSpeed() },
            onCycleTheme = { viewModel.cycleBoardTheme() },
            onFlipBoard = { viewModel.toggleFlipBoard() },
            onToggleSound = { viewModel.toggleSound() },
            onTogglePlayVsSf = { viewModel.togglePlayVsEngine() },
            onReAnalyze = { viewModel.startFullGameReview() },
            onDismiss = { showEngineDialog = false }
        )
    }
}

@Composable
internal fun ChessComTopBar(
    title: String,
    onBack: () -> Unit,
    onOpenGames: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .background(Color(0xFF262421))
            .padding(horizontal = 8.dp)
    ) {
        // Left Back Arrow
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .clickable(onClick = onBack)
        ) {
            Canvas(modifier = Modifier.size(20.dp)) {
                val w = size.width
                val h = size.height
                val stroke = Stroke(width = 3.6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                drawLine(Color(0xFFC2BFB8), Offset(w * 0.80f, h * 0.50f), Offset(w * 0.20f, h * 0.50f), 3.6f, StrokeCap.Round)
                val head = Path().apply {
                    moveTo(w * 0.48f, h * 0.22f)
                    lineTo(w * 0.18f, h * 0.50f)
                    lineTo(w * 0.48f, h * 0.78f)
                }
                drawPath(head, color = Color(0xFFC2BFB8), style = stroke)
            }
        }

        Text(
            text = title,
            color = Color(0xFFF5F3EE),
            fontWeight = FontWeight.ExtraBold,
            fontSize = 19.sp,
            maxLines = 1
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            // Board / Games & Import Magnifier Icon
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onOpenGames)
            ) {
                Canvas(modifier = Modifier.size(21.dp)) {
                    val c = Color(0xFFA7A39B)
                    val cx = size.width * 0.44f
                    val cy = size.height * 0.44f
                    val r = size.minDimension * 0.31f
                    drawCircle(color = c, radius = r, center = Offset(cx, cy), style = Stroke(width = 3.2f))
                    // Tiny "+" inside lens for Import/Games
                    drawLine(c, Offset(cx - r * 0.45f, cy), Offset(cx + r * 0.45f, cy), 2.5f, StrokeCap.Round)
                    drawLine(c, Offset(cx, cy - r * 0.45f), Offset(cx, cy + r * 0.45f), 2.5f, StrokeCap.Round)
                    drawLine(
                        c,
                        Offset(cx + r * 0.70f, cy + r * 0.70f),
                        Offset(size.width * 0.88f, size.height * 0.88f),
                        4.0f,
                        StrokeCap.Round
                    )
                }
            }

            // Settings Gear Icon
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onOpenSettings)
            ) {
                Canvas(modifier = Modifier.size(21.dp)) {
                    val c = Color(0xFFA7A39B)
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val outerR = size.minDimension * 0.40f
                    val innerR = size.minDimension * 0.17f
                    for (i in 0 until 8) {
                        val a = i * Math.PI / 4.0
                        val sx = (center.x + cos(a) * outerR * 0.68f).toFloat()
                        val sy = (center.y + sin(a) * outerR * 0.68f).toFloat()
                        val ex = (center.x + cos(a) * outerR * 1.04f).toFloat()
                        val ey = (center.y + sin(a) * outerR * 1.04f).toFloat()
                        drawLine(c, Offset(sx, sy), Offset(ex, ey), 4.2f, StrokeCap.Round)
                    }
                    drawCircle(color = c, radius = outerR * 0.68f, center = center, style = Stroke(width = 4.2f))
                    drawCircle(color = Color(0xFF262421), radius = innerR, center = center, style = Fill)
                }
            }
        }
    }
}

@Composable
private fun MatchInfoStrip(state: ReviewUiState) {
    val lead = state.capturedMaterial.whiteMaterialLeadPawns
    val whiteTurn = state.currentPosition.sideToMove == PieceColor.WHITE
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF22201D))
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color(0xFFF3F0EA))
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = state.whiteElo?.let { "${state.whitePlayer} ($it)" } ?: state.whitePlayer,
                color = if (whiteTurn) Color(0xFFF5F3EE) else Color(0xFF9F9A90),
                fontWeight = if (whiteTurn) FontWeight.Bold else FontWeight.Medium,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (lead > 0) {
                Text(
                    text = " +$lead",
                    color = Color(0xFF9AC76B),
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp
                )
            }
        }

        if (state.gameStatus != GameStatus.IN_PROGRESS) {
            Surface(
                color = Color(0xFFCA3431),
                shape = RoundedCornerShape(4.dp),
                modifier = Modifier.padding(horizontal = 6.dp)
            ) {
                Text(
                    text = statusLabel(state.gameStatus),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                )
            }
        } else {
            Text(
                text = state.openingInfo?.eco?.takeIf { it.isNotBlank() } ?: "vs",
                color = Color(0xFF757068),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 6.dp)
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.End,
            modifier = Modifier.weight(1f)
        ) {
            if (lead < 0) {
                Text(
                    text = "+${-lead} ",
                    color = Color(0xFF9AC76B),
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp
                )
            }
            Text(
                text = state.blackElo?.let { "${state.blackPlayer} ($it)" } ?: state.blackPlayer,
                color = if (!whiteTurn) Color(0xFFF5F3EE) else Color(0xFF9F9A90),
                fontWeight = if (!whiteTurn) FontWeight.Bold else FontWeight.Medium,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.width(5.dp))
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color(0xFF3E3B36))
                    .border(1.dp, Color(0xFF6B665D), RoundedCornerShape(2.dp))
            )
        }
    }
}

@Composable
private fun BottomReviewBar(
    showBestActive: Boolean,
    isFlipped: Boolean,
    canShowLine: Boolean,
    hasNextMove: Boolean,
    hasMoves: Boolean,
    onShowClick: () -> Unit,
    onBestClick: () -> Unit,
    onFlipClick: () -> Unit,
    onReportClick: () -> Unit,
    onNextClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF211F1C))
            .padding(horizontal = 8.dp, vertical = 8.dp)
    ) {
        BottomBarIconTab(
            label = "Show",
            enabled = canShowLine,
            active = false,
            modifier = Modifier.weight(0.66f),
            onClick = onShowClick
        ) { color ->
            // Chess move path arrow + pawn icon matching "Show"
            val w = size.width
            val h = size.height
            drawCircle(color = color, radius = w * 0.14f, center = Offset(w * 0.45f, h * 0.25f))
            val body = Path().apply {
                moveTo(w * 0.34f, h * 0.42f)
                lineTo(w * 0.56f, h * 0.42f)
                lineTo(w * 0.64f, h * 0.80f)
                lineTo(w * 0.26f, h * 0.80f)
                close()
            }
            drawPath(body, color = color)
            drawLine(color, Offset(w * 0.66f, h * 0.26f), Offset(w * 0.86f, h * 0.26f), 2.5f, StrokeCap.Round)
            drawLine(color, Offset(w * 0.86f, h * 0.26f), Offset(w * 0.77f, h * 0.16f), 2.5f, StrokeCap.Round)
        }

        BottomBarIconTab(
            label = "Best",
            enabled = true,
            active = showBestActive,
            modifier = Modifier.weight(0.66f),
            onClick = onBestClick
        ) { color ->
            val r = size.minDimension * 0.32f
            val c = Offset(size.width * 0.44f, size.height * 0.44f)
            drawCircle(color = color, radius = r, center = c, style = Stroke(width = 2.6f))
            drawCircle(color = color, radius = r * 0.32f, center = c)
            drawLine(color, Offset(c.x + r * 0.7f, c.y + r * 0.7f), Offset(size.width * 0.85f, size.height * 0.85f), 3.0f, StrokeCap.Round)
        }

        BottomBarIconTab(
            label = "Flip",
            enabled = true,
            active = isFlipped,
            modifier = Modifier.weight(0.62f),
            onClick = onFlipClick
        ) { color ->
            val w = size.width
            val h = size.height
            val stroke = Stroke(width = 2.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            // Left upward arrow
            drawLine(color, Offset(w * 0.30f, h * 0.82f), Offset(w * 0.30f, h * 0.18f), 2.5f, StrokeCap.Round)
            val upHead = Path().apply {
                moveTo(w * 0.15f, h * 0.36f)
                lineTo(w * 0.30f, h * 0.16f)
                lineTo(w * 0.45f, h * 0.36f)
            }
            drawPath(upHead, color = color, style = stroke)
            // Right downward arrow
            drawLine(color, Offset(w * 0.70f, h * 0.18f), Offset(w * 0.70f, h * 0.82f), 2.5f, StrokeCap.Round)
            val downHead = Path().apply {
                moveTo(w * 0.55f, h * 0.64f)
                lineTo(w * 0.70f, h * 0.84f)
                lineTo(w * 0.85f, h * 0.64f)
            }
            drawPath(downHead, color = color, style = stroke)
        }

        BottomBarIconTab(
            label = "Report",
            enabled = true,
            active = false,
            modifier = Modifier.weight(0.72f),
            onClick = onReportClick
        ) { color ->
            // 5-point star icon matching Report button
            val center = Offset(size.width / 2f, size.height / 2f)
            val outerR = size.minDimension * 0.42f
            val innerR = outerR * 0.45f
            val p = Path()
            for (i in 0 until 10) {
                val a = -Math.PI / 2.0 + i * Math.PI / 5.0
                val r = if (i % 2 == 0) outerR else innerR
                val x = (center.x + cos(a) * r).toFloat()
                val y = (center.y + sin(a) * r).toFloat()
                if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
            }
            p.close()
            drawPath(p, color = color)
        }

        Button(
            onClick = onNextClick,
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF81B64C)),
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
            modifier = Modifier
                .weight(1.30f)
                .height(46.dp)
        ) {
            Text(
                text = when {
                    !hasMoves -> "Games"
                    hasNextMove -> "Next"
                    else -> "Report"
                },
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 16.sp,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun BottomBarIconTab(
    label: String,
    enabled: Boolean,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    iconDraw: androidx.compose.ui.graphics.drawscope.DrawScope.(Color) -> Unit
) {
    val contentColor = when {
        !enabled -> Color(0xFF5D5952)
        active -> Color(0xFF9AC76B)
        else -> Color(0xFFABA69D)
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .height(46.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Canvas(modifier = Modifier.size(18.dp)) {
            iconDraw(contentColor)
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            color = contentColor,
            fontSize = 10.5.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false
        )
    }
}

private fun statusLabel(status: GameStatus): String = when (status) {
    GameStatus.CHECKMATE -> "Checkmate"
    GameStatus.STALEMATE -> "Stalemate"
    GameStatus.INSUFFICIENT_MATERIAL -> "Draw (Material)"
    GameStatus.FIFTY_MOVE_RULE -> "Draw (50 Moves)"
    GameStatus.THREEFOLD_REPETITION -> "Draw (Repetition)"
    GameStatus.IN_PROGRESS -> ""
}
