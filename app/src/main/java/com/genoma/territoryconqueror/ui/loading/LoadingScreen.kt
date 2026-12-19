package com.genoma.territoryconqueror.ui.loading

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlin.math.roundToInt

// Trace the two edges of each ribbon together, starting at its inner tip.
// Coordinates use the supplied square logo's original 1254-unit canvas.
private val charcoal = ribbon(
    floatArrayOf(709f, 664f),
    floatArrayOf(625f, 722f, 488f, 804f, 405f, 844f, 614f, 697f, 491f, 744f, 442f, 756f),
    floatArrayOf(327f, 873f, 262f, 804f, 295f, 733f, 399f, 766f, 382f, 731f, 400f, 696f),
    floatArrayOf(322f, 676f, 365f, 602f, 389f, 560f, 426f, 641f, 459f, 581f, 480f, 545f),
    floatArrayOf(408f, 528f, 434f, 502f, 467f, 486f, 497f, 518f, 523f, 501f, 555f, 509f),
    floatArrayOf(523f, 457f, 585f, 427f, 646f, 396f, 589f, 516f, 620f, 533f, 645f, 544f),
    floatArrayOf(720f, 359f, 774f, 332f, 810f, 314f, 654f, 548f, 660f, 546f, 672f, 540f),
    floatArrayOf(849f, 294f, 890f, 312f, 906f, 345f, 742f, 508f, 814f, 474f, 876f, 447f),
    floatArrayOf(922f, 380f, 906f, 411f, 887f, 438f, 880f, 445f, 884f, 442f, 887f, 438f)
)
private val red = ribbon(
    floatArrayOf(657f, 617f),
    floatArrayOf(732f, 586f, 820f, 547f, 888f, 523f, 711f, 610f, 775f, 601f, 800f, 603f),
    floatArrayOf(944f, 505f, 998f, 556f, 970f, 611f, 829f, 605f, 830f, 624f, 815f, 642f),
    floatArrayOf(946f, 655f, 921f, 703f, 898f, 741f, 797f, 664f, 747f, 706f, 698f, 740f),
    floatArrayOf(881f, 768f, 861f, 783f, 829f, 794f, 658f, 769f, 602f, 801f, 549f, 830f),
    floatArrayOf(694f, 842f, 496f, 901f, 374f, 918f, 491f, 861f, 428f, 896f, 374f, 918f)
)
private val buttons = listOf(Offset(555f, 583f), Offset(588f, 618f), Offset(546f, 654f), Offset(513f, 619f))

private fun ribbon(start: FloatArray, vararg segments: FloatArray): List<Pair<Offset, Offset>> {
    val tip = Offset(start[0], start[1])
    val points = mutableListOf(tip to tip)
    for (segment in segments) {
        val (a, b) = points.last()
        for (step in 1..48) {
            val t = step / 48f
            val u = 1f - t
            fun edge(from: Offset, i: Int): Offset {
                fun point(j: Int) = Offset(segment[i + j], segment[i + j + 1])
                return from * (u*u*u) + point(0) * (3*u*u*t) +
                    point(2) * (3*u*t*t) + point(4) * (t*t*t)
            }
            points.add(edge(a, 0) to edge(b, 6))
        }
    }
    return points
}

private fun Path.trace(points: List<Pair<Offset, Offset>>, progress: Float) {
    reset()
    val end = (points.lastIndex * progress).roundToInt()
    val tip = points.first().first
    moveTo(tip.x, tip.y)
    for (i in 1..end) points[i].first.let { lineTo(it.x, it.y) }
    for (i in end downTo 0) points[i].second.let { lineTo(it.x, it.y) }
    close()
}

private const val INTRO_MS = 2450
private fun introPhase(time: Float, start: Int, duration: Int) =
    ((time - start) / duration).coerceIn(0f, 1f)

/**
 * The first screen: the logo draws itself on white while the app gets ready ([ready]),
 * then fades out and calls [onFinished].
 */
@Composable
fun LoadingScreen(ready: Boolean, onFinished: () -> Unit) {
    val loadingSave = !ready
    var time by rememberSaveable { mutableFloatStateOf(0f) }
    val onFinish by rememberUpdatedState(onFinished)
    LaunchedEffect(loadingSave) {
        // Never fade out until the app is ready.
        val target = if (loadingSave) INTRO_MS - 200 else INTRO_MS
        if (time > target) time = target.toFloat()
        if (time < target) {
            animate(time, target.toFloat(), animationSpec = tween(target - time.toInt(), easing = LinearEasing)) {
                value, _ -> time = value
            }
        }
        if (!loadingSave) onFinish()
    }
    val ink = Color(0xFF181B29)
    val crimson = Color(0xFFDC0026)
    val path = remember { Path() }
    BoxWithConstraints(Modifier.fillMaxSize().background(Color.White)
        .safeDrawingPadding(), contentAlignment = Alignment.Center) {
        val width = minOf(216.dp, maxWidth * .58f, maxHeight * .52f)
        Column(Modifier.graphicsLayer { alpha = 1f - introPhase(time, 2250, 200) },
            horizontalAlignment = Alignment.CenterHorizontally) {
            Canvas(Modifier.width(width).aspectRatio(700f / 620f)) {
                val factor = size.width / 700f
                withTransform({
                    scale(factor, factor, Offset.Zero)
                    translate(-282f, -302f)
                }) {
                    path.trace(charcoal, FastOutSlowInEasing.transform(introPhase(time, 0, 980)))
                    drawPath(path, ink)
                    path.trace(red, FastOutSlowInEasing.transform(introPhase(time, 90, 890)))
                    drawPath(path, crimson)
                    buttons.forEachIndexed { i, center ->
                        val phase = introPhase(time, 980 + i * 125, 175)
                        val radius = 19f * LinearOutSlowInEasing.transform(phase)
                        withTransform({ rotate(8f, center) }) {
                            drawRoundRect(ink, center - Offset(radius, radius),
                                Size(radius * 2, radius * 2), CornerRadius(radius * .76f), alpha = phase)
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Text("Genoma", Modifier.graphicsLayer {
                val phase = LinearOutSlowInEasing.transform(introPhase(time, 1540, 360))
                alpha = phase
                translationY = (1f - phase) * 10.dp.toPx()
            }, color = ink, fontWeight = FontWeight.Black, fontSize = 34.sp,
                lineHeight = 42.sp, letterSpacing = 1.2.sp)
        }
    }
}
