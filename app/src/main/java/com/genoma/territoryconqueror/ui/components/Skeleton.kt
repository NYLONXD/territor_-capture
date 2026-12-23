package com.genoma.territoryconqueror.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.genoma.territoryconqueror.ui.theme.TcColors
import com.genoma.territoryconqueror.ui.theme.TcType
import kotlinx.coroutines.delay

/**
 * While [loading], draws a shimmering block in [shape] instead of the content, at the content's own
 * size and place, and hides it from screen readers. Put it before backgrounds and clicks.
 */
@Composable
fun Modifier.skeleton(loading: Boolean, shape: Shape = RoundedCornerShape(12.dp)): Modifier {
    if (!loading) return this
    val block = TcColors.Tint.copy(alpha = 0.12f).compositeOver(TcColors.SurfaceRaised)
    val shine = TcColors.SurfaceRaised.copy(alpha = 0.7f)
    val sweep = rememberInfiniteTransition(label = "skeleton").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(SWEEP_MS, easing = LinearEasing)),
        label = "sweep",
    )
    return this
        .clearAndSetSemantics { }
        .drawWithContent {
            val outline = shape.createOutline(size, layoutDirection, this)
            drawOutline(outline, block)
            val band = size.width * 0.6f
            val x = -band + (size.width + band) * sweep.value // from just left of the block to its right edge
            drawOutline(outline, Brush.linearGradient(listOf(Color.Transparent, shine, Color.Transparent), Offset(x, 0f), Offset(x + band, 0f)))
        }
}

/** A placeholder block where there is no content yet to take the size from: size it with [modifier]. */
@Composable
fun SkeletonBlock(modifier: Modifier = Modifier, shape: Shape = RoundedCornerShape(12.dp)) {
    Box(modifier.skeleton(true, shape))
}

/** [text] while something loads, and a word about the slow connection once it takes long. */
@Composable
fun loadingMessage(text: String): String {
    var slow by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(SLOW_AFTER_MS)
        slow = true
    }
    return if (slow) "Slow connection. $text" else text
}

/** Goes over a screen that shows skeletons: says what is loading and holds taps until it's there. */
@Composable
fun SkeletonOverlay(visible: Boolean, text: String) {
    AnimatedVisibility(visible, enter = fadeIn(tween(200)), exit = fadeOut(tween(160))) {
        Box(
            Modifier
                .fillMaxSize()
                .blockTouches()
                .windowInsetsPadding(WindowInsets.safeDrawing),
            contentAlignment = Alignment.TopCenter,
        ) {
            val shape = RoundedCornerShape(50)
            Text(
                loadingMessage(text),
                style = TcType.BodyStrong,
                color = TcColors.TextPrimary,
                modifier = Modifier
                    .padding(top = 80.dp)
                    .clip(shape)
                    .background(TcColors.SurfaceRaised)
                    .border(1.dp, TcColors.Stroke, shape)
                    .padding(horizontal = 18.dp, vertical = 8.dp)
                    .semantics {
                        liveRegion = LiveRegionMode.Polite
                        progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
                    },
            )
        }
    }
}

private const val SWEEP_MS = 1_300
private const val SLOW_AFTER_MS = 4_000L
