package com.offlinechess.review.ui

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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Color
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

@Composable
fun MoveListStrip(
    moves: List<PgnMoveNode>,
    currentPly: Int,
    evaluationsByPly: Map<Int, MoveEvaluationResult>,
    onSelectPly: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()

    LaunchedEffect(currentPly, moves.size) {
        if (moves.isNotEmpty() && currentPly in 1..moves.size) {
            listState.animateScrollToItem((currentPly - 1).coerceAtLeast(0))
        }
    }

    Surface(
        color = Color(0xFF201E1B),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .height(46.dp)
            .border(1.dp, Color(0xFF312E29), RoundedCornerShape(10.dp))
    ) {
        if (moves.isEmpty()) {
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier.padding(horizontal = 12.dp)
            ) {
                Text(
                    text = "Play moves on the board or import a PGN game",
                    color = Color(0xFF8B857C),
                    fontSize = 12.sp
                )
            }
        } else {
            LazyRow(
                state = listState,
                verticalAlignment = Alignment.CenterVertically,
                contentPadding = PaddingValues(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                items(moves, key = { it.ply }) { node ->
                    val eval = evaluationsByPly[node.ply]
                    val isSelected = node.ply == currentPly
                    val bgColor = if (isSelected) Color(0xFF425433) else Color(0xFF2C2925)
                    val borderColor = if (isSelected) Color(0xFF9AC76B) else Color.Transparent

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(bgColor)
                            .border(1.dp, borderColor, RoundedCornerShape(6.dp))
                            .clickable { onSelectPly(node.ply) }
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                    ) {
                        if (node.isWhiteMove) {
                            Text(
                                text = "${node.moveNumber}.",
                                color = Color(0xFF9E988E),
                                fontSize = 11.sp,
                                modifier = Modifier.padding(end = 3.dp)
                            )
                        } else if (node.ply == 1) {
                            Text(
                                text = "${node.moveNumber}...",
                                color = Color(0xFF9E988E),
                                fontSize = 11.sp,
                                modifier = Modifier.padding(end = 3.dp)
                            )
                        }
                        Text(
                            text = node.san,
                            color = Color(0xFFF3EFE8),
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 12.sp
                        )
                        if (eval != null) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(Color(eval.classification.badgeArgb))
                            ) {
                                Text(
                                    text = eval.classification.symbol,
                                    color = Color(eval.classification.textArgb),
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                        if (node.variations.isNotEmpty()) {
                            Text(
                                text = " +",
                                color = Color(0xFF7CA7D6),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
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
        containerColor = Color(0xFF262421),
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
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF769656))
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
        containerColor = Color(0xFF262421),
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
                        color = Color(0xFF1D1B18),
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
        containerColor = Color(0xFF262421),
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
                        color = Color(0xFF1D1B18),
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
    onCycleSpeed: () -> Unit,
    onCycleTheme: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF262421),
        titleContentColor = Color(0xFFF3EFE8),
        title = {
            Text("Brilliant Analyser • Engine Settings", fontWeight = FontWeight.Bold, fontSize = 17.sp)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    color = Color(0xFF1B1916),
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
                                    text = "ABI: ${availability.abi}\nPath: ${availability.binaryPath}",
                                    color = Color(0xFFA7A197),
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace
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
                    Text("Cycle Board Theme", color = Color(0xFFF0EDE6))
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
