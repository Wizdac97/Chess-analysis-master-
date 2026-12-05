package com.offlinechess.review.ui

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Centralized Chess.com-inspired dark-mode design system tokens, shapes, typography,
 * motion timings, and reusable tactile button/haptic primitives.
 */
object ChessDesignTokens {
    // Surface Hierarchy
    val BgApp = Color(0xFF262522)
    val SurfaceElevated = Color(0xFF302E2B)
    val SurfaceRecessed = Color(0xFF21201D)
    val SurfaceHover = Color(0xFF393733)
    val BorderSubtle = Color(0xFF3D3B38)

    // Brand & Semantic Accents
    val AccentGreen = Color(0xFF81B64C)
    val AccentGreenHighlight = Color(0xFF9AC76B)
    val AccentGreenBevel = Color(0xFF5D8736)
    val AccentGreenDisabled = Color(0xFF4F6934)
    val AccentGreenDisabledBevel = Color(0xFF3A4D27)

    val SecondaryButtonBg = Color(0xFF3D3B38)
    val SecondaryButtonBevel = Color(0xFF2B2926)
    val SecondaryButtonText = Color(0xFFD9D8D6)

    // Typography Colors
    val TextWhite = Color(0xFFFFFFFF)
    val TextPrimary = Color(0xFFF2F2F2)
    val TextSecondary = Color(0xFF9E9C99)
    val TextMuted = Color(0xFF77746F)
    val CoachBubbleBg = Color(0xFFFFFFFF)
    val CoachBubbleText = Color(0xFF262522)
    val CoachBubbleBody = Color(0xFF34322E)

    // Chessboard Colors & Overlays
    val BoardLightDefault = Color(0xFFEEEED2)
    val BoardDarkDefault = Color(0xFF769656)
    val BoardLastMoveHighlight = Color(0xFFF5F682)
    val BoardSelectedHighlight = Color(0xFFECEE5A)
    val BoardLegalHint = Color(0x24000000) // rgba(0, 0, 0, 0.14)
    val KingCheckGlow = Color(0xFFEB3B2E)

    // Eval & Game Status
    val EvalWhiteBar = Color(0xFFFFFFFF)
    val EvalDarkBar = Color(0xFF3E3C38)
    val StatusEndRed = Color(0xFFCA3431)

    // Shapes
    val ButtonShape = RoundedCornerShape(8.dp)
    val ChipShape = RoundedCornerShape(8.dp)
    val CardShape = RoundedCornerShape(12.dp)
    val BoardContainerShape = RoundedCornerShape(5.dp)

    // Grid Spacing
    val Space4 = 4.dp
    val Space8 = 8.dp
    val Space12 = 12.dp
    val Space16 = 16.dp

    // Motion Constants
    const val PIECE_SLIDE_MS = 165
    const val EVAL_BAR_MS = 240
    const val DRAG_LIFT_SCALE = 1.20f
    const val DRAG_THUMB_LIFT_FRACTION = 0.24f

    // Tabular Numeral Text Style (prevents jitter on scores, clocks, counts, move numbers)
    val TabularStyle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontFeatureSettings = "tnum"
    )
}

@Immutable
class ChessHaptics(private val view: View) {
    fun tap() {
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }

    fun move() {
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }

    fun capture() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
        } else {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        }
    }

    fun checkOrEnd() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
        } else {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        }
    }

    fun illegal() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            view.performHapticFeedback(HapticFeedbackConstants.REJECT)
        } else {
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }
    }
}

@Composable
fun rememberChessHaptics(): ChessHaptics {
    val view = LocalView.current
    return remember(view) { ChessHaptics(view) }
}

/**
 * Chess.com-style tactile primary CTA button with 3D bottom bevel (#5D8736) that
 * depresses smoothly on touch with subtle scale and light haptic feedback.
 */
@Composable
fun TactileBevelButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isPrimary: Boolean = true,
    height: Dp = 46.dp,
    bevelDepth: Dp = 3.dp,
    shape: Shape = ChessDesignTokens.ButtonShape,
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp),
    borderStroke: BorderStroke? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val haptics = rememberChessHaptics()
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.97f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh, dampingRatio = Spring.DampingRatioNoBouncy)
    )
    val pressOffset by animateDpAsState(
        targetValue = if (pressed && enabled) bevelDepth * 0.72f else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessHigh, dampingRatio = Spring.DampingRatioNoBouncy)
    )

    val faceColor = when {
        !enabled && isPrimary -> ChessDesignTokens.AccentGreenDisabled
        !enabled -> ChessDesignTokens.SurfaceElevated
        isPrimary -> ChessDesignTokens.AccentGreen
        else -> ChessDesignTokens.SecondaryButtonBg
    }
    val lipColor = when {
        !enabled && isPrimary -> ChessDesignTokens.AccentGreenDisabledBevel
        !enabled -> ChessDesignTokens.SurfaceRecessed
        isPrimary -> ChessDesignTokens.AccentGreenBevel
        else -> ChessDesignTokens.SecondaryButtonBevel
    }

    Box(
        modifier = modifier
            .height(height)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled
            ) {
                haptics.tap()
                onClick()
            }
    ) {
        // Tactile bottom 3D bevel base
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .clip(shape)
                .background(lipColor)
        )
        // Top interactive face that pushes down onto the lip
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(height - bevelDepth)
                .offset(y = pressOffset)
                .clip(shape)
                .background(faceColor)
                .then(if (borderStroke != null) Modifier.border(borderStroke, shape) else Modifier)
                .padding(contentPadding),
            content = content
        )
    }
}

/**
 * Tactile press wrapper for icon buttons, bottom bar items, and interactive cards.
 */
@Composable
fun TactilePressBox(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    pressedScale: Float = 0.94f,
    shape: Shape = ChessDesignTokens.ButtonShape,
    triggerHaptic: Boolean = true,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit
) {
    val haptics = rememberChessHaptics()
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) pressedScale else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh, dampingRatio = Spring.DampingRatioNoBouncy)
    )

    Box(
        contentAlignment = contentAlignment,
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material.ripple.rememberRipple(
                    color = ChessDesignTokens.TextWhite.copy(alpha = 0.25f)
                ),
                enabled = enabled
            ) {
                if (triggerHaptic) haptics.tap()
                onClick()
            },
        content = content
    )
}
