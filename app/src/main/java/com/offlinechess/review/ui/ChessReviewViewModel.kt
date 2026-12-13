package com.offlinechess.review.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.offlinechess.review.analysis.GameReviewSummary
import com.offlinechess.review.analysis.MoveClassifier
import com.offlinechess.review.analysis.MoveEvaluationResult
import com.offlinechess.review.audio.ChessSoundEffect
import com.offlinechess.review.audio.ChessSoundPlayer
import com.offlinechess.review.chess.CastlingRights
import com.offlinechess.review.chess.ChessMove
import com.offlinechess.review.chess.ChessPosition
import com.offlinechess.review.chess.GameStatus
import com.offlinechess.review.chess.OpeningBook
import com.offlinechess.review.chess.OpeningInfo
import com.offlinechess.review.chess.Piece
import com.offlinechess.review.chess.PieceColor
import com.offlinechess.review.chess.PieceType
import com.offlinechess.review.engine.EngineAvailability
import com.offlinechess.review.engine.EngineConfig
import com.offlinechess.review.engine.PositionEvaluation
import com.offlinechess.review.engine.StockfishEngine
import com.offlinechess.review.engine.StockfishUciGuard
import com.offlinechess.review.online.ConnectedAccounts
import com.offlinechess.review.online.OnlineChessClient
import com.offlinechess.review.online.OnlineFetchResult
import com.offlinechess.review.online.OnlinePlatform
import com.offlinechess.review.pgn.CachedGameReview
import com.offlinechess.review.pgn.ParsedPgnGame
import com.offlinechess.review.pgn.PgnMoveNode
import com.offlinechess.review.pgn.PgnParser
import com.offlinechess.review.pgn.PgnSerializer
import com.offlinechess.review.pgn.SavedGameEntry
import com.offlinechess.review.pgn.SavedGameSource
import com.offlinechess.review.pgn.SavedGamesRepository
import com.offlinechess.review.training.ChessPuzzle
import com.offlinechess.review.training.MiddlegameTacticDrill
import com.offlinechess.review.training.MiddlegameTacticSession
import com.offlinechess.review.training.MiddlegameTacticsLibrary
import com.offlinechess.review.training.OpeningFamilyGroup
import com.offlinechess.review.training.OpeningLesson
import com.offlinechess.review.training.OpeningTrainerSession
import com.offlinechess.review.training.OpeningsLibrary
import com.offlinechess.review.training.PuzzleSession
import com.offlinechess.review.training.PuzzleStatus
import com.offlinechess.review.training.PuzzlesLibrary
import com.offlinechess.review.training.TacticMotifGroup
import com.offlinechess.review.training.TrainingProgress
import com.offlinechess.review.training.TrainingProgressRepository
import com.offlinechess.review.vision.BoardCropRegion
import com.offlinechess.review.vision.BoardRecognizer
import com.offlinechess.review.vision.FenPositionValidator
import com.offlinechess.review.vision.ImageBitmapLoader
import com.offlinechess.review.vision.PixelImage
import com.offlinechess.review.vision.PositionValidationResult
import com.offlinechess.review.vision.RecognizedBoardResult
import com.offlinechess.review.vision.TemplateBoardRecognizer
import java.io.ByteArrayOutputStream
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class AnalysisSpeed(
    val label: String,
    val depth: Int,
    val moveTimeMs: Long
) {
    QUICK("Quick (d10)", 10, 180L),
    TURBO("Fast (d11)", 11, 220L),
    FAST("Fast (d12)", 12, 280L),
    BALANCED("Balanced (d13)", 13, 360L),
    STANDARD("Standard (d14)", 14, 480L),
    THOROUGH("Thorough (d15)", 15, 640L),
    DEEP("Deep (d16)", 16, 850L),
    VERY_DEEP("Strong (d17)", 17, 1150L),
    MASTER("Master (d18)", 18, 1500L),
    GRANDMASTER("GM (d19)", 19, 2000L),
    MAX("Maximum (d20)", 20, 2600L);

    companion object {
        const val MIN_DEPTH = 10
        const val MAX_DEPTH = 20

        fun fromDepth(depth: Int): AnalysisSpeed {
            val clamped = depth.coerceIn(MIN_DEPTH, MAX_DEPTH)
            return values().firstOrNull { it.depth == clamped } ?: BALANCED
        }
    }
}

data class CapturedMaterialInfo(
    val capturedByWhite: List<PieceType> = emptyList(),
    val capturedByBlack: List<PieceType> = emptyList(),
    val whiteMaterialLeadPawns: Int = 0
)

data class EngineLineDemoState(
    val label: String,
    val pvSanLine: String,
    val position: ChessPosition,
    val lastMove: ChessMove?,
    val stepIndex: Int,
    val totalSteps: Int
)

data class ReviewUiState(
    val gameTitle: String = "Analysis Board",
    val whitePlayer: String = "White",
    val blackPlayer: String = "Black",
    val whiteElo: String? = null,
    val blackElo: String? = null,
    val resultTag: String = "*",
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
    val masterVolume: Float = 0.90f,
    val isHapticsEnabled: Boolean = true,
    val boardTheme: BoardTheme = BoardTheme.DEFAULT,
    val pieceSet: PieceSet = PieceSet.DEFAULT,
    val soundPack: SoundPack = SoundPack.DEFAULT,
    val engineLineDemo: EngineLineDemoState? = null,
    val analysisSpeed: AnalysisSpeed = AnalysisSpeed.BALANCED,
    val engineConfig: EngineConfig = EngineConfig().normalized(),
    val showEngineLines: Boolean = true,
    val playVsEngine: Boolean = false,
    val humanColor: PieceColor = PieceColor.WHITE,
    val showReportScreen: Boolean = false,
    val pendingPromotion: Pair<Int, Int>? = null,
    val statusBannerMessage: String? = null,
    val isDecodingScanImage: Boolean = false,
    val boardScanSession: BoardScanSession? = null,
    val activeGameSource: SavedGameSource = SavedGameSource.ANALYSIS,
    val savedGames: List<SavedGameEntry> = emptyList(),
    val activeSavedGameId: String? = null,
    val isCurrentGameSaved: Boolean = false,
    val connectedAccounts: ConnectedAccounts = ConnectedAccounts(),
    val isSyncingOnline: Boolean = false,
    val syncingPlatform: OnlinePlatform? = null,
    val onlineSyncMessage: String? = null,
    val onlineSyncError: String? = null,
    val trainingProgress: TrainingProgress = TrainingProgress(),
    val openingTrainerSession: OpeningTrainerSession? = null,
    val puzzleSession: PuzzleSession? = null,
    val middlegameTacticSession: MiddlegameTacticSession? = null
) {
    val canSaveCurrentGame: Boolean
        get() = activeGameSource != SavedGameSource.ANALYSIS ||
            moves.isNotEmpty() ||
            initialFen != ChessPosition.INITIAL_FEN
}

enum class BoardScanStep {
    CROPPING,
    VERIFYING
}

enum class CastlingFlag {
    WHITE_KING_SIDE,
    WHITE_QUEEN_SIDE,
    BLACK_KING_SIDE,
    BLACK_QUEEN_SIDE
}

sealed class BoardEditTool {
    data class PlacePiece(val piece: Piece) : BoardEditTool()
    object ClearSquare : BoardEditTool()
}

data class BoardScanSession(
    val step: BoardScanStep = BoardScanStep.CROPPING,
    val sourceBitmap: ImageBitmap,
    val pixelImage: PixelImage,
    val cropRegion: BoardCropRegion,
    val autoDetectedRegion: BoardCropRegion?,
    val isRecognizing: Boolean = false,
    val detectionConfidence: Float = 0f,
    val meanPieceConfidence: Float = 0f,
    val visualPieces: List<Piece?> = List(64) { null },
    val isFlipped: Boolean = false,
    val sideToMove: PieceColor = PieceColor.WHITE,
    val castlingRights: CastlingRights = CastlingRights.NONE,
    val highlightVisualIndices: Set<Int> = emptySet(),
    val selectedTool: BoardEditTool = BoardEditTool.ClearSquare,
    val validation: PositionValidationResult = PositionValidationResult(false, emptyList(), null)
) {
    fun currentBoardArray(): Array<Piece?> =
        RecognizedBoardResult.visualToBoardArray(visualPieces, isFlipped)

    fun availableCastling(): CastlingRights =
        FenPositionValidator.inferCastlingRights(currentBoardArray())
}

class ChessReviewViewModel(application: Application) : AndroidViewModel(application) {

    private val appearancePrefs = application.applicationContext.getSharedPreferences(
        "brilliant_appearance_v1",
        Context.MODE_PRIVATE
    )
    private val initialMasterVolume = appearancePrefs.getFloat("master_volume", 0.90f).coerceIn(0f, 1f)
    private val initialHapticsEnabled = appearancePrefs.getBoolean("haptics_enabled", true).also {
        ChessHapticsConfig.isEnabled = it
    }
    private val initialAnalysisSpeed = AnalysisSpeed.fromDepth(
        appearancePrefs.getInt("analysis_depth", AnalysisSpeed.BALANCED.depth)
    )
    private val initialEngineConfig = EngineConfig(
        threads = appearancePrefs.getInt("engine_threads", EngineConfig.defaultThreads()),
        hashMb = appearancePrefs.getInt("engine_hash_mb", 64),
        multiPv = appearancePrefs.getInt("engine_multipv", 2),
        infiniteLiveAnalysis = appearancePrefs.getBoolean("engine_infinite_live", false),
        limitStrength = appearancePrefs.getBoolean("engine_limit_strength", false),
        uciElo = appearancePrefs.getInt("engine_uci_elo", 1800)
    ).normalized()
    private val initialShowEngineLines = appearancePrefs.getBoolean("show_engine_lines", true)
    private val initialConnectedAccounts = ConnectedAccounts(
        chessComUsername = appearancePrefs.getString(PREF_CHESS_COM_USERNAME, "").orEmpty(),
        lichessUsername = appearancePrefs.getString(PREF_LICHESS_USERNAME, "").orEmpty(),
        lastChessComSyncMs = appearancePrefs.getLong(PREF_CHESS_COM_LAST_SYNC, 0L).takeIf { it > 0L },
        lastLichessSyncMs = appearancePrefs.getLong(PREF_LICHESS_LAST_SYNC, 0L).takeIf { it > 0L }
    )

    private val engine = StockfishEngine(application.applicationContext).apply {
        setConfig(initialEngineConfig)
    }
    private val soundPlayer = ChessSoundPlayer(application.applicationContext).apply {
        isEnabled = appearancePrefs.getBoolean("sound_enabled", true)
        masterVolume = initialMasterVolume
        activePack = SoundPack.fromName(appearancePrefs.getString("sound_pack", null))
    }
    private val boardRecognizer: BoardRecognizer = TemplateBoardRecognizer()
    private val savedGamesRepository = SavedGamesRepository(
        File(application.applicationContext.filesDir, "saved_games_v1.json")
    )
    private val trainingProgressRepository = TrainingProgressRepository(application.applicationContext)
    private val onlineChessClient = OnlineChessClient()

    // Bounded LRU cache (max 512 FENs) to prevent unbounded RAM growth across sessions
    private val evalCacheLock = Any()
    private val positionEvalCache = object : LinkedHashMap<String, PositionEvaluation>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, PositionEvaluation>?): Boolean =
            size > MAX_EVAL_CACHE_ENTRIES
    }
    private val repetitionKeyCache = object : LinkedHashMap<String, String>(128, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean =
            size > MAX_REPETITION_CACHE_ENTRIES
    }

    private var activeLoadedGame: ParsedPgnGame? = null
    private var mainlineEvaluationsBackup: Map<Int, MoveEvaluationResult> = emptyMap()
    private var mainlineCpTimelineBackup: Map<Int, Int?> = emptyMap()
    private var mainlineMateTimelineBackup: Map<Int, Int?> = emptyMap()
    private var pendingSaveAfterMultiSelect: Boolean = false
    private var pendingMultiSelectCustomTitle: String? = null
    private var liveAnalysisJob: Job? = null
    private var fullReviewJob: Job? = null
    private var backfillJob: Job? = null
    private var engineReplyJob: Job? = null
    private var scanLoadJob: Job? = null
    private var boardRecognitionJob: Job? = null
    private var boardScanSessionToken: Long = 0L
    private var autoPlayJob: Job? = null
    private var pvDemoJob: Job? = null
    private var onlineSyncJob: Job? = null
    private var trainingReplyJob: Job? = null

    private val _uiState = MutableStateFlow(
        ReviewUiState(
            boardTheme = BoardTheme.fromName(appearancePrefs.getString("board_theme", null)),
            pieceSet = PieceSet.fromName(appearancePrefs.getString("piece_set", null)),
            soundPack = SoundPack.fromName(appearancePrefs.getString("sound_pack", null)),
            isSoundEnabled = appearancePrefs.getBoolean("sound_enabled", true),
            masterVolume = initialMasterVolume,
            isHapticsEnabled = initialHapticsEnabled,
            analysisSpeed = initialAnalysisSpeed,
            engineConfig = initialEngineConfig,
            showEngineLines = initialShowEngineLines,
            connectedAccounts = initialConnectedAccounts,
            trainingProgress = trainingProgressRepository.load()
        )
    )
    val uiState: StateFlow<ReviewUiState> = _uiState.asStateFlow()

    init {
        initializeEngineAndDefaultBoard()
    }

    private fun initializeEngineAndDefaultBoard() {
        viewModelScope.launch {
            val loadedSaved = withContext(Dispatchers.IO) { savedGamesRepository.loadAll() }
            _uiState.update { it.copy(savedGames = loadedSaved) }

            val availability = engine.checkAvailability()
            _uiState.update { it.copy(engineAvailability = availability) }

            val loaded = activeLoadedGame
            if (loaded != null && loaded.mainline.isNotEmpty() && availability is EngineAvailability.Available) {
                startFullGameReview()
            } else {
                refreshLiveAnalysisForCurrentPly()
            }
        }
    }

    fun onAppBackgrounded() {
        cancelBackgroundJobs()
        if (_uiState.value.isFullReviewRunning) {
            _uiState.update { it.copy(isFullReviewRunning = false) }
        }
        engine.pauseActiveSearch()
    }

    fun cancelFullGameReview() {
        fullReviewJob?.cancel()
        fullReviewJob = null
        backfillJob?.cancel()
        backfillJob = null
        engine.pauseActiveSearch()
        _uiState.update {
            it.copy(
                isFullReviewRunning = false,
                statusBannerMessage = "Game review paused."
            )
        }
    }

    fun notifyBanner(message: String) {
        _uiState.update { it.copy(statusBannerMessage = message) }
    }

    fun activeEngineLabel(): String =
        (_uiState.value.engineAvailability as? EngineAvailability.Available)?.engineName ?: "Stockfish"

    fun exportCurrentFen(): String = _uiState.value.currentPosition.toFen()

    fun exportCurrentPgn(): String {
        val state = _uiState.value
        val tags = buildMergedTags(state, state.gameTitle)
        return PgnSerializer.serialize(
            tags = tags,
            initialFen = state.initialFen,
            moves = state.moves,
            result = state.resultTag
        )
    }

    fun exportGameReportText(): String {
        val state = _uiState.value
        val openingLabel = state.openingInfo?.let {
            if (it.eco.isNotBlank()) "${it.eco} • ${it.name}" else it.name
        }
        return PgnSerializer.formatShareableReport(
            whitePlayer = state.whitePlayer,
            blackPlayer = state.blackPlayer,
            resultTag = state.resultTag,
            openingLabel = openingLabel,
            engineName = activeEngineLabel(),
            depth = state.analysisSpeed.depth,
            summary = state.reviewSummary,
            pgn = exportCurrentPgn()
        )
    }

    fun importPgnFromUri(uri: Uri, sourceLabel: String = "PGN File") {
        viewModelScope.launch {
            val readResult = withContext(Dispatchers.IO) {
                try {
                    val resolver = getApplication<Application>().contentResolver
                    resolver.openInputStream(uri)?.use { stream ->
                        val out = ByteArrayOutputStream()
                        val buf = ByteArray(8192)
                        var total = 0
                        while (true) {
                            val n = stream.read(buf)
                            if (n <= 0) break
                            total += n
                            if (total > MAX_IMPORT_PGN_BYTES) {
                                return@withContext Result.failure<String>(
                                    IllegalArgumentException("$sourceLabel exceeds the 10 MB offline import limit.")
                                )
                            }
                            out.write(buf, 0, n)
                        }
                        Result.success(out.toString(Charsets.UTF_8.name()))
                    } ?: Result.failure(IllegalStateException("Could not open $sourceLabel."))
                } catch (e: Exception) {
                    Result.failure(e)
                }
            }
            val text = readResult.getOrNull()
            if (text == null) {
                val reason = readResult.exceptionOrNull()?.message ?: "Could not read $sourceLabel."
                _uiState.update { it.copy(statusBannerMessage = reason) }
                return@launch
            }
            importPgnText(text, sourceLabel)
        }
    }

    fun importPgnText(
        rawText: String,
        sourceLabel: String = "Shared PGN",
        saveToLibrary: Boolean = false,
        customTitle: String? = null
    ) {
        viewModelScope.launch {
            val standaloneUrl = OnlineChessClient.parseStandaloneGameUrl(rawText)
            if (standaloneUrl != null) {
                _uiState.update { it.copy(statusBannerMessage = "Fetching game from ${standaloneUrl.rawUrl}…") }
                val accounts = _uiState.value.connectedAccounts
                val result = withContext(Dispatchers.IO) {
                    onlineChessClient.fetchGameByUrl(standaloneUrl, accounts)
                }
                when (result) {
                    is OnlineFetchResult.Error -> {
                        _uiState.update { it.copy(statusBannerMessage = result.message) }
                    }
                    is OnlineFetchResult.Success -> {
                        val fetched = result.value
                        val parsed = withContext(Dispatchers.Default) { PgnParser.parseFirst(fetched.pgn) }
                        if (parsed == null) {
                            _uiState.update {
                                it.copy(statusBannerMessage = "Downloaded game could not be parsed.")
                            }
                            return@launch
                        }
                        var savedId: String? = null
                        if (saveToLibrary) {
                            val titleOverride = customTitle?.trim()?.ifBlank { null }
                            val entry = fetched.toSavedGameEntry(savedGamesRepository.newId()).let { base ->
                                if (titleOverride != null) base.copy(title = titleOverride) else base
                            }
                            val upsert = withContext(Dispatchers.IO) {
                                savedGamesRepository.upsertOnlineGames(listOf(entry))
                            }
                            savedId = upsert.allEntries.firstOrNull {
                                it.externalGameId == fetched.externalId || it.id == entry.id
                            }?.id
                            _uiState.update { it.copy(savedGames = upsert.allEntries) }
                        }
                        loadParsedGame(
                            game = parsed,
                            autoStartReview = true,
                            source = fetched.platform.savedSource,
                            savedGameId = savedId,
                            overrideFlipped = fetched.userPlayedBlack
                        )
                        _uiState.update {
                            it.copy(
                                statusBannerMessage = "Loaded ${fetched.platform.displayName} game: ${fetched.white} vs ${fetched.black}"
                            )
                        }
                    }
                }
                return@launch
            }

            val parsedGames = withContext(Dispatchers.Default) {
                PgnParser.parseAll(rawText)
            }
            if (parsedGames.isEmpty()) {
                _uiState.update {
                    it.copy(statusBannerMessage = "No valid chess moves, PGN tags, or game link found in $sourceLabel.")
                }
                return@launch
            }
            if (parsedGames.size == 1) {
                pendingSaveAfterMultiSelect = false
                pendingMultiSelectCustomTitle = null
                loadParsedGame(
                    game = parsedGames.first(),
                    autoStartReview = true,
                    source = SavedGameSource.PGN_IMPORT
                )
                if (saveToLibrary) {
                    saveCurrentGame(titleInput = customTitle ?: suggestedSaveTitle(), overwriteExisting = false)
                }
            } else {
                pendingSaveAfterMultiSelect = saveToLibrary
                pendingMultiSelectCustomTitle = customTitle
                _uiState.update {
                    it.copy(
                        pendingImportedGames = parsedGames,
                        statusBannerMessage = "Found ${parsedGames.size} games in PGN — select one to load."
                    )
                }
            }
        }
    }

    fun clearOnlineSyncMessages() {
        _uiState.update { it.copy(onlineSyncMessage = null, onlineSyncError = null) }
    }

    fun disconnectOnlineAccount(platform: OnlinePlatform) {
        val updated = when (platform) {
            OnlinePlatform.CHESS_COM -> {
                appearancePrefs.edit()
                    .remove(PREF_CHESS_COM_USERNAME)
                    .remove(PREF_CHESS_COM_LAST_SYNC)
                    .apply()
                _uiState.value.connectedAccounts.copy(
                    chessComUsername = "",
                    lastChessComSyncMs = null
                )
            }
            OnlinePlatform.LICHESS -> {
                appearancePrefs.edit()
                    .remove(PREF_LICHESS_USERNAME)
                    .remove(PREF_LICHESS_LAST_SYNC)
                    .apply()
                _uiState.value.connectedAccounts.copy(
                    lichessUsername = "",
                    lastLichessSyncMs = null
                )
            }
        }
        _uiState.update {
            it.copy(
                connectedAccounts = updated,
                onlineSyncMessage = "Disconnected ${platform.displayName} username (synced games stay saved offline).",
                onlineSyncError = null
            )
        }
    }

    fun syncOnlineAccount(
        platform: OnlinePlatform,
        usernameInput: String,
        maxGames: Int = OnlineChessClient.DEFAULT_FETCH_LIMIT
    ) {
        val normalized = OnlineChessClient.normalizeUsername(usernameInput, platform)
        if (!OnlineChessClient.isValidUsername(normalized)) {
            _uiState.update {
                it.copy(
                    onlineSyncError = "Enter a valid ${platform.displayName} username (or paste your profile URL).",
                    onlineSyncMessage = null
                )
            }
            return
        }

        onlineSyncJob?.cancel()
        onlineSyncJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSyncingOnline = true,
                    syncingPlatform = platform,
                    onlineSyncError = null,
                    onlineSyncMessage = "Syncing recent ${platform.displayName} games for $normalized…"
                )
            }

            val fetchResult = withContext(Dispatchers.IO) {
                onlineChessClient.fetchRecentGames(
                    platform = platform,
                    rawUsername = normalized,
                    maxGames = maxGames
                )
            }

            when (fetchResult) {
                is OnlineFetchResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isSyncingOnline = false,
                            syncingPlatform = null,
                            onlineSyncError = fetchResult.message,
                            onlineSyncMessage = null
                        )
                    }
                }
                is OnlineFetchResult.Success -> {
                    val fetched = fetchResult.value
                    val syncTimeMs = System.currentTimeMillis()
                    val upsertResult = withContext(Dispatchers.IO) {
                        val entries = fetched.map { game ->
                            game.toSavedGameEntry(savedGamesRepository.newId())
                        }
                        savedGamesRepository.upsertOnlineGames(entries)
                    }

                    val updatedAccounts = persistConnectedAccount(platform, normalized, syncTimeMs)
                    val summaryMsg = when {
                        fetched.isEmpty() ->
                            "Connected $normalized on ${platform.displayName}, but no recent standard games were found."
                        upsertResult.addedCount == 0 ->
                            "${platform.displayName} ($normalized) is up to date (${upsertResult.alreadySavedCount} games already saved offline)."
                        upsertResult.alreadySavedCount == 0 ->
                            "Synced ${upsertResult.addedCount} ${platform.displayName} games for $normalized."
                        else ->
                            "Synced ${upsertResult.addedCount} new ${platform.displayName} games (${upsertResult.alreadySavedCount} already saved)."
                    }

                    _uiState.update {
                        it.copy(
                            savedGames = upsertResult.allEntries,
                            connectedAccounts = updatedAccounts,
                            isSyncingOnline = false,
                            syncingPlatform = null,
                            onlineSyncError = null,
                            onlineSyncMessage = summaryMsg,
                            statusBannerMessage = summaryMsg
                        )
                    }
                }
            }
        }
    }

    fun syncAllConnectedAccounts(maxGamesPerPlatform: Int = OnlineChessClient.DEFAULT_FETCH_LIMIT) {
        val accounts = _uiState.value.connectedAccounts
        val targets = buildList {
            if (accounts.chessComUsername.isNotBlank()) add(OnlinePlatform.CHESS_COM to accounts.chessComUsername)
            if (accounts.lichessUsername.isNotBlank()) add(OnlinePlatform.LICHESS to accounts.lichessUsername)
        }
        if (targets.isEmpty()) {
            _uiState.update {
                it.copy(
                    onlineSyncError = "Connect a Chess.com or Lichess username first.",
                    onlineSyncMessage = null
                )
            }
            return
        }

        onlineSyncJob?.cancel()
        onlineSyncJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSyncingOnline = true,
                    syncingPlatform = null,
                    onlineSyncError = null,
                    onlineSyncMessage = "Syncing connected accounts…"
                )
            }

            var totalAdded = 0
            var totalSkipped = 0
            val errors = mutableListOf<String>()
            var latestAccounts = _uiState.value.connectedAccounts
            var latestSaved = _uiState.value.savedGames

            for ((platform, user) in targets) {
                _uiState.update {
                    it.copy(
                        syncingPlatform = platform,
                        onlineSyncMessage = "Syncing ${platform.displayName} ($user)…"
                    )
                }
                val result = withContext(Dispatchers.IO) {
                    onlineChessClient.fetchRecentGames(platform, user, maxGamesPerPlatform)
                }
                when (result) {
                    is OnlineFetchResult.Error -> errors += "${platform.displayName}: ${result.message}"
                    is OnlineFetchResult.Success -> {
                        val upsert = withContext(Dispatchers.IO) {
                            val entries = result.value.map { it.toSavedGameEntry(savedGamesRepository.newId()) }
                            savedGamesRepository.upsertOnlineGames(entries)
                        }
                        totalAdded += upsert.addedCount
                        totalSkipped += upsert.alreadySavedCount
                        latestSaved = upsert.allEntries
                        latestAccounts = persistConnectedAccount(platform, user, System.currentTimeMillis())
                    }
                }
            }

            val msg = when {
                totalAdded > 0 -> "Synced $totalAdded new games ($totalSkipped already saved)."
                errors.isEmpty() -> "All connected accounts are up to date ($totalSkipped games saved)."
                else -> null
            }
            _uiState.update {
                it.copy(
                    savedGames = latestSaved,
                    connectedAccounts = latestAccounts,
                    isSyncingOnline = false,
                    syncingPlatform = null,
                    onlineSyncMessage = msg,
                    onlineSyncError = errors.takeIf { e -> e.isNotEmpty() }?.joinToString("\n"),
                    statusBannerMessage = msg ?: errors.firstOrNull()
                )
            }
        }
    }

    private fun persistConnectedAccount(
        platform: OnlinePlatform,
        username: String,
        syncTimeMs: Long
    ): ConnectedAccounts {
        val current = _uiState.value.connectedAccounts
        return when (platform) {
            OnlinePlatform.CHESS_COM -> {
                appearancePrefs.edit()
                    .putString(PREF_CHESS_COM_USERNAME, username)
                    .putLong(PREF_CHESS_COM_LAST_SYNC, syncTimeMs)
                    .apply()
                current.copy(chessComUsername = username, lastChessComSyncMs = syncTimeMs)
            }
            OnlinePlatform.LICHESS -> {
                appearancePrefs.edit()
                    .putString(PREF_LICHESS_USERNAME, username)
                    .putLong(PREF_LICHESS_LAST_SYNC, syncTimeMs)
                    .apply()
                current.copy(lichessUsername = username, lastLichessSyncMs = syncTimeMs)
            }
        }
    }

    fun selectPendingImportedGame(game: ParsedPgnGame) {
        val shouldSave = pendingSaveAfterMultiSelect
        val customTitle = pendingMultiSelectCustomTitle
        pendingSaveAfterMultiSelect = false
        pendingMultiSelectCustomTitle = null
        _uiState.update { it.copy(pendingImportedGames = emptyList()) }
        loadParsedGame(
            game = game,
            autoStartReview = true,
            source = SavedGameSource.PGN_IMPORT
        )
        if (shouldSave) {
            saveCurrentGame(titleInput = customTitle ?: suggestedSaveTitle(), overwriteExisting = false)
        }
    }

    fun dismissPendingGamesPicker() {
        pendingSaveAfterMultiSelect = false
        pendingMultiSelectCustomTitle = null
        _uiState.update { it.copy(pendingImportedGames = emptyList()) }
    }

    // =========================================================================
    // INTERACTIVE OPENINGS TRAINER & ELO PUZZLE SOLVER
    // =========================================================================

    fun startOpeningTrainer(
        opening: OpeningLesson,
        familyName: String? = null,
        familyQueue: List<OpeningLesson> = emptyList(),
        familyQueueIndex: Int = 0
    ) {
        trainingReplyJob?.cancel()
        stopAutoPlay()
        stopEngineLineDemo()
        val session = OpeningTrainerSession(
            opening = opening,
            familyName = familyName,
            familyQueue = familyQueue,
            familyQueueIndex = familyQueueIndex
        )
        _uiState.update {
            it.copy(
                openingTrainerSession = session,
                puzzleSession = null,
                middlegameTacticSession = null,
                showReportScreen = false
            )
        }
        soundPlayer.play(ChessSoundEffect.GAME_START)
        scheduleOpeningOpponentReplyIfNeeded()
    }

    fun startOpeningFamilyTrainer(family: OpeningFamilyGroup) {
        val queue = family.variations
        if (queue.isEmpty()) return
        startOpeningTrainer(
            opening = queue.first(),
            familyName = family.name,
            familyQueue = queue,
            familyQueueIndex = 0
        )
    }

    fun closeOpeningTrainer() {
        trainingReplyJob?.cancel()
        _uiState.update { it.copy(openingTrainerSession = null) }
    }

    fun restartOpeningTrainer() {
        val current = _uiState.value.openingTrainerSession ?: return
        startOpeningTrainer(
            opening = current.opening,
            familyName = current.familyName,
            familyQueue = current.familyQueue,
            familyQueueIndex = current.familyQueueIndex
        )
    }

    fun toggleOpeningFlip() {
        _uiState.update { state ->
            val session = state.openingTrainerSession ?: return@update state
            state.copy(openingTrainerSession = session.copy(isFlipped = !session.isFlipped))
        }
    }

    fun requestOpeningHint() {
        _uiState.update { state ->
            val session = state.openingTrainerSession ?: return@update state
            if (session.isCompleted || session.isAutoReplying) return@update state
            val expectedSan = session.opening.moves.getOrNull(session.currentPly)?.san ?: return@update state
            val nextLevel = (session.hintLevel + 1).coerceAtMost(2)
            val hintMsg = if (nextLevel == 1) {
                "Hint: look closely at the highlighted piece."
            } else {
                "Hint: play $expectedSan — ${session.opening.moves[session.currentPly].tip}"
            }
            state.copy(
                openingTrainerSession = session.copy(
                    hintLevel = nextLevel,
                    feedbackMessage = hintMsg,
                    isWrongFeedback = false
                )
            )
        }
    }

    fun revealNextOpeningMove() {
        val session = _uiState.value.openingTrainerSession ?: return
        if (session.isCompleted || session.isAutoReplying) return
        val expected = session.expectedMove ?: return
        applyOpeningExpectedMove(expected, fromHint = true)
    }

    fun tryOpeningMove(fromSq: Int, toSq: Int): Boolean {
        val session = _uiState.value.openingTrainerSession ?: return false
        if (!session.isUserTurn) return false
        val matching = session.position.legalMoves().filter { it.from == fromSq && it.to == toSq }
        if (matching.isEmpty()) {
            soundPlayer.play(ChessSoundEffect.ILLEGAL_MOVE)
            return false
        }
        if (matching.size > 1 && matching.any { it.promotion != null }) {
            _uiState.update { it.copy(openingTrainerSession = session.copy(pendingPromotion = fromSq to toSq)) }
            return true
        }
        return submitOpeningMove(matching.first())
    }

    fun confirmOpeningPromotion(pieceType: PieceType) {
        val session = _uiState.value.openingTrainerSession ?: return
        val (from, to) = session.pendingPromotion ?: return
        val move = session.position.legalMoves().firstOrNull {
            it.from == from && it.to == to && it.promotion == pieceType
        } ?: return
        _uiState.update { it.copy(openingTrainerSession = session.copy(pendingPromotion = null)) }
        submitOpeningMove(move)
    }

    fun cancelOpeningPromotion() {
        _uiState.update { state ->
            val session = state.openingTrainerSession ?: return@update state
            state.copy(openingTrainerSession = session.copy(pendingPromotion = null))
        }
    }

    private fun submitOpeningMove(move: ChessMove): Boolean {
        val session = _uiState.value.openingTrainerSession ?: return false
        val expected = session.expectedMove ?: return false
        return if (move.from == expected.from && move.to == expected.to && move.promotion == expected.promotion) {
            applyOpeningExpectedMove(expected, fromHint = false)
            true
        } else {
            soundPlayer.play(ChessSoundEffect.ILLEGAL_MOVE)
            val attemptedSan = session.position.moveToSan(move)
            _uiState.update {
                it.copy(
                    openingTrainerSession = session.copy(
                        feedbackMessage = "$attemptedSan isn't the book move here — try again or tap Hint.",
                        isWrongFeedback = true,
                        mistakeCount = session.mistakeCount + 1
                    )
                )
            }
            false
        }
    }

    private fun applyOpeningExpectedMove(move: ChessMove, fromHint: Boolean) {
        val session = _uiState.value.openingTrainerSession ?: return
        val posBefore = session.position
        val posAfter = posBefore.applyMove(move)
        val statusAfter = posAfter.evaluateGameStatus()
        soundPlayer.play(resolveSoundEffect(posBefore, move, posAfter, statusAfter))

        val plyData = session.opening.moves[session.currentPly]
        val nextPly = session.currentPly + 1
        val finished = nextPly >= session.opening.moves.size
        val nextProgress = if (finished) {
            trainingProgressRepository.markOpeningMastered(session.opening.id)
        } else {
            _uiState.value.trainingProgress
        }
        val msg = when {
            finished -> "Line mastered! ${plyData.tip}"
            fromHint -> "Played ${plyData.san}: ${plyData.tip}"
            else -> "Correct (${plyData.san})! ${plyData.tip}"
        }
        _uiState.update {
            it.copy(
                trainingProgress = nextProgress,
                openingTrainerSession = session.copy(
                    currentPly = nextPly,
                    position = posAfter,
                    lastMove = move,
                    playedMoves = session.playedMoves + move,
                    hintLevel = 0,
                    pendingPromotion = null,
                    isAutoReplying = !finished && posAfter.sideToMove != session.opening.side,
                    feedbackMessage = msg,
                    isWrongFeedback = false,
                    isCompleted = finished
                )
            )
        }
        if (!finished) {
            scheduleOpeningOpponentReplyIfNeeded()
        }
    }

    private fun scheduleOpeningOpponentReplyIfNeeded() {
        val session = _uiState.value.openingTrainerSession ?: return
        if (session.isCompleted || session.currentPly >= session.opening.moves.size) return
        if (session.position.sideToMove == session.opening.side) return

        trainingReplyJob?.cancel()
        _uiState.update {
            it.copy(openingTrainerSession = session.copy(isAutoReplying = true))
        }
        trainingReplyJob = viewModelScope.launch {
            delay(420L)
            val latest = _uiState.value.openingTrainerSession ?: return@launch
            if (latest.isCompleted || latest.currentPly >= latest.opening.moves.size) return@launch
            val oppMove = latest.expectedMove ?: return@launch
            val oppPly = latest.opening.moves[latest.currentPly]
            val posBefore = latest.position
            val posAfter = posBefore.applyMove(oppMove)
            soundPlayer.play(resolveSoundEffect(posBefore, oppMove, posAfter, posAfter.evaluateGameStatus()))
            val nextPly = latest.currentPly + 1
            val finished = nextPly >= latest.opening.moves.size
            val nextProgress = if (finished) {
                trainingProgressRepository.markOpeningMastered(latest.opening.id)
            } else {
                _uiState.value.trainingProgress
            }
            _uiState.update {
                it.copy(
                    trainingProgress = nextProgress,
                    openingTrainerSession = latest.copy(
                        currentPly = nextPly,
                        position = posAfter,
                        lastMove = oppMove,
                        playedMoves = latest.playedMoves + oppMove,
                        hintLevel = 0,
                        isAutoReplying = false,
                        feedbackMessage = if (finished) {
                            "Opening complete! ${oppPly.tip}"
                        } else {
                            "Opponent played ${oppPly.san}. ${oppPly.tip}"
                        },
                        isWrongFeedback = false,
                        isCompleted = finished
                    )
                )
            }
        }
    }

    fun nextOpeningInTrainer() {
        val current = _uiState.value.openingTrainerSession ?: return
        if (current.isFamilyMode) {
            if (current.hasNextInFamily) {
                val nextIdx = current.familyQueueIndex + 1
                startOpeningTrainer(
                    opening = current.familyQueue[nextIdx],
                    familyName = current.familyName,
                    familyQueue = current.familyQueue,
                    familyQueueIndex = nextIdx
                )
            } else {
                val families = OpeningsLibrary.families
                val famIdx = families.indexOfFirst { it.id == current.opening.familyId }
                val nextFamily = families[(famIdx + 1).coerceAtLeast(0) % families.size]
                startOpeningFamilyTrainer(nextFamily)
            }
            return
        }
        val list = OpeningsLibrary.all
        val idx = list.indexOfFirst { it.id == current.opening.id }
        val next = list[(idx + 1) % list.size]
        startOpeningTrainer(next)
    }

    fun analyzeOpeningInStockfish(opening: OpeningLesson, jumpToPly: Int? = null) {
        trainingReplyJob?.cancel()
        _uiState.update {
            it.copy(
                openingTrainerSession = null,
                puzzleSession = null,
                middlegameTacticSession = null
            )
        }
        val nodes = buildMoveNodesFromSan(
            initialFen = ChessPosition.INITIAL_FEN,
            sanList = opening.moves.map { it.san }
        )
        val parsed = ParsedPgnGame(
            tags = mapOf(
                "Event" to opening.fullTitle,
                "White" to if (opening.side == PieceColor.WHITE) "Repertoire (White)" else "Opponent",
                "Black" to if (opening.side == PieceColor.BLACK) "Repertoire (Black)" else "Opponent",
                "ECO" to opening.eco,
                "Opening" to opening.fullTitle,
                "Result" to "*"
            ),
            initialFen = ChessPosition.INITIAL_FEN,
            mainline = nodes,
            result = "*"
        )
        loadParsedGame(
            game = parsed,
            autoStartReview = false,
            source = SavedGameSource.ANALYSIS,
            savedGameId = null,
            overrideFlipped = opening.side == PieceColor.BLACK
        )
        val targetPly = (jumpToPly ?: nodes.size).coerceIn(0, nodes.size)
        if (targetPly > 0) {
            jumpToPly(targetPly, playAudio = false)
        }
    }

    fun startPuzzle(puzzle: ChessPuzzle) {
        trainingReplyJob?.cancel()
        stopAutoPlay()
        stopEngineLineDemo()
        val session = PuzzleSession(puzzle = puzzle)
        _uiState.update {
            it.copy(
                puzzleSession = session,
                openingTrainerSession = null,
                middlegameTacticSession = null,
                showReportScreen = false
            )
        }
        soundPlayer.play(ChessSoundEffect.GAME_START)
    }

    fun startNextUnsolvedPuzzle() {
        val currentId = _uiState.value.puzzleSession?.puzzle?.id
        val next = PuzzlesLibrary.nextUnsolved(
            solvedIds = _uiState.value.trainingProgress.solvedPuzzleIds,
            afterId = currentId
        ) ?: return
        startPuzzle(next)
    }

    fun startNextPuzzleByElo() {
        val currentId = _uiState.value.puzzleSession?.puzzle?.id
        val next = if (currentId != null) {
            PuzzlesLibrary.nextAfter(currentId)
        } else {
            PuzzlesLibrary.all.firstOrNull()
        } ?: return
        startPuzzle(next)
    }

    fun closePuzzleSolver() {
        trainingReplyJob?.cancel()
        _uiState.update { it.copy(puzzleSession = null) }
    }

    fun retryActivePuzzle() {
        val current = _uiState.value.puzzleSession ?: return
        startPuzzle(current.puzzle)
    }

    fun togglePuzzleFlip() {
        _uiState.update { state ->
            val session = state.puzzleSession ?: return@update state
            state.copy(puzzleSession = session.copy(isFlipped = !session.isFlipped))
        }
    }

    fun requestPuzzleHint() {
        _uiState.update { state ->
            val session = state.puzzleSession ?: return@update state
            if (!session.isUserTurn) return@update state
            val expectedSan = session.puzzle.solutionSan.getOrNull(session.stepIndex) ?: return@update state
            val nextLevel = (session.hintLevel + 1).coerceAtMost(2)
            val msg = if (nextLevel == 1) {
                "Hint: start with the highlighted piece."
            } else {
                "Hint: follow the arrow ($expectedSan)."
            }
            state.copy(
                puzzleSession = session.copy(
                    hintLevel = nextLevel,
                    feedbackMessage = msg,
                    status = PuzzleStatus.IN_PROGRESS
                )
            )
        }
    }

    fun revealPuzzleSolution() {
        val session = _uiState.value.puzzleSession ?: return
        if (session.status == PuzzleStatus.SOLVED || session.status == PuzzleStatus.REVEALED) return
        trainingReplyJob?.cancel()
        trainingReplyJob = viewModelScope.launch {
            _uiState.update { state ->
                val cur = state.puzzleSession ?: return@update state
                state.copy(
                    puzzleSession = cur.copy(
                        isAutoReplying = true,
                        hintLevel = 0,
                        feedbackMessage = "Showing solution: ${cur.puzzle.solutionSan.joinToString(" ")}"
                    )
                )
            }
            var curSession = _uiState.value.puzzleSession ?: return@launch
            while (curSession.stepIndex < curSession.puzzle.solutionSan.size) {
                val mv = curSession.position.sanToMove(curSession.puzzle.solutionSan[curSession.stepIndex]) ?: break
                val before = curSession.position
                val after = before.applyMove(mv)
                soundPlayer.play(resolveSoundEffect(before, mv, after, after.evaluateGameStatus()))
                curSession = curSession.copy(
                    stepIndex = curSession.stepIndex + 1,
                    position = after,
                    lastMove = mv,
                    playedMoves = curSession.playedMoves + mv,
                    pendingPromotion = null
                )
                _uiState.update { it.copy(puzzleSession = curSession) }
                if (curSession.stepIndex < curSession.puzzle.solutionSan.size) {
                    delay(520L)
                }
            }
            _uiState.update { state ->
                val latest = state.puzzleSession ?: return@update state
                state.copy(
                    puzzleSession = latest.copy(
                        isAutoReplying = false,
                        status = PuzzleStatus.REVEALED,
                        feedbackMessage = "Solution revealed. ${latest.puzzle.explanation}"
                    )
                )
            }
        }
    }

    fun tryPuzzleMove(fromSq: Int, toSq: Int): Boolean {
        val session = _uiState.value.puzzleSession ?: return false
        if (!session.isUserTurn) return false
        val matching = session.position.legalMoves().filter { it.from == fromSq && it.to == toSq }
        if (matching.isEmpty()) {
            soundPlayer.play(ChessSoundEffect.ILLEGAL_MOVE)
            return false
        }
        if (matching.size > 1 && matching.any { it.promotion != null }) {
            _uiState.update { it.copy(puzzleSession = session.copy(pendingPromotion = fromSq to toSq)) }
            return true
        }
        return submitPuzzleMove(matching.first())
    }

    fun confirmPuzzlePromotion(pieceType: PieceType) {
        val session = _uiState.value.puzzleSession ?: return
        val (from, to) = session.pendingPromotion ?: return
        val move = session.position.legalMoves().firstOrNull {
            it.from == from && it.to == to && it.promotion == pieceType
        } ?: return
        _uiState.update { it.copy(puzzleSession = session.copy(pendingPromotion = null)) }
        submitPuzzleMove(move)
    }

    fun cancelPuzzlePromotion() {
        _uiState.update { state ->
            val session = state.puzzleSession ?: return@update state
            state.copy(puzzleSession = session.copy(pendingPromotion = null))
        }
    }

    private fun submitPuzzleMove(move: ChessMove): Boolean {
        val session = _uiState.value.puzzleSession ?: return false
        val expected = session.expectedMove ?: return false
        val posAfterCandidate = session.position.applyMove(move)
        val deliversInstantMate = posAfterCandidate.evaluateGameStatus() == GameStatus.CHECKMATE
        val isExactMatch = move.from == expected.from &&
            move.to == expected.to &&
            move.promotion == expected.promotion

        if (!isExactMatch && !deliversInstantMate) {
            soundPlayer.play(ChessSoundEffect.ILLEGAL_MOVE)
            val alreadySolved = session.puzzle.id in _uiState.value.trainingProgress.solvedPuzzleIds
            val nextProgress = if (session.mistakeCount == 0) {
                trainingProgressRepository.recordPuzzleMistake(session.puzzle.elo, alreadySolved)
            } else {
                _uiState.value.trainingProgress
            }
            val playedSan = session.position.moveToSan(move)
            _uiState.update {
                it.copy(
                    trainingProgress = nextProgress,
                    puzzleSession = session.copy(
                        status = PuzzleStatus.WRONG_MOVE,
                        mistakeCount = session.mistakeCount + 1,
                        feedbackMessage = "$playedSan isn't the sharpest continuation — try again or use Hint."
                    )
                )
            }
            return false
        }

        val posBefore = session.position
        val posAfter = posAfterCandidate
        val statusAfter = posAfter.evaluateGameStatus()
        soundPlayer.play(resolveSoundEffect(posBefore, move, posAfter, statusAfter))

        val nextStep = if (deliversInstantMate) session.puzzle.solutionSan.size else session.stepIndex + 1
        val solved = nextStep >= session.puzzle.solutionSan.size

        if (solved) {
            val prevElo = _uiState.value.trainingProgress.userPuzzleElo
            val clean = session.mistakeCount == 0 && session.hintLevel < 2
            val nextProgress = trainingProgressRepository.recordPuzzleSolved(
                puzzleId = session.puzzle.id,
                puzzleElo = session.puzzle.elo,
                cleanFirstTry = clean
            )
            val delta = nextProgress.userPuzzleElo - prevElo
            _uiState.update {
                it.copy(
                    trainingProgress = nextProgress,
                    puzzleSession = session.copy(
                        stepIndex = nextStep,
                        position = posAfter,
                        lastMove = move,
                        playedMoves = session.playedMoves + move,
                        hintLevel = 0,
                        pendingPromotion = null,
                        isAutoReplying = false,
                        status = PuzzleStatus.SOLVED,
                        eloDelta = delta.takeIf { d -> d != 0 },
                        feedbackMessage = "Solved! ${session.puzzle.explanation}"
                    )
                )
            }
            return true
        }

        val playedSan = posBefore.moveToSan(move)
        _uiState.update {
            it.copy(
                puzzleSession = session.copy(
                    stepIndex = nextStep,
                    position = posAfter,
                    lastMove = move,
                    playedMoves = session.playedMoves + move,
                    hintLevel = 0,
                    pendingPromotion = null,
                    isAutoReplying = true,
                    status = PuzzleStatus.IN_PROGRESS,
                    feedbackMessage = "Nice move ($playedSan)! Keep going…"
                )
            )
        }

        trainingReplyJob?.cancel()
        trainingReplyJob = viewModelScope.launch {
            delay(400L)
            val latest = _uiState.value.puzzleSession ?: return@launch
            if (latest.stepIndex >= latest.puzzle.solutionSan.size) return@launch
            val oppMove = latest.position.sanToMove(latest.puzzle.solutionSan[latest.stepIndex]) ?: return@launch
            val oppBefore = latest.position
            val oppAfter = oppBefore.applyMove(oppMove)
            soundPlayer.play(resolveSoundEffect(oppBefore, oppMove, oppAfter, oppAfter.evaluateGameStatus()))
            val oppSan = oppBefore.moveToSan(oppMove)
            val afterOppStep = latest.stepIndex + 1
            val completedAfterOpp = afterOppStep >= latest.puzzle.solutionSan.size
            val finalProgress = if (completedAfterOpp) {
                trainingProgressRepository.recordPuzzleSolved(
                    puzzleId = latest.puzzle.id,
                    puzzleElo = latest.puzzle.elo,
                    cleanFirstTry = latest.mistakeCount == 0 && latest.hintLevel < 2
                )
            } else {
                _uiState.value.trainingProgress
            }
            _uiState.update {
                it.copy(
                    trainingProgress = finalProgress,
                    puzzleSession = latest.copy(
                        stepIndex = afterOppStep,
                        position = oppAfter,
                        lastMove = oppMove,
                        playedMoves = latest.playedMoves + oppMove,
                        isAutoReplying = false,
                        status = if (completedAfterOpp) PuzzleStatus.SOLVED else PuzzleStatus.IN_PROGRESS,
                        feedbackMessage = if (completedAfterOpp) {
                            "Solved! ${latest.puzzle.explanation}"
                        } else {
                            "Opponent played $oppSan — find the follow-up!"
                        }
                    )
                )
            }
        }
        return true
    }

    fun analyzePuzzleInStockfish(puzzle: ChessPuzzle, playedMoves: List<ChessMove> = emptyList()) {
        trainingReplyJob?.cancel()
        _uiState.update {
            it.copy(
                puzzleSession = null,
                openingTrainerSession = null,
                middlegameTacticSession = null
            )
        }
        val startPos = ChessPosition.fromFen(puzzle.fen)
        val nodes = if (playedMoves.isNotEmpty()) {
            buildMoveNodesFromMoves(puzzle.fen, playedMoves)
        } else {
            emptyList()
        }
        val parsed = ParsedPgnGame(
            tags = mapOf(
                "Event" to "Puzzle (${puzzle.elo} Elo): ${puzzle.title}",
                "White" to "White",
                "Black" to "Black",
                "FEN" to puzzle.fen,
                "SetUp" to "1",
                "Result" to "*"
            ),
            initialFen = puzzle.fen,
            mainline = nodes,
            result = "*"
        )
        loadParsedGame(
            game = parsed,
            autoStartReview = false,
            source = SavedGameSource.ANALYSIS,
            savedGameId = null,
            overrideFlipped = startPos.sideToMove == PieceColor.BLACK
        )
        if (nodes.isNotEmpty()) {
            jumpToPly(nodes.size, playAudio = false)
        }
    }

    // =========================================================================
    // MIDDLEGAME TACTICS MOTIF TRAINER
    // =========================================================================

    fun startMiddlegameTactic(
        drill: MiddlegameTacticDrill,
        motifQueue: List<MiddlegameTacticDrill> = emptyList(),
        motifQueueIndex: Int = 0
    ) {
        val motif = MiddlegameTacticsLibrary.motifFor(drill)
        trainingReplyJob?.cancel()
        stopAutoPlay()
        stopEngineLineDemo()
        val session = MiddlegameTacticSession(
            motif = motif,
            drill = drill,
            motifQueue = motifQueue,
            motifQueueIndex = motifQueueIndex
        )
        _uiState.update {
            it.copy(
                middlegameTacticSession = session,
                openingTrainerSession = null,
                puzzleSession = null,
                showReportScreen = false
            )
        }
        soundPlayer.play(ChessSoundEffect.GAME_START)
    }

    fun startMotifSequentialDrills(motif: TacticMotifGroup) {
        val queue = motif.drills
        if (queue.isEmpty()) return
        startMiddlegameTactic(
            drill = queue.first(),
            motifQueue = queue,
            motifQueueIndex = 0
        )
    }

    fun closeMiddlegameTactic() {
        trainingReplyJob?.cancel()
        _uiState.update { it.copy(middlegameTacticSession = null) }
    }

    fun retryMiddlegameTactic() {
        val current = _uiState.value.middlegameTacticSession ?: return
        startMiddlegameTactic(
            drill = current.drill,
            motifQueue = current.motifQueue,
            motifQueueIndex = current.motifQueueIndex
        )
    }

    fun toggleMiddlegameTacticFlip() {
        _uiState.update { state ->
            val session = state.middlegameTacticSession ?: return@update state
            state.copy(middlegameTacticSession = session.copy(isFlipped = !session.isFlipped))
        }
    }

    fun toggleMiddlegameTacticSignals() {
        _uiState.update { state ->
            val session = state.middlegameTacticSession ?: return@update state
            state.copy(
                middlegameTacticSession = session.copy(showGuideSignals = !session.showGuideSignals)
            )
        }
    }

    fun requestMiddlegameTacticHint() {
        _uiState.update { state ->
            val session = state.middlegameTacticSession ?: return@update state
            if (!session.isUserTurn) return@update state
            val expectedSan = session.drill.solutionSan.getOrNull(session.stepIndex) ?: return@update state
            val nextLevel = (session.hintLevel + 1).coerceAtMost(2)
            val msg = if (nextLevel == 1) {
                "Signal Hint: ${session.drill.signalHint}"
            } else {
                "Move Hint: play $expectedSan — follow the arrow."
            }
            state.copy(
                middlegameTacticSession = session.copy(
                    hintLevel = nextLevel,
                    feedbackMessage = msg,
                    status = PuzzleStatus.IN_PROGRESS
                )
            )
        }
    }

    fun revealMiddlegameTacticSolution() {
        val session = _uiState.value.middlegameTacticSession ?: return
        if (session.status == PuzzleStatus.SOLVED || session.status == PuzzleStatus.REVEALED) return
        trainingReplyJob?.cancel()
        trainingReplyJob = viewModelScope.launch {
            _uiState.update { state ->
                val cur = state.middlegameTacticSession ?: return@update state
                state.copy(
                    middlegameTacticSession = cur.copy(
                        isAutoReplying = true,
                        hintLevel = 0,
                        feedbackMessage = "Showing solution: ${cur.drill.solutionSan.joinToString(" ")}"
                    )
                )
            }
            var curSession = _uiState.value.middlegameTacticSession ?: return@launch
            while (curSession.stepIndex < curSession.drill.solutionSan.size) {
                val mv = curSession.position.sanToMove(curSession.drill.solutionSan[curSession.stepIndex]) ?: break
                val before = curSession.position
                val after = before.applyMove(mv)
                soundPlayer.play(resolveSoundEffect(before, mv, after, after.evaluateGameStatus()))
                curSession = curSession.copy(
                    stepIndex = curSession.stepIndex + 1,
                    position = after,
                    lastMove = mv,
                    playedMoves = curSession.playedMoves + mv,
                    pendingPromotion = null
                )
                _uiState.update { it.copy(middlegameTacticSession = curSession) }
                if (curSession.stepIndex < curSession.drill.solutionSan.size) {
                    delay(520L)
                }
            }
            _uiState.update { state ->
                val latest = state.middlegameTacticSession ?: return@update state
                state.copy(
                    middlegameTacticSession = latest.copy(
                        isAutoReplying = false,
                        status = PuzzleStatus.REVEALED,
                        feedbackMessage = "Solution revealed. ${latest.drill.takeaway}"
                    )
                )
            }
        }
    }

    fun tryMiddlegameTacticMove(fromSq: Int, toSq: Int): Boolean {
        val session = _uiState.value.middlegameTacticSession ?: return false
        if (!session.isUserTurn) return false
        val matching = session.position.legalMoves().filter { it.from == fromSq && it.to == toSq }
        if (matching.isEmpty()) {
            soundPlayer.play(ChessSoundEffect.ILLEGAL_MOVE)
            return false
        }
        if (matching.size > 1 && matching.any { it.promotion != null }) {
            _uiState.update {
                it.copy(middlegameTacticSession = session.copy(pendingPromotion = fromSq to toSq))
            }
            return true
        }
        return submitMiddlegameTacticMove(matching.first())
    }

    fun confirmMiddlegameTacticPromotion(pieceType: PieceType) {
        val session = _uiState.value.middlegameTacticSession ?: return
        val (from, to) = session.pendingPromotion ?: return
        val move = session.position.legalMoves().firstOrNull {
            it.from == from && it.to == to && it.promotion == pieceType
        } ?: return
        _uiState.update { it.copy(middlegameTacticSession = session.copy(pendingPromotion = null)) }
        submitMiddlegameTacticMove(move)
    }

    fun cancelMiddlegameTacticPromotion() {
        _uiState.update { state ->
            val session = state.middlegameTacticSession ?: return@update state
            state.copy(middlegameTacticSession = session.copy(pendingPromotion = null))
        }
    }

    private fun submitMiddlegameTacticMove(move: ChessMove): Boolean {
        val session = _uiState.value.middlegameTacticSession ?: return false
        val expected = session.expectedMove ?: return false
        val posAfterCandidate = session.position.applyMove(move)
        val deliversInstantMate = posAfterCandidate.evaluateGameStatus() == GameStatus.CHECKMATE
        val isExactMatch = move.from == expected.from &&
            move.to == expected.to &&
            move.promotion == expected.promotion

        if (!isExactMatch && !deliversInstantMate) {
            soundPlayer.play(ChessSoundEffect.ILLEGAL_MOVE)
            val playedSan = session.position.moveToSan(move)
            _uiState.update {
                it.copy(
                    middlegameTacticSession = session.copy(
                        status = PuzzleStatus.WRONG_MOVE,
                        mistakeCount = session.mistakeCount + 1,
                        feedbackMessage = "$playedSan misses the ${session.motif.name} motif — try again or tap Signals / Hint."
                    )
                )
            }
            return false
        }

        val posBefore = session.position
        val posAfter = posAfterCandidate
        val statusAfter = posAfter.evaluateGameStatus()
        soundPlayer.play(resolveSoundEffect(posBefore, move, posAfter, statusAfter))

        val nextStep = if (deliversInstantMate) session.drill.solutionSan.size else session.stepIndex + 1
        val solved = nextStep >= session.drill.solutionSan.size

        if (solved) {
            val nextProgress = trainingProgressRepository.markTacticDrillMastered(session.drill.id)
            _uiState.update {
                it.copy(
                    trainingProgress = nextProgress,
                    middlegameTacticSession = session.copy(
                        stepIndex = nextStep,
                        position = posAfter,
                        lastMove = move,
                        playedMoves = session.playedMoves + move,
                        hintLevel = 0,
                        pendingPromotion = null,
                        isAutoReplying = false,
                        status = PuzzleStatus.SOLVED,
                        feedbackMessage = "Tactic mastered! ${session.drill.takeaway}"
                    )
                )
            }
            return true
        }

        val playedSan = posBefore.moveToSan(move)
        _uiState.update {
            it.copy(
                middlegameTacticSession = session.copy(
                    stepIndex = nextStep,
                    position = posAfter,
                    lastMove = move,
                    playedMoves = session.playedMoves + move,
                    hintLevel = 0,
                    pendingPromotion = null,
                    isAutoReplying = true,
                    status = PuzzleStatus.IN_PROGRESS,
                    feedbackMessage = "Sharp ($playedSan)! Opponent is responding…"
                )
            )
        }

        trainingReplyJob?.cancel()
        trainingReplyJob = viewModelScope.launch {
            delay(420L)
            val latest = _uiState.value.middlegameTacticSession ?: return@launch
            if (latest.stepIndex >= latest.drill.solutionSan.size) return@launch
            val oppMove = latest.position.sanToMove(latest.drill.solutionSan[latest.stepIndex]) ?: return@launch
            val oppBefore = latest.position
            val oppAfter = oppBefore.applyMove(oppMove)
            soundPlayer.play(resolveSoundEffect(oppBefore, oppMove, oppAfter, oppAfter.evaluateGameStatus()))
            val oppSan = oppBefore.moveToSan(oppMove)
            val afterOppStep = latest.stepIndex + 1
            val completedAfterOpp = afterOppStep >= latest.drill.solutionSan.size
            val finalProgress = if (completedAfterOpp) {
                trainingProgressRepository.markTacticDrillMastered(latest.drill.id)
            } else {
                _uiState.value.trainingProgress
            }
            _uiState.update {
                it.copy(
                    trainingProgress = finalProgress,
                    middlegameTacticSession = latest.copy(
                        stepIndex = afterOppStep,
                        position = oppAfter,
                        lastMove = oppMove,
                        playedMoves = latest.playedMoves + oppMove,
                        isAutoReplying = false,
                        status = if (completedAfterOpp) PuzzleStatus.SOLVED else PuzzleStatus.IN_PROGRESS,
                        feedbackMessage = if (completedAfterOpp) {
                            "Tactic mastered! ${latest.drill.takeaway}"
                        } else {
                            "Opponent played $oppSan — complete the ${latest.motif.name} tactic!"
                        }
                    )
                )
            }
        }
        return true
    }

    fun nextMiddlegameTactic() {
        val current = _uiState.value.middlegameTacticSession ?: return
        if (current.isMotifSequentialMode) {
            if (current.hasNextInMotif) {
                val nextIdx = current.motifQueueIndex + 1
                startMiddlegameTactic(
                    drill = current.motifQueue[nextIdx],
                    motifQueue = current.motifQueue,
                    motifQueueIndex = nextIdx
                )
            } else {
                val motifs = MiddlegameTacticsLibrary.motifs
                val motifIdx = motifs.indexOfFirst { it.id == current.motif.id }
                val nextMotif = motifs[(motifIdx + 1).coerceAtLeast(0) % motifs.size]
                startMotifSequentialDrills(nextMotif)
            }
            return
        }
        val list = MiddlegameTacticsLibrary.allDrills
        val idx = list.indexOfFirst { it.id == current.drill.id }
        val next = list[(idx + 1).coerceAtLeast(0) % list.size]
        startMiddlegameTactic(next)
    }

    fun analyzeMiddlegameTacticInStockfish(
        drill: MiddlegameTacticDrill,
        playedMoves: List<ChessMove> = emptyList()
    ) {
        trainingReplyJob?.cancel()
        _uiState.update {
            it.copy(
                middlegameTacticSession = null,
                puzzleSession = null,
                openingTrainerSession = null
            )
        }
        val motifName = MiddlegameTacticsLibrary.motifFor(drill).name
        val startPos = ChessPosition.fromFen(drill.fen)
        val nodes = if (playedMoves.isNotEmpty()) {
            buildMoveNodesFromMoves(drill.fen, playedMoves)
        } else {
            emptyList()
        }
        val parsed = ParsedPgnGame(
            tags = mapOf(
                "Event" to "$motifName: ${drill.title}",
                "White" to "White",
                "Black" to "Black",
                "FEN" to drill.fen,
                "SetUp" to "1",
                "Result" to "*"
            ),
            initialFen = drill.fen,
            mainline = nodes,
            result = "*"
        )
        loadParsedGame(
            game = parsed,
            autoStartReview = false,
            source = SavedGameSource.ANALYSIS,
            savedGameId = null,
            overrideFlipped = startPos.sideToMove == PieceColor.BLACK
        )
        if (nodes.isNotEmpty()) {
            jumpToPly(nodes.size, playAudio = false)
        }
    }

    private fun buildMoveNodesFromSan(initialFen: String, sanList: List<String>): List<PgnMoveNode> {
        var pos = ChessPosition.fromFen(initialFen)
        val nodes = ArrayList<PgnMoveNode>(sanList.size)
        sanList.forEachIndexed { idx, san ->
            val mv = pos.sanToMove(san) ?: return nodes
            val canonicalSan = pos.moveToSan(mv)
            val next = pos.applyMove(mv)
            nodes += PgnMoveNode(
                ply = idx + 1,
                moveNumber = pos.fullMoveNumber,
                isWhiteMove = pos.sideToMove == PieceColor.WHITE,
                san = canonicalSan,
                uci = mv.toUci(),
                move = mv,
                fenBefore = pos.toFen(),
                fenAfter = next.toFen()
            )
            pos = next
        }
        return nodes
    }

    private fun buildMoveNodesFromMoves(initialFen: String, moves: List<ChessMove>): List<PgnMoveNode> {
        var pos = ChessPosition.fromFen(initialFen)
        val nodes = ArrayList<PgnMoveNode>(moves.size)
        moves.forEachIndexed { idx, mv ->
            val canonicalSan = pos.moveToSan(mv)
            val next = pos.applyMove(mv)
            nodes += PgnMoveNode(
                ply = idx + 1,
                moveNumber = pos.fullMoveNumber,
                isWhiteMove = pos.sideToMove == PieceColor.WHITE,
                san = canonicalSan,
                uci = mv.toUci(),
                move = mv,
                fenBefore = pos.toFen(),
                fenAfter = next.toFen()
            )
            pos = next
        }
        return nodes
    }

    fun loadTrainingPgn(pgn: String, flipped: Boolean = false, jumpToEnd: Boolean = false) {
        viewModelScope.launch {
            val parsed = withContext(Dispatchers.Default) { PgnParser.parseFirst(pgn) } ?: return@launch
            loadParsedGame(
                game = parsed,
                autoStartReview = false,
                source = SavedGameSource.ANALYSIS,
                savedGameId = null,
                overrideFlipped = flipped
            )
            if (jumpToEnd && parsed.mainline.isNotEmpty()) {
                jumpToPly(parsed.mainline.size)
            }
        }
    }

    fun loadParsedGame(
        game: ParsedPgnGame,
        autoStartReview: Boolean = true,
        source: SavedGameSource = SavedGameSource.PGN_IMPORT,
        savedGameId: String? = null,
        overrideFlipped: Boolean? = null,
        cachedReview: CachedGameReview? = null
    ) {
        cancelBackgroundJobs()
        activeLoadedGame = game
        val startPos = ChessPosition.fromFen(game.initialFen)
        val sanHistory = game.mainline.map { it.san }
        val opening = OpeningBook.findOpening(sanHistory, game.initialFen)
            ?: if (!game.opening.isNullOrBlank()) OpeningInfo(game.eco ?: "", game.opening!!) else null

        val cachedStart = getCachedEval(game.initialFen)
        val restoredEvals = LinkedHashMap<Int, MoveEvaluationResult>()
        val initialTimelineCp = mutableMapOf<Int, Int?>()
        val initialTimelineMate = mutableMapOf<Int, Int?>()
        if (cachedStart != null) {
            initialTimelineCp[0] = cachedStart.scoreCpWhite
            initialTimelineMate[0] = cachedStart.mateWhite
        }
        if (cachedReview != null && cachedReview.evaluations.isNotEmpty()) {
            for (ev in cachedReview.evaluations) {
                val node = game.mainline.getOrNull(ev.ply - 1)
                if (node != null && node.uci == ev.uci) {
                    restoredEvals[ev.ply] = ev
                }
            }
            if (restoredEvals.isNotEmpty()) {
                initialTimelineCp.putAll(cachedReview.cpTimeline)
                initialTimelineMate.putAll(cachedReview.mateTimeline)
            }
        }
        val restoredSummary = if (restoredEvals.isNotEmpty()) {
            MoveClassifier.computeGameSummary(
                results = restoredEvals.values.sortedBy { it.ply },
                totalPlies = game.mainline.size
            )
        } else {
            null
        }
        mainlineEvaluationsBackup = restoredEvals.toMap()
        mainlineCpTimelineBackup = initialTimelineCp.toMap()
        mainlineMateTimelineBackup = initialTimelineMate.toMap()
        val hasCompleteCachedReview = game.mainline.isNotEmpty() && restoredEvals.size >= game.mainline.size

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
                lastDisplayedCpWhite = cachedStart?.scoreCpWhite ?: initialTimelineCp[0] ?: 20,
                lastDisplayedMateWhite = cachedStart?.mateWhite ?: initialTimelineMate[0],
                evaluationsByPly = restoredEvals,
                evalWhiteCpTimeline = initialTimelineCp,
                evalMateTimeline = initialTimelineMate,
                reviewSummary = restoredSummary,
                isFullReviewRunning = false,
                reviewProgressPly = restoredEvals.size,
                reviewTotalPlies = game.mainline.size,
                isAutoPlaying = false,
                isFlipped = overrideFlipped ?: it.isFlipped,
                showReportScreen = false,
                pendingPromotion = null,
                statusBannerMessage = when {
                    game.warnings.isNotEmpty() -> game.warnings.first()
                    hasCompleteCachedReview -> "Loaded cached review (d${cachedReview?.depth ?: it.analysisSpeed.depth})."
                    else -> null
                },
                activeGameSource = source,
                activeSavedGameId = savedGameId,
                isCurrentGameSaved = savedGameId != null
            )
        }

        if (autoStartReview && !hasCompleteCachedReview &&
            _uiState.value.engineAvailability is EngineAvailability.Available &&
            game.mainline.isNotEmpty()
        ) {
            startFullGameReview(resetEngineFirst = true)
        } else {
            refreshLiveAnalysisForCurrentPly(resetEngineFirst = true)
        }
        soundPlayer.play(ChessSoundEffect.GAME_START)
    }

    fun startNewFreeBoard() {
        cancelBackgroundJobs()
        activeLoadedGame = null
        mainlineEvaluationsBackup = emptyMap()
        mainlineCpTimelineBackup = emptyMap()
        mainlineMateTimelineBackup = emptyMap()
        val start = ChessPosition.initial()
        val cached = getCachedEval(ChessPosition.INITIAL_FEN)
        soundPlayer.play(ChessSoundEffect.GAME_START)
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
                showReportScreen = false,
                pendingPromotion = null,
                statusBannerMessage = null,
                activeGameSource = SavedGameSource.ANALYSIS,
                activeSavedGameId = null,
                isCurrentGameSaved = false
            )
        }
        refreshLiveAnalysisForCurrentPly(resetEngineFirst = true)
    }

    fun loadCustomFenPosition(
        fen: String,
        isFlipped: Boolean,
        source: SavedGameSource = SavedGameSource.ANALYSIS,
        savedGameId: String? = null,
        title: String? = null
    ) {
        cancelBackgroundJobs()
        activeLoadedGame = null
        mainlineEvaluationsBackup = emptyMap()
        mainlineCpTimelineBackup = emptyMap()
        mainlineMateTimelineBackup = emptyMap()
        val pos = ChessPosition.fromFen(fen)
        val canonicalFen = pos.toFen()
        val cached = getCachedEval(canonicalFen)
        val status = pos.evaluateGameStatus()
        soundPlayer.play(ChessSoundEffect.GAME_START)
        _uiState.update {
            it.copy(
                gameTitle = title ?: if (source == SavedGameSource.BOARD_SCAN) "Scanned Board" else "Analysis Board",
                whitePlayer = "White",
                blackPlayer = "Black",
                whiteElo = null,
                blackElo = null,
                resultTag = "*",
                initialFen = canonicalFen,
                moves = emptyList(),
                currentPly = 0,
                currentPosition = pos,
                capturedMaterial = computeCapturedMaterial(pos),
                gameStatus = status,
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
                isFlipped = isFlipped,
                showReportScreen = false,
                pendingPromotion = null,
                statusBannerMessage = null,
                boardScanSession = null,
                isDecodingScanImage = false,
                activeGameSource = source,
                activeSavedGameId = savedGameId,
                isCurrentGameSaved = savedGameId != null
            )
        }
        refreshLiveAnalysisForCurrentPly(resetEngineFirst = true)
    }

    fun startBoardScanFromUri(uri: Uri) {
        scanLoadJob?.cancel()
        boardRecognitionJob?.cancel()
        boardScanSessionToken++
        scanLoadJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isDecodingScanImage = true,
                    statusBannerMessage = null
                )
            }
            val loaded = withContext(Dispatchers.IO) {
                ImageBitmapLoader.loadScaledFromUri(getApplication(), uri)
            }
            if (loaded == null) {
                _uiState.update {
                    it.copy(
                        isDecodingScanImage = false,
                        statusBannerMessage = "Could not load selected image."
                    )
                }
                return@launch
            }

            val detected = withContext(Dispatchers.Default) {
                boardRecognizer.detectBoard(loaded.pixelImage)
            }
            val initialCrop = detected?.crop
                ?: BoardCropRegion.centeredDefault(loaded.pixelImage.width, loaded.pixelImage.height)

            _uiState.update {
                it.copy(
                    isDecodingScanImage = false,
                    boardScanSession = BoardScanSession(
                        step = BoardScanStep.CROPPING,
                        sourceBitmap = loaded.bitmap.asImageBitmap(),
                        pixelImage = loaded.pixelImage,
                        cropRegion = initialCrop,
                        autoDetectedRegion = detected?.crop,
                        detectionConfidence = detected?.confidence ?: 0f
                    )
                )
            }
        }
    }

    fun updateScanCrop(crop: BoardCropRegion) {
        _uiState.update { s ->
            val session = s.boardScanSession ?: return@update s
            val clamped = crop.clampedTo(session.pixelImage.width, session.pixelImage.height)
            s.copy(boardScanSession = session.copy(cropRegion = clamped))
        }
    }

    fun resetScanCropToAuto() {
        _uiState.update { s ->
            val session = s.boardScanSession ?: return@update s
            val fallback = session.autoDetectedRegion
                ?: BoardCropRegion.centeredDefault(session.pixelImage.width, session.pixelImage.height)
            s.copy(boardScanSession = session.copy(cropRegion = fallback))
        }
    }

    fun runBoardRecognition() {
        val currentSession = _uiState.value.boardScanSession ?: return
        if (currentSession.isRecognizing) return
        boardRecognitionJob?.cancel()
        val token = ++boardScanSessionToken
        boardRecognitionJob = viewModelScope.launch {
            _uiState.update { s ->
                val cur = s.boardScanSession ?: return@update s
                s.copy(boardScanSession = cur.copy(isRecognizing = true))
            }
            val recognized = withContext(Dispatchers.Default) {
                boardRecognizer.recognizeBoard(
                    image = currentSession.pixelImage,
                    cropRegion = currentSession.cropRegion,
                    overrideFlipped = null
                )
            }
            val board = recognized.toBoardArray(recognized.orientationFlipped)
            val inferredCastling = FenPositionValidator.inferCastlingRights(board)
            val validation = FenPositionValidator.validate(
                board = board,
                sideToMove = recognized.suggestedSideToMove,
                castlingRights = inferredCastling
            )
            if (token != boardScanSessionToken) return@launch
            _uiState.update { s ->
                val cur = s.boardScanSession ?: return@update s
                s.copy(
                    boardScanSession = cur.copy(
                        step = BoardScanStep.VERIFYING,
                        isRecognizing = false,
                        meanPieceConfidence = recognized.meanConfidence,
                        visualPieces = recognized.visualPieces,
                        isFlipped = recognized.orientationFlipped,
                        sideToMove = recognized.suggestedSideToMove,
                        castlingRights = inferredCastling,
                        highlightVisualIndices = recognized.highlightVisualIndices,
                        validation = validation
                    )
                )
            }
        }
    }

    fun backToCropStep() {
        boardRecognitionJob?.cancel()
        boardRecognitionJob = null
        boardScanSessionToken++
        _uiState.update { s ->
            val session = s.boardScanSession ?: return@update s
            s.copy(boardScanSession = session.copy(step = BoardScanStep.CROPPING, isRecognizing = false))
        }
    }

    fun dismissBoardScan() {
        scanLoadJob?.cancel()
        scanLoadJob = null
        boardRecognitionJob?.cancel()
        boardRecognitionJob = null
        boardScanSessionToken++
        _uiState.update { it.copy(boardScanSession = null, isDecodingScanImage = false) }
    }

    fun selectVerifyEditTool(tool: BoardEditTool) {
        _uiState.update { s ->
            val session = s.boardScanSession ?: return@update s
            s.copy(boardScanSession = session.copy(selectedTool = tool))
        }
    }

    fun onVerifySquareTapped(row: Int, col: Int) {
        if (row !in 0..7 || col !in 0..7) return
        _uiState.update { s ->
            val session = s.boardScanSession ?: return@update s
            val idx = row * 8 + col
            val prevAvailable = FenPositionValidator.inferCastlingRights(session.currentBoardArray())
            val updated = session.visualPieces.toMutableList()
            updated[idx] = when (val tool = session.selectedTool) {
                is BoardEditTool.ClearSquare -> null
                is BoardEditTool.PlacePiece -> if (updated[idx] == tool.piece) null else tool.piece
            }
            val board = RecognizedBoardResult.visualToBoardArray(updated, session.isFlipped)
            val newAvailable = FenPositionValidator.inferCastlingRights(board)
            val nextCastling = FenPositionValidator.sanitizeCastlingRights(
                board,
                CastlingRights(
                    whiteKingSide = session.castlingRights.whiteKingSide || (!prevAvailable.whiteKingSide && newAvailable.whiteKingSide),
                    whiteQueenSide = session.castlingRights.whiteQueenSide || (!prevAvailable.whiteQueenSide && newAvailable.whiteQueenSide),
                    blackKingSide = session.castlingRights.blackKingSide || (!prevAvailable.blackKingSide && newAvailable.blackKingSide),
                    blackQueenSide = session.castlingRights.blackQueenSide || (!prevAvailable.blackQueenSide && newAvailable.blackQueenSide)
                )
            )
            val validation = FenPositionValidator.validate(board, session.sideToMove, nextCastling)
            s.copy(
                boardScanSession = session.copy(
                    visualPieces = updated,
                    castlingRights = nextCastling,
                    validation = validation
                )
            )
        }
    }

    fun toggleVerifyOrientation() {
        _uiState.update { s ->
            val session = s.boardScanSession ?: return@update s
            val nextFlipped = !session.isFlipped
            val board = RecognizedBoardResult.visualToBoardArray(session.visualPieces, nextFlipped)
            val nextCastling = FenPositionValidator.inferCastlingRights(board)
            val validation = FenPositionValidator.validate(board, session.sideToMove, nextCastling)
            s.copy(
                boardScanSession = session.copy(
                    isFlipped = nextFlipped,
                    castlingRights = nextCastling,
                    validation = validation
                )
            )
        }
    }

    fun toggleVerifySideToMove() {
        _uiState.update { s ->
            val session = s.boardScanSession ?: return@update s
            val nextSide = session.sideToMove.opposite()
            val board = session.currentBoardArray()
            val validation = FenPositionValidator.validate(board, nextSide, session.castlingRights)
            s.copy(
                boardScanSession = session.copy(
                    sideToMove = nextSide,
                    validation = validation
                )
            )
        }
    }

    fun toggleVerifyCastlingFlag(flag: CastlingFlag) {
        _uiState.update { s ->
            val session = s.boardScanSession ?: return@update s
            val board = session.currentBoardArray()
            val toggled = when (flag) {
                CastlingFlag.WHITE_KING_SIDE -> session.castlingRights.copy(whiteKingSide = !session.castlingRights.whiteKingSide)
                CastlingFlag.WHITE_QUEEN_SIDE -> session.castlingRights.copy(whiteQueenSide = !session.castlingRights.whiteQueenSide)
                CastlingFlag.BLACK_KING_SIDE -> session.castlingRights.copy(blackKingSide = !session.castlingRights.blackKingSide)
                CastlingFlag.BLACK_QUEEN_SIDE -> session.castlingRights.copy(blackQueenSide = !session.castlingRights.blackQueenSide)
            }
            val sanitized = FenPositionValidator.sanitizeCastlingRights(board, toggled)
            val validation = FenPositionValidator.validate(board, session.sideToMove, sanitized)
            s.copy(
                boardScanSession = session.copy(
                    castlingRights = sanitized,
                    validation = validation
                )
            )
        }
    }

    fun confirmScannedBoardAnalysis(saveToLibrary: Boolean = false, customTitle: String? = null) {
        val session = _uiState.value.boardScanSession ?: return
        val fen = session.validation.takeIf { it.isValid }?.fen ?: return
        val cleanTitle = customTitle?.trim()?.ifBlank { null }
        loadCustomFenPosition(
            fen = fen,
            isFlipped = session.isFlipped,
            source = SavedGameSource.BOARD_SCAN,
            savedGameId = null,
            title = cleanTitle ?: "Scanned Board"
        )
        if (saveToLibrary) {
            saveCurrentGame(titleInput = cleanTitle ?: suggestedSaveTitle(), overwriteExisting = false)
        }
    }

    fun suggestedSaveTitle(): String {
        val state = _uiState.value
        return PgnSerializer.buildDefaultTitle(
            source = state.activeGameSource,
            gameTitle = state.gameTitle,
            whitePlayer = state.whitePlayer,
            blackPlayer = state.blackPlayer,
            initialFen = state.initialFen,
            moves = state.moves
        )
    }

    private fun buildMergedTags(state: ReviewUiState, fallbackTitle: String): Map<String, String> {
        val mergedTags = LinkedHashMap<String, String>()
        activeLoadedGame?.tags?.let { mergedTags.putAll(it) }
        mergedTags["Event"] = if (state.activeGameSource == SavedGameSource.BOARD_SCAN) {
            fallbackTitle
        } else {
            state.gameTitle.ifBlank { fallbackTitle }
        }
        mergedTags["White"] = state.whitePlayer.ifBlank { "White" }
        mergedTags["Black"] = state.blackPlayer.ifBlank { "Black" }
        mergedTags["Result"] = state.resultTag.ifBlank { "*" }
        state.whiteElo?.let { mergedTags["WhiteElo"] = it }
        state.blackElo?.let { mergedTags["BlackElo"] = it }
        state.openingInfo?.let { info ->
            if (info.eco.isNotBlank()) mergedTags.putIfAbsent("ECO", info.eco)
            if (info.name.isNotBlank()) mergedTags.putIfAbsent("Opening", info.name)
        }
        return mergedTags
    }

    fun saveCurrentGame(titleInput: String, overwriteExisting: Boolean = true) {
        val state = _uiState.value
        if (!state.canSaveCurrentGame) return

        val finalTitle = titleInput.trim().ifBlank { suggestedSaveTitle() }
        val mergedTags = buildMergedTags(state, finalTitle)
        val entryId = if (overwriteExisting && state.activeSavedGameId != null) {
            state.activeSavedGameId
        } else {
            savedGamesRepository.newId()
        }
        val engineLabel = activeEngineLabel()

        viewModelScope.launch {
            val (entry, updatedList) = withContext(Dispatchers.IO) {
                val pgn = PgnSerializer.serialize(
                    tags = mergedTags,
                    initialFen = state.initialFen,
                    moves = state.moves,
                    result = state.resultTag
                )
                val subtitle = PgnSerializer.buildSubtitle(
                    source = state.activeGameSource,
                    whitePlayer = state.whitePlayer,
                    blackPlayer = state.blackPlayer,
                    resultTag = state.resultTag,
                    initialFen = state.initialFen,
                    moves = state.moves
                )
                val sideChar = try {
                    if (ChessPosition.fromFen(state.initialFen).sideToMove == PieceColor.BLACK) "b" else "w"
                } catch (_: Exception) {
                    "w"
                }
                val summary = state.reviewSummary
                val hasReview = state.evaluationsByPly.isNotEmpty()
                val preservedExternalId = if (overwriteExisting && state.activeSavedGameId != null) {
                    state.savedGames.firstOrNull { it.id == state.activeSavedGameId }?.externalGameId
                } else {
                    null
                }
                val savedEntry = SavedGameEntry(
                    id = entryId,
                    title = finalTitle,
                    subtitle = subtitle,
                    source = state.activeGameSource,
                    savedAtEpochMs = System.currentTimeMillis(),
                    pgn = pgn,
                    initialFen = state.initialFen,
                    isFlipped = state.isFlipped,
                    plyCount = state.moves.size,
                    sideToMoveChar = sideChar,
                    whiteAccuracy = summary?.whiteAccuracy,
                    blackAccuracy = summary?.blackAccuracy,
                    reviewedDepth = if (hasReview) state.analysisSpeed.depth else null,
                    externalGameId = preservedExternalId
                )
                val list = savedGamesRepository.saveOrUpdate(savedEntry)
                if (hasReview) {
                    savedGamesRepository.saveCachedReview(
                        gameId = savedEntry.id,
                        review = CachedGameReview(
                            depth = state.analysisSpeed.depth,
                            engineName = engineLabel,
                            evaluations = state.evaluationsByPly.values.sortedBy { it.ply },
                            cpTimeline = state.evalWhiteCpTimeline,
                            mateTimeline = state.evalMateTimeline
                        )
                    )
                }
                savedEntry to list
            }
            _uiState.update {
                it.copy(
                    savedGames = updatedList,
                    activeSavedGameId = entry.id,
                    isCurrentGameSaved = true,
                    statusBannerMessage = "Saved \"$finalTitle\" to Saved Games."
                )
            }
        }
    }

    fun loadSavedGame(entry: SavedGameEntry) {
        viewModelScope.launch {
            val (parsed, cachedReview) = withContext(Dispatchers.IO) {
                val p = PgnParser.parseFirst(entry.pgn)
                val review = savedGamesRepository.loadCachedReview(entry.id)
                p to review
            }
            if (parsed == null || parsed.mainline.isEmpty()) {
                loadCustomFenPosition(
                    fen = entry.initialFen,
                    isFlipped = entry.isFlipped,
                    source = entry.source,
                    savedGameId = entry.id,
                    title = entry.title
                )
            } else {
                loadParsedGame(
                    game = parsed,
                    autoStartReview = parsed.mainline.isNotEmpty(),
                    source = entry.source,
                    savedGameId = entry.id,
                    overrideFlipped = entry.isFlipped,
                    cachedReview = cachedReview
                )
            }
        }
    }

    fun renameSavedGame(id: String, newTitle: String) {
        val clean = newTitle.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val updated = withContext(Dispatchers.IO) {
                savedGamesRepository.rename(id, clean)
            }
            _uiState.update { it.copy(savedGames = updated) }
        }
    }

    fun deleteSavedGame(id: String) {
        viewModelScope.launch {
            val updated = withContext(Dispatchers.IO) {
                savedGamesRepository.delete(id)
            }
            _uiState.update { state ->
                val clearedActive = state.activeSavedGameId == id
                state.copy(
                    savedGames = updated,
                    activeSavedGameId = if (clearedActive) null else state.activeSavedGameId,
                    isCurrentGameSaved = if (clearedActive) false else state.isCurrentGameSaved
                )
            }
        }
    }

    fun returnToMainlineGame() {
        val loaded = activeLoadedGame ?: return
        val currentState = _uiState.value
        val preservePly = currentState.currentPly.coerceAtMost(loaded.mainline.size)
        // Reconcile mainline evaluations strictly by matching (ply, uci) so sideline evals never leak onto mainline
        val reconciledEvals = LinkedHashMap<Int, MoveEvaluationResult>()
        for ((ply, ev) in mainlineEvaluationsBackup) {
            if (loaded.mainline.getOrNull(ply - 1)?.uci == ev.uci) {
                reconciledEvals[ply] = ev
            }
        }
        for ((ply, ev) in currentState.evaluationsByPly) {
            if (loaded.mainline.getOrNull(ply - 1)?.uci == ev.uci) {
                reconciledEvals[ply] = ev
            }
        }
        val reconciledCpTimeline = LinkedHashMap<Int, Int?>().apply {
            putAll(mainlineCpTimelineBackup)
            for ((ply, ev) in reconciledEvals) put(ply, ev.scoreCpWhiteAfter)
        }
        val reconciledMateTimeline = LinkedHashMap<Int, Int?>().apply {
            putAll(mainlineMateTimelineBackup)
            for ((ply, ev) in reconciledEvals) put(ply, ev.mateWhiteAfter)
        }
        val restoredSummary = if (reconciledEvals.isNotEmpty()) {
            MoveClassifier.computeGameSummary(
                results = reconciledEvals.values.sortedBy { it.ply },
                totalPlies = loaded.mainline.size
            )
        } else {
            null
        }
        val startPos = loaded.positionAtPly(preservePly)
        val cached = getCachedEval(startPos.toFen())
        val evalAtPly = reconciledEvals[preservePly]
        _uiState.update {
            it.copy(
                moves = loaded.mainline,
                currentPly = preservePly,
                currentPosition = startPos,
                capturedMaterial = computeCapturedMaterial(startPos),
                gameStatus = computeGameStatusAtPly(loaded.initialFen, loaded.mainline, preservePly),
                isBranchedVariation = false,
                evaluationsByPly = reconciledEvals,
                evalWhiteCpTimeline = reconciledCpTimeline,
                evalMateTimeline = reconciledMateTimeline,
                reviewSummary = restoredSummary,
                liveEval = cached,
                lastDisplayedCpWhite = cached?.scoreCpWhite ?: evalAtPly?.scoreCpWhiteAfter ?: it.lastDisplayedCpWhite,
                lastDisplayedMateWhite = cached?.mateWhite ?: evalAtPly?.mateWhiteAfter,
                reviewTotalPlies = loaded.mainline.size
            )
        }
        if (reconciledEvals.size < loaded.mainline.size && !_uiState.value.isFullReviewRunning) {
            backfillMissingPlies()
        } else {
            refreshLiveAnalysisForCurrentPly()
        }
    }

    fun jumpToPly(targetPly: Int, playAudio: Boolean = true) {
        stopEngineLineDemo()
        stopAutoPlay()
        val state = _uiState.value
        val clamped = targetPly.coerceIn(0, state.moves.size)
        if (clamped == state.currentPly) {
            if (state.liveEval == null &&
                !state.isFullReviewRunning &&
                liveAnalysisJob?.isActive != true &&
                state.engineAvailability is EngineAvailability.Available &&
                state.gameStatus == GameStatus.IN_PROGRESS
            ) {
                refreshLiveAnalysisForCurrentPly()
            }
            return
        }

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
        val cached = getCachedEval(fen)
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

                val cached = getCachedEval(pos.toFen())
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
        _uiState.update {
            val dirtyFlip = it.activeSavedGameId != null && it.activeGameSource == SavedGameSource.BOARD_SCAN
            it.copy(
                isFlipped = !it.isFlipped,
                isCurrentGameSaved = if (dirtyFlip) false else it.isCurrentGameSaved
            )
        }
    }

    fun toggleBestMoveArrow() {
        _uiState.update { it.copy(showBestMoveArrow = !it.showBestMoveArrow) }
    }

    fun toggleSound() {
        _uiState.update {
            val next = !it.isSoundEnabled
            soundPlayer.isEnabled = next
            appearancePrefs.edit().putBoolean("sound_enabled", next).apply()
            it.copy(isSoundEnabled = next)
        }
    }

    fun cycleBoardTheme() {
        val all = BoardTheme.values()
        val next = all[(_uiState.value.boardTheme.ordinal + 1) % all.size]
        selectBoardTheme(next)
    }

    fun selectBoardTheme(theme: BoardTheme) {
        appearancePrefs.edit()
            .putString("board_theme", theme.name)
            .apply()
        _uiState.update {
            it.copy(boardTheme = theme)
        }
    }

    fun selectPieceSet(pieceSet: PieceSet) {
        appearancePrefs.edit().putString("piece_set", pieceSet.name).apply()
        _uiState.update { it.copy(pieceSet = pieceSet) }
    }

    fun selectSoundPack(soundPack: SoundPack) {
        val enableAudio = !soundPack.isSilent
        if (enableAudio && !_uiState.value.isSoundEnabled) {
            soundPlayer.isEnabled = true
            appearancePrefs.edit().putBoolean("sound_enabled", true).apply()
        }
        soundPlayer.activePack = soundPack
        appearancePrefs.edit().putString("sound_pack", soundPack.name).apply()
        _uiState.update {
            it.copy(
                soundPack = soundPack,
                isSoundEnabled = if (enableAudio) true else it.isSoundEnabled
            )
        }
        if (!soundPack.isSilent) {
            soundPlayer.previewPack(soundPack)
        }
    }

    fun setMasterVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        soundPlayer.masterVolume = clamped
        appearancePrefs.edit().putFloat("master_volume", clamped).apply()
        _uiState.update { it.copy(masterVolume = clamped) }
    }

    fun previewCurrentSound() {
        val pack = _uiState.value.soundPack
        if (!pack.isSilent) {
            soundPlayer.previewPack(pack)
        }
    }

    fun toggleHaptics() {
        _uiState.update {
            val next = !it.isHapticsEnabled
            ChessHapticsConfig.isEnabled = next
            appearancePrefs.edit().putBoolean("haptics_enabled", next).apply()
            it.copy(isHapticsEnabled = next)
        }
    }

    fun applyAppearancePreset(theme: BoardTheme, pieceSet: PieceSet, soundPack: SoundPack) {
        if (!soundPack.isSilent && !_uiState.value.isSoundEnabled) {
            soundPlayer.isEnabled = true
            appearancePrefs.edit().putBoolean("sound_enabled", true).apply()
        }
        soundPlayer.activePack = soundPack
        appearancePrefs.edit()
            .putString("board_theme", theme.name)
            .putString("piece_set", pieceSet.name)
            .putString("sound_pack", soundPack.name)
            .apply()
        _uiState.update {
            it.copy(
                boardTheme = theme,
                pieceSet = pieceSet,
                soundPack = soundPack,
                isSoundEnabled = if (!soundPack.isSilent) true else it.isSoundEnabled
            )
        }
        if (!soundPack.isSilent) {
            soundPlayer.previewPack(soundPack)
        }
    }

    fun cycleAnalysisSpeed() {
        _uiState.update {
            val all = AnalysisSpeed.values()
            val next = all[(it.analysisSpeed.ordinal + 1) % all.size]
            it.copy(analysisSpeed = next)
        }
    }

    fun setAnalysisDepth(depth: Int) {
        val next = AnalysisSpeed.fromDepth(depth)
        appearancePrefs.edit().putInt("analysis_depth", next.depth).apply()
        val changed = _uiState.value.analysisSpeed != next
        _uiState.update {
            if (it.analysisSpeed == next) it else it.copy(analysisSpeed = next)
        }
        if (changed && !_uiState.value.isFullReviewRunning) {
            refreshLiveAnalysisForCurrentPly()
        }
    }

    fun setEngineThreads(threads: Int) {
        updateEngineConfig { it.copy(threads = threads) }
    }

    fun setEngineHashMb(hashMb: Int) {
        updateEngineConfig { it.copy(hashMb = hashMb) }
    }

    fun setEngineMultiPv(multiPv: Int) {
        updateEngineConfig { it.copy(multiPv = multiPv) }
    }

    fun toggleInfiniteLiveAnalysis() {
        updateEngineConfig { it.copy(infiniteLiveAnalysis = !it.infiniteLiveAnalysis) }
    }

    fun toggleLimitStrength() {
        updateEngineConfig { it.copy(limitStrength = !it.limitStrength) }
    }

    fun setEngineUciElo(elo: Int) {
        updateEngineConfig { it.copy(uciElo = elo, limitStrength = true) }
    }

    fun toggleShowEngineLines() {
        _uiState.update {
            val next = !it.showEngineLines
            appearancePrefs.edit().putBoolean("show_engine_lines", next).apply()
            it.copy(showEngineLines = next)
        }
    }

    private fun updateEngineConfig(transform: (EngineConfig) -> EngineConfig) {
        val prev = _uiState.value.engineConfig
        val next = transform(prev).normalized()
        if (next == prev) return
        engine.setConfig(next)
        appearancePrefs.edit()
            .putInt("engine_threads", next.threads)
            .putInt("engine_hash_mb", next.hashMb)
            .putInt("engine_multipv", next.multiPv)
            .putBoolean("engine_infinite_live", next.infiniteLiveAnalysis)
            .putBoolean("engine_limit_strength", next.limitStrength)
            .putInt("engine_uci_elo", next.uciElo)
            .apply()
        _uiState.update { it.copy(engineConfig = next) }
        if (!_uiState.value.isFullReviewRunning) {
            refreshLiveAnalysisForCurrentPly()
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

    fun stopEngineLineDemo() {
        pvDemoJob?.cancel()
        pvDemoJob = null
        if (_uiState.value.engineLineDemo != null) {
            _uiState.update { it.copy(engineLineDemo = null) }
        }
    }

    /**
     * Visually animates Stockfish 19's refutation line (after a Blunder/Mistake/Inaccuracy),
     * missed winning line (after a Miss), or best continuation line (otherwise) directly on
     * the board without altering the main game tree. Tapping again stops and restores the board.
     */
    fun showBestLineMove() {
        val state = _uiState.value
        if (state.engineLineDemo != null) {
            stopEngineLineDemo()
            return
        }
        val activeNode = state.moves.getOrNull(state.currentPly - 1)
        val activeEval = if (state.currentPly > 0) state.evaluationsByPly[state.currentPly] else null

        val badMove = activeEval?.classification in listOf(
            com.offlinechess.review.analysis.MoveClassification.BLUNDER,
            com.offlinechess.review.analysis.MoveClassification.MISTAKE,
            com.offlinechess.review.analysis.MoveClassification.INACCURACY
        )
        val isMiss = activeEval?.classification == com.offlinechess.review.analysis.MoveClassification.MISS

        val engineLabel = activeEngineLabel()
        when {
            isMiss && activeNode != null && activeEval != null && activeEval.bestPvUci.isNotEmpty() -> {
                val startPos = StockfishUciGuard.sanitizeAndValidateFen(activeNode.fenBefore)?.position ?: return
                launchEngineLineDemo("Missed Best Line", startPos, activeEval.bestPvUci)
            }
            badMove && activeEval != null && activeEval.refutationPvUci.isNotEmpty() -> {
                launchEngineLineDemo("$engineLabel Refutation", state.currentPosition, activeEval.refutationPvUci)
            }
            state.liveEval?.topLine?.pvUci?.isNotEmpty() == true -> {
                val label = if (badMove) "$engineLabel Refutation" else "$engineLabel Best Line"
                launchEngineLineDemo(label, state.currentPosition, state.liveEval.topLine!!.pvUci)
            }
            activeNode != null && activeEval != null && activeEval.bestPvUci.isNotEmpty() -> {
                val startPos = StockfishUciGuard.sanitizeAndValidateFen(activeNode.fenBefore)?.position ?: return
                launchEngineLineDemo("$engineLabel Best Line", startPos, activeEval.bestPvUci)
            }
        }
    }

    /** Demonstrates Stockfish 19's recommended alternative line starting before the current move. */
    fun showRecommendedBestLine() {
        val state = _uiState.value
        val activeNode = state.moves.getOrNull(state.currentPly - 1) ?: return
        val activeEval = state.evaluationsByPly[state.currentPly] ?: return
        val pv = activeEval.bestPvUci.ifEmpty { listOfNotNull(activeEval.bestMoveUci) }
        if (pv.isEmpty()) return
        val startPos = StockfishUciGuard.sanitizeAndValidateFen(activeNode.fenBefore)?.position ?: return
        launchEngineLineDemo("Best Alternative", startPos, pv)
    }

    private fun launchEngineLineDemo(label: String, startPos: ChessPosition, pvUci: List<String>) {
        stopAutoPlay()
        stopEngineLineDemo()
        val steps = StockfishUciGuard.simulateValidPv(startPos, pvUci, maxPlies = 5)
        if (steps.isEmpty()) return

        // Format readable SAN preview string for the top demonstration banner
        val sanTokens = mutableListOf<String>()
        var cursor = startPos
        for ((mv, nextPos) in steps) {
            sanTokens += cursor.moveToSan(mv)
            cursor = nextPos
        }
        val pvSanLine = sanTokens.joinToString(" ")

        pvDemoJob = viewModelScope.launch {
            // Brief initial anchor on the starting position if different from current board (e.g. Missed Best Line)
            if (startPos.toFen() != _uiState.value.currentPosition.toFen()) {
                _uiState.update {
                    it.copy(
                        engineLineDemo = EngineLineDemoState(
                            label = label,
                            pvSanLine = pvSanLine,
                            position = startPos,
                            lastMove = null,
                            stepIndex = 0,
                            totalSteps = steps.size
                        )
                    )
                }
                delay(420L)
            }

            var prevPos = startPos
            for ((idx, pair) in steps.withIndex()) {
                val (mv, nextPos) = pair
                val st = nextPos.evaluateGameStatus()
                soundPlayer.play(resolveSoundEffect(prevPos, mv, nextPos, st))
                _uiState.update {
                    it.copy(
                        engineLineDemo = EngineLineDemoState(
                            label = label,
                            pvSanLine = pvSanLine,
                            position = nextPos,
                            lastMove = mv,
                            stepIndex = idx + 1,
                            totalSteps = steps.size
                        )
                    )
                }
                prevPos = nextPos
                if (idx < steps.lastIndex) {
                    delay(780L)
                }
            }
        }
    }

    fun playUciMove(uci: String): Boolean {
        if (_uiState.value.engineLineDemo != null) {
            stopEngineLineDemo()
            return false
        }
        val move = _uiState.value.currentPosition.uciToMove(uci) ?: return false
        commitMove(move)
        return true
    }

    fun tryUserMove(fromSq: Int, toSq: Int): Boolean {
        if (_uiState.value.engineLineDemo != null) {
            stopEngineLineDemo()
            return false
        }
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

    fun playIllegalMoveSound() {
        soundPlayer.play(ChessSoundEffect.ILLEGAL_MOVE)
    }

    private fun commitMove(move: ChessMove) {
        stopEngineLineDemo()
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
        if (branched && !state.isBranchedVariation) {
            mainlineEvaluationsBackup = state.evaluationsByPly
            mainlineCpTimelineBackup = state.evalWhiteCpTimeline
            mainlineMateTimelineBackup = state.evalMateTimeline
        }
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
        val cachedAfter = getCachedEval(nextPos.toFen())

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
                pendingPromotion = null,
                isCurrentGameSaved = if (followsExistingLine) it.isCurrentGameSaved else false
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

        engineReplyJob?.cancel()
        val initialFenSnapshot = state.initialFen
        val historyUci = state.moves.take(state.currentPly).map { it.uci }
        val limitStrength = state.engineConfig.limitStrength
        engineReplyJob = viewModelScope.launch {
            val fen = _uiState.value.currentPosition.toFen()
            val eval = if (!limitStrength) {
                getCachedEval(fen)
            } else {
                null
            } ?: engine.analyzePositionOnce(
                fen = fen,
                targetDepth = 12,
                moveTimeMs = 300L,
                multiPv = 1,
                initialFen = initialFenSnapshot,
                historyUciMoves = historyUci,
                useStrengthLimit = limitStrength
            ) ?: return@launch
            if (!limitStrength) {
                putCachedEval(fen, eval)
            }
            val bestUci = eval.bestMoveUci ?: return@launch
            val current = _uiState.value
            if (!current.playVsEngine ||
                current.currentPosition.sideToMove == current.humanColor ||
                current.currentPosition.toFen() != fen
            ) {
                return@launch
            }
            val reply = current.currentPosition.uciToMove(bestUci) ?: return@launch
            commitMove(reply)
        }
    }

    fun startFullGameReview(resetEngineFirst: Boolean = false) {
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
        val reviewMultiPv = maxOf(2, state.engineConfig.multiPv)

        fullReviewJob = viewModelScope.launch {
            if (resetEngineFirst) {
                engine.resetGameState()
            }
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

            var completedAllPlies = false
            try {
                var prevEval = getCachedEval(initialFenSnapshot)
                    ?.takeIf { it.depth >= speed.depth && it.lines.isNotEmpty() }
                    ?: engine.analyzePositionOnce(
                        fen = initialFenSnapshot,
                        targetDepth = speed.depth,
                        moveTimeMs = speed.moveTimeMs,
                        multiPv = reviewMultiPv
                    )
                if (prevEval != null) {
                    putCachedEval(initialFenSnapshot, prevEval)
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
                val uciHistory = mutableListOf<String>()
                var stillInBook = initialFenSnapshot == ChessPosition.INITIAL_FEN

                for (i in movesSnapshot.indices) {
                    if (!isActive) break
                    val node = movesSnapshot[i]
                    sanPrefix += node.san

                    val prep = withContext(Dispatchers.Default) {
                        val isBookMove = if (stillInBook) {
                            val matches = OpeningBook.isBookPrefix(sanPrefix, initialFenSnapshot)
                            if (!matches) stillInBook = false
                            matches
                        } else {
                            false
                        }
                        val posBefore = ChessPosition.fromFen(node.fenBefore)
                        val posAfter = ChessPosition.fromFen(node.fenAfter)
                        val statusAfter = computeGameStatusAtPly(initialFenSnapshot, movesSnapshot, i + 1)
                        val isTerminalAfter = statusAfter != GameStatus.IN_PROGRESS
                        Quad(isBookMove, posBefore, statusAfter, isTerminalAfter)
                    }
                    val (isBookMove, posBefore, statusAfter, isTerminalAfter) = prep

                    val historyBefore = uciHistory.toList()
                    uciHistory += node.uci
                    val historyAfter = uciHistory.toList()

                    val prevEvalSnapshot = prevEval?.takeIf { it.depth >= speed.depth && it.lines.isNotEmpty() }
                        ?: engine.analyzePositionOnce(
                            fen = node.fenBefore,
                            targetDepth = speed.depth,
                            moveTimeMs = speed.moveTimeMs,
                            multiPv = reviewMultiPv,
                            initialFen = initialFenSnapshot,
                            historyUciMoves = historyBefore
                        )?.also { putCachedEval(node.fenBefore, it) }

                    val afterEval = if (isTerminalAfter) {
                        PositionEvaluation(fen = node.fenAfter, depth = 99, isSearching = false, engineName = activeEngineLabel())
                    } else {
                        getCachedEval(node.fenAfter)?.takeIf {
                            it.depth >= speed.depth && it.lines.isNotEmpty()
                        } ?: engine.analyzePositionOnce(
                            fen = node.fenAfter,
                            targetDepth = speed.depth,
                            moveTimeMs = speed.moveTimeMs,
                            multiPv = reviewMultiPv,
                            initialFen = initialFenSnapshot,
                            historyUciMoves = historyAfter
                        )
                    }

                    if (afterEval != null && !isTerminalAfter) {
                        putCachedEval(node.fenAfter, afterEval)
                    }

                    val prevToSq = movesSnapshot.getOrNull(i - 1)?.move?.to
                    val result = withContext(Dispatchers.Default) {
                        MoveClassifier.classifyMove(
                            ply = node.ply,
                            positionBefore = posBefore,
                            move = node.move,
                            san = node.san,
                            evalBefore = prevEvalSnapshot,
                            evalAfter = afterEval,
                            isBookMove = isBookMove,
                            previousMoveToSquare = prevToSq,
                            gameStatusAfter = statusAfter
                        )
                    }

                    val currentMap = _uiState.value.evaluationsByPly
                    val nextMapForSummary = if (_uiState.value.moves == movesSnapshot) {
                        currentMap + (node.ply to result)
                    } else {
                        null
                    }
                    val summary = nextMapForSummary?.let { map ->
                        withContext(Dispatchers.Default) {
                            MoveClassifier.computeGameSummary(
                                results = map.values.sortedBy { it.ply },
                                totalPlies = movesSnapshot.size
                            )
                        }
                    }

                    _uiState.update { s ->
                        if (s.moves != movesSnapshot) return@update s
                        val nextMap = s.evaluationsByPly + (node.ply to result)
                        val nextCpTimeline = s.evalWhiteCpTimeline + (node.ply to result.scoreCpWhiteAfter)
                        val nextMateTimeline = s.evalMateTimeline + (node.ply to result.mateWhiteAfter)
                        val isAtCurrent = s.currentPly == node.ply
                        if (!s.isBranchedVariation) {
                            mainlineEvaluationsBackup = nextMap
                            mainlineCpTimelineBackup = nextCpTimeline
                            mainlineMateTimelineBackup = nextMateTimeline
                        }
                        s.copy(
                            evaluationsByPly = nextMap,
                            evalWhiteCpTimeline = nextCpTimeline,
                            evalMateTimeline = nextMateTimeline,
                            reviewSummary = summary ?: s.reviewSummary,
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
                completedAllPlies = isActive
            } finally {
                _uiState.update { it.copy(isFullReviewRunning = false) }
                if (completedAllPlies) {
                    persistReviewCacheForActiveSavedGame()
                }
                refreshLiveAnalysisForCurrentPly()
            }
        }
    }

    private fun persistReviewCacheForActiveSavedGame() {
        val state = _uiState.value
        val savedId = state.activeSavedGameId ?: return
        if (state.isBranchedVariation || state.evaluationsByPly.isEmpty()) return
        val existingEntry = state.savedGames.firstOrNull { it.id == savedId } ?: return
        val summary = state.reviewSummary
        val review = CachedGameReview(
            depth = state.analysisSpeed.depth,
            engineName = activeEngineLabel(),
            evaluations = state.evaluationsByPly.values.sortedBy { it.ply },
            cpTimeline = state.evalWhiteCpTimeline,
            mateTimeline = state.evalMateTimeline
        )
        viewModelScope.launch {
            val updatedList = withContext(Dispatchers.IO) {
                savedGamesRepository.saveCachedReview(savedId, review)
                if (summary != null) {
                    savedGamesRepository.saveOrUpdate(
                        existingEntry.copy(
                            whiteAccuracy = summary.whiteAccuracy,
                            blackAccuracy = summary.blackAccuracy,
                            reviewedDepth = state.analysisSpeed.depth
                        )
                    )
                } else {
                    null
                }
            }
            if (updatedList != null) {
                _uiState.update { it.copy(savedGames = updatedList) }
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
        val backFillSpeed = state.analysisSpeed
        val reviewMultiPv = maxOf(2, state.engineConfig.multiPv)

        backfillJob = viewModelScope.launch {
            for (i in missingIndices) {
                if (!isActive) break
                val cur = _uiState.value
                if (cur.moves != movesSnapshot || cur.isFullReviewRunning) break
                val node = movesSnapshot[i]
                if (cur.evaluationsByPly.containsKey(node.ply)) continue

                val (posBefore, statusAfter, isTerminalAfter) = withContext(Dispatchers.Default) {
                    val pb = ChessPosition.fromFen(node.fenBefore)
                    val st = computeGameStatusAtPly(initialFenSnapshot, movesSnapshot, i + 1)
                    Triple(pb, st, st != GameStatus.IN_PROGRESS)
                }
                val historyBefore = movesSnapshot.take(i).map { it.uci }
                val historyAfter = movesSnapshot.take(i + 1).map { it.uci }

                val evalBefore = getCachedEval(node.fenBefore)?.takeIf { it.depth >= backFillSpeed.depth && it.lines.isNotEmpty() }
                    ?: engine.analyzePositionOnce(
                        fen = node.fenBefore,
                        targetDepth = backFillSpeed.depth,
                        moveTimeMs = backFillSpeed.moveTimeMs,
                        multiPv = reviewMultiPv,
                        initialFen = initialFenSnapshot,
                        historyUciMoves = historyBefore
                    )?.also { putCachedEval(node.fenBefore, it) }

                val evalAfter = if (isTerminalAfter) {
                    PositionEvaluation(fen = node.fenAfter, depth = 99, isSearching = false, engineName = activeEngineLabel())
                } else {
                    getCachedEval(node.fenAfter)?.takeIf { it.depth >= backFillSpeed.depth && it.lines.isNotEmpty() }
                        ?: engine.analyzePositionOnce(
                            fen = node.fenAfter,
                            targetDepth = backFillSpeed.depth,
                            moveTimeMs = backFillSpeed.moveTimeMs,
                            multiPv = reviewMultiPv,
                            initialFen = initialFenSnapshot,
                            historyUciMoves = historyAfter
                        )?.also { putCachedEval(node.fenAfter, it) }
                }

                val prevToSq = movesSnapshot.getOrNull(i - 1)?.move?.to
                val result = withContext(Dispatchers.Default) {
                    val isBook = OpeningBook.isBookPrefix(
                        movesSnapshot.take(i + 1).map { it.san },
                        initialFenSnapshot
                    )
                    MoveClassifier.classifyMove(
                        ply = node.ply,
                        positionBefore = posBefore,
                        move = node.move,
                        san = node.san,
                        evalBefore = evalBefore,
                        evalAfter = evalAfter,
                        isBookMove = isBook,
                        previousMoveToSquare = prevToSq,
                        gameStatusAfter = statusAfter
                    )
                }

                val summary = withContext(Dispatchers.Default) {
                    val currentMap = _uiState.value.evaluationsByPly
                    if (_uiState.value.moves == movesSnapshot) {
                        val nextMap = currentMap + (node.ply to result)
                        MoveClassifier.computeGameSummary(
                            results = nextMap.values.sortedBy { it.ply },
                            totalPlies = movesSnapshot.size
                        )
                    } else null
                }

                _uiState.update { s ->
                    if (s.moves != movesSnapshot) return@update s
                    val nextMap = s.evaluationsByPly + (node.ply to result)
                    val nextCp = s.evalWhiteCpTimeline + (node.ply to result.scoreCpWhiteAfter)
                    val nextMate = s.evalMateTimeline + (node.ply to result.mateWhiteAfter)
                    if (!s.isBranchedVariation) {
                        mainlineEvaluationsBackup = nextMap
                        mainlineCpTimelineBackup = nextCp
                        mainlineMateTimelineBackup = nextMate
                    }
                    s.copy(
                        evaluationsByPly = nextMap,
                        evalWhiteCpTimeline = nextCp,
                        evalMateTimeline = nextMate,
                        reviewSummary = summary ?: s.reviewSummary
                    )
                }
            }
        }
    }

    private fun refreshLiveAnalysisForCurrentPly(
        resetEngineFirst: Boolean = false,
        onFirstDepthAvailable: (() -> Unit)? = null
    ) {
        liveAnalysisJob?.cancel()
        backfillJob?.cancel()
        val state = _uiState.value
        val fen = state.currentPosition.toFen()
        val cached = getCachedEval(fen)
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
                val existingTerminalEval = state.evaluationsByPly[node.ply]
                val evalBefore = getCachedEval(node.fenBefore)
                if (existingTerminalEval != null && evalBefore == null) {
                    _uiState.update { s ->
                        if (s.currentPly != node.ply || s.currentPosition.toFen() != fen) return@update s
                        s.copy(
                            liveEval = null,
                            lastDisplayedCpWhite = existingTerminalEval.scoreCpWhiteAfter,
                            lastDisplayedMateWhite = existingTerminalEval.mateWhiteAfter
                        )
                    }
                    if (resetEngineFirst) {
                        liveAnalysisJob = viewModelScope.launch { engine.resetGameState() }
                    }
                    return
                }
                val prevToSq = state.moves.getOrNull(state.currentPly - 2)?.move?.to
                val statusSnapshot = state.gameStatus
                val engineLabel = activeEngineLabel()
                liveAnalysisJob = viewModelScope.launch {
                    if (resetEngineFirst) {
                        engine.resetGameState()
                    }
                    val result = withContext(Dispatchers.Default) {
                        val posBefore = ChessPosition.fromFen(node.fenBefore)
                        val terminalEval = PositionEvaluation(fen = fen, depth = 99, isSearching = false, engineName = engineLabel)
                        MoveClassifier.classifyMove(
                            ply = node.ply,
                            positionBefore = posBefore,
                            move = node.move,
                            san = node.san,
                            evalBefore = evalBefore,
                            evalAfter = terminalEval,
                            isBookMove = false,
                            previousMoveToSquare = prevToSq,
                            gameStatusAfter = statusSnapshot
                        )
                    }
                    _uiState.update { s ->
                        if (s.currentPly != node.ply || s.currentPosition.toFen() != fen) return@update s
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
            } else if (resetEngineFirst) {
                liveAnalysisJob = viewModelScope.launch { engine.resetGameState() }
            }
            return
        }

        val targetDepth = state.analysisSpeed.depth
        val targetMoveTimeMs = maxOf(500L, state.analysisSpeed.moveTimeMs)
        val liveMultiPv = state.engineConfig.multiPv
        val infiniteLive = state.engineConfig.infiniteLiveAnalysis && onFirstDepthAvailable == null

        if (!resetEngineFirst && !infiniteLive && cached != null && cached.depth >= targetDepth &&
            cached.lines.size >= minOf(liveMultiPv, state.currentPosition.legalMoves().size.coerceAtLeast(1)) &&
            (state.currentPly == 0 || (state.evaluationsByPly[state.currentPly]?.evalDepth ?: 0) >= targetDepth)
        ) {
            onFirstDepthAvailable?.invoke()
            return
        }

        val plyAtLaunch = state.currentPly
        val movesAtLaunch = state.moves
        val initialFenAtLaunch = state.initialFen
        val historyAtLaunch = movesAtLaunch.take(plyAtLaunch).map { it.uci }
        val statusAtLaunch = state.gameStatus
        val minStream = if (!infiniteLive && cached != null && cached.lines.isNotEmpty() && cached.lines.size >= liveMultiPv) {
            maxOf(8, cached.depth + 1)
        } else {
            8
        }

        liveAnalysisJob = viewModelScope.launch {
            if (resetEngineFirst) {
                engine.resetGameState()
            }
            var evalBeforeForPly: PositionEvaluation? = null
            var isBookPly = false
            val existingPlyEval = _uiState.value.evaluationsByPly[plyAtLaunch]
            val nodeAtLaunch = if (plyAtLaunch > 0) movesAtLaunch.getOrNull(plyAtLaunch - 1) else null
            if (nodeAtLaunch != null) {
                evalBeforeForPly = getCachedEval(nodeAtLaunch.fenBefore)?.takeIf { it.lines.isNotEmpty() }
            }
            val needsClassification = nodeAtLaunch != null &&
                (existingPlyEval == null || existingPlyEval.evalDepth < targetDepth || infiniteLive)
            if (needsClassification && nodeAtLaunch != null) {
                isBookPly = withContext(Dispatchers.Default) {
                    OpeningBook.isBookPrefix(
                        movesAtLaunch.take(plyAtLaunch).map { it.san },
                        initialFenAtLaunch
                    )
                }
                val historyBefore = movesAtLaunch.take(plyAtLaunch - 1).map { it.uci }
                if (evalBeforeForPly == null || evalBeforeForPly.depth < targetDepth) {
                    val freshBefore = engine.analyzePositionOnce(
                        fen = nodeAtLaunch.fenBefore,
                        targetDepth = targetDepth,
                        moveTimeMs = targetMoveTimeMs,
                        multiPv = maxOf(2, liveMultiPv),
                        initialFen = initialFenAtLaunch,
                        historyUciMoves = historyBefore
                    )
                    if (freshBefore != null) {
                        evalBeforeForPly = freshBefore
                        putCachedEval(nodeAtLaunch.fenBefore, freshBefore)
                    }
                }
            }

            var triggeredCallback = false
            engine.analyzePositionStream(
                fen = fen,
                targetDepth = targetDepth,
                moveTimeMs = targetMoveTimeMs,
                multiPv = liveMultiPv,
                minStreamDepth = minStream,
                infinite = infiniteLive,
                initialFen = initialFenAtLaunch,
                historyUciMoves = historyAtLaunch
            ).collect { eval ->
                if (eval.lines.isNotEmpty()) {
                    val prevCached = getCachedEval(fen)
                    if (prevCached == null || eval.depth >= prevCached.depth || eval.lines.size > prevCached.lines.size) {
                        putCachedEval(fen, eval)
                    }
                }

                // Offload classification & tactical commentary off the Main thread, and refine as depth deepens!
                var newClassified: MoveEvaluationResult? = null
                val curBeforeUpdate = _uiState.value
                if (curBeforeUpdate.currentPly == plyAtLaunch &&
                    curBeforeUpdate.currentPosition.toFen() == fen &&
                    plyAtLaunch > 0 &&
                    eval.lines.isNotEmpty()
                ) {
                    val existing = curBeforeUpdate.evaluationsByPly[plyAtLaunch]
                    val canClassifyWithoutDataLoss = existing == null || evalBeforeForPly != null
                    val shouldClassifyOrRefine = canClassifyWithoutDataLoss && (
                        existing == null ||
                            (!eval.isSearching && eval.depth >= existing.evalDepth) ||
                            eval.depth >= existing.evalDepth + 2
                        )
                    if (shouldClassifyOrRefine) {
                        val node = movesAtLaunch.getOrNull(plyAtLaunch - 1)
                        if (node != null && node.fenAfter == fen) {
                            val prevToSq = movesAtLaunch.getOrNull(plyAtLaunch - 2)?.move?.to
                            newClassified = withContext(Dispatchers.Default) {
                                val posBefore = ChessPosition.fromFen(node.fenBefore)
                                MoveClassifier.classifyMove(
                                    ply = node.ply,
                                    positionBefore = posBefore,
                                    move = node.move,
                                    san = node.san,
                                    evalBefore = evalBeforeForPly,
                                    evalAfter = eval,
                                    isBookMove = isBookPly,
                                    previousMoveToSquare = prevToSq,
                                    gameStatusAfter = statusAtLaunch
                                )
                            }
                        }
                    }
                }

                _uiState.update { s ->
                    if (s.currentPly != plyAtLaunch || s.currentPosition.toFen() != fen) return@update s
                    val updatedEvals = if (newClassified != null) {
                        s.evaluationsByPly + (newClassified.ply to newClassified)
                    } else {
                        s.evaluationsByPly
                    }
                    val summary = if (newClassified != null && updatedEvals.isNotEmpty()) {
                        MoveClassifier.computeGameSummary(
                            results = updatedEvals.values.sortedBy { it.ply },
                            totalPlies = s.moves.size
                        )
                    } else {
                        s.reviewSummary
                    }

                    val hasScore = eval.lines.isNotEmpty()
                    val existingEvalDepth = s.liveEval?.depth ?: 0
                    val acceptNewEval = hasScore && (eval.depth >= existingEvalDepth || eval.lines.size > (s.liveEval?.lines?.size ?: 0))
                    val nextCpTimeline = if (acceptNewEval) {
                        s.evalWhiteCpTimeline + (plyAtLaunch to eval.scoreCpWhite)
                    } else {
                        s.evalWhiteCpTimeline
                    }
                    val nextMateTimeline = if (acceptNewEval) {
                        s.evalMateTimeline + (plyAtLaunch to eval.mateWhite)
                    } else {
                        s.evalMateTimeline
                    }
                    if (!s.isBranchedVariation && newClassified != null) {
                        mainlineEvaluationsBackup = updatedEvals
                        mainlineCpTimelineBackup = nextCpTimeline
                        mainlineMateTimelineBackup = nextMateTimeline
                    }
                    s.copy(
                        liveEval = if (acceptNewEval || (!eval.isSearching && s.liveEval == null)) eval else s.liveEval,
                        lastDisplayedCpWhite = if (acceptNewEval) eval.scoreCpWhite else s.lastDisplayedCpWhite,
                        lastDisplayedMateWhite = if (acceptNewEval) eval.mateWhite else s.lastDisplayedMateWhite,
                        evaluationsByPly = updatedEvals,
                        evalWhiteCpTimeline = nextCpTimeline,
                        evalMateTimeline = nextMateTimeline,
                        reviewSummary = summary
                    )
                }

                if (!triggeredCallback && !eval.isSearching) {
                    triggeredCallback = true
                    onFirstDepthAvailable?.invoke()
                }
            }

            if (!triggeredCallback && onFirstDepthAvailable != null) {
                val stillHere = _uiState.value
                if (stillHere.currentPly == plyAtLaunch && stillHere.currentPosition.toFen() == fen) {
                    triggeredCallback = true
                    onFirstDepthAvailable.invoke()
                }
            }
        }
    }

    private fun getCachedEval(fen: String): PositionEvaluation? =
        synchronized(evalCacheLock) { positionEvalCache[fen] }

    private fun putCachedEval(fen: String, eval: PositionEvaluation) {
        synchronized(evalCacheLock) { positionEvalCache[fen] = eval }
    }

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

    private fun resolveSoundEffect(
        posBefore: ChessPosition,
        move: ChessMove,
        posAfter: ChessPosition,
        statusAfter: GameStatus
    ): ChessSoundEffect {
        return when {
            statusAfter == GameStatus.CHECKMATE -> ChessSoundEffect.GAME_END_WIN
            statusAfter != GameStatus.IN_PROGRESS -> ChessSoundEffect.GAME_END_DRAW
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

    private fun repetitionKeyForFen(fen: String): String {
        synchronized(evalCacheLock) {
            repetitionKeyCache[fen]?.let { return it }
        }
        val key = ChessPosition.fromFen(fen).repetitionKey()
        synchronized(evalCacheLock) {
            repetitionKeyCache[fen] = key
        }
        return key
    }

    private fun computeGameStatusAtPly(
        initialFen: String,
        moves: List<PgnMoveNode>,
        ply: Int
    ): GameStatus {
        val pos = if (ply == 0) ChessPosition.fromFen(initialFen)
        else ChessPosition.fromFen(moves[ply - 1].fenAfter)

        val keys = ArrayList<String>(ply + 1)
        keys.add(repetitionKeyForFen(initialFen))
        for (i in 0 until ply.coerceAtMost(moves.size)) {
            keys.add(repetitionKeyForFen(moves[i].fenAfter))
        }
        return pos.evaluateGameStatus(keys)
    }

    private fun cancelBackgroundJobs() {
        stopEngineLineDemo()
        stopAutoPlay()
        fullReviewJob?.cancel()
        backfillJob?.cancel()
        liveAnalysisJob?.cancel()
        engineReplyJob?.cancel()
        scanLoadJob?.cancel()
        boardRecognitionJob?.cancel()
        trainingReplyJob?.cancel()
    }

    override fun onCleared() {
        onlineSyncJob?.cancel()
        cancelBackgroundJobs()
        engine.shutdown()
        soundPlayer.release()
        super.onCleared()
    }

    companion object {
        private const val MAX_EVAL_CACHE_ENTRIES = 512
        private const val MAX_REPETITION_CACHE_ENTRIES = 1024
        private const val MAX_IMPORT_PGN_BYTES = 10 * 1024 * 1024 // 10 MiB safety cap
        private const val PREF_CHESS_COM_USERNAME = "online_chess_com_username"
        private const val PREF_LICHESS_USERNAME = "online_lichess_username"
        private const val PREF_CHESS_COM_LAST_SYNC = "online_chess_com_last_sync_ms"
        private const val PREF_LICHESS_LAST_SYNC = "online_lichess_last_sync_ms"
    }
}
