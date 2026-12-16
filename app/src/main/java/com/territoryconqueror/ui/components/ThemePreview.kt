package com.territoryconqueror.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.territoryconqueror.ui.theme.TcColors
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import com.territoryconqueror.theme.GameTheme

/**
 * A tiny board drawn in [theme]'s colours (not the current theme's): two territories and a trail
 * leaving one of them, on the theme's own background. Used by the theme picker and the store.
 */
@Composable
fun ThemePreview(theme: GameTheme, modifier: Modifier = Modifier) {
    // Plain colours read once here; the draw block below runs on every frame it is drawn.
    val screen = Color(theme.board.screen)
    val plate = Color(theme.board.plate)
    val tile = Color(theme.board.neutralTile)
    val you = theme.players[0]
    val rival = theme.players[1]
    Canvas(modifier) {
        drawRect(screen)
        val columns = 9
        val rows = 6
        val cell = minOf(size.width / (columns + 1), size.height / (rows + 1))
        val left = (size.width - cell * columns) / 2
        val top = (size.height - cell * rows) / 2
        val pad = cell * 0.35f
        drawRoundRect(
            plate,
            topLeft = Offset(left - pad, top - pad),
            size = Size(cell * columns + pad * 2, cell * rows + pad * 2),
            cornerRadius = CornerRadius(cell * 0.6f, cell * 0.6f),
        )
        val inset = cell * 0.08f
        val radius = CornerRadius(cell * 0.26f, cell * 0.26f)
        val tileSize = Size(cell - inset * 2, cell - inset * 2)
        for (r in 0 until rows) {
            for (c in 0 until columns) {
                val owner = when {
                    c in 1..3 && r in 1..4 -> 0 // your land
                    c in 6..8 && r in 0..2 -> 1 // a rival's land
                    else -> -1
                }
                val color = when (owner) {
                    0 -> Color(you.land)
                    1 -> Color(rival.land)
                    else -> tile
                }
                drawRoundRect(color, Offset(left + c * cell + inset, top + r * cell + inset), tileSize, radius)
            }
        }
        fun center(c: Float, r: Float) = Offset(left + (c + 0.5f) * cell, top + (r + 0.5f) * cell)
        // Your trail: out of your land, along, and heading back.
        val trail = Path().apply {
            center(3.5f, 4f).let { moveTo(it.x, it.y) }
            center(5f, 4f).let { lineTo(it.x, it.y) }
            center(5f, 2f).let { lineTo(it.x, it.y) }
        }
        val glow = Color(you.base).copy(alpha = theme.board.trailGlowAlpha / 255f)
        drawPath(trail, glow, style = Stroke(cell * 0.9f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(trail, Color(you.light), style = Stroke(cell * 0.34f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        val head = center(5f, 2f)
        drawCircle(Color(you.base), cell * 0.55f, head)
        drawCircle(Color.White, cell * 0.2f, head + Offset(0f, -cell * 0.12f))
        // The rival's head, at home.
        val rivalHead = center(6f, 2f)
        drawCircle(Color(rival.base), cell * 0.5f, rivalHead)
        drawCircle(Color.White, cell * 0.18f, rivalHead + Offset(-cell * 0.12f, 0f))
    }
}

/**
 * A small round badge with a lock, for the corner of a theme that isn't owned yet. The preview
 * itself stays in full colour so players can see what they would get.
 */
@Composable
fun LockBadge(modifier: Modifier = Modifier, size: Dp = 24.dp) {
    val background = TcColors.TextPrimary // dark on light themes, light on dark ones
    val icon = TcColors.Background
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(background),
        contentAlignment = Alignment.Center,
    ) {
        GlyphIcon(Glyph.LOCK, icon, size = size * 0.62f)
    }
}

/** A small round badge with a check, for the corner of the theme in use. */
@Composable
fun CheckBadge(modifier: Modifier = Modifier, size: Dp = 22.dp) {
    val background = TcColors.Accent
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(background),
        contentAlignment = Alignment.Center,
    ) {
        GlyphIcon(Glyph.CHECK, TcColors.contentOn(background), size = size * 0.68f)
    }
}
