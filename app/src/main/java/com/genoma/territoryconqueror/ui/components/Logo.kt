package com.genoma.territoryconqueror.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.genoma.territoryconqueror.ui.theme.LocalGameTheme
import com.genoma.territoryconqueror.ui.theme.TcColors
import com.genoma.territoryconqueror.ui.theme.TcType

/**
 * The Scribblands mark: a patch of land, a trail that leaves it and swings around, and the
 * player about to close the loop. The land to be won shines through inside.
 */
@Composable
fun LogoMark(modifier: Modifier = Modifier, size: Dp = 96.dp) {
    val you = LocalGameTheme.current.players[0]
    Canvas(modifier.size(size)) {
        scale(this.size.width / 100f, this.size.width / 100f, pivot = Offset.Zero) { // drawn on 100 x 100
            drawPath(smoothPath(LOGO_PRIZE, closed = true), Color(you.base).copy(alpha = 0.22f))
            val land = smoothPath(LOGO_LAND, closed = true)
            translate(0f, 5f) { drawPath(land, Color(you.dark)) }
            drawPath(land, Color(you.base))
            val trail = smoothPath(LOGO_TRAIL, closed = false)
            drawPath(trail, Color(you.base), style = Stroke(13f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(trail, Color(you.light), style = Stroke(5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPlayerHead(you, LOGO_TRAIL.last(), radius = 15f, looking = Offset(-1f, 0.6f))
        }
    }
}

// On a 100 x 100 canvas. Also drawn, animated, by LoadingMark.
internal val LOGO_LAND = listOf(Offset(4f, 60f), Offset(16f, 42f), Offset(36f, 48f), Offset(58f, 66f), Offset(60f, 84f), Offset(36f, 92f), Offset(12f, 84f))
internal val LOGO_TRAIL = listOf(Offset(28f, 46f), Offset(30f, 22f), Offset(52f, 10f), Offset(76f, 20f), Offset(84f, 44f), Offset(76f, 64f))
internal val LOGO_PRIZE = listOf(Offset(28f, 46f), Offset(30f, 22f), Offset(52f, 10f), Offset(76f, 20f), Offset(84f, 44f), Offset(76f, 64f), Offset(56f, 72f))

@Composable
fun Wordmark(modifier: Modifier = Modifier, scale: Float = 1f, centered: Boolean = false) {
    Column(modifier, horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start) {
        Text("TERRITORY", style = TcType.Label.copy(fontSize = 13.sp * scale, letterSpacing = 6.sp * scale), color = TcColors.TextSecondary)
        Text("Conqueror", style = TcType.Hero.copy(fontSize = TcType.Hero.fontSize * scale, lineHeight = TcType.Hero.lineHeight * scale), color = TcColors.TextPrimary)
    }
}
