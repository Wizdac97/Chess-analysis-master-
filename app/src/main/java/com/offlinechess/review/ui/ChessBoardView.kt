package com.offlinechess.review.ui

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.offlinechess.review.analysis.MoveClassification
import com.offlinechess.review.chess.ChessMove
import com.offlinechess.review.chess.ChessPosition
import com.offlinechess.review.chess.Piece
import com.offlinechess.review.chess.PieceColor
import com.offlinechess.review.chess.PieceType
import com.offlinechess.review.chess.Square
import com.offlinechess.review.ui.ChessPieceRenderer.drawPiece
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ChessBoardView(
    position: ChessPosition,
    lastMove: ChessMove?,
    lastMoveClassification: MoveClassification?,
    bestMoveUci: String?,
    secondMoveUci: String?,
    showBestMoveArrow: Boolean,
    isFlipped: Boolean,
    boardTheme: BoardTheme,
    onMoveAttempt: (fromSq: Int, toSq: Int) -> Boolean,
    modifier: Modifier = Modifier
) {
    var selectedSq by remember(position) { mutableStateOf<Int?>(null) }
    var dragFromSq by remember { mutableStateOf<Int?>(null) }
    var dragOffset by remember { mutableStateOf<Offset?>(null) }

    val legalMoves = remember(position) { position.legalMoves() }
    val legalTargetsForSelected = remember(selectedSq, legalMoves) {
        val sel = selectedSq ?: return@remember emptySet()
        legalMoves.filter { it.from == sel }.map { it.to }.toSet()
    }
    val legalTargetsForDrag = remember(dragFromSq, legalMoves) {
        val df = dragFromSq ?: return@remember emptySet()
        legalMoves.filter { it.from == df }.map { it.to }.toSet()
    }
    val activeTargets = if (dragFromSq != null) legalTargetsForDrag else legalTargetsForSelected
    val checkedKingSq = remember(position) {
        if (position.isInCheck()) position.kingSquare(position.sideToMove) else -1
    }

    val bestMovePair = remember(bestMoveUci, legalMoves) {
        parseUciPair(bestMoveUci)?.takeIf { pair ->
            legalMoves.any { it.from == pair.first && it.to == pair.second }
        }
    }
    val secondMovePair = remember(secondMoveUci, legalMoves) {
        parseUciPair(secondMoveUci)?.takeIf { pair ->
            legalMoves.any { it.from == pair.first && it.to == pair.second }
        }
    }

    val labelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.LEFT
            isFakeBoldText = true
        }
    }
    val badgeTextPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
        }
    }

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(10.dp))
            .border(1.5.dp, Color(0xFF3A3630), RoundedCornerShape(10.dp))
            .background(Color(0xFF1A1916))
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(position, isFlipped) {
                    detectTapGestures { offset ->
                        val sqSize = size.width / 8f
                        val sq = offsetToSquare(offset, sqSize, isFlipped) ?: return@detectTapGestures
                        val currentSel = selectedSq
                        if (currentSel != null && currentSel != sq) {
                            if (onMoveAttempt(currentSel, sq)) {
                                selectedSq = null
                                return@detectTapGestures
                            }
                        }
                        val piece = position.pieceAt(sq)
                        selectedSq = if (piece != null && piece.color == position.sideToMove && currentSel != sq) {
                            sq
                        } else {
                            null
                        }
                    }
                }
                .pointerInput(position, isFlipped) {
                    detectDragGestures(
                        onDragStart = { startOffset ->
                            val sqSize = size.width / 8f
                            val sq = offsetToSquare(startOffset, sqSize, isFlipped)
                            val piece = sq?.let { position.pieceAt(it) }
                            if (sq != null && piece != null && piece.color == position.sideToMove) {
                                dragFromSq = sq
                                selectedSq = sq
                                dragOffset = startOffset
                            }
                        },
                        onDrag = { change, _ ->
                            if (dragFromSq != null) {
                                change.consume()
                                dragOffset = change.position
                            }
                        },
                        onDragEnd = {
                            val from = dragFromSq
                            val dropPos = dragOffset
                            if (from != null && dropPos != null) {
                                val sqSize = size.width / 8f
                                val to = offsetToSquare(dropPos, sqSize, isFlipped)
                                if (to != null && to != from) {
                                    onMoveAttempt(from, to)
                                }
                            }
                            dragFromSq = null
                            dragOffset = null
                            selectedSq = null
                        },
                        onDragCancel = {
                            dragFromSq = null
                            dragOffset = null
                        }
                    )
                }
        ) {
            val sqSize = size.width / 8f
            val lightColor = Color(boardTheme.lightSquareArgb)
            val darkColor = Color(boardTheme.darkSquareArgb)
            val highlightColor = Color(boardTheme.highlightArgb)

            // 1. Draw 64 squares & highlights
            for (rank in 0..7) {
                for (file in 0..7) {
                    val sq = Square.of(file, rank)
                    val (col, row) = squareToGrid(sq, isFlipped)
                    val topLeft = Offset(col * sqSize, row * sqSize)
                    val isLight = ((file + rank) and 1) == 1
                    drawRect(
                        color = if (isLight) lightColor else darkColor,
                        topLeft = topLeft,
                        size = Size(sqSize, sqSize)
                    )

                    if (lastMove != null && (sq == lastMove.from || sq == lastMove.to)) {
                        drawRect(
                            color = highlightColor.copy(alpha = 0.55f),
                            topLeft = topLeft,
                            size = Size(sqSize, sqSize)
                        )
                    }
                    if (sq == selectedSq || sq == dragFromSq) {
                        drawRect(
                            color = Color(0xFFF6F669).copy(alpha = 0.58f),
                            topLeft = topLeft,
                            size = Size(sqSize, sqSize)
                        )
                    }
                    if (sq == checkedKingSq) {
                        val center = Offset(topLeft.x + sqSize / 2f, topLeft.y + sqSize / 2f)
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFFE53935).copy(alpha = 0.90f),
                                    Color(0xFFE53935).copy(alpha = 0.0f)
                                ),
                                center = center,
                                radius = sqSize * 0.55f
                            ),
                            radius = sqSize * 0.55f,
                            center = center
                        )
                    }
                }
            }

            // 2. Coordinates along left & bottom edge
            labelPaint.textSize = sqSize * 0.19f
            for (row in 0..7) {
                val rankChar = if (isFlipped) ('1'.code + row).toChar() else ('8'.code - row).toChar()
                val sq = offsetToSquare(Offset(sqSize * 0.5f, (row + 0.5f) * sqSize), sqSize, isFlipped)!!
                val isLight = ((Square.fileOf(sq) + Square.rankOf(sq)) and 1) == 1
                labelPaint.color = (if (isLight) darkColor else lightColor).toArgb()
                drawIntoCanvas { canvas ->
                    canvas.nativeCanvas.drawText(
                        rankChar.toString(),
                        sqSize * 0.07f,
                        row * sqSize + sqSize * 0.24f,
                        labelPaint
                    )
                }
            }
            for (col in 0..7) {
                val fileChar = if (isFlipped) ('h'.code - col).toChar() else ('a'.code + col).toChar()
                val sq = offsetToSquare(Offset((col + 0.5f) * sqSize, 7.5f * sqSize), sqSize, isFlipped)!!
                val isLight = ((Square.fileOf(sq) + Square.rankOf(sq)) and 1) == 1
                labelPaint.color = (if (isLight) darkColor else lightColor).toArgb()
                drawIntoCanvas { canvas ->
                    canvas.nativeCanvas.drawText(
                        fileChar.toString(),
                        (col + 1) * sqSize - sqSize * 0.20f,
                        8f * sqSize - sqSize * 0.08f,
                        labelPaint
                    )
                }
            }

            // 3. Draw pieces (skipping dragged piece drawn last)
            for (sq in 0..63) {
                if (sq == dragFromSq) continue
                val piece = position.pieceAt(sq) ?: continue
                val (col, row) = squareToGrid(sq, isFlipped)
                drawPiece(piece, Offset(col * sqSize, row * sqSize), sqSize)
            }

            // 4. Legal target move dots / capture rings
            for (targetSq in activeTargets) {
                val (col, row) = squareToGrid(targetSq, isFlipped)
                val center = Offset((col + 0.5f) * sqSize, (row + 0.5f) * sqSize)
                if (position.pieceAt(targetSq) != null) {
                    drawCircle(
                        color = Color(0xFF1F1F1F).copy(alpha = 0.28f),
                        radius = sqSize * 0.43f,
                        center = center,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = sqSize * 0.09f)
                    )
                } else {
                    drawCircle(
                        color = Color(0xFF1F1F1F).copy(alpha = 0.24f),
                        radius = sqSize * 0.16f,
                        center = center
                    )
                }
            }

            // 5. Real-time Stockfish PV arrows
            if (showBestMoveArrow) {
                secondMovePair?.takeIf { it != bestMovePair }?.let { (from, to) ->
                    drawBoardArrow(
                        fromSq = from,
                        toSq = to,
                        sqSize = sqSize,
                        isFlipped = isFlipped,
                        color = Color(0xFF5C8BB0).copy(alpha = 0.48f),
                        strokeFraction = 0.13f
                    )
                }
                bestMovePair?.let { (from, to) ->
                    drawBoardArrow(
                        fromSq = from,
                        toSq = to,
                        sqSize = sqSize,
                        isFlipped = isFlipped,
                        color = Color(0xFF81B64C).copy(alpha = 0.84f),
                        strokeFraction = 0.18f
                    )
                }
            }

            // 6. Chess.com-style classification badge on destination square of last move
            if (lastMove != null && lastMoveClassification != null) {
                val (col, row) = squareToGrid(lastMove.to, isFlipped)
                val badgeRadius = sqSize * 0.22f
                val badgeCenter = Offset(
                    x = (col + 1f) * sqSize - badgeRadius * 0.85f,
                    y = row * sqSize + badgeRadius * 0.85f
                )
                drawCircle(
                    color = Color(0xFF161512),
                    radius = badgeRadius * 1.12f,
                    center = badgeCenter
                )
                drawCircle(
                    color = Color(lastMoveClassification.badgeArgb),
                    radius = badgeRadius,
                    center = badgeCenter
                )
                badgeTextPaint.color = Color(lastMoveClassification.textArgb).toArgb()
                badgeTextPaint.textSize = badgeRadius * 1.18f
                val fm = badgeTextPaint.fontMetrics
                val textY = badgeCenter.y - (fm.ascent + fm.descent) / 2f
                drawIntoCanvas { canvas ->
                    canvas.nativeCanvas.drawText(
                        lastMoveClassification.symbol,
                        badgeCenter.x,
                        textY,
                        badgeTextPaint
                    )
                }
            }

            // 7. Dragged piece under finger
            val activeDragSq = dragFromSq
            val curDrag = dragOffset
            if (activeDragSq != null && curDrag != null) {
                val piece = position.pieceAt(activeDragSq)
                if (piece != null) {
                    drawPiece(
                        piece = piece,
                        topLeft = Offset(curDrag.x - sqSize * 0.5f, curDrag.y - sqSize * 0.65f),
                        squareSize = sqSize * 1.08f,
                        alpha = 0.94f
                    )
                }
            }
        }
    }
}

@Composable
fun PromotionPickerDialog(
    color: PieceColor,
    onSelect: (PieceType) -> Unit,
    onDismiss: () -> Unit
) {
    val options = listOf(PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF262421),
        titleContentColor = Color(0xFFF0EDE6),
        title = {
            Text("Promote Pawn", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        },
        text = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                options.forEach { pieceType ->
                    Surface(
                        color = Color(0xFF33302C),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .size(58.dp)
                            .clickable { onSelect(pieceType) }
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(4.dp)
                        ) {
                            Canvas(modifier = Modifier.size(42.dp)) {
                                drawPiece(
                                    Piece(color, pieceType),
                                    Offset.Zero,
                                    size.minDimension
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {}
    )
}

private fun DrawScope.drawBoardArrow(
    fromSq: Int,
    toSq: Int,
    sqSize: Float,
    isFlipped: Boolean,
    color: Color,
    strokeFraction: Float
) {
    val (fc, fr) = squareToGrid(fromSq, isFlipped)
    val (tc, tr) = squareToGrid(toSq, isFlipped)
    val start = Offset((fc + 0.5f) * sqSize, (fr + 0.5f) * sqSize)
    val end = Offset((tc + 0.5f) * sqSize, (tr + 0.5f) * sqSize)
    val angle = atan2((end.y - start.y).toDouble(), (end.x - start.x).toDouble())
    val headLen = sqSize * 0.34f
    val shaftEnd = Offset(
        x = (end.x - cos(angle) * headLen * 0.72).toFloat(),
        y = (end.y - sin(angle) * headLen * 0.72).toFloat()
    )

    val wingAngle = 0.52
    val leftWing = Offset(
        x = (end.x - headLen * cos(angle - wingAngle)).toFloat(),
        y = (end.y - headLen * sin(angle - wingAngle)).toFloat()
    )
    val rightWing = Offset(
        x = (end.x - headLen * cos(angle + wingAngle)).toFloat(),
        y = (end.y - headLen * sin(angle + wingAngle)).toFloat()
    )

    val head = Path().apply {
        moveTo(end.x, end.y)
        lineTo(leftWing.x, leftWing.y)
        lineTo(rightWing.x, rightWing.y)
        close()
    }

    // Subtle dark contrast outline so green/blue engine arrows read cleanly over any square
    val shadowColor = Color(0x4D0F0E0C)
    drawLine(
        color = shadowColor,
        start = start,
        end = shaftEnd,
        strokeWidth = sqSize * (strokeFraction + 0.035f),
        cap = StrokeCap.Round
    )
    drawLine(
        color = color,
        start = start,
        end = shaftEnd,
        strokeWidth = sqSize * strokeFraction,
        cap = StrokeCap.Round
    )
    drawPath(head, color = shadowColor, style = androidx.compose.ui.graphics.drawscope.Stroke(width = sqSize * 0.03f))
    drawPath(head, color = color)
}

private fun squareToGrid(sq: Int, isFlipped: Boolean): Pair<Int, Int> {
    val file = Square.fileOf(sq)
    val rank = Square.rankOf(sq)
    val col = if (isFlipped) 7 - file else file
    val row = if (isFlipped) rank else 7 - rank
    return col to row
}

private fun offsetToSquare(offset: Offset, sqSize: Float, isFlipped: Boolean): Int? {
    if (sqSize <= 0f) return null
    val col = (offset.x / sqSize).toInt()
    val row = (offset.y / sqSize).toInt()
    if (col !in 0..7 || row !in 0..7) return null
    val file = if (isFlipped) 7 - col else col
    val rank = if (isFlipped) row else 7 - row
    return Square.of(file, rank)
}

private fun parseUciPair(uci: String?): Pair<Int, Int>? {
    if (uci == null || uci.length < 4) return null
    val from = Square.fromAlgebraic(uci.substring(0, 2)) ?: return null
    val to = Square.fromAlgebraic(uci.substring(2, 4)) ?: return null
    return from to to
}
