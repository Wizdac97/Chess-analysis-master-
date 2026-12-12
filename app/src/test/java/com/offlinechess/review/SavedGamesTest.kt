package com.offlinechess.review

import com.offlinechess.review.chess.ChessPosition
import com.offlinechess.review.pgn.PgnParser
import com.offlinechess.review.pgn.PgnSerializer
import com.offlinechess.review.pgn.SavedGameEntry
import com.offlinechess.review.pgn.SavedGameSource
import com.offlinechess.review.pgn.SavedGamesRepository
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SavedGamesTest {

    @Test
    fun serializeAndReparseStandardPgnGamePreservesTagsMovesAndComments() {
        val samplePgn = """
            [Event "Test \"Quotes\" Match"]
            [Site "Offline\\Local"]
            [Date "2026.12.07"]
            [White "Alice"]
            [Black "Bob"]
            [Result "1-0"]
            [ECO "C50"]

            1. e4 { [%clk 0:09:58] sharp opening } 1... e5 2. Nf3 Nc6 (2... Nf6 3. Nxe5) 3. Bc4 1-0
        """.trimIndent()

        val parsed = PgnParser.parseFirst(samplePgn)
        assertNotNull(parsed)
        parsed!!

        val exported = PgnSerializer.serialize(
            tags = parsed.tags,
            initialFen = parsed.initialFen,
            moves = parsed.mainline,
            result = parsed.result
        )
        val reparsed = PgnParser.parseFirst(exported)
        assertNotNull(reparsed)
        reparsed!!

        assertEquals("Alice", reparsed.white)
        assertEquals("Bob", reparsed.black)
        assertEquals("Test \"Quotes\" Match", reparsed.event)
        assertEquals("Offline\\Local", reparsed.site)
        assertEquals("1-0", reparsed.result)
        assertEquals(parsed.mainline.map { it.san }, reparsed.mainline.map { it.san })
        assertEquals("0:09:58", reparsed.mainline[0].clockText)
        assertEquals("sharp opening", reparsed.mainline[0].comment)
        assertEquals(1, reparsed.mainline[3].variations.size)
        assertEquals(listOf("Nf6", "Nxe5"), reparsed.mainline[3].variations[0].map { it.san })
    }

    @Test
    fun serializeCustomFenBoardScanZeroMovesAndBlackFirstFollowUpsRoundTrip() {
        val customFen = "6QN/Bk6/2pb4/1p1p4/4b2p/PBP5/1P3P2/R1K5 b - - 4 32"
        val zeroMovePgn = PgnSerializer.serialize(
            tags = mapOf("Event" to "Scanned Board"),
            initialFen = customFen,
            moves = emptyList(),
            result = "*"
        )
        val reparsedEmpty = PgnParser.parseFirst(zeroMovePgn)
        assertNotNull(reparsedEmpty)
        reparsedEmpty!!
        assertEquals(customFen, reparsedEmpty.initialFen)
        assertTrue(reparsedEmpty.mainline.isEmpty())

        // Simulate user analyzing Black + White moves from that custom scanned position
        val withMovesPgn = PgnSerializer.serialize(
            tags = mapOf("Event" to "Scanned Study"),
            initialFen = customFen,
            moves = PgnParser.parseFirst(
                """
                [SetUp "1"]
                [FEN "$customFen"]
                
                32... Kc7 33. Qg7+ Kd8 *
                """.trimIndent()
            )!!.mainline,
            result = "*"
        )
        val reparsedWithMoves = PgnParser.parseFirst(withMovesPgn)
        assertNotNull(reparsedWithMoves)
        reparsedWithMoves!!
        assertEquals(customFen, reparsedWithMoves.initialFen)
        assertEquals(listOf("Kc7", "Qg7+", "Kd8"), reparsedWithMoves.mainline.map { it.san })
        assertFalse(reparsedWithMoves.mainline[0].isWhiteMove)
        assertEquals(32, reparsedWithMoves.mainline[0].moveNumber)
    }

    @Test
    fun repositoryPersistsUpdatesRenamesAndDeletesPgnAndBoardScanEntries() {
        val tempDir = Files.createTempDirectory("saved_games_test").toFile()
        try {
            val file = File(tempDir, "saved_games_v1.json")
            val repo = SavedGamesRepository(file)
            assertTrue(repo.loadAll().isEmpty())

            val pgnEntry = SavedGameEntry(
                id = repo.newId(),
                title = "Opera Game",
                subtitle = "Paul Morphy vs Duke Karl • 1-0 • 33 plies",
                source = SavedGameSource.PGN_IMPORT,
                savedAtEpochMs = 1_000L,
                pgn = "[Event \"Paris\"]\n\n1. e4 e5 1-0",
                initialFen = ChessPosition.INITIAL_FEN,
                isFlipped = false,
                plyCount = 2,
                sideToMoveChar = "w"
            )
            val scanFen = "5r1k/ppb3pp/2p3q1/3p1r2/1P1PpPP1/P3P3/2PN2K1/R2Q1R2 b - - 0 1"
            val scanEntry = SavedGameEntry(
                id = repo.newId(),
                title = "YouTube Wood Board",
                subtitle = "Scanned position • Black to move • 23 pcs",
                source = SavedGameSource.BOARD_SCAN,
                savedAtEpochMs = 2_000L,
                pgn = PgnSerializer.serialize(mapOf("Event" to "YouTube Wood Board"), scanFen, emptyList(), "*"),
                initialFen = scanFen,
                isFlipped = true,
                plyCount = 0,
                sideToMoveChar = "b"
            )

            repo.saveOrUpdate(pgnEntry)
            repo.saveOrUpdate(scanEntry)

            // Re-open fresh repository instance pointing at same file to verify persistence
            val reloadedRepo = SavedGamesRepository(file)
            val loaded = reloadedRepo.loadAll()
            assertEquals(2, loaded.size)
            assertEquals(scanEntry.id, loaded[0].id)
            assertEquals(SavedGameSource.BOARD_SCAN, loaded[0].source)
            assertTrue(loaded[0].isFlipped)
            assertEquals(scanFen, loaded[0].initialFen)
            assertEquals(pgnEntry.id, loaded[1].id)
            assertEquals(SavedGameSource.PGN_IMPORT, loaded[1].source)

            // Rename and verify
            reloadedRepo.rename(scanEntry.id, "Streamer Endgame \"Study\"\nFixed")
            val afterRename = SavedGamesRepository(file).loadAll()
            assertEquals("Streamer Endgame \"Study\"\nFixed", afterRename[0].title)

            // Update existing entry with played moves
            reloadedRepo.saveOrUpdate(pgnEntry.copy(savedAtEpochMs = 5_000L, plyCount = 12))
            val afterUpdate = SavedGamesRepository(file).loadAll()
            assertEquals(pgnEntry.id, afterUpdate[0].id)
            assertEquals(12, afterUpdate[0].plyCount)

            // Delete entry
            reloadedRepo.delete(scanEntry.id)
            val afterDelete = SavedGamesRepository(file).loadAll()
            assertEquals(1, afterDelete.size)
            assertEquals(pgnEntry.id, afterDelete[0].id)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun repositoryRecoversGracefullyFromCorruptJsonFile() {
        val tempDir = Files.createTempDirectory("saved_games_corrupt").toFile()
        try {
            val file = File(tempDir, "saved_games_v1.json")
            file.writeText("{not valid json!!!", Charsets.UTF_8)
            val repo = SavedGamesRepository(file)
            assertTrue(repo.loadAll().isEmpty())

            val fresh = SavedGameEntry(
                id = repo.newId(),
                title = "Recovery Game",
                subtitle = "PGN • * • 2 plies",
                source = SavedGameSource.PGN_IMPORT,
                savedAtEpochMs = 10_000L,
                pgn = "1. d4 d5 *",
                initialFen = ChessPosition.INITIAL_FEN,
                plyCount = 2
            )
            repo.saveOrUpdate(fresh)
            assertEquals(1, SavedGamesRepository(file).loadAll().size)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun repositorySanitizesNonFiniteAccuraciesAndRecoversFromBackupOnCorruption() {
        val tempDir = Files.createTempDirectory("saved_games_backup").toFile()
        try {
            val file = File(tempDir, "saved_games_v1.json")
            val repo = SavedGamesRepository(file)
            val entry = SavedGameEntry(
                id = repo.newId(),
                title = "Sanitized Game",
                subtitle = "PGN • 1-0 • 2 plies",
                source = SavedGameSource.PGN_IMPORT,
                savedAtEpochMs = 20_000L,
                pgn = "1. e4 e5 1-0",
                initialFen = ChessPosition.INITIAL_FEN,
                plyCount = 2,
                whiteAccuracy = Double.NaN,
                blackAccuracy = Double.POSITIVE_INFINITY
            )
            repo.saveOrUpdate(entry)

            val rawJson = file.readText(Charsets.UTF_8)
            assertFalse("JSON must never contain NaN", rawJson.contains("NaN"))
            assertFalse("JSON must never contain Infinity", rawJson.contains("Infinity"))

            val reloaded = SavedGamesRepository(file).loadAll()
            assertEquals(1, reloaded.size)
            assertNull(reloaded[0].whiteAccuracy)
            assertNull(reloaded[0].blackAccuracy)

            // Corrupt primary file while .bak backup exists; repository must recover automatically
            file.writeText("{corrupted primary!!!", Charsets.UTF_8)
            val recovered = SavedGamesRepository(file).loadAll()
            assertEquals(1, recovered.size)
            assertEquals("Sanitized Game", recovered[0].title)
            assertTrue("Expected corrupt primary to be quarantined", File(tempDir, "saved_games_v1.json.corrupt").exists())
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
