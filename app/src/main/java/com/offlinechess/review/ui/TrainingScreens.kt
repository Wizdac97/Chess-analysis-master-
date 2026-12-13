package com.offlinechess.review.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.offlinechess.review.chess.PieceColor
import com.offlinechess.review.chess.PieceType
import com.offlinechess.review.training.OpeningTrainerSession
import com.offlinechess.review.training.PuzzleSession
import com.offlinechess.review.training.PuzzleStatus
import com.offlinechess.review.training.TrainingProgress

@Composable
fun OpeningTrainerScreen(
    session: OpeningTrainerSession,
    progress: TrainingProgress,
    boardTheme: BoardTheme,
    pieceSet: PieceSet,
    onMoveAttempt: (fromSq: Int, toSq: Int) -> Boolean,
    onSelectPromotion: (PieceType) -> Unit,
    onDismissPromotion: () -> Unit,
    onIllegalMove: () -> Unit,
    onHint: () -> Unit,
    onRevealStep: () -> Unit,
    onRestart: () -> Unit,
    onFlipBoard: () -> Unit,
    onAnalyzeInStockfish: () -> Unit,
    onNextOpening: () -> Unit,
    onOpenOpeningsList: () -> Unit,
    onExit: () -> Unit
) {
    val isMastered = session.opening.id in progress.masteredOpeningIds
    val progressFrac = if (session.totalPlies > 0) {
        (session.currentPly.toFloat() / session.totalPlies.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ChessDesignTokens.BgApp)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // 1. Top Navigation & Opening Metadata Header
        val subtitleText = buildString {
            session.familyProgressLabel?.let {
                append(it)
                append(" • ")
            }
            append(session.opening.eco)
            append(" • ")
            append(session.opening.variation)
        }
        TrainingTopBar(
            title = session.familyName ?: session.opening.name,
            subtitle = subtitleText,
            badgeText = if (session.isCompleted || isMastered) "Mastered ✓" else "${session.currentPly}/${session.totalPlies}",
            badgeColor = if (session.isCompleted || isMastered) ChessDesignTokens.AccentGreenHighlight else ChessDesignTokens.AccentGoldHighlight,
            onBack = onExit,
            onFlip = onFlipBoard,
            onOpenList = onOpenOpeningsList,
            listButtonLabel = "All"
        )

        LinearProgressIndicator(
            progress = progressFrac,
            color = ChessDesignTokens.AccentGreen,
            trackColor = ChessDesignTokens.SurfaceRecessed,
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
        )

        // 2. Coach Tip, Line Type & Post-Line Strategic Plans Banner
        val bannerBorder = when {
            session.isCompleted -> ChessDesignTokens.AccentGreen
            session.isWrongFeedback -> ChessDesignTokens.StatusEndRed
            session.hintLevel > 0 -> ChessDesignTokens.AccentGold
            else -> ChessDesignTokens.BorderSubtle
        }
        val bannerHeader = when {
            session.isCompleted && session.isFamilyMode ->
                "Line ${session.familyQueueIndex + 1}/${session.familyQueue.size} Mastered!"
            session.isCompleted -> "Opening Line Mastered!"
            session.isWrongFeedback -> "Not the Book Move"
            session.isAutoReplying -> "Opponent Playing Book Reply…"
            session.opening.side == PieceColor.WHITE -> "Your Turn (White) — Play the Book Move"
            else -> "Your Turn (Black) — Play the Book Move"
        }
        val headerColor = when {
            session.isCompleted -> ChessDesignTokens.AccentGreenHighlight
            session.isWrongFeedback -> Color(0xFFFF7A70)
            else -> ChessDesignTokens.AccentGoldHighlight
        }
        val typeColor = lineTypeColor(session.opening.lineType)

        Surface(
            color = ChessDesignTokens.SurfaceElevated,
            shape = ChessDesignTokens.CardShape,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp)
                .border(1.dp, bannerBorder, ChessDesignTokens.CardShape)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 9.dp)
                    .heightIn(max = if (session.isCompleted) 168.dp else 96.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(if (session.opening.side == PieceColor.WHITE) Color(0xFFF4F1EA) else Color(0xFF2B2926))
                            .border(1.dp, ChessDesignTokens.BorderGold, CircleShape)
                    )
                    Text(
                        text = bannerHeader,
                        color = headerColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        color = typeColor.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = session.opening.lineType.label,
                            color = typeColor,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.5.sp,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = session.feedbackMessage,
                    color = ChessDesignTokens.TextPrimary,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    maxLines = if (session.isCompleted) 2 else 3,
                    overflow = TextOverflow.Ellipsis
                )

                // Key Strategic Plans shown after completing the opening line
                if (session.isCompleted && session.opening.strategicPlans.isNotEmpty()) {
                    Surface(
                        color = ChessDesignTokens.SurfaceRecessed,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, ChessDesignTokens.BorderGold.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                            .testTag("opening_strategic_plans_card")
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = "KEY STRATEGIC PLANS AFTER THIS LINE",
                                color = ChessDesignTokens.AccentGoldHighlight,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 10.sp,
                                letterSpacing = 0.6.sp
                            )
                            session.opening.strategicPlans.forEach { plan ->
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "•",
                                        color = ChessDesignTokens.AccentGreenHighlight,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                    Text(
                                        text = plan,
                                        color = ChessDesignTokens.TextSecondary,
                                        fontSize = 11.5.sp,
                                        lineHeight = 15.5.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Interactive Chessboard Stage
        BoxWithConstraints(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 8.dp)
        ) {
            val boardSide = minOf(maxWidth, maxHeight).coerceAtLeast(140.dp)
            ChessBoardView(
                position = session.position,
                lastMove = session.lastMove,
                lastMoveClassification = null,
                bestMoveUci = session.hintArrowUci,
                secondMoveUci = null,
                showBestMoveArrow = session.hintArrowUci != null,
                isFlipped = session.isFlipped,
                boardTheme = boardTheme,
                pieceSet = pieceSet,
                onMoveAttempt = onMoveAttempt,
                pendingPromotion = session.pendingPromotion,
                onSelectPromotion = onSelectPromotion,
                onDismissPromotion = onDismissPromotion,
                onIllegalMove = onIllegalMove,
                hintSquare = session.hintSquare,
                modifier = Modifier.size(boardSide)
            )
        }

        // 4. Horizontally Scrollable Played Moves Strip (supports deep 20–24 ply mainlines)
        val playedLine = buildString {
            session.opening.moves.take(session.currentPly).forEachIndexed { idx, ply ->
                if (idx % 2 == 0) {
                    if (idx > 0) append(' ')
                    append("${idx / 2 + 1}. ")
                } else {
                    append(' ')
                }
                append(ply.san)
            }
        }.ifBlank { "Play move 1 to begin ${session.opening.variation}." }

        val moveStripScroll = rememberScrollState()
        LaunchedEffect(session.currentPly, session.opening.id) {
            moveStripScroll.animateScrollTo(moveStripScroll.maxValue)
        }

        Surface(
            color = ChessDesignTokens.SurfaceRecessed,
            shape = ChessDesignTokens.ButtonShape,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .border(1.dp, ChessDesignTokens.BorderSubtle, ChessDesignTokens.ButtonShape)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(moveStripScroll)
                    .padding(horizontal = 10.dp, vertical = 7.dp)
            ) {
                Text(
                    text = playedLine,
                    color = ChessDesignTokens.TextSecondary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.5.sp,
                    maxLines = 1
                )
            }
        }

        // 5. Bottom Control Dock (Hint, Step, Reset, Analyze, Next)
        Column(
            verticalArrangement = Arrangement.spacedBy(7.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                TactileBevelButton(
                    onClick = onHint,
                    enabled = session.isUserTurn,
                    isPrimary = false,
                    height = 44.dp,
                    bevelDepth = 2.dp,
                    borderStroke = BorderStroke(1.dp, ChessDesignTokens.BorderGold),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("opening_hint_button")
                ) {
                    Text(
                        text = if (session.hintLevel == 0) "Hint" else "Show Arrow",
                        color = ChessDesignTokens.AccentGoldHighlight,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
                TactileBevelButton(
                    onClick = onRevealStep,
                    enabled = session.isUserTurn,
                    isPrimary = false,
                    height = 44.dp,
                    bevelDepth = 2.dp,
                    borderStroke = BorderStroke(1.dp, ChessDesignTokens.BorderSubtle),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("opening_step_button")
                ) {
                    Text(
                        text = "Play Move",
                        color = ChessDesignTokens.SecondaryButtonText,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp
                    )
                }
                TactileBevelButton(
                    onClick = onRestart,
                    isPrimary = false,
                    height = 44.dp,
                    bevelDepth = 2.dp,
                    borderStroke = BorderStroke(1.dp, ChessDesignTokens.BorderSubtle),
                    modifier = Modifier
                        .weight(0.85f)
                        .testTag("opening_restart_button")
                ) {
                    Text(
                        text = "Reset",
                        color = ChessDesignTokens.SecondaryButtonText,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                TactileBevelButton(
                    onClick = onAnalyzeInStockfish,
                    isPrimary = false,
                    height = 44.dp,
                    bevelDepth = 2.dp,
                    borderStroke = BorderStroke(1.dp, ChessDesignTokens.AccentGreen.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("opening_analyze_button")
                ) {
                    Text(
                        text = "Analyze in Stockfish",
                        color = ChessDesignTokens.AccentGreenHighlight,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp
                    )
                }
                val nextLabel = when {
                    session.isFamilyMode && session.hasNextInFamily ->
                        "Next (${session.familyQueueIndex + 2}/${session.familyQueue.size}) ›"
                    session.isFamilyMode -> "Next Family ›"
                    else -> "Next Line ›"
                }
                TactileBevelButton(
                    onClick = onNextOpening,
                    isPrimary = session.isCompleted,
                    height = 44.dp,
                    bevelDepth = if (session.isCompleted) 3.dp else 2.dp,
                    borderStroke = if (session.isCompleted) null else BorderStroke(1.dp, ChessDesignTokens.BorderSubtle),
                    modifier = Modifier
                        .weight(0.95f)
                        .testTag("opening_next_button")
                ) {
                    Text(
                        text = nextLabel,
                        color = if (session.isCompleted) ChessDesignTokens.TextWhite else ChessDesignTokens.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun PuzzleSolverScreen(
    session: PuzzleSession,
    progress: TrainingProgress,
    boardTheme: BoardTheme,
    pieceSet: PieceSet,
    onMoveAttempt: (fromSq: Int, toSq: Int) -> Boolean,
    onSelectPromotion: (PieceType) -> Unit,
    onDismissPromotion: () -> Unit,
    onIllegalMove: () -> Unit,
    onHint: () -> Unit,
    onRevealSolution: () -> Unit,
    onRetry: () -> Unit,
    onFlipBoard: () -> Unit,
    onAnalyzeInStockfish: () -> Unit,
    onNextPuzzle: () -> Unit,
    onOpenPuzzlesList: () -> Unit,
    onExit: () -> Unit
) {
    val tierColor = eloTierColor(session.puzzle.tier)
    val isFinished = session.status == PuzzleStatus.SOLVED || session.status == PuzzleStatus.REVEALED
    val progressFrac = if (session.totalSteps > 0) {
        (session.stepIndex.toFloat() / session.totalSteps.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ChessDesignTokens.BgApp)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // 1. Top Navigation & Elo Metadata Header
        TrainingTopBar(
            title = session.puzzle.title,
            subtitle = "${session.puzzle.theme.label} • Streak ${progress.currentPuzzleStreak} • Rating ${progress.userPuzzleElo}",
            badgeText = "${session.puzzle.elo} Elo",
            badgeColor = tierColor,
            onBack = onExit,
            onFlip = onFlipBoard,
            onOpenList = onOpenPuzzlesList,
            listButtonLabel = "Elo List"
        )

        LinearProgressIndicator(
            progress = progressFrac,
            color = if (session.status == PuzzleStatus.SOLVED) ChessDesignTokens.AccentGreen else tierColor,
            trackColor = ChessDesignTokens.SurfaceRecessed,
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
        )

        // 2. Tactical Status & Explanation Banner
        val bannerBorder = when (session.status) {
            PuzzleStatus.SOLVED -> ChessDesignTokens.AccentGreen
            PuzzleStatus.WRONG_MOVE -> ChessDesignTokens.StatusEndRed
            PuzzleStatus.REVEALED -> ChessDesignTokens.AccentGold
            PuzzleStatus.IN_PROGRESS -> if (session.hintLevel > 0) ChessDesignTokens.AccentGold else ChessDesignTokens.BorderSubtle
        }
        val statusHeadline = when (session.status) {
            PuzzleStatus.SOLVED -> {
                val deltaStr = session.eloDelta?.let { d -> if (d > 0) " (+$d Rating)" else "" } ?: ""
                "Puzzle Solved!$deltaStr"
            }
            PuzzleStatus.REVEALED -> "Solution Revealed"
            PuzzleStatus.WRONG_MOVE -> "Not Quite — Try Again"
            PuzzleStatus.IN_PROGRESS -> {
                if (session.isAutoReplying) {
                    "Opponent Responding…"
                } else {
                    val sideLabel = if (session.position.sideToMove == PieceColor.WHITE) "White" else "Black"
                    "$sideLabel to Move • ${session.puzzle.tier.shortTitle}"
                }
            }
        }
        val headlineColor = when (session.status) {
            PuzzleStatus.SOLVED -> ChessDesignTokens.AccentGreenHighlight
            PuzzleStatus.WRONG_MOVE -> Color(0xFFFF7A70)
            PuzzleStatus.REVEALED -> ChessDesignTokens.AccentGoldHighlight
            PuzzleStatus.IN_PROGRESS -> tierColor
        }

        Surface(
            color = ChessDesignTokens.SurfaceElevated,
            shape = ChessDesignTokens.CardShape,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp)
                .border(1.dp, bannerBorder, ChessDesignTokens.CardShape)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(if (session.position.sideToMove == PieceColor.WHITE) Color(0xFFF4F1EA) else Color(0xFF2B2926))
                            .border(1.dp, ChessDesignTokens.BorderGold, CircleShape)
                    )
                    Text(
                        text = statusHeadline,
                        color = headlineColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = session.feedbackMessage,
                    color = ChessDesignTokens.TextPrimary,
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // 3. Interactive Chessboard Stage
        BoxWithConstraints(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 8.dp)
        ) {
            val boardSide = minOf(maxWidth, maxHeight).coerceAtLeast(140.dp)
            ChessBoardView(
                position = session.position,
                lastMove = session.lastMove,
                lastMoveClassification = null,
                bestMoveUci = session.hintArrowUci,
                secondMoveUci = null,
                showBestMoveArrow = session.hintArrowUci != null,
                isFlipped = session.isFlipped,
                boardTheme = boardTheme,
                pieceSet = pieceSet,
                onMoveAttempt = onMoveAttempt,
                pendingPromotion = session.pendingPromotion,
                onSelectPromotion = onSelectPromotion,
                onDismissPromotion = onDismissPromotion,
                onIllegalMove = onIllegalMove,
                hintSquare = session.hintSquare,
                modifier = Modifier.size(boardSide)
            )
        }

        // 4. Bottom Action Dock (Hint, Solution, Retry, Analyze, Next Elo)
        Column(
            verticalArrangement = Arrangement.spacedBy(7.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                TactileBevelButton(
                    onClick = onHint,
                    enabled = session.isUserTurn,
                    isPrimary = false,
                    height = 44.dp,
                    bevelDepth = 2.dp,
                    borderStroke = BorderStroke(1.dp, ChessDesignTokens.BorderGold),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("puzzle_hint_button")
                ) {
                    Text(
                        text = if (session.hintLevel == 0) "Hint" else "Show Arrow",
                        color = ChessDesignTokens.AccentGoldHighlight,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
                TactileBevelButton(
                    onClick = onRevealSolution,
                    enabled = !isFinished && !session.isAutoReplying,
                    isPrimary = false,
                    height = 44.dp,
                    bevelDepth = 2.dp,
                    borderStroke = BorderStroke(1.dp, ChessDesignTokens.BorderSubtle),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("puzzle_solution_button")
                ) {
                    Text(
                        text = "Solution",
                        color = ChessDesignTokens.SecondaryButtonText,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp
                    )
                }
                TactileBevelButton(
                    onClick = onRetry,
                    isPrimary = false,
                    height = 44.dp,
                    bevelDepth = 2.dp,
                    borderStroke = BorderStroke(1.dp, ChessDesignTokens.BorderSubtle),
                    modifier = Modifier
                        .weight(0.85f)
                        .testTag("puzzle_retry_button")
                ) {
                    Text(
                        text = "Retry",
                        color = ChessDesignTokens.SecondaryButtonText,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                TactileBevelButton(
                    onClick = onAnalyzeInStockfish,
                    isPrimary = false,
                    height = 44.dp,
                    bevelDepth = 2.dp,
                    borderStroke = BorderStroke(1.dp, ChessDesignTokens.AccentGreen.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("puzzle_analyze_button")
                ) {
                    Text(
                        text = "Analyze in Stockfish",
                        color = ChessDesignTokens.AccentGreenHighlight,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp
                    )
                }
                TactileBevelButton(
                    onClick = onNextPuzzle,
                    isPrimary = isFinished,
                    height = 44.dp,
                    bevelDepth = if (isFinished) 3.dp else 2.dp,
                    borderStroke = if (isFinished) null else BorderStroke(1.dp, ChessDesignTokens.BorderSubtle),
                    modifier = Modifier
                        .weight(0.85f)
                        .testTag("puzzle_next_button")
                ) {
                    Text(
                        text = "Next Elo ›",
                        color = if (isFinished) ChessDesignTokens.TextWhite else ChessDesignTokens.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp
                    )
                }
            }
        }
    }
}

@Composable
internal fun TrainingTopBar(
    title: String,
    subtitle: String,
    badgeText: String,
    badgeColor: Color,
    onBack: () -> Unit,
    onFlip: () -> Unit,
    onOpenList: () -> Unit,
    listButtonLabel: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .background(ChessDesignTokens.BgApp)
            .padding(horizontal = 6.dp)
    ) {
        TactilePressBox(
            onClick = onBack,
            shape = CircleShape,
            modifier = Modifier
                .size(48.dp)
                .semantics { contentDescription = "Back to Analysis Board" }
                .testTag("training_back_button")
        ) {
            Text(
                text = "←",
                color = ChessDesignTokens.TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = title,
                    color = ChessDesignTokens.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Surface(
                    color = badgeColor.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(7.dp),
                    modifier = Modifier.border(1.dp, badgeColor.copy(alpha = 0.5f), RoundedCornerShape(7.dp))
                ) {
                    Text(
                        text = badgeText,
                        color = badgeColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        style = ChessDesignTokens.TabularStyle,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            Text(
                text = subtitle,
                color = ChessDesignTokens.TextSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        TactilePressBox(
            onClick = onFlip,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .size(44.dp)
                .semantics { contentDescription = "Flip chessboard" }
                .testTag("training_flip_button")
        ) {
            Text(
                text = "⇅",
                color = ChessDesignTokens.TextSecondary,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp
            )
        }

        Surface(
            color = ChessDesignTokens.SurfaceElevated,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .border(1.dp, ChessDesignTokens.BorderSubtle, RoundedCornerShape(8.dp))
                .testTag("training_open_list_button")
        ) {
            TactilePressBox(
                onClick = onOpenList,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
            ) {
                Text(
                    text = listButtonLabel,
                    color = ChessDesignTokens.AccentGoldHighlight,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.5.sp
                )
            }
        }
    }
}
