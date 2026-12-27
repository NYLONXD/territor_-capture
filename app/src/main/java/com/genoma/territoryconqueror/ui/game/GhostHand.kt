package com.genoma.territoryconqueror.ui.game

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import com.genoma.territoryconqueror.tutorial.TutorialConfig.Look
import com.genoma.territoryconqueror.ui.theme.LocalReducedMotion
import com.genoma.territoryconqueror.ui.theme.TcColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * A ghost hand showing how to steer: it presses down at [at], drags to the side and around, and lets
 * go, over and over. With reduced motion it is a still picture of the drag. [hint] is how often it was
 * needed: from the second time on it glows. Touches go through it.
 */
@Composable
fun GhostHand(at: Offset, hint: Int, modifier: Modifier = Modifier) {
    val still = LocalReducedMotion.current
    val round = remember { Animatable(0f) }
    LaunchedEffect(hint, still) {
        if (still) {
            round.snapTo(STILL_AT)
            return@LaunchedEffect
        }
        while (true) {
            round.snapTo(0f)
            round.animateTo(1f, tween(Look.HAND_ROUND_MS, easing = LinearEasing))
        }
    }
    val accent = TcColors.Human
    val plate = TcColors.Surface
    val tint = TcColors.Tint
    val hand = remember { handShape() }
    Canvas(modifier) {
        val t = round.value
        val shown = (minOf(t / 0.12f, (1f - t) / 0.12f)).coerceIn(0f, 1f)
        val pressed = ((t - 0.12f) / 0.08f).coerceIn(0f, 1f) * ((0.9f - t) / 0.06f).coerceIn(0f, 1f)
        val reach = Look.HAND_DRAG_DP.dp.toPx()
        val out = smooth(((t - 0.2f) / 0.18f).coerceIn(0f, 1f))
        // To the right first, then once around.
        val angle = 2 * PI.toFloat() * smooth(((t - 0.42f) / 0.42f).coerceIn(0f, 1f))
        val knob = at + Offset(cos(angle), sin(angle)) * (reach * out)

        if (hint > 0) {
            val beat = if (still) 0.5f else 0.5f + 0.5f * sin(t * 6 * PI.toFloat())
            drawCircle(accent.copy(alpha = 0.22f + 0.2f * beat), (74 + 10 * beat).dp.toPx(), at)
        }
        // The joystick that will appear there.
        drawCircle(plate.copy(alpha = 0.72f * shown), 58.dp.toPx(), at)
        drawCircle(tint.copy(alpha = 0.35f * shown), 58.dp.toPx(), at, style = Stroke(2.dp.toPx()))
        drawCircle(accent.copy(alpha = shown * (0.35f + 0.65f * pressed)), 24.dp.toPx(), knob)
        // Lifted, it is a little larger and off to the side.
        val lift = 1f - pressed
        drawHand(hand, knob + Offset(6f, 8f) * (lift * density), (HAND_DP + 6f * lift) * density / 100f, shown)
    }
}

/** Drawn on a square of 100, with the fingertip at (30, 4). */
private fun handShape(): Path {
    fun part(left: Float, top: Float, right: Float, bottom: Float, corner: Float) =
        Path().apply { addRoundRect(RoundRect(Rect(left, top, right, bottom), CornerRadius(corner, corner))) }

    var shape = part(20f, 4f, 40f, 72f, 10f) // the pointing finger
    val others = listOf(
        part(38f, 38f, 56f, 78f, 9f),
        part(54f, 42f, 71f, 80f, 8.5f),
        part(69f, 48f, 84f, 82f, 7.5f),
        part(20f, 54f, 84f, 100f, 20f), // the palm
        Path().apply { // the thumb
            moveTo(24f, 90f)
            cubicTo(14f, 80f, 8f, 70f, 3f, 60f)
            cubicTo(-1f, 51f, 9f, 47f, 14f, 54f)
            lineTo(24f, 66f)
            close()
        },
    )
    for (other in others) shape = Path().also { it.op(shape, other, PathOperation.Union) }
    return shape
}

private fun DrawScope.drawHand(hand: Path, fingertip: Offset, unit: Float, alpha: Float) {
    translate(fingertip.x - 30f * unit, fingertip.y - 6f * unit) {
        scale(unit, unit, pivot = Offset.Zero) {
            drawPath(hand, INK.copy(alpha = 0.8f * alpha), style = Stroke(7f, join = StrokeJoin.Round))
            drawPath(hand, Color.White.copy(alpha = 0.92f * alpha))
        }
    }
}

private fun smooth(t: Float) = t * t * (3f - 2f * t)

private const val HAND_DP = 62f

/** The moment of the round a still picture shows: pressed, and dragged to the right. */
private const val STILL_AT = 0.4f
private val INK = Color(0xFF2B2A33)
