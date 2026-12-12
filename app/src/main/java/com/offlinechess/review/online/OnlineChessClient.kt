package com.offlinechess.review.online

import com.offlinechess.review.chess.OpeningBook
import com.offlinechess.review.pgn.ParsedPgnGame
import com.offlinechess.review.pgn.PgnParser
import com.offlinechess.review.pgn.PgnSerializer
import com.offlinechess.review.pgn.SavedGamesJsonCodec
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.URI
import java.net.URLEncoder
import java.net.UnknownHostException
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * Free public-API client for fetching played games from Chess.com and Lichess.
 * Requires no paid subscription, API key, or login — only a public username or game URL.
 */
class OnlineChessClient(
    private val http: HttpTextFetcher = UrlConnectionHttpFetcher(),
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) {

    fun fetchRecentGames(
        platform: OnlinePlatform,
        rawUsername: String,
        maxGames: Int = DEFAULT_FETCH_LIMIT
    ): OnlineFetchResult<List<OnlineFetchedGame>> = when (platform) {
        OnlinePlatform.CHESS_COM -> fetchChessComRecentGames(rawUsername, maxGames)
        OnlinePlatform.LICHESS -> fetchLichessRecentGames(rawUsername, maxGames)
    }

    fun fetchChessComRecentGames(
        rawUsername: String,
        maxGames: Int = DEFAULT_FETCH_LIMIT
    ): OnlineFetchResult<List<OnlineFetchedGame>> {
        val username = normalizeUsername(rawUsername, OnlinePlatform.CHESS_COM)
        if (!isValidUsername(username)) {
            return OnlineFetchResult.Error("Enter a valid Chess.com username (letters, numbers, _ or -).")
        }
        val limit = maxGames.coerceIn(1, MAX_FETCH_LIMIT)
        val encoded = encodePathSegment(username.lowercase(Locale.US))
        val archivesUrl = "https://api.chess.com/pub/player/$encoded/games/archives"

        val archivesResponse = safeGet(
            url = archivesUrl,
            headers = mapOf("Accept" to "application/json"),
            platformName = "Chess.com"
        ) ?: return OnlineFetchResult.Error("Could not connect to Chess.com. Check your internet connection.")

        when (archivesResponse) {
            is InternalHttpOutcome.Failure -> return archivesResponse.error
            is InternalHttpOutcome.Ok -> {
                val res = archivesResponse.response
                if (res.statusCode == 404) {
                    return OnlineFetchResult.Error(
                        message = "Chess.com player \"$username\" was not found.",
                        isNotFound = true
                    )
                }
                if (res.statusCode == 429) {
                    return OnlineFetchResult.Error(
                        message = "Chess.com rate limit reached. Wait a few seconds and try again.",
                        isRateLimited = true
                    )
                }
                if (res.statusCode !in 200..299) {
                    return OnlineFetchResult.Error("Chess.com returned HTTP ${res.statusCode}. Try again shortly.")
                }

                val archiveUrls = parseChessComArchives(res.body)
                if (archiveUrls.isEmpty()) {
                    return OnlineFetchResult.Success(emptyList())
                }

                val collected = mutableListOf<OnlineFetchedGame>()
                val recentArchives = archiveUrls.asReversed().take(MAX_CHESS_COM_MONTHS)
                for (monthUrl in recentArchives) {
                    if (collected.size >= limit) break
                    val monthOutcome = safeGet(
                        url = monthUrl,
                        headers = mapOf("Accept" to "application/json"),
                        platformName = "Chess.com"
                    ) ?: continue
                    if (monthOutcome is InternalHttpOutcome.Failure) {
                        if (collected.isEmpty()) return monthOutcome.error
                        break
                    }
                    val monthRes = (monthOutcome as InternalHttpOutcome.Ok).response
                    if (monthRes.statusCode == 429) {
                        if (collected.isEmpty()) {
                            return OnlineFetchResult.Error(
                                message = "Chess.com rate limit reached. Wait a few seconds and try again.",
                                isRateLimited = true
                            )
                        }
                        break
                    }
                    if (monthRes.statusCode !in 200..299) continue

                    val monthGames = parseChessComMonthGames(
                        jsonBody = monthRes.body,
                        requestedUsername = username
                    )
                    collected.addAll(monthGames)
                }

                val sortedUnique = collected
                    .distinctBy { it.externalId }
                    .sortedByDescending { it.playedAtEpochMs }
                    .take(limit)
                return OnlineFetchResult.Success(sortedUnique)
            }
        }
    }

    fun fetchLichessRecentGames(
        rawUsername: String,
        maxGames: Int = DEFAULT_FETCH_LIMIT
    ): OnlineFetchResult<List<OnlineFetchedGame>> {
        val username = normalizeUsername(rawUsername, OnlinePlatform.LICHESS)
        if (!isValidUsername(username)) {
            return OnlineFetchResult.Error("Enter a valid Lichess username (letters, numbers, _ or -).")
        }
        val limit = maxGames.coerceIn(1, MAX_FETCH_LIMIT)
        val encoded = encodePathSegment(username)
        val url = "https://lichess.org/api/games/user/$encoded" +
            "?max=$limit&clocks=true&opening=true&evals=false" +
            "&perfType=ultraBullet,bullet,blitz,rapid,classical,correspondence"

        val outcome = safeGet(
            url = url,
            headers = mapOf("Accept" to "application/x-chess-pgn"),
            platformName = "Lichess"
        ) ?: return OnlineFetchResult.Error("Could not connect to Lichess. Check your internet connection.")

        when (outcome) {
            is InternalHttpOutcome.Failure -> return outcome.error
            is InternalHttpOutcome.Ok -> {
                val res = outcome.response
                if (res.statusCode == 404) {
                    return OnlineFetchResult.Error(
                        message = "Lichess player \"$username\" was not found.",
                        isNotFound = true
                    )
                }
                if (res.statusCode == 429) {
                    return OnlineFetchResult.Error(
                        message = "Lichess rate limit reached. Wait a moment and try again.",
                        isRateLimited = true
                    )
                }
                if (res.statusCode !in 200..299) {
                    return OnlineFetchResult.Error("Lichess returned HTTP ${res.statusCode}. Try again shortly.")
                }

                if (res.body.isBlank()) {
                    return OnlineFetchResult.Success(emptyList())
                }

                val parsedGames = PgnParser.parseAll(res.body)
                val now = clockMs()
                val fetched = parsedGames.mapIndexedNotNull { idx, game ->
                    toLichessFetchedGame(
                        game = game,
                        requestedUsername = username,
                        fallbackEpochMs = now - idx * 1000L
                    )
                }
                    .distinctBy { it.externalId }
                    .sortedByDescending { it.playedAtEpochMs }
                    .take(limit)

                return OnlineFetchResult.Success(fetched)
            }
        }
    }

    fun fetchGameByUrl(
        parsedUrl: ParsedOnlineUrl,
        connectedAccounts: ConnectedAccounts = ConnectedAccounts()
    ): OnlineFetchResult<OnlineFetchedGame> = when (parsedUrl) {
        is ParsedOnlineUrl.LichessGame -> fetchLichessGameById(
            gameId = parsedUrl.gameId,
            connectedLichessUsername = connectedAccounts.lichessUsername
        )
        is ParsedOnlineUrl.ChessComGame -> fetchChessComGameById(
            gameId = parsedUrl.gameId,
            gameType = parsedUrl.gameType,
            connectedChessComUsername = connectedAccounts.chessComUsername
        )
    }

    fun fetchLichessGameById(
        gameId: String,
        connectedLichessUsername: String = ""
    ): OnlineFetchResult<OnlineFetchedGame> {
        val cleanId = gameId.trim().take(8)
        if (!LICHESS_ID_REGEX.matches(cleanId)) {
            return OnlineFetchResult.Error("Invalid Lichess game ID.")
        }
        val url = "https://lichess.org/game/export/$cleanId?clocks=true&opening=true&evals=false"
        val outcome = safeGet(
            url = url,
            headers = mapOf("Accept" to "application/x-chess-pgn"),
            platformName = "Lichess"
        ) ?: return OnlineFetchResult.Error("Could not connect to Lichess. Check your internet connection.")

        return when (outcome) {
            is InternalHttpOutcome.Failure -> outcome.error
            is InternalHttpOutcome.Ok -> {
                val res = outcome.response
                if (res.statusCode == 404) {
                    OnlineFetchResult.Error("Lichess game \"$cleanId\" was not found.", isNotFound = true)
                } else if (res.statusCode == 429) {
                    OnlineFetchResult.Error("Lichess rate limit reached. Try again shortly.", isRateLimited = true)
                } else if (res.statusCode !in 200..299) {
                    OnlineFetchResult.Error("Lichess returned HTTP ${res.statusCode}.")
                } else {
                    val parsed = PgnParser.parseFirst(res.body)
                    val fetched = parsed?.let {
                        toLichessFetchedGame(
                            game = it,
                            requestedUsername = connectedLichessUsername,
                            fallbackEpochMs = clockMs(),
                            overrideGameId = cleanId
                        )
                    }
                    if (fetched != null) {
                        OnlineFetchResult.Success(fetched)
                    } else {
                        OnlineFetchResult.Error("Could not parse standard chess moves from Lichess game $cleanId.")
                    }
                }
            }
        }
    }

    fun fetchChessComGameById(
        gameId: String,
        gameType: String,
        connectedChessComUsername: String
    ): OnlineFetchResult<OnlineFetchedGame> {
        val cleanUser = normalizeUsername(connectedChessComUsername, OnlinePlatform.CHESS_COM)
        if (!isValidUsername(cleanUser)) {
            return OnlineFetchResult.Error(
                "Connect your Chess.com username in \"Chess.com & Lichess Games\" to load games automatically, or paste/share the PGN text directly."
            )
        }
        val encoded = encodePathSegment(cleanUser.lowercase(Locale.US))
        val archivesOutcome = safeGet(
            url = "https://api.chess.com/pub/player/$encoded/games/archives",
            headers = mapOf("Accept" to "application/json"),
            platformName = "Chess.com"
        ) ?: return OnlineFetchResult.Error("Could not connect to Chess.com. Check your internet connection.")

        if (archivesOutcome is InternalHttpOutcome.Failure) return archivesOutcome.error
        val archivesRes = (archivesOutcome as InternalHttpOutcome.Ok).response
        if (archivesRes.statusCode !in 200..299) {
            return OnlineFetchResult.Error("Could not search Chess.com archives for \"$cleanUser\" (HTTP ${archivesRes.statusCode}).")
        }

        val targetExternalId = "chesscom:${gameType.lowercase(Locale.US)}:$gameId"
        val archives = parseChessComArchives(archivesRes.body).asReversed().take(MAX_CHESS_COM_LOOKUP_MONTHS)
        for (monthUrl in archives) {
            val monthOutcome = safeGet(
                url = monthUrl,
                headers = mapOf("Accept" to "application/json"),
                platformName = "Chess.com"
            ) ?: continue
            if (monthOutcome is InternalHttpOutcome.Ok && monthOutcome.response.statusCode in 200..299) {
                val monthGames = parseChessComMonthGames(monthOutcome.response.body, cleanUser)
                val match = monthGames.firstOrNull { game ->
                    game.externalId.equals(targetExternalId, ignoreCase = true) ||
                        game.gameUrl?.endsWith("/$gameId") == true
                }
                if (match != null) {
                    return OnlineFetchResult.Success(match)
                }
            }
        }
        return OnlineFetchResult.Error(
            "Game #$gameId was not found in $cleanUser's recent Chess.com archives. Paste the game's PGN directly instead.",
            isNotFound = true
        )
    }

    private fun parseChessComArchives(jsonBody: String): List<String> {
        val root = try {
            SavedGamesJsonCodec.parseJson(jsonBody) as? Map<*, *>
        } catch (_: Exception) {
            null
        } ?: return emptyList()
        val list = root["archives"] as? List<*> ?: return emptyList()
        return list.mapNotNull { item ->
            (item as? String)?.trim()?.takeIf { isTrustedChessComArchiveUrl(it) }
        }
    }

    private fun parseChessComMonthGames(
        jsonBody: String,
        requestedUsername: String
    ): List<OnlineFetchedGame> {
        val root = try {
            SavedGamesJsonCodec.parseJson(jsonBody) as? Map<*, *>
        } catch (_: Exception) {
            null
        } ?: return emptyList()
        val gamesList = root["games"] as? List<*> ?: return emptyList()
        val now = clockMs()
        val out = mutableListOf<OnlineFetchedGame>()

        for (item in gamesList) {
            val obj = item as? Map<*, *> ?: continue
            val rules = (obj["rules"] as? String)?.lowercase(Locale.US)
            if (rules != null && rules != "chess") continue

            val rawPgn = (obj["pgn"] as? String)?.trim()
            if (rawPgn.isNullOrBlank()) continue

            val parsed = PgnParser.parseFirst(rawPgn) ?: continue
            if (parsed.mainline.isEmpty()) continue

            val gameUrl = (obj["url"] as? String)?.trim()?.ifBlank { null }
                ?: parsed.tags["Link"]?.trim()?.ifBlank { null }
            val endTimeSec = (obj["end_time"] as? Number)?.toLong()
            val playedAtMs = when {
                endTimeSec != null && endTimeSec > 0L -> endTimeSec * 1000L
                else -> parsePgnUtcTimestampMs(parsed.tags) ?: now
            }

            val whiteObj = obj["white"] as? Map<*, *>
            val blackObj = obj["black"] as? Map<*, *>
            val whiteName = (whiteObj?.get("username") as? String)?.ifBlank { null } ?: parsed.white
            val blackName = (blackObj?.get("username") as? String)?.ifBlank { null } ?: parsed.black
            val whiteRating = (whiteObj?.get("rating") as? Number)?.toInt()?.toString() ?: parsed.whiteElo
            val blackRating = (blackObj?.get("rating") as? Number)?.toInt()?.toString() ?: parsed.blackElo
            val timeClass = formatTimeClass(obj["time_class"] as? String)
            val timeControl = (obj["time_control"] as? String)?.ifBlank { null } ?: parsed.tags["TimeControl"]

            val opening = OpeningBook.findOpening(parsed.mainline.map { it.san }, parsed.initialFen)?.name
                ?: parsed.opening
                ?: extractChessComOpeningFromEcoUrl(parsed.tags["ECOUrl"])

            val externalId = canonicalChessComExternalId(gameUrl, rawPgn)
            val userPlayedBlack = requestedUsername.isNotBlank() &&
                blackName.equals(requestedUsername, ignoreCase = true)
            val userPlayedWhite = requestedUsername.isNotBlank() &&
                whiteName.equals(requestedUsername, ignoreCase = true)
            val outcomeLabel = computeUserOutcomeLabel(
                result = parsed.result,
                userPlayedWhite = userPlayedWhite,
                userPlayedBlack = userPlayedBlack
            )

            out += OnlineFetchedGame(
                platform = OnlinePlatform.CHESS_COM,
                externalId = externalId,
                gameUrl = gameUrl,
                pgn = rawPgn,
                initialFen = parsed.initialFen,
                white = whiteName,
                black = blackName,
                whiteElo = whiteRating,
                blackElo = blackRating,
                result = parsed.result,
                timeClass = timeClass,
                timeControl = timeControl,
                openingName = opening,
                playedAtEpochMs = playedAtMs,
                plyCount = parsed.mainline.size,
                userPlayedBlack = userPlayedBlack,
                userOutcomeLabel = outcomeLabel
            )
        }

        return out.sortedByDescending { it.playedAtEpochMs }
    }

    private fun toLichessFetchedGame(
        game: ParsedPgnGame,
        requestedUsername: String,
        fallbackEpochMs: Long,
        overrideGameId: String? = null
    ): OnlineFetchedGame? {
        val variant = game.tags["Variant"]?.trim()
        if (!variant.isNullOrBlank() && !variant.equals("Standard", ignoreCase = true)) {
            return null
        }
        if (game.mainline.isEmpty()) return null

        val siteTag = game.tags["Site"]?.trim()
        val gameIdTag = game.tags["GameId"]?.trim()?.takeIf { LICHESS_ID_REGEX.matches(it.take(8)) }?.take(8)
        val extractedId = overrideGameId
            ?: gameIdTag
            ?: siteTag?.let { LICHESS_SITE_URL_REGEX.find(it)?.groupValues?.getOrNull(1)?.take(8) }
        val gameUrl = when {
            !siteTag.isNullOrBlank() && siteTag.startsWith("http") -> siteTag
            extractedId != null -> "https://lichess.org/$extractedId"
            else -> null
        }
        val externalId = if (extractedId != null) {
            "lichess:${extractedId.lowercase(Locale.US)}"
        } else {
            "lichess:pgn:${game.white}_${game.black}_${game.tags["UTCDate"]}_${game.tags["UTCTime"]}_${game.mainline.size}"
                .lowercase(Locale.US)
        }

        val playedAtMs = parsePgnUtcTimestampMs(game.tags) ?: fallbackEpochMs
        val timeClass = inferLichessTimeClass(game.event, game.tags["TimeControl"])
        val opening = game.opening
            ?: OpeningBook.findOpening(game.mainline.map { it.san }, game.initialFen)?.name

        val userPlayedBlack = requestedUsername.isNotBlank() &&
            game.black.equals(requestedUsername, ignoreCase = true)
        val userPlayedWhite = requestedUsername.isNotBlank() &&
            game.white.equals(requestedUsername, ignoreCase = true)
        val outcomeLabel = computeUserOutcomeLabel(
            result = game.result,
            userPlayedWhite = userPlayedWhite,
            userPlayedBlack = userPlayedBlack
        )

        val serializedPgn = PgnSerializer.serialize(
            tags = game.tags,
            initialFen = game.initialFen,
            moves = game.mainline,
            result = game.result
        )

        return OnlineFetchedGame(
            platform = OnlinePlatform.LICHESS,
            externalId = externalId,
            gameUrl = gameUrl,
            pgn = serializedPgn,
            initialFen = game.initialFen,
            white = game.white,
            black = game.black,
            whiteElo = game.whiteElo,
            blackElo = game.blackElo,
            result = game.result,
            timeClass = timeClass,
            timeControl = game.tags["TimeControl"],
            openingName = opening,
            playedAtEpochMs = playedAtMs,
            plyCount = game.mainline.size,
            userPlayedBlack = userPlayedBlack,
            userOutcomeLabel = outcomeLabel
        )
    }

    private sealed class InternalHttpOutcome {
        data class Ok(val response: HttpTextResponse) : InternalHttpOutcome()
        data class Failure(val error: OnlineFetchResult.Error) : InternalHttpOutcome()
    }

    private fun safeGet(
        url: String,
        headers: Map<String, String>,
        platformName: String
    ): InternalHttpOutcome? = try {
        InternalHttpOutcome.Ok(http.get(url, headers))
    } catch (_: UnknownHostException) {
        InternalHttpOutcome.Failure(
            OnlineFetchResult.Error("No internet connection. Connect to Wi-Fi or mobile data to sync $platformName.")
        )
    } catch (_: SocketTimeoutException) {
        InternalHttpOutcome.Failure(
            OnlineFetchResult.Error("$platformName timed out. Please try again.")
        )
    } catch (e: IOException) {
        InternalHttpOutcome.Failure(
            OnlineFetchResult.Error("Network error while contacting $platformName: ${e.message ?: "connection failed"}")
        )
    } catch (_: Exception) {
        null
    }

    companion object {
        const val DEFAULT_FETCH_LIMIT = 20
        const val MAX_FETCH_LIMIT = 50
        private const val MAX_CHESS_COM_MONTHS = 4
        private const val MAX_CHESS_COM_LOOKUP_MONTHS = 6

        private val VALID_USERNAME_REGEX = Regex("""^[A-Za-z0-9][A-Za-z0-9_-]{1,39}$""")
        private val LICHESS_ID_REGEX = Regex("""^[A-Za-z0-9]{8}$""")

        private val CHESS_COM_PROFILE_REGEX = Regex(
            """https?://(?:www\.)?chess\.com/(?:member|players)/([A-Za-z0-9_-]+)""",
            RegexOption.IGNORE_CASE
        )
        private val LICHESS_PROFILE_REGEX = Regex(
            """https?://(?:www\.)?lichess\.org/@/([A-Za-z0-9_-]+)""",
            RegexOption.IGNORE_CASE
        )
        private val CHESS_COM_GAME_URL_REGEX = Regex(
            """https?://(?:www\.)?chess\.com/(?:analysis/)?(?:game/)?(live|daily)/(?:game/)?(\d+)""",
            RegexOption.IGNORE_CASE
        )
        private val LICHESS_EXPORT_URL_REGEX = Regex(
            """https?://(?:www\.)?lichess\.org/game/(?:export/)?([A-Za-z0-9]{8,12})""",
            RegexOption.IGNORE_CASE
        )
        private val LICHESS_SITE_URL_REGEX = Regex(
            """https?://(?:www\.)?lichess\.org/(?:game/)?([A-Za-z0-9]{8,12})(?:[/?#]|$)""",
            RegexOption.IGNORE_CASE
        )

        private val LICHESS_RESERVED_PATHS = setOf(
            "analysis", "training", "practice", "streamer", "trophies", "timeline",
            "settings", "accounts", "password", "register", "coaches", "broadcast",
            "tournament", "puzzles", "players", "studies", "contact", "features"
        )

        fun normalizeUsername(rawInput: String, platform: OnlinePlatform): String {
            val trimmed = rawInput.trim()
            if (trimmed.isEmpty()) return ""
            when (platform) {
                OnlinePlatform.CHESS_COM -> {
                    CHESS_COM_PROFILE_REGEX.find(trimmed)?.groupValues?.getOrNull(1)?.let { return it.trim() }
                }
                OnlinePlatform.LICHESS -> {
                    LICHESS_PROFILE_REGEX.find(trimmed)?.groupValues?.getOrNull(1)?.let { return it.trim() }
                }
            }
            return trimmed.removePrefix("@").trim()
        }

        fun isValidUsername(username: String): Boolean =
            VALID_USERNAME_REGEX.matches(username.trim())

        /**
         * Detects a standalone Lichess or Chess.com game URL (e.g. pasted or shared directly
         * from the mobile app). Returns null if [rawInput] already contains a PGN body so
         * normal PGN imports with embedded `[Link]`/`[Site]` tags always parse offline.
         */
        fun parseStandaloneGameUrl(rawInput: String): ParsedOnlineUrl? {
            val trimmed = rawInput.trim()
            if (trimmed.isEmpty()) return null
            if (trimmed.contains("[Event ") || trimmed.contains("[White ") || trimmed.contains("[FEN ")) {
                return null
            }
            // If movetext like "1. e4" is present alongside a link, let PgnParser handle the PGN offline
            if (Regex("""(?m)^\s*1\.\s*[A-Za-z]""").containsMatchIn(trimmed)) {
                return null
            }

            LICHESS_EXPORT_URL_REGEX.find(trimmed)?.let { m ->
                val id = m.groupValues[1].take(8)
                return ParsedOnlineUrl.LichessGame(gameId = id, rawUrl = m.value)
            }
            LICHESS_SITE_URL_REGEX.find(trimmed)?.let { m ->
                val rawSegment = m.groupValues[1]
                if ((rawSegment.length == 8 || rawSegment.length == 12) &&
                    rawSegment.lowercase(Locale.US) !in LICHESS_RESERVED_PATHS
                ) {
                    return ParsedOnlineUrl.LichessGame(gameId = rawSegment.take(8), rawUrl = m.value)
                }
            }
            CHESS_COM_GAME_URL_REGEX.find(trimmed)?.let { m ->
                val type = m.groupValues[1].lowercase(Locale.US)
                val id = m.groupValues[2]
                return ParsedOnlineUrl.ChessComGame(gameId = id, gameType = type, rawUrl = m.value)
            }
            return null
        }

        internal fun canonicalChessComExternalId(gameUrl: String?, fallbackPgn: String): String {
            if (!gameUrl.isNullOrBlank()) {
                CHESS_COM_GAME_URL_REGEX.find(gameUrl)?.let { m ->
                    val type = m.groupValues[1].lowercase(Locale.US)
                    val id = m.groupValues[2]
                    return "chesscom:$type:$id"
                }
                return "chesscom:${gameUrl.trim().lowercase(Locale.US)}"
            }
            return "chesscom:hash:${fallbackPgn.hashCode()}"
        }

        internal fun computeUserOutcomeLabel(
            result: String,
            userPlayedWhite: Boolean,
            userPlayedBlack: Boolean
        ): String? {
            if (!userPlayedWhite && !userPlayedBlack) return null
            return when (result.trim()) {
                "1-0" -> if (userPlayedWhite) "Won" else "Lost"
                "0-1" -> if (userPlayedBlack) "Won" else "Lost"
                "1/2-1/2" -> "Draw"
                else -> null
            }
        }

        internal fun formatTimeClass(raw: String?): String? {
            val clean = raw?.trim()?.lowercase(Locale.US)?.ifBlank { null } ?: return null
            return when (clean) {
                "ultrabullet" -> "UltraBullet"
                "bullet" -> "Bullet"
                "blitz" -> "Blitz"
                "rapid" -> "Rapid"
                "classical" -> "Classical"
                "daily", "correspondence" -> "Daily"
                else -> clean.replaceFirstChar { it.uppercaseChar() }
            }
        }

        internal fun inferLichessTimeClass(event: String, timeControl: String?): String? {
            val lower = event.lowercase(Locale.US)
            return when {
                "ultrabullet" in lower -> "UltraBullet"
                "bullet" in lower -> "Bullet"
                "blitz" in lower -> "Blitz"
                "rapid" in lower -> "Rapid"
                "classical" in lower -> "Classical"
                "correspondence" in lower -> "Daily"
                !timeControl.isNullOrBlank() && timeControl != "-" -> {
                    val baseSec = timeControl.substringBefore('+').toIntOrNull()
                    when {
                        baseSec == null -> null
                        baseSec < 180 -> "Bullet"
                        baseSec < 480 -> "Blitz"
                        baseSec < 1500 -> "Rapid"
                        else -> "Classical"
                    }
                }
                else -> null
            }
        }

        internal fun extractChessComOpeningFromEcoUrl(ecoUrl: String?): String? {
            if (ecoUrl.isNullOrBlank()) return null
            val slug = ecoUrl.trimEnd('/').substringAfterLast('/').ifBlank { return null }
            val cleaned = slug
                .replace('-', ' ')
                .replace(Regex("""\s+\d+\..*$"""), "")
                .trim()
            if (cleaned.isEmpty()) return null
            if (cleaned.length <= 48) return cleaned
            val cut = cleaned.lastIndexOf(' ', 47)
            return if (cut >= 16) cleaned.substring(0, cut).trim() else cleaned.take(48).trim()
        }

        private val PGN_TIME_REGEX = Regex("""\b(\d{1,2}:\d{2}:\d{2})\b""")
        private val GMT_OFFSET_REGEX = Regex("""(?:GMT|UTC)([+-])(\d{2}):?(\d{2})""", RegexOption.IGNORE_CASE)

        internal fun isTrustedChessComArchiveUrl(rawUrl: String): Boolean {
            val uri = try {
                URI(rawUrl.trim())
            } catch (_: Exception) {
                return false
            }
            val scheme = uri.scheme?.lowercase(Locale.US) ?: return false
            val host = uri.host?.lowercase(Locale.US) ?: return false
            if (scheme != "https") return false
            if (!uri.userInfo.isNullOrEmpty()) return false
            if (uri.port != -1 && uri.port != 443) return false
            if (host != "api.chess.com") return false
            return uri.path.orEmpty().startsWith("/pub/")
        }

        internal fun parsePgnUtcTimestampMs(tags: Map<String, String>): Long? {
            val dateStr = tags["UTCDate"]?.trim()?.takeIf { it.isNotBlank() && !it.contains('?') }
                ?: tags["Date"]?.trim()?.takeIf { it.isNotBlank() && !it.contains('?') }
                ?: return null
            val rawTime = tags["UTCTime"]?.trim()?.takeIf { it.isNotBlank() && !it.contains('?') }
                ?: tags["EndTime"]?.trim()?.takeIf { it.isNotBlank() && !it.contains('?') }
            val extractedTime = rawTime?.let { PGN_TIME_REGEX.find(it)?.groupValues?.getOrNull(1) } ?: "00:00:00"
            val offsetMs = rawTime?.let { time ->
                GMT_OFFSET_REGEX.find(time)?.let { match ->
                    val sign = if (match.groupValues[1] == "-") -1L else 1L
                    val hours = match.groupValues[2].toLongOrNull() ?: 0L
                    val mins = match.groupValues[3].toLongOrNull() ?: 0L
                    sign * (hours * 3_600_000L + mins * 60_000L)
                }
            } ?: 0L

            return try {
                val fmt = SimpleDateFormat("yyyy.MM.dd H:mm:ss", Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                    isLenient = false
                }
                fmt.parse("$dateStr $extractedTime")?.time?.minus(offsetMs)
            } catch (_: Exception) {
                try {
                    val fmt = SimpleDateFormat("yyyy.MM.dd", Locale.US).apply {
                        timeZone = TimeZone.getTimeZone("UTC")
                        isLenient = false
                    }
                    fmt.parse(dateStr)?.time
                } catch (_: Exception) {
                    null
                }
            }
        }

        private fun encodePathSegment(segment: String): String =
            URLEncoder.encode(segment, Charsets.UTF_8.name()).replace("+", "%20")
    }
}
