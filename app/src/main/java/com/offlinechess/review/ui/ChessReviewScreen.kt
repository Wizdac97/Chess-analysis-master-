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
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.offlinechess.review.chess.GameStatus
import com.offlinechess.review.chess.Piece
import com.offlinechess.review.chess.PieceColor
import com.offlinechess.review.chess.PieceType
import com.offlinechess.review.ui.ChessPieceRenderer.drawPiece
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ChessReviewScreen(
    viewModel: ChessReviewViewModel,
    onPasteFromClipboard: () -> String?,
    onPickPgnFile: () -> Unit,
    onPickBoardImage: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()

    var showGamesMenuDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var showSamplesDialog by remember { mutableStateOf(false) }
    var showEngineDialog by remember { mutableStateOf(false) }

    val scanSession = state.boardScanSession
    if (scanSession != null) {
        BackHandler {
            if (scanSession.step == BoardScanStep.VERIFYING) {
                viewModel.backToCropStep()
            } else {
                viewModel.dismissBoardScan()
            }
        }
        ImportBoardScreen(
            session = scanSession,
            onUpdateCrop = { viewModel.updateScanCrop(it) },
            onResetCrop = { viewModel.resetScanCropToAuto() },
            onScanBoard = { viewModel.runBoardRecognition() },
            onBackToCrop = { viewModel.backToCropStep() },
            onCancel = { viewModel.dismissBoardScan() },
            onSelectEditTool = { viewModel.selectVerifyEditTool(it) },
            onSquareTapped = { r, c -> viewModel.onVerifySquareTapped(r, c) },
            onToggleOrientation = { viewModel.toggleVerifyOrientation() },
            onToggleSideToMove = { viewModel.toggleVerifySideToMove() },
            onToggleCastling = { viewModel.toggleVerifyCastlingFlag(it) },
            onAnalyzePosition = { viewModel.confirmScannedBoardAnalysis() }
        )
    } else if (state.showReportScreen) {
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
                .background(ChessDesignTokens.BgApp)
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
                        color = ChessDesignTokens.AccentGreen,
                        trackColor = ChessDesignTokens.SurfaceRecessed,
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
                            .background(ChessDesignTokens.SurfaceElevated)
                            .border(0.5.dp, ChessDesignTokens.BorderSubtle)
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = state.statusBannerMessage
                                ?: "Previewing custom continuation",
                            color = ChessDesignTokens.TextPrimary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (state.isBranchedVariation) {
                            Text(
                                text = "Back to Game",
                                color = ChessDesignTokens.AccentGreenHighlight,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                modifier = Modifier
                                    .clickable { viewModel.returnToMainlineGame() }
                                    .padding(start = 10.dp)
                            )
                        } else {
                            Text(
                                text = "Dismiss",
                                color = ChessDesignTokens.TextSecondary,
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

                // 3. Minimal Framed Eval Bar + 1:1 Chessboard Hero
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp)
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

                    Spacer(modifier = Modifier.width(4.dp))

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
                        pendingPromotion = state.pendingPromotion,
                        onSelectPromotion = { viewModel.confirmPromotion(it) },
                        onDismissPromotion = { viewModel.cancelPromotion() },
                        onIllegalMove = { viewModel.playIllegalMoveSound() },
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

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

    if (state.isDecodingScanImage) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.62f))
        ) {
            Surface(
                color = ChessDesignTokens.SurfaceElevated,
                shape = ChessDesignTokens.CardShape,
                modifier = Modifier.border(1.dp, ChessDesignTokens.BorderSubtle, ChessDesignTokens.CardShape)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)
                ) {
                    CircularProgressIndicator(
                        color = ChessDesignTokens.AccentGreen,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "Detecting chessboard…",
                        color = ChessDesignTokens.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
            }
        }
    }

    if (showGamesMenuDialog) {
        GamesMenuDialog(
            onDismiss = { showGamesMenuDialog = false },
            onOpenImport = { showImportDialog = true },
            onOpenImageScan = onPickBoardImage,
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
            onSetDepth = { viewModel.setAnalysisDepth(it) },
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
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ChessDesignTokens.BgApp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .padding(horizontal = 8.dp)
        ) {
            TactilePressBox(
                onClick = onBack,
                shape = CircleShape,
                modifier = Modifier.size(40.dp)
            ) {
                Canvas(modifier = Modifier.size(20.dp)) {
                    val w = size.width
                    val h = size.height
                    val strokeW = size.minDimension * 0.11f
                    val stroke = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    drawLine(
                        ChessDesignTokens.SecondaryButtonText,
                        Offset(w * 0.80f, h * 0.50f),
                        Offset(w * 0.20f, h * 0.50f),
                        strokeW,
                        StrokeCap.Round
                    )
                    val head = Path().apply {
                        moveTo(w * 0.48f, h * 0.22f)
                        lineTo(w * 0.18f, h * 0.50f)
                        lineTo(w * 0.48f, h * 0.78f)
                    }
                    drawPath(head, color = ChessDesignTokens.SecondaryButtonText, style = stroke)
                }
            }

            Text(
                text = title,
                color = ChessDesignTokens.TextPrimary,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 19.sp,
                maxLines = 1
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                TactilePressBox(
                    onClick = onOpenGames,
                    shape = CircleShape,
                    modifier = Modifier.size(40.dp)
                ) {
                    Canvas(modifier = Modifier.size(20.dp)) {
                        val c = ChessDesignTokens.TextSecondary
                        val strokeW = size.minDimension * 0.11f
                        val cx = size.width * 0.44f
                        val cy = size.height * 0.44f
                        val r = size.minDimension * 0.30f
                        drawCircle(color = c, radius = r, center = Offset(cx, cy), style = Stroke(width = strokeW))
                        drawLine(c, Offset(cx - r * 0.44f, cy), Offset(cx + r * 0.44f, cy), strokeW * 0.8f, StrokeCap.Round)
                        drawLine(c, Offset(cx, cy - r * 0.44f), Offset(cx, cy + r * 0.44f), strokeW * 0.8f, StrokeCap.Round)
                        drawLine(
                            c,
                            Offset(cx + r * 0.72f, cy + r * 0.72f),
                            Offset(size.width * 0.88f, size.height * 0.88f),
                            strokeW * 1.1f,
                            StrokeCap.Round
                        )
                    }
                }

                TactilePressBox(
                    onClick = onOpenSettings,
                    shape = CircleShape,
                    modifier = Modifier.size(40.dp)
                ) {
                    Canvas(modifier = Modifier.size(20.dp)) {
                        val c = ChessDesignTokens.TextSecondary
                        val strokeW = size.minDimension * 0.11f
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val outerR = size.minDimension * 0.39f
                        val innerR = size.minDimension * 0.16f
                        for (i in 0 until 8) {
                            val a = i * Math.PI / 4.0
                            val sx = (center.x + cos(a) * outerR * 0.68f).toFloat()
                            val sy = (center.y + sin(a) * outerR * 0.68f).toFloat()
                            val ex = (center.x + cos(a) * outerR * 1.05f).toFloat()
                            val ey = (center.y + sin(a) * outerR * 1.05f).toFloat()
                            drawLine(c, Offset(sx, sy), Offset(ex, ey), strokeW, StrokeCap.Round)
                        }
                        drawCircle(color = c, radius = outerR * 0.68f, center = center, style = Stroke(width = strokeW))
                        drawCircle(color = ChessDesignTokens.BgApp, radius = innerR, center = center, style = Fill)
                    }
                }
            }
        }
        Divider(color = ChessDesignTokens.BorderSubtle.copy(alpha = 0.65f), thickness = 1.dp)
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
            .background(ChessDesignTokens.SurfaceRecessed)
            .border(width = 0.5.dp, color = ChessDesignTokens.BorderSubtle)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        // White Player Info Chip + Captured Black Pieces
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            PlayerMiniAvatar(isWhite = true, activeTurn = whiteTurn)
            Spacer(modifier = Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = state.whiteElo?.let { "${state.whitePlayer} ($it)" } ?: state.whitePlayer,
                    color = if (whiteTurn) ChessDesignTokens.TextPrimary else ChessDesignTokens.TextSecondary,
                    fontWeight = if (whiteTurn) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 11.5.sp,
                    style = ChessDesignTokens.TabularStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (state.capturedMaterial.capturedByWhite.isNotEmpty() || lead > 0) {
                    CapturedPiecesCompactRow(
                        capturedTypes = state.capturedMaterial.capturedByWhite,
                        capturedPieceColor = PieceColor.BLACK,
                        materialLead = lead.takeIf { it > 0 }
                    )
                }
            }
        }

        if (state.gameStatus != GameStatus.IN_PROGRESS) {
            Surface(
                color = ChessDesignTokens.StatusEndRed,
                shape = RoundedCornerShape(5.dp),
                modifier = Modifier.padding(horizontal = 6.dp)
            ) {
                Text(
                    text = statusLabel(state.gameStatus),
                    color = ChessDesignTokens.TextWhite,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.5.sp,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        } else {
            Text(
                text = state.openingInfo?.eco?.takeIf { it.isNotBlank() } ?: "vs",
                color = ChessDesignTokens.TextMuted,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                style = ChessDesignTokens.TabularStyle,
                modifier = Modifier.padding(horizontal = 6.dp)
            )
        }

        // Black Player Info Chip + Captured White Pieces
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.End,
            modifier = Modifier.weight(1f)
        ) {
            Column(
                horizontalAlignment = Alignment.End,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = state.blackElo?.let { "${state.blackPlayer} ($it)" } ?: state.blackPlayer,
                    color = if (!whiteTurn) ChessDesignTokens.TextPrimary else ChessDesignTokens.TextSecondary,
                    fontWeight = if (!whiteTurn) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 11.5.sp,
                    style = ChessDesignTokens.TabularStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (state.capturedMaterial.capturedByBlack.isNotEmpty() || lead < 0) {
                    CapturedPiecesCompactRow(
                        capturedTypes = state.capturedMaterial.capturedByBlack,
                        capturedPieceColor = PieceColor.WHITE,
                        materialLead = (-lead).takeIf { lead < 0 }
                    )
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
            PlayerMiniAvatar(isWhite = false, activeTurn = !whiteTurn)
        }
    }
}

@Composable
private fun PlayerMiniAvatar(
    isWhite: Boolean,
    activeTurn: Boolean
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(22.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(if (isWhite) Color(0xFFE7E5DF) else Color(0xFF393632))
            .border(
                width = if (activeTurn) 1.5.dp else 1.dp,
                color = if (activeTurn) ChessDesignTokens.AccentGreen else ChessDesignTokens.BorderSubtle,
                shape = RoundedCornerShape(5.dp)
            )
    ) {
        Canvas(modifier = Modifier.size(16.dp)) {
            drawPiece(
                piece = Piece(if (isWhite) PieceColor.WHITE else PieceColor.BLACK, PieceType.KING),
                topLeft = Offset.Zero,
                squareSize = size.minDimension
            )
        }
    }
}

@Composable
private fun CapturedPiecesCompactRow(
    capturedTypes: List<PieceType>,
    capturedPieceColor: PieceColor,
    materialLead: Int?
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        capturedTypes.take(7).forEach { pt ->
            Canvas(modifier = Modifier.size(10.dp)) {
                drawPiece(
                    piece = Piece(capturedPieceColor, pt),
                    topLeft = Offset.Zero,
                    squareSize = size.minDimension
                )
            }
        }
        if (materialLead != null && materialLead > 0) {
            Text(
                text = "+$materialLead",
                color = ChessDesignTokens.AccentGreenHighlight,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                style = ChessDesignTokens.TabularStyle,
                modifier = Modifier.padding(start = 2.dp)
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
            .background(ChessDesignTokens.SurfaceRecessed)
            .padding(horizontal = 8.dp, vertical = 8.dp)
    ) {
        BottomBarIconTab(
            label = "Show",
            enabled = canShowLine,
            active = false,
            modifier = Modifier.weight(0.66f),
            onClick = onShowClick
        ) { color ->
            val w = size.width
            val h = size.height
            val sw = size.minDimension * 0.12f
            drawCircle(color = color, radius = w * 0.14f, center = Offset(w * 0.45f, h * 0.25f))
            val body = Path().apply {
                moveTo(w * 0.34f, h * 0.42f)
                lineTo(w * 0.56f, h * 0.42f)
                lineTo(w * 0.64f, h * 0.80f)
                lineTo(w * 0.26f, h * 0.80f)
                close()
            }
            drawPath(body, color = color)
            drawLine(color, Offset(w * 0.66f, h * 0.26f), Offset(w * 0.86f, h * 0.26f), sw, StrokeCap.Round)
            drawLine(color, Offset(w * 0.86f, h * 0.26f), Offset(w * 0.77f, h * 0.16f), sw, StrokeCap.Round)
        }

        BottomBarIconTab(
            label = "Best",
            enabled = true,
            active = showBestActive,
            modifier = Modifier.weight(0.66f),
            onClick = onBestClick
        ) { color ->
            val sw = size.minDimension * 0.12f
            val r = size.minDimension * 0.31f
            val c = Offset(size.width * 0.44f, size.height * 0.44f)
            drawCircle(color = color, radius = r, center = c, style = Stroke(width = sw))
            drawCircle(color = color, radius = r * 0.32f, center = c)
            drawLine(color, Offset(c.x + r * 0.7f, c.y + r * 0.7f), Offset(size.width * 0.85f, size.height * 0.85f), sw * 1.1f, StrokeCap.Round)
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
            val sw = size.minDimension * 0.12f
            val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
            drawLine(color, Offset(w * 0.30f, h * 0.82f), Offset(w * 0.30f, h * 0.18f), sw, StrokeCap.Round)
            val upHead = Path().apply {
                moveTo(w * 0.15f, h * 0.36f)
                lineTo(w * 0.30f, h * 0.16f)
                lineTo(w * 0.45f, h * 0.36f)
            }
            drawPath(upHead, color = color, style = stroke)
            drawLine(color, Offset(w * 0.70f, h * 0.18f), Offset(w * 0.70f, h * 0.82f), sw, StrokeCap.Round)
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

        TactileBevelButton(
            onClick = onNextClick,
            isPrimary = true,
            height = 48.dp,
            bevelDepth = 3.dp,
            contentPadding = PaddingValues(horizontal = 12.dp),
            modifier = Modifier.weight(1.30f)
        ) {
            Text(
                text = when {
                    !hasMoves -> "Games"
                    hasNextMove -> "Next"
                    else -> "Report"
                },
                color = ChessDesignTokens.TextWhite,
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
        !enabled -> ChessDesignTokens.TextMuted
        active -> ChessDesignTokens.AccentGreenHighlight
        else -> ChessDesignTokens.TextSecondary
    }
    TactilePressBox(
        onClick = onClick,
        enabled = enabled,
        pressedScale = 0.94f,
        shape = ChessDesignTokens.ButtonShape,
        modifier = modifier
            .height(48.dp)
            .background(
                color = if (active) ChessDesignTokens.SurfaceElevated.copy(alpha = 0.75f) else Color.Transparent,
                shape = ChessDesignTokens.ButtonShape
            )
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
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
}

private fun statusLabel(status: GameStatus): String = when (status) {
    GameStatus.CHECKMATE -> "Checkmate"
    GameStatus.STALEMATE -> "Stalemate"
    GameStatus.INSUFFICIENT_MATERIAL -> "Draw (Material)"
    GameStatus.FIFTY_MOVE_RULE -> "Draw (50 Moves)"
    GameStatus.THREEFOLD_REPETITION -> "Draw (Repetition)"
    GameStatus.IN_PROGRESS -> ""
}
