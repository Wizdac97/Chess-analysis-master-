package com.offlinechess.review.online

import com.offlinechess.review.chess.ChessPosition
import com.offlinechess.review.chess.PieceColor
import com.offlinechess.review.pgn.SavedGameEntry
import com.offlinechess.review.pgn.SavedGameSource

enum class OnlinePlatform(
    val displayName: String,
    val savedSource: SavedGameSource,
    val profileUrlHint: String
) {
    CHESS_COM(
        displayName = "Chess.com",
        savedSource = SavedGameSource.CHESS_COM,
        profileUrlHint = "Chess.com username (e.g. Hikaru)"
    ),
    LICHESS(
        displayName = "Lichess",
        savedSource = SavedGameSource.LICHESS,
        profileUrlHint = "Lichess username (e.g. DrNykterstein)"
    )
}

data class ConnectedAccounts(
    val chessComUsername: String = "",
    val lichessUsername: String = "",
    val lastChessComSyncMs: Long? = null,
    val lastLichessSyncMs: Long? = null
) {
    fun usernameFor(platform: OnlinePlatform): String = when (platform) {
        OnlinePlatform.CHESS_COM -> chessComUsername
        OnlinePlatform.LICHESS -> lichessUsername
    }

    fun lastSyncFor(platform: OnlinePlatform): Long? = when (platform) {
        OnlinePlatform.CHESS_COM -> lastChessComSyncMs
        OnlinePlatform.LICHESS -> lastLichessSyncMs
    }

    val hasAnyConnected: Boolean
        get() = chessComUsername.isNotBlank() || lichessUsername.isNotBlank()

    val connectedCount: Int
        get() = (if (chessComUsername.isNotBlank()) 1 else 0) +
            (if (lichessUsername.isNotBlank()) 1 else 0)
}

data class OnlineFetchedGame(
    val platform: OnlinePlatform,
    val externalId: String,
    val gameUrl: String?,
    val pgn: String,
    val initialFen: String,
    val white: String,
    val black: String,
    val whiteElo: String?,
    val blackElo: String?,
    val result: String,
    val timeClass: String?,
    val timeControl: String?,
    val openingName: String?,
    val playedAtEpochMs: Long,
    val plyCount: Int,
    val userPlayedBlack: Boolean,
    val userOutcomeLabel: String?
) {
    fun buildTitle(): String {
        val wLabel = if (!whiteElo.isNullOrBlank()) "$white ($whiteElo)" else white
        val bLabel = if (!blackElo.isNullOrBlank()) "$black ($blackElo)" else black
        return "$wLabel vs $bLabel"
    }

    fun buildSubtitle(): String {
        val parts = mutableListOf<String>()
        if (!timeClass.isNullOrBlank()) parts += timeClass
        if (!userOutcomeLabel.isNullOrBlank()) parts += userOutcomeLabel
        parts += result.ifBlank { "*" }
        parts += if (plyCount == 1) "1 ply" else "$plyCount plies"
        if (!openingName.isNullOrBlank()) parts += openingName
        return parts.joinToString(" • ")
    }

    fun toSavedGameEntry(id: String): SavedGameEntry {
        val sideChar = try {
            if (ChessPosition.fromFen(initialFen).sideToMove == PieceColor.BLACK) "b" else "w"
        } catch (_: Exception) {
            "w"
        }
        return SavedGameEntry(
            id = id,
            title = buildTitle(),
            subtitle = buildSubtitle(),
            source = platform.savedSource,
            savedAtEpochMs = playedAtEpochMs,
            pgn = pgn,
            initialFen = initialFen,
            isFlipped = userPlayedBlack,
            plyCount = plyCount,
            sideToMoveChar = sideChar,
            externalGameId = externalId
        )
    }
}

sealed class ParsedOnlineUrl {
    abstract val rawUrl: String

    data class LichessGame(
        val gameId: String,
        override val rawUrl: String
    ) : ParsedOnlineUrl()

    data class ChessComGame(
        val gameId: String,
        val gameType: String,
        override val rawUrl: String
    ) : ParsedOnlineUrl()
}

sealed class OnlineFetchResult<out T> {
    data class Success<T>(val value: T) : OnlineFetchResult<T>()
    data class Error(
        val message: String,
        val isNotFound: Boolean = false,
        val isRateLimited: Boolean = false
    ) : OnlineFetchResult<Nothing>()
}
