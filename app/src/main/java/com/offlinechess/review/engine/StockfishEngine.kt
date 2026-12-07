package com.offlinechess.review.engine

import android.content.Context
import android.os.Build
import com.offlinechess.review.chess.ChessPosition
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Manages the locally packaged Stockfish UCI engine binary as an out-of-process subprocess.
 * Guarantees strict UCI command/response synchronization by always draining `bestmove`
 * before synchronizing `isready`/`readyok` and validating output moves against legal moves.
 */
class StockfishEngine(private val context: Context) {

    private class SearchHandle(
        val id: Long,
        val stopSent: AtomicBoolean = AtomicBoolean(false),
        val completed: AtomicBoolean = AtomicBoolean(false)
    )

    private val mutex = Mutex()
    private val writeLock = Any()
    private val stopExecutor = Executors.newSingleThreadExecutor()
    private val searchSequence = AtomicLong(0L)

    @Volatile
    private var activeSearch: SearchHandle? = null

    @Volatile
    private var process: Process? = null

    @Volatile
    private var writer: BufferedWriter? = null
    private var reader: BufferedReader? = null
    private var engineName: String = "Stockfish"
    private var configuredMultiPv: Int = -1
    private var isInitialized = false

    fun locateBinary(): File? {
        val nativeDir = File(context.applicationInfo.nativeLibraryDir)
        val packaged = File(nativeDir, "libstockfish.so")
        if (packaged.exists() && packaged.canExecute()) {
            return packaged
        }

        val userEngine = File(context.filesDir, "engines/libstockfish.so")
        if (userEngine.exists()) {
            userEngine.setExecutable(true, false)
            if (userEngine.canExecute()) return userEngine
        }

        val rawUserEngine = File(context.filesDir, "engines/stockfish")
        if (rawUserEngine.exists()) {
            rawUserEngine.setExecutable(true, false)
            if (rawUserEngine.canExecute()) return rawUserEngine
        }

        return null
    }

    suspend fun checkAvailability(): EngineAvailability = withContext(Dispatchers.IO) {
        val binary = locateBinary()
        if (binary == null) {
            return@withContext EngineAvailability.Unavailable(
                reason = "No executable Stockfish binary found in nativeLibraryDir (${context.applicationInfo.nativeLibraryDir}). " +
                    "Place stockfish-android-arm64-universal.tar.gz in engines/ and rebuild.",
                deviceAbis = Build.SUPPORTED_ABIS.toList()
            )
        }

        interruptActiveSearchAsync()
        mutex.withLock {
            try {
                ensureStartedLocked(binary)
                EngineAvailability.Available(
                    binaryPath = binary.absolutePath,
                    abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown",
                    engineName = engineName
                )
            } catch (e: Exception) {
                EngineAvailability.Unavailable(
                    reason = "Failed to start Stockfish (${e.message ?: "unknown error"})",
                    deviceAbis = Build.SUPPORTED_ABIS.toList()
                )
            }
        }
    }

    fun analyzePositionStream(
        fen: String,
        targetDepth: Int = 15,
        moveTimeMs: Long = 700L,
        multiPv: Int = 2,
        minStreamDepth: Int = 6
    ): Flow<PositionEvaluation> = flow {
        val binary = locateBinary() ?: return@flow
        val validated = StockfishUciGuard.sanitizeAndValidateFen(fen) ?: return@flow
        val safeFen = validated.canonicalFen
        val position = validated.position
        val sideToMove = position.sideToMove
        val legalUcis = position.legalMoves().mapTo(HashSet()) { it.toUci() }
        val safeDepth = targetDepth.coerceIn(1, 30)
        val safeMultiPv = multiPv.coerceIn(1, minOf(5, legalUcis.size.coerceAtLeast(1)))
        val safeMoveTimeMs = moveTimeMs.coerceIn(0L, 30_000L)

        if (legalUcis.isEmpty()) {
            emit(
                PositionEvaluation(
                    fen = fen,
                    depth = 99,
                    lines = emptyList(),
                    bestMoveUci = null,
                    isSearching = false,
                    engineName = engineName
                )
            )
            return@flow
        }

        interruptActiveSearchAsync()

        mutex.withLock {
            ensureStartedLocked(binary)
            setMultiPvLocked(safeMultiPv)

            val handle = SearchHandle(searchSequence.incrementAndGet())
            activeSearch = handle
            val cancelHook = currentCoroutineContext()[Job]?.invokeOnCompletion { cause ->
                if (cause != null) {
                    stopExecutor.execute { sendStopOnce(handle) }
                }
            }

            val linesByPv = LinkedHashMap<Int, EngineLine>()
            var highestDepth = 0
            var bestMove: String? = null
            var awaitingBestMove = false
            var sawForeignOutput = false

            try {
                sendCommandLocked("position fen $safeFen")
                val goCmd = if (safeMoveTimeMs > 0L) {
                    "go depth $safeDepth movetime $safeMoveTimeMs"
                } else {
                    "go depth $safeDepth"
                }
                awaitingBestMove = true
                sendCommandLocked(goCmd)

                val r = reader ?: return@withLock
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val line = r.readLine()
                    if (line == null) {
                        isInitialized = false
                        awaitingBestMove = false
                        handle.completed.set(true)
                        break
                    }
                    if (line.startsWith("bestmove ")) {
                        awaitingBestMove = false
                        handle.completed.set(true)
                        val parsedBest = UciProtocolParser.parseBestMove(line)
                        if (parsedBest != null && parsedBest !in legalUcis) {
                            sawForeignOutput = true
                        } else {
                            bestMove = parsedBest ?: linesByPv[1]?.bestMoveUci
                        }
                        break
                    }
                    val parsed = UciProtocolParser.parseInfoLine(line, sideToMove)
                    if (parsed != null) {
                        val pvHead = parsed.bestMoveUci
                        if (pvHead == null || pvHead !in legalUcis) {
                            sawForeignOutput = true
                            continue
                        }
                        val existing = linesByPv[parsed.multiPvIndex]
                        if (existing == null || parsed.depth >= existing.depth) {
                            linesByPv[parsed.multiPvIndex] = parsed
                            if (parsed.depth > highestDepth) {
                                highestDepth = parsed.depth
                            }
                            val pv1Depth = linesByPv[1]?.depth ?: 0
                            if (pv1Depth >= minStreamDepth && parsed.multiPvIndex == 1) {
                                val sorted = linesByPv.values.sortedBy { it.multiPvIndex }
                                emit(
                                    PositionEvaluation(
                                        fen = fen,
                                        depth = pv1Depth,
                                        lines = sorted,
                                        bestMoveUci = sorted.firstOrNull()?.bestMoveUci,
                                        isSearching = true,
                                        engineName = engineName
                                    )
                                )
                            }
                        }
                    }
                }

                if (sawForeignOutput && linesByPv.isEmpty()) {
                    // Self-heal if external process output was ever corrupted or terminated
                    withContext(NonCancellable) {
                        forceRestartLocked(binary)
                    }
                } else {
                    val finalLines = linesByPv.values.sortedBy { it.multiPvIndex }
                    emit(
                        PositionEvaluation(
                            fen = fen,
                            depth = finalLines.firstOrNull()?.depth ?: highestDepth,
                            lines = finalLines,
                            bestMoveUci = bestMove ?: finalLines.firstOrNull()?.bestMoveUci,
                            isSearching = false,
                            engineName = engineName
                        )
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
            } finally {
                cancelHook?.dispose()
                withContext(NonCancellable) {
                    if (awaitingBestMove && !handle.completed.get()) {
                        stopAndDrainLocked(handle)
                    } else {
                        if (activeSearch === handle) activeSearch = null
                    }
                }
            }
        }
    }.flowOn(Dispatchers.IO)

    suspend fun analyzePositionOnce(
        fen: String,
        targetDepth: Int = 13,
        moveTimeMs: Long = 280L,
        multiPv: Int = 2
    ): PositionEvaluation? = withContext(Dispatchers.IO) {
        val binary = locateBinary() ?: return@withContext null
        val validated = StockfishUciGuard.sanitizeAndValidateFen(fen) ?: return@withContext null
        val safeFen = validated.canonicalFen
        val position = validated.position
        val sideToMove = position.sideToMove
        val legalUcis = position.legalMoves().mapTo(HashSet()) { it.toUci() }
        val safeDepth = targetDepth.coerceIn(1, 30)
        val safeMultiPv = multiPv.coerceIn(1, minOf(5, legalUcis.size.coerceAtLeast(1)))
        val safeMoveTimeMs = moveTimeMs.coerceIn(0L, 30_000L)

        if (legalUcis.isEmpty()) {
            return@withContext PositionEvaluation(
                fen = fen,
                depth = 99,
                lines = emptyList(),
                bestMoveUci = null,
                isSearching = false,
                engineName = engineName
            )
        }

        interruptActiveSearchAsync()

        mutex.withLock {
            for (attempt in 0..1) {
                ensureStartedLocked(binary)
                setMultiPvLocked(safeMultiPv)

                val handle = SearchHandle(searchSequence.incrementAndGet())
                activeSearch = handle
                val cancelHook = currentCoroutineContext()[Job]?.invokeOnCompletion { cause ->
                    if (cause != null) {
                        stopExecutor.execute { sendStopOnce(handle) }
                    }
                }

                val linesByPv = LinkedHashMap<Int, EngineLine>()
                var highestDepth = 0
                var bestMove: String? = null
                var awaitingBestMove = false
                var sawForeignOutput = false

                try {
                    sendCommandLocked("position fen $safeFen")
                    val goCmd = if (safeMoveTimeMs > 0L) {
                        "go depth $safeDepth movetime $safeMoveTimeMs"
                    } else {
                        "go depth $safeDepth"
                    }
                    awaitingBestMove = true
                    sendCommandLocked(goCmd)

                    val r = reader
                    if (r == null) {
                        isInitialized = false
                        awaitingBestMove = false
                        sawForeignOutput = true
                    }
                    while (r != null) {
                        currentCoroutineContext().ensureActive()
                        val line = r.readLine()
                        if (line == null) {
                            isInitialized = false
                            awaitingBestMove = false
                            handle.completed.set(true)
                            sawForeignOutput = true
                            break
                        }
                        if (line.startsWith("bestmove ")) {
                            awaitingBestMove = false
                            handle.completed.set(true)
                            val parsedBest = UciProtocolParser.parseBestMove(line)
                            if (parsedBest != null && parsedBest !in legalUcis) {
                                sawForeignOutput = true
                            } else {
                                bestMove = parsedBest ?: linesByPv[1]?.bestMoveUci
                            }
                            break
                        }
                        val parsed = UciProtocolParser.parseInfoLine(line, sideToMove)
                        if (parsed != null) {
                            val pvHead = parsed.bestMoveUci
                            if (pvHead == null || pvHead !in legalUcis) {
                                sawForeignOutput = true
                                continue
                            }
                            val existing = linesByPv[parsed.multiPvIndex]
                            if (existing == null || parsed.depth >= existing.depth) {
                                linesByPv[parsed.multiPvIndex] = parsed
                                if (parsed.depth > highestDepth) highestDepth = parsed.depth
                            }
                        }
                    }
                } finally {
                    cancelHook?.dispose()
                    withContext(NonCancellable) {
                        if (awaitingBestMove && !handle.completed.get()) {
                            stopAndDrainLocked(handle)
                        } else {
                            if (activeSearch === handle) activeSearch = null
                        }
                    }
                }

                val finalLines = linesByPv.values.sortedBy { it.multiPvIndex }
                val chosenBest = bestMove ?: finalLines.firstOrNull()?.bestMoveUci
                if ((!sawForeignOutput || finalLines.isNotEmpty()) && chosenBest != null && chosenBest in legalUcis) {
                    return@withLock PositionEvaluation(
                        fen = fen,
                        depth = finalLines.firstOrNull()?.depth ?: highestDepth,
                        lines = finalLines,
                        bestMoveUci = chosenBest,
                        isSearching = false,
                        engineName = engineName
                    )
                }

                // Recover from any interrupted/corrupted pipe by cleanly restarting once
                if (attempt == 0) {
                    withContext(NonCancellable) {
                        forceRestartLocked(binary)
                    }
                }
            }
            null
        }
    }

    suspend fun resetGameState() = withContext(Dispatchers.IO) {
        interruptActiveSearchAsync()
        mutex.withLock {
            if (isInitialized && process?.isAlive == true) {
                sendCommandLocked("ucinewgame")
                sendCommandLocked("isready")
                waitForTokenLocked("readyok")
            }
        }
    }

    fun shutdown() {
        activeSearch?.let { sendStopOnce(it) }
        activeSearch = null
        try {
            synchronized(writeLock) {
                writer?.apply {
                    write("quit\n")
                    flush()
                }
            }
        } catch (_: Exception) {
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                process?.waitFor(250, TimeUnit.MILLISECONDS)
            }
        } catch (_: Exception) {
        }
        try {
            process?.destroy()
        } catch (_: Exception) {
        }
        process = null
        writer = null
        reader = null
        isInitialized = false
        configuredMultiPv = -1
        stopExecutor.shutdownNow()
    }

    private fun interruptActiveSearchAsync() {
        val current = activeSearch
        if (current != null && !current.completed.get()) {
            stopExecutor.execute { sendStopOnce(current) }
        }
    }

    private fun sendStopOnce(handle: SearchHandle) {
        if (handle.completed.get()) return
        synchronized(writeLock) {
            if (!handle.completed.get() && handle.stopSent.compareAndSet(false, true)) {
                try {
                    writer?.apply {
                        write("stop\n")
                        flush()
                    }
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun ensureStartedLocked(binary: File) {
        if (isInitialized && process?.isAlive == true) return
        forceRestartLocked(binary)
    }

    private fun forceRestartLocked(binary: File) {
        activeSearch = null
        isInitialized = false
        configuredMultiPv = -1
        try {
            synchronized(writeLock) {
                writer?.apply {
                    write("quit\n")
                    flush()
                }
            }
        } catch (_: Exception) {
        }
        try {
            process?.destroy()
        } catch (_: Exception) {
        }

        val pb = ProcessBuilder(binary.absolutePath)
            .redirectErrorStream(true)
        val proc = pb.start()
        process = proc
        writer = BufferedWriter(OutputStreamWriter(proc.outputStream))
        reader = BufferedReader(InputStreamReader(proc.inputStream))

        sendCommandLocked("uci")
        val r = reader ?: error("Engine reader closed")
        while (true) {
            val line = r.readLine() ?: error("Stockfish terminated during UCI handshake")
            if (line.startsWith("id name ")) {
                engineName = line.removePrefix("id name ").trim()
            } else if (line == "uciok") {
                break
            }
        }

        val cores = Runtime.getRuntime().availableProcessors()
        val threads = (cores / 2).coerceIn(1, 2)
        sendCommandLocked("setoption name Threads value $threads")
        sendCommandLocked("setoption name Hash value 32")
        sendCommandLocked("setoption name UCI_ShowWDL value true")
        configuredMultiPv = 2
        sendCommandLocked("setoption name MultiPV value 2")
        sendCommandLocked("isready")
        waitForTokenLocked("readyok")
        isInitialized = true
    }

    private fun setMultiPvLocked(multiPv: Int) {
        if (configuredMultiPv != multiPv) {
            sendCommandLocked("setoption name MultiPV value $multiPv")
            sendCommandLocked("isready")
            waitForTokenLocked("readyok")
            configuredMultiPv = multiPv
        }
    }

    private fun sendCommandLocked(cmd: String) {
        val safeCmd = StockfishUciGuard.sanitizeUciCommand(cmd) ?: return
        synchronized(writeLock) {
            val w = writer ?: return
            w.write(safeCmd)
            w.newLine()
            w.flush()
        }
    }

    private fun waitForTokenLocked(target: String) {
        val r = reader ?: return
        while (true) {
            val line = r.readLine() ?: break
            if (line == target) break
        }
    }

    /**
     * Strictly drains stdout until Stockfish emits `bestmove ...` for the aborted search,
     * THEN synchronizes with `isready` -> `readyok`. Never exits early at `readyok` while
     * a prior search is still running, eliminating off-by-one pipe desynchronization.
     */
    private fun stopAndDrainLocked(handle: SearchHandle) {
        try {
            val r = reader ?: run {
                isInitialized = false
                return
            }
            sendStopOnce(handle)
            while (!handle.completed.get()) {
                val line = r.readLine()
                if (line == null) {
                    isInitialized = false
                    return
                }
                if (line.startsWith("bestmove ")) {
                    handle.completed.set(true)
                    break
                }
            }
            sendCommandLocked("isready")
            waitForTokenLocked("readyok")
        } catch (_: Exception) {
            isInitialized = false
        } finally {
            if (activeSearch === handle) activeSearch = null
        }
    }
}
