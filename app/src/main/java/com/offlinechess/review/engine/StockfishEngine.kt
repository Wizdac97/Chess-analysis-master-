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
 * Uses a dedicated non-blocking stop executor paired with search generation tokens so
 * cancelling an ongoing search immediately wakes up blocked stdout reads without deadlocking.
 */
class StockfishEngine(private val context: Context) {

    private val mutex = Mutex()
    private val writeLock = Any()
    private val stopExecutor = Executors.newSingleThreadExecutor()
    private val searchSequence = AtomicLong(0L)
    private val activeSearchId = AtomicLong(0L)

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
        targetDepth: Int = 16,
        moveTimeMs: Long = 1200L,
        multiPv: Int = 3
    ): Flow<PositionEvaluation> = flow {
        val binary = locateBinary() ?: return@flow
        val sideToMove = ChessPosition.fromFen(fen).sideToMove

        // Immediately interrupt any older search blocked on readLine() before waiting on mutex
        interruptActiveSearchAsync()

        mutex.withLock {
            ensureStartedLocked(binary)
            setMultiPvLocked(multiPv)

            val linesByPv = LinkedHashMap<Int, EngineLine>()
            var highestDepth = 0
            var bestMove: String? = null
            val myId = searchSequence.incrementAndGet()

            emit(
                PositionEvaluation(
                    fen = fen,
                    depth = 0,
                    lines = emptyList(),
                    isSearching = true,
                    engineName = engineName
                )
            )

            activeSearchId.set(myId)
            val cancelHook = currentCoroutineContext()[Job]?.invokeOnCompletion { cause ->
                if (cause != null) {
                    stopExecutor.execute { stopIfActive(myId) }
                }
            }

            var finishedNaturally = false
            try {
                sendCommandLocked("position fen $fen")
                val goCmd = if (moveTimeMs > 0L) {
                    "go depth $targetDepth movetime $moveTimeMs"
                } else {
                    "go depth $targetDepth"
                }
                sendCommandLocked(goCmd)

                val r = reader ?: return@withLock
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val line = r.readLine() ?: break
                    if (line.startsWith("bestmove ")) {
                        bestMove = UciProtocolParser.parseBestMove(line) ?: linesByPv[1]?.bestMoveUci
                        finishedNaturally = true
                        break
                    }
                    val parsed = UciProtocolParser.parseInfoLine(line, sideToMove)
                    if (parsed != null) {
                        val existing = linesByPv[parsed.multiPvIndex]
                        if (existing == null || parsed.depth >= existing.depth) {
                            linesByPv[parsed.multiPvIndex] = parsed
                            if (parsed.depth > highestDepth) {
                                highestDepth = parsed.depth
                            }
                            if (parsed.multiPvIndex == 1 || linesByPv.size >= multiPv) {
                                val sorted = linesByPv.values.sortedBy { it.multiPvIndex }
                                emit(
                                    PositionEvaluation(
                                        fen = fen,
                                        depth = highestDepth,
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
                val finalLines = linesByPv.values.sortedBy { it.multiPvIndex }
                emit(
                    PositionEvaluation(
                        fen = fen,
                        depth = highestDepth,
                        lines = finalLines,
                        bestMoveUci = bestMove ?: finalLines.firstOrNull()?.bestMoveUci,
                        isSearching = false,
                        engineName = engineName
                    )
                )
            } catch (ce: CancellationException) {
                throw ce
            } finally {
                cancelHook?.dispose()
                if (!finishedNaturally) {
                    withContext(NonCancellable) {
                        stopAndDrainLocked(myId)
                    }
                } else {
                    activeSearchId.compareAndSet(myId, 0L)
                }
            }
        }
    }.flowOn(Dispatchers.IO)

    suspend fun analyzePositionOnce(
        fen: String,
        targetDepth: Int = 12,
        moveTimeMs: Long = 160L,
        multiPv: Int = 3
    ): PositionEvaluation? = withContext(Dispatchers.IO) {
        val binary = locateBinary() ?: return@withContext null
        val sideToMove = ChessPosition.fromFen(fen).sideToMove

        interruptActiveSearchAsync()

        mutex.withLock {
            ensureStartedLocked(binary)
            setMultiPvLocked(multiPv)

            val linesByPv = LinkedHashMap<Int, EngineLine>()
            var highestDepth = 0
            var bestMove: String? = null
            val myId = searchSequence.incrementAndGet()
            activeSearchId.set(myId)

            val cancelHook = currentCoroutineContext()[Job]?.invokeOnCompletion { cause ->
                if (cause != null) {
                    stopExecutor.execute { stopIfActive(myId) }
                }
            }

            var finishedNaturally = false
            try {
                sendCommandLocked("position fen $fen")
                sendCommandLocked("go depth $targetDepth movetime $moveTimeMs")

                val r = reader ?: return@withLock null
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val line = r.readLine() ?: break
                    if (line.startsWith("bestmove ")) {
                        bestMove = UciProtocolParser.parseBestMove(line) ?: linesByPv[1]?.bestMoveUci
                        finishedNaturally = true
                        break
                    }
                    val parsed = UciProtocolParser.parseInfoLine(line, sideToMove)
                    if (parsed != null) {
                        val existing = linesByPv[parsed.multiPvIndex]
                        if (existing == null || parsed.depth >= existing.depth) {
                            linesByPv[parsed.multiPvIndex] = parsed
                            if (parsed.depth > highestDepth) highestDepth = parsed.depth
                        }
                    }
                }
            } finally {
                cancelHook?.dispose()
                if (!finishedNaturally) {
                    withContext(NonCancellable) {
                        stopAndDrainLocked(myId)
                    }
                } else {
                    activeSearchId.compareAndSet(myId, 0L)
                }
            }

            val finalLines = linesByPv.values.sortedBy { it.multiPvIndex }
            PositionEvaluation(
                fen = fen,
                depth = highestDepth,
                lines = finalLines,
                bestMoveUci = bestMove ?: finalLines.firstOrNull()?.bestMoveUci,
                isSearching = false,
                engineName = engineName
            )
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
        activeSearchId.set(0L)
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
        val id = activeSearchId.get()
        if (id != 0L) {
            stopExecutor.execute { stopIfActive(id) }
        }
    }

    private fun stopIfActive(expectedId: Long) {
        if (activeSearchId.compareAndSet(expectedId, 0L)) {
            try {
                synchronized(writeLock) {
                    writer?.apply {
                        write("stop\n")
                        flush()
                    }
                }
            } catch (_: Exception) {
            }
        }
    }

    private fun ensureStartedLocked(binary: File) {
        if (isInitialized && process?.isAlive == true) return
        activeSearchId.set(0L)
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
        val threads = (cores / 2).coerceIn(1, 4)
        sendCommandLocked("setoption name Threads value $threads")
        sendCommandLocked("setoption name Hash value 32")
        sendCommandLocked("setoption name UCI_ShowWDL value true")
        configuredMultiPv = 3
        sendCommandLocked("setoption name MultiPV value 3")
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
        synchronized(writeLock) {
            val w = writer ?: return
            w.write(cmd)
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

    private fun stopAndDrainLocked(expectedId: Long) {
        try {
            val r = reader ?: return
            // Only emit stop if the async cancellation hook did not already emit it
            if (activeSearchId.compareAndSet(expectedId, 0L)) {
                sendCommandLocked("stop")
            }
            // Drain stdout up to bestmove, plus readyok sync guard
            sendCommandLocked("isready")
            while (true) {
                val line = r.readLine() ?: break
                if (line == "readyok") break
            }
        } catch (_: Exception) {
            isInitialized = false
        }
    }
}
