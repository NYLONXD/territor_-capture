package com.genoma.territoryconqueror.game.render

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.genoma.territoryconqueror.core.engine.World
import com.genoma.territoryconqueror.core.geometry.TerritoryOutline
import com.genoma.territoryconqueror.core.model.Grid
import com.genoma.territoryconqueror.core.model.PlayerIds
import com.genoma.territoryconqueror.effects.EffectsConfig
import com.genoma.territoryconqueror.effects.EffectsConfig.Arena
import com.genoma.territoryconqueror.effects.EffectsConfig.Capture
import com.genoma.territoryconqueror.effects.EffectsConfig.Confetti
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Draws the round page and everyone's land on it, as smooth shapes cut out of thick paper.
 *
 * The shapes ([TerritoryOutline]) are rebuilt only when land changes hands. The change then spreads
 * over the page like ink, in a growing circle from where it happened: inside the circle the new
 * state is drawn, outside it the old one. A real capture has a bright edge that rides the front of
 * the circle, glows on for a moment and throws up scraps of paper (sizes: [EffectsConfig]).
 *
 * The page itself (its ground, edge and border) comes from the map ([MapPainter]), the pattern
 * printed on everyone's land from [LandPattern].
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

    /** The change is a capture worth showing off, this big (0..1). */
    private var shines = false
    private var strength = 0f
    private var glowTicks = 1f

    // Reused by [update].
    private val changed = BooleanArray(PlayerIds.MAX)
    private val gains = IntArray(PlayerIds.MAX)
    private val picks = IntArray(Confetti.COUNT_BIG)

    /** The longest [update] since this was last read, in nanoseconds (for [com.genoma.territoryconqueror.game.FrameMeter]). */
    private var slowestUpdate = 0L

    fun takeSlowestUpdate(): Long = slowestUpdate.also { slowestUpdate = 0L }

    /** The patterns for [patternFor], painted again only when the colours change (a new match). */
    private var pattern: LandPattern? = null
    private var patternFor: PlayerPalette? = null
    private val landPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    private val page = Path()
    private val ink = Path()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
    }

    /**
     * Catches up with the world. Cheap when no land changed hands.
     *
     * @param confetti where a capture's scraps of paper go, or null for none.
     * @param still land changes hands on the spot instead of spreading (reduced motion).
     */
    fun update(world: World, now: Float, palette: PlayerPalette, confetti: Particles?, still: Boolean, localPlayerId: Int) {
        val g = world.grid
        if (g !== grid) {
            start(g, now)
        } else if (g.version == version) {
            return
        }
        version = g.version
        val startedAt = System.nanoTime()

        // What changed, and who gained most by it?
        changed.fill(false)
        gains.fill(0)
        var anyChange = false
        var opening = true // the starting territories: nobody had any land yet
        for (i in owners.indices) {
            val was = owners[i]
            val isNow = g.owner[i]
            if (was >= 0) opening = false
            if (was == isNow) continue
            if (was >= 0) {
                changed[was] = true
                anyChange = true
            }
            if (isNow >= 0) {
                changed[isNow] = true
                gains[isNow]++
                anyChange = true
            }
        }
        if (!anyChange) return
        var winner = PlayerIds.NONE
        if (!opening) {
            for (id in gains.indices) if (gains[id] > 0 && (winner == PlayerIds.NONE || gains[id] > gains[winner])) winner = id
        }
        val percent = if (winner == PlayerIds.NONE) 0f else g.percentOf(gains[winner])
        val real = winner != PlayerIds.NONE && percent >= Capture.MIN_PERCENT

        // Players nibble at borders all the time. That must not cut short a capture still on show, and
        // nothing a rival captures cuts short your own: their land then simply appears.
        val showing = shines && now - revealStart < revealTicks + glowTicks
        val yours = gainer == localPlayerId && winner != localPlayerId
        if (showing && winner != PlayerIds.NONE && (!real || yours)) {
            g.owner.copyInto(owners)
            retrace(g)
            slowestUpdate = max(slowestUpdate, System.nanoTime() - startedAt)
            return
        }

        val ticksPerSecond = world.config.ticksPerSecond
        gainer = winner
        shines = real
        strength = Capture.strength(percent)
        glowTicks = Capture.GLOW_SECONDS * ticksPerSecond
        revealTicks = when {
            still -> 0f
            opening -> Capture.OPENING_SECONDS * ticksPerSecond
            else -> Capture.FILL_SECONDS * ticksPerSecond
        }
        when {
            opening -> setOrigin(g.center, g.center)
            winner != PlayerIds.NONE -> setOrigin(world.players[winner].x, world.players[winner].y)
            else -> world.players.maxBy { it.eliminatedAtTick }.let { setOrigin(it.x, it.y) } // land set free
        }

        // Scraps of paper start from cells spread evenly over the new land.
        val scraps = if (confetti == null || !real) {
            0
        } else {
            val count = EffectsConfig.between(Confetti.COUNT_SMALL.toFloat(), Confetti.COUNT_BIG.toFloat(), strength)
            (if (winner == localPlayerId) count else count * Confetti.RIVAL_SHARE).toInt().coerceIn(1, picks.size)
        }
        val every = if (scraps == 0) 1 else max(1, gains[winner] / scraps)
        var gained = 0
        var picked = 0
        var farthest = 0f
        for (i in owners.indices) {
            val isNow = g.owner[i]
            if (owners[i] == isNow) continue
            farthest = max(farthest, hypot(g.xOf(i) + 0.5f - revealX, g.yOf(i) + 0.5f - revealY))
            if (isNow == winner && picked < scraps && gained++ % every == 0) picks[picked++] = i
            owners[i] = isNow
        }
        revealStart = now
        revealRadius = farthest + EDGE

        before.copyFrom(current)
        retrace(g)
        if (confetti != null) for (k in 0 until picked) throwScrap(confetti, g, picks[k], k, palette)
        slowestUpdate = max(slowestUpdate, System.nanoTime() - startedAt)
    }

    /** Draws the outlines of everyone in [changed] anew. */
    private fun retrace(g: Grid) {
        for (id in 0 until PlayerIds.MAX) {
            if (!changed[id]) continue
            val path = current.paths[id]
            path.rewind()
            sink.path = path
            current.visible[id] = outline!!.trace(g.owner, id, sink)
        }
    }

    /** One scrap of the gainer's paper, flung outward from [cell] the moment the edge gets there. */
    private fun throwScrap(confetti: Particles, g: Grid, cell: Int, k: Int, palette: PlayerPalette) {
        val x = g.xOf(cell) + confetti.random()
        val y = g.yOf(cell) + confetti.random()
        val distance = max(0.1f, hypot(x - revealX, y - revealY))
        // The circle slows down as it grows (see draw): when does it reach this distance?
        val reached = (distance / revealRadius).coerceIn(0f, 1f)
        val delay = (1f - sqrt(1f - reached)) * Capture.FILL_SECONDS
        val speed = confetti.random(Confetti.SPEED_MIN, Confetti.SPEED_MAX)
        confetti.throwOne(
            x = x,
            y = y,
            vx = (x - revealX) / distance * speed,
            vy = (y - revealY) / distance * speed - Confetti.LIFT,
            size = confetti.random(Confetti.SIZE_MIN, Confetti.SIZE_MAX),
            life = confetti.random(Confetti.LIFE_MIN, Confetti.LIFE_MAX),
            spin = confetti.random(-Confetti.SPIN, Confetti.SPIN),
            color = when (k % 4) {
                0 -> palette.player[gainer]
                1 -> palette.trailCore[gainer]
                2 -> palette.flash[gainer]
                else -> palette.edge[gainer]
            },
            delay = delay,
        )
    }

    private fun start(g: Grid, now: Float) {
        grid = g
        outline = TerritoryOutline(g.size)
        owners = IntArray(g.cellCount) { if (g.owner[it] == PlayerIds.OUTSIDE) PlayerIds.OUTSIDE else PlayerIds.NEUTRAL }
        before = Shapes()
        current = Shapes()
        revealStart = now - 1000f
        gainer = PlayerIds.NONE
        shines = false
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
        val t = if (revealTicks <= 0f) 1f else ((now - revealStart) / revealTicks).coerceIn(0f, 1f)
        val front = max(0.1f, revealRadius * (1f - (1f - t) * (1f - t)))
        if (t >= 1f) {
            drawShapes(canvas, current, palette)
        } else {
            drawShapes(canvas, before, palette)
            ink.rewind()
            ink.addCircle(revealX, revealY, front, Path.Direction.CW)
            canvas.save()
            canvas.clipPath(ink)
            scenery.drawGround(canvas, g.center, g.center, g.radius, palette, view) // land set free shows the ground again
            drawShapes(canvas, current, palette)
            canvas.restore()
        }
        if (shines) drawShine(canvas, palette, now, front, filling = t < 1f)
        canvas.restore()
        scenery.drawBorder(canvas, g.center, g.center, g.radius, palette)
    }

    /** New land shines, brightest along its edge and along the front of the circle still filling it. */
    private fun drawShine(canvas: Canvas, palette: PlayerPalette, now: Float, front: Float, filling: Boolean) {
        val left = 1f - (now - revealStart) / (revealTicks + glowTicks)
        if (left <= 0f || left > 1f) return
        canvas.save()
        // Only what is new: the gainer's land now, without what they already had.
        canvas.clipPath(current.paths[gainer])
        canvas.clipOutPath(before.paths[gainer])
        if (filling) canvas.clipPath(ink)
        paint.color = ColorMath.withAlpha(palette.flash[gainer], (left * left * Capture.SHINE_OPACITY * 255).toInt())
        canvas.drawPath(current.paths[gainer], paint)
        edgePaint.color = ColorMath.withAlpha(palette.shine[gainer], (left * Capture.EDGE_OPACITY * 255).toInt())
        // Twice as wide, because the clip cuts away the outer half.
        edgePaint.strokeWidth = 2 * EffectsConfig.between(Capture.EDGE_SMALL, Capture.EDGE_BIG, strength)
        canvas.drawPath(current.paths[gainer], edgePaint)
        if (filling) canvas.drawCircle(revealX, revealY, front, edgePaint)
        canvas.restore()
    }

    private fun drawShapes(canvas: Canvas, shapes: Shapes, palette: PlayerPalette) {
        if (palette !== patternFor) {
            pattern = LandPattern(palette)
            patternFor = palette
        }
        val fill = pattern!!.fill
        // First every shadow, then every cut edge, then every surface: a shadow or an edge only shows
        // where nothing lies below it.
        canvas.save()
        canvas.translate(0f, Arena.LAND_THICKNESS + Arena.LAND_SHADOW)
        paint.color = ColorMath.withAlpha(BLACK, (Arena.LAND_SHADOW_OPACITY * 255).toInt())
        for (id in shapes.paths.indices) if (shapes.visible[id]) canvas.drawPath(shapes.paths[id], paint)
        canvas.translate(0f, -Arena.LAND_SHADOW)
        for (id in shapes.paths.indices) {
            if (!shapes.visible[id]) continue
            paint.color = palette.edge[id]
            canvas.drawPath(shapes.paths[id], paint)
        }
        canvas.restore()
        for (id in shapes.paths.indices) {
            if (!shapes.visible[id]) continue
            landPaint.shader = fill[id]
            canvas.drawPath(shapes.paths[id], landPaint)
            // A border in the player's colour, or a cartoon ink line on maps that have one.
            edgePaint.color = if (palette.inkLine != 0) palette.inkLine else palette.player[id]
            edgePaint.strokeWidth = if (palette.inkLine != 0) Arena.LAND_LINE_INK else Arena.LAND_LINE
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
        /** How far the filling circle goes past the last new cell, in board cells. */
        const val EDGE = 4f
        const val BLACK = 0xFF000000.toInt()
    }
}
