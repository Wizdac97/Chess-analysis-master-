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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
            .background(Color(0xFF211F1C))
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
                    color = Color(0xFF8B857C),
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
                            .clickable { onSelectPly(node.ply) }
                            .padding(vertical = 4.dp)
                    ) {
                        if (node.isWhiteMove) {
                            Text(
                                text = "${node.moveNumber}.",
                                color = Color(0xFFA7A299),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(end = 4.dp)
                            )
                        } else if (node.ply == 1) {
                            Text(
                                text = "${node.moveNumber}...",
                                color = Color(0xFFA7A299),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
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
                                .clip(RoundedCornerShape(5.dp))
                                .background(if (isSelected) Color(0xFF393632) else Color.Transparent)
                                .border(
                                    width = if (isSelected) 1.dp else 0.dp,
                                    color = if (isSelected) Color(0xFF5D5952) else Color.Transparent,
                                    shape = RoundedCornerShape(5.dp)
                                )
                                .padding(horizontal = if (isSelected) 6.dp else 2.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = formatFigurineSan(node.san),
                                color = if (isSelected) Color(0xFFFFFFFF) else Color(0xFFDAD6CD),
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                fontSize = 14.sp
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
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(width = 34.dp, height = 42.dp)
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        val color = if (enabled) Color(0xFFD2CEC5) else Color(0xFF56524B)
        Canvas(modifier = Modifier.size(14.dp)) {
            val w = size.width
            val h = size.height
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
            drawPath(p, color = color, style = Stroke(width = 2.6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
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
    onOpenSamples: () -> Unit,
    onNewBoard: () -> Unit,
    onJumpToStart: () -> Unit,
    onJumpToEnd: () -> Unit,
    hasMoves: Boolean
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF2B2825),
        titleContentColor = Color(0xFFF5F3EE),
        title = {
            Text("Load & Analyze Games", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        onDismiss()
                        onOpenImport()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF81B64C)),
                    shape = RoundedCornerShape(9.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Import / Paste PGN or File", color = Color.White, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onOpenSamples()
                    },
                    shape = RoundedCornerShape(9.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Browse Sample Classic Games", color = Color(0xFFF0EDE6))
                }
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onNewBoard()
                    },
                    shape = RoundedCornerShape(9.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("New Free Analysis Board", color = Color(0xFFF0EDE6))
                }
                if (hasMoves) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                onDismiss()
                                onJumpToStart()
                            },
                            shape = RoundedCornerShape(9.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("|< Start", color = Color(0xFFDCD8CE), fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = {
                                onDismiss()
                                onJumpToEnd()
                            },
                            shape = RoundedCornerShape(9.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("End >|", color = Color(0xFFDCD8CE), fontSize = 12.sp)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = Color(0xFF9AC76B), fontWeight = FontWeight.Bold)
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
        containerColor = Color(0xFF2B2825),
        titleContentColor = Color(0xFFF3EFE8),
        title = {
            Text("Import PGN Game", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Paste a PGN from Chess.com, Lichess, or open a local .pgn file. You can also share games directly to Brilliant Analyser.",
                    color = Color(0xFFBDB7AC),
                    fontSize = 12.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            onPasteFromClipboard()?.let { text = it }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Paste Clipboard", fontSize = 12.sp, color = Color(0xFFDCD8CE))
                    }
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onPickPgnFile()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Open .pgn File", fontSize = 12.sp, color = Color(0xFFDCD8CE))
                    }
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = {
                        Text(
                            "[Event \"Live Chess\"]\n1. e4 e5 2. Nf3 Nc6 ...",
                            fontSize = 12.sp,
                            color = Color(0xFF7D776E)
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp),
                    textStyle = androidx.compose.ui.text.TextStyle(
                        color = Color(0xFFF2EFE8),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp
                    )
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onImportText(text)
                    onDismiss()
                },
                enabled = text.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF81B64C))
            ) {
                Text("Load & Analyze", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = Color(0xFFBDB7AC))
            }
        }
    )
}

@Composable
fun SamplesDialog(
    onDismiss: () -> Unit,
    onSelectSample: (SamplePgnEntry) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF2B2825),
        titleContentColor = Color(0xFFF3EFE8),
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
                        color = Color(0xFF1F1D1A),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSelectSample(entry)
                                onDismiss()
                            }
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = entry.title,
                                color = Color(0xFFF3EFE8),
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = entry.subtitle,
                                color = Color(0xFFA7A197),
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = Color(0xFFBDB7AC))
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
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF2B2825),
        titleContentColor = Color(0xFFF3EFE8),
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
                        color = Color(0xFF1F1D1A),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(game) }
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = "${game.white} vs ${game.black}",
                                color = Color(0xFFF3EFE8),
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${game.event} • ${game.result} • ${game.mainline.size} plies",
                                color = Color(0xFFA7A197),
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = Color(0xFFBDB7AC))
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
    onCycleSpeed: () -> Unit,
    onCycleTheme: () -> Unit,
    onFlipBoard: () -> Unit,
    onToggleSound: () -> Unit,
    onTogglePlayVsSf: () -> Unit,
    onReAnalyze: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF2B2825),
        titleContentColor = Color(0xFFF3EFE8),
        title = {
            Text("Brilliant Analyser • Settings", fontWeight = FontWeight.Bold, fontSize = 17.sp)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    color = Color(0xFF1D1B18),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        when (availability) {
                            is EngineAvailability.Available -> {
                                Text(
                                    text = "Engine: ${availability.engineName}",
                                    color = Color(0xFF9AC76B),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                                Text(
                                    text = "ABI: ${availability.abi} • Offline UCI Active",
                                    color = Color(0xFFA7A197),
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
                                    color = Color(0xFFA7A197),
                                    fontSize = 11.sp
                                )
                            }
                            null -> {
                                Text("Checking local Stockfish binary…", color = Color(0xFFBDB7AC), fontSize = 12.sp)
                            }
                        }
                    }
                }

                OutlinedButton(onClick = onCycleSpeed, modifier = Modifier.fillMaxWidth()) {
                    Text("Review Speed: ${analysisSpeed.label}", color = Color(0xFFF0EDE6))
                }
                OutlinedButton(onClick = onCycleTheme, modifier = Modifier.fillMaxWidth()) {
                    Text("Board Theme: ${boardTheme.displayName}", color = Color(0xFFF0EDE6))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onFlipBoard, modifier = Modifier.weight(1f)) {
                        Text(if (isFlipped) "Flip: Black" else "Flip: White", color = Color(0xFFF0EDE6), fontSize = 12.sp)
                    }
                    OutlinedButton(onClick = onToggleSound, modifier = Modifier.weight(1f)) {
                        Text(if (isSoundEnabled) "Sound: On" else "Sound: Off", color = Color(0xFFF0EDE6), fontSize = 12.sp)
                    }
                }
                OutlinedButton(onClick = onTogglePlayVsSf, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = if (playVsEngine) "Play vs Stockfish: ON" else "Play vs Stockfish: OFF",
                        color = if (playVsEngine) Color(0xFF9AC76B) else Color(0xFFF0EDE6)
                    )
                }
                Button(
                    onClick = {
                        onReAnalyze()
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF81B64C)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Re-Analyze Full Game", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", color = Color(0xFF9AC76B), fontWeight = FontWeight.Bold)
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
