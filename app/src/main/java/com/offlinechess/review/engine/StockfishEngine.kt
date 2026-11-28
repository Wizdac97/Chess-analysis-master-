package com.offlinechess.review.engine

import android.content.Context
import android.os.Build
import com.offlinechess.review.chess.ChessPosition
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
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
 * Packaging Stockfish as jniLibs/<abi>/libstockfish.so with useLegacyPackaging=true allows
 * Android 10-15+ to execute it directly from applicationInfo.nativeLibraryDir.
 */
class StockfishEngine(private val context: Context) {

    private val mutex = Mutex()
    private var process: Process? = null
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

        // Optional user-imported runtime binary path (usable on permissive devices/APIs)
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
        targetDepth: Int = 18,
        moveTimeMs: Long? = null,
        multiPv: Int = 3
    ): Flow<PositionEvaluation> = flow {
        val binary = locateBinary() ?: return@flow
        val sideToMove = ChessPosition.fromFen(fen).sideToMove

        mutex.withLock {
            ensureStartedLocked(binary)
            setMultiPvLocked(multiPv)

            val linesByPv = LinkedHashMap<Int, EngineLine>()
            var highestDepth = 0
            var bestMove: String? = null

            emit(
                PositionEvaluation(
                    fen = fen,
                    depth = 0,
                    lines = emptyList(),
                    isSearching = true,
                    engineName = engineName
                )
            )

            sendCommandLocked("ucinewgame_noop_skip") // kept clean per-position
            sendCommandLocked("position fen $fen")
            val goCmd = if (moveTimeMs != null && moveTimeMs > 0) {
                "go depth $targetDepth movetime $moveTimeMs"
            } else {
                "go depth $targetDepth"
            }
            sendCommandLocked(goCmd)

            var finishedNaturally = false
            try {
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
                if (!finishedNaturally) {
                    withContext(NonCancellable) {
                        stopAndDrainLocked()
                    }
                }
                throw ce
            } finally {
                if (!finishedNaturally) {
                    withContext(NonCancellable) {
                        stopAndDrainLocked()
                    }
                }
            }
        }
    }.flowOn(Dispatchers.IO)

    suspend fun analyzePositionOnce(
        fen: String,
        targetDepth: Int = 14,
        moveTimeMs: Long = 260L,
        multiPv: Int = 3
    ): PositionEvaluation? = withContext(Dispatchers.IO) {
        val binary = locateBinary() ?: return@withContext null
        val sideToMove = ChessPosition.fromFen(fen).sideToMove

        mutex.withLock {
            ensureStartedLocked(binary)
            setMultiPvLocked(multiPv)

            val linesByPv = LinkedHashMap<Int, EngineLine>()
            var highestDepth = 0
            var bestMove: String? = null

            sendCommandLocked("position fen $fen")
            sendCommandLocked("go depth $targetDepth movetime $moveTimeMs")

            var finishedNaturally = false
            try {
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
                if (!finishedNaturally) {
                    withContext(NonCancellable) {
                        stopAndDrainLocked()
                    }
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
        mutex.withLock {
            if (isInitialized && process?.isAlive == true) {
                sendCommandLocked("ucinewgame")
                sendCommandLocked("isready")
                waitForTokenLocked("readyok")
            }
        }
    }

    fun shutdown() {
        try {
            writer?.apply {
                write("quit\n")
                flush()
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
    }

    private fun ensureStartedLocked(binary: File) {
        if (isInitialized && process?.isAlive == true) return
        shutdown()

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
        if (cmd == "ucinewgame_noop_skip") return
        val w = writer ?: return
        w.write(cmd)
        w.newLine()
        w.flush()
    }

    private fun waitForTokenLocked(target: String) {
        val r = reader ?: return
        while (true) {
            val line = r.readLine() ?: break
            if (line == target) break
        }
    }

    private fun stopAndDrainLocked() {
        try {
            val w = writer ?: return
            val r = reader ?: return
            w.write("stop\n")
            w.flush()
            while (true) {
                val line = r.readLine() ?: break
                if (line.startsWith("bestmove ")) break
            }
        } catch (_: Exception) {
            isInitialized = false
        }
    }
}
