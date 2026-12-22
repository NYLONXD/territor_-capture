package com.genoma.territoryconqueror.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.dp
import com.genoma.territoryconqueror.ui.theme.TcColors
import java.util.Random
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** Confetti falling once over the whole area. [elapsedMs] drives it; it is over after [CONFETTI_LIFE_MS]. */
@Composable
fun Confetti(elapsedMs: () -> Float, modifier: Modifier = Modifier) {
    val colors = listOf(TcColors.player(0), TcColors.player(1), TcColors.player(2), TcColors.player(3), Color(0xFFFFC83D), Color.White)
    val pieces = remember {
        val random = Random(11)
        List(PIECES) {
            // across, delay (ms), fall speed (dp/s), sway (dp), sway speed, spin (degrees/s), colour
            floatArrayOf(
                random.nextFloat(), // across
                random.nextFloat() * 500f, // delay, ms
                220f + random.nextFloat() * 170f, // fall speed, dp/s
                8f + random.nextFloat() * 18f, // sway, dp
                2f + random.nextFloat() * 3f, // sway speed
                120f + random.nextFloat() * 360f, // spin, degrees/s
                random.nextInt(colors.size).toFloat(),
            )
        }
    }
    Canvas(modifier) {
        val t = elapsedMs()
        if (t < 0f) return@Canvas
        val w = 9.dp.toPx()
        val h = 5.dp.toPx()
        pieces.forEachIndexed { i, piece ->
            val s = (t - piece[1]) / 1000f
            if (s < 0f) return@forEachIndexed
            val y = -12.dp.toPx() + piece[2] * density * s
            if (y > size.height + 12.dp.toPx()) return@forEachIndexed
            val x = piece[0] * size.width + piece[3] * density * sin(piece[4] * s + i)
            val at = Offset(x, y)
            rotate(piece[5] * s * if (i % 2 == 0) 1f else -1f, pivot = at) {
                scale(scaleX = 0.3f + 0.7f * abs(cos(3f * s + i)), scaleY = 1f, pivot = at) {
                    drawRect(colors[piece[6].toInt()], topLeft = at - Offset(w / 2, h / 2), size = Size(w, h))
                }
            }
        }
    }
}

const val CONFETTI_LIFE_MS = 2_700f
private const val PIECES = 70
