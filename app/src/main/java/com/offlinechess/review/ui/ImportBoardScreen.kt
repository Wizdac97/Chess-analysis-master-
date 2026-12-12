package com.offlinechess.review.ui

import android.graphics.Paint
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.offlinechess.review.chess.Piece
import com.offlinechess.review.chess.PieceColor
import com.offlinechess.review.chess.PieceType
import com.offlinechess.review.ui.ChessPieceRenderer.drawPiece
import com.offlinechess.review.vision.BoardCropRegion
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private enum class CropDragMode {
    NONE,
    MOVE,
    TOP_LEFT,
    TOP_RIGHT,
    BOTTOM_LEFT,
    BOTTOM_RIGHT
}

@Composable
fun ImportBoardScreen(
    session: BoardScanSession,
    onUpdateCrop: (BoardCropRegion) -> Unit,
    onResetCrop: () -> Unit,
    onScanBoard: () -> Unit,
    onBackToCrop: () -> Unit,
    onCancel: () -> Unit,
    onSelectEditTool: (BoardEditTool) -> Unit,
    onSquareTapped: (row: Int, col: Int) -> Unit,
    onToggleOrientation: () -> Unit,
    onToggleSideToMove: () -> Unit,
    onToggleCastling: (CastlingFlag) -> Unit,
    onAnalyzePosition: (saveToLibrary: Boolean, customTitle: String) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ChessDesignTokens.BgApp)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        when (session.step) {
            BoardScanStep.CROPPING -> {
                CropBoardStep(
                    session = session,
                    onUpdateCrop = onUpdateCrop,
                    onResetCrop = onResetCrop,
                    onScanBoard = onScanBoard,
                    onCancel = onCancel
                )
            }
            BoardScanStep.VERIFYING -> {
                VerifyPositionStep(
                    session = session,
                    onBackToCrop = onBackToCrop,
                    onSelectEditTool = onSelectEditTool,
                    onSquareTapped = onSquareTapped,
                    onToggleOrientation = onToggleOrientation,
                    onToggleSideToMove = onToggleSideToMove,
                    onToggleCastling = onToggleCastling,
                    onAnalyzePosition = onAnalyzePosition
                )
            }
        }
    }
}

@Composable
private fun ScanHeaderBar(
    title: String,
    badgeText: String,
    badgeHighlighted: Boolean,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ChessDesignTokens.BgApp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .padding(horizontal = 8.dp)
        ) {
            TactilePressBox(
                onClick = onBack,
                shape = CircleShape,
                modifier = Modifier.size(40.dp)
            ) {
                Canvas(modifier = Modifier.size(20.dp)) {
                    val w = size.width
                    val h = size.height
                    val sw = size.minDimension * 0.11f
                    val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    drawLine(ChessDesignTokens.SecondaryButtonText, Offset(w * 0.80f, h * 0.50f), Offset(w * 0.20f, h * 0.50f), sw, StrokeCap.Round)
                    val head = Path().apply {
                        moveTo(w * 0.48f, h * 0.22f)
                        lineTo(w * 0.18f, h * 0.50f)
                        lineTo(w * 0.48f, h * 0.78f)
                    }
                    drawPath(head, color = ChessDesignTokens.SecondaryButtonText, style = stroke)
                }
            }

            Text(
                text = title,
                color = ChessDesignTokens.TextPrimary,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 17.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Surface(
                color = if (badgeHighlighted) ChessDesignTokens.AccentGreen.copy(alpha = 0.22f) else ChessDesignTokens.SurfaceElevated,
                shape = ChessDesignTokens.ChipShape,
                modifier = Modifier.border(
                    1.dp,
                    if (badgeHighlighted) ChessDesignTokens.AccentGreen else ChessDesignTokens.BorderSubtle,
                    ChessDesignTokens.ChipShape
                )
            ) {
                Text(
                    text = badgeText,
                    color = if (badgeHighlighted) ChessDesignTokens.AccentGreenHighlight else ChessDesignTokens.TextSecondary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.5.sp,
                    style = ChessDesignTokens.TabularStyle,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
        Divider(color = ChessDesignTokens.BorderSubtle.copy(alpha = 0.65f), thickness = 1.dp)
    }
}

@Composable
private fun CropBoardStep(
    session: BoardScanSession,
    onUpdateCrop: (BoardCropRegion) -> Unit,
    onResetCrop: () -> Unit,
    onScanBoard: () -> Unit,
    onCancel: () -> Unit
) {
    val density = LocalDensity.current
    val currentCrop by rememberUpdatedState(session.cropRegion)
    val autoDetected = session.autoDetectedRegion != null && session.detectionConfidence >= 0.45f

    Column(modifier = Modifier.fillMaxSize()) {
        ScanHeaderBar(
            title = "Align 8×8 Board",
            badgeText = if (autoDetected) "Auto" else "Manual",
            badgeHighlighted = autoDetected,
            onBack = onCancel
        )

        BoxWithConstraints(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            val maxWPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
            val maxHPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
            val imgW = session.pixelImage.width.toFloat()
            val imgH = session.pixelImage.height.toFloat()
            val imgAspect = imgW / imgH
            val boxAspect = maxWPx / maxHPx

            val dispW = if (imgAspect > boxAspect) maxWPx else maxHPx * imgAspect
            val dispH = if (imgAspect > boxAspect) maxWPx / imgAspect else maxHPx
            val scaleToDisp = dispW / imgW
            val handleHitRadiusPx = with(density) { 28.dp.toPx() }
            val minSideImg = min(imgW, imgH).toInt().coerceAtLeast(64).let { min(it, 96) }

            Box(
                modifier = Modifier
                    .size(with(density) { dispW.toDp() }, with(density) { dispH.toDp() })
                    .clip(ChessDesignTokens.BoardContainerShape)
                    .border(1.dp, ChessDesignTokens.BorderSubtle, ChessDesignTokens.BoardContainerShape)
            ) {
                Image(
                    bitmap = session.sourceBitmap,
                    contentDescription = "Chessboard screenshot",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )

                var activeMode by remember { mutableStateOf(CropDragMode.NONE) }
                var startCrop by remember { mutableStateOf(session.cropRegion) }
                var dragAccum by remember { mutableStateOf(Offset.Zero) }
                val latestScaleToDisp by rememberUpdatedState(scaleToDisp)
                val latestOnUpdateCrop by rememberUpdatedState(onUpdateCrop)

                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(session.pixelImage, scaleToDisp) {
                            detectDragGestures(
                                onDragStart = { startOffset ->
                                    val c = currentCrop
                                    val scale = latestScaleToDisp.coerceAtLeast(1e-4f)
                                    startCrop = c
                                    dragAccum = Offset.Zero
                                    val l = c.leftPx * scale
                                    val t = c.topPx * scale
                                    val r = (c.leftPx + c.sidePx) * scale
                                    val b = (c.topPx + c.sidePx) * scale

                                    activeMode = when {
                                        hypotDist(startOffset, Offset(l, t)) <= handleHitRadiusPx -> CropDragMode.TOP_LEFT
                                        hypotDist(startOffset, Offset(r, t)) <= handleHitRadiusPx -> CropDragMode.TOP_RIGHT
                                        hypotDist(startOffset, Offset(l, b)) <= handleHitRadiusPx -> CropDragMode.BOTTOM_LEFT
                                        hypotDist(startOffset, Offset(r, b)) <= handleHitRadiusPx -> CropDragMode.BOTTOM_RIGHT
                                        startOffset.x in l..r && startOffset.y in t..b -> CropDragMode.MOVE
                                        else -> CropDragMode.NONE
                                    }
                                },
                                onDrag = { change, dragAmount ->
                                    if (activeMode == CropDragMode.NONE) return@detectDragGestures
                                    change.consume()
                                    dragAccum += dragAmount
                                    val scale = latestScaleToDisp.coerceAtLeast(1e-4f)
                                    val dxImg = (dragAccum.x / scale).roundToInt()
                                    val dyImg = (dragAccum.y / scale).roundToInt()
                                    val sc = startCrop
                                    val maxDimImg = min(session.pixelImage.width, session.pixelImage.height)

                                    val nextCrop = when (activeMode) {
                                        CropDragMode.MOVE -> BoardCropRegion(
                                            leftPx = sc.leftPx + dxImg,
                                            topPx = sc.topPx + dyImg,
                                            sidePx = sc.sidePx
                                        ).clampedTo(session.pixelImage.width, session.pixelImage.height, minSideImg)

                                        CropDragMode.TOP_LEFT -> {
                                            val anchorR = sc.leftPx + sc.sidePx
                                            val anchorB = sc.topPx + sc.sidePx
                                            val delta = if (abs(dxImg) >= abs(dyImg)) dxImg else dyImg
                                            val maxSide = min(anchorR, anchorB).coerceAtMost(maxDimImg)
                                            val newSide = (sc.sidePx - delta).coerceIn(minSideImg, maxSide)
                                            BoardCropRegion(anchorR - newSide, anchorB - newSide, newSide)
                                        }

                                        CropDragMode.TOP_RIGHT -> {
                                            val anchorL = sc.leftPx
                                            val anchorB = sc.topPx + sc.sidePx
                                            val delta = if (abs(dxImg) >= abs(dyImg)) dxImg else -dyImg
                                            val maxSide = min(session.pixelImage.width - anchorL, anchorB).coerceAtMost(maxDimImg)
                                            val newSide = (sc.sidePx + delta).coerceIn(minSideImg, maxSide)
                                            BoardCropRegion(anchorL, anchorB - newSide, newSide)
                                        }

                                        CropDragMode.BOTTOM_LEFT -> {
                                            val anchorR = sc.leftPx + sc.sidePx
                                            val anchorT = sc.topPx
                                            val delta = if (abs(dxImg) >= abs(dyImg)) -dxImg else dyImg
                                            val maxSide = min(anchorR, session.pixelImage.height - anchorT).coerceAtMost(maxDimImg)
                                            val newSide = (sc.sidePx + delta).coerceIn(minSideImg, maxSide)
                                            BoardCropRegion(anchorR - newSide, anchorT, newSide)
                                        }

                                        CropDragMode.BOTTOM_RIGHT -> {
                                            val anchorL = sc.leftPx
                                            val anchorT = sc.topPx
                                            val delta = if (abs(dxImg) >= abs(dyImg)) dxImg else dyImg
                                            val maxSide = min(session.pixelImage.width - anchorL, session.pixelImage.height - anchorT).coerceAtMost(maxDimImg)
                                            val newSide = (sc.sidePx + delta).coerceIn(minSideImg, maxSide)
                                            BoardCropRegion(anchorL, anchorT, newSide)
                                        }

                                        CropDragMode.NONE -> sc
                                    }
                                    latestOnUpdateCrop(nextCrop)
                                },
                                onDragEnd = { activeMode = CropDragMode.NONE },
                                onDragCancel = { activeMode = CropDragMode.NONE }
                            )
                        }
                ) {
                    val c = session.cropRegion
                    val leftD = c.leftPx * scaleToDisp
                    val topD = c.topPx * scaleToDisp
                    val sideD = c.sidePx * scaleToDisp
                    val rightD = leftD + sideD
                    val bottomD = topD + sideD

                    val scrim = Color.Black.copy(alpha = 0.56f)
                    if (topD > 0f) drawRect(scrim, Offset.Zero, Size(size.width, topD))
                    if (bottomD < size.height) drawRect(scrim, Offset(0f, bottomD), Size(size.width, size.height - bottomD))
                    if (leftD > 0f) drawRect(scrim, Offset(0f, topD), Size(leftD, sideD))
                    if (rightD < size.width) drawRect(scrim, Offset(rightD, topD), Size(size.width - rightD, sideD))

                    // 8x8 interior alignment guide lines
                    val stepD = sideD / 8f
                    for (k in 1..7) {
                        val x = leftD + k * stepD
                        val y = topD + k * stepD
                        drawLine(
                            color = Color.White.copy(alpha = 0.45f),
                            start = Offset(x, topD),
                            end = Offset(x, bottomD),
                            strokeWidth = 1.dp.toPx()
                        )
                        drawLine(
                            color = Color.White.copy(alpha = 0.45f),
                            start = Offset(leftD, y),
                            end = Offset(rightD, y),
                            strokeWidth = 1.dp.toPx()
                        )
                    }

                    // Green outer border & 4 corner handles
                    drawRect(
                        color = ChessDesignTokens.AccentGreen,
                        topLeft = Offset(leftD, topD),
                        size = Size(sideD, sideD),
                        style = Stroke(width = 2.5.dp.toPx())
                    )
                    val cornerRadius = 8.dp.toPx()
                    val corners = listOf(
                        Offset(leftD, topD),
                        Offset(rightD, topD),
                        Offset(leftD, bottomD),
                        Offset(rightD, bottomD)
                    )
                    for (corner in corners) {
                        drawCircle(color = ChessDesignTokens.AccentGreen, radius = cornerRadius, center = corner)
                        drawCircle(color = Color.White, radius = cornerRadius * 0.48f, center = corner)
                    }
                }
            }

            if (session.isRecognizing) {
                Surface(
                    color = ChessDesignTokens.SurfaceElevated.copy(alpha = 0.94f),
                    shape = ChessDesignTokens.CardShape,
                    modifier = Modifier.border(1.dp, ChessDesignTokens.BorderSubtle, ChessDesignTokens.CardShape)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)
                    ) {
                        CircularProgressIndicator(
                            color = ChessDesignTokens.AccentGreen,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Scanning 64 squares…",
                            color = ChessDesignTokens.TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(ChessDesignTokens.SurfaceRecessed)
                .border(0.5.dp, ChessDesignTokens.BorderSubtle)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Drag inside the square to reposition, or drag any green corner handle to resize to the 8×8 grid.",
                color = ChessDesignTokens.TextSecondary,
                fontSize = 11.5.sp
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                TactileBevelButton(
                    onClick = onResetCrop,
                    enabled = !session.isRecognizing,
                    isPrimary = false,
                    height = 46.dp,
                    bevelDepth = 2.dp,
                    borderStroke = BorderStroke(1.dp, ChessDesignTokens.BorderSubtle),
                    modifier = Modifier.weight(0.9f)
                ) {
                    Text(
                        text = "Reset Auto",
                        color = ChessDesignTokens.SecondaryButtonText,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
                TactileBevelButton(
                    onClick = onScanBoard,
                    enabled = !session.isRecognizing,
                    isPrimary = true,
                    height = 46.dp,
                    bevelDepth = 3.dp,
                    modifier = Modifier.weight(1.4f)
                ) {
                    Text(
                        text = if (session.isRecognizing) "Scanning…" else "Scan Board",
                        color = ChessDesignTokens.TextWhite,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun VerifyPositionStep(
    session: BoardScanSession,
    onBackToCrop: () -> Unit,
    onSelectEditTool: (BoardEditTool) -> Unit,
    onSquareTapped: (row: Int, col: Int) -> Unit,
    onToggleOrientation: () -> Unit,
    onToggleSideToMove: () -> Unit,
    onToggleCastling: (CastlingFlag) -> Unit,
    onAnalyzePosition: (saveToLibrary: Boolean, customTitle: String) -> Unit
) {
    val haptics = rememberChessHaptics()
    val availCastling = session.availableCastling()
    val confidencePct = (session.meanPieceConfidence * 100f).roundToInt().coerceIn(0, 99)
    var saveToLibrary by remember { mutableStateOf(false) }
    var customTitle by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        ScanHeaderBar(
            title = "Verify & Edit Position",
            badgeText = "$confidencePct% match",
            badgeHighlighted = confidencePct >= 70,
            onBack = onBackToCrop
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 1. Editable 8x8 Preview Board
            EditableVerifyBoard(
                visualPieces = session.visualPieces,
                highlightVisualIndices = session.highlightVisualIndices,
                isFlipped = session.isFlipped,
                onSquareTapped = { r, c ->
                    haptics.tap()
                    onSquareTapped(r, c)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
            )

            // 2. Tap-to-Edit Piece Palette (White + Black + Erase)
            Surface(
                color = ChessDesignTokens.SurfaceElevated,
                shape = ChessDesignTokens.CardShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ChessDesignTokens.BorderSubtle, ChessDesignTokens.CardShape)
            ) {
                Column(
                    modifier = Modifier.padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val whiteTypes = listOf(
                        PieceType.KING, PieceType.QUEEN, PieceType.ROOK,
                        PieceType.BISHOP, PieceType.KNIGHT, PieceType.PAWN
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        whiteTypes.forEach { pt ->
                            val piece = Piece(PieceColor.WHITE, pt)
                            val selected = session.selectedTool == BoardEditTool.PlacePiece(piece)
                            PalettePieceTile(
                                piece = piece,
                                selected = selected,
                                modifier = Modifier.weight(1f),
                                onClick = { onSelectEditTool(BoardEditTool.PlacePiece(piece)) }
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        whiteTypes.forEach { pt ->
                            val piece = Piece(PieceColor.BLACK, pt)
                            val selected = session.selectedTool == BoardEditTool.PlacePiece(piece)
                            PalettePieceTile(
                                piece = piece,
                                selected = selected,
                                modifier = Modifier.weight(1f),
                                onClick = { onSelectEditTool(BoardEditTool.PlacePiece(piece)) }
                            )
                        }
                        val eraseSelected = session.selectedTool == BoardEditTool.ClearSquare
                        TactilePressBox(
                            onClick = { onSelectEditTool(BoardEditTool.ClearSquare) },
                            pressedScale = 0.92f,
                            shape = ChessDesignTokens.ButtonShape,
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .background(
                                    if (eraseSelected) ChessDesignTokens.AccentGreen.copy(alpha = 0.22f)
                                    else ChessDesignTokens.SurfaceRecessed,
                                    ChessDesignTokens.ButtonShape
                                )
                                .border(
                                    width = if (eraseSelected) 2.dp else 1.dp,
                                    color = if (eraseSelected) ChessDesignTokens.AccentGreen else ChessDesignTokens.BorderSubtle,
                                    shape = ChessDesignTokens.ButtonShape
                                )
                        ) {
                            Text(
                                text = "Clear",
                                color = if (eraseSelected) ChessDesignTokens.AccentGreenHighlight else ChessDesignTokens.SecondaryButtonText,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // 3. 1-Tap Orientation & Side-to-Move Toggles
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                TactileBevelButton(
                    onClick = onToggleSideToMove,
                    isPrimary = false,
                    height = 42.dp,
                    bevelDepth = 2.dp,
                    borderStroke = BorderStroke(1.dp, ChessDesignTokens.BorderSubtle),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(if (session.sideToMove == PieceColor.WHITE) Color.White else Color(0xFF1F1E1C))
                                .border(1.dp, ChessDesignTokens.TextSecondary, CircleShape)
                        )
                        Text(
                            text = if (session.sideToMove == PieceColor.WHITE) "Turn: White" else "Turn: Black",
                            color = ChessDesignTokens.TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp
                        )
                    }
                }

                TactileBevelButton(
                    onClick = onToggleOrientation,
                    isPrimary = false,
                    height = 42.dp,
                    bevelDepth = 2.dp,
                    borderStroke = BorderStroke(1.dp, ChessDesignTokens.BorderSubtle),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = if (session.isFlipped) "View: Black Bottom" else "View: White Bottom",
                        color = ChessDesignTokens.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        maxLines = 1
                    )
                }
            }

            // 4. Castling Rights 1-Tap Toggle Row
            Surface(
                color = ChessDesignTokens.SurfaceElevated,
                shape = ChessDesignTokens.ButtonShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ChessDesignTokens.BorderSubtle, ChessDesignTokens.ButtonShape)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = "Castling",
                        color = ChessDesignTokens.TextSecondary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CastlingChip(
                            label = "W O-O",
                            enabled = availCastling.whiteKingSide,
                            active = session.castlingRights.whiteKingSide,
                            onClick = { onToggleCastling(CastlingFlag.WHITE_KING_SIDE) }
                        )
                        CastlingChip(
                            label = "W O-O-O",
                            enabled = availCastling.whiteQueenSide,
                            active = session.castlingRights.whiteQueenSide,
                            onClick = { onToggleCastling(CastlingFlag.WHITE_QUEEN_SIDE) }
                        )
                        CastlingChip(
                            label = "B O-O",
                            enabled = availCastling.blackKingSide,
                            active = session.castlingRights.blackKingSide,
                            onClick = { onToggleCastling(CastlingFlag.BLACK_KING_SIDE) }
                        )
                        CastlingChip(
                            label = "B O-O-O",
                            enabled = availCastling.blackQueenSide,
                            active = session.castlingRights.blackQueenSide,
                            onClick = { onToggleCastling(CastlingFlag.BLACK_QUEEN_SIDE) }
                        )
                    }
                }
            }

            // 5. Validation Banner / Live FEN Preview
            val validation = session.validation
            if (!validation.isValid) {
                Surface(
                    color = Color(0xFF42211F),
                    shape = ChessDesignTokens.ButtonShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ChessDesignTokens.KingCheckGlow, ChessDesignTokens.ButtonShape)
                ) {
                    Text(
                        text = validation.errors.firstOrNull() ?: "Invalid chess position.",
                        color = Color(0xFFFFD6D4),
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }
            } else if (validation.fen != null) {
                Surface(
                    color = ChessDesignTokens.SurfaceRecessed,
                    shape = ChessDesignTokens.ButtonShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ChessDesignTokens.BorderSubtle, ChessDesignTokens.ButtonShape)
                ) {
                    Text(
                        text = validation.fen,
                        color = ChessDesignTokens.AccentGreenHighlight,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Bottom Sticky "Save & Analyze Position" Controls
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .background(ChessDesignTokens.BgApp)
                .border(0.5.dp, ChessDesignTokens.BorderSubtle.copy(alpha = 0.65f))
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            SaveToLibraryToggleRow(
                checked = saveToLibrary,
                onToggle = { saveToLibrary = !saveToLibrary },
                customTitle = customTitle,
                onTitleChange = { customTitle = it }
            )
            TactileBevelButton(
                onClick = { onAnalyzePosition(saveToLibrary, customTitle) },
                enabled = session.validation.isValid,
                isPrimary = true,
                height = 48.dp,
                bevelDepth = 3.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (saveToLibrary) "Save & Analyze Position" else "Analyze Position",
                    color = ChessDesignTokens.TextWhite,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 16.sp
                )
            }
        }
    }
}

@Composable
private fun EditableVerifyBoard(
    visualPieces: List<Piece?>,
    highlightVisualIndices: Set<Int>,
    isFlipped: Boolean,
    onSquareTapped: (row: Int, col: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val labelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.LEFT
            isFakeBoldText = true
        }
    }

    val latestOnSquareTapped by rememberUpdatedState(onSquareTapped)

    Box(
        modifier = modifier
            .clip(ChessDesignTokens.BoardContainerShape)
            .border(1.dp, ChessDesignTokens.BorderSubtle, ChessDesignTokens.BoardContainerShape)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val sqSize = size.width / 8f
                        if (sqSize <= 0f) return@detectTapGestures
                        val col = (offset.x / sqSize).toInt().coerceIn(0, 7)
                        val row = (offset.y / sqSize).toInt().coerceIn(0, 7)
                        latestOnSquareTapped(row, col)
                    }
                }
        ) {
            val sqSize = size.width / 8f
            val light = ChessDesignTokens.BoardLightDefault
            val dark = ChessDesignTokens.BoardDarkDefault

            for (row in 0..7) {
                for (col in 0..7) {
                    val isLight = ((row + col) and 1) == 0
                    val tl = Offset(col * sqSize, row * sqSize)
                    drawRect(
                        color = if (isLight) light else dark,
                        topLeft = tl,
                        size = Size(sqSize, sqSize)
                    )
                    if ((row * 8 + col) in highlightVisualIndices) {
                        drawRect(
                            color = ChessDesignTokens.BoardLastMoveHighlight.copy(alpha = 0.45f),
                            topLeft = tl,
                            size = Size(sqSize, sqSize)
                        )
                    }
                }
            }

            labelPaint.textSize = sqSize * 0.19f
            for (row in 0..7) {
                val rankChar = if (isFlipped) ('1'.code + row).toChar() else ('8'.code - row).toChar()
                val isLight = (row and 1) == 0
                labelPaint.color = (if (isLight) dark else light).toArgb()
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
                val isLight = ((7 + col) and 1) == 0
                labelPaint.color = (if (isLight) dark else light).toArgb()
                drawIntoCanvas { canvas ->
                    canvas.nativeCanvas.drawText(
                        fileChar.toString(),
                        (col + 1) * sqSize - sqSize * 0.19f,
                        8f * sqSize - sqSize * 0.08f,
                        labelPaint
                    )
                }
            }

            for (row in 0..7) {
                for (col in 0..7) {
                    val piece = visualPieces.getOrNull(row * 8 + col) ?: continue
                    drawPiece(piece, Offset(col * sqSize, row * sqSize), sqSize)
                }
            }
        }
    }
}

@Composable
private fun PalettePieceTile(
    piece: Piece,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    TactilePressBox(
        onClick = onClick,
        pressedScale = 0.90f,
        shape = ChessDesignTokens.ButtonShape,
        modifier = modifier
            .height(38.dp)
            .background(
                color = if (selected) ChessDesignTokens.AccentGreen.copy(alpha = 0.24f) else ChessDesignTokens.SurfaceRecessed,
                shape = ChessDesignTokens.ButtonShape
            )
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) ChessDesignTokens.AccentGreen else ChessDesignTokens.BorderSubtle,
                shape = ChessDesignTokens.ButtonShape
            )
    ) {
        Canvas(modifier = Modifier.size(28.dp)) {
            drawPiece(piece, Offset.Zero, size.minDimension)
        }
    }
}

@Composable
private fun CastlingChip(
    label: String,
    enabled: Boolean,
    active: Boolean,
    onClick: () -> Unit
) {
    val haptics = rememberChessHaptics()
    val bg = when {
        !enabled -> ChessDesignTokens.SurfaceRecessed.copy(alpha = 0.45f)
        active -> ChessDesignTokens.AccentGreen.copy(alpha = 0.25f)
        else -> ChessDesignTokens.SurfaceRecessed
    }
    val border = when {
        !enabled -> ChessDesignTokens.BorderSubtle.copy(alpha = 0.4f)
        active -> ChessDesignTokens.AccentGreen
        else -> ChessDesignTokens.BorderSubtle
    }
    val textColor = when {
        !enabled -> ChessDesignTokens.TextMuted.copy(alpha = 0.45f)
        active -> ChessDesignTokens.AccentGreenHighlight
        else -> ChessDesignTokens.TextSecondary
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(6.dp))
            .clickable(enabled = enabled) {
                haptics.tap()
                onClick()
            }
            .padding(horizontal = 7.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            color = textColor,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            maxLines = 1
        )
    }
}

private fun hypotDist(a: Offset, b: Offset): Float {
    val dx = a.x - b.x
    val dy = a.y - b.y
    return kotlin.math.sqrt(dx * dx + dy * dy)
}
