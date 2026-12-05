package com.offlinechess.review.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.offlinechess.review.analysis.MoveEvaluationResult
import com.offlinechess.review.engine.EngineAvailability
import com.offlinechess.review.pgn.ParsedPgnGame
import com.offlinechess.review.pgn.PgnMoveNode
import com.offlinechess.review.pgn.SampleGames
import com.offlinechess.review.pgn.SamplePgnEntry
import kotlin.math.roundToInt

/**
 * Exact Chess.com horizontal move carousel with flanking `<` and `>` navigation chevrons,
 * inline classification badge circles, chess figurine notation (e.g. ♞c3), and bordered
 * selection highlight box around the active move.
 */
@Composable
fun MoveListStrip(
    moves: List<PgnMoveNode>,
    currentPly: Int,
    evaluationsByPly: Map<Int, MoveEvaluationResult>,
    onSelectPly: (Int) -> Unit,
    onStepBackward: () -> Unit,
    onStepForward: () -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val haptics = rememberChessHaptics()

    LaunchedEffect(currentPly, moves.size) {
        if (moves.isNotEmpty() && currentPly in 1..moves.size) {
            listState.animateScrollToItem((currentPly - 1).coerceAtLeast(0))
        }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .background(ChessDesignTokens.SurfaceRecessed)
            .border(0.5.dp, ChessDesignTokens.BorderSubtle)
            .padding(horizontal = 4.dp)
    ) {
        CarouselChevronButton(
            isNext = false,
            enabled = currentPly > 0,
            onClick = onStepBackward
        )

        if (moves.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                Text(
                    text = "Play moves on the board or tap Games/Import",
                    color = ChessDesignTokens.TextMuted,
                    fontSize = 12.sp
                )
            }
        } else {
            LazyRow(
                state = listState,
                verticalAlignment = Alignment.CenterVertically,
                contentPadding = PaddingValues(horizontal = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(moves, key = { it.ply }) { node ->
                    val eval = evaluationsByPly[node.ply]
                    val isSelected = node.ply == currentPly

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clickable {
                                haptics.tap()
                                onSelectPly(node.ply)
                            }
                            .padding(vertical = 4.dp)
                    ) {
                        if (node.isWhiteMove) {
                            Text(
                                text = "${node.moveNumber}.",
                                color = ChessDesignTokens.TextSecondary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                style = ChessDesignTokens.TabularStyle,
                                modifier = Modifier.padding(end = 4.dp)
                            )
                        } else if (node.ply == 1) {
                            Text(
                                text = "${node.moveNumber}...",
                                color = ChessDesignTokens.TextSecondary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                style = ChessDesignTokens.TabularStyle,
                                modifier = Modifier.padding(end = 4.dp)
                            )
                        }

                        if (eval != null) {
                            ClassificationBadgePill(
                                classification = eval.classification,
                                size = 18.dp
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                        }

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (isSelected) ChessDesignTokens.SurfaceHover else Color.Transparent)
                                .border(
                                    width = if (isSelected) 1.dp else 0.dp,
                                    color = if (isSelected) ChessDesignTokens.BorderSubtle else Color.Transparent,
                                    shape = RoundedCornerShape(6.dp)
                                )
                                .padding(horizontal = if (isSelected) 7.dp else 2.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = formatFigurineSan(node.san),
                                color = if (isSelected) ChessDesignTokens.TextWhite else ChessDesignTokens.TextPrimary,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                fontSize = 14.sp,
                                style = ChessDesignTokens.TabularStyle
                            )
                        }
                    }
                }
            }
        }

        CarouselChevronButton(
            isNext = true,
            enabled = currentPly < moves.size,
            onClick = onStepForward
        )
    }
}

@Composable
private fun CarouselChevronButton(
    isNext: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    TactilePressBox(
        onClick = onClick,
        enabled = enabled,
        pressedScale = 0.88f,
        shape = ChessDesignTokens.ButtonShape,
        modifier = Modifier.size(width = 34.dp, height = 40.dp)
    ) {
        val color = if (enabled) ChessDesignTokens.SecondaryButtonText else ChessDesignTokens.TextMuted
        Canvas(modifier = Modifier.size(14.dp)) {
            val w = size.width
            val h = size.height
            val sw = size.minDimension * 0.19f
            val p = Path().apply {
                if (isNext) {
                    moveTo(w * 0.30f, h * 0.16f)
                    lineTo(w * 0.72f, h * 0.50f)
                    lineTo(w * 0.30f, h * 0.84f)
                } else {
                    moveTo(w * 0.70f, h * 0.16f)
                    lineTo(w * 0.28f, h * 0.50f)
                    lineTo(w * 0.70f, h * 0.84f)
                }
            }
            drawPath(p, color = color, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

/**
 * Unified menu dialog opened from the top-bar Games/Import button so the main board
 * stays clean while PGN import, Sample Games, and Free Analysis Board remain 1 tap away.
 */
@Composable
fun GamesMenuDialog(
    onDismiss: () -> Unit,
    onOpenImport: () -> Unit,
    onOpenImageScan: () -> Unit,
    onOpenSamples: () -> Unit,
    onNewBoard: () -> Unit,
    onJumpToStart: () -> Unit,
    onJumpToEnd: () -> Unit,
    hasMoves: Boolean
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ChessDesignTokens.SurfaceElevated,
        titleContentColor = ChessDesignTokens.TextPrimary,
        shape = ChessDesignTokens.CardShape,
        title = {
            Text("Load & Analyze Games", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TactileBevelButton(
                    onClick = {
                        onDismiss()
                        onOpenImport()
                    },
                    isPrimary = true,
                    height = 44.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Import / Paste PGN or File", color = ChessDesignTokens.TextWhite, fontWeight = FontWeight.Bold)
                }
                TactileBevelButton(
                    onClick = {
                        onDismiss()
                        onOpenImageScan()
                    },
                    isPrimary = false,
                    height = 42.dp,
                    bevelDepth = 2.dp,
                    borderStroke = BorderStroke(1.dp, ChessDesignTokens.AccentGreen),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Import Image / Scan Board", color = ChessDesignTokens.AccentGreenHighlight, fontWeight = FontWeight.Bold)
                }
                TactileBevelButton(
                    onClick = {
                        onDismiss()
                        onOpenSamples()
                    },
                    isPrimary = false,
                    height = 42.dp,
                    bevelDepth = 2.dp,
                    borderStroke = BorderStroke(1.dp, ChessDesignTokens.BorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Browse Sample Classic Games", color = ChessDesignTokens.SecondaryButtonText, fontWeight = FontWeight.SemiBold)
                }
                TactileBevelButton(
                    onClick = {
                        onDismiss()
                        onNewBoard()
                    },
                    isPrimary = false,
                    height = 42.dp,
                    bevelDepth = 2.dp,
                    borderStroke = BorderStroke(1.dp, ChessDesignTokens.BorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("New Free Analysis Board", color = ChessDesignTokens.SecondaryButtonText, fontWeight = FontWeight.SemiBold)
                }
                if (hasMoves) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TactileBevelButton(
                            onClick = {
                                onDismiss()
                                onJumpToStart()
                            },
                            isPrimary = false,
                            height = 40.dp,
                            bevelDepth = 2.dp,
                            borderStroke = BorderStroke(1.dp, ChessDesignTokens.BorderSubtle),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("|< Start", color = ChessDesignTokens.SecondaryButtonText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        TactileBevelButton(
                            onClick = {
                                onDismiss()
                                onJumpToEnd()
                            },
                            isPrimary = false,
                            height = 40.dp,
                            bevelDepth = 2.dp,
                            borderStroke = BorderStroke(1.dp, ChessDesignTokens.BorderSubtle),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("End >|", color = ChessDesignTokens.SecondaryButtonText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportPgnDialog(
    onDismiss: () -> Unit,
    onImportText: (String) -> Unit,
    onPasteFromClipboard: () -> String?,
    onPickPgnFile: () -> Unit
) {
    var text by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ChessDesignTokens.SurfaceElevated,
        titleContentColor = ChessDesignTokens.TextPrimary,
        shape = ChessDesignTokens.CardShape,
        title = {
            Text("Import PGN Game", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Paste a PGN from Chess.com, Lichess, or open a local .pgn file. You can also share games directly to Brilliant Analyser.",
                    color = ChessDesignTokens.TextSecondary,
                    fontSize = 12.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TactileBevelButton(
                        onClick = {
                            onPasteFromClipboard()?.let { text = it }
                        },
                        isPrimary = false,
                        height = 40.dp,
                        bevelDepth = 2.dp,
                        borderStroke = BorderStroke(1.dp, ChessDesignTokens.BorderSubtle),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Paste Clipboard", fontSize = 12.sp, color = ChessDesignTokens.SecondaryButtonText, fontWeight = FontWeight.SemiBold)
                    }
                    TactileBevelButton(
                        onClick = {
                            onDismiss()
                            onPickPgnFile()
                        },
                        isPrimary = false,
                        height = 40.dp,
                        bevelDepth = 2.dp,
                        borderStroke = BorderStroke(1.dp, ChessDesignTokens.BorderSubtle),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Open .pgn File", fontSize = 12.sp, color = ChessDesignTokens.SecondaryButtonText, fontWeight = FontWeight.SemiBold)
                    }
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    colors = TextFieldDefaults.outlinedTextFieldColors(
                        focusedBorderColor = ChessDesignTokens.AccentGreen,
                        unfocusedBorderColor = ChessDesignTokens.BorderSubtle,
                        cursorColor = ChessDesignTokens.AccentGreenHighlight,
                        containerColor = ChessDesignTokens.SurfaceRecessed
                    ),
                    placeholder = {
                        Text(
                            "[Event \"Live Chess\"]\n1. e4 e5 2. Nf3 Nc6 ...",
                            fontSize = 12.sp,
                            color = ChessDesignTokens.TextMuted
                        )
                    },
                    shape = ChessDesignTokens.ButtonShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp),
                    textStyle = androidx.compose.ui.text.TextStyle(
                        color = ChessDesignTokens.TextPrimary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp
                    )
                )
            }
        },
        confirmButton = {
            TactileBevelButton(
                onClick = {
                    onImportText(text)
                    onDismiss()
                },
                enabled = text.isNotBlank(),
                isPrimary = true,
                height = 40.dp,
                bevelDepth = 2.dp,
                contentPadding = PaddingValues(horizontal = 16.dp),
                modifier = Modifier.width(140.dp)
            ) {
                Text("Load & Analyze", color = ChessDesignTokens.TextWhite, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = ChessDesignTokens.TextSecondary)
            }
        }
    )
}

@Composable
fun SamplesDialog(
    onDismiss: () -> Unit,
    onSelectSample: (SamplePgnEntry) -> Unit
) {
    val haptics = rememberChessHaptics()
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ChessDesignTokens.SurfaceElevated,
        titleContentColor = ChessDesignTokens.TextPrimary,
        shape = ChessDesignTokens.CardShape,
        title = {
            Text("Offline Sample Games", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        },
        text = {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.heightIn(max = 320.dp)
            ) {
                items(SampleGames.all) { entry ->
                    Surface(
                        color = ChessDesignTokens.SurfaceRecessed,
                        shape = ChessDesignTokens.ButtonShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, ChessDesignTokens.BorderSubtle, ChessDesignTokens.ButtonShape)
                            .clickable {
                                haptics.tap()
                                onSelectSample(entry)
                                onDismiss()
                            }
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = entry.title,
                                color = ChessDesignTokens.TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = entry.subtitle,
                                color = ChessDesignTokens.TextSecondary,
                                fontSize = 12.sp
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
fun MultiGamePickerDialog(
    games: List<ParsedPgnGame>,
    onSelect: (ParsedPgnGame) -> Unit,
    onDismiss: () -> Unit
) {
    val haptics = rememberChessHaptics()
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ChessDesignTokens.SurfaceElevated,
        titleContentColor = ChessDesignTokens.TextPrimary,
        shape = ChessDesignTokens.CardShape,
        title = {
            Text("Select Game (${games.size} found)", fontWeight = FontWeight.Bold, fontSize = 17.sp)
        },
        text = {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.heightIn(max = 340.dp)
            ) {
                items(games) { game ->
                    Surface(
                        color = ChessDesignTokens.SurfaceRecessed,
                        shape = ChessDesignTokens.ButtonShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, ChessDesignTokens.BorderSubtle, ChessDesignTokens.ButtonShape)
                            .clickable {
                                haptics.tap()
                                onSelect(game)
                            }
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = "${game.white} vs ${game.black}",
                                color = ChessDesignTokens.TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${game.event} • ${game.result} • ${game.mainline.size} plies",
                                color = ChessDesignTokens.TextSecondary,
                                fontSize = 11.sp,
                                style = ChessDesignTokens.TabularStyle
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = ChessDesignTokens.TextSecondary)
            }
        }
    )
}

@Composable
fun EngineInfoDialog(
    availability: EngineAvailability?,
    analysisSpeed: AnalysisSpeed,
    boardTheme: BoardTheme,
    isFlipped: Boolean,
    isSoundEnabled: Boolean,
    playVsEngine: Boolean,
    onSetDepth: (Int) -> Unit,
    onCycleTheme: () -> Unit,
    onFlipBoard: () -> Unit,
    onToggleSound: () -> Unit,
    onTogglePlayVsSf: () -> Unit,
    onReAnalyze: () -> Unit,
    onDismiss: () -> Unit
) {
    val haptics = rememberChessHaptics()
    var sliderDepth by remember(analysisSpeed.depth) {
        mutableStateOf(analysisSpeed.depth.toFloat())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ChessDesignTokens.SurfaceElevated,
        titleContentColor = ChessDesignTokens.TextPrimary,
        shape = ChessDesignTokens.CardShape,
        title = {
            Text("Brilliant Analyser • Settings", fontWeight = FontWeight.Bold, fontSize = 17.sp)
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Surface(
                    color = ChessDesignTokens.SurfaceRecessed,
                    shape = ChessDesignTokens.ButtonShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ChessDesignTokens.BorderSubtle, ChessDesignTokens.ButtonShape)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        when (availability) {
                            is EngineAvailability.Available -> {
                                Text(
                                    text = "Engine: ${availability.engineName}",
                                    color = ChessDesignTokens.AccentGreenHighlight,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                                Text(
                                    text = "ABI: ${availability.abi} • Offline UCI Active",
                                    color = ChessDesignTokens.TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                            is EngineAvailability.Unavailable -> {
                                Text(
                                    text = "Stockfish Not Packaged for Device ABI",
                                    color = Color(0xFFE6912C),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                                Text(
                                    text = "${availability.reason}\nDevice ABIs: ${availability.deviceAbis.joinToString()}",
                                    color = ChessDesignTokens.TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                            null -> {
                                Text("Checking local Stockfish binary…", color = ChessDesignTokens.TextSecondary, fontSize = 12.sp)
                            }
                        }
                    }
                }

                // Stepped Search Depth Slider matching Analysis Settings layout
                Surface(
                    color = ChessDesignTokens.SurfaceRecessed,
                    shape = ChessDesignTokens.ButtonShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ChessDesignTokens.BorderSubtle, ChessDesignTokens.ButtonShape)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                        Text(
                            text = "Analysis Settings",
                            color = ChessDesignTokens.TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Search Depth",
                                color = ChessDesignTokens.TextSecondary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "${sliderDepth.roundToInt()}",
                                color = ChessDesignTokens.AccentGreen,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                style = ChessDesignTokens.TabularStyle
                            )
                        }
                        Slider(
                            value = sliderDepth,
                            onValueChange = { raw ->
                                val stepped = raw.roundToInt()
                                    .coerceIn(AnalysisSpeed.MIN_DEPTH, AnalysisSpeed.MAX_DEPTH)
                                if (stepped != sliderDepth.roundToInt()) {
                                    haptics.move()
                                    onSetDepth(stepped)
                                }
                                sliderDepth = stepped.toFloat()
                            },
                            valueRange = AnalysisSpeed.MIN_DEPTH.toFloat()..AnalysisSpeed.MAX_DEPTH.toFloat(),
                            steps = (AnalysisSpeed.MAX_DEPTH - AnalysisSpeed.MIN_DEPTH) - 1,
                            colors = SliderDefaults.colors(
                                thumbColor = ChessDesignTokens.AccentGreen,
                                activeTrackColor = ChessDesignTokens.AccentGreen,
                                activeTickColor = Color(0xFFBBE095),
                                inactiveTrackColor = Color(0xFF42434A),
                                inactiveTickColor = Color(0xFF7D7E86)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = analysisSpeed.label,
                                color = ChessDesignTokens.TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                style = ChessDesignTokens.TabularStyle
                            )
                            Text(
                                text = "${analysisSpeed.moveTimeMs}ms max/ply",
                                color = ChessDesignTokens.TextMuted,
                                fontSize = 10.5.sp,
                                style = ChessDesignTokens.TabularStyle
                            )
                        }
                    }
                }
                TactileBevelButton(
                    onClick = onCycleTheme,
                    isPrimary = false,
                    height = 40.dp,
                    bevelDepth = 2.dp,
                    borderStroke = BorderStroke(1.dp, ChessDesignTokens.BorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Board Theme: ${boardTheme.displayName}", color = ChessDesignTokens.SecondaryButtonText, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TactileBevelButton(
                        onClick = onFlipBoard,
                        isPrimary = false,
                        height = 40.dp,
                        bevelDepth = 2.dp,
                        borderStroke = BorderStroke(1.dp, ChessDesignTokens.BorderSubtle),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (isFlipped) "Flip: Black" else "Flip: White", color = ChessDesignTokens.SecondaryButtonText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                    TactileBevelButton(
                        onClick = onToggleSound,
                        isPrimary = false,
                        height = 40.dp,
                        bevelDepth = 2.dp,
                        borderStroke = BorderStroke(1.dp, ChessDesignTokens.BorderSubtle),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (isSoundEnabled) "Sound: On" else "Sound: Off", color = ChessDesignTokens.SecondaryButtonText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                TactileBevelButton(
                    onClick = onTogglePlayVsSf,
                    isPrimary = false,
                    height = 40.dp,
                    bevelDepth = 2.dp,
                    borderStroke = BorderStroke(
                        1.dp,
                        if (playVsEngine) ChessDesignTokens.AccentGreen else ChessDesignTokens.BorderSubtle
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (playVsEngine) "Play vs Stockfish: ON" else "Play vs Stockfish: OFF",
                        color = if (playVsEngine) ChessDesignTokens.AccentGreenHighlight else ChessDesignTokens.SecondaryButtonText,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                }
                TactileBevelButton(
                    onClick = {
                        onReAnalyze()
                        onDismiss()
                    },
                    isPrimary = true,
                    height = 44.dp,
                    bevelDepth = 3.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Re-Analyze Full Game", color = ChessDesignTokens.TextWhite, fontWeight = FontWeight.Bold)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", color = ChessDesignTokens.AccentGreenHighlight, fontWeight = FontWeight.Bold)
            }
        }
    )
}

private fun formatFigurineSan(san: String): String {
    if (san.isEmpty()) return san
    return when (san[0]) {
        'N' -> "♞" + san.substring(1)
        'B' -> "♝" + san.substring(1)
        'R' -> "♜" + san.substring(1)
        'Q' -> "♛" + san.substring(1)
        'K' -> "♚" + san.substring(1)
        else -> san
    }
}
