package com.genoma.territoryconqueror.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.genoma.territoryconqueror.theme.PlayerShades

// Small pictures of the game for menus: smooth land, trails and heads in the style of the board.

/** A smooth curve through [points] (Catmull-Rom). Closed, it outlines a patch of land. */
fun smoothPath(points: List<Offset>, closed: Boolean): Path = Path().apply {
    if (points.size < 2) return@apply
    val n = points.size
    fun at(i: Int) = if (closed) points[(i + n) % n] else points[i.coerceIn(0, n - 1)]
    moveTo(points[0].x, points[0].y)
    for (i in 0 until if (closed) n else n - 1) {
        val c1 = at(i) + (at(i + 1) - at(i - 1)) / 6f
        val c2 = at(i + 1) - (at(i + 2) - at(i)) / 6f
        cubicTo(c1.x, c1.y, c2.x, c2.y, at(i + 1).x, at(i + 1).y)
    }
    if (closed) close()
}

/** A player's head like the one on the board, looking along [looking]. */
fun DrawScope.drawPlayerHead(shades: PlayerShades, center: Offset, radius: Float, looking: Offset) {
    val length = looking.getDistance().coerceAtLeast(0.001f)
    val look = looking / length * radius
    drawCircle(Color(shades.dark), radius, center + Offset(0f, radius * 0.16f))
    drawCircle(Color(shades.base), radius, center)
    for (side in -1..1 step 2) {
        val eye = center + Offset(side * radius * 0.38f, -radius * 0.1f) + look * 0.21f
        drawCircle(Color.White, radius * 0.3f, eye)
        drawCircle(Color(0xFF1B1730), radius * 0.16f, eye + look * 0.12f)
    }
}
