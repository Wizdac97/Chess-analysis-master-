package com.offlinechess.review

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.offlinechess.review.ui.ChessDesignTokens
import com.offlinechess.review.ui.ChessReviewScreen
import com.offlinechess.review.ui.ChessReviewViewModel
import com.offlinechess.review.ui.render.BoardTextureCache

class MainActivity : ComponentActivity() {

    private val viewModel: ChessReviewViewModel by viewModels()

    private val openPgnLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.importPgnFromUri(uri, "PGN File")
        }
    }

    private val pickBoardImageLauncher = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.startBoardScanFromUri(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureSystemBars()
        if (savedInstanceState == null) {
            handleIncomingIntent(intent)
        }

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = ChessDesignTokens.AccentGreen,
                    background = ChessDesignTokens.BgApp,
                    surface = ChessDesignTokens.SurfaceElevated,
                    surfaceVariant = ChessDesignTokens.SurfaceRecessed,
                    outline = ChessDesignTokens.BorderSubtle,
                    onPrimary = ChessDesignTokens.TextWhite,
                    onBackground = ChessDesignTokens.TextPrimary,
                    onSurface = ChessDesignTokens.TextPrimary
                )
            ) {
                ChessReviewScreen(
                    viewModel = viewModel,
                    onPasteFromClipboard = { readClipboardText() },
                    onCopyToClipboard = { label, text -> writeClipboardText(label, text) },
                    onShareText = { title, text -> sharePlainText(title, text) },
                    onPickPgnFile = {
                        openPgnLauncher.launch(
                            arrayOf(
                                "application/x-chess-pgn",
                                "application/vnd.chess-pgn",
                                "text/plain",
                                "*/*"
                            )
                        )
                    },
                    onPickBoardImage = {
                        pickBoardImageLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                )
            }
        }
    }

    override fun onStop() {
        super.onStop()
        viewModel.onAppBackgrounded()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) {
            BoardTextureCache.clear()
        }
    }

    private fun configureSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        @Suppress("DEPRECATION")
        window.statusBarColor = AndroidColor.TRANSPARENT
        @Suppress("DEPRECATION")
        window.navigationBarColor = AndroidColor.TRANSPARENT
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            Intent.ACTION_SEND -> {
                val streamUri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                val isImageShare = intent.type?.startsWith("image/") == true ||
                    (streamUri != null && contentResolver.getType(streamUri)?.startsWith("image/") == true)
                if (isImageShare && streamUri != null) {
                    viewModel.startBoardScanFromUri(streamUri)
                    return
                }

                val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
                if (!sharedText.isNullOrBlank()) {
                    viewModel.importPgnText(sharedText, "Shared Text")
                    return
                }
                if (streamUri != null) {
                    viewModel.importPgnFromUri(streamUri, "Shared PGN File")
                }
            }
            Intent.ACTION_VIEW -> {
                val uri = intent.data ?: return
                viewModel.importPgnFromUri(uri, "Opened PGN File")
            }
        }
    }

    private fun readClipboardText(): String? {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
        val clip = clipboard.primaryClip ?: return null
        if (clip.itemCount <= 0) return null
        return clip.getItemAt(0).coerceToText(this)?.toString()
    }

    private fun writeClipboardText(label: String, text: String): Boolean {
        return try {
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return false
            clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun sharePlainText(title: String, text: String) {
        try {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, title)
                putExtra(Intent.EXTRA_TEXT, text)
            }
            startActivity(Intent.createChooser(sendIntent, title))
        } catch (_: Exception) {
        }
    }
}
