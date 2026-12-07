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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Divider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.offlinechess.review.chess.Piece
import com.offlinechess.review.chess.PieceColor
import com.offlinechess.review.chess.PieceType
import com.offlinechess.review.ui.ChessPieceRenderer.drawPiece
import com.offlinechess.review.ui.render.BoardTextureCache
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class LuxuryEditionPreset(
    val title: String,
    val board: BoardTheme,
    val pieces: PieceSet,
    val sound: SoundPack
)

private val CuratedEditions = listOf(
    LuxuryEditionPreset("Royal Walnut", BoardTheme.WOOD_BROWN, PieceSet.ROYAL_STAUNTON, SoundPack.WOOD),
    LuxuryEditionPreset("Carrara Studio", BoardTheme.CARRARA_MARBLE, PieceSet.MARBLE, SoundPack.STONE),
    LuxuryEditionPreset("Obsidian Gold", BoardTheme.OBSIDIAN_GOLD, PieceSet.GILDED, SoundPack.METAL),
    LuxuryEditionPreset("Verde Imperiale", BoardTheme.EMERALD_MARBLE, PieceSet.ROYAL_STAUNTON, SoundPack.GLASS),
    LuxuryEditionPreset("Rosewood Zen", BoardTheme.ROSEWOOD, PieceSet.PORCELAIN, SoundPack.ZEN),
    LuxuryEditionPreset("Tournament", BoardTheme.CLASSIC_GREEN, PieceSet.NEO, SoundPack.TOURNAMENT)
)

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun AppearanceStudioDialog(
    boardTheme: BoardTheme,
    pieceSet: PieceSet,
    soundPack: SoundPack,
    isSoundEnabled: Boolean,
    masterVolume: Float = 0.90f,
    isHapticsEnabled: Boolean = true,
    onSelectBoardTheme: (BoardTheme) -> Unit,
    onSelectPieceSet: (PieceSet) -> Unit,
    onSelectSoundPack: (SoundPack) -> Unit,
    onSetMasterVolume: (Float) -> Unit = {},
    onPreviewSound: () -> Unit = {},
    onToggleHaptics: () -> Unit = {},
    onApplyPreset: (BoardTheme, PieceSet, SoundPack) -> Unit,
    onToggleSound: () -> Unit,
    onDismiss: () -> Unit
) {
    val haptics = rememberChessHaptics()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = ChessDesignTokens.SurfaceElevated,
            shape = RoundedCornerShape(18.dp),
            shadowElevation = 18.dp,
            modifier = Modifier
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(vertical = 10.dp)
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.88f)
                .border(1.dp, ChessDesignTokens.BorderGold, RoundedCornerShape(18.dp))
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Pinned Sticky Header (never scrolls off-screen or collides with status bar)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Board & Style Studio",
                            color = ChessDesignTokens.TextPrimary,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp
                        )
                        Text(
                            text = "${boardTheme.displayName} • ${pieceSet.displayName}",
                            color = ChessDesignTokens.AccentGold,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TactilePressBox(
                        onClick = onDismiss,
                        shape = CircleShape,
                        modifier = Modifier
                            .size(32.dp)
                            .background(ChessDesignTokens.SurfaceRecessed, CircleShape)
                            .border(1.dp, ChessDesignTokens.BorderSubtle, CircleShape)
                    ) {
                        Text(
                            text = "×",
                            color = ChessDesignTokens.TextSecondary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                    }
                }

                Divider(color = ChessDesignTokens.BorderSubtle.copy(alpha = 0.75f), thickness = 1.dp)

                // Scrollable Studio Content Body
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {

                // Live Interactive Showcase Banner (real procedural texture + active piece set)
                LiveShowcaseStrip(
                    boardTheme = boardTheme,
                    pieceSet = pieceSet,
                    soundPack = soundPack,
                    onTapAudition = {
                        haptics.capture()
                        onPreviewSound()
                    }
                )

                // Curated One-Tap Editions
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    StudioSectionLabel("CURATED EDITIONS")
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(end = 4.dp)
                    ) {
                        items(CuratedEditions) { preset ->
                            val isSelected = boardTheme == preset.board &&
                                pieceSet == preset.pieces &&
                                soundPack == preset.sound
                            Surface(
                                color = if (isSelected) {
                                    ChessDesignTokens.AccentGold.copy(alpha = 0.16f)
                                } else {
                                    ChessDesignTokens.SurfaceRecessed
                                },
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier
                                    .border(
                                        width = if (isSelected) 1.25.dp else 1.dp,
                                        color = if (isSelected) ChessDesignTokens.AccentGold else ChessDesignTokens.BorderSubtle,
                                        shape = RoundedCornerShape(20.dp)
                                    )
                                    .clip(RoundedCornerShape(20.dp))
                                    .clickable {
                                        haptics.move()
                                        onApplyPreset(preset.board, preset.pieces, preset.sound)
                                    }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(
                                                Brush.linearGradient(
                                                    listOf(
                                                        Color(preset.board.lightSquareArgb),
                                                        Color(preset.board.darkSquareArgb)
                                                    )
                                                )
                                            )
                                            .border(0.75.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                                    )
                                    Text(
                                        text = preset.title,
                                        color = if (isSelected) ChessDesignTokens.AccentGoldHighlight else ChessDesignTokens.SecondaryButtonText,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                        fontSize = 11.5.sp,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                // Board Finishes Carousel
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    StudioSectionLabel("BOARD FINISH")
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                        contentPadding = PaddingValues(end = 4.dp)
                    ) {
                        items(BoardTheme.values().toList()) { theme ->
                            BoardThemeSwatchCard(
                                theme = theme,
                                selected = theme == boardTheme,
                                onClick = {
                                    haptics.tap()
                                    onSelectBoardTheme(theme)
                                }
                            )
                        }
                    }
                }

                // Chess Piece Craftsmanship Carousel
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    StudioSectionLabel("CHESS PIECES")
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                        contentPadding = PaddingValues(end = 4.dp)
                    ) {
                        items(PieceSet.values().toList()) { set ->
                            PieceSetCard(
                                pieceSet = set,
                                selected = set == pieceSet,
                                onClick = {
                                    haptics.tap()
                                    onSelectPieceSet(set)
                                }
                            )
                        }
                    }
                }

                // Expanded Tactile Acoustic Soundscape (8 profiles + master volume + haptics toggle)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        StudioSectionLabel("ACOUSTIC SOUNDSCAPE")
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StudioTogglePill(
                                label = if (isHapticsEnabled) "Haptics: ON" else "Haptics: OFF",
                                active = isHapticsEnabled,
                                activeColor = ChessDesignTokens.AccentGold,
                                activeTextColor = ChessDesignTokens.AccentGoldHighlight,
                                onClick = {
                                    onToggleHaptics()
                                    haptics.capture()
                                }
                            )
                            val audioActive = isSoundEnabled && !soundPack.isSilent
                            StudioTogglePill(
                                label = if (audioActive) "Audio: ON" else "Muted",
                                active = audioActive,
                                activeColor = ChessDesignTokens.AccentGreen,
                                activeTextColor = ChessDesignTokens.AccentGreenHighlight,
                                onClick = {
                                    haptics.tap()
                                    onToggleSound()
                                }
                            )
                        }
                    }

                    // Clean 2-column grid of all 8 sound profiles matching dark-luxury design language
                    val packRows = SoundPack.values().toList().chunked(2)
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        packRows.forEach { rowPacks ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                rowPacks.forEach { pack ->
                                    SoundPackCard(
                                        pack = pack,
                                        selected = pack == soundPack,
                                        soundEnabled = isSoundEnabled,
                                        onClick = {
                                            haptics.capture()
                                            onSelectSoundPack(pack)
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (rowPacks.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    // Sleek minimal Master Volume slider strip
                    val sliderEnabled = isSoundEnabled && !soundPack.isSilent
                    Surface(
                        color = ChessDesignTokens.SurfaceRecessed,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, ChessDesignTokens.BorderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "Volume",
                                color = if (sliderEnabled) ChessDesignTokens.TextSecondary else ChessDesignTokens.TextMuted,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.5.sp
                            )
                            Slider(
                                value = if (soundPack.isSilent) 0f else masterVolume,
                                onValueChange = { onSetMasterVolume(it) },
                                onValueChangeFinished = {
                                    if (sliderEnabled) {
                                        haptics.tap()
                                        onPreviewSound()
                                    }
                                },
                                enabled = sliderEnabled,
                                valueRange = 0f..1f,
                                colors = SliderDefaults.colors(
                                    thumbColor = ChessDesignTokens.AccentGoldHighlight,
                                    activeTrackColor = ChessDesignTokens.AccentGold,
                                    inactiveTrackColor = ChessDesignTokens.BorderSubtle,
                                    disabledThumbColor = ChessDesignTokens.TextMuted,
                                    disabledActiveTrackColor = ChessDesignTokens.BorderSubtle
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = if (soundPack.isSilent || !isSoundEnabled) "0%" else "${(masterVolume * 100f).roundToInt()}%",
                                color = if (sliderEnabled) ChessDesignTokens.AccentGoldHighlight else ChessDesignTokens.TextMuted,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                                style = ChessDesignTokens.TabularStyle,
                                modifier = Modifier.width(34.dp)
                            )
                        }
                    }
                }
                }

                // Pinned Sticky Footer CTA (always 100% visible & clear of system navigation bar)
                Divider(color = ChessDesignTokens.BorderSubtle.copy(alpha = 0.75f), thickness = 1.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ChessDesignTokens.SurfaceRecessed.copy(alpha = 0.72f))
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    TactileBevelButton(
                        onClick = onDismiss,
                        isPrimary = true,
                        height = 46.dp,
                        bevelDepth = 3.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Apply & Return to Board",
                            color = ChessDesignTokens.TextWhite,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.5.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioSectionLabel(text: String) {
    Text(
        text = text,
        color = ChessDesignTokens.TextSecondary,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 10.5.sp,
        letterSpacing = 1.0.sp
    )
}

@Composable
private fun StudioTogglePill(
    label: String,
    active: Boolean,
    activeColor: Color,
    activeTextColor: Color,
    onClick: () -> Unit
) {
    Surface(
        color = if (active) activeColor.copy(alpha = 0.16f) else ChessDesignTokens.SurfaceRecessed,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .border(
                1.dp,
                if (active) activeColor else ChessDesignTokens.BorderSubtle,
                RoundedCornerShape(12.dp)
            )
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            color = if (active) activeTextColor else ChessDesignTokens.TextMuted,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun LiveShowcaseStrip(
    boardTheme: BoardTheme,
    pieceSet: PieceSet,
    soundPack: SoundPack,
    onTapAudition: () -> Unit
) {
    val previewTex by produceState<ImageBitmap?>(
        initialValue = BoardTextureCache.getCached(boardTheme, 512, 16),
        key1 = boardTheme
    ) {
        value = withContext(Dispatchers.Default) {
            BoardTextureCache.getOrRender(boardTheme, 512, 16)
        }
    }

    val showcasePieces = listOf(
        Pair(0 to 0, Piece(PieceColor.BLACK, PieceType.ROOK)),
        Pair(1 to 0, Piece(PieceColor.BLACK, PieceType.KNIGHT)),
        Pair(2 to 0, Piece(PieceColor.BLACK, PieceType.QUEEN)),
        Pair(3 to 0, Piece(PieceColor.BLACK, PieceType.KING)),
        Pair(4 to 0, Piece(PieceColor.BLACK, PieceType.BISHOP)),
        Pair(0 to 1, Piece(PieceColor.WHITE, PieceType.PAWN)),
        Pair(1 to 1, Piece(PieceColor.WHITE, PieceType.BISHOP)),
        Pair(2 to 1, Piece(PieceColor.WHITE, PieceType.KNIGHT)),
        Pair(3 to 1, Piece(PieceColor.WHITE, PieceType.QUEEN)),
        Pair(4 to 1, Piece(PieceColor.WHITE, PieceType.KING))
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(126.dp)
            .shadow(8.dp, RoundedCornerShape(11.dp))
            .clip(RoundedCornerShape(11.dp))
            .border(
                1.dp,
                if (boardTheme.hasFrame) Color(boardTheme.frameInlayArgb).copy(alpha = 0.55f) else ChessDesignTokens.BorderSubtle,
                RoundedCornerShape(11.dp)
            )
            .clickable(onClick = onTapAudition)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cols = 5
            val rows = 2
            val sqSize = minOf(size.width / cols, size.height / rows)
            val boardW = sqSize * cols
            val boardH = sqSize * rows
            val startX = (size.width - boardW) / 2f
            val startY = (size.height - boardH) / 2f

            // Fill background with frame tone
            drawRect(color = Color(if (boardTheme.hasFrame) boardTheme.frameOuterArgb else boardTheme.darkSquareArgb))

            val tex = previewTex
            if (tex != null) {
                // Crop a crisp 5x2 tile slice straight out of the procedurally generated board texture
                val frameInTex = if (boardTheme.hasFrame) 16 else 0
                val sqTex = 512 / 8
                drawImage(
                    image = tex,
                    srcOffset = IntOffset(frameInTex, frameInTex),
                    srcSize = IntSize(sqTex * cols, sqTex * rows),
                    dstOffset = IntOffset(startX.roundToInt(), startY.roundToInt()),
                    dstSize = IntSize(boardW.roundToInt(), boardH.roundToInt()),
                    filterQuality = FilterQuality.High
                )
            } else {
                for (r in 0 until rows) {
                    for (c in 0 until cols) {
                        val isLight = ((r + c) and 1) == 0
                        drawRect(
                            color = Color(if (isLight) boardTheme.lightSquareArgb else boardTheme.darkSquareArgb),
                            topLeft = Offset(startX + c * sqSize, startY + r * sqSize),
                            size = Size(sqSize, sqSize)
                        )
                    }
                }
            }

            // Highlight one active square softly
            drawRect(
                color = Color(boardTheme.highlightArgb).copy(alpha = 0.36f),
                topLeft = Offset(startX + 2 * sqSize, startY + 1 * sqSize),
                size = Size(sqSize, sqSize)
            )

            // Render active luxury pieces across the 5x2 stage
            for ((coord, piece) in showcasePieces) {
                val (c, r) = coord
                drawPiece(
                    piece = piece,
                    topLeft = Offset(startX + c * sqSize, startY + r * sqSize),
                    squareSize = sqSize,
                    pieceSet = pieceSet
                )
            }
        }

        // Subtle bottom-right hint pill
        Surface(
            color = Color.Black.copy(alpha = 0.56f),
            shape = RoundedCornerShape(6.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(6.dp)
        ) {
            Text(
                text = if (soundPack.isSilent) "Tap for haptic pulse" else "Tap to hear ${soundPack.displayName}",
                color = ChessDesignTokens.AccentGoldHighlight,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun BoardThemeSwatchCard(
    theme: BoardTheme,
    selected: Boolean,
    onClick: () -> Unit
) {
    val swatchTex by produceState<ImageBitmap?>(
        initialValue = BoardTextureCache.getCached(theme, 256, 10),
        key1 = theme
    ) {
        value = withContext(Dispatchers.Default) {
            BoardTextureCache.getOrRender(theme, 256, 10)
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(86.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) ChessDesignTokens.SurfaceHover else ChessDesignTokens.SurfaceRecessed)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) ChessDesignTokens.AccentGold else ChessDesignTokens.BorderSubtle,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick)
            .padding(6.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(6.dp))
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val tex = swatchTex
                if (tex != null) {
                    // Show top-left 2x2 squares + corner frame inlay
                    val cropSize = (tex.width * 0.34f).roundToInt().coerceAtLeast(16)
                    drawImage(
                        image = tex,
                        srcOffset = IntOffset.Zero,
                        srcSize = IntSize(cropSize, cropSize),
                        dstOffset = IntOffset.Zero,
                        dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                        filterQuality = FilterQuality.High
                    )
                } else {
                    val half = size.width / 2f
                    val l = Color(theme.lightSquareArgb)
                    val d = Color(theme.darkSquareArgb)
                    drawRect(l, Offset(0f, 0f), Size(half, half))
                    drawRect(d, Offset(half, 0f), Size(half, half))
                    drawRect(d, Offset(0f, half), Size(half, half))
                    drawRect(l, Offset(half, half), Size(half, half))
                }
            }
        }
        Spacer(modifier = Modifier.height(5.dp))
        Text(
            text = theme.displayName,
            color = if (selected) ChessDesignTokens.AccentGoldHighlight else ChessDesignTokens.TextPrimary,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            fontSize = 10.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PieceSetCard(
    pieceSet: PieceSet,
    selected: Boolean,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(104.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) ChessDesignTokens.SurfaceHover else ChessDesignTokens.SurfaceRecessed)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) ChessDesignTokens.AccentGold else ChessDesignTokens.BorderSubtle,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 7.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF3A352E), Color(0xFF211E1A))
                    )
                )
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val sq = size.height * 0.92f
                val gap = sq * 0.06f
                val startX = (size.width - (sq * 2f + gap)) / 2f
                val startY = (size.height - sq) / 2f
                drawPiece(
                    piece = Piece(PieceColor.WHITE, PieceType.KNIGHT),
                    topLeft = Offset(startX, startY),
                    squareSize = sq,
                    pieceSet = pieceSet
                )
                drawPiece(
                    piece = Piece(PieceColor.BLACK, PieceType.KING),
                    topLeft = Offset(startX + sq + gap, startY),
                    squareSize = sq,
                    pieceSet = pieceSet
                )
            }
        }
        Spacer(modifier = Modifier.height(5.dp))
        Text(
            text = pieceSet.displayName,
            color = if (selected) ChessDesignTokens.AccentGoldHighlight else ChessDesignTokens.TextPrimary,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = pieceSet.tagline,
            color = ChessDesignTokens.TextMuted,
            fontSize = 9.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SoundPackCard(
    pack: SoundPack,
    selected: Boolean,
    soundEnabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeAccent = if (selected && (soundEnabled || pack.isSilent)) {
        ChessDesignTokens.AccentGold
    } else if (selected) {
        ChessDesignTokens.AccentGold.copy(alpha = 0.55f)
    } else {
        ChessDesignTokens.BorderSubtle
    }
    Surface(
        color = if (selected) ChessDesignTokens.SurfaceHover else ChessDesignTokens.SurfaceRecessed,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, activeAccent),
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp)
        ) {
            // Bespoke vector material/acoustic glyph for each of the 8 profiles
            Canvas(modifier = Modifier.size(21.dp)) {
                val tint = if (selected) ChessDesignTokens.AccentGoldHighlight else ChessDesignTokens.TextSecondary
                val w = size.width
                val h = size.height
                val cy = h / 2f
                val sw = w * 0.105f
                when (pack) {
                    SoundPack.WOOD -> {
                        val bars = floatArrayOf(0.34f, 0.72f, 0.94f, 0.56f, 0.30f)
                        val step = w / (bars.size + 1)
                        bars.forEachIndexed { idx, frac ->
                            val x = step * (idx + 1)
                            val hh = h * 0.40f * frac
                            drawLine(tint, Offset(x, cy - hh), Offset(x, cy + hh), sw, StrokeCap.Round)
                        }
                    }
                    SoundPack.STONE -> {
                        val bars = floatArrayOf(0.46f, 0.96f, 0.44f, 0.84f, 0.36f)
                        val step = w / (bars.size + 1)
                        bars.forEachIndexed { idx, frac ->
                            val x = step * (idx + 1)
                            val hh = h * 0.40f * frac
                            drawLine(tint, Offset(x, cy - hh), Offset(x, cy + hh), sw, StrokeCap.Round)
                        }
                    }
                    SoundPack.TOURNAMENT -> {
                        // Crisp club shield / weighted pawn silhouette
                        drawCircle(tint, radius = w * 0.18f, center = Offset(w * 0.50f, h * 0.28f))
                        val base = Path().apply {
                            moveTo(w * 0.34f, h * 0.48f)
                            lineTo(w * 0.66f, h * 0.48f)
                            lineTo(w * 0.76f, h * 0.84f)
                            lineTo(w * 0.24f, h * 0.84f)
                            close()
                        }
                        drawPath(base, color = tint)
                    }
                    SoundPack.GLASS -> {
                        // Faceted obsidian crystal diamond
                        val prism = Path().apply {
                            moveTo(w * 0.50f, h * 0.10f)
                            lineTo(w * 0.86f, h * 0.50f)
                            lineTo(w * 0.50f, h * 0.90f)
                            lineTo(w * 0.14f, h * 0.50f)
                            close()
                        }
                        drawPath(prism, color = tint, style = Stroke(width = sw, join = StrokeJoin.Round))
                        drawLine(tint.copy(alpha = 0.65f), Offset(w * 0.50f, h * 0.26f), Offset(w * 0.68f, h * 0.50f), sw * 0.75f, StrokeCap.Round)
                    }
                    SoundPack.METAL -> {
                        // Concentric resonant forged-metal rings
                        drawCircle(tint, radius = w * 0.40f, center = Offset(w * 0.5f, cy), style = Stroke(width = sw))
                        drawCircle(tint.copy(alpha = 0.72f), radius = w * 0.21f, center = Offset(w * 0.5f, cy), style = Stroke(width = sw * 0.85f))
                        drawCircle(tint, radius = w * 0.07f, center = Offset(w * 0.5f, cy))
                    }
                    SoundPack.ZEN -> {
                        // Tranquil minimalist bamboo / water ripple arcs
                        drawCircle(tint, radius = w * 0.12f, center = Offset(w * 0.5f, cy))
                        drawArc(
                            color = tint.copy(alpha = 0.85f),
                            startAngle = -140f,
                            sweepAngle = 280f,
                            useCenter = false,
                            topLeft = Offset(w * 0.16f, h * 0.16f),
                            size = Size(w * 0.68f, h * 0.68f),
                            style = Stroke(width = sw, cap = StrokeCap.Round)
                        )
                    }
                    SoundPack.MECHANICAL -> {
                        // Tactile keyswitch cap + stem cross
                        drawRoundRect(
                            color = tint,
                            topLeft = Offset(w * 0.15f, h * 0.18f),
                            size = Size(w * 0.70f, h * 0.64f),
                            cornerRadius = CornerRadius(w * 0.14f, w * 0.14f),
                            style = Stroke(width = sw)
                        )
                        drawLine(tint, Offset(w * 0.36f, cy), Offset(w * 0.64f, cy), sw, StrokeCap.Round)
                        drawLine(tint, Offset(w * 0.50f, h * 0.36f), Offset(w * 0.50f, h * 0.64f), sw, StrokeCap.Round)
                    }
                    SoundPack.SILENT -> {
                        // Crisp vibration/haptic wave bars flanking central device
                        drawRoundRect(
                            color = tint,
                            topLeft = Offset(w * 0.35f, h * 0.22f),
                            size = Size(w * 0.30f, h * 0.56f),
                            cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
                            style = Stroke(width = sw)
                        )
                        drawLine(tint.copy(alpha = 0.85f), Offset(w * 0.18f, h * 0.34f), Offset(w * 0.18f, h * 0.66f), sw, StrokeCap.Round)
                        drawLine(tint.copy(alpha = 0.85f), Offset(w * 0.82f, h * 0.34f), Offset(w * 0.82f, h * 0.66f), sw, StrokeCap.Round)
                    }
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = pack.displayName,
                    color = if (selected) ChessDesignTokens.AccentGoldHighlight else ChessDesignTokens.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.2.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = pack.tagline,
                    color = ChessDesignTokens.TextMuted,
                    fontSize = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
