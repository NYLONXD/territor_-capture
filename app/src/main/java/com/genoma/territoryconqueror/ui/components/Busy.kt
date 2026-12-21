package com.genoma.territoryconqueror.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.genoma.territoryconqueror.ui.theme.LocalGameTheme
import com.genoma.territoryconqueror.ui.theme.TcColors

/**
 * The logo mark, playing the game while the app waits: the trail leaves the land, swings round,
 * closes the loop and the land it won fills in; then it starts again.
 */
@Composable
fun LoadingMark(modifier: Modifier = Modifier, size: Dp = 56.dp) {
    val you = LocalGameTheme.current.players[0]
    val t by rememberInfiniteTransition(label = "loadingMark").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(LOOP_MS, easing = LinearEasing)),
        label = "loop",
    )
    val land = remember { smoothPath(LOGO_LAND, closed = true) }
    val prize = remember { smoothPath(LOGO_PRIZE, closed = true) }
    val measure = remember { PathMeasure().apply { setPath(smoothPath(LOGO_TRAIL, closed = false), false) } }
    val trail = remember { Path() }
    val layerPaint = remember { Paint() }

    Canvas(modifier.size(size)) {
        val grow = FastOutSlowInEasing.transform((t / 0.55f).coerceIn(0f, 1f)) // the trail is drawn
        val fill = ((t - 0.55f) / 0.18f).coerceIn(0f, 1f) // the loop closes, the prize fills in
        val appear = (t / 0.06f).coerceIn(0f, 1f)
        val fade = 1f - ((t - 0.86f) / 0.14f).coerceIn(0f, 1f) // everything but the land fades for the next round
        val distance = measure.length * grow
        trail.reset()
        measure.getSegment(0f, distance, trail, true)
        val tip = measure.getPosition(distance)
        val heading = measure.getTangent(distance)

        scale(this.size.width / 100f, this.size.width / 100f, pivot = Offset.Zero) { // drawn on 100 x 100
            translate(0f, 5f) { drawPath(land, Color(you.dark)) }
            drawPath(land, Color(you.base))
            drawIntoCanvas { canvas ->
                layerPaint.alpha = appear * fade
                canvas.saveLayer(Rect(-20f, -20f, 120f, 120f), layerPaint)
                drawPath(prize, Color(you.base).copy(alpha = 0.85f * fill))
                drawPath(trail, Color(you.base), style = Stroke(13f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(trail, Color(you.light), style = Stroke(5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPlayerHead(you, tip, radius = 15f, looking = heading)
                canvas.restore()
            }
        }
    }
}

/**
 * A small see-through badge with the [LoadingMark], in the middle of the screen, while something
 * takes a moment (signing in, saving to the account, connecting to a room). The screen stays
 * visible around it. It appears after a short delay, so quick answers don't flash it.
 *
 * @param label what is happening, for screen readers ("Signing in").
 * @param blockTouches keep taps from reaching the screen while it shows. Off when the screen has
 * its own Cancel button that must keep working.
 */
@Composable
fun BusyOverlay(visible: Boolean, label: String, modifier: Modifier = Modifier, blockTouches: Boolean = true) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(tween(200, delayMillis = APPEAR_DELAY_MS)) + scaleIn(tween(240, delayMillis = APPEAR_DELAY_MS), initialScale = 0.85f),
        exit = fadeOut(tween(160)) + scaleOut(tween(160), targetScale = 0.9f),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .then(if (blockTouches) Modifier.blockTouches() else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            val shape = RoundedCornerShape(26.dp)
            Box(
                Modifier
                    .size(88.dp)
                    .clip(shape)
                    .background(TcColors.SurfaceRaised.copy(alpha = 0.82f))
                    .border(1.dp, TcColors.Stroke, shape)
                    .semantics {
                        contentDescription = label
                        liveRegion = LiveRegionMode.Polite
                        progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
                    },
                contentAlignment = Alignment.Center,
            ) {
                LoadingMark(size = 60.dp)
            }
        }
    }
}

private const val LOOP_MS = 1_600
private const val APPEAR_DELAY_MS = 150
