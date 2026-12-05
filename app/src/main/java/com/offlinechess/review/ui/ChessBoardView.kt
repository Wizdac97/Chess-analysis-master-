package com.offlinechess.review.ui

import android.graphics.Paint
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.offlinechess.review.analysis.MoveClassification
import com.offlinechess.review.chess.ChessMove
import com.offlinechess.review.chess.ChessPosition
import com.offlinechess.review.chess.Piece
import com.offlinechess.review.chess.PieceColor
import com.offlinechess.review.chess.PieceType
import com.offlinechess.review.chess.Square
import com.offlinechess.review.ui.ChessPieceRenderer.drawPiece
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlinx.coroutines.launch

private data class AnimatedPieceSlide(
    val squareNow: Int,
    val fromNorm: Offset,
    val toNorm: Offset,
    val piece: Piece
)

private data class CapturedPieceFade(
    val square: Int,
    val piece: Piece,
    val isFadeIn: Boolean
)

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
    modifier: Modifier = Modifier,
    pendingPromotion: Pair<Int, Int>? = null,
    onSelectPromotion: ((PieceType) -> Unit)? = null,
    onDismissPromotion: (() -> Unit)? = null,
    onIllegalMove: (() -> Unit)? = null
) {
    val haptics = rememberChessHaptics()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    var boardWidthPx by remember { mutableStateOf(0) }
    var selectedSq by remember(position) { mutableStateOf<Int?>(null) }
    var dragFromSq by remember { mutableStateOf<Int?>(null) }
    var dragOffset by remember { mutableStateOf<Offset?>(null) }

    // Smooth piece transition state (tap slide, castling, capture fade, illegal glide-back)
    var prevPosition by remember { mutableStateOf(position) }
    var prevLastMove by remember { mutableStateOf(lastMove) }
    var pendingDragDropNorm by remember { mutableStateOf<Pair<Int, Offset>?>(null) }

    val slideProgress = remember { Animatable(1f) }
    var activeSlides by remember { mutableStateOf<List<AnimatedPieceSlide>>(emptyList()) }
    var activeCaptureFade by remember { mutableStateOf<CapturedPieceFade?>(null) }

    val glideBackProgress = remember { Animatable(1f) }
    var glideBackSlide by remember { mutableStateOf<AnimatedPieceSlide?>(null) }

    val dragLiftProgress by animateFloatAsState(
        targetValue = if (dragFromSq != null) 1f else 0f,
        animationSpec = spring(
            stiffness = Spring.StiffnessHigh,
            dampingRatio = Spring.DampingRatioNoBouncy
        )
    )

    LaunchedEffect(position, lastMove) {
        val prevPos = prevPosition
        val prevMv = prevLastMove
        val dropHint = pendingDragDropNorm
        prevPosition = position
        prevLastMove = lastMove
        pendingDragDropNorm = null

        if (prevPos == position) return@LaunchedEffect

        var diffCount = 0
        for (sq in 0..63) {
            if (prevPos.pieceAt(sq) != position.pieceAt(sq)) {
                diffCount++
                if (diffCount > 4) break
            }
        }

        val slides = mutableListOf<AnimatedPieceSlide>()
        var capFade: CapturedPieceFade? = null
        var durationMs = ChessDesignTokens.PIECE_SLIDE_MS

        val isForwardMove = lastMove != null &&
            diffCount in 2..4 &&
            prevPos.pieceAt(lastMove.from) != null &&
            position.pieceAt(lastMove.from) == null &&
            position.pieceAt(lastMove.to) != null

        val isBackwardMove = !isForwardMove &&
            prevMv != null &&
            diffCount in 2..4 &&
            prevPos.pieceAt(prevMv.to) != null &&
            position.pieceAt(prevMv.to) == null &&
            position.pieceAt(prevMv.from) != null

        when {
            isForwardMove && lastMove != null -> {
                val movedPiece = position.pieceAt(lastMove.to)!!
                val defaultFromNorm = squareToGridOffset(lastMove.from, isFlipped)
                val startNorm = if (dropHint != null && dropHint.first == lastMove.to) {
                    durationMs = 95
                    dropHint.second
                } else {
                    defaultFromNorm
                }
                slides += AnimatedPieceSlide(
                    squareNow = lastMove.to,
                    fromNorm = startNorm,
                    toNorm = squareToGridOffset(lastMove.to, isFlipped),
                    piece = movedPiece
                )

                if (lastMove.isCastling ||
                    (movedPiece.type == PieceType.KING && abs(Square.fileOf(lastMove.to) - Square.fileOf(lastMove.from)) == 2)
                ) {
                    val rank = Square.rankOf(lastMove.to)
                    val kingside = Square.fileOf(lastMove.to) > Square.fileOf(lastMove.from)
                    val rookFrom = Square.of(if (kingside) 7 else 0, rank)
                    val rookTo = Square.of(if (kingside) 5 else 3, rank)
                    val rook = position.pieceAt(rookTo)
                    if (rook != null) {
                        slides += AnimatedPieceSlide(
                            squareNow = rookTo,
                            fromNorm = squareToGridOffset(rookFrom, isFlipped),
                            toNorm = squareToGridOffset(rookTo, isFlipped),
                            piece = rook
                        )
                    }
                }

                val capturedDirect = prevPos.pieceAt(lastMove.to)
                val epSq = if (lastMove.isEnPassant) {
                    Square.of(Square.fileOf(lastMove.to), Square.rankOf(lastMove.from))
                } else -1
                val capturedEp = if (epSq >= 0) prevPos.pieceAt(epSq) else null
                when {
                    capturedDirect != null -> capFade = CapturedPieceFade(lastMove.to, capturedDirect, isFadeIn = false)
                    capturedEp != null -> capFade = CapturedPieceFade(epSq, capturedEp, isFadeIn = false)
                }

                if (position.isInCheck()) {
                    haptics.checkOrEnd()
                }
            }

            isBackwardMove && prevMv != null -> {
                val undonePiece = position.pieceAt(prevMv.from)!!
                slides += AnimatedPieceSlide(
                    squareNow = prevMv.from,
                    fromNorm = squareToGridOffset(prevMv.to, isFlipped),
                    toNorm = squareToGridOffset(prevMv.from, isFlipped),
                    piece = undonePiece
                )

                if (prevMv.isCastling ||
                    (undonePiece.type == PieceType.KING && abs(Square.fileOf(prevMv.to) - Square.fileOf(prevMv.from)) == 2)
                ) {
                    val rank = Square.rankOf(prevMv.to)
                    val kingside = Square.fileOf(prevMv.to) > Square.fileOf(prevMv.from)
                    val rookFrom = Square.of(if (kingside) 7 else 0, rank)
                    val rookTo = Square.of(if (kingside) 5 else 3, rank)
                    val rook = position.pieceAt(rookFrom)
                    if (rook != null) {
                        slides += AnimatedPieceSlide(
                            squareNow = rookFrom,
                            fromNorm = squareToGridOffset(rookTo, isFlipped),
                            toNorm = squareToGridOffset(rookFrom, isFlipped),
                            piece = rook
                        )
                    }
                }

                val restoredDirect = position.pieceAt(prevMv.to)
                val epSq = if (prevMv.isEnPassant) {
                    Square.of(Square.fileOf(prevMv.to), Square.rankOf(prevMv.from))
                } else -1
                val restoredEp = if (epSq >= 0) position.pieceAt(epSq) else null
                when {
                    restoredDirect != null -> capFade = CapturedPieceFade(prevMv.to, restoredDirect, isFadeIn = true)
                    restoredEp != null -> capFade = CapturedPieceFade(epSq, restoredEp, isFadeIn = true)
                }
            }
        }

        if (slides.isEmpty()) {
            activeSlides = emptyList()
            activeCaptureFade = null
            slideProgress.snapTo(1f)
        } else {
            activeSlides = slides
            activeCaptureFade = capFade
            slideProgress.snapTo(0f)
            slideProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = durationMs, easing = FastOutSlowInEasing)
            )
            activeSlides = emptyList()
            activeCaptureFade = null
        }
    }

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
            .shadow(4.dp, ChessDesignTokens.BoardContainerShape, clip = false)
            .clip(ChessDesignTokens.BoardContainerShape)
            .border(1.dp, ChessDesignTokens.BorderSubtle, ChessDesignTokens.BoardContainerShape)
            .background(Color(boardTheme.darkSquareArgb))
            .onSizeChanged { boardWidthPx = it.width }
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(position, isFlipped) {
                    detectTapGestures { offset ->
                        val sqSize = size.width / 8f
                        val sq = offsetToSquare(offset, sqSize, isFlipped) ?: return@detectTapGestures
                        val currentSel = selectedSq
                        val tappedPiece = position.pieceAt(sq)
                        val tappedOwnPiece = tappedPiece != null && tappedPiece.color == position.sideToMove
                        if (currentSel != null && currentSel != sq) {
                            val isCapture = tappedPiece != null ||
                                (position.pieceAt(currentSel)?.type == PieceType.PAWN &&
                                    Square.fileOf(currentSel) != Square.fileOf(sq))
                            if (onMoveAttempt(currentSel, sq)) {
                                if (isCapture) haptics.capture() else haptics.move()
                                selectedSq = null
                                return@detectTapGestures
                            } else if (!tappedOwnPiece) {
                                haptics.illegal()
                                onIllegalMove?.invoke()
                            }
                        }
                        if (tappedOwnPiece && currentSel != sq) {
                            haptics.tap()
                            selectedSq = sq
                        } else {
                            selectedSq = null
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
                                haptics.tap()
                                glideBackSlide = null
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
                                val dropTopLeftNorm = Offset(
                                    (dropPos.x - sqSize * 0.5f) / sqSize,
                                    (dropPos.y - sqSize * (0.5f + ChessDesignTokens.DRAG_THUMB_LIFT_FRACTION)) / sqSize
                                )
                                if (to != null && to != from) {
                                    val isCapture = position.pieceAt(to) != null ||
                                        (position.pieceAt(from)?.type == PieceType.PAWN &&
                                            Square.fileOf(from) != Square.fileOf(to))
                                    pendingDragDropNorm = to to dropTopLeftNorm
                                    if (onMoveAttempt(from, to)) {
                                        if (isCapture) haptics.capture() else haptics.move()
                                    } else {
                                        pendingDragDropNorm = null
                                        haptics.illegal()
                                        onIllegalMove?.invoke()
                                        val draggedPiece = position.pieceAt(from)
                                        if (draggedPiece != null) {
                                            val targetNorm = squareToGridOffset(from, isFlipped)
                                            scope.launch {
                                                glideBackSlide = AnimatedPieceSlide(
                                                    squareNow = from,
                                                    fromNorm = dropTopLeftNorm,
                                                    toNorm = targetNorm,
                                                    piece = draggedPiece
                                                )
                                                glideBackProgress.snapTo(0f)
                                                glideBackProgress.animateTo(
                                                    targetValue = 1f,
                                                    animationSpec = tween(
                                                        durationMillis = ChessDesignTokens.PIECE_SLIDE_MS,
                                                        easing = FastOutSlowInEasing
                                                    )
                                                )
                                                glideBackSlide = null
                                            }
                                        }
                                    }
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
            val curDrag = dragOffset
            val activeDragSq = dragFromSq
            val hoveredSq = if (activeDragSq != null && curDrag != null) {
                offsetToSquare(curDrag, sqSize, isFlipped)
            } else null

            // 1. 64 Squares & Last Move / Selected / Check Glow Highlights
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
                            color = highlightColor.copy(alpha = 0.50f),
                            topLeft = topLeft,
                            size = Size(sqSize, sqSize)
                        )
                    }
                    if (sq == selectedSq || sq == dragFromSq) {
                        drawRect(
                            color = ChessDesignTokens.BoardSelectedHighlight.copy(alpha = 0.65f),
                            topLeft = topLeft,
                            size = Size(sqSize, sqSize)
                        )
                    }
                    if (sq == checkedKingSq) {
                        val center = Offset(topLeft.x + sqSize / 2f, topLeft.y + sqSize / 2f)
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    ChessDesignTokens.KingCheckGlow.copy(alpha = 0.92f),
                                    ChessDesignTokens.KingCheckGlow.copy(alpha = 0.45f),
                                    ChessDesignTokens.KingCheckGlow.copy(alpha = 0.0f)
                                ),
                                center = center,
                                radius = sqSize * 0.54f
                            ),
                            radius = sqSize * 0.54f,
                            center = center
                        )
                    }
                }
            }

            // 2. Drag Hovered Square Halo (subtle circular target halo beneath the finger)
            if (hoveredSq != null) {
                val (hCol, hRow) = squareToGrid(hoveredSq, isFlipped)
                val haloCenter = Offset((hCol + 0.5f) * sqSize, (hRow + 0.5f) * sqSize)
                drawCircle(
                    color = Color.White.copy(alpha = 0.24f),
                    radius = sqSize * 0.60f,
                    center = haloCenter
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.42f),
                    radius = sqSize * 0.50f,
                    center = haloCenter,
                    style = Stroke(width = sqSize * 0.04f)
                )
            }

            // 3. Integrated Corner Rank & File Coordinates (bold inverse square colors)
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
                        row * sqSize + sqSize * 0.22f,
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
                        (col + 1) * sqSize - sqSize * 0.19f,
                        8f * sqSize - sqSize * 0.08f,
                        labelPaint
                    )
                }
            }

            // 4. Captured Piece Fade-out / Undo Fade-in Micro-Animation
            val capFade = activeCaptureFade
            if (capFade != null && slideProgress.value < 1f) {
                val (cCol, cRow) = squareToGrid(capFade.square, isFlipped)
                val t = slideProgress.value
                val capAlpha = if (capFade.isFadeIn) t else 1f - t
                val capScale = if (capFade.isFadeIn) 0.72f + 0.28f * t else 1f - 0.36f * t
                drawPiece(
                    piece = capFade.piece,
                    topLeft = Offset(cCol * sqSize, cRow * sqSize),
                    squareSize = sqSize,
                    alpha = capAlpha.coerceIn(0f, 1f),
                    scale = capScale
                )
            }

            // 5. Static Pieces (skipping dragged piece, animated slides, and fading restored piece)
            val animatedSquares = buildSet {
                activeSlides.forEach { add(it.squareNow) }
                glideBackSlide?.let { add(it.squareNow) }
                if (capFade != null && capFade.isFadeIn && slideProgress.value < 1f) {
                    add(capFade.square)
                }
            }
            for (sq in 0..63) {
                if (sq == dragFromSq || sq in animatedSquares) continue
                val piece = position.pieceAt(sq) ?: continue
                val (col, row) = squareToGrid(sq, isFlipped)
                drawPiece(piece, Offset(col * sqSize, row * sqSize), sqSize)
            }

            // 6. Animated Sliding Pieces (165ms FastOutSlowIn tap-to-move, castling, undo)
            if (activeSlides.isNotEmpty()) {
                val t = slideProgress.value
                for (slide in activeSlides) {
                    val normPos = lerp(slide.fromNorm, slide.toNorm, t)
                    drawPiece(
                        piece = slide.piece,
                        topLeft = Offset(normPos.x * sqSize, normPos.y * sqSize),
                        squareSize = sqSize
                    )
                }
            }

            // 7. Legal Move Hints: dark 28% dots on empty squares, hollow ring on captures
            for (targetSq in activeTargets) {
                val (col, row) = squareToGrid(targetSq, isFlipped)
                val center = Offset((col + 0.5f) * sqSize, (row + 0.5f) * sqSize)
                if (position.pieceAt(targetSq) != null) {
                    drawCircle(
                        color = ChessDesignTokens.BoardLegalHint,
                        radius = sqSize * 0.42f,
                        center = center,
                        style = Stroke(width = sqSize * 0.092f)
                    )
                } else {
                    drawCircle(
                        color = ChessDesignTokens.BoardLegalHint,
                        radius = sqSize * 0.14f,
                        center = center
                    )
                }
            }

            // 8. Real-time Stockfish PV arrows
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
                    val arrowColor = if (lastMoveClassification != null && lastMoveClassification !in listOf(
                            MoveClassification.BEST,
                            MoveClassification.GREAT,
                            MoveClassification.BRILLIANT,
                            MoveClassification.BOOK
                        )
                    ) {
                        ChessDesignTokens.AccentGreen.copy(alpha = 0.88f)
                    } else {
                        Color(0xFFF5A623).copy(alpha = 0.86f)
                    }
                    drawBoardArrow(
                        fromSq = from,
                        toSq = to,
                        sqSize = sqSize,
                        isFlipped = isFlipped,
                        color = arrowColor,
                        strokeFraction = 0.17f
                    )
                }
            }

            // 9. Classification Badge on Top-Right Corner of Destination Square
            if (lastMove != null && lastMoveClassification != null && slideProgress.value >= 0.65f) {
                val (col, row) = squareToGrid(lastMove.to, isFlipped)
                val badgeRadius = sqSize * 0.21f
                val badgeCenter = Offset(
                    x = (col + 1f) * sqSize - badgeRadius * 0.72f,
                    y = row * sqSize + badgeRadius * 0.72f
                )
                drawClassificationBadge(
                    classification = lastMoveClassification,
                    center = badgeCenter,
                    radius = badgeRadius,
                    textPaint = badgeTextPaint,
                    drawHalo = true
                )
            }

            // 10. Illegal Drag Glide-Back Animation
            glideBackSlide?.let { g ->
                val normPos = lerp(g.fromNorm, g.toNorm, glideBackProgress.value)
                drawPiece(
                    piece = g.piece,
                    topLeft = Offset(normPos.x * sqSize, normPos.y * sqSize),
                    squareSize = sqSize
                )
            }

            // 11. Active Dragged Piece Under Finger (1.20x lift, elevated shadow, upward thumb clearance)
            if (activeDragSq != null && curDrag != null) {
                val piece = position.pieceAt(activeDragSq)
                if (piece != null) {
                    val liftScale = 1f + (ChessDesignTokens.DRAG_LIFT_SCALE - 1f) * dragLiftProgress
                    val yLiftPx = sqSize * (0.5f + ChessDesignTokens.DRAG_THUMB_LIFT_FRACTION * dragLiftProgress)
                    drawPiece(
                        piece = piece,
                        topLeft = Offset(curDrag.x - sqSize * 0.5f, curDrag.y - yLiftPx),
                        squareSize = sqSize,
                        alpha = 0.96f,
                        scale = liftScale,
                        elevationFraction = dragLiftProgress
                    )
                }
            }
        }

        // Floating vertical Promotion Picker anchored cleanly to the promotion square
        if (pendingPromotion != null && onSelectPromotion != null && onDismissPromotion != null && boardWidthPx > 0) {
            val targetSq = pendingPromotion.second
            val (col, row) = squareToGrid(targetSq, isFlipped)
            val sqPx = boardWidthPx / 8f
            val pickerWidthPx = max(sqPx.toInt(), with(density) { 52.dp.roundToPx() })
            val itemHeightPx = pickerWidthPx
            val closeHeightPx = with(density) { 26.dp.roundToPx() }
            val totalHeightPx = itemHeightPx * 4 + closeHeightPx

            val anchorAtBottom = row >= 4
            val xPx = (col * sqPx + (sqPx - pickerWidthPx) / 2f)
                .toInt()
                .coerceIn(0, (boardWidthPx - pickerWidthPx).coerceAtLeast(0))
            val yPx = if (anchorAtBottom) {
                (((row + 1) * sqPx).toInt() - totalHeightPx).coerceAtLeast(0)
            } else {
                (row * sqPx).toInt().coerceIn(0, (boardWidthPx - totalHeightPx).coerceAtLeast(0))
            }

            val options = if (anchorAtBottom) {
                listOf(PieceType.KNIGHT, PieceType.BISHOP, PieceType.ROOK, PieceType.QUEEN)
            } else {
                listOf(PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT)
            }
            val itemDp = with(density) { pickerWidthPx.toDp() }

            Popup(
                alignment = Alignment.TopStart,
                offset = IntOffset(xPx, yPx),
                onDismissRequest = onDismissPromotion,
                properties = PopupProperties(focusable = true, dismissOnBackPress = true, dismissOnClickOutside = true)
            ) {
                Surface(
                    color = ChessDesignTokens.SurfaceElevated,
                    shape = ChessDesignTokens.CardShape,
                    shadowElevation = 10.dp,
                    modifier = Modifier
                        .width(itemDp)
                        .border(1.dp, ChessDesignTokens.BorderSubtle, ChessDesignTokens.CardShape)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (!anchorAtBottom) {
                            options.forEach { pieceType ->
                                PromotionPieceCell(
                                    color = position.sideToMove,
                                    pieceType = pieceType,
                                    size = itemDp,
                                    onSelect = {
                                        haptics.tap()
                                        onSelectPromotion(pieceType)
                                    }
                                )
                            }
                            PromotionCancelStrip(
                                width = itemDp,
                                onDismiss = onDismissPromotion
                            )
                        } else {
                            PromotionCancelStrip(
                                width = itemDp,
                                onDismiss = onDismissPromotion
                            )
                            options.forEach { pieceType ->
                                PromotionPieceCell(
                                    color = position.sideToMove,
                                    pieceType = pieceType,
                                    size = itemDp,
                                    onSelect = {
                                        haptics.tap()
                                        onSelectPromotion(pieceType)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PromotionPieceCell(
    color: PieceColor,
    pieceType: PieceType,
    size: androidx.compose.ui.unit.Dp,
    onSelect: () -> Unit
) {
    TactilePressBox(
        onClick = onSelect,
        pressedScale = 0.90f,
        shape = RoundedCornerShape(6.dp),
        modifier = Modifier
            .size(size)
            .padding(2.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawPiece(
                piece = Piece(color, pieceType),
                topLeft = Offset.Zero,
                squareSize = this.size.minDimension
            )
        }
    }
}

@Composable
private fun PromotionCancelStrip(
    width: androidx.compose.ui.unit.Dp,
    onDismiss: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .width(width)
            .background(ChessDesignTokens.SurfaceRecessed)
            .clickable(onClick = onDismiss)
            .padding(vertical = 4.dp)
    ) {
        Text(
            text = "×",
            color = ChessDesignTokens.TextSecondary,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp
        )
    }
}

@Composable
fun PromotionPickerDialog(
    color: PieceColor,
    onSelect: (PieceType) -> Unit,
    onDismiss: () -> Unit
) {
    val haptics = rememberChessHaptics()
    val options = listOf(PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ChessDesignTokens.SurfaceElevated,
        titleContentColor = ChessDesignTokens.TextPrimary,
        shape = ChessDesignTokens.CardShape,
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
                        color = ChessDesignTokens.SurfaceRecessed,
                        shape = ChessDesignTokens.ButtonShape,
                        modifier = Modifier
                            .size(58.dp)
                            .border(1.dp, ChessDesignTokens.BorderSubtle, ChessDesignTokens.ButtonShape)
                            .clickable {
                                haptics.tap()
                                onSelect(pieceType)
                            }
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(4.dp)
                        ) {
                            Canvas(modifier = Modifier.size(44.dp)) {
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

    drawLine(
        color = color,
        start = start,
        end = shaftEnd,
        strokeWidth = sqSize * strokeFraction,
        cap = StrokeCap.Round
    )
    drawPath(head, color = color)
}

private fun squareToGrid(sq: Int, isFlipped: Boolean): Pair<Int, Int> {
    val file = Square.fileOf(sq)
    val rank = Square.rankOf(sq)
    val col = if (isFlipped) 7 - file else file
    val row = if (isFlipped) rank else 7 - rank
    return col to row
}

private fun squareToGridOffset(sq: Int, isFlipped: Boolean): Offset {
    val (col, row) = squareToGrid(sq, isFlipped)
    return Offset(col.toFloat(), row.toFloat())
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
