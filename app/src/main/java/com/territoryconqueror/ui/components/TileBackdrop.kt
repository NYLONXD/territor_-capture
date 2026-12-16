package com.territoryconqueror.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.territoryconqueror.ui.theme.TcColors
import kotlin.math.sin

/**
 * Quiet menu background: a faint tile grid echoing the board, with a few slowly breathing
 * clusters in the three player colours. Drawn in one Canvas pass.
 */
@Composable
fun TileBackdrop(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "backdrop")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
        label = "backdropPhase",
    )
    // Read the theme colours here: they cannot be read inside the draw block.
    val human = TcColors.Human
    val ember = TcColors.Ember
    val saffron = TcColors.Saffron
    val faint = TcColors.Tint.copy(alpha = 0.025f) // the empty tile grid: barely there
    Canvas(modifier) {
        val cell = 30.dp.toPx()
        val inset = cell * 0.1f
        val radius = CornerRadius(cell * 0.22f, cell * 0.22f)
        val tileSize = Size(cell - inset * 2, cell - inset * 2)
        val columns = (size.width / cell).toInt() + 1
        val rows = (size.height / cell).toInt() + 1
        for (r in 0 until rows) {
            for (c in 0 until columns) {
                drawRoundRect(faint, Offset(c * cell + inset, r * cell + inset), tileSize, radius)
            }
        }

        fun cluster(col: Int, row: Int, w: Int, h: Int, color: Color, offset: Float) {
            val alpha = 0.07f + 0.04f * sin(phase + offset)
            for (dy in 0 until h) for (dx in 0 until w) {
                if ((dx == 0 || dx == w - 1) && (dy == 0 || dy == h - 1)) continue // rounded cluster corners
                drawRoundRect(color.copy(alpha = alpha), Offset((col + dx) * cell + inset, (row + dy) * cell + inset), tileSize, radius)
            }
        }
        cluster(columns - 9, 1, 5, 4, ember, 0f)
        cluster(columns - 6, rows - 6, 4, 4, saffron, 2.1f)
        cluster(1, rows - 5, 4, 3, human, 4.2f)
    }
}
