package com.offlinechess.review.pgn

import com.offlinechess.review.chess.ChessPosition
import com.offlinechess.review.chess.PieceColor
import java.io.File
import java.util.UUID

enum class SavedGameSource(val badgeLabel: String) {
    PGN_IMPORT("PGN"),
    BOARD_SCAN("SCAN"),
    ANALYSIS("BOARD")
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
    val sideToMoveChar: String = "w"
)

/**
 * Converts parsed or interactive chess games/positions (including scanned boards with custom FENs
 * and optional played analysis moves) into standard PGN text for offline persistence.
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
 * Pure-Kotlin JSON persistence layer for saved PGN imports and scanned board positions.
 * Writes atomically via a temporary file so interrupted writes never corrupt saved entries.
 */
class SavedGamesRepository(
    private val storageFile: File,
    private val maxEntries: Int = 200
) {
    private val lock = Any()

    fun loadAll(): List<SavedGameEntry> = synchronized(lock) {
        if (!storageFile.exists()) return emptyList()
        return try {
            val raw = storageFile.readText(Charsets.UTF_8)
            if (raw.isBlank()) emptyList() else SavedGamesJsonCodec.decodeList(raw)
                .sortedByDescending { it.savedAtEpochMs }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveOrUpdate(entry: SavedGameEntry): List<SavedGameEntry> = synchronized(lock) {
        val current = loadAllLocked().toMutableList()
        val existingIdx = current.indexOfFirst { it.id == entry.id }
        if (existingIdx >= 0) {
            current[existingIdx] = entry
        } else {
            current.add(0, entry)
        }
        val normalized = current
            .sortedByDescending { it.savedAtEpochMs }
            .take(maxEntries)
        writeAllLocked(normalized)
        normalized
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
        updated
    }

    fun newId(): String = UUID.randomUUID().toString()

    private fun loadAllLocked(): List<SavedGameEntry> {
        if (!storageFile.exists()) return emptyList()
        return try {
            val raw = storageFile.readText(Charsets.UTF_8)
            if (raw.isBlank()) emptyList() else SavedGamesJsonCodec.decodeList(raw)
                .sortedByDescending { it.savedAtEpochMs }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun writeAllLocked(entries: List<SavedGameEntry>) {
        val parent = storageFile.parentFile
        if (parent != null && !parent.exists()) {
            parent.mkdirs()
        }
        val encoded = SavedGamesJsonCodec.encodeList(entries)
        val tmp = File(parent ?: File("."), "${storageFile.name}.tmp")
        tmp.writeText(encoded, Charsets.UTF_8)
        if (!tmp.renameTo(storageFile)) {
            storageFile.writeText(encoded, Charsets.UTF_8)
            tmp.delete()
        }
    }
}

internal object SavedGamesJsonCodec {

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
                sideToMoveChar = (obj["sideToMoveChar"] as? String)?.ifBlank { null } ?: "w"
            )
        }
    }

    private fun appendStrField(sb: StringBuilder, key: String, value: String) {
        sb.append('"').append(escapeJson(key)).append("\":\"").append(escapeJson(value)).append('"')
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
                    sb.append(String.format("\\u%04x", ch.code))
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
            if (pos >= src.length) return null
            return when (src[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't' -> consumeLiteral("true", true)
                'f' -> consumeLiteral("false", false)
                'n' -> consumeLiteral("null", null)
                else -> parseNumber()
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
                val key = parseString()
                skipWs()
                if (pos < src.length && src[pos] == ':') pos++
                val value = parseValue()
                map[key] = value
                skipWs()
                if (pos < src.length && src[pos] == ',') {
                    pos++
                } else {
                    if (pos < src.length && src[pos] == '}') pos++
                    break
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
                } else {
                    if (pos < src.length && src[pos] == ']') pos++
                    break
                }
            }
            return list
        }

        private fun parseString(): String {
            if (pos < src.length && src[pos] == '"') pos++
            val sb = StringBuilder()
            while (pos < src.length) {
                val ch = src[pos++]
                if (ch == '"') break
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
            return sb.toString()
        }

        private fun parseNumber(): Number {
            val start = pos
            while (pos < src.length && (src[pos].isDigit() || src[pos] in "-+.eE")) {
                pos++
            }
            val token = src.substring(start, pos)
            return token.toLongOrNull() ?: token.toDoubleOrNull() ?: 0L
        }

        private fun consumeLiteral(expected: String, value: Any?): Any? {
            if (src.startsWith(expected, pos)) {
                pos += expected.length
            }
            return value
        }

        private fun skipWs() {
            while (pos < src.length && src[pos].isWhitespace()) pos++
        }
    }
}
