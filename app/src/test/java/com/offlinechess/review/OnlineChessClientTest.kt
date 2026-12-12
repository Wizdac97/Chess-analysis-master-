package com.offlinechess.review

import com.offlinechess.review.online.ConnectedAccounts
import com.offlinechess.review.online.HttpTextFetcher
import com.offlinechess.review.online.HttpTextResponse
import com.offlinechess.review.online.OnlineChessClient
import com.offlinechess.review.online.OnlineFetchResult
import com.offlinechess.review.online.OnlinePlatform
import com.offlinechess.review.online.ParsedOnlineUrl
import com.offlinechess.review.online.UrlConnectionHttpFetcher
import com.offlinechess.review.pgn.SavedGameEntry
import com.offlinechess.review.pgn.SavedGameSource
import com.offlinechess.review.pgn.SavedGamesRepository
import java.io.File
import java.net.UnknownHostException
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OnlineChessClientTest {

    @Test
    fun normalizesUsernamesFromHandlesAndProfileUrls() {
        assertEquals(
            "Hikaru",
            OnlineChessClient.normalizeUsername("https://www.chess.com/member/Hikaru", OnlinePlatform.CHESS_COM)
        )
        assertEquals(
            "magnuscarlsen",
            OnlineChessClient.normalizeUsername("@magnuscarlsen", OnlinePlatform.CHESS_COM)
        )
        assertEquals(
            "DrNykterstein",
            OnlineChessClient.normalizeUsername("https://lichess.org/@/DrNykterstein/perf/blitz", OnlinePlatform.LICHESS)
        )
        assertTrue(OnlineChessClient.isValidUsername("Wizdac_97"))
        assertFalse(OnlineChessClient.isValidUsername("bad user!"))
    }

    @Test
    fun parsesStandaloneLichessAndChessComUrlsWithoutHijackingPgns() {
        val lichessBasic = OnlineChessClient.parseStandaloneGameUrl("https://lichess.org/AbCdEf12")
        assertTrue(lichessBasic is ParsedOnlineUrl.LichessGame)
        assertEquals("AbCdEf12", (lichessBasic as ParsedOnlineUrl.LichessGame).gameId)

        val lichessPlayer12 = OnlineChessClient.parseStandaloneGameUrl("https://lichess.org/AbCdEf129988/black#42")
        assertTrue(lichessPlayer12 is ParsedOnlineUrl.LichessGame)
        assertEquals("AbCdEf12", (lichessPlayer12 as ParsedOnlineUrl.LichessGame).gameId)

        val lichessExport = OnlineChessClient.parseStandaloneGameUrl("https://lichess.org/game/export/XyZ12345")
        assertTrue(lichessExport is ParsedOnlineUrl.LichessGame)
        assertEquals("XyZ12345", (lichessExport as ParsedOnlineUrl.LichessGame).gameId)

        val lichessGamePath = OnlineChessClient.parseStandaloneGameUrl("https://lichess.org/game/L07dBpjM")
        assertTrue(lichessGamePath is ParsedOnlineUrl.LichessGame)
        assertEquals("L07dBpjM", (lichessGamePath as ParsedOnlineUrl.LichessGame).gameId)

        // Reserved non-game pages must NOT be treated as game IDs
        assertNull(OnlineChessClient.parseStandaloneGameUrl("https://lichess.org/analysis"))
        assertNull(OnlineChessClient.parseStandaloneGameUrl("https://lichess.org/training"))

        val chessComLive = OnlineChessClient.parseStandaloneGameUrl("https://www.chess.com/game/live/1234567890")
        assertTrue(chessComLive is ParsedOnlineUrl.ChessComGame)
        assertEquals("1234567890", (chessComLive as ParsedOnlineUrl.ChessComGame).gameId)
        assertEquals("live", chessComLive.gameType)

        val chessComAnalysis = OnlineChessClient.parseStandaloneGameUrl("https://www.chess.com/analysis/game/daily/555111")
        assertTrue(chessComAnalysis is ParsedOnlineUrl.ChessComGame)
        assertEquals("555111", (chessComAnalysis as ParsedOnlineUrl.ChessComGame).gameId)
        assertEquals("daily", chessComAnalysis.gameType)

        // Full PGNs containing game links must stay offline PGN imports
        val fullPgnWithLink = """
            Check out this game: https://www.chess.com/game/live/1234567890

            [Event "Live Chess"]
            [Site "Chess.com"]
            [Link "https://www.chess.com/game/live/1234567890"]
            [White "Alice"]
            [Black "Bob"]
            [Result "1-0"]

            1. e4 e5 2. Nf3 Nc6 1-0
        """.trimIndent()
        assertNull(OnlineChessClient.parseStandaloneGameUrl(fullPgnWithLink))
    }

    @Test
    fun fetchesChessComArchivesFiltersNonStandardVariantsAndSetsPerspective() {
        val decJson = """
            {
              "games": [
                {
                  "url": "https://www.chess.com/game/live/1001",
                  "pgn": "[Event \"Live Chess\"]\n[Site \"Chess.com\"]\n[White \"Wizdac97\"]\n[Black \"RivalA\"]\n[Result \"1-0\"]\n\n1. e4 e5 2. Nf3 Nc6 3. Bc4 Bc5 1-0",
                  "time_control": "600",
                  "end_time": 1733800000,
                  "time_class": "rapid",
                  "rules": "chess",
                  "white": { "rating": 1540, "username": "Wizdac97" },
                  "black": { "rating": 1510, "username": "RivalA" }
                },
                {
                  "url": "https://www.chess.com/game/live/1002",
                  "pgn": "[Event \"Live Chess960\"]\n[White \"Wizdac97\"]\n[Black \"RivalB\"]\n[Result \"1-0\"]\n\n1. e4 e5 1-0",
                  "time_control": "180",
                  "end_time": 1733850000,
                  "time_class": "blitz",
                  "rules": "chess960",
                  "white": { "rating": 1400, "username": "Wizdac97" },
                  "black": { "rating": 1420, "username": "RivalB" }
                }
              ]
            }
        """.trimIndent()

        val novJson = """
            {
              "games": [
                {
                  "url": "https://www.chess.com/game/live/999",
                  "pgn": "[Event \"Live Chess\"]\n[Site \"Chess.com\"]\n[White \"OpponentX\"]\n[Black \"Wizdac97\"]\n[Result \"0-1\"]\n\n1. d4 Nf6 2. c4 g6 3. Nc3 Bg7 0-1",
                  "time_control": "180+2",
                  "end_time": 1732500000,
                  "time_class": "blitz",
                  "rules": "chess",
                  "white": { "rating": 1495, "username": "OpponentX" },
                  "black": { "rating": 1525, "username": "Wizdac97" }
                }
              ]
            }
        """.trimIndent()

        val fakeHttp = HttpTextFetcher { url, _ ->
            when (url) {
                "https://api.chess.com/pub/player/wizdac97/games/archives" -> HttpTextResponse(
                    200,
                    """{"archives":["https://api.chess.com/pub/player/wizdac97/games/2026/11","https://api.chess.com/pub/player/wizdac97/games/2026/12"]}"""
                )
                "https://api.chess.com/pub/player/wizdac97/games/2026/12" -> HttpTextResponse(200, decJson)
                "https://api.chess.com/pub/player/wizdac97/games/2026/11" -> HttpTextResponse(200, novJson)
                else -> HttpTextResponse(404, "")
            }
        }

        val client = OnlineChessClient(http = fakeHttp)
        val result = client.fetchChessComRecentGames("Wizdac97", maxGames = 10)
        assertTrue(result is OnlineFetchResult.Success)
        val games = (result as OnlineFetchResult.Success).value

        // chess960 game must be filtered out; 2 standard chess games returned newest-first
        assertEquals(2, games.size)

        val newest = games[0]
        assertEquals("chesscom:live:1001", newest.externalId)
        assertEquals("Wizdac97 (1540) vs RivalA (1510)", newest.buildTitle())
        assertEquals("Rapid", newest.timeClass)
        assertEquals("Won", newest.userOutcomeLabel)
        assertFalse(newest.userPlayedBlack)
        assertEquals(6, newest.plyCount)
        assertEquals(1733800000_000L, newest.playedAtEpochMs)

        val older = games[1]
        assertEquals("chesscom:live:999", older.externalId)
        assertEquals("Blitz", older.timeClass)
        assertEquals("Won", older.userOutcomeLabel)
        assertTrue(older.userPlayedBlack) // Black perspective auto-flip
    }

    @Test
    fun fetchesLichessRecentGamesAndSingleGameExport() {
        val lichessStream = """
            [Event "Rated Rapid game"]
            [Site "https://lichess.org/AbCdEf12"]
            [Date "2026.12.09"]
            [UTCDate "2026.12.09"]
            [UTCTime "14:30:00"]
            [White "OtherGuy"]
            [Black "Wizdac97"]
            [Result "0-1"]
            [WhiteElo "1620"]
            [BlackElo "1655"]
            [Variant "Standard"]
            [TimeControl "600+0"]
            [ECO "B20"]
            [Opening "Sicilian Defense"]

            1. e4 { [%clk 0:10:00] } 1... c5 { [%clk 0:10:00] } 2. Nf3 d6 0-1

            [Event "Rated Chess960 game"]
            [Site "https://lichess.org/ZzYyXx99"]
            [White "Wizdac97"]
            [Black "OtherGuy"]
            [Result "1-0"]
            [Variant "Chess960"]

            1. e4 e5 1-0
        """.trimIndent()

        val fakeHttp = HttpTextFetcher { url, headers ->
            assertEquals("application/x-chess-pgn", headers["Accept"])
            when {
                url.startsWith("https://lichess.org/api/games/user/Wizdac97") -> HttpTextResponse(200, lichessStream)
                url.startsWith("https://lichess.org/game/export/AbCdEf12") -> HttpTextResponse(200, lichessStream.substringBefore("[Event \"Rated Chess960"))
                else -> HttpTextResponse(404, "")
            }
        }

        val client = OnlineChessClient(http = fakeHttp)
        val recent = client.fetchLichessRecentGames("Wizdac97", maxGames = 10)
        assertTrue(recent is OnlineFetchResult.Success)
        val games = (recent as OnlineFetchResult.Success).value
        assertEquals(1, games.size)

        val g = games.first()
        assertEquals(OnlinePlatform.LICHESS, g.platform)
        assertEquals("lichess:abcdef12", g.externalId)
        assertEquals("Rapid", g.timeClass)
        assertEquals("Sicilian Defense", g.openingName)
        assertEquals("Won", g.userOutcomeLabel)
        assertTrue(g.userPlayedBlack)
        assertEquals(4, g.plyCount)
        assertTrue(g.playedAtEpochMs > 1_700_000_000_000L)

        // Single-game URL fetch
        val parsedUrl = OnlineChessClient.parseStandaloneGameUrl("https://lichess.org/AbCdEf12/black")
        assertNotNull(parsedUrl)
        val byUrl = client.fetchGameByUrl(parsedUrl!!, ConnectedAccounts(lichessUsername = "Wizdac97"))
        assertTrue(byUrl is OnlineFetchResult.Success)
        assertEquals("lichess:abcdef12", (byUrl as OnlineFetchResult.Success).value.externalId)
        assertTrue(byUrl.value.userPlayedBlack)
    }

    @Test
    fun parsesModernLichessArenaPgnWithGamePathAndGameIdTag() {
        val arenaPgn = """
            [Event "Square Jungle 8 Arena"]
            [Site "https://lichess.org/game/L07dBpjM"]
            [Date "2026.11.25"]
            [White "Budanov_Aleksandr"]
            [Black "DrNykterstein"]
            [Result "0-1"]
            [GameId "L07dBpjM"]
            [UTCDate "2026.11.25"]
            [UTCTime "19:54:01"]
            [WhiteElo "2300"]
            [BlackElo "3195"]
            [Variant "Standard"]
            [TimeControl "180+0"]
            [ECO "A00"]
            [Opening "Polish Opening: King's Indian Variation"]

            1. b4 { [%clk 0:03:00] } 1... g6 { [%clk 0:03:00] } 2. Bb2 Nf6 0-1
        """.trimIndent()

        val client = OnlineChessClient(http = HttpTextFetcher { _, _ -> HttpTextResponse(200, arenaPgn) })
        val res = client.fetchLichessRecentGames("DrNykterstein", maxGames = 5)
        assertTrue(res is OnlineFetchResult.Success)
        val g = (res as OnlineFetchResult.Success).value.single()
        assertEquals("lichess:l07dbpjm", g.externalId)
        assertEquals("Blitz", g.timeClass)
        assertEquals("Won", g.userOutcomeLabel)
        assertTrue(g.userPlayedBlack)
    }

    @Test
    fun handlesNotFoundRateLimitAndOfflineErrorsGracefully() {
        val notFoundClient = OnlineChessClient(http = HttpTextFetcher { _, _ -> HttpTextResponse(404, "") })
        val notFound = notFoundClient.fetchChessComRecentGames("no_such_player_xyz")
        assertTrue(notFound is OnlineFetchResult.Error && notFound.isNotFound)

        val rateLimitClient = OnlineChessClient(http = HttpTextFetcher { _, _ -> HttpTextResponse(429, "") })
        val rateLimited = rateLimitClient.fetchLichessRecentGames("DrNykterstein")
        assertTrue(rateLimited is OnlineFetchResult.Error && rateLimited.isRateLimited)

        val offlineClient = OnlineChessClient(http = HttpTextFetcher { _, _ -> throw UnknownHostException("offline") })
        val offline = offlineClient.fetchChessComRecentGames("hikaru")
        assertTrue(offline is OnlineFetchResult.Error)
        assertTrue((offline as OnlineFetchResult.Error).message.contains("internet", ignoreCase = true))
    }

    @Test
    fun repositoryUpsertOnlineGamesDeduplicatesAndPreservesCachedReviews() {
        val tempDir = Files.createTempDirectory("online_upsert_test").toFile()
        try {
            val file = File(tempDir, "saved_games_v1.json")
            val repo = SavedGamesRepository(file)

            // Pre-existing reviewed game imported manually with a Lichess Site tag
            val preExisting = SavedGameEntry(
                id = "manual-1",
                title = "My Best Sicilian",
                subtitle = "Lichess • 1-0 • 4 plies",
                source = SavedGameSource.LICHESS,
                savedAtEpochMs = 10_000L,
                pgn = "[Event \"Rated Rapid game\"]\n[Site \"https://lichess.org/AbCdEf12\"]\n\n1. e4 c5 2. Nf3 d6 1-0",
                initialFen = com.offlinechess.review.chess.ChessPosition.INITIAL_FEN,
                plyCount = 4,
                whiteAccuracy = 91.4,
                blackAccuracy = 76.2,
                reviewedDepth = 14
            )
            repo.saveOrUpdate(preExisting)

            val incomingDuplicateByUrl = SavedGameEntry(
                id = repo.newId(),
                title = "OtherGuy vs Wizdac97",
                subtitle = "Rapid • Won • 1-0 • 4 plies",
                source = SavedGameSource.LICHESS,
                savedAtEpochMs = 20_000L,
                pgn = "[Event \"Rated Rapid game\"]\n[Site \"https://lichess.org/AbCdEf12\"]\n\n1. e4 c5 2. Nf3 d6 1-0",
                initialFen = com.offlinechess.review.chess.ChessPosition.INITIAL_FEN,
                plyCount = 4,
                externalGameId = "lichess:abcdef12"
            )
            val incomingNew = SavedGameEntry(
                id = repo.newId(),
                title = "Wizdac97 (1540) vs RivalA (1510)",
                subtitle = "Rapid • Won • 1-0 • 6 plies",
                source = SavedGameSource.CHESS_COM,
                savedAtEpochMs = 30_000L,
                pgn = "[Event \"Live Chess\"]\n[Link \"https://www.chess.com/game/live/1001\"]\n\n1. e4 e5 2. Nf3 Nc6 1-0",
                initialFen = com.offlinechess.review.chess.ChessPosition.INITIAL_FEN,
                plyCount = 4,
                externalGameId = "chesscom:live:1001"
            )

            val firstSync = repo.upsertOnlineGames(listOf(incomingDuplicateByUrl, incomingNew))
            assertEquals(1, firstSync.addedCount)
            assertEquals(1, firstSync.alreadySavedCount)
            assertEquals(2, firstSync.allEntries.size)

            // Existing reviewed entry kept its custom title and cached accuracy untouched
            val preserved = firstSync.allEntries.first { it.id == "manual-1" }
            assertEquals("My Best Sicilian", preserved.title)
            assertEquals(91.4, preserved.whiteAccuracy!!, 0.01)
            assertEquals(14, preserved.reviewedDepth)

            // Second sync of the same Chess.com game must skip cleanly
            val secondSync = SavedGamesRepository(file).upsertOnlineGames(listOf(incomingNew.copy(id = "different-uuid")))
            assertEquals(0, secondSync.addedCount)
            assertEquals(1, secondSync.alreadySavedCount)
            assertEquals(2, secondSync.allEntries.size)
            assertEquals("chesscom:live:1001", secondSync.allEntries.first { it.source == SavedGameSource.CHESS_COM }.externalGameId)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun rejectsUntrustedChessComArchiveUrlsAndForeignHosts() {
        assertTrue(
            OnlineChessClient.isTrustedChessComArchiveUrl(
                "https://api.chess.com/pub/player/hikaru/games/2026/12"
            )
        )
        assertFalse(OnlineChessClient.isTrustedChessComArchiveUrl("http://api.chess.com/pub/player/hikaru/games/2026/12"))
        assertFalse(OnlineChessClient.isTrustedChessComArchiveUrl("https://evil.example/pub/player/hikaru/games/2026/12"))
        assertFalse(OnlineChessClient.isTrustedChessComArchiveUrl("https://user@api.chess.com/pub/player/hikaru/games/2026/12"))
        assertFalse(OnlineChessClient.isTrustedChessComArchiveUrl("https://api.chess.com:8443/pub/player/hikaru/games/2026/12"))

        assertTrue(UrlConnectionHttpFetcher.isAllowedHttpsUrl("https://api.chess.com/pub/player/hikaru/games/archives"))
        assertTrue(UrlConnectionHttpFetcher.isAllowedHttpsUrl("https://lichess.org/api/games/user/DrNykterstein"))
        assertFalse(UrlConnectionHttpFetcher.isAllowedHttpsUrl("http://lichess.org/api/games/user/DrNykterstein"))
        assertFalse(UrlConnectionHttpFetcher.isAllowedHttpsUrl("https://evil.example/redirect"))

        val requestedUrls = mutableListOf<String>()
        val client = OnlineChessClient(
            http = HttpTextFetcher { url, _ ->
                requestedUrls += url
                when (url) {
                    "https://api.chess.com/pub/player/hikaru/games/archives" -> HttpTextResponse(
                        200,
                        """{"archives":["https://evil.example/pub/steal","https://api.chess.com/pub/player/hikaru/games/2026/12"]}"""
                    )
                    "https://api.chess.com/pub/player/hikaru/games/2026/12" -> HttpTextResponse(200, """{"games":[]}""")
                    else -> HttpTextResponse(500, "")
                }
            }
        )
        val res = client.fetchChessComRecentGames("hikaru", maxGames = 5)
        assertTrue(res is OnlineFetchResult.Success)
        assertFalse("Untrusted archive host must never be fetched", requestedUrls.any { it.contains("evil.example") })
    }

    @Test
    fun parsesChessComEndTimeWithTimezoneSuffixAccurately() {
        val plainUtc = OnlineChessClient.parsePgnUtcTimestampMs(
            mapOf("UTCDate" to "2026.12.09", "UTCTime" to "15:42:10")
        )
        val gmtZero = OnlineChessClient.parsePgnUtcTimestampMs(
            mapOf("Date" to "2026.12.09", "EndTime" to "15:42:10 GMT+0000")
        )
        val utcSuffix = OnlineChessClient.parsePgnUtcTimestampMs(
            mapOf("Date" to "2026.12.09", "EndTime" to "15:42:10 UTC")
        )
        val gmtPlusTwo = OnlineChessClient.parsePgnUtcTimestampMs(
            mapOf("Date" to "2026.12.09", "EndTime" to "17:42:10 GMT+0200")
        )

        assertNotNull(plainUtc)
        assertEquals(plainUtc, gmtZero)
        assertEquals(plainUtc, utcSuffix)
        assertEquals(plainUtc, gmtPlusTwo)
    }
}
