package com.offlinechess.review.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.offlinechess.review.analysis.MoveClassification
import com.offlinechess.review.chess.PieceColor
import com.offlinechess.review.chess.PieceType
import com.offlinechess.review.training.MiddlegameTacticDrill
import com.offlinechess.review.training.MiddlegameTacticSession
import com.offlinechess.review.training.MiddlegameTacticsLibrary
import com.offlinechess.review.training.PuzzleStatus
import com.offlinechess.review.training.TacticCategory
import com.offlinechess.review.training.TacticDifficulty
import com.offlinechess.review.training.TacticMotifGroup
import com.offlinechess.review.training.TrainingProgress

private enum class TacticBrowserFilter(val label: String) {
    ALL("All"),
    DIRECT_ATTACKS("Direct Attacks"),
    DISRUPTING_DEFENDERS("Defenders"),
    GEOMETRY_TEMPO("Geometry & Tempo"),
    KING_ATTACKS("King Attacks"),
    MASTERED("Mastered")
}

internal fun tacticCategoryColor(category: TacticCategory): Color = when (category) {
    TacticCategory.DIRECT_ATTACKS -> ChessDesignTokens.AccentGreenHighlight
    TacticCategory.DISRUPTING_DEFENDERS -> Color(0xFF7CC4FA)
    TacticCategory.GEOMETRY_TEMPO -> ChessDesignTokens.AccentGoldHighlight
    TacticCategory.KING_ATTACKS -> Color(0xFFFF8A65)
}

internal fun tacticDifficultyColor(difficulty: TacticDifficulty): Color = when (difficulty) {
    TacticDifficulty.CLUB -> Color(0xFF81C784)
    TacticDifficulty.ADVANCED -> Color(0xFFFFCA28)
    TacticDifficulty.MASTER -> Color(0xFFF3DA9B)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MiddlegameTacticsBrowserDialog(
    progress: TrainingProgress,
    onSelectDrill: (MiddlegameTacticDrill) -> Unit,
    onSelectDrillMotif: (TacticMotifGroup) -> Unit,
    onSelectAnalyze: (MiddlegameTacticDrill) -> Unit,
    onDismiss: () -> Unit
) {
    val haptics = rememberChessHaptics()
    var query by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(TacticBrowserFilter.ALL) }
    var expandedMotifIds by remember {
        mutableStateOf(
            MiddlegameTacticsLibrary.motifs.firstOrNull()?.id?.let { setOf(it) } ?: emptySet()
        )
    }

    val allMotifs = MiddlegameTacticsLibrary.motifs
    val allDrills = MiddlegameTacticsLibrary.allDrills
    val masteredDrillsCount = remember(progress.masteredTacticDrillIds) {
        allDrills.count { it.id in progress.masteredTacticDrillIds }
    }
    val masteredMotifsCount = remember(progress.masteredTacticDrillIds) {
        allMotifs.count { motif ->
            motif.drills.isNotEmpty() && motif.masteredCount(progress.masteredTacticDrillIds) == motif.drills.size
        }
    }

    val filteredMotifs = remember(query, selectedFilter, progress.masteredTacticDrillIds) {
        val q = query.trim().lowercase()
        allMotifs.mapNotNull { motif ->
            val matchesCategory = when (selectedFilter) {
                TacticBrowserFilter.ALL -> true
                TacticBrowserFilter.DIRECT_ATTACKS -> motif.category == TacticCategory.DIRECT_ATTACKS
                TacticBrowserFilter.DISRUPTING_DEFENDERS -> motif.category == TacticCategory.DISRUPTING_DEFENDERS
                TacticBrowserFilter.GEOMETRY_TEMPO -> motif.category == TacticCategory.GEOMETRY_TEMPO
                TacticBrowserFilter.KING_ATTACKS -> motif.category == TacticCategory.KING_ATTACKS
                TacticBrowserFilter.MASTERED -> motif.masteredCount(progress.masteredTacticDrillIds) > 0
            }
            if (!matchesCategory) return@mapNotNull null

            val motifMatchesQuery = q.isEmpty() ||
                motif.name.lowercase().contains(q) ||
                motif.category.label.lowercase().contains(q) ||
                motif.tagline.lowercase().contains(q) ||
                motif.guideOverview.lowercase().contains(q) ||
                motif.recognitionSignals.any { it.lowercase().contains(q) }

            val matchingDrills = motif.drills.filter { drill ->
                val matchesMasteryFilter = selectedFilter != TacticBrowserFilter.MASTERED ||
                    drill.id in progress.masteredTacticDrillIds
                val matchesQuery = motifMatchesQuery ||
                    drill.title.lowercase().contains(q) ||
                    drill.difficulty.label.lowercase().contains(q) ||
                    drill.signalHint.lowercase().contains(q) ||
                    drill.takeaway.lowercase().contains(q)
                matchesMasteryFilter && matchesQuery
            }

            if (matchingDrills.isEmpty()) null else motif.copy(drills = matchingDrills)
        }
    }

    val visibleDrillsCount = remember(filteredMotifs) {
        filteredMotifs.sumOf { it.drills.size }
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Middlegame Tactics",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                        Text(
                            text = "${allMotifs.size} Motifs • ${allDrills.size} Interactive Drills",
                            color = ChessDesignTokens.TextMuted,
                            fontSize = 11.sp,
                            style = ChessDesignTokens.TabularStyle
                        )
                    }
                    Surface(
                        color = ChessDesignTokens.AccentGreen.copy(alpha = 0.20f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "$masteredDrillsCount/${allDrills.size} • $masteredMotifsCount/${allMotifs.size} Motifs",
                            color = ChessDesignTokens.AccentGreenHighlight,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.5.sp,
                            style = ChessDesignTokens.TabularStyle,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                LinearProgressIndicator(
                    progress = if (allDrills.isEmpty()) 0f else masteredDrillsCount.toFloat() / allDrills.size.toFloat(),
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
                            text = "Search motif or pattern (e.g. Pin, Greek Gift, Windmill)…",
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
                        .testTag("tactics_search_input")
                )

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(vertical = 2.dp)
                ) {
                    items(TacticBrowserFilter.values()) { filter ->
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
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 11.5.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                Text(
                    text = "Showing ${filteredMotifs.size} motifs ($visibleDrillsCount drills) — tap a motif for guide & drills",
                    color = ChessDesignTokens.TextMuted,
                    fontSize = 11.sp,
                    style = ChessDesignTokens.TabularStyle
                )

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 390.dp)
                ) {
                    if (filteredMotifs.isEmpty()) {
                        item {
                            EmptyFilterCard(
                                message = "No tactical motifs match that search or filter.",
                                onClear = {
                                    query = ""
                                    selectedFilter = TacticBrowserFilter.ALL
                                }
                            )
                        }
                    } else {
                        items(filteredMotifs, key = { it.id }) { motif ->
                            val isExpanded = query.isNotBlank() ||
                                selectedFilter != TacticBrowserFilter.ALL ||
                                motif.id in expandedMotifIds
                            val fullMotif = MiddlegameTacticsLibrary.findMotifById(motif.id) ?: motif
                            TacticMotifCard(
                                motif = motif,
                                fullMotif = fullMotif,
                                isExpanded = isExpanded,
                                masteredIds = progress.masteredTacticDrillIds,
                                onToggleExpand = {
                                    haptics.tap()
                                    expandedMotifIds = if (motif.id in expandedMotifIds) {
                                        expandedMotifIds - motif.id
                                    } else {
                                        expandedMotifIds + motif.id
                                    }
                                },
                                onDrillAllInMotif = {
                                    haptics.tap()
                                    onDismiss()
                                    onSelectDrillMotif(fullMotif)
                                },
                                onSelectDrill = { drill ->
                                    haptics.tap()
                                    onDismiss()
                                    onSelectDrill(drill)
                                },
                                onAnalyzeDrill = { drill ->
                                    haptics.tap()
                                    onDismiss()
                                    onSelectAnalyze(drill)
                                }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "Close",
                    color = ChessDesignTokens.AccentGreenHighlight,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    )
}

@Composable
private fun TacticMotifCard(
    motif: TacticMotifGroup,
    fullMotif: TacticMotifGroup,
    isExpanded: Boolean,
    masteredIds: Set<String>,
    onToggleExpand: () -> Unit,
    onDrillAllInMotif: () -> Unit,
    onSelectDrill: (MiddlegameTacticDrill) -> Unit,
    onAnalyzeDrill: (MiddlegameTacticDrill) -> Unit
) {
    val catColor = tacticCategoryColor(motif.category)
    val masteredInMotif = fullMotif.masteredCount(masteredIds)
    val totalInMotif = fullMotif.drills.size
    val allMastered = totalInMotif > 0 && masteredInMotif == totalInMotif

    Surface(
        color = ChessDesignTokens.SurfaceRecessed,
        shape = ChessDesignTokens.CardShape,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                when {
                    allMastered -> ChessDesignTokens.AccentGreen.copy(alpha = 0.65f)
                    isExpanded -> ChessDesignTokens.BorderGold
                    else -> ChessDesignTokens.BorderSubtle
                },
                ChessDesignTokens.CardShape
            )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Motif Header (tap to expand/collapse)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand)
                    .padding(horizontal = 11.dp, vertical = 10.dp)
                    .testTag("motif_header_${motif.id}")
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            color = catColor.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = motif.category.label,
                                color = catColor,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.5.sp,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Surface(
                            color = if (allMastered) {
                                ChessDesignTokens.AccentGreen.copy(alpha = 0.22f)
                            } else {
                                ChessDesignTokens.SurfaceHover
                            },
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = if (allMastered) "$masteredInMotif/$totalInMotif ✓" else "$masteredInMotif/$totalInMotif",
                                color = if (allMastered) {
                                    ChessDesignTokens.AccentGreenHighlight
                                } else {
                                    ChessDesignTokens.TextSecondary
                                },
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.5.sp,
                                style = ChessDesignTokens.TabularStyle,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Text(
                        text = motif.name,
                        color = ChessDesignTokens.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = motif.tagline,
                        color = ChessDesignTokens.TextSecondary,
                        fontSize = 11.sp,
                        lineHeight = 14.5.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Text(
                    text = if (isExpanded) "▾" else "▸",
                    color = ChessDesignTokens.AccentGoldHighlight,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 10.dp, bottom = 10.dp)
                ) {
                    // Inline Motif Guide & Pattern Recognition Signals
                    Surface(
                        color = ChessDesignTokens.SurfaceElevated,
                        shape = RoundedCornerShape(9.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, ChessDesignTokens.BorderGold.copy(alpha = 0.55f), RoundedCornerShape(9.dp))
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = "MOTIF GUIDE & PATTERN SIGNALS",
                                color = ChessDesignTokens.AccentGoldHighlight,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 9.5.sp,
                                letterSpacing = 0.7.sp
                            )
                            Text(
                                text = motif.guideOverview,
                                color = ChessDesignTokens.TextPrimary,
                                fontSize = 11.5.sp,
                                lineHeight = 15.5.sp
                            )
                            Spacer(modifier = Modifier.height(1.dp))
                            motif.recognitionSignals.forEach { signal ->
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "◆",
                                        color = ChessDesignTokens.AccentGoldHighlight,
                                        fontSize = 9.sp,
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                    Text(
                                        text = signal,
                                        color = ChessDesignTokens.TextSecondary,
                                        fontSize = 11.sp,
                                        lineHeight = 15.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    // Primary Sequential Motif Trainer CTA
                    TactileBevelButton(
                        onClick = onDrillAllInMotif,
                        isPrimary = true,
                        height = 40.dp,
                        bevelDepth = 2.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("drill_motif_${motif.id}")
                    ) {
                        Text(
                            text = if (allMastered) {
                                "Replay All $totalInMotif ${motif.name} Drills"
                            } else {
                                "Drill All ($totalInMotif) Sequentially ›"
                            },
                            color = ChessDesignTokens.TextWhite,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Individual Interactive Drills inside this Motif
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        motif.drills.forEachIndexed { idx, drill ->
                            TacticDrillRow(
                                index = idx + 1,
                                drill = drill,
                                isMastered = drill.id in masteredIds,
                                onStartDrill = { onSelectDrill(drill) },
                                onAnalyze = { onAnalyzeDrill(drill) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TacticDrillRow(
    index: Int,
    drill: MiddlegameTacticDrill,
    isMastered: Boolean,
    onStartDrill: () -> Unit,
    onAnalyze: () -> Unit
) {
    val diffColor = tacticDifficultyColor(drill.difficulty)
    val haptics = rememberChessHaptics()

    Surface(
        color = ChessDesignTokens.SurfaceElevated,
        shape = RoundedCornerShape(9.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (isMastered) ChessDesignTokens.AccentGreen.copy(alpha = 0.55f) else ChessDesignTokens.BorderSubtle,
                RoundedCornerShape(9.dp)
            )
            .clip(RoundedCornerShape(9.dp))
            .clickable { onStartDrill() }
            .testTag("tactic_drill_row_${drill.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            // Side-to-move dot
            Box(
                modifier = Modifier
                    .size(11.dp)
                    .clip(CircleShape)
                    .background(
                        if (drill.sideToMove == PieceColor.WHITE) Color(0xFFF3EFE6) else Color(0xFF23221F)
                    )
                    .border(
                        1.dp,
                        if (drill.sideToMove == PieceColor.WHITE) ChessDesignTokens.BorderGold else ChessDesignTokens.TextMuted,
                        CircleShape
                    )
            )

            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = "$index. ${drill.title}",
                        color = ChessDesignTokens.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Surface(
                        color = diffColor.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(5.dp)
                    ) {
                        Text(
                            text = drill.difficulty.label,
                            color = diffColor,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.5.sp,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp)
                        )
                    }
                }
                Text(
                    text = "${if (drill.sideToMove == PieceColor.WHITE) "White" else "Black"} to move • ${(drill.solutionSan.size + 1) / 2} moves",
                    color = ChessDesignTokens.TextMuted,
                    fontSize = 10.5.sp,
                    style = ChessDesignTokens.TabularStyle
                )
            }

            if (isMastered) {
                Surface(
                    color = ChessDesignTokens.AccentGreen.copy(alpha = 0.22f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = "✓",
                        color = ChessDesignTokens.AccentGreenHighlight,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 11.5.sp,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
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
                    fontSize = 10.sp,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@Composable
fun MiddlegameTacticsScreen(
    session: MiddlegameTacticSession,
    progress: TrainingProgress,
    boardTheme: BoardTheme,
    pieceSet: PieceSet,
    onMoveAttempt: (fromSq: Int, toSq: Int) -> Boolean,
    onSelectPromotion: (PieceType) -> Unit,
    onDismissPromotion: () -> Unit,
    onIllegalMove: () -> Unit,
    onToggleSignals: () -> Unit,
    onHint: () -> Unit,
    onRevealSolution: () -> Unit,
    onRetry: () -> Unit,
    onFlipBoard: () -> Unit,
    onAnalyzeInStockfish: () -> Unit,
    onNextDrill: () -> Unit,
    onOpenMotifsList: () -> Unit,
    onExit: () -> Unit
) {
    val diffColor = tacticDifficultyColor(session.drill.difficulty)
    val isFinished = session.status == PuzzleStatus.SOLVED || session.status == PuzzleStatus.REVEALED
    val progressFrac = if (session.totalSteps > 0) {
        (session.stepIndex.toFloat() / session.totalSteps.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val motifMastered = session.motif.masteredCount(progress.masteredTacticDrillIds)
    val motifTotal = session.motif.drills.size

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ChessDesignTokens.BgApp)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // 1. Top Bar with Motif Name, Sequential Counter & Difficulty Badge
        val subtitleText = if (session.isMotifSequentialMode) {
            "${session.motifProgressLabel} • ${session.drill.title}"
        } else {
            "${session.drill.title} • ${session.motif.category.label}"
        }
        TrainingTopBar(
            title = session.motif.name,
            subtitle = subtitleText,
            badgeText = session.drill.difficulty.label,
            badgeColor = diffColor,
            onBack = onExit,
            onFlip = onFlipBoard,
            onOpenList = onOpenMotifsList,
            listButtonLabel = "Motifs"
        )

        LinearProgressIndicator(
            progress = progressFrac,
            color = if (session.status == PuzzleStatus.SOLVED) ChessDesignTokens.AccentGreen else diffColor,
            trackColor = ChessDesignTokens.SurfaceRecessed,
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
        )

        // 2. Motif Status, Toggleable Pattern Signals & Takeaway Card
        val bannerBorder = when (session.status) {
            PuzzleStatus.SOLVED -> ChessDesignTokens.AccentGreen
            PuzzleStatus.WRONG_MOVE -> ChessDesignTokens.StatusEndRed
            PuzzleStatus.REVEALED -> ChessDesignTokens.AccentGold
            PuzzleStatus.IN_PROGRESS -> if (session.hintLevel > 0 || session.showGuideSignals) {
                ChessDesignTokens.AccentGold
            } else {
                ChessDesignTokens.BorderSubtle
            }
        }
        val statusHeadline = when (session.status) {
            PuzzleStatus.SOLVED -> "Drill Mastered! ($motifMastered/$motifTotal in Motif)"
            PuzzleStatus.REVEALED -> "Solution Revealed"
            PuzzleStatus.WRONG_MOVE -> "Not Quite — Look for ${session.motif.name}"
            PuzzleStatus.IN_PROGRESS -> {
                if (session.isAutoReplying) {
                    "Opponent Responding…"
                } else {
                    val sideLabel = if (session.position.sideToMove == PieceColor.WHITE) "White" else "Black"
                    "$sideLabel to Move • $motifMastered/$motifTotal Mastered"
                }
            }
        }
        val headlineColor = when (session.status) {
            PuzzleStatus.SOLVED -> ChessDesignTokens.AccentGreenHighlight
            PuzzleStatus.WRONG_MOVE -> Color(0xFFFF7A70)
            PuzzleStatus.REVEALED -> ChessDesignTokens.AccentGoldHighlight
            PuzzleStatus.IN_PROGRESS -> diffColor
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
                verticalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = statusHeadline,
                        color = headlineColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        color = if (session.showGuideSignals) {
                            ChessDesignTokens.AccentGold.copy(alpha = 0.24f)
                        } else {
                            ChessDesignTokens.SurfaceRecessed
                        },
                        shape = RoundedCornerShape(7.dp),
                        modifier = Modifier
                            .border(
                                1.dp,
                                if (session.showGuideSignals) ChessDesignTokens.AccentGold else ChessDesignTokens.BorderGold.copy(alpha = 0.6f),
                                RoundedCornerShape(7.dp)
                            )
                            .clip(RoundedCornerShape(7.dp))
                            .clickable(onClick = onToggleSignals)
                            .semantics { contentDescription = "Toggle motif pattern recognition signals" }
                            .testTag("tactics_signals_toggle")
                    ) {
                        Text(
                            text = if (session.showGuideSignals) "Hide Signals ▴" else "Signals ▾",
                            color = ChessDesignTokens.AccentGoldHighlight,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.5.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                if (isFinished) {
                    Surface(
                        color = ChessDesignTokens.SurfaceRecessed,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                if (session.status == PuzzleStatus.SOLVED) {
                                    ChessDesignTokens.AccentGreen.copy(alpha = 0.55f)
                                } else {
                                    ChessDesignTokens.BorderGold.copy(alpha = 0.55f)
                                },
                                RoundedCornerShape(8.dp)
                            )
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = "TACTICAL TAKEAWAY • ${session.drill.solutionSan.joinToString(" ")}",
                                color = if (session.status == PuzzleStatus.SOLVED) {
                                    ChessDesignTokens.AccentGreenHighlight
                                } else {
                                    ChessDesignTokens.AccentGoldHighlight
                                },
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 10.sp,
                                letterSpacing = 0.5.sp
                            )
                            Text(
                                text = session.drill.takeaway,
                                color = ChessDesignTokens.TextPrimary,
                                fontSize = 12.sp,
                                lineHeight = 16.5.sp
                            )
                        }
                    }
                } else {
                    Text(
                        text = session.feedbackMessage,
                        color = ChessDesignTokens.TextPrimary,
                        fontSize = 12.5.sp,
                        lineHeight = 17.sp,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Expandable Motif Pattern Recognition Signals Panel
                AnimatedVisibility(
                    visible = session.showGuideSignals,
                    enter = expandVertically(),
                    exit = shrinkVertically()
                ) {
                    Surface(
                        color = ChessDesignTokens.SurfaceRecessed,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp)
                            .border(1.dp, ChessDesignTokens.BorderGold.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = "${session.motif.name.uppercase()} SIGNALS",
                                color = ChessDesignTokens.AccentGoldHighlight,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 9.5.sp,
                                letterSpacing = 0.6.sp
                            )
                            Text(
                                text = session.motif.guideOverview,
                                color = ChessDesignTokens.TextSecondary,
                                fontSize = 11.sp,
                                lineHeight = 14.5.sp
                            )
                            session.motif.recognitionSignals.forEach { signal ->
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "◆",
                                        color = ChessDesignTokens.AccentGoldHighlight,
                                        fontSize = 9.sp,
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                    Text(
                                        text = signal,
                                        color = ChessDesignTokens.TextPrimary,
                                        fontSize = 11.sp,
                                        lineHeight = 14.5.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Interactive 1:1 Chessboard Hero
        BoxWithConstraints(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 6.dp)
        ) {
            val boardSide = minOf(maxWidth, maxHeight).coerceAtLeast(180.dp)
            ChessBoardView(
                position = session.position,
                lastMove = session.lastMove,
                lastMoveClassification = if (session.status == PuzzleStatus.SOLVED) MoveClassification.BRILLIANT else null,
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

        // 4. Bottom Control Dock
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
                        .testTag("tactics_hint_button")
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
                        .testTag("tactics_solution_button")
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
                        .testTag("tactics_retry_button")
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
                        .testTag("tactics_analyze_button")
                ) {
                    Text(
                        text = "Analyze in Stockfish",
                        color = ChessDesignTokens.AccentGreenHighlight,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp
                    )
                }
                val nextLabel = when {
                    session.isMotifSequentialMode && session.hasNextInMotif ->
                        "Next (${session.motifQueueIndex + 2}/${session.motifQueue.size}) ›"
                    session.isMotifSequentialMode -> "Next Motif ›"
                    else -> "Next Drill ›"
                }
                TactileBevelButton(
                    onClick = onNextDrill,
                    isPrimary = isFinished,
                    height = 44.dp,
                    bevelDepth = if (isFinished) 3.dp else 2.dp,
                    borderStroke = if (isFinished) null else BorderStroke(1.dp, ChessDesignTokens.BorderSubtle),
                    modifier = Modifier
                        .weight(0.95f)
                        .testTag("tactics_next_button")
                ) {
                    Text(
                        text = nextLabel,
                        color = if (isFinished) ChessDesignTokens.TextWhite else ChessDesignTokens.TextPrimary,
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
