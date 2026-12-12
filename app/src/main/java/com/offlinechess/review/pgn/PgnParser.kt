package com.offlinechess.review.pgn

import com.offlinechess.review.chess.ChessPosition
import com.offlinechess.review.chess.PieceColor

/**
 * Full-featured PGN parser supporting Chess.com, Lichess, and standard PGN exports:
 * - Tag pairs with escaped quotes and custom [FEN]/[SetUp]
 * - Brace comments ({ [%clk ...], [%eval ...], [%cal ...] }) and semicolon comments
 * - Recursive nested variation trees (...)
 * - Numeric Annotation Glyphs ($1..$255) and inline move suffixes (!, ?, !!, ??, !?, ?!)
 * - Multi-game PGN streams and noisy Android share text wrappers
 */
object PgnParser {

    private sealed interface Token {
        data class Tag(val key: String, val value: String) : Token
        data class Comment(val rawText: String) : Token
        data class Nag(val code: Int) : Token
        data object OpenParen : Token
        data object CloseParen : Token
        data class ResultToken(val result: String) : Token
        data class Word(val text: String) : Token
    }

    private val RESULT_TOKENS = setOf("1-0", "0-1", "1/2-1/2", "*")
    private val CLK_REGEX = Regex("""\[%clk\s+([^\]]+)]""")
    private val EVAL_REGEX = Regex("""\[%eval\s+([^\]]+)]""")
    private val ANY_META_TAG_REGEX = Regex("""\[%[a-zA-Z]+\s+[^\]]*]""")
    private val PGN_TAG_HEADER_REGEX = Regex("""\[[A-Za-z][A-Za-z0-9_]*\s+"(?:\\.|[^"\\])*"]""")
    private val MOVE_NUM_PREFIX_REGEX = Regex("""^(\d+\.+)(.+)$""")
    private val PURE_MOVE_NUM_REGEX = Regex("""^\d+\.*$""")

    fun parseAll(rawInput: String): List<ParsedPgnGame> {
        val cleaned = preprocessSharedText(rawInput)
        if (cleaned.isBlank()) return emptyList()

        val tokens = tokenize(cleaned)
        if (tokens.isEmpty()) return emptyList()

        val gameSlices = splitGames(tokens)
        return gameSlices.mapNotNull { slice ->
            parseSingleGame(slice)
        }.filter { game ->
            game.mainline.isNotEmpty() || game.tags.isNotEmpty()
        }
    }

    fun parseFirst(rawInput: String): ParsedPgnGame? = parseAll(rawInput).firstOrNull()

    private fun preprocessSharedText(raw: String): String {
        val normalized = raw
            .removePrefix("\uFEFF")
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .trim()
        if (normalized.isEmpty()) return ""

        // If external share text wraps a PGN with prose/URLs before the first [Tag "..."], strip leading wrapper
        val firstTagIdx = PGN_TAG_HEADER_REGEX.find(normalized)?.range?.first ?: -1
        if (firstTagIdx > 0) {
            val beforeTag = normalized.substring(0, firstTagIdx)
            if (!beforeTag.contains("1.")) {
                return normalized.substring(firstTagIdx)
            }
        }

        // If there are no tags at all, drop leading non-PGN lines (e.g., "Check out this game: https://...")
        if (firstTagIdx < 0) {
            val lines = normalized.lines()
            val startIdx = lines.indexOfFirst { line ->
                val t = line.trim()
                t.startsWith("1.") || t.startsWith("1...") || t.startsWith("{")
            }
            if (startIdx > 0) {
                return lines.drop(startIdx).joinToString("\n")
            }
        }

        return normalized
    }

    private fun tokenize(input: String): List<Token> {
        val tokens = mutableListOf<Token>()
        var i = 0
        val len = input.length

        while (i < len) {
            val c = input[i]
            when {
                c.isWhitespace() -> i++
                c == ';' -> {
                    val end = input.indexOf('\n', i + 1).let { if (it < 0) len else it }
                    val comment = input.substring(i + 1, end).trim()
                    if (comment.isNotEmpty()) tokens += Token.Comment(comment)
                    i = end
                }
                c == '{' -> {
                    val end = findMatchingBrace(input, i)
                    val comment = input.substring(i + 1, end).trim()
                    tokens += Token.Comment(comment)
                    i = if (end < len) end + 1 else len
                }
                c == '[' -> {
                    val parsedTag = tryParseTag(input, i)
                    if (parsedTag != null) {
                        tokens += parsedTag.first
                        i = parsedTag.second
                    } else {
                        i++
                    }
                }
                c == '}' -> i++
                c == '(' -> {
                    tokens += Token.OpenParen
                    i++
                }
                c == ')' -> {
                    tokens += Token.CloseParen
                    i++
                }
                c == '$' -> {
                    var j = i + 1
                    while (j < len && input[j].isDigit()) j++
                    val code = input.substring(i + 1, j).toIntOrNull()
                    if (code != null) {
                        tokens += Token.Nag(code)
                    }
                    i = j
                }
                else -> {
                    var j = i
                    while (j < len) {
                        val ch = input[j]
                        if (ch.isWhitespace() ||
                            ch == '{' ||
                            ch == '}' ||
                            ch == '(' ||
                            ch == ')' ||
                            ch == ';' ||
                            ch == '$' ||
                            ch == '['
                        ) {
                            break
                        }
                        j++
                    }
                    val word = input.substring(i, j)
                    if (word in RESULT_TOKENS) {
                        tokens += Token.ResultToken(word)
                    } else if (word.isNotEmpty()) {
                        tokens += Token.Word(word)
                    }
                    i = j
                }
            }
        }
        return tokens
    }

    private fun findMatchingBrace(input: String, start: Int): Int {
        var i = start + 1
        while (i < input.length) {
            if (input[i] == '}') return i
            i++
        }
        return input.length
    }

    private fun tryParseTag(input: String, start: Int): Pair<Token.Tag, Int>? {
        var i = start + 1
        val len = input.length
        while (i < len && input[i].isWhitespace()) i++
        val keyStart = i
        while (i < len && !input[i].isWhitespace() && input[i] != '"' && input[i] != ']') i++
        if (i >= len || i == keyStart) return null
        val key = input.substring(keyStart, i)

        while (i < len && input[i].isWhitespace()) i++
        if (i >= len || input[i] != '"') return null
        i++ // skip opening quote

        val valueBuilder = StringBuilder()
        while (i < len) {
            val ch = input[i]
            if (ch == '\\' && i + 1 < len) {
                valueBuilder.append(input[i + 1])
                i += 2
            } else if (ch == '"') {
                i++
                break
            } else {
                valueBuilder.append(ch)
                i++
            }
        }
        while (i < len && input[i] != ']') i++
        if (i < len && input[i] == ']') i++
        return Token.Tag(key, valueBuilder.toString()) to i
    }

    private fun splitGames(tokens: List<Token>): List<List<Token>> {
        val games = mutableListOf<MutableList<Token>>()
        var current = mutableListOf<Token>()
        var seenMovetext = false

        for (tok in tokens) {
            if (tok is Token.Tag) {
                if (seenMovetext) {
                    games += current
                    current = mutableListOf()
                    seenMovetext = false
                }
                current += tok
            } else {
                if (tok !is Token.Comment) {
                    seenMovetext = true
                }
                current += tok
            }
        }
        if (current.isNotEmpty()) {
            games += current
        }
        return games
    }

    private fun parseSingleGame(tokens: List<Token>): ParsedPgnGame? {
        val tags = LinkedHashMap<String, String>()
        var idx = 0
        while (idx < tokens.size) {
            val tok = tokens[idx]
            if (tok is Token.Tag) {
                tags[tok.key] = tok.value
                idx++
            } else {
                break
            }
        }

        val initialFen = tags["FEN"]?.takeIf { it.isNotBlank() } ?: ChessPosition.INITIAL_FEN
        val startPos = try {
            ChessPosition.fromFen(initialFen)
        } catch (e: Exception) {
            return ParsedPgnGame(
                tags = tags,
                initialFen = ChessPosition.INITIAL_FEN,
                mainline = emptyList(),
                result = tags["Result"] ?: "*",
                warnings = listOf("Invalid FEN tag '${initialFen}': ${e.message}")
            )
        }

        val warnings = mutableListOf<String>()
        val resultHolder = arrayOf(tags["Result"] ?: "*")
        val cursor = intArrayOf(idx)
        val mainline = parseMoveSequence(
            tokens = tokens,
            cursor = cursor,
            startPosition = startPos,
            startPly = 0,
            stopOnCloseParen = false,
            resultHolder = resultHolder,
            warnings = warnings
        )

        return ParsedPgnGame(
            tags = tags,
            initialFen = startPos.toFen(),
            mainline = mainline,
            result = resultHolder[0],
            warnings = warnings
        )
    }

    private fun parseMoveSequence(
        tokens: List<Token>,
        cursor: IntArray,
        startPosition: ChessPosition,
        startPly: Int,
        stopOnCloseParen: Boolean,
        resultHolder: Array<String>,
        warnings: MutableList<String>
    ): List<PgnMoveNode> {
        val nodes = mutableListOf<PgnMoveNode>()
        var pos = startPosition
        var ply = startPly

        while (cursor[0] < tokens.size) {
            when (val tok = tokens[cursor[0]]) {
                is Token.CloseParen -> {
                    cursor[0]++
                    if (stopOnCloseParen) {
                        return nodes
                    }
                }
                is Token.OpenParen -> {
                    cursor[0]++
                    val lastIdx = nodes.lastIndex
                    val varStartPos = if (lastIdx >= 0) {
                        ChessPosition.fromFen(nodes[lastIdx].fenBefore)
                    } else {
                        pos
                    }
                    val varStartPly = if (lastIdx >= 0) nodes[lastIdx].ply - 1 else ply
                    val variation = parseMoveSequence(
                        tokens = tokens,
                        cursor = cursor,
                        startPosition = varStartPos,
                        startPly = varStartPly,
                        stopOnCloseParen = true,
                        resultHolder = resultHolder,
                        warnings = warnings
                    )
                    if (lastIdx >= 0 && variation.isNotEmpty()) {
                        val existing = nodes[lastIdx]
                        nodes[lastIdx] = existing.copy(variations = existing.variations + listOf(variation))
                    }
                }
                is Token.Comment -> {
                    cursor[0]++
                    if (nodes.isNotEmpty()) {
                        val last = nodes.last()
                        val meta = parseCommentMetadata(tok.rawText)
                        val mergedComment = listOfNotNull(last.comment, meta.humanComment)
                            .joinToString(" ")
                            .ifBlank { null }
                        nodes[nodes.lastIndex] = last.copy(
                            comment = mergedComment,
                            clockText = meta.clockText ?: last.clockText,
                            pgnEvalText = meta.evalText ?: last.pgnEvalText
                        )
                    }
                }
                is Token.Nag -> {
                    cursor[0]++
                    if (nodes.isNotEmpty()) {
                        val last = nodes.last()
                        nodes[nodes.lastIndex] = last.copy(nags = last.nags + tok.code)
                    }
                }
                is Token.ResultToken -> {
                    cursor[0]++
                    if (!stopOnCloseParen) {
                        resultHolder[0] = tok.result
                    }
                }
                is Token.Tag -> {
                    // Encountered unexpectedly mid-stream; stop gracefully
                    return nodes
                }
                is Token.Word -> {
                    cursor[0]++
                    val candidate = extractMoveToken(tok.text) ?: continue
                    if (candidate.sanText in RESULT_TOKENS) {
                        if (!stopOnCloseParen) resultHolder[0] = candidate.sanText
                        continue
                    }

                    val move = pos.sanToMove(candidate.sanText)
                    if (move == null) {
                        warnings += "Could not parse move '${candidate.sanText}' at ply ${ply + 1}"
                        // Skip invalid trailing tokens without crashing valid earlier moves
                        continue
                    }

                    val canonicalSan = pos.moveToSan(move)
                    val nextPos = pos.applyMove(move)
                    ply++
                    val node = PgnMoveNode(
                        ply = ply,
                        moveNumber = pos.fullMoveNumber,
                        isWhiteMove = pos.sideToMove == PieceColor.WHITE,
                        san = canonicalSan,
                        uci = move.toUci(),
                        move = move,
                        fenBefore = pos.toFen(),
                        fenAfter = nextPos.toFen(),
                        nags = candidate.inlineNags
                    )
                    nodes += node
                    pos = nextPos
                }
            }
        }
        return nodes
    }

    private data class MoveCandidate(
        val sanText: String,
        val inlineNags: List<Int>
    )

    private fun extractMoveToken(rawWord: String): MoveCandidate? {
        var text = rawWord.trim()
        if (text.isEmpty()) return null
        if (PURE_MOVE_NUM_REGEX.matches(text) || text == "...") return null

        val match = MOVE_NUM_PREFIX_REGEX.matchEntire(text)
        if (match != null) {
            text = match.groupValues[2].trimStart('.')
        }
        if (text.isEmpty() || text == "...") return null

        val nags = mutableListOf<Int>()
        when {
            text.endsWith("!!") -> {
                nags += 3
                text = text.dropLast(2)
            }
            text.endsWith("??") -> {
                nags += 4
                text = text.dropLast(2)
            }
            text.endsWith("!?") -> {
                nags += 5
                text = text.dropLast(2)
            }
            text.endsWith("?!") -> {
                nags += 6
                text = text.dropLast(2)
            }
            text.endsWith("!") -> {
                nags += 1
                text = text.dropLast(1)
            }
            text.endsWith("?") -> {
                nags += 2
                text = text.dropLast(1)
            }
        }

        if (text.isEmpty()) return null
        return MoveCandidate(text, nags)
    }

    private data class CommentMetadata(
        val humanComment: String?,
        val clockText: String?,
        val evalText: String?
    )

    private fun parseCommentMetadata(raw: String): CommentMetadata {
        val clk = CLK_REGEX.find(raw)?.groupValues?.getOrNull(1)?.trim()
        val eval = EVAL_REGEX.find(raw)?.groupValues?.getOrNull(1)?.trim()
        val cleaned = ANY_META_TAG_REGEX.replace(raw, "").trim().ifBlank { null }
        return CommentMetadata(
            humanComment = cleaned,
            clockText = clk,
            evalText = eval
        )
    }
}
