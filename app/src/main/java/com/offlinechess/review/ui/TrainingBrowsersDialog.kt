package com.offlinechess.review.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.offlinechess.review.chess.ChessPosition
import com.offlinechess.review.chess.PieceColor
import com.offlinechess.review.training.ChessPuzzle
import com.offlinechess.review.training.OpeningCategory
import com.offlinechess.review.training.OpeningLesson
import com.offlinechess.review.training.OpeningsLibrary
import com.offlinechess.review.training.PuzzleEloTier
import com.offlinechess.review.training.PuzzleTheme
import com.offlinechess.review.training.PuzzlesLibrary
import com.offlinechess.review.training.TrainingProgress

private enum class OpeningFilter(val label: String) {
    ALL("All"),
    WHITE("White"),
    BLACK("Black"),
    OPEN("Open 1.e4"),
    SEMI_OPEN("Semi-Open"),
    CLOSED("Closed 1.d4"),
    INDIAN("Indian"),
    FLANK("Flank"),
    GAMBIT("Gambits"),
    MASTERED("Mastered")
}

internal fun eloTierColor(tier: PuzzleEloTier): Color = when (tier) {
    PuzzleEloTier.BEGINNER -> Color(0xFF81C784)
    PuzzleEloTier.NOVICE -> Color(0xFF4DB6AC)
    PuzzleEloTier.INTERMEDIATE -> Color(0xFF64B5F6)
    PuzzleEloTier.ADVANCED -> Color(0xFFFFCA28)
    PuzzleEloTier.EXPERT -> Color(0xFFFF8A65)
    PuzzleEloTier.MASTER -> Color(0xFFF3DA9B)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OpeningsBrowserDialog(
    progress: TrainingProgress,
    onSelectTrain: (OpeningLesson) -> Unit,
    onSelectAnalyze: (OpeningLesson) -> Unit,
    onDismiss: () -> Unit
) {
    val haptics = rememberChessHaptics()
    var query by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(OpeningFilter.ALL) }

    val allOpenings = OpeningsLibrary.all
    val masteredCount = remember(progress.masteredOpeningIds) {
        allOpenings.count { it.id in progress.masteredOpeningIds }
    }

    val filtered = remember(query, selectedFilter, progress.masteredOpeningIds) {
        val q = query.trim().lowercase()
        allOpenings.filter { op ->
            val matchesFilter = when (selectedFilter) {
                OpeningFilter.ALL -> true
                OpeningFilter.WHITE -> op.side == PieceColor.WHITE
                OpeningFilter.BLACK -> op.side == PieceColor.BLACK
                OpeningFilter.OPEN -> op.category == OpeningCategory.OPEN_1E4
                OpeningFilter.SEMI_OPEN -> op.category == OpeningCategory.SEMI_OPEN
                OpeningFilter.CLOSED -> op.category == OpeningCategory.CLOSED_1D4
                OpeningFilter.INDIAN -> op.category == OpeningCategory.INDIAN
                OpeningFilter.FLANK -> op.category == OpeningCategory.FLANK
                OpeningFilter.GAMBIT -> op.category == OpeningCategory.GAMBIT
                OpeningFilter.MASTERED -> op.id in progress.masteredOpeningIds
            }
            val matchesQuery = q.isEmpty() ||
                op.fullTitle.lowercase().contains(q) ||
                op.eco.lowercase().contains(q) ||
                op.summary.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ChessDesignTokens.SurfaceElevated,
        titleContentColor = ChessDesignTokens.TextPrimary,
        shape = ChessDesignTokens.CardShape,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Openings Trainer",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                    Surface(
                        color = ChessDesignTokens.AccentGreen.copy(alpha = 0.20f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "$masteredCount/${allOpenings.size} Mastered",
                            color = ChessDesignTokens.AccentGreenHighlight,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            style = ChessDesignTokens.TabularStyle,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                LinearProgressIndicator(
                    progress = if (allOpenings.isEmpty()) 0f else masteredCount.toFloat() / allOpenings.size.toFloat(),
                    color = ChessDesignTokens.AccentGreen,
                    trackColor = ChessDesignTokens.SurfaceRecessed,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                )
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = "Search opening or ECO (e.g. Sicilian, C50)…",
                            color = ChessDesignTokens.TextMuted,
                            fontSize = 12.sp
                        )
                    },
                    colors = TextFieldDefaults.outlinedTextFieldColors(
                        textColor = ChessDesignTokens.TextPrimary,
                        focusedBorderColor = ChessDesignTokens.AccentGreen,
                        unfocusedBorderColor = ChessDesignTokens.BorderSubtle,
                        cursorColor = ChessDesignTokens.AccentGreenHighlight,
                        containerColor = ChessDesignTokens.SurfaceRecessed
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("openings_search_input")
                )

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(vertical = 2.dp)
                ) {
                    items(OpeningFilter.values()) { filter ->
                        val active = filter == selectedFilter
                        Surface(
                            color = if (active) ChessDesignTokens.AccentGreen.copy(alpha = 0.24f) else ChessDesignTokens.SurfaceRecessed,
                            shape = ChessDesignTokens.ChipShape,
                            modifier = Modifier
                                .border(
                                    1.dp,
                                    if (active) ChessDesignTokens.AccentGreen else ChessDesignTokens.BorderSubtle,
                                    ChessDesignTokens.ChipShape
                                )
                                .clip(ChessDesignTokens.ChipShape)
                                .clickable {
                                    haptics.tap()
                                    selectedFilter = filter
                                }
                        ) {
                            Text(
                                text = filter.label,
                                color = if (active) ChessDesignTokens.AccentGreenHighlight else ChessDesignTokens.TextSecondary,
                                fontSize = 11.5.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                if (filtered.isEmpty()) {
                    EmptyFilterCard(
                        message = "No openings match your current filter.",
                        onClear = {
                            query = ""
                            selectedFilter = OpeningFilter.ALL
                        }
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp)
                    ) {
                        items(filtered, key = { it.id }) { opening ->
                            val isMastered = opening.id in progress.masteredOpeningIds
                            OpeningListCard(
                                opening = opening,
                                isMastered = isMastered,
                                onTrain = {
                                    onDismiss()
                                    onSelectTrain(opening)
                                },
                                onAnalyze = {
                                    onDismiss()
                                    onSelectAnalyze(opening)
                                }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = ChessDesignTokens.AccentGreenHighlight, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
private fun OpeningListCard(
    opening: OpeningLesson,
    isMastered: Boolean,
    onTrain: () -> Unit,
    onAnalyze: () -> Unit
) {
    val haptics = rememberChessHaptics()
    Surface(
        color = ChessDesignTokens.SurfaceRecessed,
        shape = ChessDesignTokens.ButtonShape,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (isMastered) ChessDesignTokens.AccentGreen.copy(alpha = 0.55f) else ChessDesignTokens.BorderSubtle,
                ChessDesignTokens.ButtonShape
            )
            .clip(ChessDesignTokens.ButtonShape)
            .clickable {
                haptics.tap()
                onTrain()
            }
            .testTag("opening_card_${opening.id}")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                // Side dot
                Box(
                    modifier = Modifier
                        .size(11.dp)
                        .clip(CircleShape)
                        .background(if (opening.side == PieceColor.WHITE) Color(0xFFF4F1EA) else Color(0xFF2B2926))
                        .border(1.dp, ChessDesignTokens.BorderGold, CircleShape)
                )
                Surface(
                    color = ChessDesignTokens.SurfaceHover,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = opening.eco,
                        color = ChessDesignTokens.AccentGoldHighlight,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.5.sp,
                        style = ChessDesignTokens.TabularStyle,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Text(
                    text = opening.fullTitle,
                    color = ChessDesignTokens.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (isMastered) {
                    Surface(
                        color = ChessDesignTokens.AccentGreen.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "✓",
                            color = ChessDesignTokens.AccentGreenHighlight,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                        )
                    }
                }
            }

            Text(
                text = opening.previewLine,
                color = ChessDesignTokens.AccentGold,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = opening.summary,
                color = ChessDesignTokens.TextSecondary,
                fontSize = 11.5.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "${if (opening.side == PieceColor.WHITE) "Play White" else "Play Black"} • ${opening.difficulty.label} • ${opening.moves.size} plies",
                    color = ChessDesignTokens.TextMuted,
                    fontSize = 10.5.sp,
                    style = ChessDesignTokens.TabularStyle,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    color = ChessDesignTokens.SurfaceHover,
                    shape = RoundedCornerShape(7.dp),
                    modifier = Modifier
                        .border(1.dp, ChessDesignTokens.BorderSubtle, RoundedCornerShape(7.dp))
                        .clip(RoundedCornerShape(7.dp))
                        .clickable {
                            haptics.tap()
                            onAnalyze()
                        }
                ) {
                    Text(
                        text = "Analyze",
                        color = ChessDesignTokens.SecondaryButtonText,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                    )
                }
                Surface(
                    color = ChessDesignTokens.AccentGreen.copy(alpha = 0.24f),
                    shape = RoundedCornerShape(7.dp),
                    modifier = Modifier
                        .border(1.dp, ChessDesignTokens.AccentGreen, RoundedCornerShape(7.dp))
                        .clip(RoundedCornerShape(7.dp))
                        .clickable {
                            haptics.tap()
                            onTrain()
                        }
                ) {
                    Text(
                        text = if (isMastered) "Replay" else "Train",
                        color = ChessDesignTokens.AccentGreenHighlight,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun PuzzlesBrowserDialog(
    progress: TrainingProgress,
    onSelectPuzzle: (ChessPuzzle) -> Unit,
    onSelectNextUnsolved: () -> Unit,
    onSelectAnalyzePuzzle: (ChessPuzzle) -> Unit,
    onDismiss: () -> Unit
) {
    val haptics = rememberChessHaptics()
    var selectedTier by remember { mutableStateOf<PuzzleEloTier?>(null) }
    var selectedTheme by remember { mutableStateOf<PuzzleTheme?>(null) }
    var onlyUnsolved by remember { mutableStateOf(false) }
    var sortDescending by remember { mutableStateOf(false) }

    val allPuzzles = PuzzlesLibrary.all
    val solvedCount = remember(progress.solvedPuzzleIds) {
        allPuzzles.count { it.id in progress.solvedPuzzleIds }
    }
    val nextUnsolved = remember(progress.solvedPuzzleIds) {
        PuzzlesLibrary.nextUnsolved(progress.solvedPuzzleIds)
    }

    val filtered = remember(selectedTier, selectedTheme, onlyUnsolved, sortDescending, progress.solvedPuzzleIds) {
        val base = allPuzzles.filter { pz ->
            (selectedTier == null || pz.tier == selectedTier) &&
                (selectedTheme == null || pz.theme == selectedTheme) &&
                (!onlyUnsolved || pz.id !in progress.solvedPuzzleIds)
        }
        if (sortDescending) base.sortedByDescending { it.elo } else base.sortedBy { it.elo }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ChessDesignTokens.SurfaceElevated,
        titleContentColor = ChessDesignTokens.TextPrimary,
        shape = ChessDesignTokens.CardShape,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Puzzles by Elo",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                    Surface(
                        color = ChessDesignTokens.SurfaceRecessed,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .border(1.dp, ChessDesignTokens.BorderGold, RoundedCornerShape(8.dp))
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                haptics.tap()
                                sortDescending = !sortDescending
                            }
                            .testTag("puzzles_elo_sort_button")
                    ) {
                        Text(
                            text = if (sortDescending) "Elo ↓ High" else "Elo ↑ Low",
                            color = ChessDesignTokens.AccentGoldHighlight,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                // Compact Stats Row
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    PuzzleStatPill(
                        label = "Solved",
                        value = "$solvedCount/${allPuzzles.size}",
                        accent = ChessDesignTokens.AccentGreenHighlight,
                        modifier = Modifier.weight(1f)
                    )
                    PuzzleStatPill(
                        label = "Streak",
                        value = "${progress.currentPuzzleStreak} (Best ${progress.bestPuzzleStreak})",
                        accent = ChessDesignTokens.AccentGoldHighlight,
                        modifier = Modifier.weight(1.25f)
                    )
                    PuzzleStatPill(
                        label = "Rating",
                        value = progress.userPuzzleElo.toString(),
                        accent = Color(0xFF7CFBF3),
                        modifier = Modifier.weight(0.85f)
                    )
                }
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (nextUnsolved != null) {
                    TactileBevelButton(
                        onClick = {
                            onDismiss()
                            onSelectNextUnsolved()
                        },
                        isPrimary = true,
                        height = 42.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("play_next_unsolved_puzzle_button")
                    ) {
                        Text(
                            text = "Next Unsolved • ${nextUnsolved.elo} Elo (${nextUnsolved.title})",
                            color = ChessDesignTokens.TextWhite,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Elo Tier Filter Strip
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    item {
                        val active = selectedTier == null
                        FilterChipPill(
                            label = "All Elos",
                            active = active,
                            activeColor = ChessDesignTokens.AccentGoldHighlight,
                            onClick = { selectedTier = null }
                        )
                    }
                    items(PuzzleEloTier.values()) { tier ->
                        val active = selectedTier == tier
                        FilterChipPill(
                            label = tier.label,
                            active = active,
                            activeColor = eloTierColor(tier),
                            onClick = { selectedTier = if (active) null else tier }
                        )
                    }
                }

                // Theme & Unsolved Filter Strip
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    item {
                        FilterChipPill(
                            label = "Unsolved",
                            active = onlyUnsolved,
                            activeColor = ChessDesignTokens.AccentGreenHighlight,
                            onClick = { onlyUnsolved = !onlyUnsolved }
                        )
                    }
                    items(PuzzleTheme.values()) { theme ->
                        val active = selectedTheme == theme
                        FilterChipPill(
                            label = theme.label,
                            active = active,
                            activeColor = ChessDesignTokens.AccentGreenHighlight,
                            onClick = { selectedTheme = if (active) null else theme }
                        )
                    }
                }

                if (filtered.isEmpty()) {
                    EmptyFilterCard(
                        message = "No puzzles match those Elo and theme filters.",
                        onClear = {
                            selectedTier = null
                            selectedTheme = null
                            onlyUnsolved = false
                        }
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(7.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 330.dp)
                    ) {
                        items(filtered, key = { it.id }) { puzzle ->
                            val isSolved = puzzle.id in progress.solvedPuzzleIds
                            PuzzleListCard(
                                puzzle = puzzle,
                                isSolved = isSolved,
                                onSolve = {
                                    onDismiss()
                                    onSelectPuzzle(puzzle)
                                },
                                onAnalyze = {
                                    onDismiss()
                                    onSelectAnalyzePuzzle(puzzle)
                                }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = ChessDesignTokens.AccentGreenHighlight, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
private fun PuzzleStatPill(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = ChessDesignTokens.SurfaceRecessed,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier.border(1.dp, ChessDesignTokens.BorderSubtle, RoundedCornerShape(8.dp))
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp)
        ) {
            Text(
                text = label,
                color = ChessDesignTokens.TextMuted,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = value,
                color = accent,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                style = ChessDesignTokens.TabularStyle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun FilterChipPill(
    label: String,
    active: Boolean,
    activeColor: Color,
    onClick: () -> Unit
) {
    val haptics = rememberChessHaptics()
    Surface(
        color = if (active) activeColor.copy(alpha = 0.20f) else ChessDesignTokens.SurfaceRecessed,
        shape = ChessDesignTokens.ChipShape,
        modifier = Modifier
            .border(
                1.dp,
                if (active) activeColor.copy(alpha = 0.8f) else ChessDesignTokens.BorderSubtle,
                ChessDesignTokens.ChipShape
            )
            .clip(ChessDesignTokens.ChipShape)
            .clickable {
                haptics.tap()
                onClick()
            }
    ) {
        Text(
            text = label,
            color = if (active) activeColor else ChessDesignTokens.TextSecondary,
            fontSize = 11.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            style = ChessDesignTokens.TabularStyle,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun PuzzleListCard(
    puzzle: ChessPuzzle,
    isSolved: Boolean,
    onSolve: () -> Unit,
    onAnalyze: () -> Unit
) {
    val haptics = rememberChessHaptics()
    val tierTint = eloTierColor(puzzle.tier)
    val sideToMove = remember(puzzle.fen) { ChessPosition.fromFen(puzzle.fen).sideToMove }
    val userMovesCount = (puzzle.solutionSan.size + 1) / 2

    Surface(
        color = ChessDesignTokens.SurfaceRecessed,
        shape = ChessDesignTokens.ButtonShape,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (isSolved) ChessDesignTokens.AccentGreen.copy(alpha = 0.52f) else ChessDesignTokens.BorderSubtle,
                ChessDesignTokens.ButtonShape
            )
            .clip(ChessDesignTokens.ButtonShape)
            .clickable {
                haptics.tap()
                onSolve()
            }
            .testTag("puzzle_card_${puzzle.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)
        ) {
            // Elo Rating Badge
            Surface(
                color = tierTint.copy(alpha = 0.16f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .width(54.dp)
                    .border(1.dp, tierTint.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(vertical = 4.dp)
                ) {
                    Text(
                        text = puzzle.elo.toString(),
                        color = tierTint,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 12.5.sp,
                        style = ChessDesignTokens.TabularStyle
                    )
                    Text(
                        text = "ELO",
                        color = tierTint.copy(alpha = 0.78f),
                        fontWeight = FontWeight.Bold,
                        fontSize = 8.sp
                    )
                }
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(if (sideToMove == PieceColor.WHITE) Color(0xFFF4F1EA) else Color(0xFF2B2926))
                            .border(1.dp, ChessDesignTokens.BorderGold, CircleShape)
                    )
                    Text(
                        text = puzzle.title,
                        color = ChessDesignTokens.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "${puzzle.theme.label} • ${if (sideToMove == PieceColor.WHITE) "White" else "Black"} to play • $userMovesCount ${if (userMovesCount == 1) "move" else "moves"}",
                    color = ChessDesignTokens.TextSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (isSolved) {
                Surface(
                    color = ChessDesignTokens.AccentGreen.copy(alpha = 0.22f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "✓",
                        color = ChessDesignTokens.AccentGreenHighlight,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }

            Surface(
                color = ChessDesignTokens.SurfaceHover,
                shape = RoundedCornerShape(7.dp),
                modifier = Modifier
                    .border(1.dp, ChessDesignTokens.BorderSubtle, RoundedCornerShape(7.dp))
                    .clip(RoundedCornerShape(7.dp))
                    .clickable {
                        haptics.tap()
                        onAnalyze()
                    }
            ) {
                Text(
                    text = "SF",
                    color = ChessDesignTokens.AccentGoldHighlight,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.5.sp,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@Composable
private fun EmptyFilterCard(
    message: String,
    onClear: () -> Unit
) {
    Surface(
        color = ChessDesignTokens.SurfaceRecessed,
        shape = ChessDesignTokens.ButtonShape,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ChessDesignTokens.BorderSubtle, ChessDesignTokens.ButtonShape)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(18.dp)
        ) {
            Text(
                text = message,
                color = ChessDesignTokens.TextSecondary,
                fontSize = 12.5.sp
            )
            TactileBevelButton(
                onClick = onClear,
                isPrimary = false,
                height = 36.dp,
                bevelDepth = 2.dp,
                borderStroke = BorderStroke(1.dp, ChessDesignTokens.AccentGreen)
            ) {
                Text(
                    text = "Clear Filters",
                    color = ChessDesignTokens.AccentGreenHighlight,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }
        }
    }
}
