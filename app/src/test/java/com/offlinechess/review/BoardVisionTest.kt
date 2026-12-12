package com.offlinechess.review

import com.offlinechess.review.chess.CastlingRights
import com.offlinechess.review.chess.ChessPosition
import com.offlinechess.review.chess.Piece
import com.offlinechess.review.chess.PieceColor
import com.offlinechess.review.chess.PieceType
import com.offlinechess.review.chess.Square
import com.offlinechess.review.vision.AutoBoardDetector
import com.offlinechess.review.vision.BoardCropRegion
import com.offlinechess.review.vision.BoardGridSlicer
import com.offlinechess.review.vision.FenPositionValidator
import com.offlinechess.review.vision.PieceTemplates
import com.offlinechess.review.vision.PixelImage
import com.offlinechess.review.vision.TemplateBoardRecognizer
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BoardVisionTest {

    @Test
    fun gridSlicerProduces64CleanTilesMatchingBoardCoordinates() {
        val img = renderSyntheticMobileScreenshot(
            imgW = 480,
            imgH = 960,
            boardLeft = 24,
            boardTop = 220,
            boardSide = 432,
            position = ChessPosition.fromFen("8/8/8/8/8/8/8/8 w - - 0 1"),
            isFlipped = false,
            lightColor = 0xFFEEEED2.toInt(),
            darkColor = 0xFF769656.toInt()
        )
        val crop = BoardCropRegion(leftPx = 24, topPx = 220, sidePx = 432)
        val tiles = BoardGridSlicer.sliceBoard(img, crop, tileSize = 48)
        assertEquals(64, tiles.size)

        // (0,0) = a8 = light, (0,1) = b8 = dark, (7,0) = a1 = dark, (7,7) = h1 = light
        val centerA8 = tiles.first { it.row == 0 && it.col == 0 }.image.pixelAt(24, 24)
        val centerB8 = tiles.first { it.row == 0 && it.col == 1 }.image.pixelAt(24, 24)
        val centerA1 = tiles.first { it.row == 7 && it.col == 0 }.image.pixelAt(24, 24)
        val centerH1 = tiles.first { it.row == 7 && it.col == 7 }.image.pixelAt(24, 24)

        assertTrue(PixelImage.colorDistance(centerA8, 0xFFEEEED2.toInt()) < 3f)
        assertTrue(PixelImage.colorDistance(centerB8, 0xFF769656.toInt()) < 3f)
        assertTrue(PixelImage.colorDistance(centerA1, 0xFF769656.toInt()) < 3f)
        assertTrue(PixelImage.colorDistance(centerH1, 0xFFEEEED2.toInt()) < 3f)
    }

    @Test
    fun autoBoardDetectorFindsBoardInsideFullMobileScreenshot() {
        val pos = ChessPosition.initial()
        val img = renderSyntheticMobileScreenshot(
            imgW = 540,
            imgH = 1120,
            boardLeft = 22,
            boardTop = 260,
            boardSide = 512,
            position = pos,
            isFlipped = false,
            lightColor = 0xFFEEEED2.toInt(),
            darkColor = 0xFF769656.toInt(),
            drawCornerLabels = true,
            highlightFromRowCol = 6 to 4,
            highlightToRowCol = 4 to 4
        )

        val detected = AutoBoardDetector.detectBoard(img)
        assertNotNull("Expected AutoBoardDetector to locate 8x8 board", detected)
        val crop = detected!!.crop
        assertTrue("Left diff too large: ${crop.leftPx} vs 22", abs(crop.leftPx - 22) <= 10)
        assertTrue("Top diff too large: ${crop.topPx} vs 260", abs(crop.topPx - 260) <= 10)
        assertTrue("Side diff too large: ${crop.sidePx} vs 512", abs(crop.sidePx - 512) <= 12)
        assertTrue(detected.confidence >= 0.65f)
    }

    @Test
    fun autoBoardDetectorReturnsNullWhenNoBoardExists() {
        val solid = IntArray(360 * 640) { 0xFF262522.toInt() }
        val img = PixelImage(360, 640, solid)
        assertNull(AutoBoardDetector.detectBoard(img))
    }

    @Test
    fun templateRecognizerRecoversInitialPositionAndLabelsAndNearWhiteSquares() {
        val initial = ChessPosition.initial()
        val img = renderSyntheticMobileScreenshot(
            imgW = 512,
            imgH = 960,
            boardLeft = 0,
            boardTop = 200,
            boardSide = 512,
            position = initial,
            isFlipped = false,
            // Very pale light square to test flood-fill white piece recognition
            lightColor = 0xFFF4F4F2.toInt(),
            darkColor = 0xFF769656.toInt(),
            drawCornerLabels = true,
            legalDotRowCol = 5 to 2
        )

        val recognizer = TemplateBoardRecognizer()
        val detected = recognizer.detectBoard(img)
        assertNotNull(detected)
        val result = recognizer.recognizeBoard(img, detected!!.crop)
        assertFalse(result.orientationFlipped)

        val board = result.toBoardArray()
        for (sq in 0..63) {
            assertEquals(
                "Mismatch at ${Square.toAlgebraic(sq)}",
                initial.pieceAt(sq),
                board[sq]
            )
        }
        val fen = FenPositionValidator.buildFen(
            board = board,
            sideToMove = result.suggestedSideToMove,
            castlingRights = FenPositionValidator.inferCastlingRights(board)
        )
        assertEquals(ChessPosition.INITIAL_FEN, fen)
    }

    @Test
    fun templateRecognizerInfersFlippedOrientationAndTurnFromYellowHighlights() {
        // After 1. e4 e5 2. Nf3 Nc6, Black's POV (White at top, Black at bottom),
        // with Nc6 highlighted as last move (from=b8 empty, to=c6 occupied by Black Knight)
        val pos = ChessPosition.fromFen("r1bqkbnr/pppp1ppp/2n5/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R w KQkq - 2 3")
        val img = renderSyntheticMobileScreenshot(
            imgW = 540,
            imgH = 1080,
            boardLeft = 20,
            boardTop = 240,
            boardSide = 504,
            position = pos,
            isFlipped = true,
            lightColor = 0xFFF0D9B5.toInt(),
            darkColor = 0xFFB58863.toInt(),
            drawCornerLabels = true,
            // When flipped: row = rank, col = 7 - file. b8=(7,6), c6=(5,5)
            highlightFromRowCol = 7 to 6,
            highlightToRowCol = 5 to 5,
            style = PieceTemplates.Style.CBURNETT
        )

        val recognizer = TemplateBoardRecognizer()
        val detected = recognizer.detectBoard(img)
        assertNotNull(detected)
        val result = recognizer.recognizeBoard(img, detected!!.crop)

        assertTrue("Expected flipped Black-bottom orientation", result.orientationFlipped)
        assertEquals("Yellow destination has Black Knight so White is to move", PieceColor.WHITE, result.suggestedSideToMove)

        val board = result.toBoardArray()
        val rebuiltFen = FenPositionValidator.buildFen(
            board = board,
            sideToMove = result.suggestedSideToMove,
            castlingRights = FenPositionValidator.inferCastlingRights(board)
        )
        assertEquals(
            "r1bqkbnr/pppp1ppp/2n5/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R w KQkq - 0 1",
            rebuiltFen
        )
    }

    @Test
    fun fenValidatorInfersAndSanitizesCastlingAndRejectsInvalidPositions() {
        val castlingBoard = ChessPosition.fromFen("r3k2r/8/8/8/8/8/8/4K2R w - - 0 1")
        val boardArr = Array(64) { sq -> castlingBoard.pieceAt(sq) }
        val inferred = FenPositionValidator.inferCastlingRights(boardArr)
        assertEquals(CastlingRights(whiteKingSide = true, whiteQueenSide = false, blackKingSide = true, blackQueenSide = true), inferred)
        assertEquals("r3k2r/8/8/8/8/8/8/4K2R w Kkq - 0 1", FenPositionValidator.buildFen(boardArr, PieceColor.WHITE, inferred))

        // Missing Black King
        val noBlackKing = arrayOfNulls<Piece>(64).apply {
            this[Square.E1] = Piece(PieceColor.WHITE, PieceType.KING)
        }
        val resMissingKing = FenPositionValidator.validate(noBlackKing, PieceColor.WHITE, CastlingRights.NONE)
        assertFalse(resMissingKing.isValid)
        assertTrue(resMissingKing.errors.any { it.contains("Black King") })

        // Multiple White Kings
        val twoWhiteKings = arrayOfNulls<Piece>(64).apply {
            this[Square.E1] = Piece(PieceColor.WHITE, PieceType.KING)
            this[Square.D1] = Piece(PieceColor.WHITE, PieceType.KING)
            this[Square.E8] = Piece(PieceColor.BLACK, PieceType.KING)
        }
        val resTwoKings = FenPositionValidator.validate(twoWhiteKings, PieceColor.WHITE, CastlingRights.NONE)
        assertFalse(resTwoKings.isValid)

        // Pawn on rank 8
        val pawnOnEighth = arrayOfNulls<Piece>(64).apply {
            this[Square.E1] = Piece(PieceColor.WHITE, PieceType.KING)
            this[Square.E8] = Piece(PieceColor.BLACK, PieceType.KING)
            this[Square.A8] = Piece(PieceColor.WHITE, PieceType.PAWN)
        }
        val resPawn = FenPositionValidator.validate(pawnOnEighth, PieceColor.WHITE, CastlingRights.NONE)
        assertFalse(resPawn.isValid)
        assertTrue(resPawn.errors.any { it.contains("1st or 8th rank") })

        // Adjacent kings
        val adjacentKings = arrayOfNulls<Piece>(64).apply {
            this[Square.fromAlgebraic("e4")!!] = Piece(PieceColor.WHITE, PieceType.KING)
            this[Square.fromAlgebraic("d5")!!] = Piece(PieceColor.BLACK, PieceType.KING)
        }
        val resAdjacent = FenPositionValidator.validate(adjacentKings, PieceColor.WHITE, CastlingRights.NONE)
        assertFalse(resAdjacent.isValid)
        assertTrue(resAdjacent.errors.any { it.contains("adjacent", ignoreCase = true) })

        // Opponent already in check (Black King on e8 checked by White Rook on e2 while White is to move)
        val oppInCheck = arrayOfNulls<Piece>(64).apply {
            this[Square.E1] = Piece(PieceColor.WHITE, PieceType.KING)
            this[Square.E8] = Piece(PieceColor.BLACK, PieceType.KING)
            this[Square.fromAlgebraic("e2")!!] = Piece(PieceColor.WHITE, PieceType.ROOK)
        }
        val invalidCheck = FenPositionValidator.validate(oppInCheck, PieceColor.WHITE, CastlingRights.NONE)
        assertFalse(invalidCheck.isValid)
        assertTrue(invalidCheck.errors.any { it.contains("in check") })

        // Valid if Black (side to move) is the one in check!
        val validCheck = FenPositionValidator.validate(oppInCheck, PieceColor.BLACK, CastlingRights.NONE)
        assertTrue(validCheck.isValid)
        assertEquals("4k3/8/8/8/8/8/4R3/4K3 b - - 0 1", validCheck.fen)
    }

    private fun renderSyntheticMobileScreenshot(
        imgW: Int,
        imgH: Int,
        boardLeft: Int,
        boardTop: Int,
        boardSide: Int,
        position: ChessPosition,
        isFlipped: Boolean,
        lightColor: Int,
        darkColor: Int,
        drawCornerLabels: Boolean = false,
        highlightFromRowCol: Pair<Int, Int>? = null,
        highlightToRowCol: Pair<Int, Int>? = null,
        legalDotRowCol: Pair<Int, Int>? = null,
        style: PieceTemplates.Style = PieceTemplates.Style.NEO
    ): PixelImage {
        val pixels = IntArray(imgW * imgH) { 0xFF262522.toInt() }

        // Top app bar & Coach card UI chrome above board
        for (y in 0 until min(imgH, 60)) {
            for (x in 0 until imgW) pixels[y * imgW + x] = 0xFF302E2B.toInt()
        }
        if (boardTop > 130) {
            for (y in 80 until min(boardTop - 16, imgH)) {
                for (x in 90 until imgW - 20) pixels[y * imgW + x] = 0xFFFFFFFF.toInt()
            }
        }
        // Left vertical eval bar chrome if space on left
        if (boardLeft >= 16) {
            for (y in boardTop until min(imgH, boardTop + boardSide)) {
                val fill = if (y < boardTop + boardSide / 2) 0xFF3E3C38.toInt() else 0xFFFFFFFF.toInt()
                for (x in 2 until boardLeft - 4) pixels[y * imgW + x] = fill
            }
        }
        // Bottom action buttons chrome
        val footerStart = boardTop + boardSide + 40
        if (footerStart + 50 < imgH) {
            for (y in footerStart until footerStart + 44) {
                for (x in imgW / 2 until imgW - 12) pixels[y * imgW + x] = 0xFF81B64C.toInt()
            }
        }

        val tileSide = boardSide / 8f
        val templatesByType = PieceTemplates.allTemplates.filter { it.style == style }.associateBy { it.type }

        for (row in 0..7) {
            for (col in 0..7) {
                val x0 = (boardLeft + col * tileSide).roundToInt()
                val y0 = (boardTop + row * tileSide).roundToInt()
                val x1 = (boardLeft + (col + 1) * tileSide).roundToInt()
                val y1 = (boardTop + (row + 1) * tileSide).roundToInt()

                val isLight = ((row + col) and 1) == 0
                var sqColor = if (isLight) lightColor else darkColor
                if (highlightFromRowCol == (row to col) || highlightToRowCol == (row to col)) {
                    sqColor = blendRgb(sqColor, 0xFFF5F682.toInt(), 0.50f)
                }

                for (y in y0 until y1) {
                    for (x in x0 until x1) {
                        pixels[y * imgW + x] = sqColor
                    }
                }

                if (drawCornerLabels) {
                    val labelColor = if (isLight) darkColor else lightColor
                    if (col == 0) {
                        for (ly in y0 + 4 until min(y1, y0 + 11)) {
                            for (lx in x0 + 4 until min(x1, x0 + 9)) pixels[ly * imgW + lx] = labelColor
                        }
                    }
                    if (row == 7) {
                        for (ly in max(y0, y1 - 10) until y1 - 3) {
                            for (lx in max(x0, x1 - 9) until x1 - 3) pixels[ly * imgW + lx] = labelColor
                        }
                    }
                }

                if (legalDotRowCol == (row to col)) {
                    val cx = (x0 + x1) / 2f
                    val cy = (y0 + y1) / 2f
                    val r = tileSide * 0.14f
                    for (y in y0 until y1) {
                        for (x in x0 until x1) {
                            val dx = x - cx
                            val dy = y - cy
                            if (dx * dx + dy * dy <= r * r) {
                                pixels[y * imgW + x] = blendRgb(pixels[y * imgW + x], 0xFF000000.toInt(), 0.14f)
                            }
                        }
                    }
                }

                val file = if (isFlipped) 7 - col else col
                val rank = if (isFlipped) row else 7 - row
                val piece = position.pieceAt(file, rank) ?: continue

                val tmpl = templatesByType[piece.type]!!
                val fill = if (piece.color == PieceColor.WHITE) 0xFFFFFFFF.toInt() else 0xFF383632.toInt()
                val outline = if (piece.color == PieceColor.WHITE) 0xFF2D2B28.toInt() else 0xFF171614.toInt()

                // Paint bbox-aligned piece with 1px dark outline inside square
                val padX = tileSide * (if (piece.type == PieceType.PAWN) 0.24f else 0.14f)
                val padTop = tileSide * (if (piece.type == PieceType.PAWN) 0.24f else 0.11f)
                val padBot = tileSide * 0.11f
                val pw = (tileSide - 2 * padX).coerceAtLeast(1f)
                val ph = (tileSide - padTop - padBot).coerceAtLeast(1f)

                val pLeft = x0 + padX
                val pTop = y0 + padTop
                val inside = BooleanArray((x1 - x0) * (y1 - y0))
                val tw = x1 - x0
                for (y in y0 until y1) {
                    val v = ((y - pTop) / ph * 31f).roundToInt()
                    if (v !in 0..31) continue
                    for (x in x0 until x1) {
                        val u = ((x - pLeft) / pw * 31f).roundToInt()
                        if (u !in 0..31) continue
                        if (tmpl.mask32[v * 32 + u] > 0.5f) {
                            inside[(y - y0) * tw + (x - x0)] = true
                        }
                    }
                }
                for (y in y0 + 1 until y1 - 1) {
                    for (x in x0 + 1 until x1 - 1) {
                        val idx = (y - y0) * tw + (x - x0)
                        if (inside[idx]) {
                            val isEdge = !inside[idx - 1] || !inside[idx + 1] || !inside[idx - tw] || !inside[idx + tw]
                            pixels[y * imgW + x] = if (isEdge) outline else fill
                        }
                    }
                }
            }
        }
        return PixelImage(imgW, imgH, pixels)
    }

    @Test
    fun autoBoardDetectorFindsLowContrastInsetAndLandscapeBoards() {
        val pos = ChessPosition.fromFen("r2q1rk1/pp2ppbp/2np1np1/2p5/2B1P3/2NP1N2/PPPQ1PPP/R1B2RK1 w - - 0 9")

        // 1. Portrait 1080x2400 Chess.com-style Dark Mode with bright UI chrome, eval bar, and inset board
        val portraitDark = renderIndependentScreenshot(
            imgW = 1080,
            imgH = 2400,
            boardLeft = 28,
            boardTop = 620,
            boardSide = 1024,
            position = pos,
            isFlipped = false,
            lightColor = 0xFF4B4847.toInt(),
            darkColor = 0xFF312E2B.toInt(),
            compactPawnScale = true,
            rightFacingKnight = false,
            drawShadowsAndGradients = true,
            checkRowCol = 0 to 6,
            legalDotRowCol = 4 to 3
        )
        val detectedDark = AutoBoardDetector.detectBoard(portraitDark)
        assertNotNull("Expected dark-mode 1080x2400 board to be detected", detectedDark)
        val cDark = detectedDark!!.crop
        assertTrue("Dark left diff: ${cDark.leftPx} vs 28", abs(cDark.leftPx - 28) <= 14)
        assertTrue("Dark top diff: ${cDark.topPx} vs 620", abs(cDark.topPx - 620) <= 14)
        assertTrue("Dark side diff: ${cDark.sidePx} vs 1024", abs(cDark.sidePx - 1024) <= 18)

        // 2. Landscape 960x540 web/tablet board on the left with low-contrast Slate squares + move list on right
        val landscapeSlate = renderIndependentScreenshot(
            imgW = 960,
            imgH = 540,
            boardLeft = 40,
            boardTop = 44,
            boardSide = 456,
            position = pos,
            isFlipped = false,
            lightColor = 0xFFDEE3E6.toInt(),
            darkColor = 0xFF8CA2AD.toInt(),
            compactPawnScale = false,
            rightFacingKnight = true,
            drawShadowsAndGradients = true
        )
        val detectedLandscape = AutoBoardDetector.detectBoard(landscapeSlate)
        assertNotNull("Expected landscape slate board to be detected", detectedLandscape)
        val cLand = detectedLandscape!!.crop
        assertTrue("Landscape left diff: ${cLand.leftPx} vs 40", abs(cLand.leftPx - 40) <= 10)
        assertTrue("Landscape top diff: ${cLand.topPx} vs 44", abs(cLand.topPx - 44) <= 10)
        assertTrue("Landscape side diff: ${cLand.sidePx} vs 456", abs(cLand.sidePx - 456) <= 12)
    }

    @Test
    fun recognizerHandlesIndependentPiecesShadowsGradientsAndOffsetCrop() {
        val pos = ChessPosition.fromFen("r2q1rk1/pp2ppbp/2np1np1/2p5/2B1P3/2NP1N2/PPPQ1PPP/R1B2RK1 w - - 0 9")
        val img = renderIndependentScreenshot(
            imgW = 1080,
            imgH = 2400,
            boardLeft = 0,
            boardTop = 640,
            boardSide = 1080,
            position = pos,
            isFlipped = false,
            lightColor = 0xFFEEEED2.toInt(),
            darkColor = 0xFF769656.toInt(),
            compactPawnScale = true,
            rightFacingKnight = false,
            drawShadowsAndGradients = true,
            highlightFromRowCol = 7 to 4,
            highlightToRowCol = 7 to 6,
            legalDotRowCol = 4 to 3
        )
        val recognizer = TemplateBoardRecognizer()
        val detected = recognizer.detectBoard(img)
        assertNotNull(detected)

        // Also simulate a slightly sloppy (+4px, -3px, +6px) manual crop box
        val sloppyCrop = BoardCropRegion(
            leftPx = (detected!!.crop.leftPx + 4).coerceAtLeast(0),
            topPx = (detected.crop.topPx - 3).coerceAtLeast(0),
            sidePx = (detected.crop.sidePx - 6).coerceAtLeast(64)
        )
        val result = recognizer.recognizeBoard(img, sloppyCrop)
        val recovered = result.toBoardArray()
        for (sq in 0..63) {
            assertEquals("Mismatch at ${Square.toAlgebraic(sq)}", pos.pieceAt(sq), recovered[sq])
        }
    }

    @Test
    fun recognizerHandlesDimmedScreenRightKnightAndRedCheckGlow() {
        val pos = ChessPosition.fromFen("4rrk1/1p3ppp/p1n2q2/3p4/1b1P4/1QN1PN2/PP3PPP/R3KB1R w KQ - 0 14")
        val img = renderIndependentScreenshot(
            imgW = 720,
            imgH = 1520,
            boardLeft = 16,
            boardTop = 360,
            boardSide = 688,
            position = pos,
            isFlipped = false,
            lightColor = 0xFFD9C096.toInt(),
            darkColor = 0xFF9C724E.toInt(),
            compactPawnScale = true,
            rightFacingKnight = true,
            drawShadowsAndGradients = true,
            checkRowCol = 7 to 4,
            dimFactor = 0.72f
        )
        val recognizer = TemplateBoardRecognizer()
        val detected = recognizer.detectBoard(img)
        assertNotNull(detected)
        val result = recognizer.recognizeBoard(img, detected!!.crop)
        val recovered = result.toBoardArray()
        for (sq in 0..63) {
            assertEquals("Mismatch at ${Square.toAlgebraic(sq)}", pos.pieceAt(sq), recovered[sq])
        }
    }

    @Test
    fun recognizerHandlesAlphaSpikyQueenLichessKingMergedRookWoodGrainAndBlur() {
        // Sharp test covering fonts NOT shaped like Neo: pointy ball-less Queen, twin-lobe King,
        // merged-merlon Rook, thick wood-grain noise (+-11), slight blur, and outer board frame.
        val pos = ChessPosition.fromFen("r3k2r/1ppqbppp/p1np1n2/4p3/2B1P3/2NP1N2/PPPQ1PPP/R1B2RK1 w kq - 2 8")
        val raw = renderVariantAlphaWoodScreenshot(
            imgW = 1080,
            imgH = 2340,
            boardLeft = 36,
            boardTop = 580,
            boardSide = 1008,
            position = pos
        )
        val recognizer = TemplateBoardRecognizer()
        val detected = recognizer.detectBoard(raw)
        assertNotNull("Expected wood-grain framed board to be detected", detected)
        val c = detected!!.crop
        assertTrue("Frame left diff: ${c.leftPx} vs 36", abs(c.leftPx - 36) <= 14)
        assertTrue("Frame top diff: ${c.topPx} vs 580", abs(c.topPx - 580) <= 14)
        assertTrue("Frame side diff: ${c.sidePx} vs 1008", abs(c.sidePx - 1008) <= 18)

        val result = recognizer.recognizeBoard(raw, c)
        val recovered = result.toBoardArray()
        for (sq in 0..63) {
            assertEquals("Wood/Alpha mismatch at ${Square.toAlgebraic(sq)}", pos.pieceAt(sq), recovered[sq])
        }
    }

    @Test
    fun recognizerHandlesPaleWhiteSquaresHeavyInnerDetailAndCompression() {
        // Near-white light squares (#F7F7F5) where white piece interiors nearly equal square RGB,
        // heavy internal white strokes on black pieces, plus screenshot resampling softness & edge noise.
        val pos = ChessPosition.fromFen("rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq e3 0 1")
        val raw = renderIndependentScreenshot(
            imgW = 1080,
            imgH = 2280,
            boardLeft = 0,
            boardTop = 520,
            boardSide = 1080,
            position = pos,
            isFlipped = false,
            lightColor = 0xFFF7F7F5.toInt(),
            darkColor = 0xFF8CA2AD.toInt(),
            compactPawnScale = true,
            rightFacingKnight = false,
            drawShadowsAndGradients = true,
            highlightFromRowCol = 6 to 4,
            highlightToRowCol = 4 to 4
        )
        // Paint heavy internal light highlights across black pieces + subtle JPEG-like pixel quantization noise
        val w = raw.width
        val h = raw.height
        val noisy = raw.argb.copyOf()
        val tileSide = 1080f / 8f
        for (row in 0..7) {
            for (col in 0..7) {
                val p = pos.pieceAt(col, 7 - row) ?: continue
                if (p.color == PieceColor.BLACK) {
                    val x0 = (col * tileSide).roundToInt()
                    val y0 = (520 + row * tileSide).roundToInt()
                    val bw = tileSide.roundToInt()
                    // Draw chunky white cburnett-style interior bands (~20% of piece area)
                    for (py in (y0 + (bw * 0.34f).toInt())..(y0 + (bw * 0.42f).toInt())) {
                        for (px in (x0 + (bw * 0.34f).toInt())..(x0 + (bw * 0.66f).toInt())) {
                            noisy[py * w + px] = 0xFFECEAE4.toInt()
                        }
                    }
                    for (py in (y0 + (bw * 0.68f).toInt())..(y0 + (bw * 0.74f).toInt())) {
                        for (px in (x0 + (bw * 0.30f).toInt())..(x0 + (bw * 0.70f).toInt())) {
                            noisy[py * w + px] = 0xFFECEAE4.toInt()
                        }
                    }
                }
            }
        }
        val blurred = noisy.copyOf()
        for (y in 521 until 520 + 1079) {
            for (x in 1 until w - 1) {
                val c = noisy[y * w + x]
                val l = noisy[y * w + x - 1]
                val r = noisy[y * w + x + 1]
                val rr = (((c ushr 16) and 0xFF) * 2 + ((l ushr 16) and 0xFF) + ((r ushr 16) and 0xFF)) / 4
                val gg = (((c ushr 8) and 0xFF) * 2 + ((l ushr 8) and 0xFF) + ((r ushr 8) and 0xFF)) / 4
                val bb = ((c and 0xFF) * 2 + (l and 0xFF) + (r and 0xFF)) / 4
                blurred[y * w + x] = (0xFF shl 24) or (rr shl 16) or (gg shl 8) or bb
            }
        }
        val testImg = PixelImage(w, h, blurred)
        val recognizer = TemplateBoardRecognizer()
        val detected = recognizer.detectBoard(testImg)
        assertNotNull(detected)
        val result = recognizer.recognizeBoard(testImg, detected!!.crop)
        assertEquals(PieceColor.BLACK, result.suggestedSideToMove)
        val recovered = result.toBoardArray()
        for (sq in 0..63) {
            assertEquals("Pale/Compressed mismatch at ${Square.toAlgebraic(sq)}", pos.pieceAt(sq), recovered[sq])
        }
    }

    @Test
    fun recognizerDistinguishesChessComNeoBishopsFromKingsOnEndgameAndFullBoard() {
        val fens = listOf(
            "6QN/Bk6/2pb4/1p1p4/4b2p/PBP5/1P3P2/R1K5 w - - 0 1",
            "r1bqk2r/pppp1ppp/2n2n2/2b1p3/2B1P3/3P1N2/PPP2PPP/RNBQK2R w KQkq - 0 5"
        )
        val recognizer = TemplateBoardRecognizer()
        for ((idx, fen) in fens.withIndex()) {
            val pos = ChessPosition.fromFen(fen)
            val img = renderSyntheticMobileScreenshot(
                imgW = 1080,
                imgH = 2400,
                boardLeft = 0,
                boardTop = 700,
                boardSide = 1080,
                position = pos,
                isFlipped = idx == 1,
                lightColor = 0xFFEEEED2.toInt(),
                darkColor = 0xFF769656.toInt(),
                drawCornerLabels = true,
                highlightFromRowCol = 0 to 2,
                highlightToRowCol = 1 to 1,
                style = PieceTemplates.Style.CHESSCOM_NEO
            )
            val detected = recognizer.detectBoard(img)
            assertNotNull("Failed detection on board #$idx", detected)
            val result = recognizer.recognizeBoard(img, detected!!.crop)
            assertEquals("Orientation mismatch on board #$idx", idx == 1, result.orientationFlipped)
            val recovered = result.toBoardArray()
            for (sq in 0..63) {
                assertEquals("ChessComNeo mismatch at ${Square.toAlgebraic(sq)} on board #$idx", pos.pieceAt(sq), recovered[sq])
            }
        }
    }

    @Test
    fun recognizerHandlesVerticalWoodGrainAndHollowCyanHighlightFramesOnFlippedLandscapeBoard() {
        val pos = ChessPosition.fromFen("5r1k/ppb3pp/2p3q1/3p1r2/1P1PpPP1/P3P3/2PN2K1/R2Q1R2 b - - 0 1")
        val raw = renderIndependentScreenshot(
            imgW = 2200,
            imgH = 990,
            boardLeft = 267,
            boardTop = 43,
            boardSide = 897,
            position = pos,
            isFlipped = true,
            lightColor = 0xFFC9AC77.toInt(),
            darkColor = 0xFF835833.toInt(),
            compactPawnScale = true,
            rightFacingKnight = false,
            drawShadowsAndGradients = true
        )
        // Add realistic vertical walnut wood grain streaks across all squares + hollow cyan border boxes on g3 (2,1) & g4 (3,1)
        val w = raw.width
        val h = raw.height
        val px = raw.argb.copyOf()
        val tileSide = 897f / 8f
        for (row in 0..7) {
            for (col in 0..7) {
                val x0 = (267 + col * tileSide).roundToInt()
                val y0 = (43 + row * tileSide).roundToInt()
                val x1 = (267 + (col + 1) * tileSide).roundToInt()
                val y1 = (43 + (row + 1) * tileSide).roundToInt()
                for (y in y0 until y1) {
                    for (x in x0 until x1) {
                        val cur = px[y * w + x]
                        val luma = PixelImage.rgbLuma(cur)
                        // Apply vertical wood grain only to background pixels (not dark piece strokes or white fills)
                        if (luma in 95f..218f) {
                            val grain = (sin(x * 0.42 + row * 1.1) * 14.0).roundToInt()
                            val r = (((cur ushr 16) and 0xFF) + grain).coerceIn(0, 255)
                            val g = (((cur ushr 8) and 0xFF) + grain).coerceIn(0, 255)
                            val b = ((cur and 0xFF) + grain).coerceIn(0, 255)
                            px[y * w + x] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                        }
                    }
                }
                if ((row == 2 && col == 1) || (row == 3 && col == 1)) {
                    val bw = max(3, (tileSide * 0.055f).roundToInt())
                    val cyan = 0xFF40D9FA.toInt()
                    for (y in y0 until y1) {
                        for (x in x0 until x1) {
                            if (y < y0 + bw || y >= y1 - bw || x < x0 + bw || x >= x1 - bw) {
                                px[y * w + x] = cyan
                            }
                        }
                    }
                }
            }
        }
        val woodImg = PixelImage(w, h, px)
        val recognizer = TemplateBoardRecognizer()
        val detected = recognizer.detectBoard(woodImg)
        assertNotNull("Expected landscape walnut wood board to be detected", detected)
        val result = recognizer.recognizeBoard(woodImg, detected!!.crop)
        assertTrue("Expected flipped Black-bottom orientation", result.orientationFlipped)
        assertEquals("Hollow cyan box on White Pawn g4 implies Black to move", PieceColor.BLACK, result.suggestedSideToMove)
        val recovered = result.toBoardArray()
        for (sq in 0..63) {
            assertEquals("Vertical wood mismatch at ${Square.toAlgebraic(sq)}", pos.pieceAt(sq), recovered[sq])
        }
    }

    private fun renderVariantAlphaWoodScreenshot(
        imgW: Int,
        imgH: Int,
        boardLeft: Int,
        boardTop: Int,
        boardSide: Int,
        position: ChessPosition
    ): PixelImage {
        val pixels = IntArray(imgW * imgH) { 0xFF1D1B19.toInt() }
        // Decorative wooden border frame (16px wide around board)
        val fx0 = (boardLeft - 16).coerceAtLeast(0)
        val fy0 = (boardTop - 16).coerceAtLeast(0)
        val fx1 = (boardLeft + boardSide + 16).coerceAtMost(imgW)
        val fy1 = (boardTop + boardSide + 16).coerceAtMost(imgH)
        for (y in fy0 until fy1) {
            for (x in fx0 until fx1) pixels[y * imgW + x] = 0xFF4A3423.toInt()
        }

        // Clocks and action tray outside board
        for (y in 80 until 210) {
            for (x in 40 until imgW - 40) pixels[y * imgW + x] = 0xFFEEEED2.toInt()
        }
        for (y in imgH - 280 until imgH - 60) {
            for (x in 60 until imgW - 60) pixels[y * imgW + x] = 0xFF3E3B37.toInt()
        }

        val tileSide = boardSide / 8f
        for (row in 0..7) {
            for (col in 0..7) {
                val x0 = (boardLeft + col * tileSide).roundToInt()
                val y0 = (boardTop + row * tileSide).roundToInt()
                val x1 = (boardLeft + (col + 1) * tileSide).roundToInt()
                val y1 = (boardTop + (row + 1) * tileSide).roundToInt()
                val isLight = ((row + col) and 1) == 0
                val baseSq = if (isLight) 0xFFD9BB8B.toInt() else 0xFFA27347.toInt()

                for (y in y0 until y1) {
                    val grain = ((sin(y * 0.45 + col * 1.3) * 9.0) + ((y * 17 + row * 7) % 7 - 3)).roundToInt()
                    for (x in x0 until x1) {
                        val r = (((baseSq ushr 16) and 0xFF) + grain).coerceIn(0, 255)
                        val g = (((baseSq ushr 8) and 0xFF) + grain).coerceIn(0, 255)
                        val b = ((baseSq and 0xFF) + grain).coerceIn(0, 255)
                        pixels[y * imgW + x] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                    }
                }

                val piece = position.pieceAt(col, 7 - row) ?: continue
                val tw = x1 - x0
                val th = y1 - y0
                val isWhite = piece.color == PieceColor.WHITE
                val fill = if (isWhite) 0xFFFAF6EE.toInt() else 0xFF282420.toInt()
                val stroke = if (isWhite) 0xFF231F1B.toInt() else 0xFF14110E.toInt()
                val edgeR = max(1, (tw * 0.024f).roundToInt())

                fun inAlphaPiece(ux: Float, uy: Float): Boolean {
                    return when (piece.type) {
                        PieceType.PAWN -> {
                            val dH = sqrt((ux - 0.50f) * (ux - 0.50f) + (uy - 0.31f) * (uy - 0.31f))
                            val hw = when {
                                uy < 0.42f || uy > 0.87f -> -1f
                                uy < 0.48f -> 0.16f
                                uy < 0.77f -> 0.115f + ((uy - 0.48f) / 0.29f) * 0.145f
                                else -> 0.265f
                            }
                            dH <= 0.12f || (hw > 0f && abs(ux - 0.50f) <= hw)
                        }
                        PieceType.ROOK -> {
                            // Slightly bridged merlon bottoms + flat sturdy turret
                            (uy in 0.16f..0.24f && (ux in 0.25f..0.38f || ux in 0.435f..0.565f || ux in 0.62f..0.75f)) ||
                                (uy in 0.23f..0.36f && ux in 0.25f..0.75f) ||
                                (uy in 0.36f..0.74f && abs(ux - 0.50f) <= 0.175f) ||
                                (uy in 0.74f..0.89f && abs(ux - 0.50f) <= 0.27f)
                        }
                        PieceType.KNIGHT -> {
                            val ear = pointInTri(ux, uy, 0.39f, 0.19f, 0.45f, 0.105f, 0.52f, 0.19f)
                            val body = uy in 0.19f..0.78f && run {
                                val t = (uy - 0.19f) / 0.59f
                                val rb = 0.53f + sin(t * Math.PI * 0.60).toFloat() * 0.27f
                                val lb = when {
                                    t < 0.29f -> 0.37f - (t / 0.29f) * 0.20f
                                    t < 0.44f -> 0.17f + ((t - 0.29f) / 0.15f) * 0.10f
                                    t < 0.56f -> 0.35f + ((t - 0.44f) / 0.12f) * 0.12f
                                    else -> 0.45f - ((t - 0.56f) / 0.44f) * 0.21f
                                }
                                ux in lb..rb
                            }
                            val base = uy in 0.78f..0.89f && ux in 0.22f..0.78f
                            ear || body || base
                        }
                        PieceType.BISHOP -> {
                            val dTip = sqrt((ux - 0.50f) * (ux - 0.50f) + (uy - 0.15f) * (uy - 0.15f))
                            val body = uy in 0.20f..0.69f && run {
                                val t = (uy - 0.20f) / 0.49f
                                val hw = if (t < 0.38f) 0.045f + sin((t / 0.38f) * Math.PI * 0.5).toFloat() * 0.14f else 0.185f * (1f - 0.50f * (t - 0.38f) / 0.62f)
                                abs(ux - 0.50f) <= hw
                            }
                            val base = uy in 0.69f..0.89f && abs(ux - 0.50f) <= (0.145f + (uy - 0.69f) * 0.65f)
                            dTip <= 0.048f || body || base
                        }
                        PieceType.QUEEN -> {
                            // Pointy Alpha crown (NO spherical tip balls!)
                            val s0 = pointInTri(ux, uy, 0.13f, 0.26f, 0.20f, 0.26f, 0.31f, 0.54f) ||
                                pointInTri(ux, uy, 0.13f, 0.26f, 0.25f, 0.74f, 0.31f, 0.54f)
                            val s4 = pointInTri(ux, uy, 0.87f, 0.26f, 0.80f, 0.26f, 0.69f, 0.54f) ||
                                pointInTri(ux, uy, 0.87f, 0.26f, 0.75f, 0.74f, 0.69f, 0.54f)
                            val s1 = pointInTri(ux, uy, 0.305f, 0.18f, 0.365f, 0.18f, 0.43f, 0.53f) ||
                                pointInTri(ux, uy, 0.305f, 0.18f, 0.29f, 0.55f, 0.43f, 0.53f)
                            val s3 = pointInTri(ux, uy, 0.695f, 0.18f, 0.635f, 0.18f, 0.57f, 0.53f) ||
                                pointInTri(ux, uy, 0.695f, 0.18f, 0.71f, 0.55f, 0.57f, 0.53f)
                            val s2 = pointInTri(ux, uy, 0.47f, 0.135f, 0.53f, 0.135f, 0.56f, 0.54f) ||
                                pointInTri(ux, uy, 0.47f, 0.135f, 0.44f, 0.54f, 0.56f, 0.54f)
                            val bowl = uy in 0.52f..0.76f && abs(ux - 0.50f) <= 0.255f
                            val base = uy in 0.76f..0.89f && abs(ux - 0.50f) <= 0.275f
                            s0 || s1 || s2 || s3 || s4 || bowl || base
                        }
                        PieceType.KING -> {
                            // Shorter cross + twin Lichess rounded shoulder domes
                            val cross = (uy in 0.115f..0.285f && abs(ux - 0.50f) <= 0.03f) ||
                                (uy in 0.16f..0.215f && abs(ux - 0.50f) <= 0.08f)
                            val leftLobe = ((ux - 0.36f) / 0.17f).let { it * it } + ((uy - 0.44f) / 0.18f).let { it * it } <= 1f
                            val rightLobe = ((ux - 0.64f) / 0.17f).let { it * it } + ((uy - 0.44f) / 0.18f).let { it * it } <= 1f
                            val body = uy in 0.36f..0.72f && abs(ux - 0.50f) <= (0.28f - (uy - 0.36f) * 0.10f)
                            val base = uy in 0.72f..0.89f && abs(ux - 0.50f) <= 0.275f
                            cross || leftLobe || rightLobe || body || base
                        }
                    }
                }

                val m = BooleanArray(tw * th)
                for (py in 0 until th) {
                    for (px in 0 until tw) {
                        m[py * tw + px] = inAlphaPiece((px + 0.5f) / tw, (py + 0.5f) / th)
                    }
                }
                for (py in 1 until th - 1) {
                    for (px in 1 until tw - 1) {
                        if (!m[py * tw + px]) continue
                        var onBorder = false
                        for (dy in -edgeR..edgeR) {
                            for (dx in -edgeR..edgeR) {
                                if (!m[(py + dy).coerceIn(0, th - 1) * tw + (px + dx).coerceIn(0, tw - 1)]) {
                                    onBorder = true
                                    break
                                }
                            }
                            if (onBorder) break
                        }
                        pixels[(y0 + py) * imgW + (x0 + px)] = if (onBorder) stroke else fill
                    }
                }
            }
        }

        // Mild 3x3 cross blur simulating mobile screenshot resampling / compression softness
        val blurred = pixels.copyOf()
        for (y in fy0 + 1 until fy1 - 1) {
            for (x in fx0 + 1 until fx1 - 1) {
                val c = pixels[y * imgW + x]
                val l = pixels[y * imgW + x - 1]
                val r = pixels[y * imgW + x + 1]
                val u = pixels[(y - 1) * imgW + x]
                val d = pixels[(y + 1) * imgW + x]
                val rr = ((((c ushr 16) and 0xFF) * 4 + ((l ushr 16) and 0xFF) + ((r ushr 16) and 0xFF) + ((u ushr 16) and 0xFF) + ((d ushr 16) and 0xFF)) / 8)
                val gg = ((((c ushr 8) and 0xFF) * 4 + ((l ushr 8) and 0xFF) + ((r ushr 8) and 0xFF) + ((u ushr 8) and 0xFF) + ((d ushr 8) and 0xFF)) / 8)
                val bb = (((c and 0xFF) * 4 + (l and 0xFF) + (r and 0xFF) + (u and 0xFF) + (d and 0xFF)) / 8)
                blurred[y * imgW + x] = (0xFF shl 24) or (rr shl 16) or (gg shl 8) or bb
            }
        }
        return PixelImage(imgW, imgH, blurred)
    }

    private fun renderIndependentScreenshot(
        imgW: Int,
        imgH: Int,
        boardLeft: Int,
        boardTop: Int,
        boardSide: Int,
        position: ChessPosition,
        isFlipped: Boolean,
        lightColor: Int,
        darkColor: Int,
        compactPawnScale: Boolean,
        rightFacingKnight: Boolean,
        drawShadowsAndGradients: Boolean,
        highlightFromRowCol: Pair<Int, Int>? = null,
        highlightToRowCol: Pair<Int, Int>? = null,
        checkRowCol: Pair<Int, Int>? = null,
        legalDotRowCol: Pair<Int, Int>? = null,
        dimFactor: Float = 1.0f
    ): PixelImage {
        val pixels = IntArray(imgW * imgH) { 0xFF21201E.toInt() }

        // Heavy real-app chrome: top nav bar, player banner, eval strip, bottom nav + move list
        for (y in 0 until min(imgH, (imgH * 0.06f).roundToInt())) {
            for (x in 0 until imgW) pixels[y * imgW + x] = 0xFF33302D.toInt()
        }
        val headerBot = (boardTop - (boardSide * 0.04f).roundToInt()).coerceAtLeast(0)
        val headerTop = (headerBot - (boardSide * 0.14f).roundToInt()).coerceAtLeast(0)
        for (y in headerTop until headerBot) {
            val isStripe = ((y - headerTop) / max(8, boardSide / 48)) % 2 == 0
            val col = if (isStripe) 0xFF2E2C29.toInt() else 0xFFDADADA.toInt()
            for (x in 24 until imgW - 24) pixels[y * imgW + x] = col
        }
        val footerTop = (boardTop + boardSide + (boardSide * 0.04f).roundToInt()).coerceAtMost(imgH)
        val footerBot = (footerTop + (boardSide * 0.25f).roundToInt()).coerceAtMost(imgH)
        for (y in footerTop until footerBot) {
            val col = if ((y / 26) % 2 == 0) 0xFF3B3834.toInt() else 0xFF81B64C.toInt()
            for (x in 16 until imgW - 16) pixels[y * imgW + x] = col
        }
        if (imgW - (boardLeft + boardSide) > 120) {
            for (y in boardTop until boardTop + boardSide) {
                val isStripe = (y / 28) % 2 == 0
                for (x in boardLeft + boardSide + 24 until imgW - 20) {
                    pixels[y * imgW + x] = if (isStripe) 0xFF32302D.toInt() else 0xFFEEEEEE.toInt()
                }
            }
        }

        val tileSide = boardSide / 8f
        for (row in 0..7) {
            for (col in 0..7) {
                val x0 = (boardLeft + col * tileSide).roundToInt()
                val y0 = (boardTop + row * tileSide).roundToInt()
                val x1 = (boardLeft + (col + 1) * tileSide).roundToInt()
                val y1 = (boardTop + (row + 1) * tileSide).roundToInt()

                val isLight = ((row + col) and 1) == 0
                var sqColor = if (isLight) lightColor else darkColor
                if (highlightFromRowCol == (row to col) || highlightToRowCol == (row to col)) {
                    sqColor = blendRgb(sqColor, 0xFFF5F682.toInt(), 0.48f)
                }

                val cx = (x0 + x1) * 0.5f
                val cy = (y0 + y1) * 0.5f
                val tw = x1 - x0
                val th = y1 - y0
                for (y in y0 until y1) {
                    for (x in x0 until x1) {
                        var px = sqColor
                        if (checkRowCol == (row to col)) {
                            val d = sqrt(((x - cx) / (tw * 0.52f)).let { it * it } + ((y - cy) / (th * 0.52f)).let { it * it })
                            val alpha = (1f - d).coerceIn(0f, 1f) * 0.85f
                            if (alpha > 0.02f) px = blendRgb(px, 0xFFE62820.toInt(), alpha)
                        }
                        if (legalDotRowCol == (row to col)) {
                            val dist = sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy))
                            if (dist <= tileSide * 0.15f) px = blendRgb(px, 0xFF000000.toInt(), 0.16f)
                        }
                        pixels[y * imgW + x] = px
                    }
                }

                // Realistic corner glyphs (a-h, 1-8)
                val labelColor = if (isLight) darkColor else lightColor
                if (col == 0) {
                    val gw = max(3, (tileSide * 0.08f).roundToInt())
                    val gh = max(5, (tileSide * 0.14f).roundToInt())
                    for (ly in y0 + 4 until min(y1, y0 + 4 + gh)) {
                        for (lx in x0 + 4 until min(x1, x0 + 4 + gw)) pixels[ly * imgW + lx] = labelColor
                    }
                }
                if (row == 7) {
                    val gw = max(3, (tileSide * 0.08f).roundToInt())
                    val gh = max(5, (tileSide * 0.13f).roundToInt())
                    for (ly in max(y0, y1 - 4 - gh) until y1 - 3) {
                        for (lx in max(x0, x1 - 4 - gw) until x1 - 3) pixels[ly * imgW + lx] = labelColor
                    }
                }

                val file = if (isFlipped) 7 - col else col
                val rank = if (isFlipped) row else 7 - row
                val piece = position.pieceAt(file, rank) ?: continue

                drawIndependentStauntonPiece(
                    pixels = pixels,
                    imgW = imgW,
                    x0 = x0,
                    y0 = y0,
                    tileW = tw,
                    tileH = th,
                    piece = piece,
                    compactPawnScale = compactPawnScale,
                    rightFacingKnight = rightFacingKnight,
                    drawShadowsAndGradients = drawShadowsAndGradients
                )
            }
        }

        if (dimFactor < 0.99f) {
            for (i in pixels.indices) {
                val p = pixels[i]
                val r = (((p ushr 16) and 0xFF) * dimFactor).roundToInt().coerceIn(0, 255)
                val g = (((p ushr 8) and 0xFF) * dimFactor).roundToInt().coerceIn(0, 255)
                val b = ((p and 0xFF) * dimFactor).roundToInt().coerceIn(0, 255)
                pixels[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        return PixelImage(imgW, imgH, pixels)
    }

    private fun drawIndependentStauntonPiece(
        pixels: IntArray,
        imgW: Int,
        x0: Int,
        y0: Int,
        tileW: Int,
        tileH: Int,
        piece: Piece,
        compactPawnScale: Boolean,
        rightFacingKnight: Boolean,
        drawShadowsAndGradients: Boolean
    ) {
        val strokeThickness = max(0.024f, 1.4f / max(1, min(tileW, tileH)))
        val isWhite = piece.color == PieceColor.WHITE

        // Drop shadow oval near plinth
        if (drawShadowsAndGradients) {
            for (py in (y0 + (tileH * 0.80f).toInt()) until (y0 + (tileH * 0.94f).toInt())) {
                val ny = (py - y0).toFloat() / tileH.toFloat()
                val dy = (ny - 0.875f) / 0.045f
                for (px in (x0 + (tileW * 0.16f).toInt()) until (x0 + (tileW * 0.84f).toInt())) {
                    val nx = (px - x0).toFloat() / tileW.toFloat()
                    val dx = (nx - 0.50f) / 0.29f
                    if (dx * dx + dy * dy <= 1f) {
                        pixels[py * imgW + px] = blendRgb(pixels[py * imgW + px], 0xFF000000.toInt(), 0.24f)
                    }
                }
            }
        }

        // Rasterize analytic distance/inside check for realistic Lichess/Chess.com style proportions
        fun insidePiece(uxRaw: Float, uy: Float): Pair<Boolean, Boolean> {
            val ux = if (piece.type == PieceType.KNIGHT && rightFacingKnight) 1f - uxRaw else uxRaw
            return when (piece.type) {
                PieceType.PAWN -> {
                    val headY = if (compactPawnScale) 0.34f else 0.30f
                    val headR = if (compactPawnScale) 0.105f else 0.125f
                    val bodyTop = if (compactPawnScale) 0.45f else 0.43f
                    val dHead = sqrt((ux - 0.50f) * (ux - 0.50f) + (uy - headY) * (uy - headY))
                    val inHead = dHead <= headR
                    val onHeadEdge = abs(dHead - headR) <= strokeThickness
                    val baseY = 0.885f
                    val halfW = when {
                        uy < bodyTop || uy > baseY -> -1f
                        uy < bodyTop + 0.05f -> 0.165f
                        uy < 0.77f -> {
                            val t = (uy - bodyTop - 0.05f) / (0.77f - bodyTop - 0.05f)
                            0.11f + t * t * 0.145f
                        }
                        else -> 0.255f
                    }
                    val dx = abs(ux - 0.50f)
                    val inBody = halfW > 0f && dx <= halfW
                    val onBodyEdge = inBody && (abs(dx - halfW) <= strokeThickness || uy <= bodyTop + strokeThickness || uy >= baseY - strokeThickness)
                    (inHead || inBody) to (onHeadEdge || onBodyEdge)
                }

                PieceType.ROOK -> {
                    val inMerlons = uy in 0.165f..0.25f && (ux in 0.24f..0.355f || ux in 0.44f..0.56f || ux in 0.645f..0.76f)
                    val inCap = uy in 0.24f..0.355f && ux in 0.24f..0.76f
                    val inCollar = uy in 0.355f..0.415f && abs(ux - 0.50f) <= (0.26f - (uy - 0.355f) / 0.06f * 0.10f)
                    val inShaft = uy in 0.415f..0.745f && abs(ux - 0.50f) <= (0.16f + (uy - 0.415f) / 0.33f * 0.03f)
                    val inBase = uy in 0.745f..0.89f && abs(ux - 0.50f) <= 0.275f
                    val inside = inMerlons || inCap || inCollar || inShaft || inBase
                    val bandLine = inside && (abs(uy - 0.415f) <= strokeThickness * 0.7f || abs(uy - 0.745f) <= strokeThickness * 0.7f)
                    inside to bandLine
                }

                PieceType.KNIGHT -> {
                    // Realistic curved Staunton Knight silhouette + eye detail
                    val dEar = pointInTri(ux, uy, 0.39f, 0.195f, 0.46f, 0.10f, 0.51f, 0.195f)
                    val inMane = uy in 0.19f..0.79f && run {
                        val t = (uy - 0.19f) / 0.60f
                        val rightBound = 0.52f + sin(t * Math.PI * 0.62).toFloat() * 0.29f
                        val leftBound = when {
                            t < 0.28f -> 0.38f - (t / 0.28f) * 0.21f // forehead down to snout
                            t < 0.43f -> 0.17f + ((t - 0.28f) / 0.15f) * 0.08f // nose curve
                            t < 0.55f -> 0.33f + ((t - 0.43f) / 0.12f) * 0.13f // chin concavity under muzzle!
                            else -> 0.45f - ((t - 0.55f) / 0.45f) * 0.22f // chest flare down to base
                        }
                        ux in leftBound..rightBound
                    }
                    val inBase = uy in 0.78f..0.89f && ux in 0.22f..0.78f
                    val inSnoutTip = uy in 0.36f..0.505f && ux in 0.17f..0.36f &&
                        ((ux - 0.27f) * (ux - 0.27f) / 0.01f + (uy - 0.435f) * (uy - 0.435f) / 0.006f <= 1f)
                    val inside = dEar || inMane || inBase || inSnoutTip
                    val eyeDetail = sqrt((ux - 0.35f) * (ux - 0.35f) + (uy - 0.32f) * (uy - 0.32f)) <= 0.025f
                    inside to eyeDetail
                }

                PieceType.BISHOP -> {
                    val dFinial = sqrt((ux - 0.50f) * (ux - 0.50f) + (uy - 0.145f) * (uy - 0.145f))
                    val inFinial = dFinial <= 0.052f
                    val inBody = uy in 0.20f..0.70f && run {
                        val t = (uy - 0.20f) / 0.50f
                        val hw = if (t < 0.40f) {
                            0.045f + sin((t / 0.40f) * Math.PI * 0.5).toFloat() * 0.145f
                        } else {
                            0.19f * (1f - 0.45f * (t - 0.40f) / 0.60f)
                        }
                        abs(ux - 0.50f) <= hw
                    }
                    val inBase = uy in 0.695f..0.89f && abs(ux - 0.50f) <= (0.14f + (uy - 0.695f) / 0.195f * 0.13f)
                    val inside = inFinial || inBody || inBase
                    val slashDetail = inside && uy in 0.36f..0.54f && abs((ux - 0.42f) - (uy - 0.38f)) <= 0.016f
                    inside to slashDetail
                }

                PieceType.QUEEN -> {
                    val tipX = floatArrayOf(0.14f, 0.335f, 0.50f, 0.665f, 0.86f)
                    val tipY = floatArrayOf(0.285f, 0.195f, 0.155f, 0.195f, 0.285f)
                    var inTips = false
                    for (i in 0..4) {
                        val d = sqrt((ux - tipX[i]) * (ux - tipX[i]) + (uy - tipY[i]) * (uy - tipY[i]))
                        if (d <= 0.041f) inTips = true
                    }
                    val spire0 = pointInTri(ux, uy, 0.135f, 0.295f, 0.27f, 0.72f, 0.31f, 0.535f) ||
                        pointInTri(ux, uy, 0.135f, 0.295f, 0.185f, 0.295f, 0.31f, 0.535f)
                    val spire4 = pointInTri(ux, uy, 0.865f, 0.295f, 0.73f, 0.72f, 0.69f, 0.535f) ||
                        pointInTri(ux, uy, 0.865f, 0.295f, 0.815f, 0.295f, 0.69f, 0.535f)
                    val spire1 = pointInTri(ux, uy, 0.31f, 0.21f, 0.36f, 0.21f, 0.43f, 0.53f) ||
                        pointInTri(ux, uy, 0.31f, 0.21f, 0.29f, 0.55f, 0.43f, 0.53f)
                    val spire3 = pointInTri(ux, uy, 0.69f, 0.21f, 0.64f, 0.21f, 0.57f, 0.53f) ||
                        pointInTri(ux, uy, 0.69f, 0.21f, 0.71f, 0.55f, 0.57f, 0.53f)
                    val spire2 = pointInTri(ux, uy, 0.475f, 0.17f, 0.525f, 0.17f, 0.56f, 0.54f) ||
                        pointInTri(ux, uy, 0.475f, 0.17f, 0.44f, 0.54f, 0.56f, 0.54f)
                    val bowl = uy in 0.51f..0.76f && abs(ux - 0.50f) <= 0.255f
                    val base = uy in 0.76f..0.89f && abs(ux - 0.50f) <= (0.24f + (uy - 0.76f) / 0.13f * 0.04f)
                    val inside = inTips || spire0 || spire1 || spire2 || spire3 || spire4 || bowl || base
                    val collarLine = inside && abs(uy - 0.76f) <= strokeThickness * 0.75f
                    inside to collarLine
                }

                PieceType.KING -> {
                    val inCross = (uy in 0.105f..0.285f && abs(ux - 0.50f) <= 0.032f) ||
                        (uy in 0.155f..0.215f && abs(ux - 0.50f) <= 0.085f)
                    val inLobes = uy in 0.28f..0.72f && run {
                        val t = (uy - 0.28f) / 0.44f
                        val hw = if (t < 0.24f) 0.11f + (t / 0.24f) * 0.195f else 0.305f - ((t - 0.24f) / 0.76f) * 0.06f
                        abs(ux - 0.50f) <= hw
                    }
                    val inBase = uy in 0.71f..0.89f && abs(ux - 0.50f) <= (0.245f + (uy - 0.71f) / 0.18f * 0.04f)
                    val inside = inCross || inLobes || inBase
                    val ribLine = inside && ((uy in 0.32f..0.70f && abs(ux - 0.50f) <= strokeThickness * 0.7f) || abs(uy - 0.715f) <= strokeThickness * 0.7f)
                    inside to ribLine
                }
            }
        }

        val mask = BooleanArray(tileW * tileH)
        val detailMask = BooleanArray(tileW * tileH)
        for (py in 0 until tileH) {
            val uy = (py + 0.5f) / tileH.toFloat()
            for (px in 0 until tileW) {
                val ux = (px + 0.5f) / tileW.toFloat()
                val (ins, det) = insidePiece(ux, uy)
                mask[py * tileW + px] = ins
                detailMask[py * tileW + px] = det
            }
        }

        val outlineColor = if (isWhite) 0xFF312E2B.toInt() else 0xFF151412.toInt()
        val detailColor = if (isWhite) 0xFF44403A.toInt() else 0xFFD9D5CB.toInt()
        val edgeR = max(1, (tileW * 0.022f).roundToInt())

        for (py in 1 until tileH - 1) {
            val fy = py.toFloat() / tileH.toFloat()
            val fill = if (isWhite) {
                if (drawShadowsAndGradients) blendRgb(0xFFFFFFFF.toInt(), 0xFFE2DDD0.toInt(), fy) else 0xFFFFFFFF.toInt()
            } else {
                if (drawShadowsAndGradients) blendRgb(0xFF5D5952.toInt(), 0xFF2E2C28.toInt(), fy) else 0xFF383632.toInt()
            }
            for (px in 1 until tileW - 1) {
                if (!mask[py * tileW + px]) continue
                var onBorder = false
                for (dy in -edgeR..edgeR) {
                    val ny = (py + dy).coerceIn(0, tileH - 1)
                    for (dx in -edgeR..edgeR) {
                        val nx = (px + dx).coerceIn(0, tileW - 1)
                        if (!mask[ny * tileW + nx]) {
                            onBorder = true
                            break
                        }
                    }
                    if (onBorder) break
                }
                pixels[(y0 + py) * imgW + (x0 + px)] = when {
                    onBorder -> outlineColor
                    detailMask[py * tileW + px] -> detailColor
                    else -> fill
                }
            }
        }
    }

    private fun pointInTri(
        px: Float, py: Float,
        x1: Float, y1: Float,
        x2: Float, y2: Float,
        x3: Float, y3: Float
    ): Boolean {
        val d1 = (px - x2) * (y1 - y2) - (x1 - x2) * (py - y2)
        val d2 = (px - x3) * (y2 - y3) - (x2 - x3) * (py - y3)
        val d3 = (px - x1) * (y3 - y1) - (x3 - x1) * (py - y1)
        val hasNeg = (d1 < 0f) || (d2 < 0f) || (d3 < 0f)
        val hasPos = (d1 > 0f) || (d2 > 0f) || (d3 > 0f)
        return !(hasNeg && hasPos)
    }

    private fun blendRgb(bg: Int, fg: Int, alpha: Float): Int {
        val br = (bg ushr 16) and 0xFF
        val bgC = (bg ushr 8) and 0xFF
        val bb = bg and 0xFF
        val fr = (fg ushr 16) and 0xFF
        val fgC = (fg ushr 8) and 0xFF
        val fb = fg and 0xFF
        val r = (br + (fr - br) * alpha).roundToInt().coerceIn(0, 255)
        val g = (bgC + (fgC - bgC) * alpha).roundToInt().coerceIn(0, 255)
        val b = (bb + (fb - bb) * alpha).roundToInt().coerceIn(0, 255)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }
}
