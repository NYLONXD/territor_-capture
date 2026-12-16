package com.territoryconqueror.game.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import com.territoryconqueror.core.engine.World
import com.territoryconqueror.core.layout.BoardLayout
import com.territoryconqueror.core.model.Grid
import com.territoryconqueror.core.model.MatchPhase
import com.territoryconqueror.theme.GameTheme
import com.territoryconqueror.theme.GameThemes
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sin

/**
 * Draws a [World] onto a canvas. It reads the world and never modifies it.
 *
 * Runs on the game thread between simulation steps, so it always sees a consistent snapshot.
 *
 * Performance strategy (no per-frame allocations):
 * - Territory is a tiny bitmap with one pixel per cell, scaled up with nearest-neighbour filtering.
 *   Pixels are rewritten only when the grid changes or a capture animation is running.
 * - The rounded-tile grid look comes from a static mask bitmap (opaque gaps, anti-aliased rounded
 *   holes) that is built once per surface size and drawn over the colour bitmap.
 * - Trails, heads and effects are a handful of vector draws with pre-allocated Paint/Path objects.
 *
 * Colours come from [palette], which [applyTheme] replaces when a match starts. The renderer never
 * reads Compose state, so the theme stays fixed for the whole match.
 */
class GameRenderer(private val density: Float) {

    /** Colour tables of the current theme. Only touched on the game thread. */
    private var palette = PlayerPalette(GameThemes.Default)

    private var surfaceWidth = 0
    private var surfaceHeight = 0

    private var layout: BoardLayout? = null
    private var cellBitmap: Bitmap? = null
    private var cellPixels = IntArray(0)
    private var maskBitmap: Bitmap? = null

    private var renderedGrid: Grid? = null
    private var renderedVersion = -1
    private var animating = false

    private val boardDst = Rect()
    private val plateRect = RectF()

    private val pixelPaint = Paint().apply {
        isFilterBitmap = false
        isAntiAlias = false
        isDither = false
    }
    private val platePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.boardPlate }
    private val outlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = palette.boardOutline
    }
    private val trailGlowPaint = strokePaint()
    private val trailPaint = strokePaint()
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val trailPath = Path()

    /**
     * Switches to [theme]'s colours. Called on the game thread when a match starts, never during
     * one. Rebuilding the colour tables and the tile mask allocates, which is fine here but would
     * not be inside [render].
     */
    fun applyTheme(theme: GameTheme) {
        if (theme == palette.theme) return
        palette = PlayerPalette(theme)
        platePaint.color = palette.boardPlate
        outlinePaint.color = palette.boardOutline
        layout = null // the tile mask is painted in the plate colour: rebuild it on the next frame
    }

    /** Called on the game thread whenever the surface size changes. */
    fun onSurfaceSize(width: Int, height: Int) {
        if (width == surfaceWidth && height == surfaceHeight) return
        surfaceWidth = width
        surfaceHeight = height
        layout = null
    }

    /**
     * @param alpha interpolation between the previous and current player positions (0..1).
     * @param now fractional tick for animations.
     * @param localPlayerId the player this phone controls (head ring, trail danger pulse).
     */
    fun render(canvas: Canvas, world: World, alpha: Float, now: Float, localPlayerId: Int) {
        canvas.drawColor(palette.screen)
        val l = ensureLayout(world) ?: return
        drawBoard(canvas, world, l, now)
        drawTrails(canvas, world, l, alpha, now, localPlayerId)
        drawEffects(canvas, world, l, alpha, now)
        drawHeads(canvas, world, l, alpha, now, localPlayerId)
    }

    // ---------------------------------------------------------------------------------------------
    // Layout & caches
    // ---------------------------------------------------------------------------------------------

    private fun ensureLayout(world: World): BoardLayout? {
        if (surfaceWidth <= 0 || surfaceHeight <= 0) return null
        val grid = world.grid
        val current = layout
        if (current != null && current.columns == grid.width && current.rows == grid.height) {
            if (renderedGrid !== grid) {
                renderedGrid = grid
                renderedVersion = -1
            }
            return current
        }

        val l = BoardLayout.compute(surfaceWidth, surfaceHeight, density, grid.width, grid.height)
        layout = l
        boardDst.set(l.left, l.top, l.right, l.bottom)

        val existing = cellBitmap
        if (existing == null || existing.width != grid.width || existing.height != grid.height) {
            existing?.recycle()
            cellBitmap = Bitmap.createBitmap(grid.width, grid.height, Bitmap.Config.ARGB_8888)
            cellPixels = IntArray(grid.cellCount)
        }
        maskBitmap?.recycle()
        maskBitmap = buildTileMask(l)

        renderedGrid = grid
        renderedVersion = -1
        return l
    }

    /** Board-sized overlay: opaque plate colour with a rounded transparent "window" per cell. */
    private fun buildTileMask(l: BoardLayout): Bitmap {
        val bitmap = Bitmap.createBitmap(l.boardWidth, l.boardHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(palette.boardPlate)
        val clear = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        }
        val cs = l.cellSize.toFloat()
        val inset = max(0.75f, cs * 0.08f)
        val radius = cs * 0.26f
        for (row in 0 until l.rows) {
            val y = row * cs
            for (col in 0 until l.columns) {
                val x = col * cs
                canvas.drawRoundRect(x + inset, y + inset, x + cs - inset, y + cs - inset, radius, radius, clear)
            }
        }
        return bitmap
    }

    // ---------------------------------------------------------------------------------------------
    // Board
    // ---------------------------------------------------------------------------------------------

    private fun drawBoard(canvas: Canvas, world: World, l: BoardLayout, now: Float) {
        val cs = l.cellSize.toFloat()
        val pad = cs * 0.6f
        val corner = cs * 0.9f
        plateRect.set(l.left - pad, l.top - pad, l.right + pad, l.bottom + pad)
        canvas.drawRoundRect(plateRect, corner, corner, platePaint)
        outlinePaint.strokeWidth = max(1f, density)
        canvas.drawRoundRect(plateRect, corner, corner, outlinePaint)

        updateCellPixels(world, now)
        cellBitmap?.let { canvas.drawBitmap(it, null, boardDst, pixelPaint) }
        maskBitmap?.let { canvas.drawBitmap(it, l.left.toFloat(), l.top.toFloat(), null) }
    }

    private fun updateCellPixels(world: World, now: Float) {
        val grid = world.grid
        val bitmap = cellBitmap ?: return
        if (grid.version == renderedVersion && !animating) return
        renderedVersion = grid.version

        val owner = grid.owner
        val trail = grid.trail
        val previous = grid.previousOwner
        val changeTick = grid.changeTick
        var stillAnimating = false
        for (i in 0 until grid.cellCount) {
            val elapsed = now - changeTick[i]
            var color = if (elapsed < CAPTURE_ANIM_TICKS) {
                stillAnimating = true
                animatedColor(previous[i], owner[i], elapsed)
            } else {
                palette.territoryColor(owner[i])
            }
            val trailOwner = trail[i]
            if (trailOwner >= 0) color = ColorMath.lerp(color, palette.player[trailOwner], TRAIL_TINT)
            cellPixels[i] = color
        }
        animating = stillAnimating
        bitmap.setPixels(cellPixels, 0, grid.width, 0, 0, grid.width, grid.height)
    }

    /** Captured cells flash bright then settle. Released cells simply fade back to neutral. */
    private fun animatedColor(previousOwner: Int, owner: Int, elapsed: Float): Int {
        val from = palette.territoryColor(previousOwner)
        if (elapsed < 0f) return from // the ripple has not reached this cell yet
        val t = elapsed / CAPTURE_ANIM_TICKS
        if (owner < 0) return ColorMath.lerp(from, palette.neutralTile, t)
        return if (t < FLASH_PEAK) {
            ColorMath.lerp(from, palette.flash[owner], t / FLASH_PEAK)
        } else {
            ColorMath.lerp(palette.flash[owner], palette.territory[owner], (t - FLASH_PEAK) / (1f - FLASH_PEAK))
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Trails
    // ---------------------------------------------------------------------------------------------

    private fun drawTrails(canvas: Canvas, world: World, l: BoardLayout, alpha: Float, now: Float, localPlayerId: Int) {
        val grid = world.grid
        val cs = l.cellSize.toFloat()
        val danger = trailDanger(world, localPlayerId)
        for (p in world.players) {
            if (!p.alive || p.trailLength == 0) continue

            trailPath.rewind()
            val first = p.trail[0]
            val firstX = l.centerX(grid.xOf(first).toFloat())
            val firstY = l.centerY(grid.yOf(first).toFloat())
            if (p.trailAnchor >= 0) {
                // Start at the territory edge, halfway between the home cell and the first trail cell.
                val ax = (grid.xOf(p.trailAnchor) + grid.xOf(first)) * 0.5f
                val ay = (grid.yOf(p.trailAnchor) + grid.yOf(first)) * 0.5f
                trailPath.moveTo(l.centerX(ax), l.centerY(ay))
                trailPath.lineTo(firstX, firstY)
            } else {
                trailPath.moveTo(firstX, firstY)
            }
            for (k in 1 until p.trailLength) {
                val c = p.trail[k]
                trailPath.lineTo(l.centerX(grid.xOf(c).toFloat()), l.centerY(grid.yOf(c).toFloat()))
            }
            trailPath.lineTo(l.centerX(lerp(p.prevRenderX, p.renderX, alpha)), l.centerY(lerp(p.prevRenderY, p.renderY, alpha)))

            val baseGlow = palette.theme.board.trailGlowAlpha
            var glowAlpha = baseGlow
            if (p.id == localPlayerId && danger > 0f) {
                // Exposed and threatened: the glow pulses as a warning.
                glowAlpha = (baseGlow + danger * (90 + 60 * sin(now * 0.45f))).toInt()
            }
            trailGlowPaint.color = ColorMath.withAlpha(palette.player[p.id], glowAlpha)
            trailGlowPaint.strokeWidth = cs * 0.95f
            canvas.drawPath(trailPath, trailGlowPaint)

            trailPaint.color = palette.trailCore[p.id]
            trailPaint.strokeWidth = max(1.5f, cs * 0.34f)
            canvas.drawPath(trailPath, trailPaint)
        }
    }

    /** 0 = safe, 1 = an enemy is touching distance from the local player's trail. */
    private fun trailDanger(world: World, localPlayerId: Int): Float {
        val me = world.players.getOrNull(localPlayerId) ?: return 0f
        if (!me.alive || me.trailLength == 0) return 0f
        val grid = world.grid
        var best = Int.MAX_VALUE
        for (e in world.players) {
            if (e.id == localPlayerId || !e.alive) continue
            for (k in 0 until me.trailLength) {
                val c = me.trail[k]
                val d = abs(e.x - grid.xOf(c)) + abs(e.y - grid.yOf(c))
                if (d < best) best = d
            }
        }
        return if (best >= DANGER_RANGE) 0f else 1f - best.toFloat() / DANGER_RANGE
    }

    // ---------------------------------------------------------------------------------------------
    // Heads & effects
    // ---------------------------------------------------------------------------------------------

    private fun drawHeads(canvas: Canvas, world: World, l: BoardLayout, alpha: Float, now: Float, localPlayerId: Int) {
        val cs = l.cellSize.toFloat()
        for (p in world.players) {
            if (!p.alive) continue
            val hx = l.centerX(lerp(p.prevRenderX, p.renderX, alpha))
            val hy = l.centerY(lerp(p.prevRenderY, p.renderY, alpha))
            val color = palette.player[p.id]

            fillPaint.color = ColorMath.withAlpha(color, 48)
            canvas.drawCircle(hx, hy, cs * 1.05f, fillPaint)
            fillPaint.color = color
            canvas.drawCircle(hx, hy, cs * 0.58f, fillPaint)
            // A small "eye" looking where the player is heading.
            fillPaint.color = PlayerPalette.WHITE
            canvas.drawCircle(hx + p.direction.dx * cs * 0.16f, hy + p.direction.dy * cs * 0.16f, cs * 0.2f, fillPaint)

            if (p.id == localPlayerId) {
                ringPaint.strokeWidth = max(1f, cs * 0.09f)
                if (world.phase == MatchPhase.COUNTDOWN) {
                    // "This is you": a beacon pulse while the countdown runs.
                    val pulse = (now % 45f) / 45f
                    ringPaint.color = ColorMath.withAlpha(color, ((1f - pulse) * 220).toInt())
                    canvas.drawCircle(hx, hy, cs * (0.9f + pulse * 2.4f), ringPaint)
                }
                ringPaint.color = ColorMath.withAlpha(PlayerPalette.WHITE, 150)
                canvas.drawCircle(hx, hy, cs * 0.86f, ringPaint)
            }
        }
    }

    private fun drawEffects(canvas: Canvas, world: World, l: BoardLayout, alpha: Float, now: Float) {
        val cs = l.cellSize.toFloat()
        for (p in world.players) {
            // Elimination burst: an expanding, fading ring where the player fell.
            val sinceElimination = now - p.eliminatedAtTick
            if (!p.alive && sinceElimination >= 0f && sinceElimination < BURST_TICKS) {
                val t = sinceElimination / BURST_TICKS
                ringPaint.color = ColorMath.withAlpha(palette.player[p.id], ((1f - t) * 255).toInt())
                ringPaint.strokeWidth = cs * 0.4f * (1f - t) + 1f
                canvas.drawCircle(l.centerX(p.renderX), l.centerY(p.renderY), cs * (0.6f + t * 3.4f), ringPaint)
            }
            // Broken trail: a quick white ring on the head.
            val sinceBreak = now - p.lastTrailBreakTick
            if (p.alive && sinceBreak >= 0f && sinceBreak < BREAK_TICKS) {
                val t = sinceBreak / BREAK_TICKS
                ringPaint.color = ColorMath.withAlpha(PlayerPalette.WHITE, ((1f - t) * 210).toInt())
                ringPaint.strokeWidth = cs * 0.25f * (1f - t) + 1f
                val hx = l.centerX(lerp(p.prevRenderX, p.renderX, alpha))
                val hy = l.centerY(lerp(p.prevRenderY, p.renderY, alpha))
                canvas.drawCircle(hx, hy, cs * (0.7f + t * 1.8f), ringPaint)
            }
        }
    }

    private fun strokePaint() = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

    private companion object {
        const val CAPTURE_ANIM_TICKS = 26f
        const val FLASH_PEAK = 0.3f
        const val TRAIL_TINT = 0.3f
        const val BURST_TICKS = 40f
        const val BREAK_TICKS = 24f
        const val DANGER_RANGE = 7
    }
}
