package com.genoma.territoryconqueror.game.render

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.genoma.territoryconqueror.core.engine.World
import com.genoma.territoryconqueror.core.geometry.TerritoryOutline
import com.genoma.territoryconqueror.core.model.Grid
import com.genoma.territoryconqueror.core.model.PlayerIds
import kotlin.math.hypot
import kotlin.math.max

/**
 * Draws the round page and everyone's land on it, as smooth shapes cut out of thick paper.
 *
 * The shapes ([TerritoryOutline]) are rebuilt only when land changes hands. The change then spreads
 * over the page like ink, in a growing circle from where it happened: inside the circle the new
 * state is drawn, outside it the old one.
 *
 * The page itself (its ground and edge) comes from the map ([MapPainter]).
 *
 * Works in board coordinates: the caller has already moved and scaled the canvas.
 */
internal class LandPainter {

    private class Shapes {
        val paths = Array(PlayerIds.MAX) { Path() }
        val visible = BooleanArray(PlayerIds.MAX)

        fun copyFrom(other: Shapes) {
            for (id in paths.indices) {
                paths[id].set(other.paths[id])
                visible[id] = other.visible[id]
            }
        }
    }

    private class PathSink : TerritoryOutline.Sink {
        lateinit var path: Path
        override fun moveTo(x: Float, y: Float) = path.moveTo(x, y)
        override fun quadTo(controlX: Float, controlY: Float, x: Float, y: Float) = path.quadTo(controlX, controlY, x, y)
        override fun close() = path.close()
    }

    private var before = Shapes()
    private var current = Shapes()
    private val sink = PathSink()

    private var grid: Grid? = null
    private var outline: TerritoryOutline? = null
    private var version = 0
    private var owners = IntArray(0)

    // The spreading change.
    private var revealStart = -1f
    private var revealX = 0f
    private var revealY = 0f
    private var revealRadius = 0f
    private var revealTicks = 1f
    private var gainer = PlayerIds.NONE

    private val page = Path()
    private val ink = Path()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
    }

    /** Catches up with the world. Cheap when no land changed hands. */
    fun update(world: World, now: Float) {
        val g = world.grid
        if (g !== grid) {
            start(g, now)
        } else if (g.version == version) {
            return
        }
        version = g.version

        // What changed, and who gained most by it?
        val changed = BooleanArray(PlayerIds.MAX)
        val gains = IntArray(PlayerIds.MAX)
        for (i in owners.indices) {
            val was = owners[i]
            val isNow = g.owner[i]
            if (was == isNow) continue
            if (was >= 0) changed[was] = true
            if (isNow >= 0) {
                changed[isNow] = true
                gains[isNow]++
            }
        }
        if (changed.none { it }) return

        val opening = owners.none { it >= 0 } // the starting territories
        gainer = gains.indices.maxBy { gains[it] }.takeIf { gains[it] > 0 && !opening } ?: PlayerIds.NONE
        when {
            opening -> setOrigin(g.center, g.center)
            gainer != PlayerIds.NONE -> setOrigin(world.players[gainer].x, world.players[gainer].y)
            else -> world.players.maxBy { it.eliminatedAtTick }.let { setOrigin(it.x, it.y) } // land set free
        }
        var farthest = 0f
        for (i in owners.indices) {
            if (owners[i] == g.owner[i]) continue
            farthest = max(farthest, hypot(g.xOf(i) + 0.5f - revealX, g.yOf(i) + 0.5f - revealY))
            owners[i] = g.owner[i]
        }
        revealStart = now
        revealRadius = farthest + EDGE
        revealTicks = (farthest * 0.4f).coerceIn(12f, 36f)

        before.copyFrom(current)
        for (id in 0 until PlayerIds.MAX) {
            if (!changed[id]) continue
            val path = current.paths[id]
            path.rewind()
            sink.path = path
            current.visible[id] = outline!!.trace(g.owner, id, sink)
        }
    }

    private fun start(g: Grid, now: Float) {
        grid = g
        outline = TerritoryOutline(g.size)
        owners = IntArray(g.cellCount) { if (g.owner[it] == PlayerIds.OUTSIDE) PlayerIds.OUTSIDE else PlayerIds.NEUTRAL }
        before = Shapes()
        current = Shapes()
        revealStart = now - 1000f
        gainer = PlayerIds.NONE
        page.rewind()
        page.addCircle(g.center, g.center, g.radius, Path.Direction.CW)
    }

    private fun setOrigin(x: Float, y: Float) {
        revealX = x
        revealY = y
    }

    /** @param view the part of the board on screen. */
    fun draw(canvas: Canvas, palette: PlayerPalette, now: Float, scenery: MapPainter, view: RectF) {
        val g = grid ?: return
        // The page: a thick round sheet, with the map's ground on it.
        scenery.drawPageBase(canvas, g.center, g.center, g.radius, palette)
        scenery.drawGround(canvas, g.center, g.center, g.radius, palette, view)

        canvas.save()
        canvas.clipPath(page)
        val t = (now - revealStart) / revealTicks
        if (t >= 1f) {
            drawShapes(canvas, current, palette)
        } else {
            drawShapes(canvas, before, palette)
            val eased = 1f - (1f - t.coerceIn(0f, 1f)) * (1f - t.coerceIn(0f, 1f))
            ink.rewind()
            ink.addCircle(revealX, revealY, max(0.1f, revealRadius * eased), Path.Direction.CW)
            canvas.save()
            canvas.clipPath(ink)
            scenery.drawGround(canvas, g.center, g.center, g.radius, palette, view) // land set free shows the ground again
            drawShapes(canvas, current, palette)
            if (gainer != PlayerIds.NONE) { // fresh land shines for a moment
                paint.color = ColorMath.withAlpha(palette.flash[gainer], ((1f - t) * 190).toInt())
                canvas.drawPath(current.paths[gainer], paint)
            }
            canvas.restore()
        }
        canvas.restore()
    }

    private fun drawShapes(canvas: Canvas, shapes: Shapes, palette: PlayerPalette) {
        // First every cut edge, then every surface: an edge only shows where nothing lies below it.
        canvas.save()
        canvas.translate(0f, THICKNESS)
        for (id in shapes.paths.indices) {
            if (!shapes.visible[id]) continue
            paint.color = palette.edge[id]
            canvas.drawPath(shapes.paths[id], paint)
        }
        canvas.restore()
        for (id in shapes.paths.indices) {
            if (!shapes.visible[id]) continue
            paint.color = palette.territory[id]
            canvas.drawPath(shapes.paths[id], paint)
            // A border in the player's colour, or a cartoon ink line on maps that have one.
            edgePaint.color = if (palette.inkLine != 0) palette.inkLine else palette.player[id]
            edgePaint.strokeWidth = if (palette.inkLine != 0) INK_BORDER else BORDER
            canvas.drawPath(shapes.paths[id], edgePaint)
        }
    }

    /** Just the flat shapes, for the mini-map. */
    fun drawMini(canvas: Canvas, palette: PlayerPalette) {
        val g = grid ?: return
        paint.color = palette.neutralTile
        canvas.drawCircle(g.center, g.center, g.radius, paint)
        canvas.save()
        canvas.clipPath(page)
        for (id in current.paths.indices) {
            if (!current.visible[id]) continue
            paint.color = palette.player[id]
            canvas.drawPath(current.paths[id], paint)
        }
        canvas.restore()
    }

    private companion object {
        /** In board cells. */
        const val THICKNESS = 1.3f
        const val BORDER = 0.55f
        const val INK_BORDER = 0.9f
        const val EDGE = 4f
    }
}
