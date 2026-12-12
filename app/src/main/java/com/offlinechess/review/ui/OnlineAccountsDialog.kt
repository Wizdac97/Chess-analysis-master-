package com.offlinechess.review.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.offlinechess.review.online.ConnectedAccounts
import com.offlinechess.review.online.OnlinePlatform
import com.offlinechess.review.pgn.SavedGameEntry
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val BrilliantTealAccent = Color(0xFF1BACA6)
private val BrilliantTealHighlight = Color(0xFF5CF6EE)
private val LichessSilverAccent = Color(0xFF8AB4D8)
private val LichessSilverHighlight = Color(0xFFC9E2F5)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnlineAccountsDialog(
    connectedAccounts: ConnectedAccounts,
    savedGames: List<SavedGameEntry>,
    activeSavedGameId: String?,
    isSyncing: Boolean,
    syncingPlatform: OnlinePlatform?,
    syncMessage: String?,
    syncError: String?,
    onSyncPlatform: (platform: OnlinePlatform, username: String, maxGames: Int) -> Unit,
    onSyncAll: (maxGamesPerPlatform: Int) -> Unit,
    onDisconnectPlatform: (OnlinePlatform) -> Unit,
    onClearMessages: () -> Unit,
    onSelectGame: (SavedGameEntry) -> Unit,
    onDismiss: () -> Unit
) {
    val haptics = rememberChessHaptics()
    var selectedPlatform by remember {
        mutableStateOf(
            if (connectedAccounts.chessComUsername.isBlank() && connectedAccounts.lichessUsername.isNotBlank()) {
                OnlinePlatform.LICHESS
            } else {
                OnlinePlatform.CHESS_COM
            }
        )
    }
    var chessComInput by remember { mutableStateOf(connectedAccounts.chessComUsername) }
    var lichessInput by remember { mutableStateOf(connectedAccounts.lichessUsername) }
    var fetchLimit by remember { mutableStateOf(20) }

    LaunchedEffect(connectedAccounts.chessComUsername) {
        if (connectedAccounts.chessComUsername.isNotBlank() && chessComInput.isBlank()) {
            chessComInput = connectedAccounts.chessComUsername
        }
    }
    LaunchedEffect(connectedAccounts.lichessUsername) {
        if (connectedAccounts.lichessUsername.isNotBlank() && lichessInput.isBlank()) {
            lichessInput = connectedAccounts.lichessUsername
        }
    }

    val currentInput = when (selectedPlatform) {
        OnlinePlatform.CHESS_COM -> chessComInput
        OnlinePlatform.LICHESS -> lichessInput
    }
    val connectedForSelected = connectedAccounts.usernameFor(selectedPlatform)
    val lastSyncMs = connectedAccounts.lastSyncFor(selectedPlatform)

    val platformGames = remember(savedGames, selectedPlatform) {
        savedGames.filter { it.source == selectedPlatform.savedSource }
    }
    val dateFormatter = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ChessDesignTokens.SurfaceElevated,
        titleContentColor = ChessDesignTokens.TextPrimary,
        shape = ChessDesignTokens.CardShape,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Chess.com & Lichess",
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp
                )
                Surface(
                    color = BrilliantTealAccent.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.border(
                        width = 1.dp,
                        color = BrilliantTealAccent.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(10.dp)
                    )
                ) {
                    Text(
                        text = "Free Sync",
                        color = BrilliantTealHighlight,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(9.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                // Platform selector tabs
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OnlinePlatform.values().forEach { platform ->
                        val active = selectedPlatform == platform
                        val linkedUser = connectedAccounts.usernameFor(platform)
                        val accentColor = if (platform == OnlinePlatform.CHESS_COM) {
                            ChessDesignTokens.AccentGreen
                        } else {
                            LichessSilverAccent
                        }
                        val highlightColor = if (platform == OnlinePlatform.CHESS_COM) {
                            ChessDesignTokens.AccentGreenHighlight
                        } else {
                            LichessSilverHighlight
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(ChessDesignTokens.ButtonShape)
                                .background(
                                    if (active) accentColor.copy(alpha = 0.20f)
                                    else ChessDesignTokens.SurfaceRecessed
                                )
                                .border(
                                    width = if (active) 1.5.dp else 1.dp,
                                    color = if (active) accentColor else ChessDesignTokens.BorderSubtle,
                                    shape = ChessDesignTokens.ButtonShape
                                )
                                .clickable {
                                    if (selectedPlatform != platform) {
                                        haptics.tap()
                                        selectedPlatform = platform
                                        if (!isSyncing) onClearMessages()
                                    }
                                }
                                .padding(horizontal = 8.dp, vertical = 7.dp)
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = platform.displayName,
                                    color = if (active) highlightColor else ChessDesignTokens.TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    maxLines = 1
                                )
                                Text(
                                    text = if (linkedUser.isNotBlank()) "@$linkedUser" else "Not linked",
                                    color = if (linkedUser.isNotBlank()) ChessDesignTokens.TextSecondary else ChessDesignTokens.TextMuted,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Username field + optional Disconnect link
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "${selectedPlatform.displayName} Username",
                            color = ChessDesignTokens.TextSecondary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (connectedForSelected.isNotBlank() && !isSyncing) {
                            Text(
                                text = "Disconnect",
                                color = Color(0xFFE58A87),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.clickable {
                                    haptics.tap()
                                    onDisconnectPlatform(selectedPlatform)
                                    when (selectedPlatform) {
                                        OnlinePlatform.CHESS_COM -> chessComInput = ""
                                        OnlinePlatform.LICHESS -> lichessInput = ""
                                    }
                                }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = currentInput,
                        onValueChange = { value ->
                            when (selectedPlatform) {
                                OnlinePlatform.CHESS_COM -> chessComInput = value
                                OnlinePlatform.LICHESS -> lichessInput = value
                            }
                        },
                        singleLine = true,
                        enabled = !isSyncing,
                        placeholder = {
                            Text(
                                text = selectedPlatform.profileUrlHint,
                                fontSize = 12.sp,
                                color = ChessDesignTokens.TextMuted
                            )
                        },
                        colors = TextFieldDefaults.outlinedTextFieldColors(
                            focusedBorderColor = ChessDesignTokens.AccentGreen,
                            unfocusedBorderColor = ChessDesignTokens.BorderSubtle,
                            cursorColor = ChessDesignTokens.AccentGreenHighlight,
                            containerColor = ChessDesignTokens.SurfaceRecessed
                        ),
                        shape = ChessDesignTokens.ButtonShape,
                        modifier = Modifier.fillMaxWidth(),
                        textStyle = androidx.compose.ui.text.TextStyle(
                            color = ChessDesignTokens.TextPrimary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    )
                }

                // Recent game count chips + sync button
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Fetch:",
                        color = ChessDesignTokens.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                    listOf(10, 20, 40).forEach { count ->
                        val active = fetchLimit == count
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .background(
                                    if (active) ChessDesignTokens.AccentGreen.copy(alpha = 0.22f)
                                    else ChessDesignTokens.SurfaceRecessed
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (active) ChessDesignTokens.AccentGreen else ChessDesignTokens.BorderSubtle,
                                    shape = RoundedCornerShape(7.dp)
                                )
                                .clickable(enabled = !isSyncing) {
                                    haptics.tap()
                                    fetchLimit = count
                                }
                                .padding(horizontal = 9.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "$count",
                                color = if (active) ChessDesignTokens.AccentGreenHighlight else ChessDesignTokens.TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                style = ChessDesignTokens.TabularStyle
                            )
                        }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    if (lastSyncMs != null) {
                        Text(
                            text = dateFormatter.format(Date(lastSyncMs)),
                            color = ChessDesignTokens.TextMuted,
                            fontSize = 10.sp,
                            style = ChessDesignTokens.TabularStyle
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TactileBevelButton(
                        onClick = { onSyncPlatform(selectedPlatform, currentInput, fetchLimit) },
                        enabled = !isSyncing && currentInput.isNotBlank(),
                        isPrimary = true,
                        height = 42.dp,
                        bevelDepth = 2.dp,
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (isSyncing && (syncingPlatform == selectedPlatform || syncingPlatform == null)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = ChessDesignTokens.TextWhite,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Syncing…",
                                    color = ChessDesignTokens.TextWhite,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                        } else {
                            Text(
                                text = "Sync ${selectedPlatform.displayName} Games",
                                color = ChessDesignTokens.TextWhite,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (connectedAccounts.connectedCount >= 2) {
                        TactileBevelButton(
                            onClick = { onSyncAll(fetchLimit) },
                            enabled = !isSyncing,
                            isPrimary = false,
                            height = 42.dp,
                            bevelDepth = 2.dp,
                            borderStroke = BorderStroke(1.dp, ChessDesignTokens.BorderGold),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier.width(86.dp)
                        ) {
                            Text(
                                text = "Sync Both",
                                color = ChessDesignTokens.AccentGoldHighlight,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                                maxLines = 1
                            )
                        }
                    }
                }

                // Inline sync feedback or error card
                if (!syncError.isNullOrBlank()) {
                    Surface(
                        color = ChessDesignTokens.StatusEndRed.copy(alpha = 0.16f),
                        shape = ChessDesignTokens.ButtonShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, ChessDesignTokens.StatusEndRed.copy(alpha = 0.55f), ChessDesignTokens.ButtonShape)
                    ) {
                        Text(
                            text = syncError,
                            color = Color(0xFFFFC5C4),
                            fontSize = 11.5.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                } else if (!syncMessage.isNullOrBlank()) {
                    Surface(
                        color = ChessDesignTokens.AccentGreen.copy(alpha = 0.14f),
                        shape = ChessDesignTokens.ButtonShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, ChessDesignTokens.AccentGreen.copy(alpha = 0.45f), ChessDesignTokens.ButtonShape)
                    ) {
                        Text(
                            text = syncMessage,
                            color = ChessDesignTokens.AccentGreenHighlight,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                }

                // Synced games list for selected platform
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "${selectedPlatform.displayName} Games (${platformGames.size})",
                        color = ChessDesignTokens.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp
                    )
                    if (platformGames.isNotEmpty()) {
                        Text(
                            text = "Tap to review",
                            color = ChessDesignTokens.TextMuted,
                            fontSize = 10.5.sp
                        )
                    }
                }

                if (platformGames.isEmpty()) {
                    Surface(
                        color = ChessDesignTokens.SurfaceRecessed,
                        shape = ChessDesignTokens.ButtonShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, ChessDesignTokens.BorderSubtle, ChessDesignTokens.ButtonShape)
                    ) {
                        Text(
                            text = "No ${selectedPlatform.displayName} games synced yet. Enter your public username above and tap Sync — no login or paid membership needed. Synced games are stored offline for instant Stockfish review.",
                            color = ChessDesignTokens.TextSecondary,
                            fontSize = 11.5.sp,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(7.dp),
                        modifier = Modifier.heightIn(max = 220.dp)
                    ) {
                        items(platformGames, key = { it.id }) { entry ->
                            val isActive = entry.id == activeSavedGameId
                            val dateText = remember(entry.savedAtEpochMs) {
                                dateFormatter.format(Date(entry.savedAtEpochMs))
                            }
                            val outcomePill = remember(entry.subtitle) {
                                parseOutcomeBadge(entry.subtitle)
                            }
                            Surface(
                                color = ChessDesignTokens.SurfaceRecessed,
                                shape = ChessDesignTokens.ButtonShape,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(
                                        width = if (isActive) 1.5.dp else 1.dp,
                                        color = if (isActive) ChessDesignTokens.AccentGreen else ChessDesignTokens.BorderSubtle,
                                        shape = ChessDesignTokens.ButtonShape
                                    )
                                    .clickable {
                                        haptics.tap()
                                        onSelectGame(entry)
                                        onDismiss()
                                    }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                ) {
                                    if (outcomePill != null) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(24.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(outcomePill.bgColor)
                                        ) {
                                            Text(
                                                text = outcomePill.letter,
                                                color = outcomePill.fgColor,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 11.sp
                                            )
                                        }
                                    }
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = entry.title,
                                            color = ChessDesignTokens.TextPrimary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (entry.subtitle.isNotBlank()) {
                                            Text(
                                                text = entry.subtitle,
                                                color = ChessDesignTokens.TextSecondary,
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        val accTag = if (entry.whiteAccuracy != null && entry.blackAccuracy != null) {
                                            val w = String.format(Locale.US, "%.1f", entry.whiteAccuracy)
                                            val b = String.format(Locale.US, "%.1f", entry.blackAccuracy)
                                            val dTag = entry.reviewedDepth?.let { " d$it" } ?: ""
                                            " • W $w% / B $b%$dTag"
                                        } else ""
                                        Text(
                                            text = dateText + accTag,
                                            color = if (accTag.isNotEmpty()) ChessDesignTokens.AccentGreenHighlight else ChessDesignTokens.TextMuted,
                                            fontSize = 10.sp,
                                            style = ChessDesignTokens.TabularStyle,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = ChessDesignTokens.AccentGreenHighlight, fontWeight = FontWeight.Bold)
            }
        }
    )
}

private data class OutcomePillStyle(
    val letter: String,
    val bgColor: Color,
    val fgColor: Color
)

private fun parseOutcomeBadge(subtitle: String): OutcomePillStyle? {
    val parts = subtitle.split("•").map { it.trim() }
    return when {
        parts.any { it.equals("Won", ignoreCase = true) } -> OutcomePillStyle(
            letter = "W",
            bgColor = ChessDesignTokens.AccentGreen.copy(alpha = 0.24f),
            fgColor = ChessDesignTokens.AccentGreenHighlight
        )
        parts.any { it.equals("Lost", ignoreCase = true) } -> OutcomePillStyle(
            letter = "L",
            bgColor = ChessDesignTokens.StatusEndRed.copy(alpha = 0.22f),
            fgColor = Color(0xFFFFA9A7)
        )
        parts.any { it.equals("Draw", ignoreCase = true) } -> OutcomePillStyle(
            letter = "D",
            bgColor = ChessDesignTokens.SurfaceHover,
            fgColor = ChessDesignTokens.TextSecondary
        )
        else -> null
    }
}
