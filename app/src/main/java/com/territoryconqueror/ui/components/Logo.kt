package com.territoryconqueror.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.territoryconqueror.ui.theme.TcColors
import com.territoryconqueror.ui.theme.TcType

/**
 * The Territory Conqueror mark: a 3×3 tile grid. An L of owned tiles, a glowing trail that leaves
 * the territory and sweeps around the corner, and the head about to close the loop. The centre tile
 * is the prize, outlined and about to be captured. The same design is used for the app icon.
 */
@Composable
fun LogoMark(modifier: Modifier = Modifier, size: Dp = 96.dp, animated: Boolean = true) {
    val pulse = if (animated) {
        val transition = rememberInfiniteTransition(label = "logo")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(2200, easing = LinearEasing), RepeatMode.Reverse),
            label = "logoPulse",
        )
        value
    } else {
        0.5f
    }

    // Read here: theme colours cannot be read inside the draw block.
    val human = TcColors.Human
    val emptyTile = TcColors.EmptyTile
    val trailCore = lerp(human, Color.White, 0.55f) // a pale core, like the trails on the board
    Canvas(modifier.size(size)) {
        val unit = this.size.width / 36f      // the design lives on a 36-unit grid
        val tile = 10f * unit
        val gap = 3f * unit
        val radius = CornerRadius(2.6f * unit, 2.6f * unit)
        fun origin(col: Int, row: Int) = Offset(col * (tile + gap), row * (tile + gap))
        fun center(col: Int, row: Int) = origin(col, row) + Offset(tile / 2, tile / 2)

        val owned = listOf(0 to 0, 0 to 1, 0 to 2, 1 to 2, 2 to 2)
        val neutral = listOf(1 to 0, 2 to 0, 2 to 1)
        for ((c, r) in neutral) drawRoundRect(emptyTile, origin(c, r), Size(tile, tile), radius)
        for ((c, r) in owned) drawRoundRect(human, origin(c, r), Size(tile, tile), radius)

        // The prize: about to be enclosed.
        drawRoundRect(human.copy(alpha = 0.18f + 0.22f * pulse), origin(1, 1), Size(tile, tile), radius)
        drawRoundRect(human.copy(alpha = 0.55f), origin(1, 1) + Offset(unit * 0.6f, unit * 0.6f),
            Size(tile - unit * 1.2f, tile - unit * 1.2f), CornerRadius(2f * unit, 2f * unit), style = Stroke(width = unit * 0.7f))

        // Trail: out of the territory, along the top, down the right side.
        val trail = Path().apply {
            val start = center(0, 0) + Offset(tile / 2, 0f)
            moveTo(start.x, start.y)
            val corner = center(2, 0)
            lineTo(corner.x, corner.y)
            val head = center(2, 1)
            lineTo(head.x, head.y)
        }
        drawPath(trail, human.copy(alpha = 0.22f + 0.1f * pulse), style = Stroke(width = 7f * unit, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(trail, trailCore, style = Stroke(width = 3f * unit, cap = StrokeCap.Round, join = StrokeJoin.Round))

        // Head
        val head = center(2, 1)
        drawCircle(human.copy(alpha = 0.25f), radius = 6.5f * unit, center = head)
        drawCircle(human, radius = 4.2f * unit, center = head)
        drawCircle(Color.White, radius = 1.7f * unit, center = head + Offset(0f, unit * 0.8f))
    }
}

@Composable
fun Wordmark(modifier: Modifier = Modifier, scale: Float = 1f) {
    Column(modifier) {
        Text("TERRITORY", style = TcType.Label.copy(fontSize = 13.sp * scale, letterSpacing = 6.sp * scale), color = TcColors.TextSecondary)
        Text("Conqueror", style = TcType.Hero.copy(fontSize = TcType.Hero.fontSize * scale, lineHeight = TcType.Hero.lineHeight * scale), color = TcColors.TextPrimary)
    }
}
