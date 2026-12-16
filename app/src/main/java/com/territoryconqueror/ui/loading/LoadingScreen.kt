package com.territoryconqueror.ui.loading

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.territoryconqueror.R
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The first screen: the logo on white, a light sheen across it and a loading bar, while the
 * sounds are built and the app picks the first screen ([ready]). Then [onFinished].
 *
 * Android's own launch screen (Theme.TerritoryConqueror.Starting) shows the same 288dp image in
 * the same place just before, so the first frame here matches it: the sheen starts off the logo
 * and the bar fades in a moment later.
 */
@Composable
fun LoadingScreen(ready: Boolean, onFinished: () -> Unit) {
    val progress = remember { Animatable(0f) }
    val barAlpha = remember { Animatable(0f) }
    val currentReady by rememberUpdatedState(ready)
    val currentOnFinished by rememberUpdatedState(onFinished)

    LaunchedEffect(Unit) {
        launch { barAlpha.animateTo(1f, tween(BAR_FADE_MS, delayMillis = BAR_DELAY_MS)) }
        // Long enough to see the logo, even when everything is ready at once.
        progress.animateTo(0.9f, tween(MIN_LOADING_MS, delayMillis = BAR_DELAY_MS, easing = FastOutSlowInEasing))
        // Still busy (the first launch builds the sounds): creep on, and never wait forever.
        withTimeoutOrNull(MAX_WAIT_MS.toLong()) {
            coroutineScope {
                val creep = launch { progress.animateTo(0.97f, tween(MAX_WAIT_MS, easing = LinearOutSlowInEasing)) }
                snapshotFlow { currentReady }.first { it }
                creep.cancel()
            }
        }
        progress.animateTo(1f, tween(FINISH_MS, easing = FastOutSlowInEasing))
        delay(HOLD_MS)
        currentOnFinished()
    }

    // A glint that sweeps across the logo now and then, starting off to its left.
    val sheen by rememberInfiniteTransition(label = "sheen").animateFloat(
        initialValue = -0.5f,
        targetValue = 1.5f,
        animationSpec = infiniteRepeatable(
            tween(SHEEN_MS, delayMillis = SHEEN_PAUSE_MS, easing = FastOutSlowInEasing),
            RepeatMode.Restart,
        ),
        label = "sheenPosition",
    )

    Box(Modifier.fillMaxSize().background(colorResource(R.color.splash_background))) {
        Image(
            painter = painterResource(R.drawable.splash_logo),
            contentDescription = null,
            modifier = Modifier
                .align(Alignment.Center)
                .size(LOGO_SIZE)
                // Offscreen, so the sheen can be drawn on the logo's pixels only.
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    val band = size.width * 0.18f
                    val x = sheen * size.width
                    drawRect(
                        brush = Brush.linearGradient(
                            0f to Color.Transparent,
                            0.5f to Color.White.copy(alpha = 0.5f),
                            1f to Color.Transparent,
                            start = Offset(x - band, size.height / 2 - band / 2),
                            end = Offset(x + band, size.height / 2 + band / 2),
                        ),
                        blendMode = BlendMode.SrcAtop,
                    )
                },
        )
        LoadingBar(
            progress = progress.value,
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = BAR_OFFSET)
                .graphicsLayer { alpha = barAlpha.value },
        )
    }
}

/** A slim bar in the logo's reds, dark to bright like its swoosh. */
@Composable
private fun LoadingBar(progress: Float, modifier: Modifier = Modifier) {
    Canvas(
        modifier
            .size(width = 140.dp, height = 4.dp)
            .semantics {
                contentDescription = "Loading"
                progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f)
            },
    ) {
        val radius = CornerRadius(size.height / 2)
        drawRoundRect(Track, cornerRadius = radius)
        val filled = size.width * progress
        if (filled > 0f) {
            drawRoundRect(
                brush = Brush.horizontalGradient(listOf(RedDark, RedBright), startX = 0f, endX = size.width),
                size = Size(filled, size.height),
                cornerRadius = radius,
            )
        }
    }
}

/** The launch screen's icon size (no icon background), so the logo does not move at hand-over. */
private val LOGO_SIZE = 288.dp

/** Below the logo, which reaches 65dp under the centre. */
private val BAR_OFFSET = 100.dp

// Colours taken from the logo.
private val Track = Color(0x1A1A1C2B)
private val RedDark = Color(0xFFA7011B)
private val RedBright = Color(0xFFF0032A)

private const val BAR_DELAY_MS = 200
private const val BAR_FADE_MS = 300
private const val MIN_LOADING_MS = 1100
private const val MAX_WAIT_MS = 6000
private const val FINISH_MS = 240
private const val HOLD_MS = 160L
private const val SHEEN_MS = 1300
private const val SHEEN_PAUSE_MS = 350
