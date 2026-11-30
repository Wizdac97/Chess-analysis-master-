package com.offlinechess.review.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.offlinechess.review.analysis.GameReviewSummary
import com.offlinechess.review.analysis.MoveClassifier
import com.offlinechess.review.analysis.MoveEvaluationResult
import com.offlinechess.review.audio.ChessSoundEffect
import com.offlinechess.review.audio.ChessSoundPlayer
import com.offlinechess.review.chess.ChessMove
import com.offlinechess.review.chess.ChessPosition
import com.offlinechess.review.chess.GameStatus
import com.offlinechess.review.chess.OpeningBook
import com.offlinechess.review.chess.OpeningInfo
import com.offlinechess.review.chess.PieceColor
import com.offlinechess.review.chess.PieceType
import com.offlinechess.review.engine.EngineAvailability
import com.offlinechess.review.engine.PositionEvaluation
import com.offlinechess.review.engine.StockfishEngine
import com.offlinechess.review.pgn.ParsedPgnGame
import com.offlinechess.review.pgn.PgnMoveNode
import com.offlinechess.review.pgn.PgnParser
import com.offlinechess.review.pgn.SampleGames
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class BoardTheme(
    val displayName: String,
    val lightSquareArgb: Long,
    val darkSquareArgb: Long,
    val highlightArgb: Long
) {
    CLASSIC_GREEN("Tournament Green", 0xFFEBECD0, 0xFF739552, 0xFFF5F682),
    WOOD_BROWN("Walnut Wood", 0xFFF0D9B5, 0xFFB58863, 0xFFCDD26A),
    MIDNIGHT_BLUE("Slate Blue", 0xFFDEE3E6, 0xFF6B8BA4, 0xFF9BC53D)
}

enum class AnalysisSpeed(
    val label: String,
    val depth: Int,
    val moveTimeMs: Long
) {
    FAST("Fast (d12)", 12, 180L),
    BALANCED("Balanced (d13)", 13, 260L),
    DEEP("Deep (d16)", 16, 520L)
}

data class CapturedMaterialInfo(
    val capturedByWhite: List<PieceType> = emptyList(),
    val capturedByBlack: List<PieceType> = emptyList(),
    val whiteMaterialLeadPawns: Int = 0
)

data class ReviewUiState(
    val gameTitle: String = "Paris Opera (Morphy, 1858)",
    val whitePlayer: String = "Paul Morphy",
    val blackPlayer: String = "Duke Karl / Count Isouard",
    val whiteElo: String? = null,
    val blackElo: String? = null,
    val resultTag: String = "1-0",
    val initialFen: String = ChessPosition.INITIAL_FEN,
    val moves: List<PgnMoveNode> = emptyList(),
    val currentPly: Int = 0,
    val currentPosition: ChessPosition = ChessPosition.initial(),
    val capturedMaterial: CapturedMaterialInfo = CapturedMaterialInfo(),
    val gameStatus: GameStatus = GameStatus.IN_PROGRESS,
    val openingInfo: OpeningInfo? = null,
    val isBranchedVariation: Boolean = false,
    val pendingImportedGames: List<ParsedPgnGame> = emptyList(),
    val importWarnings: List<String> = emptyList(),
    val engineAvailability: EngineAvailability? = null,
    val liveEval: PositionEvaluation? = null,
    val lastDisplayedCpWhite: Int? = 20,
    val lastDisplayedMateWhite: Int? = null,
    val evaluationsByPly: Map<Int, MoveEvaluationResult> = emptyMap(),
    val evalWhiteCpTimeline: Map<Int, Int?> = emptyMap(),
    val evalMateTimeline: Map<Int, Int?> = emptyMap(),
    val reviewSummary: GameReviewSummary? = null,
    val isFullReviewRunning: Boolean = false,
    val reviewProgressPly: Int = 0,
    val reviewTotalPlies: Int = 0,
    val isAutoPlaying: Boolean = false,
    val isFlipped: Boolean = false,
    val showBestMoveArrow: Boolean = true,
    val isSoundEnabled: Boolean = true,
    val boardTheme: BoardTheme = BoardTheme.CLASSIC_GREEN,
    val analysisSpeed: AnalysisSpeed = AnalysisSpeed.BALANCED,
    val playVsEngine: Boolean = false,
    val humanColor: PieceColor = PieceColor.WHITE,
    val showReportScreen: Boolean = false,
    val pendingPromotion: Pair<Int, Int>? = null,
    val statusBannerMessage: String? = null
)

class ChessReviewViewModel(application: Application) : AndroidViewModel(application) {

    private val engine = StockfishEngine(application.applicationContext)
    private val soundPlayer = ChessSoundPlayer(application.applicationContext)
    private val positionEvalCache = ConcurrentHashMap<String, PositionEvaluation>()

    private var activeLoadedGame: ParsedPgnGame? = null
    private var liveAnalysisJob: Job? = null
    private var fullReviewJob: Job? = null
    private var backfillJob: Job? = null
    private var autoPlayJob: Job? = null

    private val _uiState = MutableStateFlow(ReviewUiState())
    val uiState: StateFlow<ReviewUiState> = _uiState.asStateFlow()

    init {
        initializeEngineAndDefaultGame()
    }

    private fun initializeEngineAndDefaultGame() {
        viewModelScope.launch {
            val availability = engine.checkAvailability()
            _uiState.update { it.copy(engineAvailability = availability) }

            val defaultSample = SampleGames.all.first()
            val parsed = PgnParser.parseFirst(defaultSample.pgn)
            if (parsed != null) {
                loadParsedGame(parsed, autoStartReview = true)
            } else {
                refreshLiveAnalysisForCurrentPly()
            }
        }
    }

    fun importPgnText(rawText: String, sourceLabel: String = "Shared PGN") {
        val parsedGames = PgnParser.parseAll(rawText)
        if (parsedGames.isEmpty()) {
            _uiState.update {
                it.copy(statusBannerMessage = "No valid chess moves or PGN tags found in $sourceLabel.")
            }
            return
        }
        if (parsedGames.size == 1) {
            loadParsedGame(parsedGames.first(), autoStartReview = true)
        } else {
            _uiState.update {
                it.copy(
                    pendingImportedGames = parsedGames,
                    statusBannerMessage = "Found ${parsedGames.size} games in PGN — select one to load."
                )
            }
        }
    }

    fun selectPendingImportedGame(game: ParsedPgnGame) {
        _uiState.update { it.copy(pendingImportedGames = emptyList()) }
        loadParsedGame(game, autoStartReview = true)
    }

    fun dismissPendingGamesPicker() {
        _uiState.update { it.copy(pendingImportedGames = emptyList()) }
    }

    fun loadSampleGame(pgn: String) {
        val parsed = PgnParser.parseFirst(pgn) ?: return
        loadParsedGame(parsed, autoStartReview = true)
    }

    fun loadParsedGame(game: ParsedPgnGame, autoStartReview: Boolean = true) {
        cancelBackgroundJobs()
        activeLoadedGame = game
        val startPos = ChessPosition.fromFen(game.initialFen)
        val sanHistory = game.mainline.map { it.san }
        val opening = OpeningBook.findOpening(sanHistory, game.initialFen)
            ?: if (!game.opening.isNullOrBlank()) OpeningInfo(game.eco ?: "", game.opening!!) else null

        val cachedStart = positionEvalCache[game.initialFen]
        val initialTimelineCp = mutableMapOf<Int, Int?>()
        val initialTimelineMate = mutableMapOf<Int, Int?>()
        if (cachedStart != null) {
            initialTimelineCp[0] = cachedStart.scoreCpWhite
            initialTimelineMate[0] = cachedStart.mateWhite
        }

        _uiState.update {
            it.copy(
                gameTitle = game.event,
                whitePlayer = game.white,
                blackPlayer = game.black,
                whiteElo = game.whiteElo,
                blackElo = game.blackElo,
                resultTag = game.result,
                initialFen = game.initialFen,
                moves = game.mainline,
                currentPly = 0,
                currentPosition = startPos,
                capturedMaterial = computeCapturedMaterial(startPos),
                gameStatus = startPos.evaluateGameStatus(),
                openingInfo = opening,
                isBranchedVariation = false,
                importWarnings = game.warnings,
                liveEval = cachedStart,
                lastDisplayedCpWhite = cachedStart?.scoreCpWhite ?: 20,
                lastDisplayedMateWhite = cachedStart?.mateWhite,
                evaluationsByPly = emptyMap(),
                evalWhiteCpTimeline = initialTimelineCp,
                evalMateTimeline = initialTimelineMate,
                reviewSummary = null,
                isFullReviewRunning = false,
                reviewProgressPly = 0,
                reviewTotalPlies = game.mainline.size,
                isAutoPlaying = false,
                pendingPromotion = null,
                statusBannerMessage = if (game.warnings.isNotEmpty()) game.warnings.first() else null
            )
        }

        if (autoStartReview && _uiState.value.engineAvailability is EngineAvailability.Available && game.mainline.isNotEmpty()) {
            startFullGameReview()
        } else {
            refreshLiveAnalysisForCurrentPly()
        }
    }

    fun startNewFreeBoard() {
        cancelBackgroundJobs()
        activeLoadedGame = null
        val start = ChessPosition.initial()
        val cached = positionEvalCache[ChessPosition.INITIAL_FEN]
        _uiState.update {
            it.copy(
                gameTitle = "Analysis Board",
                whitePlayer = "White",
                blackPlayer = "Black",
                whiteElo = null,
                blackElo = null,
                resultTag = "*",
                initialFen = ChessPosition.INITIAL_FEN,
                moves = emptyList(),
                currentPly = 0,
                currentPosition = start,
                capturedMaterial = CapturedMaterialInfo(),
                gameStatus = GameStatus.IN_PROGRESS,
                openingInfo = null,
                isBranchedVariation = false,
                importWarnings = emptyList(),
                liveEval = cached,
                lastDisplayedCpWhite = cached?.scoreCpWhite ?: 20,
                lastDisplayedMateWhite = cached?.mateWhite,
                evaluationsByPly = emptyMap(),
                evalWhiteCpTimeline = emptyMap(),
                evalMateTimeline = emptyMap(),
                reviewSummary = null,
                isFullReviewRunning = false,
                reviewProgressPly = 0,
                reviewTotalPlies = 0,
                isAutoPlaying = false,
                pendingPromotion = null,
                statusBannerMessage = null
            )
        }
        refreshLiveAnalysisForCurrentPly()
    }

    fun returnToMainlineGame() {
        val loaded = activeLoadedGame ?: return
        val preservePly = _uiState.value.currentPly.coerceAtMost(loaded.mainline.size)
        val preservedEvals = _uiState.value.evaluationsByPly.filterKeys { it <= loaded.mainline.size }
        val startPos = loaded.positionAtPly(preservePly)
        val cached = positionEvalCache[startPos.toFen()]
        _uiState.update {
            it.copy(
                moves = loaded.mainline,
                currentPly = preservePly,
                currentPosition = startPos,
                capturedMaterial = computeCapturedMaterial(startPos),
                gameStatus = computeGameStatusAtPly(loaded.initialFen, loaded.mainline, preservePly),
                isBranchedVariation = false,
                evaluationsByPly = preservedEvals,
                liveEval = cached,
                lastDisplayedCpWhite = cached?.scoreCpWhite ?: it.lastDisplayedCpWhite,
                lastDisplayedMateWhite = cached?.mateWhite,
                reviewTotalPlies = loaded.mainline.size
            )
        }
        if (preservedEvals.size < loaded.mainline.size && !_uiState.value.isFullReviewRunning) {
            backfillMissingPlies()
        } else {
            refreshLiveAnalysisForCurrentPly()
        }
    }

    fun jumpToPly(targetPly: Int, playAudio: Boolean = true) {
        stopAutoPlay()
        val state = _uiState.value
        val clamped = targetPly.coerceIn(0, state.moves.size)
        if (clamped == state.currentPly && state.liveEval != null) return

        val pos = if (clamped == 0) {
            ChessPosition.fromFen(state.initialFen)
        } else {
            ChessPosition.fromFen(state.moves[clamped - 1].fenAfter)
        }
        val status = computeGameStatusAtPly(state.initialFen, state.moves, clamped)

        if (playAudio) {
            if (clamped > 0) {
                val node = state.moves[clamped - 1]
                val posBefore = ChessPosition.fromFen(node.fenBefore)
                soundPlayer.play(resolveSoundEffect(posBefore, node.move, pos, status))
            } else if (clamped != state.currentPly) {
                soundPlayer.play(ChessSoundEffect.MOVE)
            }
        }

        val fen = pos.toFen()
        val cached = positionEvalCache[fen]
        val classifiedAtPly = state.evaluationsByPly[clamped]

        _uiState.update {
            it.copy(
                currentPly = clamped,
                currentPosition = pos,
                capturedMaterial = computeCapturedMaterial(pos),
                gameStatus = status,
                liveEval = cached,
                lastDisplayedCpWhite = cached?.scoreCpWhite
                    ?: classifiedAtPly?.scoreCpWhiteAfter
                    ?: it.lastDisplayedCpWhite,
                lastDisplayedMateWhite = cached?.mateWhite ?: classifiedAtPly?.mateWhiteAfter,
                pendingPromotion = null
            )
        }

        if (!state.isFullReviewRunning) {
            refreshLiveAnalysisForCurrentPly()
        }
    }

    fun stepForward() = jumpToPly(_uiState.value.currentPly + 1)
    fun stepBackward() = jumpToPly(_uiState.value.currentPly - 1)
    fun jumpToStart() = jumpToPly(0)
    fun jumpToEnd() = jumpToPly(_uiState.value.moves.size)

    fun toggleAutoPlay() {
        if (_uiState.value.isAutoPlaying) {
            stopAutoPlay()
            return
        }
        if (_uiState.value.currentPly >= _uiState.value.moves.size) {
            jumpToPly(0, playAudio = false)
        }
        _uiState.update { it.copy(isAutoPlaying = true) }
        autoPlayJob?.cancel()
        autoPlayJob = viewModelScope.launch {
            while (true) {
                delay(1100L)
                val s = _uiState.value
                if (!s.isAutoPlaying || s.currentPly >= s.moves.size) {
                    _uiState.update { it.copy(isAutoPlaying = false) }
                    break
                }
                val nextPly = s.currentPly + 1
                val node = s.moves[nextPly - 1]
                val posBefore = ChessPosition.fromFen(node.fenBefore)
                val pos = ChessPosition.fromFen(node.fenAfter)
                val status = computeGameStatusAtPly(s.initialFen, s.moves, nextPly)
                soundPlayer.play(resolveSoundEffect(posBefore, node.move, pos, status))

                val cached = positionEvalCache[pos.toFen()]
                val clsEval = s.evaluationsByPly[nextPly]
                _uiState.update {
                    it.copy(
                        currentPly = nextPly,
                        currentPosition = pos,
                        capturedMaterial = computeCapturedMaterial(pos),
                        gameStatus = status,
                        liveEval = cached,
                        lastDisplayedCpWhite = cached?.scoreCpWhite ?: clsEval?.scoreCpWhiteAfter ?: it.lastDisplayedCpWhite,
                        lastDisplayedMateWhite = cached?.mateWhite ?: clsEval?.mateWhiteAfter
                    )
                }
                if (!s.isFullReviewRunning) {
                    refreshLiveAnalysisForCurrentPly()
                }
            }
        }
    }

    private fun stopAutoPlay() {
        autoPlayJob?.cancel()
        autoPlayJob = null
        if (_uiState.value.isAutoPlaying) {
            _uiState.update { it.copy(isAutoPlaying = false) }
        }
    }

    fun toggleFlipBoard() {
        _uiState.update { it.copy(isFlipped = !it.isFlipped) }
    }

    fun toggleBestMoveArrow() {
        _uiState.update { it.copy(showBestMoveArrow = !it.showBestMoveArrow) }
    }

    fun toggleSound() {
        _uiState.update {
            val next = !it.isSoundEnabled
            soundPlayer.isEnabled = next
            it.copy(isSoundEnabled = next)
        }
    }

    fun cycleBoardTheme() {
        _uiState.update {
            val all = BoardTheme.values()
            val next = all[(it.boardTheme.ordinal + 1) % all.size]
            it.copy(boardTheme = next)
        }
    }

    fun cycleAnalysisSpeed() {
        _uiState.update {
            val all = AnalysisSpeed.values()
            val next = all[(it.analysisSpeed.ordinal + 1) % all.size]
            it.copy(analysisSpeed = next)
        }
    }

    fun togglePlayVsEngine() {
        _uiState.update { s ->
            val enabled = !s.playVsEngine
            s.copy(
                playVsEngine = enabled,
                humanColor = if (s.isFlipped) PieceColor.BLACK else PieceColor.WHITE,
                statusBannerMessage = if (enabled) "Playing vs Stockfish — moves are classified live." else null
            )
        }
        val state = _uiState.value
        if (state.playVsEngine && state.currentPosition.sideToMove != state.humanColor) {
            triggerEngineReplyIfNeeded()
        }
    }

    fun dismissBanner() {
        _uiState.update { it.copy(statusBannerMessage = null) }
    }

    fun openReportScreen() {
        val state = _uiState.value
        _uiState.update { it.copy(showReportScreen = true) }
        if (state.moves.isNotEmpty() &&
            !state.isFullReviewRunning &&
            state.evaluationsByPly.size < state.moves.size &&
            state.engineAvailability is EngineAvailability.Available
        ) {
            startFullGameReview()
        }
    }

    fun closeReportScreen() {
        _uiState.update { it.copy(showReportScreen = false) }
    }

    fun jumpToPlyFromReport(targetPly: Int) {
        _uiState.update { it.copy(showReportScreen = false) }
        jumpToPly(targetPly)
    }

    fun startInteractiveReviewFromReport() {
        val state = _uiState.value
        _uiState.update { it.copy(showReportScreen = false) }
        if (state.moves.isNotEmpty()) {
            if (state.evaluationsByPly.size < state.moves.size &&
                !state.isFullReviewRunning &&
                state.engineAvailability is EngineAvailability.Available
            ) {
                startFullGameReview()
            }
            if (state.currentPly == 0 || state.currentPly >= state.moves.size) {
                jumpToPly(1, playAudio = false)
            }
        }
    }

    fun showBestLineMove() {
        val state = _uiState.value
        val pvHead = state.liveEval?.bestMoveUci ?: return
        val move = state.currentPosition.uciToMove(pvHead) ?: return
        tryUserMove(move.from, move.to)
    }

    fun tryUserMove(fromSq: Int, toSq: Int): Boolean {
        val state = _uiState.value
        val pos = state.currentPosition
        val matching = pos.legalMoves().filter { it.from == fromSq && it.to == toSq }
        if (matching.isEmpty()) return false

        if (matching.any { it.promotion != null }) {
            _uiState.update { it.copy(pendingPromotion = fromSq to toSq) }
            return true
        }

        commitMove(matching.first())
        return true
    }

    fun confirmPromotion(pieceType: PieceType) {
        val pending = _uiState.value.pendingPromotion ?: return
        val pos = _uiState.value.currentPosition
        val move = pos.legalMoves().firstOrNull {
            it.from == pending.first && it.to == pending.second && it.promotion == pieceType
        }
        _uiState.update { it.copy(pendingPromotion = null) }
        if (move != null) {
            commitMove(move)
        }
    }

    fun cancelPromotion() {
        _uiState.update { it.copy(pendingPromotion = null) }
    }

    private fun commitMove(move: ChessMove) {
        stopAutoPlay()
        fullReviewJob?.cancel()
        backfillJob?.cancel()
        val state = _uiState.value
        val pos = state.currentPosition
        val san = pos.moveToSan(move)
        val nextPos = pos.applyMove(move)
        val uci = move.toUci()

        val prefixMoves = state.moves.take(state.currentPly)
        val nextExisting = state.moves.getOrNull(state.currentPly)
        val followsExistingLine = nextExisting != null && nextExisting.uci == uci

        val updatedMoves = if (followsExistingLine) {
            state.moves
        } else {
            val newNode = PgnMoveNode(
                ply = state.currentPly + 1,
                moveNumber = pos.fullMoveNumber,
                isWhiteMove = pos.sideToMove == PieceColor.WHITE,
                san = san,
                uci = uci,
                move = move,
                fenBefore = pos.toFen(),
                fenAfter = nextPos.toFen()
            )
            prefixMoves + newNode
        }

        val newPly = state.currentPly + 1
        val branched = activeLoadedGame != null && !followsExistingLine &&
            (activeLoadedGame?.mainline?.getOrNull(newPly - 1)?.uci != uci)
        val newStatus = computeGameStatusAtPly(state.initialFen, updatedMoves, newPly)

        soundPlayer.play(resolveSoundEffect(pos, move, nextPos, newStatus))

        val updatedEvals = if (followsExistingLine) {
            state.evaluationsByPly
        } else {
            state.evaluationsByPly.filterKeys { it < newPly }
        }
        val updatedCpTimeline = if (followsExistingLine) {
            state.evalWhiteCpTimeline
        } else {
            state.evalWhiteCpTimeline.filterKeys { it < newPly }
        }
        val updatedMateTimeline = if (followsExistingLine) {
            state.evalMateTimeline
        } else {
            state.evalMateTimeline.filterKeys { it < newPly }
        }
        val opening = OpeningBook.findOpening(updatedMoves.take(newPly).map { it.san }, state.initialFen)
            ?: state.openingInfo
        val cachedAfter = positionEvalCache[nextPos.toFen()]

        _uiState.update {
            it.copy(
                moves = updatedMoves,
                currentPly = newPly,
                currentPosition = nextPos,
                capturedMaterial = computeCapturedMaterial(nextPos),
                gameStatus = newStatus,
                openingInfo = opening,
                isBranchedVariation = it.isBranchedVariation || branched,
                evaluationsByPly = updatedEvals,
                evalWhiteCpTimeline = updatedCpTimeline,
                evalMateTimeline = updatedMateTimeline,
                liveEval = cachedAfter,
                lastDisplayedCpWhite = cachedAfter?.scoreCpWhite ?: it.lastDisplayedCpWhite,
                lastDisplayedMateWhite = cachedAfter?.mateWhite,
                isFullReviewRunning = false,
                reviewTotalPlies = updatedMoves.size,
                pendingPromotion = null
            )
        }

        refreshLiveAnalysisForCurrentPly {
            if (_uiState.value.playVsEngine && newStatus == GameStatus.IN_PROGRESS) {
                triggerEngineReplyIfNeeded()
            } else {
                backfillMissingPlies()
            }
        }
    }

    private fun triggerEngineReplyIfNeeded() {
        val state = _uiState.value
        if (!state.playVsEngine) return
        if (state.currentPosition.sideToMove == state.humanColor) return
        if (state.gameStatus != GameStatus.IN_PROGRESS) return
        if (state.engineAvailability !is EngineAvailability.Available) return

        viewModelScope.launch {
            val fen = _uiState.value.currentPosition.toFen()
            val eval = positionEvalCache[fen]
                ?: engine.analyzePositionOnce(fen, targetDepth = 12, moveTimeMs = 300L, multiPv = 2)
                ?: return@launch
            positionEvalCache[fen] = eval
            val bestUci = eval.bestMoveUci ?: return@launch
            val current = _uiState.value
            if (current.currentPosition.toFen() != fen) return@launch
            val reply = current.currentPosition.uciToMove(bestUci) ?: return@launch
            commitMove(reply)
        }
    }

    fun startFullGameReview() {
        val state = _uiState.value
        if (state.moves.isEmpty()) return
        if (state.engineAvailability !is EngineAvailability.Available) {
            _uiState.update {
                it.copy(statusBannerMessage = "Stockfish engine unavailable on this ABI — live board remains usable.")
            }
            return
        }

        liveAnalysisJob?.cancel()
        backfillJob?.cancel()
        fullReviewJob?.cancel()
        val speed = state.analysisSpeed
        val movesSnapshot = state.moves
        val initialFenSnapshot = state.initialFen

        fullReviewJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isFullReviewRunning = true,
                    reviewProgressPly = 0,
                    reviewTotalPlies = movesSnapshot.size,
                    evaluationsByPly = emptyMap(),
                    evalWhiteCpTimeline = emptyMap(),
                    evalMateTimeline = emptyMap(),
                    reviewSummary = null
                )
            }

            try {
                var prevEval = positionEvalCache[initialFenSnapshot]
                    ?.takeIf { it.depth >= speed.depth && it.lines.isNotEmpty() }
                    ?: engine.analyzePositionOnce(
                        fen = initialFenSnapshot,
                        targetDepth = speed.depth,
                        moveTimeMs = speed.moveTimeMs,
                        multiPv = 2
                    )
                if (prevEval != null) {
                    positionEvalCache[initialFenSnapshot] = prevEval
                    _uiState.update { s ->
                        s.copy(
                            evalWhiteCpTimeline = s.evalWhiteCpTimeline + (0 to prevEval?.scoreCpWhite),
                            evalMateTimeline = s.evalMateTimeline + (0 to prevEval?.mateWhite),
                            liveEval = if (s.currentPly == 0) prevEval else s.liveEval,
                            lastDisplayedCpWhite = if (s.currentPly == 0) prevEval?.scoreCpWhite else s.lastDisplayedCpWhite,
                            lastDisplayedMateWhite = if (s.currentPly == 0) prevEval?.mateWhite else s.lastDisplayedMateWhite
                        )
                    }
                }

                val sanPrefix = mutableListOf<String>()
                var stillInBook = initialFenSnapshot == ChessPosition.INITIAL_FEN

                for (i in movesSnapshot.indices) {
                    val node = movesSnapshot[i]
                    sanPrefix += node.san
                    val isBookMove = if (stillInBook) {
                        val matches = OpeningBook.isBookPrefix(sanPrefix, initialFenSnapshot)
                        if (!matches) stillInBook = false
                        matches
                    } else {
                        false
                    }

                    val posBefore = ChessPosition.fromFen(node.fenBefore)
                    val posAfter = ChessPosition.fromFen(node.fenAfter)
                    val isTerminalAfter = posAfter.legalMoves().isEmpty()

                    val prevEvalSnapshot = prevEval?.takeIf { it.depth >= speed.depth && it.lines.isNotEmpty() }
                        ?: engine.analyzePositionOnce(
                            fen = node.fenBefore,
                            targetDepth = speed.depth,
                            moveTimeMs = speed.moveTimeMs,
                            multiPv = 2
                        )?.also { positionEvalCache[node.fenBefore] = it }

                    val afterEval = if (isTerminalAfter) {
                        PositionEvaluation(fen = node.fenAfter, depth = 99, isSearching = false)
                    } else {
                        positionEvalCache[node.fenAfter]?.takeIf {
                            it.depth >= speed.depth && it.lines.isNotEmpty()
                        } ?: engine.analyzePositionOnce(
                            fen = node.fenAfter,
                            targetDepth = speed.depth,
                            moveTimeMs = speed.moveTimeMs,
                            multiPv = 2
                        )
                    }

                    if (afterEval != null && !isTerminalAfter) {
                        positionEvalCache[node.fenAfter] = afterEval
                    }

                    val prevToSq = movesSnapshot.getOrNull(i - 1)?.move?.to
                    val result = MoveClassifier.classifyMove(
                        ply = node.ply,
                        positionBefore = posBefore,
                        move = node.move,
                        san = node.san,
                        evalBefore = prevEvalSnapshot,
                        evalAfter = afterEval,
                        isBookMove = isBookMove,
                        previousMoveToSquare = prevToSq
                    )

                    _uiState.update { s ->
                        if (s.moves != movesSnapshot) return@update s
                        val nextMap = s.evaluationsByPly + (node.ply to result)
                        val nextCpTimeline = s.evalWhiteCpTimeline + (node.ply to result.scoreCpWhiteAfter)
                        val nextMateTimeline = s.evalMateTimeline + (node.ply to result.mateWhiteAfter)
                        val summary = MoveClassifier.computeGameSummary(
                            results = nextMap.values.sortedBy { it.ply },
                            totalPlies = movesSnapshot.size
                        )
                        val isAtCurrent = s.currentPly == node.ply
                        s.copy(
                            evaluationsByPly = nextMap,
                            evalWhiteCpTimeline = nextCpTimeline,
                            evalMateTimeline = nextMateTimeline,
                            reviewSummary = summary,
                            reviewProgressPly = node.ply,
                            liveEval = if (isAtCurrent) afterEval else s.liveEval,
                            lastDisplayedCpWhite = if (isAtCurrent) {
                                result.scoreCpWhiteAfter ?: s.lastDisplayedCpWhite
                            } else {
                                s.lastDisplayedCpWhite
                            },
                            lastDisplayedMateWhite = if (isAtCurrent) result.mateWhiteAfter else s.lastDisplayedMateWhite
                        )
                    }

                    prevEval = afterEval
                }
            } finally {
                _uiState.update { it.copy(isFullReviewRunning = false) }
                refreshLiveAnalysisForCurrentPly()
            }
        }
    }

    /**
     * Ensures every move in the current move list receives a Chess.com classification badge
     * even if the user navigated or played multiple moves faster than Stockfish finished.
     */
    private fun backfillMissingPlies() {
        val state = _uiState.value
        if (state.isFullReviewRunning || state.moves.isEmpty()) return
        if (state.engineAvailability !is EngineAvailability.Available) return
        val missingIndices = state.moves.indices.filter { idx ->
            !state.evaluationsByPly.containsKey(state.moves[idx].ply)
        }
        if (missingIndices.isEmpty()) return

        backfillJob?.cancel()
        val movesSnapshot = state.moves
        val initialFenSnapshot = state.initialFen

        backfillJob = viewModelScope.launch {
            for (i in missingIndices) {
                val cur = _uiState.value
                if (cur.moves != movesSnapshot || cur.isFullReviewRunning) break
                val node = movesSnapshot[i]
                if (cur.evaluationsByPly.containsKey(node.ply)) continue

                val posBefore = ChessPosition.fromFen(node.fenBefore)
                val posAfter = ChessPosition.fromFen(node.fenAfter)
                val isTerminalAfter = posAfter.legalMoves().isEmpty()

                val evalBefore = positionEvalCache[node.fenBefore]?.takeIf { it.depth >= 12 && it.lines.isNotEmpty() }
                    ?: engine.analyzePositionOnce(
                        fen = node.fenBefore,
                        targetDepth = 13,
                        moveTimeMs = 240L,
                        multiPv = 2
                    )?.also { positionEvalCache[node.fenBefore] = it }

                val evalAfter = if (isTerminalAfter) {
                    PositionEvaluation(fen = node.fenAfter, depth = 99, isSearching = false)
                } else {
                    positionEvalCache[node.fenAfter]?.takeIf { it.depth >= 12 && it.lines.isNotEmpty() }
                        ?: engine.analyzePositionOnce(
                            fen = node.fenAfter,
                            targetDepth = 13,
                            moveTimeMs = 240L,
                            multiPv = 2
                        )?.also { positionEvalCache[node.fenAfter] = it }
                }

                val isBook = OpeningBook.isBookPrefix(
                    movesSnapshot.take(i + 1).map { it.san },
                    initialFenSnapshot
                )
                val prevToSq = movesSnapshot.getOrNull(i - 1)?.move?.to
                val result = MoveClassifier.classifyMove(
                    ply = node.ply,
                    positionBefore = posBefore,
                    move = node.move,
                    san = node.san,
                    evalBefore = evalBefore,
                    evalAfter = evalAfter,
                    isBookMove = isBook,
                    previousMoveToSquare = prevToSq
                )

                _uiState.update { s ->
                    if (s.moves != movesSnapshot) return@update s
                    val nextMap = s.evaluationsByPly + (node.ply to result)
                    val summary = MoveClassifier.computeGameSummary(
                        results = nextMap.values.sortedBy { it.ply },
                        totalPlies = movesSnapshot.size
                    )
                    s.copy(
                        evaluationsByPly = nextMap,
                        evalWhiteCpTimeline = s.evalWhiteCpTimeline + (node.ply to result.scoreCpWhiteAfter),
                        evalMateTimeline = s.evalMateTimeline + (node.ply to result.mateWhiteAfter),
                        reviewSummary = summary
                    )
                }
            }
        }
    }

    private fun refreshLiveAnalysisForCurrentPly(onFirstDepthAvailable: (() -> Unit)? = null) {
        liveAnalysisJob?.cancel()
        backfillJob?.cancel()
        val state = _uiState.value
        val fen = state.currentPosition.toFen()
        val cached = positionEvalCache[fen]
        _uiState.update {
            it.copy(
                liveEval = cached,
                lastDisplayedCpWhite = cached?.scoreCpWhite ?: it.lastDisplayedCpWhite,
                lastDisplayedMateWhite = cached?.mateWhite ?: if (cached != null) null else it.lastDisplayedMateWhite
            )
        }

        if (state.engineAvailability !is EngineAvailability.Available) return
        if (state.gameStatus != GameStatus.IN_PROGRESS) {
            if (state.currentPly > 0) {
                val node = state.moves[state.currentPly - 1]
                val posBefore = ChessPosition.fromFen(node.fenBefore)
                val evalBefore = positionEvalCache[node.fenBefore]
                val terminalEval = PositionEvaluation(fen = fen, depth = 99, isSearching = false)
                val result = MoveClassifier.classifyMove(
                    ply = node.ply,
                    positionBefore = posBefore,
                    move = node.move,
                    san = node.san,
                    evalBefore = evalBefore,
                    evalAfter = terminalEval,
                    isBookMove = false,
                    previousMoveToSquare = state.moves.getOrNull(state.currentPly - 2)?.move?.to
                )
                _uiState.update { s ->
                    val nextMap = s.evaluationsByPly + (node.ply to result)
                    s.copy(
                        liveEval = null,
                        evaluationsByPly = nextMap,
                        evalWhiteCpTimeline = s.evalWhiteCpTimeline + (node.ply to result.scoreCpWhiteAfter),
                        evalMateTimeline = s.evalMateTimeline + (node.ply to result.mateWhiteAfter),
                        lastDisplayedCpWhite = result.scoreCpWhiteAfter,
                        lastDisplayedMateWhite = result.mateWhiteAfter,
                        reviewSummary = MoveClassifier.computeGameSummary(
                            results = nextMap.values.sortedBy { it.ply },
                            totalPlies = s.moves.size
                        )
                    )
                }
            }
            return
        }

        if (cached != null && cached.depth >= 15 && cached.lines.isNotEmpty() &&
            (state.currentPly == 0 || state.evaluationsByPly.containsKey(state.currentPly))
        ) {
            onFirstDepthAvailable?.invoke()
            return
        }

        val plyAtLaunch = state.currentPly
        val movesAtLaunch = state.moves
        val initialFenAtLaunch = state.initialFen
        val minStream = if (cached != null && cached.lines.isNotEmpty()) {
            maxOf(8, cached.depth + 1)
        } else {
            8
        }

        liveAnalysisJob = viewModelScope.launch {
            var evalBeforeForPly: PositionEvaluation? = null
            var isBookPly = false
            val needsClassification = plyAtLaunch > 0 &&
                !_uiState.value.evaluationsByPly.containsKey(plyAtLaunch)
            if (needsClassification) {
                val node = movesAtLaunch[plyAtLaunch - 1]
                isBookPly = OpeningBook.isBookPrefix(
                    movesAtLaunch.take(plyAtLaunch).map { it.san },
                    initialFenAtLaunch
                )
                evalBeforeForPly = positionEvalCache[node.fenBefore]?.takeIf { it.depth >= 12 && it.lines.isNotEmpty() }
                if (evalBeforeForPly == null) {
                    evalBeforeForPly = engine.analyzePositionOnce(
                        fen = node.fenBefore,
                        targetDepth = 13,
                        moveTimeMs = 240L,
                        multiPv = 2
                    )
                    if (evalBeforeForPly != null) {
                        positionEvalCache[node.fenBefore] = evalBeforeForPly
                    }
                }
            }

            var triggeredCallback = false
            engine.analyzePositionStream(
                fen = fen,
                targetDepth = 15,
                moveTimeMs = 600L,
                multiPv = 2,
                minStreamDepth = minStream
            ).collect { eval ->
                if (eval.lines.isNotEmpty()) {
                    val prevCached = positionEvalCache[fen]
                    if (prevCached == null || eval.depth >= prevCached.depth) {
                        positionEvalCache[fen] = eval
                    }
                }

                _uiState.update { s ->
                    if (s.currentPosition.toFen() != fen) return@update s
                    var updatedEvals = s.evaluationsByPly
                    if (plyAtLaunch > 0 && eval.lines.isNotEmpty() && !s.evaluationsByPly.containsKey(plyAtLaunch)) {
                        val node = movesAtLaunch.getOrNull(plyAtLaunch - 1)
                        if (node != null && node.fenAfter == fen) {
                            val posBefore = ChessPosition.fromFen(node.fenBefore)
                            val prevToSq = movesAtLaunch.getOrNull(plyAtLaunch - 2)?.move?.to
                            val classified = MoveClassifier.classifyMove(
                                ply = node.ply,
                                positionBefore = posBefore,
                                move = node.move,
                                san = node.san,
                                evalBefore = evalBeforeForPly,
                                evalAfter = eval,
                                isBookMove = isBookPly,
                                previousMoveToSquare = prevToSq
                            )
                            updatedEvals = s.evaluationsByPly + (node.ply to classified)
                        }
                    }

                    val summary = if (updatedEvals.isNotEmpty()) {
                        MoveClassifier.computeGameSummary(
                            results = updatedEvals.values.sortedBy { it.ply },
                            totalPlies = s.moves.size
                        )
                    } else {
                        s.reviewSummary
                    }

                    val hasScore = eval.lines.isNotEmpty()
                    val existingEvalDepth = s.liveEval?.depth ?: 0
                    val acceptNewEval = hasScore && eval.depth >= existingEvalDepth
                    s.copy(
                        liveEval = if (acceptNewEval || !eval.isSearching && s.liveEval == null) eval else s.liveEval,
                        lastDisplayedCpWhite = if (acceptNewEval) eval.scoreCpWhite else s.lastDisplayedCpWhite,
                        lastDisplayedMateWhite = if (acceptNewEval) eval.mateWhite else s.lastDisplayedMateWhite,
                        evaluationsByPly = updatedEvals,
                        evalWhiteCpTimeline = if (acceptNewEval && !s.evalWhiteCpTimeline.containsKey(plyAtLaunch)) {
                            s.evalWhiteCpTimeline + (plyAtLaunch to eval.scoreCpWhite)
                        } else {
                            s.evalWhiteCpTimeline
                        },
                        evalMateTimeline = if (acceptNewEval && !s.evalMateTimeline.containsKey(plyAtLaunch)) {
                            s.evalMateTimeline + (plyAtLaunch to eval.mateWhite)
                        } else {
                            s.evalMateTimeline
                        },
                        reviewSummary = summary
                    )
                }

                if (!triggeredCallback && !eval.isSearching) {
                    triggeredCallback = true
                    onFirstDepthAvailable?.invoke()
                }
            }
        }
    }

    private fun resolveSoundEffect(
        posBefore: ChessPosition,
        move: ChessMove,
        posAfter: ChessPosition,
        statusAfter: GameStatus
    ): ChessSoundEffect {
        return when {
            statusAfter != GameStatus.IN_PROGRESS -> ChessSoundEffect.GAME_END
            posAfter.isInCheck(posAfter.sideToMove) -> ChessSoundEffect.CHECK
            move.promotion != null -> ChessSoundEffect.PROMOTE
            move.isCastling -> ChessSoundEffect.CASTLE
            posBefore.pieceAt(move.to) != null || move.isEnPassant -> ChessSoundEffect.CAPTURE
            else -> ChessSoundEffect.MOVE
        }
    }

    private fun computeCapturedMaterial(pos: ChessPosition): CapturedMaterialInfo {
        val startingCounts = mapOf(
            PieceType.QUEEN to 1,
            PieceType.ROOK to 2,
            PieceType.BISHOP to 2,
            PieceType.KNIGHT to 2,
            PieceType.PAWN to 8
        )
        val whiteAlive = mutableMapOf<PieceType, Int>()
        val blackAlive = mutableMapOf<PieceType, Int>()

        for (sq in 0..63) {
            val p = pos.pieceAt(sq) ?: continue
            if (p.type == PieceType.KING) continue
            val map = if (p.color == PieceColor.WHITE) whiteAlive else blackAlive
            map[p.type] = (map[p.type] ?: 0) + 1
        }

        val capturedByWhite = mutableListOf<PieceType>()
        val capturedByBlack = mutableListOf<PieceType>()
        for ((type, startQty) in startingCounts) {
            val missingBlack = (startQty - (blackAlive[type] ?: 0)).coerceAtLeast(0)
            repeat(missingBlack) { capturedByWhite += type }

            val missingWhite = (startQty - (whiteAlive[type] ?: 0)).coerceAtLeast(0)
            repeat(missingWhite) { capturedByBlack += type }
        }

        val whiteCp = pos.materialScore(PieceColor.WHITE)
        val blackCp = pos.materialScore(PieceColor.BLACK)
        val leadPawns = (whiteCp - blackCp) / 100

        return CapturedMaterialInfo(
            capturedByWhite = capturedByWhite,
            capturedByBlack = capturedByBlack,
            whiteMaterialLeadPawns = leadPawns
        )
    }

    private fun computeGameStatusAtPly(
        initialFen: String,
        moves: List<PgnMoveNode>,
        ply: Int
    ): GameStatus {
        val pos = if (ply == 0) ChessPosition.fromFen(initialFen)
        else ChessPosition.fromFen(moves[ply - 1].fenAfter)

        val keys = ArrayList<String>(ply + 1)
        keys.add(ChessPosition.fromFen(initialFen).repetitionKey())
        for (i in 0 until ply.coerceAtMost(moves.size)) {
            val fenParts = moves[i].fenAfter.split(' ')
            keys.add(fenParts.take(4).joinToString(" "))
        }
        return pos.evaluateGameStatus(keys)
    }

    private fun cancelBackgroundJobs() {
        stopAutoPlay()
        fullReviewJob?.cancel()
        backfillJob?.cancel()
        liveAnalysisJob?.cancel()
    }

    override fun onCleared() {
        cancelBackgroundJobs()
        engine.shutdown()
        soundPlayer.release()
        super.onCleared()
    }
}
