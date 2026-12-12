package com.offlinechess.review.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.offlinechess.review.analysis.MoveClassification
import com.offlinechess.review.chess.ChessMove
import com.offlinechess.review.chess.ChessPosition
import com.offlinechess.review.chess.ChessPuzzle
import com.offlinechess.review.chess.OpeningCatalog
import com.offlinechess.review.chess.OpeningFamily
import com.offlinechess.review.chess.OpeningVariation
import com.offlinechess.review.chess.PieceColor
import com.offlinechess.review.chess.PuzzleCatalog
import com.offlinechess.review.chess.PuzzleDifficulty
import kotlinx.coroutines.delay

enum class TrainingFeature {
    OPENINGS,
    PUZZLES
}

private data class OpeningTimelineStep(
    val position: ChessPosition,
    val lastMove: ChessMove?,
    val san: String?
)

private fun buildOpeningTimeline(variation: OpeningVariation): List<OpeningTimelineStep> {
    val steps = mutableListOf(OpeningTimelineStep(ChessPosition.initial(), null, null))
    var pos = ChessPosition.initial()
    for (san in variation.movesSan) {
        val move = pos.sanToMove(san) ?: break
        pos = pos.applyMove(move)
        steps += OpeningTimelineStep(position = pos, lastMove = move, san = san)
    }
    return steps
}

@Composable
fun OpeningsScreen(
    boardTheme: BoardTheme,
    pieceSet: PieceSet,
    onBack: () -> Unit,
    onOpenGames: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenInStockfish: (pgn: String, flipped: Boolean) -> Unit
) {
    var selectedPair by remember { mutableStateOf<Pair<OpeningFamily, OpeningVariation>?>(null) }

    val activeSelection = selectedPair
    if (activeSelection != null) {
        BackHandler { selectedPair = null }
        OpeningVariationViewer(
            family = activeSelection.first,
            variation = activeSelection.second,
            boardTheme = boardTheme,
            pieceSet = pieceSet,
            onBackToCatalog = { selectedPair = null },
            onOpenGames = onOpenGames,
            onOpenSettings = onOpenSettings,
            onOpenInStockfish = onOpenInStockfish
        )
    } else {
        OpeningsCatalogView(
            onSelectVariation = { family, variation -> selectedPair = family to variation },
            onBack = onBack,
            onOpenGames = onOpenGames,
            onOpenSettings = onOpenSettings
        )
    }
}

@Composable
private fun OpeningsCatalogView(
    onSelectVariation: (OpeningFamily, OpeningVariation) -> Unit,
    onBack: () -> Unit,
    onOpenGames: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ChessDesignTokens.BgApp)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        ChessComTopBar(
            title = "Openings",
            onBack = onBack,
            onOpenGames = onOpenGames,
            onOpenSettings = onOpenSettings
        )

        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Text(
                text = "Study key opening lines move by move, or launch any variation straight into Stockfish analysis.",
                color = ChessDesignTokens.TextSecondary,
                fontSize = 12.5.sp,
                lineHeight = 18.sp
            )

            for (family in OpeningCatalog.families) {
                Surface(
                    color = ChessDesignTokens.SurfaceElevated,
                    shape = ChessDesignTokens.CardShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ChessDesignTokens.BorderGold, ChessDesignTokens.CardShape)
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = family.name,
                                    color = ChessDesignTokens.TextPrimary,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = family.tagline,
                                    color = ChessDesignTokens.TextSecondary,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                color = ChessDesignTokens.AccentGold.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, ChessDesignTokens.BorderGold)
                            ) {
                                Text(
                                    text = family.ecoRange,
                                    color = ChessDesignTokens.AccentGoldHighlight,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    style = ChessDesignTokens.TabularStyle,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Text(
                            text = family.overview,
                            color = ChessDesignTokens.TextMuted,
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            for (variation in family.variations) {
                                Surface(
                                    color = ChessDesignTokens.SurfaceRecessed,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .border(1.dp, ChessDesignTokens.BorderSubtle, RoundedCornerShape(10.dp))
                                        .clickable { onSelectVariation(family, variation) }
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Surface(
                                                    color = ChessDesignTokens.SurfaceHover,
                                                    shape = RoundedCornerShape(6.dp)
                                                ) {
                                                    Text(
                                                        text = variation.eco,
                                                        color = ChessDesignTokens.AccentGoldHighlight,
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        style = ChessDesignTokens.TabularStyle,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                                Text(
                                                    text = variation.name,
                                                    color = ChessDesignTokens.TextPrimary,
                                                    fontSize = 13.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Text(
                                                text = "View ›",
                                                color = ChessDesignTokens.AccentGreenHighlight,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Text(
                                            text = variation.formattedMoves(),
                                            color = ChessDesignTokens.TextSecondary,
                                            fontSize = 11.5.sp,
                                            style = ChessDesignTokens.TabularStyle,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Surface(
                color = ChessDesignTokens.SurfaceRecessed,
                shape = ChessDesignTokens.CardShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ChessDesignTokens.BorderSubtle, ChessDesignTokens.CardShape)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = "More openings (Sicilian, Ruy Lopez, Queen's Gambit…)",
                        color = ChessDesignTokens.TextMuted,
                        fontSize = 11.5.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        color = ChessDesignTokens.AccentGold.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "Soon",
                            color = ChessDesignTokens.AccentGoldHighlight,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OpeningVariationViewer(
    family: OpeningFamily,
    variation: OpeningVariation,
    boardTheme: BoardTheme,
    pieceSet: PieceSet,
    onBackToCatalog: () -> Unit,
    onOpenGames: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenInStockfish: (pgn: String, flipped: Boolean) -> Unit
) {
    val timeline = remember(variation.id) { buildOpeningTimeline(variation) }
    var ply by remember(variation.id) { mutableStateOf(timeline.lastIndex) }
    var isFlipped by remember(variation.id) { mutableStateOf(family.recommendedSide == PieceColor.BLACK) }
    val moveListState = rememberLazyListState()

    LaunchedEffect(ply) {
        if (ply > 0) {
            moveListState.animateScrollToItem((ply - 1).coerceAtLeast(0))
        }
    }

    val currentStep = timeline[ply.coerceIn(0, timeline.lastIndex)]

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ChessDesignTokens.BgApp)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        ChessComTopBar(
            title = family.name,
            onBack = onBackToCatalog,
            onOpenGames = onOpenGames,
            onOpenSettings = onOpenSettings,
            statusSubtitle = "${variation.eco} · ${variation.name}",
            statusSubtitleColor = ChessDesignTokens.AccentGoldHighlight
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            BoxWithConstraints(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxWidth()
            ) {
                val boardSide = minOf(maxWidth, 360.dp)
                ChessBoardView(
                    position = currentStep.position,
                    lastMove = currentStep.lastMove,
                    lastMoveClassification = if (ply > 0) MoveClassification.BOOK else null,
                    bestMoveUci = null,
                    secondMoveUci = null,
                    showBestMoveArrow = false,
                    isFlipped = isFlipped,
                    boardTheme = boardTheme,
                    pieceSet = pieceSet,
                    onMoveAttempt = { _, _ -> false },
                    modifier = Modifier.size(boardSide)
                )
            }

            // Interactive move strip
            Surface(
                color = ChessDesignTokens.SurfaceRecessed,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ChessDesignTokens.BorderSubtle, RoundedCornerShape(10.dp))
            ) {
                LazyRow(
                    state = moveListState,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    itemsIndexed(variation.movesSan) { idx, san ->
                        val movePly = idx + 1
                        val isSelected = movePly == ply
                        val moveLabel = if (idx % 2 == 0) "${idx / 2 + 1}. $san" else san
                        Surface(
                            color = if (isSelected) ChessDesignTokens.AccentGreen.copy(alpha = 0.25f) else Color.Transparent,
                            shape = RoundedCornerShape(6.dp),
                            border = if (isSelected) BorderStroke(1.dp, ChessDesignTokens.AccentGreen) else null,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { ply = movePly }
                        ) {
                            Text(
                                text = moveLabel,
                                color = if (isSelected) ChessDesignTokens.TextWhite else ChessDesignTokens.TextPrimary,
                                fontSize = 12.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                style = ChessDesignTokens.TabularStyle,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            // Step controls
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                TactileBevelButton(
                    onClick = { ply = 0 },
                    enabled = ply > 0,
                    isPrimary = false,
                    height = 40.dp,
                    bevelDepth = 2.dp,
                    borderStroke = BorderStroke(1.dp, ChessDesignTokens.BorderSubtle),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("|<", color = ChessDesignTokens.SecondaryButtonText, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
                TactileBevelButton(
                    onClick = { if (ply > 0) ply-- },
                    enabled = ply > 0,
                    isPrimary = false,
                    height = 40.dp,
                    bevelDepth = 2.dp,
                    borderStroke = BorderStroke(1.dp, ChessDesignTokens.BorderSubtle),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("‹ Prev", color = ChessDesignTokens.SecondaryButtonText, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                }
                TactileBevelButton(
                    onClick = { if (ply < timeline.lastIndex) ply++ },
                    enabled = ply < timeline.lastIndex,
                    isPrimary = false,
                    height = 40.dp,
                    bevelDepth = 2.dp,
                    borderStroke = BorderStroke(1.dp, ChessDesignTokens.BorderSubtle),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Next ›", color = ChessDesignTokens.SecondaryButtonText, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                }
                TactileBevelButton(
                    onClick = { ply = timeline.lastIndex },
                    enabled = ply < timeline.lastIndex,
                    isPrimary = false,
                    height = 40.dp,
                    bevelDepth = 2.dp,
                    borderStroke = BorderStroke(1.dp, ChessDesignTokens.BorderSubtle),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(">|", color = ChessDesignTokens.SecondaryButtonText, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
                TactileBevelButton(
                    onClick = { isFlipped = !isFlipped },
                    isPrimary = false,
                    height = 40.dp,
                    bevelDepth = 2.dp,
                    borderStroke = BorderStroke(1.dp, ChessDesignTokens.BorderGold),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Flip", color = ChessDesignTokens.AccentGoldHighlight, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                }
            }

            // Key ideas card
            Surface(
                color = ChessDesignTokens.SurfaceElevated,
                shape = ChessDesignTokens.CardShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ChessDesignTokens.BorderSubtle, ChessDesignTokens.CardShape)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    Text(
                        text = "Key Strategic Ideas",
                        color = ChessDesignTokens.AccentGoldHighlight,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = variation.summary,
                        color = ChessDesignTokens.TextPrimary,
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp
                    )
                    for (idea in variation.keyIdeas) {
                        Text(
                            text = "• $idea",
                            color = ChessDesignTokens.TextSecondary,
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                    }
                }
            }

            TactileBevelButton(
                onClick = { onOpenInStockfish(variation.toPgn(family.name), isFlipped) },
                isPrimary = true,
                height = 46.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Analyze Line with Stockfish",
                    color = ChessDesignTokens.TextWhite,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp
                )
            }
        }
    }
}

private enum class PuzzleAttemptStatus {
    IN_PROGRESS,
    WRONG_MOVE,
    OPPONENT_REPLYING,
    SOLVED
}

@Composable
fun PuzzlesScreen(
    boardTheme: BoardTheme,
    pieceSet: PieceSet,
    onBack: () -> Unit,
    onOpenGames: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenInStockfish: (pgn: String, flipped: Boolean) -> Unit,
    onPlayIllegalSound: () -> Unit
) {
    var selectedPuzzleIndex by remember { mutableStateOf<Int?>(null) }
    var solvedIds by remember { mutableStateOf(setOf<String>()) }
    var difficultyFilter by remember { mutableStateOf<PuzzleDifficulty?>(null) }

    val activeIdx = selectedPuzzleIndex
    if (activeIdx != null && activeIdx in PuzzleCatalog.puzzles.indices) {
        BackHandler { selectedPuzzleIndex = null }
        val puzzle = PuzzleCatalog.puzzles[activeIdx]
        PuzzleSolverView(
            puzzle = puzzle,
            puzzleIndex = activeIdx,
            totalPuzzles = PuzzleCatalog.puzzles.size,
            boardTheme = boardTheme,
            pieceSet = pieceSet,
            onSolved = { solvedIds = solvedIds + puzzle.id },
            onNextPuzzle = {
                selectedPuzzleIndex = (activeIdx + 1) % PuzzleCatalog.puzzles.size
            },
            onBackToList = { selectedPuzzleIndex = null },
            onOpenGames = onOpenGames,
            onOpenSettings = onOpenSettings,
            onOpenInStockfish = onOpenInStockfish,
            onPlayIllegalSound = onPlayIllegalSound
        )
    } else {
        PuzzleListView(
            solvedIds = solvedIds,
            difficultyFilter = difficultyFilter,
            onSelectFilter = { difficultyFilter = it },
            onSelectPuzzle = { puzzle ->
                val idx = PuzzleCatalog.puzzles.indexOfFirst { it.id == puzzle.id }
                if (idx >= 0) selectedPuzzleIndex = idx
            },
            onBack = onBack,
            onOpenGames = onOpenGames,
            onOpenSettings = onOpenSettings
        )
    }
}

@Composable
private fun PuzzleListView(
    solvedIds: Set<String>,
    difficultyFilter: PuzzleDifficulty?,
    onSelectFilter: (PuzzleDifficulty?) -> Unit,
    onSelectPuzzle: (ChessPuzzle) -> Unit,
    onBack: () -> Unit,
    onOpenGames: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val visiblePuzzles = remember(difficultyFilter) {
        if (difficultyFilter == null) PuzzleCatalog.puzzles
        else PuzzleCatalog.puzzles.filter { it.difficulty == difficultyFilter }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ChessDesignTokens.BgApp)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        ChessComTopBar(
            title = "Puzzles",
            onBack = onBack,
            onOpenGames = onOpenGames,
            onOpenSettings = onOpenSettings,
            statusSubtitle = "Solved ${solvedIds.size} / ${PuzzleCatalog.puzzles.size}",
            statusSubtitleColor = ChessDesignTokens.AccentGreenHighlight
        )

        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            // Difficulty filter chips
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                DifficultyFilterChip(
                    label = "All",
                    selected = difficultyFilter == null,
                    onClick = { onSelectFilter(null) },
                    modifier = Modifier.weight(1f)
                )
                for (diff in PuzzleDifficulty.entries) {
                    DifficultyFilterChip(
                        label = diff.label,
                        selected = difficultyFilter == diff,
                        onClick = { onSelectFilter(diff) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            for (puzzle in visiblePuzzles) {
                val isSolved = puzzle.id in solvedIds
                Surface(
                    color = ChessDesignTokens.SurfaceElevated,
                    shape = ChessDesignTokens.CardShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(ChessDesignTokens.CardShape)
                        .border(
                            1.dp,
                            if (isSolved) ChessDesignTokens.AccentGreen.copy(alpha = 0.7f)
                            else ChessDesignTokens.BorderSubtle,
                            ChessDesignTokens.CardShape
                        )
                        .clickable { onSelectPuzzle(puzzle) }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .background(
                                            if (puzzle.sideToMove == PieceColor.WHITE) Color(0xFFF5F3EE)
                                            else Color(0xFF2B2825),
                                            CircleShape
                                        )
                                        .border(1.dp, ChessDesignTokens.BorderGold, CircleShape)
                                )
                                Text(
                                    text = puzzle.title,
                                    color = ChessDesignTokens.TextPrimary,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = "${puzzle.theme} · ${if (puzzle.sideToMove == PieceColor.WHITE) "White" else "Black"} to move",
                                color = ChessDesignTokens.TextSecondary,
                                fontSize = 11.5.sp
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        if (isSolved) {
                            Surface(
                                color = ChessDesignTokens.AccentGreen.copy(alpha = 0.22f),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, ChessDesignTokens.AccentGreen)
                            ) {
                                Text(
                                    text = "Solved ✓",
                                    color = ChessDesignTokens.AccentGreenHighlight,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        } else {
                            DifficultyBadge(puzzle.difficulty)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DifficultyFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (selected) ChessDesignTokens.AccentGold.copy(alpha = 0.20f) else ChessDesignTokens.SurfaceElevated,
        shape = RoundedCornerShape(9.dp),
        border = BorderStroke(
            1.dp,
            if (selected) ChessDesignTokens.AccentGold else ChessDesignTokens.BorderSubtle
        ),
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(vertical = 8.dp)
        ) {
            Text(
                text = label,
                color = if (selected) ChessDesignTokens.AccentGoldHighlight else ChessDesignTokens.TextSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun DifficultyBadge(difficulty: PuzzleDifficulty) {
    val (bg, fg) = when (difficulty) {
        PuzzleDifficulty.EASY -> ChessDesignTokens.AccentGreen.copy(alpha = 0.16f) to ChessDesignTokens.AccentGreenHighlight
        PuzzleDifficulty.MEDIUM -> ChessDesignTokens.AccentGold.copy(alpha = 0.16f) to ChessDesignTokens.AccentGoldHighlight
        PuzzleDifficulty.HARD -> ChessDesignTokens.StatusEndRed.copy(alpha = 0.18f) to Color(0xFFFF8A80)
    }
    Surface(color = bg, shape = RoundedCornerShape(8.dp)) {
        Text(
            text = difficulty.label,
            color = fg,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun PuzzleSolverView(
    puzzle: ChessPuzzle,
    puzzleIndex: Int,
    totalPuzzles: Int,
    boardTheme: BoardTheme,
    pieceSet: PieceSet,
    onSolved: () -> Unit,
    onNextPuzzle: () -> Unit,
    onBackToList: () -> Unit,
    onOpenGames: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenInStockfish: (pgn: String, flipped: Boolean) -> Unit,
    onPlayIllegalSound: () -> Unit
) {
    val haptics = rememberChessHaptics()
    var position by remember(puzzle.id) { mutableStateOf(ChessPosition.fromFen(puzzle.fen)) }
    var stepIndex by remember(puzzle.id) { mutableStateOf(0) }
    var lastMove by remember(puzzle.id) { mutableStateOf<ChessMove?>(null) }
    var status by remember(puzzle.id) { mutableStateOf(PuzzleAttemptStatus.IN_PROGRESS) }
    var showHint by remember(puzzle.id) { mutableStateOf(false) }
    var pendingPromotion by remember(puzzle.id) { mutableStateOf<Pair<Int, Int>?>(null) }
    val isFlipped = puzzle.sideToMove == PieceColor.BLACK

    // Play opponent's automatic reply when it's an odd stepIndex
    LaunchedEffect(puzzle.id, stepIndex, status) {
        if (status == PuzzleAttemptStatus.OPPONENT_REPLYING && stepIndex < puzzle.solutionUci.size) {
            delay(420L)
            val replyUci = puzzle.solutionUci[stepIndex]
            val replyMove = position.uciToMove(replyUci)
            if (replyMove != null) {
                position = position.applyMove(replyMove)
                lastMove = replyMove
                stepIndex += 1
                status = PuzzleAttemptStatus.IN_PROGRESS
                haptics.move()
            }
        }
    }

    fun submitPlayerMove(move: ChessMove) {
        if (status == PuzzleAttemptStatus.SOLVED || status == PuzzleAttemptStatus.OPPONENT_REPLYING) return
        val expectedUci = puzzle.solutionUci.getOrNull(stepIndex) ?: return
        if (move.toUci().equals(expectedUci, ignoreCase = true)) {
            position = position.applyMove(move)
            lastMove = move
            showHint = false
            stepIndex += 1
            if (stepIndex >= puzzle.solutionUci.size) {
                status = PuzzleAttemptStatus.SOLVED
                haptics.checkOrEnd()
                onSolved()
            } else {
                status = PuzzleAttemptStatus.OPPONENT_REPLYING
                haptics.capture()
            }
        } else {
            status = PuzzleAttemptStatus.WRONG_MOVE
            haptics.illegal()
            onPlayIllegalSound()
        }
    }

    fun handleMoveAttempt(from: Int, to: Int): Boolean {
        if (status == PuzzleAttemptStatus.SOLVED || status == PuzzleAttemptStatus.OPPONENT_REPLYING) return false
        val matching = position.legalMoves().filter { it.from == from && it.to == to }
        if (matching.isEmpty()) {
            haptics.illegal()
            onPlayIllegalSound()
            return false
        }
        if (matching.size > 1) {
            pendingPromotion = from to to
        } else {
            submitPlayerMove(matching.first())
        }
        return true
    }

    val statusBannerText = when (status) {
        PuzzleAttemptStatus.IN_PROGRESS -> {
            val side = if (puzzle.sideToMove == PieceColor.WHITE) "White" else "Black"
            if (stepIndex == 0) "$side to move — Find the winning move"
            else "Great move! Find the follow-up"
        }
        PuzzleAttemptStatus.WRONG_MOVE -> "Not quite — try a sharper move"
        PuzzleAttemptStatus.OPPONENT_REPLYING -> "Correct! Opponent responding…"
        PuzzleAttemptStatus.SOLVED -> "Solved! Brilliant finish"
    }
    val statusBannerColor = when (status) {
        PuzzleAttemptStatus.SOLVED -> ChessDesignTokens.AccentGreenHighlight
        PuzzleAttemptStatus.WRONG_MOVE -> Color(0xFFFF8A80)
        PuzzleAttemptStatus.OPPONENT_REPLYING -> ChessDesignTokens.AccentGoldHighlight
        PuzzleAttemptStatus.IN_PROGRESS -> ChessDesignTokens.TextPrimary
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ChessDesignTokens.BgApp)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        ChessComTopBar(
            title = "Puzzle ${puzzleIndex + 1} / $totalPuzzles",
            onBack = onBackToList,
            onOpenGames = onOpenGames,
            onOpenSettings = onOpenSettings,
            statusSubtitle = "${puzzle.title} · ${puzzle.difficulty.label}",
            statusSubtitleColor = ChessDesignTokens.AccentGoldHighlight
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                color = ChessDesignTokens.SurfaceElevated,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        if (status == PuzzleAttemptStatus.SOLVED) ChessDesignTokens.AccentGreen
                        else ChessDesignTokens.BorderSubtle,
                        RoundedCornerShape(10.dp)
                    )
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = statusBannerText,
                            color = statusBannerColor,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = puzzle.theme,
                            color = ChessDesignTokens.TextSecondary,
                            fontSize = 11.5.sp
                        )
                    }
                    DifficultyBadge(puzzle.difficulty)
                }
            }

            BoxWithConstraints(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxWidth()
            ) {
                val boardSide = minOf(maxWidth, 360.dp)
                ChessBoardView(
                    position = position,
                    lastMove = lastMove,
                    lastMoveClassification = if (status == PuzzleAttemptStatus.SOLVED) MoveClassification.BRILLIANT else null,
                    bestMoveUci = if (showHint && status != PuzzleAttemptStatus.SOLVED) puzzle.solutionUci.getOrNull(stepIndex) else null,
                    secondMoveUci = null,
                    showBestMoveArrow = showHint && status != PuzzleAttemptStatus.SOLVED,
                    isFlipped = isFlipped,
                    boardTheme = boardTheme,
                    pieceSet = pieceSet,
                    onMoveAttempt = { from, to -> handleMoveAttempt(from, to) },
                    pendingPromotion = pendingPromotion,
                    onSelectPromotion = { promoType ->
                        val pending = pendingPromotion ?: return@ChessBoardView
                        pendingPromotion = null
                        val chosen = position.legalMoves().firstOrNull {
                            it.from == pending.first && it.to == pending.second && it.promotion == promoType
                        }
                        if (chosen != null) submitPlayerMove(chosen)
                    },
                    onDismissPromotion = { pendingPromotion = null },
                    onIllegalMove = onPlayIllegalSound,
                    modifier = Modifier.size(boardSide)
                )
            }

            if (showHint && status != PuzzleAttemptStatus.SOLVED) {
                Surface(
                    color = ChessDesignTokens.AccentGold.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ChessDesignTokens.BorderGold, RoundedCornerShape(10.dp))
                ) {
                    Text(
                        text = "Hint: ${puzzle.hint}",
                        color = ChessDesignTokens.AccentGoldHighlight,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                    )
                }
            }

            if (status == PuzzleAttemptStatus.SOLVED) {
                Surface(
                    color = ChessDesignTokens.AccentGreen.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ChessDesignTokens.AccentGreen, RoundedCornerShape(10.dp))
                ) {
                    Text(
                        text = puzzle.explanation,
                        color = ChessDesignTokens.TextPrimary,
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                TactileBevelButton(
                    onClick = { showHint = !showHint },
                    enabled = status != PuzzleAttemptStatus.SOLVED,
                    isPrimary = false,
                    height = 42.dp,
                    bevelDepth = 2.dp,
                    borderStroke = BorderStroke(1.dp, ChessDesignTokens.BorderGold),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = if (showHint) "Hide Hint" else "Hint",
                        color = ChessDesignTokens.AccentGoldHighlight,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp
                    )
                }
                TactileBevelButton(
                    onClick = {
                        position = ChessPosition.fromFen(puzzle.fen)
                        stepIndex = 0
                        lastMove = null
                        status = PuzzleAttemptStatus.IN_PROGRESS
                        showHint = false
                        pendingPromotion = null
                    },
                    isPrimary = false,
                    height = 42.dp,
                    bevelDepth = 2.dp,
                    borderStroke = BorderStroke(1.dp, ChessDesignTokens.BorderSubtle),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "Retry",
                        color = ChessDesignTokens.SecondaryButtonText,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp
                    )
                }
                TactileBevelButton(
                    onClick = { onOpenInStockfish(puzzle.toPgn(), isFlipped) },
                    isPrimary = false,
                    height = 42.dp,
                    bevelDepth = 2.dp,
                    borderStroke = BorderStroke(1.dp, ChessDesignTokens.BorderSubtle),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "Analyze",
                        color = ChessDesignTokens.SecondaryButtonText,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp
                    )
                }
            }

            TactileBevelButton(
                onClick = onNextPuzzle,
                isPrimary = status == PuzzleAttemptStatus.SOLVED,
                height = 46.dp,
                borderStroke = if (status == PuzzleAttemptStatus.SOLVED) null else BorderStroke(1.dp, ChessDesignTokens.BorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (status == PuzzleAttemptStatus.SOLVED) "Next Puzzle ›" else "Skip to Next Puzzle ›",
                    color = if (status == PuzzleAttemptStatus.SOLVED) ChessDesignTokens.TextWhite else ChessDesignTokens.SecondaryButtonText,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp
                )
            }
        }
    }
}
