package com.offlinechess.review.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Upcoming training and study feature destinations.
 * Currently empty placeholders ("Soon") ready to be populated in the next version.
 */
enum class TrainingFeature(
    val title: String,
    val badgeText: String,
    val emptyHeadline: String,
    val emptyDescription: String
) {
    OPENINGS(
        title = "Openings",
        badgeText = "SOON",
        emptyHeadline = "Coming in the next version",
        emptyDescription = "Openings repertoire and theory study will be added here soon."
    ),
    PUZZLES(
        title = "Puzzles",
        badgeText = "SOON",
        emptyHeadline = "Coming in the next version",
        emptyDescription = "Offline tactical puzzles and training challenges will be added here soon."
    )
}

@Composable
fun OpeningsScreen(
    onBack: () -> Unit,
    onOpenGames: () -> Unit,
    onOpenSettings: () -> Unit
) {
    ComingSoonFeatureScreen(
        feature = TrainingFeature.OPENINGS,
        onBack = onBack,
        onOpenGames = onOpenGames,
        onOpenSettings = onOpenSettings
    )
}

@Composable
fun PuzzlesScreen(
    onBack: () -> Unit,
    onOpenGames: () -> Unit,
    onOpenSettings: () -> Unit
) {
    ComingSoonFeatureScreen(
        feature = TrainingFeature.PUZZLES,
        onBack = onBack,
        onOpenGames = onOpenGames,
        onOpenSettings = onOpenSettings
    )
}

@Composable
private fun ComingSoonFeatureScreen(
    feature: TrainingFeature,
    onBack: () -> Unit,
    onOpenGames: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ChessDesignTokens.BgApp)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        ChessComTopBar(
            title = feature.title,
            onBack = onBack,
            onOpenGames = onOpenGames,
            onOpenSettings = onOpenSettings
        )

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 20.dp)
        ) {
            Surface(
                color = ChessDesignTokens.SurfaceElevated,
                shape = ChessDesignTokens.CardShape,
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .border(1.dp, ChessDesignTokens.BorderGold, ChessDesignTokens.CardShape)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 32.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(72.dp)
                            .background(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        ChessDesignTokens.AccentGold.copy(alpha = 0.22f),
                                        ChessDesignTokens.SurfaceRecessed
                                    )
                                ),
                                shape = CircleShape
                            )
                            .border(1.dp, ChessDesignTokens.BorderGold, CircleShape)
                    ) {
                        when (feature) {
                            TrainingFeature.OPENINGS -> OpeningsEmblemIcon(modifier = Modifier.size(34.dp))
                            TrainingFeature.PUZZLES -> PuzzlesEmblemIcon(modifier = Modifier.size(34.dp))
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    Surface(
                        color = ChessDesignTokens.AccentGold.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, ChessDesignTokens.BorderGold)
                    ) {
                        Text(
                            text = feature.badgeText,
                            color = ChessDesignTokens.AccentGoldHighlight,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.4.sp,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = feature.title,
                        color = ChessDesignTokens.TextPrimary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = feature.emptyHeadline,
                        color = ChessDesignTokens.AccentGoldHighlight,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = feature.emptyDescription,
                        color = ChessDesignTokens.TextSecondary,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    TactileBevelButton(
                        onClick = onBack,
                        isPrimary = false,
                        height = 42.dp,
                        bevelDepth = 2.dp,
                        borderStroke = BorderStroke(1.dp, ChessDesignTokens.BorderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Back to Analysis Board",
                            color = ChessDesignTokens.SecondaryButtonText,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OpeningsEmblemIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeW = size.minDimension * 0.075f
        val stroke = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val gold = ChessDesignTokens.AccentGoldHighlight

        // Open book left page
        val leftPage = Path().apply {
            moveTo(w * 0.50f, h * 0.28f)
            cubicTo(w * 0.36f, h * 0.18f, w * 0.20f, h * 0.19f, w * 0.12f, h * 0.24f)
            lineTo(w * 0.12f, h * 0.76f)
            cubicTo(w * 0.22f, h * 0.71f, w * 0.38f, h * 0.72f, w * 0.50f, h * 0.80f)
        }
        // Open book right page
        val rightPage = Path().apply {
            moveTo(w * 0.50f, h * 0.28f)
            cubicTo(w * 0.64f, h * 0.18f, w * 0.80f, h * 0.19f, w * 0.88f, h * 0.24f)
            lineTo(w * 0.88f, h * 0.76f)
            cubicTo(w * 0.78f, h * 0.71f, w * 0.62f, h * 0.72f, w * 0.50f, h * 0.80f)
        }
        drawPath(leftPage, color = gold, style = stroke)
        drawPath(rightPage, color = gold, style = stroke)
        // Center spine
        drawLine(
            color = gold,
            start = Offset(w * 0.50f, h * 0.28f),
            end = Offset(w * 0.50f, h * 0.80f),
            strokeWidth = strokeW,
            cap = StrokeCap.Round
        )
    }
}

@Composable
private fun PuzzlesEmblemIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeW = size.minDimension * 0.075f
        val stroke = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val gold = ChessDesignTokens.AccentGoldHighlight

        // Stylized puzzle piece outline
        val puzzle = Path().apply {
            moveTo(w * 0.22f, h * 0.32f)
            lineTo(w * 0.40f, h * 0.32f)
            cubicTo(w * 0.38f, h * 0.15f, w * 0.62f, h * 0.15f, w * 0.60f, h * 0.32f)
            lineTo(w * 0.74f, h * 0.32f)
            lineTo(w * 0.74f, h * 0.48f)
            cubicTo(w * 0.90f, h * 0.46f, w * 0.90f, h * 0.68f, w * 0.74f, h * 0.66f)
            lineTo(w * 0.74f, h * 0.82f)
            lineTo(w * 0.22f, h * 0.82f)
            lineTo(w * 0.22f, h * 0.64f)
            cubicTo(w * 0.35f, h * 0.66f, w * 0.35f, h * 0.46f, w * 0.22f, h * 0.48f)
            close()
        }
        drawPath(puzzle, color = gold, style = stroke)
    }
}
