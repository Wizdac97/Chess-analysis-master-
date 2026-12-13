package com.offlinechess.review.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.offlinechess.review.chess.GameStatus
import com.offlinechess.review.chess.Piece
import com.offlinechess.review.chess.PieceColor
import com.offlinechess.review.chess.PieceType
import com.offlinechess.review.training.MiddlegameTacticsLibrary
import com.offlinechess.review.training.OpeningsLibrary
import com.offlinechess.review.training.PuzzlesLibrary
import com.offlinechess.review.ui.ChessPieceRenderer.drawPiece
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay

@Composable
fun ChessReviewScreen(
    viewModel: ChessReviewViewModel,
    onPasteFromClipboard: () -> String?,
    onCopyToClipboard: (label: String, text: String) -> Boolean,
    onShareText: (title: String, text: String) -> Unit,
    onPickPgnFile: () -> Unit,
    onPickBoardImage: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()

    var showGamesMenuDialog by remember { mutableStateOf(false) }
    var showOnlineAccountsDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var showSavedGamesDialog by remember { mutableStateOf(false) }
    var showSaveGameDialog by remember { mutableStateOf(false) }
    var showOpeningsDialog by remember { mutableStateOf(false) }
    var showPuzzlesDialog by remember { mutableStateOf(false) }
    var showMiddlegameTacticsDialog by remember { mutableStateOf(false) }
    var showEngineDialog by remember { mutableStateOf(false) }
    var showAppearanceStudioDialog by remember { mutableStateOf(false) }
    var showLicensesDialog by remember { mutableStateOf(false) }

    val scanSession = state.boardScanSession
    val openingSession = state.openingTrainerSession
    val puzzleSession = state.puzzleSession
    val middlegameTacticSession = state.middlegameTacticSession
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
            onAnalyzePosition = { saveToLibrary, customTitle ->
                viewModel.confirmScannedBoardAnalysis(
                    saveToLibrary = saveToLibrary,
                    customTitle = customTitle
                )
            }
        )
    } else if (openingSession != null) {
        BackHandler { viewModel.closeOpeningTrainer() }
        OpeningTrainerScreen(
            session = openingSession,
            progress = state.trainingProgress,
            boardTheme = state.boardTheme,
            pieceSet = state.pieceSet,
            onMoveAttempt = { from, to -> viewModel.tryOpeningMove(from, to) },
            onSelectPromotion = { viewModel.confirmOpeningPromotion(it) },
            onDismissPromotion = { viewModel.cancelOpeningPromotion() },
            onIllegalMove = { viewModel.playIllegalMoveSound() },
            onHint = { viewModel.requestOpeningHint() },
            onRevealStep = { viewModel.revealNextOpeningMove() },
            onRestart = { viewModel.restartOpeningTrainer() },
            onFlipBoard = { viewModel.toggleOpeningFlip() },
            onAnalyzeInStockfish = {
                viewModel.analyzeOpeningInStockfish(
                    opening = openingSession.opening,
                    jumpToPly = openingSession.currentPly.takeIf { it > 0 }
                )
            },
            onNextOpening = { viewModel.nextOpeningInTrainer() },
            onOpenOpeningsList = { showOpeningsDialog = true },
            onExit = { viewModel.closeOpeningTrainer() }
        )
    } else if (puzzleSession != null) {
        BackHandler { viewModel.closePuzzleSolver() }
        PuzzleSolverScreen(
            session = puzzleSession,
            progress = state.trainingProgress,
            boardTheme = state.boardTheme,
            pieceSet = state.pieceSet,
            onMoveAttempt = { from, to -> viewModel.tryPuzzleMove(from, to) },
            onSelectPromotion = { viewModel.confirmPuzzlePromotion(it) },
            onDismissPromotion = { viewModel.cancelPuzzlePromotion() },
            onIllegalMove = { viewModel.playIllegalMoveSound() },
            onHint = { viewModel.requestPuzzleHint() },
            onRevealSolution = { viewModel.revealPuzzleSolution() },
            onRetry = { viewModel.retryActivePuzzle() },
            onFlipBoard = { viewModel.togglePuzzleFlip() },
            onAnalyzeInStockfish = {
                viewModel.analyzePuzzleInStockfish(
                    puzzle = puzzleSession.puzzle,
                    playedMoves = puzzleSession.playedMoves
                )
            },
            onNextPuzzle = { viewModel.startNextPuzzleByElo() },
            onOpenPuzzlesList = { showPuzzlesDialog = true },
            onExit = { viewModel.closePuzzleSolver() }
        )
    } else if (middlegameTacticSession != null) {
        BackHandler { viewModel.closeMiddlegameTactic() }
        MiddlegameTacticsScreen(
            session = middlegameTacticSession,
            progress = state.trainingProgress,
            boardTheme = state.boardTheme,
            pieceSet = state.pieceSet,
            onMoveAttempt = { from, to -> viewModel.tryMiddlegameTacticMove(from, to) },
            onSelectPromotion = { viewModel.confirmMiddlegameTacticPromotion(it) },
            onDismissPromotion = { viewModel.cancelMiddlegameTacticPromotion() },
            onIllegalMove = { viewModel.playIllegalMoveSound() },
            onToggleSignals = { viewModel.toggleMiddlegameTacticSignals() },
            onHint = { viewModel.requestMiddlegameTacticHint() },
            onRevealSolution = { viewModel.revealMiddlegameTacticSolution() },
            onRetry = { viewModel.retryMiddlegameTactic() },
            onFlipBoard = { viewModel.toggleMiddlegameTacticFlip() },
            onAnalyzeInStockfish = {
                viewModel.analyzeMiddlegameTacticInStockfish(
                    drill = middlegameTacticSession.drill,
                    playedMoves = middlegameTacticSession.playedMoves
                )
            },
            onNextDrill = { viewModel.nextMiddlegameTactic() },
            onOpenMotifsList = { showMiddlegameTacticsDialog = true },
            onExit = { viewModel.closeMiddlegameTactic() }
        )
    } else if (state.showReportScreen) {
        BackHandler { viewModel.closeReportScreen() }
        GameReportScreen(
            state = state,
            onBackToBoard = { viewModel.closeReportScreen() },
            onStartReview = { viewModel.startInteractiveReviewFromReport() },
            onJumpToMove = { viewModel.jumpToPlyFromReport(it) },
            onOpenGames = { showGamesMenuDialog = true },
            onOpenSettings = { showEngineDialog = true },
            onSaveGame = { showSaveGameDialog = true },
            onCancelReview = { viewModel.cancelFullGameReview() },
            onShareReport = {
                onShareText("Game Report", viewModel.exportGameReportText())
            }
        )
    } else {
        val activeNode = state.moves.getOrNull(state.currentPly - 1)
        val activeEval = if (state.currentPly > 0) state.evaluationsByPly[state.currentPly] else null
        val demo = state.engineLineDemo
        val bannerMsg = state.statusBannerMessage

        LaunchedEffect(bannerMsg) {
            if (bannerMsg != null) {
                delay(3800L)
                viewModel.dismissBanner()
            }
        }

        val reviewProgress: Float? = if (state.isFullReviewRunning) {
            if (state.reviewTotalPlies > 0) {
                (state.reviewProgressPly.toFloat() / state.reviewTotalPlies.toFloat()).coerceIn(0f, 1f)
            } else 0f
        } else null

        val topBarSubtitle: String? = when {
            demo != null -> "${demo.label} (${demo.stepIndex}/${demo.totalSteps})"
            state.isFullReviewRunning -> "Review ${state.reviewProgressPly}/${state.reviewTotalPlies} (d${state.analysisSpeed.depth})"
            state.isBranchedVariation -> "Custom variation"
            else -> null
        }
        val topBarActionLabel: String? = when {
            demo != null -> "Back"
            state.isFullReviewRunning -> "Pause"
            state.isBranchedVariation -> "Back"
            else -> null
        }
        val onTopBarAction: (() -> Unit)? = when {
            demo != null -> { { viewModel.stopEngineLineDemo() } }
            state.isFullReviewRunning -> { { viewModel.cancelFullGameReview() } }
            state.isBranchedVariation -> { { viewModel.returnToMainlineGame() } }
            else -> null
        }
        val topBarSubtitleAccent: Color = when {
            demo != null -> ChessDesignTokens.AccentGoldHighlight
            state.isFullReviewRunning -> ChessDesignTokens.AccentGreenHighlight
            else -> ChessDesignTokens.TextSecondary
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ChessDesignTokens.BgApp)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // 1. Fixed-Height Luxury Top Bar (with inline progress & status so board never shifts)
                ChessComTopBar(
                    title = if (state.moves.isEmpty() && activeNode == null) "Analysis Board" else "Game Review",
                    onBack = {
                        if (state.moves.isEmpty()) showGamesMenuDialog = true else viewModel.openReportScreen()
                    },
                    onOpenGames = { showGamesMenuDialog = true },
                    onOpenSettings = { showEngineDialog = true },
                    showSaveAction = state.canSaveCurrentGame,
                    isSaved = state.isCurrentGameSaved,
                    onSaveGame = { showSaveGameDialog = true },
                    statusSubtitle = topBarSubtitle,
                    statusSubtitleColor = topBarSubtitleAccent,
                    statusActionLabel = topBarActionLabel,
                    onStatusAction = onTopBarAction,
                    reviewProgress = reviewProgress
                )

                // 2. Fixed-Height Coach Avatar + Stockfish Reasoning Bubble
                MoveCoachBanner(
                    currentMoveSan = activeNode?.san,
                    currentPly = state.currentPly,
                    moveEval = activeEval,
                    liveEval = state.liveEval,
                    position = state.currentPosition,
                    onPlayBestMove = { bestUci ->
                        viewModel.playUciMove(bestUci)
                    },
                    onShowRecommendedLine = if (activeEval != null && (activeEval.bestPvUci.isNotEmpty() || activeEval.bestMoveUci != null)) {
                        { viewModel.showRecommendedBestLine() }
                    } else null
                )

                // 3 & 4. Constrained Middle Stage: Eval Bar + 1:1 Chessboard + Match Strip + MultiPV Panel.
                // Board dimensions depend strictly on viewport and user settings (never per-move state),
                // preventing vertical board jumping and guaranteeing bottom buttons never clip or vanish.
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    val matchStripHeight = 44.dp
                    val enginePanelHeight = if (state.showEngineLines) {
                        engineLinesPanelHeight(state.engineConfig.multiPv)
                    } else {
                        0.dp
                    }
                    val verticalChromeGap = if (state.showEngineLines) 12.dp else 8.dp
                    // Horizontal budget: 4dp start + 22dp evalBar + 4dp gap + boardSide + 4dp end
                    val maxBoardByWidth = (maxWidth - 34.dp).coerceAtLeast(120.dp)
                    val maxBoardByHeight = (maxHeight - matchStripHeight - enginePanelHeight - verticalChromeGap)
                        .coerceAtLeast(120.dp)
                    val boardSide = minOf(maxBoardByWidth, maxBoardByHeight)

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        // 3. Minimal Framed Eval Bar + 1:1 Chessboard Hero
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .width(boardSide + 26.dp)
                                .height(boardSide)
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
                                position = demo?.position ?: state.currentPosition,
                                lastMove = if (demo != null) demo.lastMove else activeNode?.move,
                                lastMoveClassification = if (demo != null) null else activeEval?.classification,
                                bestMoveUci = if (demo != null) null else state.liveEval?.bestMoveUci,
                                secondMoveUci = if (demo != null) null else state.liveEval?.secondLine?.bestMoveUci,
                                showBestMoveArrow = state.showBestMoveArrow && demo == null,
                                isFlipped = state.isFlipped,
                                boardTheme = state.boardTheme,
                                pieceSet = state.pieceSet,
                                onMoveAttempt = { from, to -> viewModel.tryUserMove(from, to) },
                                pendingPromotion = if (demo != null) null else state.pendingPromotion,
                                onSelectPromotion = { viewModel.confirmPromotion(it) },
                                onDismissPromotion = { viewModel.cancelPromotion() },
                                onIllegalMove = { viewModel.playIllegalMoveSound() },
                                modifier = Modifier.size(boardSide)
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        // 4. Fixed-Height Match & Material Summary Strip
                        MatchInfoStrip(
                            state = state,
                            modifier = Modifier.height(matchStripHeight)
                        )

                        // 4b. Fixed-Height MultiPV Engine Candidate Lines Strip
                        if (state.showEngineLines) {
                            Spacer(modifier = Modifier.height(4.dp))
                            EngineLinesPanel(
                                liveEval = state.liveEval,
                                position = state.currentPosition,
                                isInfinite = state.engineConfig.infiniteLiveAnalysis,
                                maxLines = state.engineConfig.multiPv,
                                onPlayUciMove = { uci -> viewModel.playUciMove(uci) },
                                demo = demo,
                                onStopDemo = { viewModel.stopEngineLineDemo() }
                            )
                        }
                    }
                }

                // 5. Pinned Horizontal Move Carousel
                MoveListStrip(
                    moves = state.moves,
                    currentPly = state.currentPly,
                    evaluationsByPly = state.evaluationsByPly,
                    onSelectPly = { viewModel.jumpToPly(it) },
                    onStepBackward = { viewModel.stepBackward() },
                    onStepForward = { viewModel.stepForward() }
                )

                // 6. Pinned Bottom Action Bar (Show, Best, Flip, Report, Next)
                val hasShowableLine = demo != null ||
                    state.liveEval?.topLine?.pvUci?.isNotEmpty() == true ||
                    activeEval?.refutationPvUci?.isNotEmpty() == true ||
                    activeEval?.bestPvUci?.isNotEmpty() == true
                BottomReviewBar(
                    showLineActive = demo != null,
                    showBestActive = state.showBestMoveArrow,
                    isFlipped = state.isFlipped,
                    canShowLine = hasShowableLine,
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

            // Floating auto-dismissing status toast pill (0dp layout shift)
            if (bannerMsg != null) {
                Surface(
                    color = ChessDesignTokens.SurfaceElevated.copy(alpha = 0.96f),
                    shape = RoundedCornerShape(10.dp),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 56.dp, start = 16.dp, end = 16.dp)
                        .border(0.75.dp, ChessDesignTokens.BorderSubtle, RoundedCornerShape(10.dp))
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { viewModel.dismissBanner() }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = bannerMsg,
                            color = ChessDesignTokens.TextPrimary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Text(
                            text = "✕",
                            color = ChessDesignTokens.TextMuted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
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
            onOpenOnlineGames = {
                viewModel.clearOnlineSyncMessages()
                showOnlineAccountsDialog = true
            },
            onOpenImport = { showImportDialog = true },
            onOpenImageScan = onPickBoardImage,
            onOpenSavedGames = { showSavedGamesDialog = true },
            onSaveCurrentGame = { showSaveGameDialog = true },
            onOpenOpenings = { showOpeningsDialog = true },
            onOpenPuzzles = { showPuzzlesDialog = true },
            onOpenMiddlegameTactics = { showMiddlegameTacticsDialog = true },
            onNewBoard = { viewModel.startNewFreeBoard() },
            onJumpToStart = { viewModel.jumpToStart() },
            onJumpToEnd = { viewModel.jumpToEnd() },
            onCopyFen = {
                val ok = onCopyToClipboard("FEN", viewModel.exportCurrentFen())
                viewModel.notifyBanner(if (ok) "Copied FEN to clipboard." else "Could not copy FEN.")
            },
            onCopyPgn = {
                val ok = onCopyToClipboard("PGN", viewModel.exportCurrentPgn())
                viewModel.notifyBanner(if (ok) "Copied PGN to clipboard." else "Could not copy PGN.")
            },
            onSharePgn = {
                onShareText("Chess PGN", viewModel.exportCurrentPgn())
            },
            onToggleAutoPlay = { viewModel.toggleAutoPlay() },
            isAutoPlaying = state.isAutoPlaying,
            hasMoves = state.moves.isNotEmpty(),
            savedGamesCount = state.savedGames.size,
            openingsCount = OpeningsLibrary.all.size,
            puzzlesCount = PuzzlesLibrary.all.size,
            middlegameMotifsCount = MiddlegameTacticsLibrary.motifs.size,
            middlegameTacticsCount = MiddlegameTacticsLibrary.allDrills.size,
            canSaveCurrent = state.canSaveCurrentGame,
            isCurrentSaved = state.isCurrentGameSaved,
            connectedOnlineCount = state.connectedAccounts.connectedCount
        )
    }

    if (showOnlineAccountsDialog) {
        OnlineAccountsDialog(
            connectedAccounts = state.connectedAccounts,
            savedGames = state.savedGames,
            activeSavedGameId = state.activeSavedGameId,
            isSyncing = state.isSyncingOnline,
            syncingPlatform = state.syncingPlatform,
            syncMessage = state.onlineSyncMessage,
            syncError = state.onlineSyncError,
            onSyncPlatform = { platform, username, limit ->
                viewModel.syncOnlineAccount(platform, username, limit)
            },
            onSyncAll = { limit ->
                viewModel.syncAllConnectedAccounts(limit)
            },
            onDisconnectPlatform = { platform ->
                viewModel.disconnectOnlineAccount(platform)
            },
            onClearMessages = {
                viewModel.clearOnlineSyncMessages()
            },
            onSelectGame = { entry ->
                viewModel.loadSavedGame(entry)
            },
            onDismiss = {
                showOnlineAccountsDialog = false
            }
        )
    }

    if (showImportDialog) {
        ImportPgnDialog(
            onDismiss = { showImportDialog = false },
            onImportText = { pgnText, saveToLibrary, customTitle ->
                viewModel.importPgnText(
                    rawText = pgnText,
                    sourceLabel = "Pasted PGN",
                    saveToLibrary = saveToLibrary,
                    customTitle = customTitle
                )
            },
            onPasteFromClipboard = onPasteFromClipboard,
            onPickPgnFile = onPickPgnFile
        )
    }

    if (showSavedGamesDialog) {
        SavedGamesDialog(
            savedGames = state.savedGames,
            activeSavedGameId = state.activeSavedGameId,
            onSelectGame = { viewModel.loadSavedGame(it) },
            onRenameGame = { id, newTitle -> viewModel.renameSavedGame(id, newTitle) },
            onDeleteGame = { id -> viewModel.deleteSavedGame(id) },
            onDismiss = { showSavedGamesDialog = false },
            onOpenOnlineSync = {
                viewModel.clearOnlineSyncMessages()
                showOnlineAccountsDialog = true
            }
        )
    }

    if (showSaveGameDialog) {
        SaveGameDialog(
            initialTitle = viewModel.suggestedSaveTitle(),
            source = state.activeGameSource,
            isExistingSaved = state.activeSavedGameId != null,
            onSave = { title, overwriteExisting ->
                viewModel.saveCurrentGame(titleInput = title, overwriteExisting = overwriteExisting)
            },
            onDismiss = { showSaveGameDialog = false }
        )
    }

    if (showOpeningsDialog) {
        OpeningsBrowserDialog(
            progress = state.trainingProgress,
            onSelectTrain = { viewModel.startOpeningTrainer(it) },
            onSelectTrainFamily = { viewModel.startOpeningFamilyTrainer(it) },
            onSelectAnalyze = { viewModel.analyzeOpeningInStockfish(it) },
            onDismiss = { showOpeningsDialog = false }
        )
    }

    if (showPuzzlesDialog) {
        PuzzlesBrowserDialog(
            progress = state.trainingProgress,
            onSelectPuzzle = { viewModel.startPuzzle(it) },
            onSelectNextUnsolved = { viewModel.startNextUnsolvedPuzzle() },
            onSelectAnalyzePuzzle = { viewModel.analyzePuzzleInStockfish(it) },
            onDismiss = { showPuzzlesDialog = false }
        )
    }

    if (showMiddlegameTacticsDialog) {
        MiddlegameTacticsBrowserDialog(
            progress = state.trainingProgress,
            onSelectDrill = { viewModel.startMiddlegameTactic(it) },
            onSelectDrillMotif = { viewModel.startMotifSequentialDrills(it) },
            onSelectAnalyze = { viewModel.analyzeMiddlegameTacticInStockfish(it) },
            onDismiss = { showMiddlegameTacticsDialog = false }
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
            engineConfig = state.engineConfig,
            showEngineLines = state.showEngineLines,
            boardTheme = state.boardTheme,
            pieceSet = state.pieceSet,
            soundPack = state.soundPack,
            isFlipped = state.isFlipped,
            isSoundEnabled = state.isSoundEnabled,
            playVsEngine = state.playVsEngine,
            onSetDepth = { viewModel.setAnalysisDepth(it) },
            onSetThreads = { viewModel.setEngineThreads(it) },
            onSetHashMb = { viewModel.setEngineHashMb(it) },
            onSetMultiPv = { viewModel.setEngineMultiPv(it) },
            onToggleInfiniteLive = { viewModel.toggleInfiniteLiveAnalysis() },
            onToggleShowEngineLines = { viewModel.toggleShowEngineLines() },
            onToggleLimitStrength = { viewModel.toggleLimitStrength() },
            onSetUciElo = { viewModel.setEngineUciElo(it) },
            onCycleTheme = { viewModel.cycleBoardTheme() },
            onOpenAppearanceStudio = {
                showEngineDialog = false
                showAppearanceStudioDialog = true
            },
            onFlipBoard = { viewModel.toggleFlipBoard() },
            onToggleSound = { viewModel.toggleSound() },
            onTogglePlayVsSf = { viewModel.togglePlayVsEngine() },
            onReAnalyze = { viewModel.startFullGameReview() },
            onOpenLicenses = { showLicensesDialog = true },
            onDismiss = { showEngineDialog = false }
        )
    }

    if (showLicensesDialog) {
        LicensesDialog(onDismiss = { showLicensesDialog = false })
    }

    if (showAppearanceStudioDialog) {
        AppearanceStudioDialog(
            boardTheme = state.boardTheme,
            pieceSet = state.pieceSet,
            soundPack = state.soundPack,
            isSoundEnabled = state.isSoundEnabled,
            masterVolume = state.masterVolume,
            isHapticsEnabled = state.isHapticsEnabled,
            onSelectBoardTheme = { viewModel.selectBoardTheme(it) },
            onSelectPieceSet = { viewModel.selectPieceSet(it) },
            onSelectSoundPack = { viewModel.selectSoundPack(it) },
            onSetMasterVolume = { viewModel.setMasterVolume(it) },
            onPreviewSound = { viewModel.previewCurrentSound() },
            onToggleHaptics = { viewModel.toggleHaptics() },
            onApplyPreset = { theme, pieces, sound ->
                viewModel.applyAppearancePreset(theme, pieces, sound)
            },
            onToggleSound = { viewModel.toggleSound() },
            onDismiss = { showAppearanceStudioDialog = false }
        )
    }
}

@Composable
internal fun ChessComTopBar(
    title: String,
    onBack: () -> Unit,
    onOpenGames: () -> Unit,
    onOpenSettings: () -> Unit,
    showSaveAction: Boolean = false,
    isSaved: Boolean = false,
    onSaveGame: (() -> Unit)? = null,
    statusSubtitle: String? = null,
    statusSubtitleColor: Color = ChessDesignTokens.TextSecondary,
    statusActionLabel: String? = null,
    onStatusAction: (() -> Unit)? = null,
    reviewProgress: Float? = null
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
                .height(52.dp)
                .padding(horizontal = 4.dp)
        ) {
            TactilePressBox(
                onClick = onBack,
                shape = CircleShape,
                modifier = Modifier
                    .size(48.dp)
                    .semantics { contentDescription = "Back" }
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

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 6.dp)
            ) {
                Text(
                    text = title,
                    color = ChessDesignTokens.TextPrimary,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = if (statusSubtitle != null) 16.sp else 18.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (statusSubtitle != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = statusSubtitle,
                            color = statusSubtitleColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            style = ChessDesignTokens.TabularStyle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (statusActionLabel != null && onStatusAction != null) {
                            Text(
                                text = statusActionLabel,
                                color = ChessDesignTokens.AccentGreenHighlight,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .clickable(onClick = onStatusAction)
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (showSaveAction && onSaveGame != null) {
                    TactilePressBox(
                        onClick = onSaveGame,
                        shape = CircleShape,
                        modifier = Modifier
                            .size(48.dp)
                            .semantics { contentDescription = if (isSaved) "Update Saved Game" else "Save Game" }
                    ) {
                        Canvas(modifier = Modifier.size(20.dp)) {
                            val w = size.width
                            val h = size.height
                            val strokeW = size.minDimension * 0.11f
                            val bookmark = Path().apply {
                                moveTo(w * 0.27f, h * 0.16f)
                                lineTo(w * 0.73f, h * 0.16f)
                                lineTo(w * 0.73f, h * 0.84f)
                                lineTo(w * 0.50f, h * 0.65f)
                                lineTo(w * 0.27f, h * 0.84f)
                                close()
                            }
                            if (isSaved) {
                                drawPath(bookmark, color = ChessDesignTokens.AccentGreenHighlight, style = Fill)
                            } else {
                                drawPath(
                                    bookmark,
                                    color = ChessDesignTokens.TextSecondary,
                                    style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                            }
                        }
                    }
                }
                TactilePressBox(
                    onClick = onOpenGames,
                    shape = CircleShape,
                    modifier = Modifier
                        .size(48.dp)
                        .semantics { contentDescription = "Games and Import" }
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
                    modifier = Modifier
                        .size(48.dp)
                        .semantics { contentDescription = "Engine Settings" }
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
        // Fixed 2dp edge slot: displays live full-review progress or hairline divider with 0dp layout shift
        Box(
            contentAlignment = Alignment.BottomCenter,
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
        ) {
            if (reviewProgress != null) {
                LinearProgressIndicator(
                    progress = reviewProgress,
                    color = ChessDesignTokens.AccentGreen,
                    trackColor = ChessDesignTokens.SurfaceRecessed,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Divider(color = ChessDesignTokens.BorderSubtle.copy(alpha = 0.65f), thickness = 1.dp)
            }
        }
    }
}

@Composable
private fun MatchInfoStrip(
    state: ReviewUiState,
    modifier: Modifier = Modifier
) {
    val lead = state.capturedMaterial.whiteMaterialLeadPawns
    val whiteTurn = state.currentPosition.sideToMove == PieceColor.WHITE
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier
            .fillMaxWidth()
            .background(ChessDesignTokens.SurfaceRecessed)
            .border(width = 0.5.dp, color = ChessDesignTokens.BorderSubtle)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        // White Player Info Chip + Captured Black Pieces
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            PlayerMiniAvatar(isWhite = true, activeTurn = whiteTurn, pieceSet = state.pieceSet)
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
                        pieceSet = state.pieceSet,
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
                color = ChessDesignTokens.AccentGold.copy(alpha = 0.72f),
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
                        pieceSet = state.pieceSet,
                        materialLead = (-lead).takeIf { lead < 0 }
                    )
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
            PlayerMiniAvatar(isWhite = false, activeTurn = !whiteTurn, pieceSet = state.pieceSet)
        }
    }
}

@Composable
private fun PlayerMiniAvatar(
    isWhite: Boolean,
    activeTurn: Boolean,
    pieceSet: PieceSet
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(24.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (isWhite) Color(0xFF332F2A) else Color(0xFF23211E))
            .border(
                width = if (activeTurn) 1.5.dp else 1.dp,
                color = if (activeTurn) ChessDesignTokens.AccentGold else ChessDesignTokens.BorderSubtle,
                shape = RoundedCornerShape(6.dp)
            )
    ) {
        Canvas(modifier = Modifier.size(18.dp)) {
            drawPiece(
                piece = Piece(if (isWhite) PieceColor.WHITE else PieceColor.BLACK, PieceType.KING),
                topLeft = Offset.Zero,
                squareSize = size.minDimension,
                pieceSet = pieceSet,
                drawShadow = false
            )
        }
    }
}

@Composable
private fun CapturedPiecesCompactRow(
    capturedTypes: List<PieceType>,
    capturedPieceColor: PieceColor,
    pieceSet: PieceSet,
    materialLead: Int?
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        capturedTypes.take(7).forEach { pt ->
            Canvas(modifier = Modifier.size(11.dp)) {
                drawPiece(
                    piece = Piece(capturedPieceColor, pt),
                    topLeft = Offset.Zero,
                    squareSize = size.minDimension,
                    pieceSet = pieceSet,
                    drawShadow = false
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
    showLineActive: Boolean,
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
            .height(58.dp)
            .background(ChessDesignTokens.SurfaceRecessed)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        BottomBarIconTab(
            label = if (showLineActive) "Reset" else "Show",
            enabled = canShowLine,
            active = showLineActive,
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
            height = 46.dp,
            bevelDepth = 3.dp,
            contentPadding = PaddingValues(horizontal = 10.dp),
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
                fontSize = 15.5.sp,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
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
            .height(46.dp)
            .background(
                color = if (active) ChessDesignTokens.SurfaceElevated.copy(alpha = 0.75f) else Color.Transparent,
                shape = ChessDesignTokens.ButtonShape
            )
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Canvas(modifier = Modifier.size(17.dp)) {
                iconDraw(contentColor)
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                color = contentColor,
                fontSize = 10.sp,
                fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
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
