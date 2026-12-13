package com.offlinechess.review.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.runtime.produceState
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
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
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
import com.offlinechess.review.ui.render.BoardTextureCache
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val BOARD_TEX_PX = 768
private const val BOARD_FRAME_PX = 24
private const val BOARD_FRAME_FRACTION = BOARD_FRAME_PX.toFloat() / (BOARD_TEX_PX + BOARD_FRAME_PX * 2)

private data class AnimatedPieceSlide(
    val squareNow: Int,
    val fromNorm: Offset,
    val toNorm: Offset,
    val piece: Piece,
    val isDragDrop: Boolean = false,
    val isKnightLeap: Boolean = false,
    val isCastleRook: Boolean = false,
    val isCapture: Boolean = false
)

private data class CapturedPieceKnockoff(
    val square: Int,
    val piece: Piece,
    val impulseDir: Offset,
    val spinSign: Float,
    val isFadeIn: Boolean
)

private data class LandingImpactEffect(
    val square: Int,
    val isHeavy: Boolean,
    val isCapture: Boolean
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
    pieceSet: PieceSet = PieceSet.DEFAULT,
    pendingPromotion: Pair<Int, Int>? = null,
    onSelectPromotion: ((PieceType) -> Unit)? = null,
    onDismissPromotion: (() -> Unit)? = null,
    onIllegalMove: (() -> Unit)? = null,
    hintSquare: Int? = null
) {
    val haptics = rememberChessHaptics()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    // Procedurally generated museum-grade board texture rendered off the main thread and cached
    val boardTexture by produceState<ImageBitmap?>(
        initialValue = BoardTextureCache.getCached(boardTheme, BOARD_TEX_PX, BOARD_FRAME_PX),
        key1 = boardTheme
    ) {
        val cached = BoardTextureCache.getCached(boardTheme, BOARD_TEX_PX, BOARD_FRAME_PX)
        if (cached != null) {
            value = cached
        } else {
            value = withContext(Dispatchers.Default) {
                BoardTextureCache.getOrRender(boardTheme, BOARD_TEX_PX, BOARD_FRAME_PX)
            }
        }
    }

    var boardWidthPx by remember { mutableStateOf(0) }
    var selectedSq by remember(position) { mutableStateOf<Int?>(null) }
    var dragFromSq by remember { mutableStateOf<Int?>(null) }
    var dragOffset by remember { mutableStateOf<Offset?>(null) }
    // Exponentially smoothed horizontal drag velocity for subtle pendulum banking tilt
    var dragVelX by remember { mutableStateOf(0f) }

    // Physics piece transition state (spring slide, parabolic knight leap, castling stagger,
    // capture impulse knock-off, landing squash-and-stretch + impact ripple, illegal elastic bounce)
    var prevPosition by remember { mutableStateOf(position) }
    var prevLastMove by remember { mutableStateOf(lastMove) }
    var pendingDragDropNorm by remember { mutableStateOf<Pair<Int, Offset>?>(null) }

    val slideProgress = remember { Animatable(1f) }
    var activeSlides by remember { mutableStateOf<List<AnimatedPieceSlide>>(emptyList()) }
    var activeCaptureKnockoff by remember { mutableStateOf<CapturedPieceKnockoff?>(null) }

    // Weighted landing settle & shockwave ripple
    val landingProgress = remember { Animatable(1f) }
    var activeLanding by remember { mutableStateOf<LandingImpactEffect?>(null) }

    // Micro tactile board recoil on heavy captures / checkmates
    val boardRecoilX = remember { Animatable(0f) }
    val boardRecoilY = remember { Animatable(0f) }

    // Illegal drag elastic glide-back
    val glideBackProgress = remember { Animatable(1f) }
    var glideBackSlide by remember { mutableStateOf<AnimatedPieceSlide?>(null) }

    // Smooth spring pickup elevation when dragging
    val dragLiftProgress by animateFloatAsState(
        targetValue = if (dragFromSq != null) 1f else 0f,
        animationSpec = spring(
            stiffness = 620f,
            dampingRatio = 0.78f
        )
    )

    // Smoothly damped banking angle following horizontal drag momentum
    val dragTiltDeg by animateFloatAsState(
        targetValue = if (dragFromSq != null) (-dragVelX * 0.24f).coerceIn(-11f, 11f) else 0f,
        animationSpec = spring(stiffness = 420f, dampingRatio = 0.72f)
    )

    // Subtle breathing glow when a King is in check (only runs animation clock when actually in check)
    val checkedKingSq = remember(position) {
        if (position.isInCheck()) position.kingSquare(position.sideToMove) else -1
    }
    val checkPulse: Float = if (checkedKingSq >= 0) {
        val infiniteTransition = rememberInfiniteTransition()
        val animated by infiniteTransition.animateFloat(
            initialValue = 0.78f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 820, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            )
        )
        animated
    } else {
        1.0f
    }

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
        var capKnock: CapturedPieceKnockoff? = null
        var landing: LandingImpactEffect? = null
        var travelDist = 1f
        var wasDragDrop = false
        var recoilVec = Offset.Zero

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
                val toNorm = squareToGridOffset(lastMove.to, isFlipped)
                wasDragDrop = dropHint != null && dropHint.first == lastMove.to
                val startNorm = if (wasDragDrop) dropHint!!.second else defaultFromNorm
                travelDist = hypot(toNorm.x - startNorm.x, toNorm.y - startNorm.y).coerceAtLeast(0.4f)

                val capturedDirect = prevPos.pieceAt(lastMove.to)
                val epSq = if (lastMove.isEnPassant) {
                    Square.of(Square.fileOf(lastMove.to), Square.rankOf(lastMove.from))
                } else -1
                val capturedEp = if (epSq >= 0) prevPos.pieceAt(epSq) else null
                val isCapture = capturedDirect != null || capturedEp != null
                val isCheck = position.isInCheck()

                val isKnight = movedPiece.type == PieceType.KNIGHT && !wasDragDrop
                slides += AnimatedPieceSlide(
                    squareNow = lastMove.to,
                    fromNorm = startNorm,
                    toNorm = toNorm,
                    piece = movedPiece,
                    isDragDrop = wasDragDrop,
                    isKnightLeap = isKnight,
                    isCapture = isCapture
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
                            piece = rook,
                            isCastleRook = true
                        )
                    }
                }

                // Compute incoming physical knock-off impulse vector for captured pieces
                val rawDx = toNorm.x - defaultFromNorm.x
                val rawDy = toNorm.y - defaultFromNorm.y
                val len = hypot(rawDx, rawDy).coerceAtLeast(0.01f)
                val impulseDir = Offset(rawDx / len, rawDy / len)
                val spinSign = if (rawDx >= 0f) 1f else -1f

                when {
                    capturedDirect != null -> {
                        capKnock = CapturedPieceKnockoff(lastMove.to, capturedDirect, impulseDir, spinSign, isFadeIn = false)
                    }
                    capturedEp != null -> {
                        capKnock = CapturedPieceKnockoff(epSq, capturedEp, impulseDir, spinSign, isFadeIn = false)
                    }
                }

                landing = LandingImpactEffect(
                    square = lastMove.to,
                    isHeavy = isCapture || isCheck || lastMove.promotion != null || isKnight,
                    isCapture = isCapture
                )
                if (isCapture || isCheck) {
                    recoilVec = impulseDir
                }

                if (isCheck) {
                    haptics.checkOrEnd()
                }
            }

            isBackwardMove && prevMv != null -> {
                val undonePiece = position.pieceAt(prevMv.from)!!
                val fromNorm = squareToGridOffset(prevMv.to, isFlipped)
                val toNorm = squareToGridOffset(prevMv.from, isFlipped)
                travelDist = hypot(toNorm.x - fromNorm.x, toNorm.y - fromNorm.y).coerceAtLeast(0.5f)
                slides += AnimatedPieceSlide(
                    squareNow = prevMv.from,
                    fromNorm = fromNorm,
                    toNorm = toNorm,
                    piece = undonePiece,
                    isKnightLeap = undonePiece.type == PieceType.KNIGHT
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
                            piece = rook,
                            isCastleRook = true
                        )
                    }
                }

                val restoredDirect = position.pieceAt(prevMv.to)
                val epSq = if (prevMv.isEnPassant) {
                    Square.of(Square.fileOf(prevMv.to), Square.rankOf(prevMv.from))
                } else -1
                val restoredEp = if (epSq >= 0) position.pieceAt(epSq) else null
                when {
                    restoredDirect != null -> {
                        capKnock = CapturedPieceKnockoff(prevMv.to, restoredDirect, Offset(0f, -1f), 1f, isFadeIn = true)
                    }
                    restoredEp != null -> {
                        capKnock = CapturedPieceKnockoff(epSq, restoredEp, Offset(0f, -1f), 1f, isFadeIn = true)
                    }
                }
            }
        }

        if (slides.isEmpty()) {
            activeSlides = emptyList()
            activeCaptureKnockoff = null
            activeLanding = null
            slideProgress.snapTo(1f)
            landingProgress.snapTo(1f)
        } else {
            activeSlides = slides
            activeCaptureKnockoff = capKnock
            activeLanding = null
            slideProgress.snapTo(0f)

            // Critically tuned spring physics: snappy drop settle for drags, weighty ballistic glide for slides
            val slideStiffness = when {
                wasDragDrop -> 920f
                slides.any { it.isKnightLeap } -> 360f
                slides.any { it.isCastleRook } -> 330f
                else -> (540f - (travelDist * 28f)).coerceIn(320f, 520f)
            }
            val slideDamping = when {
                wasDragDrop -> 0.86f
                slides.any { it.isKnightLeap } -> 0.88f
                else -> 0.90f
            }

            slideProgress.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    stiffness = slideStiffness,
                    dampingRatio = slideDamping,
                    visibilityThreshold = 0.002f
                )
            )
            activeSlides = emptyList()
            activeCaptureKnockoff = null

            // Trigger physical pedestal landing squash-and-stretch + surface shockwave ripple
            if (landing != null) {
                activeLanding = landing
                landingProgress.snapTo(0f)

                // Micro tactile board recoil impulse on captures/checks
                if (recoilVec != Offset.Zero) {
                    val kickPx = if (landing.isCapture) 2.2f else 1.4f
                    scope.launch {
                        boardRecoilX.snapTo(recoilVec.x * kickPx)
                        boardRecoilX.animateTo(0f, spring(stiffness = 780f, dampingRatio = 0.42f))
                    }
                    scope.launch {
                        boardRecoilY.snapTo(recoilVec.y * kickPx)
                        boardRecoilY.animateTo(0f, spring(stiffness = 780f, dampingRatio = 0.42f))
                    }
                }

                landingProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = if (landing.isHeavy) 240 else 175,
                        easing = LinearEasing
                    )
                )
                activeLanding = null
            }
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
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
    }
    val badgeTextPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
        }
    }

    val containerShape = if (boardTheme.hasFrame) RoundedCornerShape(7.dp) else ChessDesignTokens.BoardContainerShape
    val borderStrokeColor = if (boardTheme.hasFrame) {
        Color(boardTheme.frameInlayArgb).copy(alpha = 0.28f)
    } else {
        ChessDesignTokens.BorderSubtle
    }

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .graphicsLayer {
                translationX = boardRecoilX.value
                translationY = boardRecoilY.value
            }
            .shadow(if (boardTheme.hasFrame) 10.dp else 4.dp, containerShape, clip = false)
            .clip(containerShape)
            .border(1.dp, borderStrokeColor, containerShape)
            .background(Color(if (boardTheme.hasFrame) boardTheme.frameOuterArgb else boardTheme.darkSquareArgb))
            .onSizeChanged { boardWidthPx = it.width }
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(position, isFlipped, boardTheme) {
                    detectTapGestures { offset ->
                        val framePx = if (boardTheme.hasFrame) size.width * BOARD_FRAME_FRACTION else 0f
                        val innerPx = size.width - framePx * 2f
                        val sqSize = innerPx / 8f
                        val boardLocal = Offset(offset.x - framePx, offset.y - framePx)
                        val sq = offsetToSquare(boardLocal, sqSize, isFlipped) ?: return@detectTapGestures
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
                .pointerInput(position, isFlipped, boardTheme) {
                    detectDragGestures(
                        onDragStart = { startOffset ->
                            val framePx = if (boardTheme.hasFrame) size.width * BOARD_FRAME_FRACTION else 0f
                            val innerPx = size.width - framePx * 2f
                            val sqSize = innerPx / 8f
                            val boardLocal = Offset(startOffset.x - framePx, startOffset.y - framePx)
                            val sq = offsetToSquare(boardLocal, sqSize, isFlipped)
                            val piece = sq?.let { position.pieceAt(it) }
                            if (sq != null && piece != null && piece.color == position.sideToMove) {
                                haptics.tap()
                                glideBackSlide = null
                                dragFromSq = sq
                                selectedSq = sq
                                dragOffset = boardLocal
                                dragVelX = 0f
                            }
                        },
                        onDrag = { change, dragAmount ->
                            if (dragFromSq != null) {
                                change.consume()
                                val framePx = if (boardTheme.hasFrame) size.width * BOARD_FRAME_FRACTION else 0f
                                dragOffset = Offset(change.position.x - framePx, change.position.y - framePx)
                                // Smooth pendulum velocity tracking for physical banking tilt
                                dragVelX = dragVelX * 0.58f + dragAmount.x * 0.42f
                            }
                        },
                        onDragEnd = {
                            val from = dragFromSq
                            val dropPos = dragOffset
                            if (from != null && dropPos != null) {
                                val framePx = if (boardTheme.hasFrame) size.width * BOARD_FRAME_FRACTION else 0f
                                val innerPx = size.width - framePx * 2f
                                val sqSize = innerPx / 8f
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
                                                    animationSpec = spring(
                                                        stiffness = 620f,
                                                        dampingRatio = 0.72f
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
                            dragVelX = 0f
                            selectedSq = null
                        },
                        onDragCancel = {
                            dragFromSq = null
                            dragOffset = null
                            dragVelX = 0f
                        }
                    )
                }
        ) {
            val framePx = if (boardTheme.hasFrame) size.width * BOARD_FRAME_FRACTION else 0f
            val innerSize = size.width - framePx * 2f
            val sqSize = innerSize / 8f
            val lightColor = Color(boardTheme.lightSquareArgb)
            val darkColor = Color(boardTheme.darkSquareArgb)
            val highlightColor = Color(boardTheme.highlightArgb)
            val selectedColor = Color(boardTheme.selectedArgb)
            val impactColor = Color(boardTheme.impactArgb)

            val curDrag = dragOffset
            val activeDragSq = dragFromSq
            val hoveredSq = if (activeDragSq != null && curDrag != null) {
                offsetToSquare(curDrag, sqSize, isFlipped)
            } else null

            // 1. Procedural Luxury Board Surface + Frame Texture (instant fallback while async caching finishes)
            val tex = boardTexture
            if (tex != null) {
                drawImage(
                    image = tex,
                    dstOffset = IntOffset.Zero,
                    dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                    filterQuality = FilterQuality.High
                )
            } else {
                for (rank in 0..7) {
                    for (file in 0..7) {
                        val sq = Square.of(file, rank)
                        val (col, row) = squareToGrid(sq, isFlipped)
                        val topLeft = Offset(framePx + col * sqSize, framePx + row * sqSize)
                        val isLight = ((file + rank) and 1) == 1
                        drawRect(
                            color = if (isLight) lightColor else darkColor,
                            topLeft = topLeft,
                            size = Size(sqSize, sqSize)
                        )
                    }
                }
            }

            // 1b. Last Move, Selected Square, and Breathing King-in-Check Highlights
            for (rank in 0..7) {
                for (file in 0..7) {
                    val sq = Square.of(file, rank)
                    val (col, row) = squareToGrid(sq, isFlipped)
                    val topLeft = Offset(framePx + col * sqSize, framePx + row * sqSize)

                    if (lastMove != null && (sq == lastMove.from || sq == lastMove.to)) {
                        drawRect(
                            color = highlightColor.copy(alpha = if (boardTheme.hasFrame) 0.42f else 0.50f),
                            topLeft = topLeft,
                            size = Size(sqSize, sqSize)
                        )
                        // Subtle inner luminous edge on destination square for polished luxury feedback
                        if (sq == lastMove.to) {
                            drawRect(
                                color = highlightColor.copy(alpha = 0.55f),
                                topLeft = topLeft + Offset(1f, 1f),
                                size = Size(sqSize - 2f, sqSize - 2f),
                                style = Stroke(width = sqSize * 0.032f)
                            )
                        }
                    }
                    if (sq == selectedSq || sq == dragFromSq) {
                        drawRect(
                            color = selectedColor.copy(alpha = 0.56f),
                            topLeft = topLeft,
                            size = Size(sqSize, sqSize)
                        )
                    }
                    if (sq == hintSquare) {
                        drawRect(
                            color = ChessDesignTokens.AccentGold.copy(alpha = 0.34f),
                            topLeft = topLeft,
                            size = Size(sqSize, sqSize)
                        )
                        drawRect(
                            color = ChessDesignTokens.AccentGoldHighlight.copy(alpha = 0.92f),
                            topLeft = topLeft + Offset(sqSize * 0.04f, sqSize * 0.04f),
                            size = Size(sqSize * 0.92f, sqSize * 0.92f),
                            style = Stroke(width = sqSize * 0.07f)
                        )
                    }
                    if (sq == checkedKingSq) {
                        val center = Offset(topLeft.x + sqSize / 2f, topLeft.y + sqSize / 2f)
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    ChessDesignTokens.KingCheckGlow.copy(alpha = 0.92f * checkPulse),
                                    ChessDesignTokens.KingCheckGlow.copy(alpha = 0.48f * checkPulse),
                                    ChessDesignTokens.KingCheckGlow.copy(alpha = 0.0f)
                                ),
                                center = center,
                                radius = sqSize * 0.62f
                            ),
                            radius = sqSize * 0.62f,
                            center = center
                        )
                    }
                }
            }

            // 2. Drag Hovered Square Target Reticle & Soft Halo
            if (hoveredSq != null) {
                val (hCol, hRow) = squareToGrid(hoveredSq, isFlipped)
                val hTopLeft = Offset(framePx + hCol * sqSize, framePx + hRow * sqSize)
                val haloCenter = Offset(hTopLeft.x + sqSize * 0.5f, hTopLeft.y + sqSize * 0.5f)
                val isLegalHover = hoveredSq in activeTargets
                val haloTint = if (isLegalHover) Color(boardTheme.highlightArgb) else Color.White

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            haloTint.copy(alpha = if (isLegalHover) 0.34f else 0.22f),
                            haloTint.copy(alpha = 0.0f)
                        ),
                        center = haloCenter,
                        radius = sqSize * 0.66f
                    ),
                    radius = sqSize * 0.66f,
                    center = haloCenter
                )
                drawRect(
                    color = haloTint.copy(alpha = if (isLegalHover) 0.72f else 0.38f),
                    topLeft = hTopLeft + Offset(sqSize * 0.03f, sqSize * 0.03f),
                    size = Size(sqSize * 0.94f, sqSize * 0.94f),
                    style = Stroke(width = sqSize * 0.048f)
                )
            }

            // 3. Integrated Corner Rank & File Coordinates (legible over both flat & textured boards)
            labelPaint.textSize = sqSize * 0.185f
            for (row in 0..7) {
                val rankChar = if (isFlipped) ('1'.code + row).toChar() else ('8'.code - row).toChar()
                val sq = offsetToSquare(Offset(sqSize * 0.5f, (row + 0.5f) * sqSize), sqSize, isFlipped)!!
                val isLight = ((Square.fileOf(sq) + Square.rankOf(sq)) and 1) == 1
                val baseInk = if (isLight) darkColor else lightColor
                val rx = framePx + sqSize * 0.075f
                val ry = framePx + row * sqSize + sqSize * 0.22f
                drawIntoCanvas { canvas ->
                    if (boardTheme.hasFrame) {
                        labelPaint.color = (if (isLight) Color.White else Color.Black).copy(alpha = 0.32f).toArgb()
                        canvas.nativeCanvas.drawText(rankChar.toString(), rx + 0.8f, ry + 0.8f, labelPaint)
                    }
                    labelPaint.color = baseInk.copy(alpha = 0.90f).toArgb()
                    canvas.nativeCanvas.drawText(rankChar.toString(), rx, ry, labelPaint)
                }
            }
            for (col in 0..7) {
                val fileChar = if (isFlipped) ('h'.code - col).toChar() else ('a'.code + col).toChar()
                val sq = offsetToSquare(Offset((col + 0.5f) * sqSize, 7.5f * sqSize), sqSize, isFlipped)!!
                val isLight = ((Square.fileOf(sq) + Square.rankOf(sq)) and 1) == 1
                val baseInk = if (isLight) darkColor else lightColor
                val fx = framePx + (col + 1) * sqSize - sqSize * 0.185f
                val fy = framePx + 8f * sqSize - sqSize * 0.08f
                drawIntoCanvas { canvas ->
                    if (boardTheme.hasFrame) {
                        labelPaint.color = (if (isLight) Color.White else Color.Black).copy(alpha = 0.32f).toArgb()
                        canvas.nativeCanvas.drawText(fileChar.toString(), fx + 0.8f, fy + 0.8f, labelPaint)
                    }
                    labelPaint.color = baseInk.copy(alpha = 0.90f).toArgb()
                    canvas.nativeCanvas.drawText(fileChar.toString(), fx, fy, labelPaint)
                }
            }

            // 4. Landing Impact Surface Shockwave Ripple & Tactile Dust Motes
            val landing = activeLanding
            if (landing != null && landingProgress.value < 1f) {
                val lt = landingProgress.value.coerceIn(0f, 1f)
                val (lCol, lRow) = squareToGrid(landing.square, isFlipped)
                val impactCenter = Offset(
                    framePx + (lCol + 0.5f) * sqSize,
                    framePx + (lRow + 0.86f) * sqSize
                )
                val eased = 1f - (1f - lt) * (1f - lt)
                val ringRadius = sqSize * (0.20f + (if (landing.isHeavy) 0.44f else 0.30f) * eased)
                val ringAlpha = (1f - lt) * (if (landing.isHeavy) 0.48f else 0.28f)
                drawOval(
                    color = impactColor.copy(alpha = ringAlpha.coerceIn(0f, 1f)),
                    topLeft = Offset(impactCenter.x - ringRadius, impactCenter.y - ringRadius * 0.34f),
                    size = Size(ringRadius * 2f, ringRadius * 0.68f),
                    style = Stroke(width = sqSize * (0.048f * (1f - lt * 0.65f)))
                )

                // On heavy captures, radiate delicate tactile impact motes around contact point
                if (landing.isCapture) {
                    val burstCenter = Offset(
                        framePx + (lCol + 0.5f) * sqSize,
                        framePx + (lRow + 0.54f) * sqSize
                    )
                    val moteAlpha = ((1f - lt) * 0.72f).coerceIn(0f, 1f)
                    for (i in 0 until 8) {
                        val angle = (i * (PI / 4.0) + 0.35).toFloat()
                        val speed = if (i % 2 == 0) 0.52f else 0.36f
                        val dist = sqSize * (0.14f + speed * eased)
                        val px = burstCenter.x + cos(angle) * dist
                        val py = burstCenter.y + sin(angle) * dist * 0.78f + sqSize * 0.14f * lt * lt
                        val moteR = sqSize * (0.036f * (1f - lt * 0.7f))
                        drawCircle(
                            color = impactColor.copy(alpha = moteAlpha),
                            radius = moteR.coerceAtLeast(0.5f),
                            center = Offset(px, py)
                        )
                    }
                }
            }

            // 5. Captured Piece Physical Knock-Off / Undo Restore Micro-Animation
            val capKnock = activeCaptureKnockoff
            if (capKnock != null && slideProgress.value < 1f) {
                val (cCol, cRow) = squareToGrid(capKnock.square, isFlipped)
                val t = slideProgress.value.coerceIn(0f, 1f)
                if (capKnock.isFadeIn) {
                    // Undo: captured piece materializes smoothly back onto its square
                    val capScale = 0.72f + 0.28f * t
                    drawPiece(
                        piece = capKnock.piece,
                        topLeft = Offset(framePx + cCol * sqSize, framePx + cRow * sqSize),
                        squareSize = sqSize,
                        alpha = t,
                        scale = capScale,
                        pieceSet = pieceSet
                    )
                } else {
                    // Forward capture: waits until attacker strikes (~0.38), then gets physically knocked away!
                    val impactPhase = ((t - 0.32f) / 0.68f).coerceIn(0f, 1f)
                    val knockOffset = Offset(
                        x = capKnock.impulseDir.x * sqSize * 0.42f * impactPhase,
                        y = capKnock.impulseDir.y * sqSize * 0.34f * impactPhase
                    )
                    val popArc = sin(PI.toFloat() * impactPhase) * sqSize * 0.22f
                    val capAlpha = (1f - impactPhase * impactPhase).coerceIn(0f, 1f)
                    val capScale = (1f - 0.42f * impactPhase).coerceIn(0.4f, 1f)
                    val capRot = capKnock.spinSign * 32f * impactPhase
                    drawPiece(
                        piece = capKnock.piece,
                        topLeft = Offset(
                            framePx + cCol * sqSize + knockOffset.x,
                            framePx + cRow * sqSize + knockOffset.y
                        ),
                        squareSize = sqSize,
                        alpha = capAlpha,
                        scale = capScale,
                        elevationFraction = impactPhase * 0.8f,
                        pieceSet = pieceSet,
                        rotationDeg = capRot,
                        verticalLiftPx = popArc
                    )
                }
            }

            // 6. Static Seated Pieces (applying weighted landing squash-and-stretch to the just-landed square!)
            val animatedSquares = buildSet {
                activeSlides.forEach { add(it.squareNow) }
                glideBackSlide?.let { add(it.squareNow) }
                if (capKnock != null && capKnock.isFadeIn && slideProgress.value < 1f) {
                    add(capKnock.square)
                }
            }
            for (sq in 0..63) {
                if (sq == dragFromSq || sq in animatedSquares) continue
                val piece = position.pieceAt(sq) ?: continue
                val (col, row) = squareToGrid(sq, isFlipped)

                // Weighted pedestal squash-and-stretch on the just-landed piece
                var sx = 1f
                var sy = 1f
                if (landing != null && landing.square == sq && landingProgress.value < 1f) {
                    val lt = landingProgress.value.coerceIn(0f, 1f)
                    val amp = if (landing.isHeavy) 0.085f else 0.052f
                    // Damped harmonic bounce: quick compression -> tiny elastic rebound -> settle
                    val wave = sin(lt * PI.toFloat() * 1.65f) * exp(-lt * 4.2f)
                    sx = 1f + amp * wave
                    sy = 1f - amp * 0.85f * wave
                }

                drawPiece(
                    piece = piece,
                    topLeft = Offset(framePx + col * sqSize, framePx + row * sqSize),
                    squareSize = sqSize,
                    pieceSet = pieceSet,
                    scaleX = sx,
                    scaleY = sy
                )
            }

            // 7. Animated Physics Sliding & Parabolic Leaping Pieces
            if (activeSlides.isNotEmpty()) {
                val rawT = slideProgress.value
                for (slide in activeSlides) {
                    // Castling rook follows the King with a crisp staggered spring phase
                    val t = if (slide.isCastleRook) {
                        ((rawT - 0.14f) / 0.86f).coerceIn(0f, 1.08f)
                    } else {
                        rawT
                    }
                    val clampedT = t.coerceIn(0f, 1f)
                    val normPos = lerp(slide.fromNorm, slide.toNorm, t)
                    val arcSin = sin(PI.toFloat() * clampedT)

                    // Height, elevation shadow detachment, scale swell & subtle motion tilt
                    val liftPx: Float
                    val elevation: Float
                    val flightScale: Float
                    val tiltDeg: Float

                    when {
                        slide.isDragDrop -> {
                            // Dropping vertically from user's lifted finger down onto the board
                            val remain = (1f - clampedT)
                            liftPx = sqSize * 0.14f * remain * remain
                            elevation = remain * 0.95f
                            flightScale = 1f + (ChessDesignTokens.DRAG_LIFT_SCALE - 1f) * remain
                            tiltDeg = 0f
                        }
                        slide.isKnightLeap -> {
                            // High ballistic vault arc over intervening pieces
                            liftPx = sqSize * 0.34f * arcSin
                            elevation = 0.95f * arcSin
                            flightScale = 1f + 0.12f * arcSin
                            val dirSign = if (slide.toNorm.x >= slide.fromNorm.x) 1f else -1f
                            tiltDeg = dirSign * 7.5f * sin(PI.toFloat() * clampedT * 2f) * 0.55f
                        }
                        slide.isCastleRook -> {
                            // Crisp rook hop over the King
                            liftPx = sqSize * 0.24f * arcSin
                            elevation = 0.70f * arcSin
                            flightScale = 1f + 0.08f * arcSin
                            tiltDeg = 0f
                        }
                        else -> {
                            // Sleek low weighted glide with subtle lift & gentle travel lean
                            liftPx = sqSize * 0.13f * arcSin
                            elevation = 0.42f * arcSin
                            flightScale = 1f + 0.055f * arcSin
                            val dx = (slide.toNorm.x - slide.fromNorm.x).coerceIn(-3f, 3f)
                            tiltDeg = (dx * 1.4f) * arcSin
                        }
                    }

                    drawPiece(
                        piece = slide.piece,
                        topLeft = Offset(framePx + normPos.x * sqSize, framePx + normPos.y * sqSize),
                        squareSize = sqSize,
                        scale = flightScale,
                        elevationFraction = elevation,
                        pieceSet = pieceSet,
                        rotationDeg = tiltDeg,
                        verticalLiftPx = liftPx
                    )
                }
            }

            // 8. Refined Legal Move Hints (high-contrast on BOTH bright marble & dark obsidian!)
            for (targetSq in activeTargets) {
                val (col, row) = squareToGrid(targetSq, isFlipped)
                val center = Offset(framePx + (col + 0.5f) * sqSize, framePx + (row + 0.5f) * sqSize)
                val isLightSq = ((Square.fileOf(targetSq) + Square.rankOf(targetSq)) and 1) == 1
                val dotCore = if (isLightSq) Color.Black.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.26f)
                val dotRim = if (isLightSq) Color.White.copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.28f)

                if (position.pieceAt(targetSq) != null) {
                    // Hollow capture target ring with subtle contrasting rim
                    drawCircle(
                        color = dotRim,
                        radius = sqSize * 0.435f,
                        center = center,
                        style = Stroke(width = sqSize * 0.115f)
                    )
                    drawCircle(
                        color = dotCore,
                        radius = sqSize * 0.435f,
                        center = center,
                        style = Stroke(width = sqSize * 0.078f)
                    )
                } else {
                    drawCircle(
                        color = dotRim,
                        radius = sqSize * 0.155f,
                        center = center
                    )
                    drawCircle(
                        color = dotCore,
                        radius = sqSize * 0.135f,
                        center = center
                    )
                }
            }

            // 9. Real-Time Stockfish PV Arrows (with soft drop shadow over textured boards)
            if (showBestMoveArrow) {
                secondMovePair?.takeIf { it != bestMovePair }?.let { (from, to) ->
                    drawBoardArrow(
                        fromSq = from,
                        toSq = to,
                        framePx = framePx,
                        sqSize = sqSize,
                        isFlipped = isFlipped,
                        color = Color(0xFF5C8BB0).copy(alpha = 0.56f),
                        strokeFraction = 0.125f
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
                        ChessDesignTokens.AccentGreen.copy(alpha = 0.90f)
                    } else {
                        Color(0xFFF2B63D).copy(alpha = 0.88f)
                    }
                    drawBoardArrow(
                        fromSq = from,
                        toSq = to,
                        framePx = framePx,
                        sqSize = sqSize,
                        isFlipped = isFlipped,
                        color = arrowColor,
                        strokeFraction = 0.165f
                    )
                }
            }

            // 10. Classification Badge on Top-Right Corner of Destination Square
            if (lastMove != null && lastMoveClassification != null && slideProgress.value >= 0.72f) {
                val (col, row) = squareToGrid(lastMove.to, isFlipped)
                val badgeRadius = sqSize * 0.21f
                val badgeCenter = Offset(
                    x = framePx + (col + 1f) * sqSize - badgeRadius * 0.72f,
                    y = framePx + row * sqSize + badgeRadius * 0.72f
                )
                drawClassificationBadge(
                    classification = lastMoveClassification,
                    center = badgeCenter,
                    radius = badgeRadius,
                    textPaint = badgeTextPaint,
                    drawHalo = true
                )
            }

            // 11. Illegal Drag Elastic Glide-Back Animation (with subtle rejection wobble)
            glideBackSlide?.let { g ->
                val gt = glideBackProgress.value
                val normPos = lerp(g.fromNorm, g.toNorm, gt)
                val wobble = sin(gt * PI.toFloat() * 3.5f) * exp(-gt * 4.5f) * 8f
                val lift = (1f - gt.coerceIn(0f, 1f)) * 0.6f
                drawPiece(
                    piece = g.piece,
                    topLeft = Offset(framePx + normPos.x * sqSize, framePx + normPos.y * sqSize),
                    squareSize = sqSize,
                    elevationFraction = lift,
                    pieceSet = pieceSet,
                    rotationDeg = wobble,
                    verticalLiftPx = sqSize * 0.10f * lift
                )
            }

            // 12. Active Dragged Piece Under Finger (spring lift, dynamic banking tilt, detached shadow)
            if (activeDragSq != null && curDrag != null) {
                val piece = position.pieceAt(activeDragSq)
                if (piece != null) {
                    val liftScale = 1f + (ChessDesignTokens.DRAG_LIFT_SCALE - 1f) * dragLiftProgress
                    val thumbLiftPx = sqSize * ChessDesignTokens.DRAG_THUMB_LIFT_FRACTION * dragLiftProgress
                    drawPiece(
                        piece = piece,
                        topLeft = Offset(framePx + curDrag.x - sqSize * 0.5f, framePx + curDrag.y - sqSize * 0.5f),
                        squareSize = sqSize,
                        alpha = 0.98f,
                        scale = liftScale,
                        elevationFraction = dragLiftProgress * 1.15f,
                        pieceSet = pieceSet,
                        rotationDeg = dragTiltDeg,
                        verticalLiftPx = thumbLiftPx
                    )
                }
            }
        }

        // Floating vertical Promotion Picker anchored cleanly to the promotion square
        if (pendingPromotion != null && onSelectPromotion != null && onDismissPromotion != null && boardWidthPx > 0) {
            val targetSq = pendingPromotion.second
            val (col, row) = squareToGrid(targetSq, isFlipped)
            val framePx = if (boardTheme.hasFrame) boardWidthPx * BOARD_FRAME_FRACTION else 0f
            val innerPx = boardWidthPx - framePx * 2f
            val sqPx = innerPx / 8f
            val pickerWidthPx = max(sqPx.toInt(), with(density) { 52.dp.roundToPx() })
            val itemHeightPx = pickerWidthPx
            val closeHeightPx = with(density) { 26.dp.roundToPx() }
            val totalHeightPx = itemHeightPx * 4 + closeHeightPx

            val anchorAtBottom = row >= 4
            val xPx = (framePx + col * sqPx + (sqPx - pickerWidthPx) / 2f)
                .toInt()
                .coerceIn(0, (boardWidthPx - pickerWidthPx).coerceAtLeast(0))
            val yPx = if (anchorAtBottom) {
                ((framePx + (row + 1) * sqPx).toInt() - totalHeightPx).coerceAtLeast(0)
            } else {
                (framePx + row * sqPx).toInt().coerceIn(0, (boardWidthPx - totalHeightPx).coerceAtLeast(0))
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
                    shadowElevation = 12.dp,
                    modifier = Modifier
                        .width(itemDp)
                        .border(1.dp, ChessDesignTokens.AccentGold.copy(alpha = 0.45f), ChessDesignTokens.CardShape)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (!anchorAtBottom) {
                            options.forEach { pieceType ->
                                PromotionPieceCell(
                                    color = position.sideToMove,
                                    pieceType = pieceType,
                                    pieceSet = pieceSet,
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
                                    pieceSet = pieceSet,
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
    pieceSet: PieceSet,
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
                squareSize = this.size.minDimension,
                pieceSet = pieceSet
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
    pieceSet: PieceSet = PieceSet.DEFAULT,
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
                                    piece = Piece(color, pieceType),
                                    topLeft = Offset.Zero,
                                    squareSize = size.minDimension,
                                    pieceSet = pieceSet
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
    framePx: Float,
    sqSize: Float,
    isFlipped: Boolean,
    color: Color,
    strokeFraction: Float
) {
    val (fc, fr) = squareToGrid(fromSq, isFlipped)
    val (tc, tr) = squareToGrid(toSq, isFlipped)
    val start = Offset(framePx + (fc + 0.5f) * sqSize, framePx + (fr + 0.5f) * sqSize)
    val end = Offset(framePx + (tc + 0.5f) * sqSize, framePx + (tr + 0.5f) * sqSize)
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

    val shadowShift = Offset(sqSize * 0.025f, sqSize * 0.035f)
    val shadowColor = Color.Black.copy(alpha = color.alpha * 0.34f)
    val headShadow = Path().apply {
        moveTo(end.x + shadowShift.x, end.y + shadowShift.y)
        lineTo(leftWing.x + shadowShift.x, leftWing.y + shadowShift.y)
        lineTo(rightWing.x + shadowShift.x, rightWing.y + shadowShift.y)
        close()
    }
    drawLine(
        color = shadowColor,
        start = start + shadowShift,
        end = shaftEnd + shadowShift,
        strokeWidth = sqSize * strokeFraction,
        cap = StrokeCap.Round
    )
    drawPath(headShadow, color = shadowColor)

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
