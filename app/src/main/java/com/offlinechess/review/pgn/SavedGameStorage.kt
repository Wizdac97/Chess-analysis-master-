package com.offlinechess.review.pgn

import com.offlinechess.review.analysis.GameReviewSummary
import com.offlinechess.review.analysis.MoveClassification
import com.offlinechess.review.analysis.MoveEvaluationResult
import com.offlinechess.review.chess.ChessPosition
import com.offlinechess.review.chess.PieceColor
import java.io.File
import java.util.Locale
import java.util.UUID

enum class SavedGameSource(val badgeLabel: String) {
    PGN_IMPORT("PGN"),
    BOARD_SCAN("SCAN"),
    ANALYSIS("BOARD"),
    CHESS_COM("CHESS.COM"),
    LICHESS("LICHESS")
}

data class SavedGameEntry(
    val id: String,
    val title: String,
    val subtitle: String,
    val source: SavedGameSource,
    val savedAtEpochMs: Long,
    val pgn: String,
    val initialFen: String,
    val isFlipped: Boolean = false,
    val plyCount: Int = 0,
    val sideToMoveChar: String = "w",
    val whiteAccuracy: Double? = null,
    val blackAccuracy: Double? = null,
    val reviewedDepth: Int? = null,
    val externalGameId: String? = null
)

data class OnlineUpsertResult(
    val allEntries: List<SavedGameEntry>,
    val addedCount: Int,
    val alreadySavedCount: Int
)

data class CachedGameReview(
    val depth: Int,
    val engineName: String,
    val evaluations: List<MoveEvaluationResult>,
    val cpTimeline: Map<Int, Int?>,
    val mateTimeline: Map<Int, Int?>
)

/**
 * Converts parsed or interactive chess games/positions (including scanned boards with custom FENs
 * and optional played analysis moves) into standard PGN text for offline persistence & sharing.
 */
object PgnSerializer {

    fun serialize(
        tags: Map<String, String>,
        initialFen: String,
        moves: List<PgnMoveNode>,
        result: String
    ): String {
        val sb = StringBuilder()
        val orderedTags = LinkedHashMap<String, String>()

        val standardKeys = listOf(
            "Event", "Site", "Date", "Round", "White", "Black", "Result",
            "WhiteElo", "BlackElo", "ECO", "Opening", "TimeControl"
        )
        for (key in standardKeys) {
            val v = tags[key]
            if (!v.isNullOrBlank()) {
                orderedTags[key] = v
            }
        }
        for ((key, value) in tags) {
            if (key == "FEN" || key == "SetUp") continue
            if (!orderedTags.containsKey(key) && value.isNotBlank()) {
                orderedTags[key] = value
            }
        }

        if (!orderedTags.containsKey("Event")) orderedTags["Event"] = "Saved Game"
        if (!orderedTags.containsKey("Site")) orderedTags["Site"] = "Offline"
        if (!orderedTags.containsKey("Date")) orderedTags["Date"] = "????.??.??"
        if (!orderedTags.containsKey("White")) orderedTags["White"] = "White"
        if (!orderedTags.containsKey("Black")) orderedTags["Black"] = "Black"
        orderedTags["Result"] = result.ifBlank { "*" }

        val canonicalStart = try {
            ChessPosition.fromFen(initialFen).toFen()
        } catch (_: Exception) {
            ChessPosition.INITIAL_FEN
        }
        val isCustomStart = canonicalStart != ChessPosition.INITIAL_FEN
        if (isCustomStart) {
            orderedTags["SetUp"] = "1"
            orderedTags["FEN"] = canonicalStart
        }

        for ((key, value) in orderedTags) {
            sb.append('[').append(key).append(" \"")
                .append(escapeTagValue(value))
                .append("\"]\n")
        }
        sb.append('\n')

        val tokens = mutableListOf<String>()
        appendMoveSequence(tokens, moves)
        tokens += result.ifBlank { "*" }
        sb.append(tokens.joinToString(" "))
        return sb.toString()
    }

    fun formatShareableReport(
        whitePlayer: String,
        blackPlayer: String,
        resultTag: String,
        openingLabel: String?,
        engineName: String,
        depth: Int,
        summary: GameReviewSummary?,
        pgn: String
    ): String {
        val sb = StringBuilder()
        sb.append("Brilliant Analyser — Game Report\n")
        sb.append("$whitePlayer vs $blackPlayer ($resultTag)\n")
        if (!openingLabel.isNullOrBlank()) {
            sb.append("Opening: $openingLabel\n")
        }
        sb.append("Engine: $engineName (depth $depth)\n")
        if (summary != null) {
            val wAcc = String.format(Locale.US, "%.1f%%", summary.whiteAccuracy)
            val bAcc = String.format(Locale.US, "%.1f%%", summary.blackAccuracy)
            sb.append("Accuracy: White $wAcc | Black $bAcc\n")
            val highlightOrder = listOf(
                MoveClassification.BRILLIANT,
                MoveClassification.GREAT,
                MoveClassification.BEST,
                MoveClassification.INACCURACY,
                MoveClassification.MISTAKE,
                MoveClassification.MISS,
                MoveClassification.BLUNDER
            )
            for (cls in highlightOrder) {
                val w = summary.whiteCounts[cls] ?: 0
                val b = summary.blackCounts[cls] ?: 0
                if (w > 0 || b > 0) {
                    sb.append("  ${cls.displayName}: $w / $b\n")
                }
            }
        }
        sb.append('\n').append(pgn)
        return sb.toString()
    }

    fun buildDefaultTitle(
        source: SavedGameSource,
        gameTitle: String,
        whitePlayer: String,
        blackPlayer: String,
        initialFen: String,
        moves: List<PgnMoveNode>
    ): String {
        if (source == SavedGameSource.BOARD_SCAN) {
            val pos = try {
                ChessPosition.fromFen(initialFen)
            } catch (_: Exception) {
                null
            }
            val side = if (pos?.sideToMove == PieceColor.BLACK) "Black" else "White"
            return if (moves.isNotEmpty()) {
                "Scanned Board (+${moves.size} moves)"
            } else {
                "Scanned Board ($side to move)"
            }
        }

        val hasNamedPlayers = whitePlayer != "White" || blackPlayer != "Black"
        if (hasNamedPlayers) {
            return "$whitePlayer vs $blackPlayer"
        }
        if (gameTitle.isNotBlank() && gameTitle != "Analysis Board" && gameTitle != "Imported Game") {
            return gameTitle
        }
        return if (moves.isNotEmpty()) {
            val preview = moves.take(4).joinToString(" ") {
                if (it.isWhiteMove) "${it.moveNumber}. ${it.san}" else it.san
            }
            "Game ($preview)"
        } else {
            "Saved Position"
        }
    }

    fun buildSubtitle(
        source: SavedGameSource,
        whitePlayer: String,
        blackPlayer: String,
        resultTag: String,
        initialFen: String,
        moves: List<PgnMoveNode>
    ): String {
        val pos = try {
            ChessPosition.fromFen(initialFen)
        } catch (_: Exception) {
            null
        }
        val sideLabel = if (pos?.sideToMove == PieceColor.BLACK) "Black to move" else "White to move"
        val pieceCount = if (pos != null) {
            (0..63).count { pos.pieceAt(it) != null }
        } else {
            32
        }

        return when (source) {
            SavedGameSource.BOARD_SCAN -> {
                if (moves.isNotEmpty()) {
                    val moveWord = if (moves.size == 1) "1 move" else "${moves.size} plies"
                    "Scanned position • $moveWord"
                } else {
                    "Scanned position • $sideLabel • $pieceCount pcs"
                }
            }
            SavedGameSource.PGN_IMPORT -> {
                val res = resultTag.ifBlank { "*" }
                val pliesText = if (moves.size == 1) "1 ply" else "${moves.size} plies"
                if (whitePlayer != "White" || blackPlayer != "Black") {
                    "$whitePlayer vs $blackPlayer • $res • $pliesText"
                } else {
                    "PGN • $res • $pliesText"
                }
            }
            SavedGameSource.ANALYSIS -> {
                val pliesText = if (moves.size == 1) "1 ply" else "${moves.size} plies"
                "Analysis • $pliesText"
            }
            SavedGameSource.CHESS_COM -> {
                val res = resultTag.ifBlank { "*" }
                val pliesText = if (moves.size == 1) "1 ply" else "${moves.size} plies"
                "Chess.com • $res • $pliesText"
            }
            SavedGameSource.LICHESS -> {
                val res = resultTag.ifBlank { "*" }
                val pliesText = if (moves.size == 1) "1 ply" else "${moves.size} plies"
                "Lichess • $res • $pliesText"
            }
        }
    }

    private fun appendMoveSequence(out: MutableList<String>, moves: List<PgnMoveNode>) {
        var forceNumber = true
        for (node in moves) {
            if (node.isWhiteMove) {
                out += "${node.moveNumber}."
            } else if (forceNumber) {
                out += "${node.moveNumber}..."
            }
            forceNumber = false

            out += node.san
            for (nag in node.nags) {
                out += "$$nag"
            }

            val commentParts = mutableListOf<String>()
            if (!node.clockText.isNullOrBlank()) {
                commentParts += "[%clk ${node.clockText}]"
            }
            if (!node.pgnEvalText.isNullOrBlank()) {
                commentParts += "[%eval ${node.pgnEvalText}]"
            }
            if (!node.comment.isNullOrBlank()) {
                commentParts += node.comment.replace("}", ")")
            }
            if (commentParts.isNotEmpty()) {
                out += "{ ${commentParts.joinToString(" ")} }"
                forceNumber = true
            }

            for (variation in node.variations) {
                if (variation.isNotEmpty()) {
                    val varTokens = mutableListOf<String>()
                    appendMoveSequence(varTokens, variation)
                    out += "(${varTokens.joinToString(" ")})"
                    forceNumber = true
                }
            }
        }
    }

    private fun escapeTagValue(value: String): String =
        value
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", " ")
            .replace("\r", " ")
}

/**
 * Pure-Kotlin JSON persistence layer for saved PGN imports, scanned board positions,
 * and per-game cached Stockfish review results so reopening reviewed games is instantaneous.
 * Writes atomically via a temporary file so interrupted writes never corrupt saved entries.
 */
class SavedGamesRepository(
    private val storageFile: File,
    private val maxEntries: Int = 300
) {
    private val lock = Any()
    private val backupFile: File
        get() = File(storageFile.parentFile ?: File("."), "${storageFile.name}.bak")
    private val reviewsDir: File
        get() = File(storageFile.parentFile ?: File("."), "saved_reviews_v1")

    fun loadAll(): List<SavedGameEntry> = synchronized(lock) {
        loadAllLocked()
    }

    fun saveOrUpdate(entry: SavedGameEntry): List<SavedGameEntry> = synchronized(lock) {
        val current = loadAllLocked().toMutableList()
        val existingIdx = current.indexOfFirst { it.id == entry.id }
        if (existingIdx >= 0) {
            current[existingIdx] = entry
        } else {
            current.add(0, entry)
        }
        val sorted = current.sortedByDescending { it.savedAtEpochMs }
        val kept = sorted.take(maxEntries)
        val evicted = sorted.drop(maxEntries)
        for (old in evicted) {
            reviewFileFor(old.id).delete()
        }
        writeAllLocked(kept)
        kept
    }

    /**
     * Inserts online-synced games while skipping duplicates already present by [SavedGameEntry.externalGameId]
     * or matching Chess.com/Lichess game URLs inside existing PGN tags. Preserves existing cached reviews
     * and custom titles untouched.
     */
    fun upsertOnlineGames(incoming: List<SavedGameEntry>): OnlineUpsertResult = synchronized(lock) {
        val current = loadAllLocked().toMutableList()
        if (incoming.isEmpty()) {
            return OnlineUpsertResult(current, addedCount = 0, alreadySavedCount = 0)
        }

        val knownKeys = HashSet<String>(current.size * 2)
        for (existing in current) {
            existing.externalGameId?.trim()?.lowercase(Locale.US)?.takeIf { it.isNotEmpty() }?.let {
                knownKeys.add(it)
            }
            extractCanonicalGameKeyFromPgn(existing.pgn)?.let { knownKeys.add(it) }
        }

        var added = 0
        var skipped = 0
        for (candidate in incoming) {
            val primaryKey = candidate.externalGameId?.trim()?.lowercase(Locale.US)?.takeIf { it.isNotEmpty() }
            val pgnKey = extractCanonicalGameKeyFromPgn(candidate.pgn)
            val alreadyPresent = (primaryKey != null && primaryKey in knownKeys) ||
                (pgnKey != null && pgnKey in knownKeys)
            if (alreadyPresent) {
                skipped++
            } else {
                current.add(candidate)
                if (primaryKey != null) knownKeys.add(primaryKey)
                if (pgnKey != null) knownKeys.add(pgnKey)
                added++
            }
        }

        if (added == 0) {
            return OnlineUpsertResult(current, addedCount = 0, alreadySavedCount = skipped)
        }

        val sorted = current.sortedByDescending { it.savedAtEpochMs }
        val kept = sorted.take(maxEntries)
        val evicted = sorted.drop(maxEntries)
        for (old in evicted) {
            reviewFileFor(old.id).delete()
        }
        writeAllLocked(kept)
        OnlineUpsertResult(kept, addedCount = added, alreadySavedCount = skipped)
    }

    fun rename(id: String, newTitle: String): List<SavedGameEntry> = synchronized(lock) {
        val cleanTitle = newTitle.trim()
        if (cleanTitle.isEmpty()) return loadAllLocked()
        val updated = loadAllLocked().map { entry ->
            if (entry.id == id) entry.copy(title = cleanTitle) else entry
        }
        writeAllLocked(updated)
        updated
    }

    fun delete(id: String): List<SavedGameEntry> = synchronized(lock) {
        val updated = loadAllLocked().filterNot { it.id == id }
        writeAllLocked(updated)
        reviewFileFor(id).delete()
        updated
    }

    fun saveCachedReview(gameId: String, review: CachedGameReview) = synchronized(lock) {
        try {
            val dir = reviewsDir
            if (!dir.exists()) dir.mkdirs()
            val target = reviewFileFor(gameId)
            val encoded = SavedGamesJsonCodec.encodeReview(review)
            val tmp = File(dir, "${target.name}.tmp")
            tmp.writeText(encoded, Charsets.UTF_8)
            if (!tmp.renameTo(target)) {
                target.writeText(encoded, Charsets.UTF_8)
                tmp.delete()
            }
        } catch (_: Exception) {
        }
    }

    fun loadCachedReview(gameId: String): CachedGameReview? = synchronized(lock) {
        val target = reviewFileFor(gameId)
        if (!target.exists()) return null
        return try {
            val raw = target.readText(Charsets.UTF_8)
            if (raw.isBlank()) null else SavedGamesJsonCodec.decodeReview(raw)
        } catch (_: Exception) {
            null
        }
    }

    fun newId(): String = UUID.randomUUID().toString()

    private fun extractCanonicalGameKeyFromPgn(pgn: String): String? {
        val lichessGameId = LICHESS_GAME_ID_TAG_REGEX.find(pgn)
        if (lichessGameId != null) {
            return "lichess:${lichessGameId.groupValues[1].take(8).lowercase(Locale.US)}"
        }
        val lichessMatch = LICHESS_SITE_REGEX.find(pgn)
        if (lichessMatch != null) {
            return "lichess:${lichessMatch.groupValues[1].take(8).lowercase(Locale.US)}"
        }
        val chessComMatch = CHESS_COM_LINK_REGEX.find(pgn)
        if (chessComMatch != null) {
            val type = chessComMatch.groupValues[1].lowercase(Locale.US)
            val id = chessComMatch.groupValues[2]
            return "chesscom:$type:$id"
        }
        return null
    }

    private fun reviewFileFor(id: String): File {
        val safeId = id.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        return File(reviewsDir, "$safeId.json")
    }

    private fun loadAllLocked(): List<SavedGameEntry> {
        if (storageFile.exists()) {
            try {
                val raw = storageFile.readText(Charsets.UTF_8)
                return if (raw.isBlank()) {
                    emptyList()
                } else {
                    SavedGamesJsonCodec.decodeList(raw).sortedByDescending { it.savedAtEpochMs }
                }
            } catch (_: Exception) {
                // Primary file is corrupt; preserve a copy for diagnostics and try backup recovery.
                try {
                    val corruptCopy = File(storageFile.parentFile ?: File("."), "${storageFile.name}.corrupt")
                    storageFile.copyTo(corruptCopy, overwrite = true)
                } catch (_: Exception) {
                }
            }
        }
        val bak = backupFile
        if (bak.exists()) {
            return try {
                val raw = bak.readText(Charsets.UTF_8)
                if (raw.isBlank()) {
                    emptyList()
                } else {
                    SavedGamesJsonCodec.decodeList(raw).sortedByDescending { it.savedAtEpochMs }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }
        return emptyList()
    }

    private fun writeAllLocked(entries: List<SavedGameEntry>) {
        val parent = storageFile.parentFile
        if (parent != null && !parent.exists()) {
            parent.mkdirs()
        }
        val encoded = SavedGamesJsonCodec.encodeList(entries)
        writeAtomically(storageFile, encoded)
        try {
            writeAtomically(backupFile, encoded)
        } catch (_: Exception) {
        }
    }

    private fun writeAtomically(target: File, content: String) {
        val parent = target.parentFile ?: File(".")
        val tmp = File(parent, "${target.name}.tmp")
        tmp.writeText(content, Charsets.UTF_8)
        if (!tmp.renameTo(target)) {
            target.writeText(content, Charsets.UTF_8)
            tmp.delete()
        }
    }

    companion object {
        private val LICHESS_GAME_ID_TAG_REGEX = Regex(
            """\[GameId\s+"([A-Za-z0-9]{8,12})"]""",
            RegexOption.IGNORE_CASE
        )
        private val LICHESS_SITE_REGEX = Regex(
            """\[(?:Site|Link)\s+"https?://(?:www\.)?lichess\.org/(?:game/)?([A-Za-z0-9]{8,12})[^"]*"]""",
            RegexOption.IGNORE_CASE
        )
        private val CHESS_COM_LINK_REGEX = Regex(
            """\[(?:Link|Site)\s+"https?://(?:www\.)?chess\.com/(?:game/)?(live|daily)/(?:game/)?(\d+)[^"]*"]""",
            RegexOption.IGNORE_CASE
        )
    }
}

internal object SavedGamesJsonCodec {

    fun parseJson(json: String): Any? = Parser(json).parseValue()

    fun encodeList(entries: List<SavedGameEntry>): String {
        val sb = StringBuilder()
        sb.append('[')
        entries.forEachIndexed { idx, e ->
            if (idx > 0) sb.append(',')
            sb.append('{')
            appendStrField(sb, "id", e.id); sb.append(',')
            appendStrField(sb, "title", e.title); sb.append(',')
            appendStrField(sb, "subtitle", e.subtitle); sb.append(',')
            appendStrField(sb, "source", e.source.name); sb.append(',')
            sb.append("\"savedAtEpochMs\":").append(e.savedAtEpochMs).append(',')
            appendStrField(sb, "pgn", e.pgn); sb.append(',')
            appendStrField(sb, "initialFen", e.initialFen); sb.append(',')
            sb.append("\"isFlipped\":").append(e.isFlipped).append(',')
            sb.append("\"plyCount\":").append(e.plyCount).append(',')
            appendStrField(sb, "sideToMoveChar", e.sideToMoveChar)
            val safeWhiteAcc = e.whiteAccuracy?.takeIf { it.isFinite() }?.coerceIn(0.0, 100.0)
            if (safeWhiteAcc != null) {
                sb.append(",\"whiteAccuracy\":").append(String.format(Locale.US, "%.2f", safeWhiteAcc))
            }
            val safeBlackAcc = e.blackAccuracy?.takeIf { it.isFinite() }?.coerceIn(0.0, 100.0)
            if (safeBlackAcc != null) {
                sb.append(",\"blackAccuracy\":").append(String.format(Locale.US, "%.2f", safeBlackAcc))
            }
            if (e.reviewedDepth != null) {
                sb.append(",\"reviewedDepth\":").append(e.reviewedDepth)
            }
            if (!e.externalGameId.isNullOrBlank()) {
                sb.append(',')
                appendStrField(sb, "externalGameId", e.externalGameId)
            }
            sb.append('}')
        }
        sb.append(']')
        return sb.toString()
    }

    fun decodeList(json: String): List<SavedGameEntry> {
        val parsed = Parser(json).parseValue() as? List<*> ?: return emptyList()
        return parsed.mapNotNull { item ->
            val obj = item as? Map<*, *> ?: return@mapNotNull null
            val id = obj["id"] as? String ?: return@mapNotNull null
            val pgn = obj["pgn"] as? String ?: return@mapNotNull null
            val initialFen = (obj["initialFen"] as? String)?.ifBlank { null } ?: ChessPosition.INITIAL_FEN
            val sourceName = obj["source"] as? String
            val source = SavedGameSource.values().firstOrNull { it.name == sourceName }
                ?: SavedGameSource.PGN_IMPORT
            SavedGameEntry(
                id = id,
                title = (obj["title"] as? String)?.ifBlank { null } ?: "Saved Game",
                subtitle = (obj["subtitle"] as? String) ?: "",
                source = source,
                savedAtEpochMs = (obj["savedAtEpochMs"] as? Number)?.toLong() ?: 0L,
                pgn = pgn,
                initialFen = initialFen,
                isFlipped = obj["isFlipped"] as? Boolean ?: false,
                plyCount = (obj["plyCount"] as? Number)?.toInt() ?: 0,
                sideToMoveChar = (obj["sideToMoveChar"] as? String)?.ifBlank { null } ?: "w",
                whiteAccuracy = (obj["whiteAccuracy"] as? Number)?.toDouble()?.takeIf { it.isFinite() },
                blackAccuracy = (obj["blackAccuracy"] as? Number)?.toDouble()?.takeIf { it.isFinite() },
                reviewedDepth = (obj["reviewedDepth"] as? Number)?.toInt(),
                externalGameId = (obj["externalGameId"] as? String)?.ifBlank { null }
            )
        }
    }

    fun encodeReview(review: CachedGameReview): String {
        val sb = StringBuilder()
        sb.append('{')
        sb.append("\"depth\":").append(review.depth).append(',')
        appendStrField(sb, "engineName", review.engineName); sb.append(',')

        sb.append("\"evaluations\":[")
        review.evaluations.forEachIndexed { idx, e ->
            if (idx > 0) sb.append(',')
            sb.append('{')
            sb.append("\"ply\":").append(e.ply).append(',')
            appendStrField(sb, "san", e.san); sb.append(',')
            appendStrField(sb, "uci", e.uci); sb.append(',')
            sb.append("\"isWhiteMove\":").append(e.isWhiteMove).append(',')
            appendStrField(sb, "classification", e.classification.name); sb.append(',')
            sb.append("\"winProbBeforeMover\":").append(safeFinite(e.winProbBeforeMover, 0.5, 0.0, 1.0)).append(',')
            sb.append("\"winProbAfterMover\":").append(safeFinite(e.winProbAfterMover, 0.5, 0.0, 1.0)).append(',')
            sb.append("\"winProbLoss\":").append(safeFinite(e.winProbLoss, 0.0, 0.0, 1.0)).append(',')
            sb.append("\"evalDepth\":").append(e.evalDepth).append(',')
            sb.append("\"scoreCpWhiteAfter\":").append(e.scoreCpWhiteAfter ?: "null").append(',')
            sb.append("\"mateWhiteAfter\":").append(e.mateWhiteAfter ?: "null").append(',')
            appendNullableStrField(sb, "bestMoveUci", e.bestMoveUci); sb.append(',')
            appendNullableStrField(sb, "bestMoveSan", e.bestMoveSan); sb.append(',')
            appendStrField(sb, "explanation", e.explanation); sb.append(',')
            sb.append("\"moveAccuracy\":").append(safeFinite(e.moveAccuracy, 100.0, 0.0, 100.0)).append(',')
            appendStringListField(sb, "bestPvUci", e.bestPvUci); sb.append(',')
            appendStringListField(sb, "refutationPvUci", e.refutationPvUci)
            sb.append('}')
        }
        sb.append("],")

        sb.append("\"cpTimeline\":{")
        review.cpTimeline.entries.forEachIndexed { idx, (ply, cp) ->
            if (idx > 0) sb.append(',')
            sb.append('"').append(ply).append("\":").append(cp ?: "null")
        }
        sb.append("},")

        sb.append("\"mateTimeline\":{")
        review.mateTimeline.entries.forEachIndexed { idx, (ply, mate) ->
            if (idx > 0) sb.append(',')
            sb.append('"').append(ply).append("\":").append(mate ?: "null")
        }
        sb.append("}}")
        return sb.toString()
    }

    fun decodeReview(json: String): CachedGameReview? {
        val root = Parser(json).parseValue() as? Map<*, *> ?: return null
        val depth = (root["depth"] as? Number)?.toInt() ?: return null
        val engineName = (root["engineName"] as? String) ?: "Stockfish"
        val rawEvals = root["evaluations"] as? List<*> ?: return null
        val evals = rawEvals.mapNotNull { item ->
            val obj = item as? Map<*, *> ?: return@mapNotNull null
            val ply = (obj["ply"] as? Number)?.toInt() ?: return@mapNotNull null
            val san = obj["san"] as? String ?: return@mapNotNull null
            val uci = obj["uci"] as? String ?: return@mapNotNull null
            val isWhite = obj["isWhiteMove"] as? Boolean ?: return@mapNotNull null
            val clsName = obj["classification"] as? String ?: return@mapNotNull null
            val cls = MoveClassification.values().firstOrNull { it.name == clsName } ?: return@mapNotNull null
            MoveEvaluationResult(
                ply = ply,
                san = san,
                uci = uci,
                isWhiteMove = isWhite,
                classification = cls,
                winProbBeforeMover = (obj["winProbBeforeMover"] as? Number)?.toDouble() ?: 0.5,
                winProbAfterMover = (obj["winProbAfterMover"] as? Number)?.toDouble() ?: 0.5,
                winProbLoss = (obj["winProbLoss"] as? Number)?.toDouble() ?: 0.0,
                evalDepth = (obj["evalDepth"] as? Number)?.toInt() ?: depth,
                scoreCpWhiteAfter = (obj["scoreCpWhiteAfter"] as? Number)?.toInt(),
                mateWhiteAfter = (obj["mateWhiteAfter"] as? Number)?.toInt(),
                bestMoveUci = obj["bestMoveUci"] as? String,
                bestMoveSan = obj["bestMoveSan"] as? String,
                explanation = (obj["explanation"] as? String) ?: "",
                moveAccuracy = (obj["moveAccuracy"] as? Number)?.toDouble() ?: 100.0,
                bestPvUci = (obj["bestPvUci"] as? List<*>)?.mapNotNull { it as? String }.orEmpty(),
                refutationPvUci = (obj["refutationPvUci"] as? List<*>)?.mapNotNull { it as? String }.orEmpty()
            )
        }
        val cpMap = LinkedHashMap<Int, Int?>()
        (root["cpTimeline"] as? Map<*, *>)?.forEach { (k, v) ->
            val ply = (k as? String)?.toIntOrNull() ?: return@forEach
            cpMap[ply] = (v as? Number)?.toInt()
        }
        val mateMap = LinkedHashMap<Int, Int?>()
        (root["mateTimeline"] as? Map<*, *>)?.forEach { (k, v) ->
            val ply = (k as? String)?.toIntOrNull() ?: return@forEach
            mateMap[ply] = (v as? Number)?.toInt()
        }
        return CachedGameReview(
            depth = depth,
            engineName = engineName,
            evaluations = evals,
            cpTimeline = cpMap,
            mateTimeline = mateMap
        )
    }

    private fun safeFinite(value: Double, fallback: Double, min: Double, max: Double): Double =
        if (value.isFinite()) value.coerceIn(min, max) else fallback

    private fun appendStrField(sb: StringBuilder, key: String, value: String) {
        sb.append('"').append(escapeJson(key)).append("\":\"").append(escapeJson(value)).append('"')
    }

    private fun appendNullableStrField(sb: StringBuilder, key: String, value: String?) {
        sb.append('"').append(escapeJson(key)).append("\":")
        if (value == null) sb.append("null") else sb.append('"').append(escapeJson(value)).append('"')
    }

    private fun appendStringListField(sb: StringBuilder, key: String, values: List<String>) {
        sb.append('"').append(escapeJson(key)).append("\":[")
        values.forEachIndexed { idx, v ->
            if (idx > 0) sb.append(',')
            sb.append('"').append(escapeJson(v)).append('"')
        }
        sb.append(']')
    }

    private fun escapeJson(s: String): String {
        val sb = StringBuilder(s.length + 8)
        for (ch in s) {
            when (ch) {
                '\\' -> sb.append("\\\\")
                '"' -> sb.append("\\\"")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                else -> if (ch.code < 0x20) {
                    sb.append(String.format(Locale.US, "\\u%04x", ch.code))
                } else {
                    sb.append(ch)
                }
            }
        }
        return sb.toString()
    }

    private class Parser(private val src: String) {
        private var pos = 0

        fun parseValue(): Any? {
            skipWs()
            if (pos >= src.length) throw IllegalArgumentException("Unexpected end of JSON")
            return when (val ch = src[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't' -> consumeLiteral("true", true)
                'f' -> consumeLiteral("false", false)
                'n' -> consumeLiteral("null", null)
                '-', in '0'..'9' -> parseNumber()
                else -> throw IllegalArgumentException("Unexpected JSON char '$ch' at $pos")
            }
        }

        private fun parseObject(): Map<String, Any?> {
            pos++ // skip '{'
            val map = LinkedHashMap<String, Any?>()
            skipWs()
            if (pos < src.length && src[pos] == '}') {
                pos++
                return map
            }
            while (pos < src.length) {
                skipWs()
                if (pos >= src.length || src[pos] != '"') {
                    throw IllegalArgumentException("Expected JSON string key at $pos")
                }
                val key = parseString()
                skipWs()
                if (pos >= src.length || src[pos] != ':') {
                    throw IllegalArgumentException("Expected ':' after key at $pos")
                }
                pos++
                val value = parseValue()
                map[key] = value
                skipWs()
                if (pos < src.length && src[pos] == ',') {
                    pos++
                } else if (pos < src.length && src[pos] == '}') {
                    pos++
                    break
                } else {
                    throw IllegalArgumentException("Expected ',' or '}' at $pos")
                }
            }
            return map
        }

        private fun parseArray(): List<Any?> {
            pos++ // skip '['
            val list = ArrayList<Any?>()
            skipWs()
            if (pos < src.length && src[pos] == ']') {
                pos++
                return list
            }
            while (pos < src.length) {
                list += parseValue()
                skipWs()
                if (pos < src.length && src[pos] == ',') {
                    pos++
                } else if (pos < src.length && src[pos] == ']') {
                    pos++
                    break
                } else {
                    throw IllegalArgumentException("Expected ',' or ']' at $pos")
                }
            }
            return list
        }

        private fun parseString(): String {
            if (pos >= src.length || src[pos] != '"') {
                throw IllegalArgumentException("Expected '\"' at $pos")
            }
            pos++
            val sb = StringBuilder()
            while (pos < src.length) {
                val ch = src[pos++]
                if (ch == '"') return sb.toString()
                if (ch == '\\' && pos < src.length) {
                    when (val esc = src[pos++]) {
                        '"', '\\', '/' -> sb.append(esc)
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            if (pos + 4 <= src.length) {
                                val hex = src.substring(pos, pos + 4)
                                pos += 4
                                hex.toIntOrNull(16)?.let { sb.append(it.toChar()) }
                            }
                        }
                        else -> sb.append(esc)
                    }
                } else {
                    sb.append(ch)
                }
            }
            throw IllegalArgumentException("Unterminated JSON string")
        }

        private fun parseNumber(): Number {
            val start = pos
            while (pos < src.length && (src[pos].isDigit() || src[pos] in "-+.eE")) {
                pos++
            }
            if (pos == start) {
                throw IllegalArgumentException("Invalid JSON number at $pos")
            }
            val token = src.substring(start, pos)
            return token.toLongOrNull() ?: token.toDoubleOrNull()
                ?: throw IllegalArgumentException("Malformed number '$token'")
        }

        private fun consumeLiteral(expected: String, value: Any?): Any? {
            if (!src.startsWith(expected, pos)) {
                throw IllegalArgumentException("Expected '$expected' at $pos")
            }
            pos += expected.length
            return value
        }

        private fun skipWs() {
            while (pos < src.length && src[pos].isWhitespace()) pos++
        }
    }
}
