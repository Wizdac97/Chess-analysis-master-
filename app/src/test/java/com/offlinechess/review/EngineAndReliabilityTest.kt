package com.offlinechess.review

import com.offlinechess.review.analysis.MoveClassification
import com.offlinechess.review.analysis.MoveClassifier
import com.offlinechess.review.analysis.MoveEvaluationResult
import com.offlinechess.review.chess.ChessPosition
import com.offlinechess.review.chess.GameStatus
import com.offlinechess.review.chess.PieceColor
import com.offlinechess.review.engine.EngineConfig
import com.offlinechess.review.engine.EngineLine
import com.offlinechess.review.engine.PositionEvaluation
import com.offlinechess.review.engine.StockfishEngine
import com.offlinechess.review.engine.StockfishUciGuard
import com.offlinechess.review.engine.WdlProbabilities
import com.offlinechess.review.pgn.CachedGameReview
import com.offlinechess.review.pgn.PgnParser
import com.offlinechess.review.pgn.SavedGameEntry
import com.offlinechess.review.pgn.SavedGameSource
import com.offlinechess.review.pgn.SavedGamesRepository
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.io.PipedInputStream
import java.io.PipedOutputStream
import java.nio.file.Files
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EngineAndReliabilityTest {

    @Test
    fun positionCommandIncludesHistoryMovesWhenReplayMatchesTarget() {
        val start = ChessPosition.initial()
        val e4 = start.sanToMove("e4")!!
        val p1 = start.applyMove(e4)
        val e5 = p1.sanToMove("e5")!!
        val p2 = p1.applyMove(e5)

        val pair = StockfishUciGuard.buildPositionCommand(
            targetFen = p2.toFen(),
            initialFen = ChessPosition.INITIAL_FEN,
            historyUciMoves = listOf("e2e4", "e7e5")
        )
        assertNotNull(pair)
        assertTrue(
            "Expected move history in UCI position command, got: ${pair!!.second}",
            pair.second.endsWith(" moves e2e4 e7e5")
        )

        // Mismatched history falls back safely to canonical target FEN
        val fallback = StockfishUciGuard.buildPositionCommand(
            targetFen = p2.toFen(),
            initialFen = ChessPosition.INITIAL_FEN,
            historyUciMoves = listOf("d2d4", "d7d5")
        )
        assertNotNull(fallback)
        assertTrue(fallback!!.second.startsWith("position fen "))
        assertTrue(!fallback.second.contains(" moves "))
    }

    @Test
    fun repetitionKeyIgnoresUncapturableEnPassantSquareAndSanToMoveHandlesEmptyParens() {
        val start = ChessPosition.initial()
        val afterE4 = start.applyMove(start.sanToMove("e4")!!)
        // After 1. e4, Black has no pawn on d4/f4 so en passant is not legally capturable
        assertTrue(
            "Uncapturable ep square should normalize to '-' in repetitionKey, got: ${afterE4.repetitionKey()}",
            afterE4.repetitionKey().endsWith(" -")
        )

        // Malformed empty parentheses token must return null rather than throwing StringIndexOutOfBounds
        assertNull(start.sanToMove("()"))
    }

    @Test
    fun strayCloseParenDoesNotTruncatePgnMainline() {
        val pgn = "1. e4 e5 ) 2. Nf3 Nc6 3. Bb5 *"
        val parsed = PgnParser.parseFirst(pgn)
        assertNotNull(parsed)
        assertEquals(listOf("e4", "e5", "Nf3", "Nc6", "Bb5"), parsed!!.mainline.map { it.san })
    }

    @Test
    fun wdlProbabilitiesAndDrawBlunderClassifyAccurately() {
        // WDL expected points for White: 800 win + 0.5 * 150 draw = 0.875
        val wdl = WdlProbabilities(winPerMille = 800, drawPerMille = 150, lossPerMille = 50)
        assertEquals(0.875, wdl.expectedPointsFor(PieceColor.WHITE), 0.0001)
        assertEquals(0.125, wdl.expectedPointsFor(PieceColor.BLACK), 0.0001)

        // Winning position (+700cp, wp ~0.93) blundered into a threefold repetition draw (wp = 0.50)
        val pos = ChessPosition.fromFen("6k1/5ppp/8/8/8/8/5PPP/3Q2K1 w - - 0 40")
        val qd2 = pos.sanToMove("Qd2")!!
        val evalBefore = PositionEvaluation(
            fen = pos.toFen(),
            depth = 16,
            lines = listOf(EngineLine(1, 16, 20, 700, null, WdlProbabilities(950, 40, 10), listOf("d1d8"))),
            bestMoveUci = "d1d8"
        )
        val terminalEval = PositionEvaluation(
            fen = pos.applyMove(qd2).toFen(),
            depth = 99,
            lines = emptyList(),
            bestMoveUci = null
        )
        val result = MoveClassifier.classifyMove(
            ply = 79,
            positionBefore = pos,
            move = qd2,
            san = "Qd2",
            evalBefore = evalBefore,
            evalAfter = terminalEval,
            isBookMove = false,
            gameStatusAfter = GameStatus.THREEFOLD_REPETITION
        )
        assertEquals(MoveClassification.BLUNDER, result.classification)
        assertEquals(0, result.scoreCpWhiteAfter)
        assertEquals(0.5, result.winProbAfterMover, 0.001)
    }

    @Test
    fun savedGamesRepositoryCachesReviewsAndHandlesMalformedJsonWithoutHanging() {
        val tempDir = Files.createTempDirectory("cached_review_test").toFile()
        try {
            val file = File(tempDir, "saved_games_v1.json")
            // Malformed tokens that previously risked non-advancing parser loops
            file.writeText("[,,,]", Charsets.UTF_8)
            val repo = SavedGamesRepository(file)
            assertTrue(repo.loadAll().isEmpty())

            val id = repo.newId()
            val entry = SavedGameEntry(
                id = id,
                title = "Cached Review Game",
                subtitle = "White vs Black • 1-0 • 2 plies",
                source = SavedGameSource.PGN_IMPORT,
                savedAtEpochMs = 5_000L,
                pgn = "1. e4 e5 1-0",
                initialFen = ChessPosition.INITIAL_FEN,
                plyCount = 2,
                whiteAccuracy = 94.5,
                blackAccuracy = 81.2,
                reviewedDepth = 15
            )
            repo.saveOrUpdate(entry)
            val review = CachedGameReview(
                depth = 15,
                engineName = "Stockfish 19",
                evaluations = listOf(
                    MoveEvaluationResult(
                        ply = 1,
                        san = "e4",
                        uci = "e2e4",
                        isWhiteMove = true,
                        classification = MoveClassification.BOOK,
                        winProbBeforeMover = 0.52,
                        winProbAfterMover = 0.52,
                        winProbLoss = 0.0,
                        evalDepth = 15,
                        scoreCpWhiteAfter = 25,
                        mateWhiteAfter = null,
                        bestMoveUci = "e2e4",
                        bestMoveSan = "e4",
                        explanation = "Classic book move.",
                        moveAccuracy = 100.0,
                        bestPvUci = listOf("e2e4", "e7e5"),
                        refutationPvUci = listOf("e7e5")
                    )
                ),
                cpTimeline = mapOf(0 to 20, 1 to 25),
                mateTimeline = mapOf(0 to null, 1 to null)
            )
            repo.saveCachedReview(id, review)

            val reloaded = SavedGamesRepository(file)
            val entries = reloaded.loadAll()
            assertEquals(1, entries.size)
            assertEquals(94.5, entries[0].whiteAccuracy!!, 0.01)
            assertEquals(15, entries[0].reviewedDepth)

            val loadedReview = reloaded.loadCachedReview(id)
            assertNotNull(loadedReview)
            assertEquals("Stockfish 19", loadedReview!!.engineName)
            assertEquals(1, loadedReview.evaluations.size)
            assertEquals("e4", loadedReview.evaluations[0].san)
            assertEquals(25, loadedReview.cpTimeline[1])

            reloaded.delete(id)
            assertNull(reloaded.loadCachedReview(id))
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun stockfishEngineSendsConfigHistoryAndStrengthOptionsOverUci() = runBlocking {
        val sentCommands = CopyOnWriteArrayList<String>()
        val fakeBinary = File("/tmp/fake_stockfish")
        val engine = StockfishEngine(
            binaryLocator = { fakeBinary },
            nativeLibDirProvider = { "/tmp" },
            deviceAbisProvider = { listOf("arm64-v8a") },
            processStarter = { FakeUciProcess(sentCommands) }
        )
        engine.setConfig(
            EngineConfig(
                threads = 2,
                hashMb = 64,
                multiPv = 2,
                limitStrength = true,
                uciElo = 1650
            )
        )

        val start = ChessPosition.initial()
        val afterE4 = start.applyMove(start.sanToMove("e4")!!)

        // 1. Analysis search must NOT enable UCI_LimitStrength and MUST pass move history
        val eval = engine.analyzePositionOnce(
            fen = afterE4.toFen(),
            targetDepth = 12,
            moveTimeMs = 200L,
            multiPv = 2,
            initialFen = ChessPosition.INITIAL_FEN,
            historyUciMoves = listOf("e2e4"),
            useStrengthLimit = false
        )
        assertNotNull(eval)
        assertEquals("e7e5", eval!!.bestMoveUci)
        assertTrue(sentCommands.any { it == "setoption name Threads value 2" })
        assertTrue(sentCommands.any { it == "setoption name Hash value 64" })
        assertTrue(sentCommands.any { it == "setoption name UCI_LimitStrength value false" })
        assertTrue(sentCommands.any { it.contains(" moves e2e4") })

        // 2. Play-vs-Engine search with useStrengthLimit = true enables UCI_LimitStrength + UCI_Elo
        val reply = engine.analyzePositionOnce(
            fen = afterE4.toFen(),
            targetDepth = 12,
            moveTimeMs = 200L,
            multiPv = 1,
            initialFen = ChessPosition.INITIAL_FEN,
            historyUciMoves = listOf("e2e4"),
            useStrengthLimit = true
        )
        assertNotNull(reply)
        assertTrue(sentCommands.any { it == "setoption name UCI_LimitStrength value true" })
        assertTrue(sentCommands.any { it == "setoption name UCI_Elo value 1650" })

        engine.shutdown()
    }

    @Test
    fun moveClassifierDoesNotMisclassifyForcedMateWhenEvalAfterIsNull() {
        val pos = ChessPosition.fromFen("6k1/5ppp/8/8/8/8/5PPP/3R2K1 w - - 0 30")
        val rd8 = pos.sanToMove("Rd8#")!!
        val evalBefore = PositionEvaluation(
            fen = pos.toFen(),
            depth = 16,
            lines = listOf(EngineLine(1, 16, 20, null, 1, null, listOf("d1d8"))),
            bestMoveUci = "d1d8"
        )
        // Non-terminal forced-mate position with evalAfter = null (simulating cancelled search):
        // even when a non-top move is played, null evalAfter must NOT fabricate cpAfter=0 and misclassify as MISS/MISTAKE/BLUNDER.
        val mateIn3Pos = ChessPosition.fromFen("5rk1/5ppp/8/8/8/8/5PPP/3R1RK1 w - - 0 30")
        val altMove = mateIn3Pos.sanToMove("Rfe1")!!
        val mateBefore = PositionEvaluation(
            fen = mateIn3Pos.toFen(),
            depth = 16,
            lines = listOf(EngineLine(1, 16, 20, null, 3, null, listOf("d1d8"))),
            bestMoveUci = "d1d8"
        )

        val result = MoveClassifier.classifyMove(
            ply = 59,
            positionBefore = mateIn3Pos,
            move = altMove,
            san = "Rfe1",
            evalBefore = mateBefore,
            evalAfter = null,
            isBookMove = false,
            gameStatusAfter = GameStatus.IN_PROGRESS
        )
        assertNotEquals(MoveClassification.BLUNDER, result.classification)
        assertNotEquals(MoveClassification.MISS, result.classification)
        assertNotEquals(MoveClassification.MISTAKE, result.classification)

        // Checkmate move with evalAfter = null still records checkmate accurately
        val mateRes = MoveClassifier.classifyMove(
            ply = 59,
            positionBefore = pos,
            move = rd8,
            san = "Rd8#",
            evalBefore = evalBefore,
            evalAfter = null,
            isBookMove = false,
            gameStatusAfter = GameStatus.CHECKMATE
        )
        assertEquals(MoveClassification.BEST, mateRes.classification)
        assertEquals(1, mateRes.mateWhiteAfter)
    }

    @Test
    fun stockfishEngineRestartsOnIllegalBestMoveEvenWithPartialLinesAndStopsAfterShutdown() = runBlocking {
        val starts = AtomicInteger(0)
        val sentCommands = CopyOnWriteArrayList<String>()
        val fakeBinary = File("/tmp/fake_stockfish")
        val engine = StockfishEngine(
            binaryLocator = { fakeBinary },
            nativeLibDirProvider = { "/tmp" },
            deviceAbisProvider = { listOf("arm64-v8a") },
            processStarter = {
                val attempt = starts.incrementAndGet()
                FakeUciProcess(
                    sentCommands = sentCommands,
                    illegalBestMoveOnGo = (attempt == 1)
                )
            }
        )

        val start = ChessPosition.initial()
        val afterE4 = start.applyMove(start.sanToMove("e4")!!)

        // First search emits a valid info line followed by an illegal bestmove:
        // engine must destroy the desynced process, restart once, and recover cleanly.
        val recoveredEval = engine.analyzePositionOnce(
            fen = afterE4.toFen(),
            targetDepth = 12,
            moveTimeMs = 200L,
            multiPv = 1
        )
        assertNotNull(recoveredEval)
        assertEquals("e7e5", recoveredEval!!.bestMoveUci)
        assertEquals("Expected illegal bestmove to trigger exactly one restart", 2, starts.get())

        engine.shutdown()
        engine.shutdown() // idempotent
        assertNull(
            engine.analyzePositionOnce(
                fen = afterE4.toFen(),
                targetDepth = 8,
                moveTimeMs = 100L,
                multiPv = 1
            )
        )
        assertEquals("Shutdown engine must not spawn new processes", 2, starts.get())
    }

    private class FakeUciProcess(
        private val sentCommands: MutableList<String>,
        private val illegalBestMoveOnGo: Boolean = false
    ) : Process() {
        private val engineToClientOut = PipedOutputStream()
        private val engineToClientIn = PipedInputStream(engineToClientOut, 65536)
        private val clientToEngineOut = PipedOutputStream()
        private val clientToEngineIn = PipedInputStream(clientToEngineOut, 65536)

        @Volatile
        private var alive = true

        private val worker = Thread {
            try {
                val reader = clientToEngineIn.bufferedReader()
                while (alive) {
                    val line = reader.readLine() ?: break
                    sentCommands += line
                    when {
                        line == "uci" -> {
                            respond("id name FakeStockfish 19")
                            respond("uciok")
                        }
                        line == "isready" -> respond("readyok")
                        line.startsWith("go ") -> {
                            respond("info depth 12 seldepth 16 multipv 1 score cp -20 wdl 200 600 200 pv e7e5 g1f3")
                            if (illegalBestMoveOnGo) {
                                respond("bestmove a1a1")
                            } else {
                                respond("bestmove e7e5")
                            }
                        }
                        line == "quit" -> {
                            alive = false
                            break
                        }
                    }
                }
            } catch (_: Exception) {
            } finally {
                alive = false
                try { engineToClientOut.close() } catch (_: Exception) {}
            }
        }.apply {
            isDaemon = true
            start()
        }

        private fun respond(msg: String) {
            engineToClientOut.write("$msg\n".toByteArray(Charsets.UTF_8))
            engineToClientOut.flush()
        }

        override fun getOutputStream(): OutputStream = clientToEngineOut
        override fun getInputStream(): InputStream = engineToClientIn
        override fun getErrorStream(): InputStream = ByteArrayOutputStream().toByteArray().inputStream()
        override fun waitFor(): Int {
            worker.join(500)
            return 0
        }
        override fun exitValue(): Int = 0
        override fun isAlive(): Boolean = alive
        override fun destroy() {
            alive = false
            try { clientToEngineOut.close() } catch (_: Exception) {}
            try { engineToClientOut.close() } catch (_: Exception) {}
        }
    }
}
