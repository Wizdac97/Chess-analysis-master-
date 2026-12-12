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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.offlinechess.review.analysis.MoveEvaluationResult
import com.offlinechess.review.engine.EngineAvailability
import com.offlinechess.review.engine.EngineConfig
import com.offlinechess.review.pgn.ParsedPgnGame
import com.offlinechess.review.pgn.PgnMoveNode
import com.offlinechess.review.pgn.SampleGames
import com.offlinechess.review.pgn.SamplePgnEntry
import com.offlinechess.review.pgn.SavedGameEntry
import com.offlinechess.review.pgn.SavedGameSource
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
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
            .height(44.dp)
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
    onOpenOnlineGames: () -> Unit,
    onOpenImport: () -> Unit,
    onOpenImageScan: () -> Unit,
    onOpenSavedGames: () -> Unit,
    onSaveCurrentGame: () -> Unit,
    onOpenSamples: () -> Unit,
    onOpenOpenings: () -> Unit,
    onOpenPuzzles: () -> Unit,
    onNewBoard: () -> Unit,
    onJumpToStart: () -> Unit,
    onJumpToEnd: () -> Unit,
    onCopyFen: () -> Unit,
    onCopyPgn: () -> Unit,
    onSharePgn: () -> Unit,
    onToggleAutoPlay: () -> Unit,
    isAutoPlaying: Boolean,
    hasMoves: Boolean,
    savedGamesCount: Int,
    canSaveCurrent: Boolean,
    isCurrentSaved: Boolean,
    connectedOnlineCount: Int = 0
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
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                TactileBevelButton(
                    onClick = {
                        onDismiss()
                        onOpenOnlineGames()
                    },
                    isPrimary = true,
                    height = 44.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Chess.com & Lichess Games",
                            color = ChessDesignTokens.TextWhite,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp
                        )
                        Surface(
                            color = Color(0xFF143C39).copy(alpha = 0.82f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = if (connectedOnlineCount > 0) "$connectedOnlineCount Linked" else "Free",
                                color = Color(0xFF7CFBF3),
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 10.sp,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                TactileBevelButton(
                    onClick = {
                        onDismiss()
                        onOpenImport()
                    },
                    isPrimary = false,
                    height = 42.dp,
                    bevelDepth = 2.dp,
                    borderStroke = BorderStroke(1.dp, ChessDesignTokens.AccentGreen),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Import / Paste PGN, URL, or File", color = ChessDesignTokens.AccentGreenHighlight, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
                TactileBevelButton(
                    onClick = {
                        onDismiss()
                        onOpenImageScan()
                    },
                    isPrimary = false,
                    height = 42.dp,
                    bevelDepth = 2.dp,
                    borderStroke = BorderStroke(1.dp, ChessDesignTokens.BorderGold),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Import Image / Scan Board", color = ChessDesignTokens.AccentGoldHighlight, fontWeight = FontWeight.Bold)
                }
                TactileBevelButton(
                    onClick = {
                        onDismiss()
                        onOpenSavedGames()
                    },
                    isPrimary = false,
                    height = 42.dp,
                    bevelDepth = 2.dp,
                    borderStroke = BorderStroke(
                        1.dp,
                        if (savedGamesCount > 0) ChessDesignTokens.AccentGreen.copy(alpha = 0.6f)
                        else ChessDesignTokens.BorderSubtle
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Saved Games",
                            color = ChessDesignTokens.TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Surface(
                            color = if (savedGamesCount > 0) ChessDesignTokens.AccentGreen.copy(alpha = 0.22f)
                            else ChessDesignTokens.SurfaceHover,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = savedGamesCount.toString(),
                                color = if (savedGamesCount > 0) ChessDesignTokens.AccentGreenHighlight
                                else ChessDesignTokens.TextMuted,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                style = ChessDesignTokens.TabularStyle,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                if (canSaveCurrent) {
                    TactileBevelButton(
                        onClick = {
                            onDismiss()
                            onSaveCurrentGame()
                        },
                        isPrimary = false,
                        height = 40.dp,
                        bevelDepth = 2.dp,
                        borderStroke = BorderStroke(1.dp, ChessDesignTokens.BorderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (isCurrentSaved) "Saved ✓ (Update or Copy)" else "Save Current Game / Board",
                            color = if (isCurrentSaved) ChessDesignTokens.AccentGreenHighlight
                            else ChessDesignTokens.SecondaryButtonText,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        )
                    }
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
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TactileBevelButton(
                        onClick = {
                            onDismiss()
                            onOpenOpenings()
                        },
                        isPrimary = false,
                        height = 42.dp,
                        bevelDepth = 2.dp,
                        borderStroke = BorderStroke(1.dp, ChessDesignTokens.BorderGold),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Openings",
                                color = ChessDesignTokens.TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp
                            )
                            Surface(
                                color = ChessDesignTokens.AccentGreen.copy(alpha = 0.22f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "2",
                                    color = ChessDesignTokens.AccentGreenHighlight,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 10.sp,
                                    style = ChessDesignTokens.TabularStyle,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.5.dp)
                                )
                            }
                        }
                    }
                    TactileBevelButton(
                        onClick = {
                            onDismiss()
                            onOpenPuzzles()
                        },
                        isPrimary = false,
                        height = 42.dp,
                        bevelDepth = 2.dp,
                        borderStroke = BorderStroke(1.dp, ChessDesignTokens.BorderGold),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Puzzles",
                                color = ChessDesignTokens.TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp
                            )
                            Surface(
                                color = ChessDesignTokens.AccentGreen.copy(alpha = 0.22f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "8",
                                    color = ChessDesignTokens.AccentGreenHighlight,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 10.sp,
                                    style = ChessDesignTokens.TabularStyle,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.5.dp)
                                )
                            }
                        }
                    }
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
                        TactileBevelButton(
                            onClick = {
                                onDismiss()
                                onToggleAutoPlay()
                            },
                            isPrimary = false,
                            height = 40.dp,
                            bevelDepth = 2.dp,
                            borderStroke = BorderStroke(
                                1.dp,
                                if (isAutoPlaying) ChessDesignTokens.AccentGreen else ChessDesignTokens.BorderSubtle
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = if (isAutoPlaying) "Pause" else "Auto ▶",
                                color = if (isAutoPlaying) ChessDesignTokens.AccentGreenHighlight else ChessDesignTokens.SecondaryButtonText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TactileBevelButton(
                        onClick = {
                            onDismiss()
                            onCopyFen()
                        },
                        isPrimary = false,
                        height = 38.dp,
                        bevelDepth = 2.dp,
                        borderStroke = BorderStroke(1.dp, ChessDesignTokens.BorderSubtle),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Copy FEN", color = ChessDesignTokens.SecondaryButtonText, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                    TactileBevelButton(
                        onClick = {
                            onDismiss()
                            onCopyPgn()
                        },
                        isPrimary = false,
                        height = 38.dp,
                        bevelDepth = 2.dp,
                        borderStroke = BorderStroke(1.dp, ChessDesignTokens.BorderSubtle),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Copy PGN", color = ChessDesignTokens.SecondaryButtonText, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                    TactileBevelButton(
                        onClick = {
                            onDismiss()
                            onSharePgn()
                        },
                        isPrimary = false,
                        height = 38.dp,
                        bevelDepth = 2.dp,
                        borderStroke = BorderStroke(1.dp, ChessDesignTokens.AccentGreen.copy(alpha = 0.65f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Share", color = ChessDesignTokens.AccentGreenHighlight, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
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
    onImportText: (text: String, saveToLibrary: Boolean, customTitle: String) -> Unit,
    onPasteFromClipboard: () -> String?,
    onPickPgnFile: () -> Unit
) {
    var text by remember { mutableStateOf("") }
    var saveToLibrary by remember { mutableStateOf(false) }
    var customTitle by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ChessDesignTokens.SurfaceElevated,
        titleContentColor = ChessDesignTokens.TextPrimary,
        shape = ChessDesignTokens.CardShape,
        title = {
            Text("Import PGN or Game Link", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Paste a PGN, a Lichess game URL (e.g. lichess.org/AbCdEfGh), a Chess.com game link, or open a local .pgn file.",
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
                            "[Event \"Live Chess\"]\n1. e4 e5 2. Nf3 Nc6 ...\n\nor https://lichess.org/AbCdEfGh",
                            fontSize = 12.sp,
                            color = ChessDesignTokens.TextMuted
                        )
                    },
                    shape = ChessDesignTokens.ButtonShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp),
                    textStyle = androidx.compose.ui.text.TextStyle(
                        color = ChessDesignTokens.TextPrimary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp
                    )
                )
                SaveToLibraryToggleRow(
                    checked = saveToLibrary,
                    onToggle = { saveToLibrary = !saveToLibrary },
                    customTitle = customTitle,
                    onTitleChange = { customTitle = it }
                )
            }
        },
        confirmButton = {
            TactileBevelButton(
                onClick = {
                    onImportText(text, saveToLibrary, customTitle)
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
    engineConfig: EngineConfig,
    showEngineLines: Boolean,
    boardTheme: BoardTheme,
    isFlipped: Boolean,
    isSoundEnabled: Boolean,
    playVsEngine: Boolean,
    onSetDepth: (Int) -> Unit,
    onSetThreads: (Int) -> Unit,
    onSetHashMb: (Int) -> Unit,
    onSetMultiPv: (Int) -> Unit,
    onToggleInfiniteLive: () -> Unit,
    onToggleShowEngineLines: () -> Unit,
    onToggleLimitStrength: () -> Unit,
    onSetUciElo: (Int) -> Unit,
    onCycleTheme: () -> Unit,
    onFlipBoard: () -> Unit,
    onToggleSound: () -> Unit,
    onTogglePlayVsSf: () -> Unit,
    onReAnalyze: () -> Unit,
    onOpenLicenses: () -> Unit,
    onDismiss: () -> Unit,
    pieceSet: PieceSet = PieceSet.DEFAULT,
    soundPack: SoundPack = SoundPack.DEFAULT,
    onOpenAppearanceStudio: (() -> Unit)? = null
) {
    val haptics = rememberChessHaptics()
    var sliderDepth by remember(analysisSpeed.depth) {
        mutableStateOf(analysisSpeed.depth.toFloat())
    }
    var sliderElo by remember(engineConfig.uciElo) {
        mutableStateOf(engineConfig.uciElo.toFloat())
    }
    val maxCores = remember { EngineConfig.maxAvailableThreads() }
    val threadOptions = remember(maxCores) {
        listOf(1, 2, 3, 4, 6, 8).filter { it <= maxCores }.ifEmpty { listOf(1) }
    }
    val hashOptions = listOf(16, 32, 64, 128, 256)
    val multiPvOptions = listOf(1, 2, 3)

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

                        Spacer(modifier = Modifier.height(10.dp))
                        EngineOptionChipRow(
                            label = "CPU Threads",
                            options = threadOptions.map { it to "${it}T" },
                            selected = engineConfig.threads,
                            onSelect = onSetThreads
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        EngineOptionChipRow(
                            label = "Hash Table",
                            options = hashOptions.map { it to "${it}M" },
                            selected = engineConfig.hashMb,
                            onSelect = onSetHashMb
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        EngineOptionChipRow(
                            label = "MultiPV Lines",
                            options = multiPvOptions.map { it to "$it" },
                            selected = engineConfig.multiPv,
                            onSelect = onSetMultiPv
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TactileBevelButton(
                                onClick = onToggleShowEngineLines,
                                isPrimary = false,
                                height = 36.dp,
                                bevelDepth = 2.dp,
                                borderStroke = BorderStroke(
                                    1.dp,
                                    if (showEngineLines) ChessDesignTokens.AccentGreen else ChessDesignTokens.BorderSubtle
                                ),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = if (showEngineLines) "Lines: On" else "Lines: Off",
                                    color = if (showEngineLines) ChessDesignTokens.AccentGreenHighlight else ChessDesignTokens.SecondaryButtonText,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            TactileBevelButton(
                                onClick = onToggleInfiniteLive,
                                isPrimary = false,
                                height = 36.dp,
                                bevelDepth = 2.dp,
                                borderStroke = BorderStroke(
                                    1.dp,
                                    if (engineConfig.infiniteLiveAnalysis) ChessDesignTokens.AccentGold else ChessDesignTokens.BorderSubtle
                                ),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = if (engineConfig.infiniteLiveAnalysis) "Live: ∞" else "Live: Timed",
                                    color = if (engineConfig.infiniteLiveAnalysis) ChessDesignTokens.AccentGoldHighlight else ChessDesignTokens.SecondaryButtonText,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
                // Luxury Board & Style Studio launcher card
                Surface(
                    color = ChessDesignTokens.SurfaceRecessed,
                    shape = ChessDesignTokens.ButtonShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ChessDesignTokens.BorderGold, ChessDesignTokens.ButtonShape)
                        .clip(ChessDesignTokens.ButtonShape)
                        .clickable {
                            haptics.tap()
                            if (onOpenAppearanceStudio != null) {
                                onOpenAppearanceStudio()
                            } else {
                                onCycleTheme()
                            }
                        }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp)
                    ) {
                        // Mini 2x2 board swatch preview
                        Canvas(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .border(
                                    1.dp,
                                    if (boardTheme.hasFrame) Color(boardTheme.frameInlayArgb).copy(alpha = 0.7f) else ChessDesignTokens.BorderSubtle,
                                    RoundedCornerShape(6.dp)
                                )
                        ) {
                            val half = size.width / 2f
                            val l = Color(boardTheme.lightSquareArgb)
                            val d = Color(boardTheme.darkSquareArgb)
                            drawRect(l, Offset(0f, 0f), androidx.compose.ui.geometry.Size(half, half))
                            drawRect(d, Offset(half, 0f), androidx.compose.ui.geometry.Size(half, half))
                            drawRect(d, Offset(0f, half), androidx.compose.ui.geometry.Size(half, half))
                            drawRect(l, Offset(half, half), androidx.compose.ui.geometry.Size(half, half))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Board & Style Studio",
                                color = ChessDesignTokens.AccentGoldHighlight,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            Text(
                                text = "${boardTheme.displayName} • ${pieceSet.displayName} • ${soundPack.displayName}",
                                color = ChessDesignTokens.TextSecondary,
                                fontSize = 10.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "Edit ›",
                            color = ChessDesignTokens.AccentGold,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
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
                if (playVsEngine) {
                    Surface(
                        color = ChessDesignTokens.SurfaceRecessed,
                        shape = ChessDesignTokens.ButtonShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, ChessDesignTokens.BorderSubtle, ChessDesignTokens.ButtonShape)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (engineConfig.limitStrength) "Opponent Strength: ${sliderElo.roundToInt()} Elo" else "Opponent Strength: Max",
                                    color = ChessDesignTokens.TextPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    style = ChessDesignTokens.TabularStyle
                                )
                                Text(
                                    text = if (engineConfig.limitStrength) "Use Max" else "Limit Elo",
                                    color = ChessDesignTokens.AccentGreenHighlight,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.clickable {
                                        haptics.tap()
                                        onToggleLimitStrength()
                                    }
                                )
                            }
                            if (engineConfig.limitStrength) {
                                Slider(
                                    value = sliderElo,
                                    onValueChange = { raw ->
                                        val stepped = ((raw / 50f).roundToInt() * 50)
                                            .coerceIn(EngineConfig.MIN_UCI_ELO, EngineConfig.MAX_UCI_ELO)
                                        sliderElo = stepped.toFloat()
                                    },
                                    onValueChangeFinished = {
                                        onSetUciElo(sliderElo.roundToInt())
                                    },
                                    valueRange = EngineConfig.MIN_UCI_ELO.toFloat()..EngineConfig.MAX_UCI_ELO.toFloat(),
                                    colors = SliderDefaults.colors(
                                        thumbColor = ChessDesignTokens.AccentGreen,
                                        activeTrackColor = ChessDesignTokens.AccentGreen,
                                        inactiveTrackColor = Color(0xFF42434A)
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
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
                TactileBevelButton(
                    onClick = {
                        onDismiss()
                        onOpenLicenses()
                    },
                    isPrimary = false,
                    height = 38.dp,
                    bevelDepth = 2.dp,
                    borderStroke = BorderStroke(1.dp, ChessDesignTokens.BorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Open-Source Licenses (GPLv3 & Stockfish)",
                        color = ChessDesignTokens.TextSecondary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp
                    )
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

@Composable
private fun EngineOptionChipRow(
    label: String,
    options: List<Pair<Int, String>>,
    selected: Int,
    onSelect: (Int) -> Unit
) {
    val haptics = rememberChessHaptics()
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            color = ChessDesignTokens.TextSecondary,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            options.forEach { (value, text) ->
                val active = value == selected
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            if (active) ChessDesignTokens.AccentGreen.copy(alpha = 0.22f)
                            else ChessDesignTokens.SurfaceElevated
                        )
                        .border(
                            width = 1.dp,
                            color = if (active) ChessDesignTokens.AccentGreen else ChessDesignTokens.BorderSubtle,
                            shape = RoundedCornerShape(6.dp)
                        )
                        .clickable {
                            haptics.tap()
                            onSelect(value)
                        }
                        .padding(vertical = 5.dp)
                ) {
                    Text(
                        text = text,
                        color = if (active) ChessDesignTokens.AccentGreenHighlight else ChessDesignTokens.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        style = ChessDesignTokens.TabularStyle,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun LicensesDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var showFullGpl by remember { mutableStateOf(false) }
    val noticeText = remember(context) {
        try {
            context.assets.open("licenses/STOCKFISH_NOTICE.txt").bufferedReader().use { it.readText() }
        } catch (_: Exception) {
            "Brilliant Analyser is licensed under GNU GPL v3.0.\nStockfish chess engine Copyright (C) The Stockfish developers (GPL-3.0).\nSource: https://github.com/official-stockfish/Stockfish"
        }
    }
    val gplText = remember(context, showFullGpl) {
        if (!showFullGpl) "" else try {
            context.assets.open("licenses/GPL-3.0.txt").bufferedReader().use { it.readText() }
        } catch (_: Exception) {
            "Full GNU GPL v3.0 text available at https://www.gnu.org/licenses/gpl-3.0.txt"
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ChessDesignTokens.SurfaceElevated,
        titleContentColor = ChessDesignTokens.TextPrimary,
        shape = ChessDesignTokens.CardShape,
        title = {
            Text("Licenses & Stockfish (GPLv3)", fontWeight = FontWeight.Bold, fontSize = 17.sp)
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = noticeText,
                    color = ChessDesignTokens.TextPrimary,
                    fontSize = 11.5.sp,
                    fontFamily = FontFamily.Monospace
                )
                TactileBevelButton(
                    onClick = { showFullGpl = !showFullGpl },
                    isPrimary = false,
                    height = 36.dp,
                    bevelDepth = 2.dp,
                    borderStroke = BorderStroke(1.dp, ChessDesignTokens.BorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (showFullGpl) "Hide Full GPL-3.0 License Text" else "View Full GPL-3.0 License Text",
                        color = ChessDesignTokens.AccentGreenHighlight,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (showFullGpl && gplText.isNotEmpty()) {
                    Surface(
                        color = ChessDesignTokens.SurfaceRecessed,
                        shape = ChessDesignTokens.ButtonShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, ChessDesignTokens.BorderSubtle, ChessDesignTokens.ButtonShape)
                    ) {
                        Text(
                            text = gplText,
                            color = ChessDesignTokens.TextSecondary,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(8.dp)
                        )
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

private enum class SavedGamesFilter(val label: String) {
    ALL("All"),
    ONLINE("Online"),
    PGN("PGN"),
    SCANS("Scans")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SaveToLibraryToggleRow(
    checked: Boolean,
    onToggle: () -> Unit,
    customTitle: String,
    onTitleChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = rememberChessHaptics()
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Surface(
            color = if (checked) ChessDesignTokens.AccentGreen.copy(alpha = 0.14f)
            else ChessDesignTokens.SurfaceRecessed,
            shape = ChessDesignTokens.ButtonShape,
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = if (checked) ChessDesignTokens.AccentGreen else ChessDesignTokens.BorderSubtle,
                    shape = ChessDesignTokens.ButtonShape
                )
                .clickable {
                    haptics.tap()
                    onToggle()
                }
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(18.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(
                            if (checked) ChessDesignTokens.AccentGreen else Color.Transparent
                        )
                        .border(
                            width = 1.5.dp,
                            color = if (checked) ChessDesignTokens.AccentGreenHighlight else ChessDesignTokens.TextSecondary,
                            shape = RoundedCornerShape(4.dp)
                        )
                ) {
                    if (checked) {
                        Canvas(modifier = Modifier.size(11.dp)) {
                            val p = Path().apply {
                                moveTo(size.width * 0.14f, size.height * 0.54f)
                                lineTo(size.width * 0.42f, size.height * 0.82f)
                                lineTo(size.width * 0.88f, size.height * 0.22f)
                            }
                            drawPath(
                                path = p,
                                color = Color.White,
                                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }
                    }
                }
                Text(
                    text = "Save to Saved Games",
                    color = if (checked) ChessDesignTokens.TextPrimary else ChessDesignTokens.SecondaryButtonText,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.5.sp
                )
            }
        }
        if (checked) {
            OutlinedTextField(
                value = customTitle,
                onValueChange = onTitleChange,
                singleLine = true,
                colors = TextFieldDefaults.outlinedTextFieldColors(
                    focusedBorderColor = ChessDesignTokens.AccentGreen,
                    unfocusedBorderColor = ChessDesignTokens.BorderSubtle,
                    cursorColor = ChessDesignTokens.AccentGreenHighlight,
                    containerColor = ChessDesignTokens.SurfaceRecessed
                ),
                placeholder = {
                    Text(
                        text = "Optional game title",
                        fontSize = 12.sp,
                        color = ChessDesignTokens.TextMuted
                    )
                },
                shape = ChessDesignTokens.ButtonShape,
                modifier = Modifier.fillMaxWidth(),
                textStyle = androidx.compose.ui.text.TextStyle(
                    color = ChessDesignTokens.TextPrimary,
                    fontSize = 13.sp
                )
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SaveGameDialog(
    initialTitle: String,
    source: SavedGameSource,
    isExistingSaved: Boolean,
    onSave: (title: String, overwriteExisting: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember(initialTitle) { mutableStateOf(initialTitle) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ChessDesignTokens.SurfaceElevated,
        titleContentColor = ChessDesignTokens.TextPrimary,
        shape = ChessDesignTokens.CardShape,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SavedSourceBadge(source = source)
                Text(
                    text = if (isExistingSaved) "Update Saved Game" else "Save to Saved Games",
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Give this game or scanned board a memorable name for offline access later.",
                    color = ChessDesignTokens.TextSecondary,
                    fontSize = 12.sp
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    singleLine = true,
                    colors = TextFieldDefaults.outlinedTextFieldColors(
                        focusedBorderColor = ChessDesignTokens.AccentGreen,
                        unfocusedBorderColor = ChessDesignTokens.BorderSubtle,
                        cursorColor = ChessDesignTokens.AccentGreenHighlight,
                        containerColor = ChessDesignTokens.SurfaceRecessed
                    ),
                    placeholder = {
                        Text(
                            text = "Game or position title",
                            fontSize = 12.sp,
                            color = ChessDesignTokens.TextMuted
                        )
                    },
                    shape = ChessDesignTokens.ButtonShape,
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = androidx.compose.ui.text.TextStyle(
                        color = ChessDesignTokens.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                )
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (isExistingSaved) {
                    TactileBevelButton(
                        onClick = {
                            onSave(title, false)
                            onDismiss()
                        },
                        isPrimary = false,
                        height = 40.dp,
                        bevelDepth = 2.dp,
                        borderStroke = BorderStroke(1.dp, ChessDesignTokens.BorderSubtle),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier.width(102.dp)
                    ) {
                        Text("Save Copy", color = ChessDesignTokens.SecondaryButtonText, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
                TactileBevelButton(
                    onClick = {
                        onSave(title, isExistingSaved)
                        onDismiss()
                    },
                    isPrimary = true,
                    height = 40.dp,
                    bevelDepth = 2.dp,
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    modifier = Modifier.width(100.dp)
                ) {
                    Text(
                        text = if (isExistingSaved) "Update" else "Save",
                        color = ChessDesignTokens.TextWhite,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = ChessDesignTokens.TextSecondary)
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavedGamesDialog(
    savedGames: List<SavedGameEntry>,
    activeSavedGameId: String?,
    onSelectGame: (SavedGameEntry) -> Unit,
    onRenameGame: (id: String, newTitle: String) -> Unit,
    onDeleteGame: (id: String) -> Unit,
    onDismiss: () -> Unit,
    onOpenOnlineSync: (() -> Unit)? = null
) {
    val haptics = rememberChessHaptics()
    var filter by remember { mutableStateOf(SavedGamesFilter.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var renamingEntry by remember { mutableStateOf<SavedGameEntry?>(null) }
    var deletingEntry by remember { mutableStateOf<SavedGameEntry?>(null) }
    val dateFormatter = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }

    val filteredGames = remember(savedGames, filter, searchQuery) {
        val q = searchQuery.trim().lowercase(Locale.US)
        savedGames.filter { entry ->
            val matchesFilter = when (filter) {
                SavedGamesFilter.ALL -> true
                SavedGamesFilter.ONLINE -> entry.source == SavedGameSource.CHESS_COM ||
                    entry.source == SavedGameSource.LICHESS
                SavedGamesFilter.PGN -> entry.source == SavedGameSource.PGN_IMPORT
                SavedGamesFilter.SCANS -> entry.source == SavedGameSource.BOARD_SCAN
            }
            val matchesQuery = q.isEmpty() ||
                entry.title.lowercase(Locale.US).contains(q) ||
                entry.subtitle.lowercase(Locale.US).contains(q)
            matchesFilter && matchesQuery
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ChessDesignTokens.SurfaceElevated,
        titleContentColor = ChessDesignTokens.TextPrimary,
        shape = ChessDesignTokens.CardShape,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Saved Games (${savedGames.size})", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                if (onOpenOnlineSync != null) {
                    Surface(
                        color = Color(0xFF1BACA6).copy(alpha = 0.18f),
                        shape = RoundedCornerShape(9.dp),
                        modifier = Modifier
                            .border(1.dp, Color(0xFF1BACA6).copy(alpha = 0.55f), RoundedCornerShape(9.dp))
                            .clip(RoundedCornerShape(9.dp))
                            .clickable {
                                haptics.tap()
                                onDismiss()
                                onOpenOnlineSync()
                            }
                    ) {
                        Text(
                            text = "Sync Online",
                            color = Color(0xFF66F7EE),
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (savedGames.isNotEmpty()) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        placeholder = {
                            Text("Search saved games…", color = ChessDesignTokens.TextMuted, fontSize = 12.sp)
                        },
                        colors = TextFieldDefaults.outlinedTextFieldColors(
                            focusedBorderColor = ChessDesignTokens.AccentGreen,
                            unfocusedBorderColor = ChessDesignTokens.BorderSubtle,
                            cursorColor = ChessDesignTokens.AccentGreenHighlight,
                            containerColor = ChessDesignTokens.SurfaceRecessed
                        ),
                        shape = ChessDesignTokens.ButtonShape,
                        modifier = Modifier.fillMaxWidth(),
                        textStyle = androidx.compose.ui.text.TextStyle(
                            color = ChessDesignTokens.TextPrimary,
                            fontSize = 13.sp
                        )
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        SavedGamesFilter.values().forEach { tab ->
                            val selected = filter == tab
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (selected) ChessDesignTokens.AccentGreen.copy(alpha = 0.22f)
                                        else ChessDesignTokens.SurfaceRecessed
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = if (selected) ChessDesignTokens.AccentGreen else ChessDesignTokens.BorderSubtle,
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .clickable {
                                        haptics.tap()
                                        filter = tab
                                    }
                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = tab.label,
                                    color = if (selected) ChessDesignTokens.AccentGreenHighlight
                                    else ChessDesignTokens.TextSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                if (filteredGames.isEmpty()) {
                    Surface(
                        color = ChessDesignTokens.SurfaceRecessed,
                        shape = ChessDesignTokens.ButtonShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, ChessDesignTokens.BorderSubtle, ChessDesignTokens.ButtonShape)
                    ) {
                        Text(
                            text = if (savedGames.isEmpty()) {
                                "No saved games yet. Upload a PGN or scan a chessboard and tap the bookmark icon or toggle \"Save to Saved Games\" to keep it here offline."
                            } else {
                                "No saved entries match this filter."
                            },
                            color = ChessDesignTokens.TextSecondary,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.heightIn(max = 330.dp)
                    ) {
                        items(filteredGames, key = { it.id }) { entry ->
                            val isActive = entry.id == activeSavedGameId
                            val dateText = remember(entry.savedAtEpochMs) {
                                dateFormatter.format(Date(entry.savedAtEpochMs))
                            }
                            Surface(
                                color = ChessDesignTokens.SurfaceRecessed,
                                shape = ChessDesignTokens.ButtonShape,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(
                                        width = if (isActive) 1.5.dp else 1.dp,
                                        color = if (isActive) ChessDesignTokens.AccentGreen else ChessDesignTokens.BorderSubtle,
                                        shape = ChessDesignTokens.ButtonShape
                                    )
                                    .clickable {
                                        haptics.tap()
                                        onSelectGame(entry)
                                        onDismiss()
                                    }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(10.dp)
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(3.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            SavedSourceBadge(source = entry.source)
                                            Text(
                                                text = entry.title,
                                                color = ChessDesignTokens.TextPrimary,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                        }
                                        if (entry.subtitle.isNotBlank()) {
                                            Text(
                                                text = entry.subtitle,
                                                color = ChessDesignTokens.TextSecondary,
                                                fontSize = 11.5.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        val accTag = if (entry.whiteAccuracy != null && entry.blackAccuracy != null) {
                                            val w = String.format(Locale.US, "%.1f", entry.whiteAccuracy)
                                            val b = String.format(Locale.US, "%.1f", entry.blackAccuracy)
                                            val dTag = entry.reviewedDepth?.let { " d$it" } ?: ""
                                            " • W $w% / B $b%$dTag"
                                        } else ""
                                        Text(
                                            text = (if (entry.isFlipped) "$dateText • Black at bottom" else dateText) + accTag,
                                            color = if (accTag.isNotEmpty()) ChessDesignTokens.AccentGreenHighlight else ChessDesignTokens.TextMuted,
                                            fontSize = 10.5.sp,
                                            style = ChessDesignTokens.TabularStyle,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    TactilePressBox(
                                        onClick = { renamingEntry = entry },
                                        shape = RoundedCornerShape(6.dp),
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Canvas(modifier = Modifier.size(14.dp)) {
                                            val w = size.width
                                            val h = size.height
                                            val c = ChessDesignTokens.TextSecondary
                                            val sw = size.minDimension * 0.13f
                                            drawLine(c, Offset(w * 0.20f, h * 0.80f), Offset(w * 0.76f, h * 0.24f), sw, StrokeCap.Round)
                                            drawLine(c, Offset(w * 0.64f, h * 0.14f), Offset(w * 0.86f, h * 0.36f), sw, StrokeCap.Round)
                                            drawLine(c, Offset(w * 0.15f, h * 0.85f), Offset(w * 0.42f, h * 0.85f), sw, StrokeCap.Round)
                                        }
                                    }

                                    TactilePressBox(
                                        onClick = { deletingEntry = entry },
                                        shape = RoundedCornerShape(6.dp),
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Canvas(modifier = Modifier.size(14.dp)) {
                                            val w = size.width
                                            val h = size.height
                                            val c = ChessDesignTokens.TextMuted
                                            val sw = size.minDimension * 0.13f
                                            drawLine(c, Offset(w * 0.18f, h * 0.24f), Offset(w * 0.82f, h * 0.24f), sw, StrokeCap.Round)
                                            drawLine(c, Offset(w * 0.36f, h * 0.12f), Offset(w * 0.64f, h * 0.12f), sw, StrokeCap.Round)
                                            val box = Path().apply {
                                                moveTo(w * 0.25f, h * 0.28f)
                                                lineTo(w * 0.31f, h * 0.86f)
                                                lineTo(w * 0.69f, h * 0.86f)
                                                lineTo(w * 0.75f, h * 0.28f)
                                            }
                                            drawPath(box, color = c, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
                                        }
                                    }
                                }
                            }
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

    val toRename = renamingEntry
    if (toRename != null) {
        var newTitle by remember(toRename.id) { mutableStateOf(toRename.title) }
        AlertDialog(
            onDismissRequest = { renamingEntry = null },
            containerColor = ChessDesignTokens.SurfaceElevated,
            titleContentColor = ChessDesignTokens.TextPrimary,
            shape = ChessDesignTokens.CardShape,
            title = {
                Text("Rename Saved Game", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            },
            text = {
                OutlinedTextField(
                    value = newTitle,
                    onValueChange = { newTitle = it },
                    singleLine = true,
                    colors = TextFieldDefaults.outlinedTextFieldColors(
                        focusedBorderColor = ChessDesignTokens.AccentGreen,
                        unfocusedBorderColor = ChessDesignTokens.BorderSubtle,
                        cursorColor = ChessDesignTokens.AccentGreenHighlight,
                        containerColor = ChessDesignTokens.SurfaceRecessed
                    ),
                    shape = ChessDesignTokens.ButtonShape,
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = androidx.compose.ui.text.TextStyle(
                        color = ChessDesignTokens.TextPrimary,
                        fontSize = 14.sp
                    )
                )
            },
            confirmButton = {
                TactileBevelButton(
                    onClick = {
                        onRenameGame(toRename.id, newTitle)
                        renamingEntry = null
                    },
                    enabled = newTitle.isNotBlank(),
                    isPrimary = true,
                    height = 38.dp,
                    bevelDepth = 2.dp,
                    modifier = Modifier.width(90.dp)
                ) {
                    Text("Save", color = ChessDesignTokens.TextWhite, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            },
            dismissButton = {
                TextButton(onClick = { renamingEntry = null }) {
                    Text("Cancel", color = ChessDesignTokens.TextSecondary)
                }
            }
        )
    }

    val toDelete = deletingEntry
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { deletingEntry = null },
            containerColor = ChessDesignTokens.SurfaceElevated,
            titleContentColor = ChessDesignTokens.TextPrimary,
            shape = ChessDesignTokens.CardShape,
            title = {
                Text("Remove Saved Game?", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            },
            text = {
                Text(
                    text = "Remove \"${toDelete.title}\" from Saved Games?",
                    color = ChessDesignTokens.TextSecondary,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                TactileBevelButton(
                    onClick = {
                        onDeleteGame(toDelete.id)
                        deletingEntry = null
                    },
                    isPrimary = false,
                    height = 38.dp,
                    bevelDepth = 2.dp,
                    borderStroke = BorderStroke(1.dp, ChessDesignTokens.StatusEndRed),
                    modifier = Modifier.width(96.dp)
                ) {
                    Text("Delete", color = Color(0xFFFFB4B2), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingEntry = null }) {
                    Text("Cancel", color = ChessDesignTokens.TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun SavedSourceBadge(source: SavedGameSource) {
    val (bgColor, fgColor) = when (source) {
        SavedGameSource.PGN_IMPORT -> ChessDesignTokens.AccentGreen.copy(alpha = 0.22f) to ChessDesignTokens.AccentGreenHighlight
        SavedGameSource.BOARD_SCAN -> Color(0xFFE5A93C).copy(alpha = 0.20f) to Color(0xFFF3C669)
        SavedGameSource.ANALYSIS -> ChessDesignTokens.SurfaceHover to ChessDesignTokens.TextSecondary
        SavedGameSource.CHESS_COM -> Color(0xFF7CB342).copy(alpha = 0.28f) to Color(0xFFB4E57B)
        SavedGameSource.LICHESS -> Color(0xFF6BA6D6).copy(alpha = 0.24f) to Color(0xFFC4E3FA)
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(bgColor)
            .padding(horizontal = 5.dp, vertical = 2.dp)
    ) {
        Text(
            text = source.badgeLabel,
            color = fgColor,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 9.5.sp
        )
    }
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
