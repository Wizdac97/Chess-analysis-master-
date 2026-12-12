package com.offlinechess.review.engine

import android.content.Context
import android.os.Build
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.util.concurrent.Callable
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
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
 * before synchronizing `isready`/`readyok`, guarding blocking reads with watchdog timeouts,
 * passing full move history for repetition awareness, and validating output moves against legal moves.
 */
class StockfishEngine internal constructor(
    private val binaryLocator: () -> File?,
    private val nativeLibDirProvider: () -> String,
    private val deviceAbisProvider: () -> List<String>,
    private val processStarter: (File) -> Process = { binary ->
        ProcessBuilder(binary.absolutePath)
            .redirectErrorStream(true)
            .start()
    }
) {
    constructor(context: Context) : this(
        binaryLocator = { locatePackagedBinary(context) },
        nativeLibDirProvider = { context.applicationInfo.nativeLibraryDir },
        deviceAbisProvider = { Build.SUPPORTED_ABIS.toList() }
    )

    private class SearchHandle(
        val id: Long,
        val goSent: AtomicBoolean = AtomicBoolean(false),
        val stopRequested: AtomicBoolean = AtomicBoolean(false),
        val stopSent: AtomicBoolean = AtomicBoolean(false),
        val completed: AtomicBoolean = AtomicBoolean(false)
    )

    private val mutex = Mutex()
    private val writeLock = Any()
    private val lifecycleLock = Any()
    private val executorLock = Any()
    private val isShutDown = AtomicBoolean(false)
    private var stopExecutor: ExecutorService = newDaemonExecutor("sf-stop")
    private var readExecutor: ExecutorService = newDaemonExecutor("sf-read")
    private val searchSequence = AtomicLong(0L)

    @Volatile
    private var activeSearch: SearchHandle? = null

    @Volatile
    private var desiredConfig: EngineConfig = EngineConfig().normalized()

    @Volatile
    private var process: Process? = null

    @Volatile
    private var writer: BufferedWriter? = null

    @Volatile
    private var reader: BufferedReader? = null
    private var pendingReadFuture: Future<String?>? = null
    private var engineName: String = "Stockfish"
    private var configuredThreads: Int = -1
    private var configuredHashMb: Int = -1
    private var configuredMultiPv: Int = -1
    private var configuredLimitStrength: Boolean? = null
    private var configuredUciElo: Int = -1
    @Volatile
    private var isInitialized = false

    fun locateBinary(): File? = binaryLocator()

    fun getConfig(): EngineConfig = desiredConfig

    fun setConfig(config: EngineConfig) {
        desiredConfig = config.normalized()
    }

    /** Non-blocking interrupt for Activity onStop / backgrounding. */
    fun pauseActiveSearch() {
        interruptActiveSearchAsync()
    }

    suspend fun checkAvailability(): EngineAvailability = withContext(Dispatchers.IO) {
        val binary = locateBinary()
        if (binary == null) {
            return@withContext EngineAvailability.Unavailable(
                reason = "No executable Stockfish binary found in nativeLibraryDir (${nativeLibDirProvider()}). " +
                    "Place stockfish-android-arm64-universal.tar.gz in engines/ and rebuild.",
                deviceAbis = deviceAbisProvider()
            )
        }

        interruptActiveSearchAsync()
        mutex.withLock {
            try {
                ensureStartedLocked(binary)
                EngineAvailability.Available(
                    binaryPath = binary.absolutePath,
                    abi = deviceAbisProvider().firstOrNull() ?: "unknown",
                    engineName = engineName
                )
            } catch (e: Exception) {
                EngineAvailability.Unavailable(
                    reason = "Failed to start Stockfish (${e.message ?: "unknown error"})",
                    deviceAbis = deviceAbisProvider()
                )
            }
        }
    }

    fun analyzePositionStream(
        fen: String,
        targetDepth: Int = 15,
        moveTimeMs: Long = 700L,
        multiPv: Int = desiredConfig.multiPv,
        minStreamDepth: Int = 6,
        infinite: Boolean = false,
        initialFen: String? = null,
        historyUciMoves: List<String> = emptyList()
    ): Flow<PositionEvaluation> = flow {
        val binary = locateBinary() ?: return@flow
        val posResult = StockfishUciGuard.buildPositionCommand(fen, initialFen, historyUciMoves) ?: return@flow
        val (validated, positionCmd) = posResult
        val position = validated.position
        val legalUcis = position.legalMoves().mapTo(HashSet()) { it.toUci() }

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

        val safeDepth = targetDepth.coerceIn(1, 30)
        val safeMultiPv = multiPv.coerceIn(1, minOf(5, legalUcis.size.coerceAtLeast(1)))
        val safeMoveTimeMs = moveTimeMs.coerceIn(0L, 30_000L)

        if (isShutDown.get()) return@flow
        interruptActiveSearchAsync()

        mutex.withLock {
            if (isShutDown.get()) return@withLock
            ensureStartedLocked(binary)
            val outcome = executeSearchLocked(
                binary = binary,
                originalFen = fen,
                positionCmd = positionCmd,
                sideToMove = position.sideToMove,
                legalUcis = legalUcis,
                targetDepth = safeDepth,
                moveTimeMs = safeMoveTimeMs,
                multiPv = safeMultiPv,
                infinite = infinite,
                useStrengthLimit = false,
                minStreamDepth = minStreamDepth,
                onStreamUpdate = { update -> emit(update) }
            )
            if (outcome != null) {
                emit(outcome)
            }
        }
    }.flowOn(Dispatchers.IO)

    suspend fun analyzePositionOnce(
        fen: String,
        targetDepth: Int = 13,
        moveTimeMs: Long = 280L,
        multiPv: Int = 2,
        initialFen: String? = null,
        historyUciMoves: List<String> = emptyList(),
        useStrengthLimit: Boolean = false
    ): PositionEvaluation? = withContext(Dispatchers.IO) {
        val binary = locateBinary() ?: return@withContext null
        val posResult = StockfishUciGuard.buildPositionCommand(fen, initialFen, historyUciMoves) ?: return@withContext null
        val (validated, positionCmd) = posResult
        val position = validated.position
        val legalUcis = position.legalMoves().mapTo(HashSet()) { it.toUci() }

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

        val safeDepth = targetDepth.coerceIn(1, 30)
        val safeMultiPv = multiPv.coerceIn(1, minOf(5, legalUcis.size.coerceAtLeast(1)))
        val safeMoveTimeMs = moveTimeMs.coerceIn(0L, 30_000L)

        if (isShutDown.get()) return@withContext null
        interruptActiveSearchAsync()

        mutex.withLock {
            for (attempt in 0..1) {
                if (isShutDown.get()) return@withLock null
                ensureStartedLocked(binary)
                val result = executeSearchLocked(
                    binary = binary,
                    originalFen = fen,
                    positionCmd = positionCmd,
                    sideToMove = position.sideToMove,
                    legalUcis = legalUcis,
                    targetDepth = safeDepth,
                    moveTimeMs = safeMoveTimeMs,
                    multiPv = safeMultiPv,
                    infinite = false,
                    useStrengthLimit = useStrengthLimit,
                    minStreamDepth = Int.MAX_VALUE,
                    onStreamUpdate = null
                )
                if (result != null && result.bestMoveUci != null && result.bestMoveUci in legalUcis) {
                    return@withLock result
                }
                if (attempt == 0 && !isShutDown.get()) {
                    withContext(NonCancellable) {
                        forceDestroyProcessLocked()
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
                try {
                    sendCommandLocked("ucinewgame")
                    sendCommandLocked("isready")
                    if (!waitForTokenLocked("readyok", HANDSHAKE_TIMEOUT_MS)) {
                        forceDestroyProcessLocked()
                    }
                } catch (_: Exception) {
                    forceDestroyProcessLocked()
                }
            }
        }
    }

    fun shutdown() {
        isShutDown.set(true)
        activeSearch?.let { sendStopOnce(it) }
        activeSearch = null

        var locked = mutex.tryLock()
        if (!locked) {
            val deadlineNs = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(250L)
            while (!locked && System.nanoTime() < deadlineNs) {
                try {
                    Thread.sleep(10L)
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                    break
                }
                locked = mutex.tryLock()
            }
        }
        try {
            forceDestroyProcessLocked()
        } finally {
            if (locked) {
                mutex.unlock()
            }
        }
        synchronized(executorLock) {
            stopExecutor.shutdownNow()
            readExecutor.shutdownNow()
        }
    }

    private suspend fun executeSearchLocked(
        binary: File,
        originalFen: String,
        positionCmd: String,
        sideToMove: com.offlinechess.review.chess.PieceColor,
        legalUcis: Set<String>,
        targetDepth: Int,
        moveTimeMs: Long,
        multiPv: Int,
        infinite: Boolean,
        useStrengthLimit: Boolean,
        minStreamDepth: Int,
        onStreamUpdate: (suspend (PositionEvaluation) -> Unit)?
    ): PositionEvaluation? {
        applyOptionsLocked(multiPv = multiPv, useStrengthLimit = useStrengthLimit)

        val handle = SearchHandle(searchSequence.incrementAndGet())
        activeSearch = handle
        val cancelHook = currentCoroutineContext()[Job]?.invokeOnCompletion { cause ->
            if (cause != null) {
                executeStopAsync { sendStopOnce(handle) }
            }
        }

        val linesByPv = LinkedHashMap<Int, EngineLine>()
        var highestDepth = 0
        var bestMove: String? = null
        var awaitingBestMove = false
        var sawForeignOutput = false
        var sawIllegalBestMove = false
        var lastEmittedDepth = -1

        try {
            if (isShutDown.get() || handle.stopRequested.get()) {
                handle.completed.set(true)
                return null
            }
            sendCommandLocked(positionCmd)
            val goCmd = when {
                infinite -> "go infinite"
                moveTimeMs > 0L -> "go depth $targetDepth movetime $moveTimeMs"
                else -> "go depth $targetDepth"
            }
            val safeGoCmd = StockfishUciGuard.sanitizeUciCommand(goCmd)
            var writerMissing = false
            val startedGo = synchronized(writeLock) {
                if (handle.stopRequested.get() || isShutDown.get() || safeGoCmd == null) {
                    handle.completed.set(true)
                    false
                } else {
                    val w = writer
                    if (w == null) {
                        writerMissing = true
                        handle.completed.set(true)
                        false
                    } else {
                        w.write(safeGoCmd)
                        w.newLine()
                        w.flush()
                        handle.goSent.set(true)
                        true
                    }
                }
            }
            if (!startedGo) {
                if (writerMissing) {
                    isInitialized = false
                    withContext(NonCancellable) {
                        if (!isShutDown.get()) {
                            forceRestartLocked(binary)
                        }
                    }
                }
                return null
            }
            awaitingBestMove = true

            val r = reader
            if (r == null) {
                isInitialized = false
                awaitingBestMove = false
                sawForeignOutput = true
            }
            val idleTimeoutMs = if (infinite) INFINITE_IDLE_TIMEOUT_MS else SEARCH_IDLE_TIMEOUT_MS
            while (r != null) {
                currentCoroutineContext().ensureActive()
                val line = readLineLocked(r, timeoutMs = idleTimeoutMs, checkCancellation = true)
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
                        sawIllegalBestMove = true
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
                        if (onStreamUpdate != null) {
                            val pv1Depth = linesByPv[1]?.depth ?: 0
                            // Wait for the full MultiPV batch at this depth so pv1 and pv2 stay aligned
                            val batchComplete = parsed.multiPvIndex == multiPv ||
                                (parsed.multiPvIndex == 1 && multiPv == 1) ||
                                (parsed.multiPvIndex == 1 && pv1Depth > lastEmittedDepth + 1)
                            if (pv1Depth >= minStreamDepth && batchComplete) {
                                lastEmittedDepth = pv1Depth
                                val sorted = linesByPv.values.sortedBy { it.multiPvIndex }
                                onStreamUpdate(
                                    PositionEvaluation(
                                        fen = originalFen,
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
            }

            if (sawIllegalBestMove || (sawForeignOutput && linesByPv.isEmpty())) {
                withContext(NonCancellable) {
                    forceDestroyProcessLocked()
                }
                return null
            }

            val finalLines = linesByPv.values.sortedBy { it.multiPvIndex }
            return PositionEvaluation(
                fen = originalFen,
                depth = finalLines.firstOrNull()?.depth ?: highestDepth,
                lines = finalLines,
                bestMoveUci = bestMove ?: finalLines.firstOrNull()?.bestMoveUci,
                isSearching = false,
                engineName = engineName
            )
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

    private fun interruptActiveSearchAsync() {
        val current = activeSearch
        if (current != null && !current.completed.get()) {
            executeStopAsync { sendStopOnce(current) }
        }
    }

    private fun executeStopAsync(task: () -> Unit) {
        synchronized(executorLock) {
            if (stopExecutor.isShutdown) {
                stopExecutor = newDaemonExecutor("sf-stop")
            }
            try {
                stopExecutor.execute(task)
            } catch (_: Exception) {
            }
        }
    }

    private fun submitRead(r: BufferedReader): Future<String?> {
        synchronized(executorLock) {
            if (readExecutor.isShutdown) {
                readExecutor = newDaemonExecutor("sf-read")
            }
            return readExecutor.submit(Callable {
                try {
                    r.readLine()
                } catch (_: Exception) {
                    null
                }
            })
        }
    }

    /**
     * Reads one line from [r] with a hard watchdog timeout while preserving [pendingReadFuture]
     * across coroutine cancellations so [stopAndDrainLocked] never drops `bestmove`.
     */
    private suspend fun readLineLocked(
        r: BufferedReader,
        timeoutMs: Long,
        checkCancellation: Boolean
    ): String? {
        val future = pendingReadFuture ?: submitRead(r).also { pendingReadFuture = it }
        val deadlineNs = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMs)
        while (true) {
            if (checkCancellation) {
                currentCoroutineContext().ensureActive()
            }
            val remainingMs = TimeUnit.NANOSECONDS.toMillis(deadlineNs - System.nanoTime())
            if (remainingMs <= 0L) {
                future.cancel(true)
                pendingReadFuture = null
                forceDestroyProcessLocked()
                return null
            }
            val sliceMs = if (checkCancellation) minOf(remainingMs, READ_POLL_SLICE_MS) else remainingMs
            try {
                val line = future.get(sliceMs, TimeUnit.MILLISECONDS)
                pendingReadFuture = null
                return line
            } catch (_: TimeoutException) {
                if (process?.isAlive == false && !future.isDone) {
                    future.cancel(true)
                    pendingReadFuture = null
                    isInitialized = false
                    return null
                }
                // Continue polling until deadline or cancellation
            } catch (ie: InterruptedException) {
                Thread.currentThread().interrupt()
                future.cancel(true)
                pendingReadFuture = null
                return null
            } catch (_: Exception) {
                pendingReadFuture = null
                return null
            }
        }
    }

    private fun sendStopOnce(handle: SearchHandle) {
        if (handle.completed.get()) return
        handle.stopRequested.set(true)
        synchronized(writeLock) {
            if (!handle.completed.get() && handle.goSent.get() && handle.stopSent.compareAndSet(false, true)) {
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

    private suspend fun ensureStartedLocked(binary: File) {
        if (isShutDown.get()) throw CancellationException("Stockfish engine shut down")
        if (isInitialized && process?.isAlive == true) return
        forceRestartLocked(binary)
    }

    private suspend fun forceRestartLocked(binary: File) {
        if (isShutDown.get()) throw CancellationException("Stockfish engine shut down")
        forceDestroyProcessLocked()

        val proc = processStarter(binary)
        synchronized(lifecycleLock) {
            if (isShutDown.get()) {
                try { proc.destroyForcibly() } catch (_: Throwable) {}
                throw CancellationException("Stockfish engine shut down")
            }
            process = proc
            writer = BufferedWriter(OutputStreamWriter(proc.outputStream))
            reader = BufferedReader(InputStreamReader(proc.inputStream))
        }

        sendCommandLocked("uci")
        val r = reader ?: error("Engine reader closed")
        val handshakeDeadlineNs = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(HANDSHAKE_TIMEOUT_MS)
        var gotUciOk = false
        while (true) {
            val remMs = TimeUnit.NANOSECONDS.toMillis(handshakeDeadlineNs - System.nanoTime())
            if (remMs <= 0L) break
            val line = readLineLocked(r, timeoutMs = remMs, checkCancellation = false) ?: break
            if (line.startsWith("id name ")) {
                engineName = line.removePrefix("id name ").trim()
            } else if (line == "uciok") {
                gotUciOk = true
                break
            }
        }
        if (!gotUciOk) {
            forceDestroyProcessLocked()
            error("Stockfish terminated or timed out during UCI handshake")
        }

        sendCommandLocked("setoption name UCI_ShowWDL value true")
        applyOptionsLocked(multiPv = desiredConfig.multiPv, useStrengthLimit = false, forceSync = true)
        isInitialized = true
    }

    private suspend fun applyOptionsLocked(
        multiPv: Int,
        useStrengthLimit: Boolean,
        forceSync: Boolean = false
    ) {
        val cfg = desiredConfig.normalized()
        var dirty = forceSync

        if (configuredThreads != cfg.threads) {
            sendCommandLocked("setoption name Threads value ${cfg.threads}")
            configuredThreads = cfg.threads
            dirty = true
        }
        if (configuredHashMb != cfg.hashMb) {
            sendCommandLocked("setoption name Hash value ${cfg.hashMb}")
            configuredHashMb = cfg.hashMb
            dirty = true
        }
        if (configuredMultiPv != multiPv) {
            sendCommandLocked("setoption name MultiPV value $multiPv")
            configuredMultiPv = multiPv
            dirty = true
        }
        val effectiveLimit = useStrengthLimit && cfg.limitStrength
        if (configuredLimitStrength != effectiveLimit) {
            sendCommandLocked("setoption name UCI_LimitStrength value $effectiveLimit")
            configuredLimitStrength = effectiveLimit
            dirty = true
        }
        if (effectiveLimit && configuredUciElo != cfg.uciElo) {
            sendCommandLocked("setoption name UCI_Elo value ${cfg.uciElo}")
            configuredUciElo = cfg.uciElo
            dirty = true
        }
        if (dirty) {
            sendCommandLocked("isready")
            if (!waitForTokenLocked("readyok", HANDSHAKE_TIMEOUT_MS)) {
                forceDestroyProcessLocked()
                error("Stockfish timed out waiting for readyok")
            }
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

    private suspend fun waitForTokenLocked(target: String, timeoutMs: Long): Boolean {
        val r = reader ?: return false
        val deadlineNs = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMs)
        while (true) {
            val remMs = TimeUnit.NANOSECONDS.toMillis(deadlineNs - System.nanoTime())
            if (remMs <= 0L) return false
            val line = readLineLocked(r, timeoutMs = remMs, checkCancellation = false) ?: return false
            if (line == target) return true
        }
    }

    /**
     * Strictly drains stdout until Stockfish emits `bestmove ...` for the aborted search
     * (bounded by [DRAIN_TIMEOUT_MS]), then synchronizes with `isready` -> `readyok`.
     * Forces a clean process kill on timeout so the mutex can never deadlock.
     */
    private suspend fun stopAndDrainLocked(handle: SearchHandle) {
        try {
            val r = reader ?: run {
                isInitialized = false
                return
            }
            sendStopOnce(handle)
            val deadlineNs = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(DRAIN_TIMEOUT_MS)
            while (!handle.completed.get()) {
                val remMs = TimeUnit.NANOSECONDS.toMillis(deadlineNs - System.nanoTime())
                if (remMs <= 0L) {
                    forceDestroyProcessLocked()
                    return
                }
                val line = readLineLocked(r, timeoutMs = remMs, checkCancellation = false)
                if (line == null) {
                    forceDestroyProcessLocked()
                    return
                }
                if (line.startsWith("bestmove ")) {
                    handle.completed.set(true)
                    break
                }
            }
            sendCommandLocked("isready")
            if (!waitForTokenLocked("readyok", DRAIN_TIMEOUT_MS)) {
                forceDestroyProcessLocked()
            }
        } catch (_: Exception) {
            forceDestroyProcessLocked()
        } finally {
            if (activeSearch === handle) activeSearch = null
        }
    }

    private fun forceDestroyProcessLocked() {
        val proc: Process?
        val w: BufferedWriter?
        val r: BufferedReader?
        synchronized(lifecycleLock) {
            activeSearch = null
            isInitialized = false
            configuredThreads = -1
            configuredHashMb = -1
            configuredMultiPv = -1
            configuredLimitStrength = null
            configuredUciElo = -1
            pendingReadFuture?.cancel(true)
            pendingReadFuture = null

            proc = process
            w = writer
            r = reader
            process = null
            writer = null
            reader = null
        }

        try {
            synchronized(writeLock) {
                w?.apply {
                    write("quit\n")
                    flush()
                }
            }
        } catch (_: Exception) {
        }
        try {
            if (proc != null) {
                val exited = try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        proc.waitFor(250, TimeUnit.MILLISECONDS)
                    } else {
                        false
                    }
                } catch (_: Throwable) {
                    // Also handles headless JVM tests where Build.VERSION.SDK_INT is 0
                    proc.waitFor(250, TimeUnit.MILLISECONDS)
                }
                if (!exited) {
                    proc.destroy()
                    val killedCleanly = try {
                        proc.waitFor(150, TimeUnit.MILLISECONDS)
                    } catch (_: Throwable) {
                        false
                    }
                    if (!killedCleanly) {
                        try {
                            proc.destroyForcibly()
                        } catch (_: Throwable) {
                        }
                    }
                }
            }
        } catch (_: Throwable) {
            try {
                proc?.destroyForcibly()
            } catch (_: Throwable) {
            }
        }
        try {
            w?.close()
        } catch (_: Exception) {
        }
        try {
            r?.close()
        } catch (_: Exception) {
        }
    }

    companion object {
        private const val HANDSHAKE_TIMEOUT_MS = 5_000L
        private const val DRAIN_TIMEOUT_MS = 3_000L
        private const val SEARCH_IDLE_TIMEOUT_MS = 35_000L
        private const val INFINITE_IDLE_TIMEOUT_MS = 180_000L
        private const val READ_POLL_SLICE_MS = 350L

        private fun locatePackagedBinary(context: Context): File? {
            val nativeDir = File(context.applicationInfo.nativeLibraryDir)
            val packaged = File(nativeDir, "libstockfish.so")
            if (packaged.exists() && packaged.canExecute()) {
                return packaged
            }
            return null
        }

        private fun newDaemonExecutor(name: String): ExecutorService =
            Executors.newSingleThreadExecutor { runnable ->
                Thread(runnable, name).apply { isDaemon = true }
            }
    }
}
