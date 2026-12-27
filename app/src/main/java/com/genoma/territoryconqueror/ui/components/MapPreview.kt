package com.genoma.territoryconqueror.ui.components

import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import com.genoma.territoryconqueror.effects.EffectsConfig.Arena
import com.genoma.territoryconqueror.game.render.DriftStyle
import com.genoma.territoryconqueror.game.render.MapPainter
import com.genoma.territoryconqueror.game.render.PlayerPalette
import com.genoma.territoryconqueror.map.GameMap
import com.genoma.territoryconqueror.theme.GameTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max

/**
 * A window onto [map]: the edge of the page with what lies around it, the ground and its
 * decorations, two players' land and a trail, in [theme]'s player colours. Used by the store and
 * the map picker.
 *
 * The map's art is painted off the main thread the first time; until then the window shows the
 * map's colours.
 */
@Composable
fun MapPreview(map: GameMap, theme: GameTheme, modifier: Modifier = Modifier) {
    val painter by produceState<MapPainter?>(null, map) {
        value = withContext(Dispatchers.Default) { MapPainter().apply { setMap(map) } }
    }
    val palette = remember(theme, map) { PlayerPalette(theme, map) }
    val view = remember { RectF() }
    Canvas(modifier) {
        // Board cells across the window: enough to show the ground, its edge and the land beyond.
        val unit = max(size.width / VIEW_WIDTH, size.height / VIEW_HEIGHT)
        val scenery = painter
        if (scenery == null) {
            drawRect(Color(palette.screen))
            translate(size.width / 2, size.height / 2) {
                scale(unit, unit, pivot = Offset.Zero) { drawCircle(Color(palette.neutralTile), PAGE_RADIUS, PAGE_CENTER) }
            }
            return@Canvas
        }
        drawIntoCanvas {
            val canvas = it.nativeCanvas
            canvas.drawColor(palette.screen)
            canvas.save()
            canvas.translate(size.width / 2, size.height / 2)
            canvas.scale(unit, unit)
            val halfWidth = size.width / 2 / unit
            val halfHeight = size.height / 2 / unit
            view.set(-halfWidth, -halfHeight, halfWidth, halfHeight)
            scenery.drawSurroundings(canvas, view)
            val rim = scenery.rimSprites
            if (rim.isNotEmpty()) {
                RIM_SPOTS.forEachIndexed { i, (x, y) ->
                    val sprite = rim[i % rim.size]
                    scenery.drawSprite(canvas, sprite, x, y, sprite.size * 0.8f, ground = false)
                }
            }
            scenery.drawPageBase(canvas, PAGE_CENTER.x, PAGE_CENTER.y, PAGE_RADIUS, palette)
            scenery.drawGround(canvas, PAGE_CENTER.x, PAGE_CENTER.y, PAGE_RADIUS, palette, view)
            scenery.drawBorder(canvas, PAGE_CENTER.x, PAGE_CENTER.y, PAGE_RADIUS, palette)
            scenery.groundSprites.forEachIndexed { i, sprite ->
                if (i >= GROUND_SPOTS.size) return@forEachIndexed
                val (x, y) = GROUND_SPOTS[i]
                scenery.drawSprite(canvas, sprite, x, y, sprite.size * 1.25f, ground = true)
            }
            canvas.restore()
        }
        translate(size.width / 2, size.height / 2) {
            scale(unit, unit, pivot = Offset.Zero) {
                val ink = palette.inkLine
                for ((player, outline) in LAND) {
                    val path = smoothPath(outline, closed = true)
                    translate(0f, Arena.LAND_THICKNESS) { drawPath(path, Color(palette.edge[player])) }
                    drawPath(path, Color(palette.territory[player]))
                    drawPath(path, Color(if (ink != 0) ink else palette.player[player]), style = Stroke(if (ink != 0) Arena.LAND_LINE_INK else Arena.LAND_LINE))
                }
                val trail = smoothPath(TRAIL, closed = false)
                val line = { width: Float -> Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round) }
                if (palette.trailOutlined) {
                    drawPath(trail, Color(palette.trailUnder[0]), style = line(3.2f * 1.4f))
                    drawPath(trail, Color(palette.player[0]).copy(alpha = 240 / 255f), style = line(3.2f))
                } else {
                    drawPath(trail, Color(palette.player[0]).copy(alpha = theme.board.trailGlowAlpha / 255f), style = line(3.2f * 1.55f))
                    drawPath(trail, Color(palette.player[0]).copy(alpha = 215 / 255f), style = line(3.2f))
                }
                drawPath(trail, Color(palette.trailCore[0]), style = line(3.2f * 0.36f))
                // A few of the leaves, butterflies or wisps of sand moving over this map, caught in mid-air.
                val falling = scenery.driftSprites
                val windBlown = scenery.driftStyle == DriftStyle.GUST // they lie along the wind
                if (falling.isNotEmpty()) {
                    drawIntoCanvas {
                        DRIFT_SPOTS.forEachIndexed { i, (x, y, turn) ->
                            val sprite = falling[i % falling.size]
                            scenery.drawSprite(it.nativeCanvas, sprite, x, y, sprite.size * 1.3f, ground = false, degrees = if (windBlown) 5f else turn)
                        }
                    }
                }
                drawPlayerHead(theme.players[0], TRAIL.last(), radius = 3.4f, looking = Offset(1f, -0.3f))
                drawPlayerHead(theme.players[1], Offset(2f, 15f), radius = 3.4f, looking = Offset(-1f, -0.4f))
            }
        }
    }
}

// The window, in board cells, centred on (0, 0). The page's top edge crosses it a little above
// the middle, so the upper part shows what lies around the page.
private const val VIEW_WIDTH = 60f
private const val VIEW_HEIGHT = 40f
private const val PAGE_RADIUS = 36f
private val PAGE_CENTER = Offset(0f, 30f)

private val LAND = listOf(
    0 to listOf(Offset(-24f, 8f), Offset(-20f, 1f), Offset(-11f, 0f), Offset(-7f, 7f), Offset(-10f, 14f), Offset(-19f, 15f)),
    1 to listOf(Offset(10f, 6f), Offset(14f, 1f), Offset(22f, 2f), Offset(26f, 9f), Offset(21f, 15f), Offset(12f, 13f)),
)
private val TRAIL = listOf(Offset(-9f, 2f), Offset(-5f, -2.5f), Offset(1f, -2f), Offset(5f, 2f))

/** Where the ground's decorations go: on the page, clear of the land. */
private val GROUND_SPOTS = listOf(
    Offset(-1f, 8f), Offset(5f, 18f), Offset(-25f, 18f), Offset(27f, 17f), Offset(-12f, 19f), Offset(15f, 19f), Offset(-3f, 17f),
)

/** Where falling leaves or petals hang in the picture, and how they are turned. */
private val DRIFT_SPOTS = listOf(Triple(-15f, 6f, 30f), Triple(19f, -9f, -50f), Triple(8f, 9f, 110f), Triple(-25f, -12f, 160f))

/** Where the things around the page go: above its edge. */
private val RIM_SPOTS = listOf(Offset(-22f, -15f), Offset(4f, -17f), Offset(27f, -13f))
