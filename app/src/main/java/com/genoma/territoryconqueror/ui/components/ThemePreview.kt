package com.genoma.territoryconqueror.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.genoma.territoryconqueror.ui.theme.TcColors
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import com.genoma.territoryconqueror.theme.GameTheme

/**
 * A tiny game drawn in [theme]'s colours (not the current theme's): part of the round page, two
 * territories, and a trail leaving one of them. Used by the theme picker and the store.
 */
@Composable
fun ThemePreview(theme: GameTheme, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        drawRect(Color(theme.board.screen))
        // Drawn on a 100 x 50 sheet that fills the space; the page is larger and cut off.
        val unit = maxOf(size.width / 100f, size.height / 50f)
        translate(size.width / 2, size.height / 2) {
            scale(unit, unit, pivot = Offset.Zero) {
                drawCircle(Color(theme.board.outline), radius = 48f, center = Offset(0f, 25.5f))
                drawCircle(Color(theme.board.neutralTile), radius = 48f, center = Offset(0f, 24f))
                for ((player, outline) in PREVIEW_LAND) {
                    val shades = theme.players[player]
                    val path = smoothPath(outline, closed = true)
                    translate(0f, 1.5f) { drawPath(path, Color(shades.dark)) }
                    drawPath(path, Color(shades.land))
                    drawPath(path, Color(shades.base), style = Stroke(0.7f))
                }
                val you = theme.players[0]
                val trail = smoothPath(PREVIEW_TRAIL, closed = false)
                val line = { width: Float -> Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round) }
                drawPath(trail, Color(you.base).copy(alpha = theme.board.trailGlowAlpha / 255f), style = line(6f))
                drawPath(trail, Color(you.base), style = line(3.8f))
                drawPath(trail, Color(you.light), style = line(1.4f))
                drawPlayerHead(you, PREVIEW_TRAIL.last(), radius = 4.2f, looking = Offset(1f, -0.4f))
                drawPlayerHead(theme.players[1], Offset(30f, 4f), radius = 4.2f, looking = Offset(-1f, 0.3f))
            }
        }
    }
}

private val PREVIEW_LAND = listOf(
    0 to listOf(Offset(-40f, 8f), Offset(-32f, -9f), Offset(-17f, -10f), Offset(-9f, 2f), Offset(-12f, 15f), Offset(-28f, 20f)),
    1 to listOf(Offset(16f, 2f), Offset(22f, -12f), Offset(36f, -13f), Offset(44f, 4f), Offset(38f, 16f), Offset(24f, 14f)),
)
private val PREVIEW_TRAIL = listOf(Offset(-13f, -5f), Offset(-6f, -13f), Offset(3f, -12f), Offset(8f, -4f))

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
