package com.genoma.territoryconqueror.game.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.Shader
import com.genoma.territoryconqueror.map.GameMap
import java.util.Random
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * The pictures a map is drawn with, painted once in code (there are no image files): a seamless
 * tile of its ground, a tile of the land around the page, and an atlas with its decorations
 * (flowers, cacti, trees...). [MapPainter] draws them on the board; what each map holds is
 * described in [MapScenes].
 *
 * Painting takes a few dozen milliseconds, so it is done once per map and kept ([of]). The
 * bitmaps are never changed afterwards, so the game thread and the menus can share them.
 */
internal class MapArt private constructor(
    /** Seamless, [TILE_CELLS] board cells across. */
    val ground: Bitmap,
    /** Seamless, [TILE_CELLS] board cells across. */
    val surroundings: Bitmap,
    /** A see-through tile of light glints that drifts over the ground (water), or null. */
    val shimmer: Bitmap?,
    val atlas: Bitmap,
    val scene: MapScene,
) {
    companion object {
        /** How many board cells one tile covers. */
        const val TILE_CELLS = 32f

        private const val TILE_PX = 384
        private const val SLOT_PX = 96
        private const val ATLAS_SLOTS = 8

        /** Keeps a sprite's neighbours in the atlas from bleeding into it when scaled. */
        private const val PAD_PX = 2

        private val cache = HashMap<String, MapArt>()

        /** The art of [map], painted on first use; null for the classic page, which has none. */
        fun of(map: GameMap): MapArt? {
            val scene = MapScenes.of(map.kind) ?: return null
            return synchronized(cache) { cache.getOrPut(map.id) { paint(scene) } }
        }

        private fun paint(scene: MapScene): MapArt {
            val seed = scene.seed
            return MapArt(
                ground = tile(scene.groundBase, Random(seed)) { scene.ground(this, it) },
                surroundings = tile(scene.aroundBase, Random(seed + 1)) { scene.around(this, it) },
                shimmer = scene.shimmer?.let { painter -> tile(0, Random(seed + 2)) { painter(this, it) } },
                atlas = atlas(scene.allSprites),
                scene = scene,
            )
        }

        private fun tile(base: Int, random: Random, painter: Brush.(Random) -> Unit): Bitmap {
            val bitmap = Bitmap.createBitmap(TILE_PX, TILE_PX, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.drawColor(base)
            canvas.scale(TILE_PX / TILE_CELLS, TILE_PX / TILE_CELLS)
            Brush(canvas, wrapSize = TILE_CELLS).painter(random)
            return bitmap
        }

        /** Big sprites take 2 x 2 slots, the others one; they are packed row by row. */
        private fun atlas(sprites: List<MapSprite>): Bitmap {
            var col = 0
            var row = 0
            var rowHeight = 1
            for (sprite in sprites.sortedByDescending { it.slots }) {
                if (col + sprite.slots > ATLAS_SLOTS) {
                    col = 0
                    row += rowHeight
                    rowHeight = 1
                }
                val left = col * SLOT_PX
                val top = row * SLOT_PX
                val side = sprite.slots * SLOT_PX
                sprite.src.set(left + PAD_PX, top + PAD_PX, left + side - PAD_PX, top + side - PAD_PX)
                col += sprite.slots
                rowHeight = max(rowHeight, sprite.slots)
            }
            val bitmap = Bitmap.createBitmap(ATLAS_SLOTS * SLOT_PX, max(1, row + rowHeight) * SLOT_PX, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val brush = Brush(canvas)
            for (sprite in sprites) {
                canvas.save()
                canvas.clipRect(sprite.src)
                canvas.translate(sprite.src.left.toFloat(), sprite.src.top.toFloat())
                canvas.scale(sprite.src.width() / MapSprite.SIZE, sprite.src.height() / MapSprite.SIZE)
                sprite.paint(brush)
                canvas.restore()
            }
            return bitmap
        }
    }
}

/**
 * A small picture of a map, painted in a 100 x 100 box ([SIZE]) and shown [size] board cells
 * across.
 */
internal class MapSprite(
    /** Width and height on the board, in cells. */
    val size: Float,
    /** How often it is picked among the others of its set. */
    val weight: Float = 1f,
    /** Large things (trees) get 2 x 2 atlas slots so they stay sharp. */
    big: Boolean = false,
    val paint: Brush.() -> Unit,
) {
    val slots: Int = if (big) 2 else 1

    /** Where it sits in its map's atlas (set when the atlas is painted). */
    val src = Rect()

    companion object {
        const val SIZE = 100f
    }
}

/**
 * A ring of sprites around the page: hedges, treetops, islands.
 * @param gap from the page's edge (and its shore) to the sprites' centres, in cells.
 * @param spacing between neighbours along the ring, in cells.
 * @param keep the share of places that get a sprite (1 = all).
 */
internal class RimRing(val gap: Float, val spacing: Float, val sprites: List<MapSprite>, val keep: Float = 1f)

/** How the things over a map move (see [Drift]). */
internal enum class DriftStyle {
    /** Leaves and petals: drift down the screen, swaying, turning and tumbling. */
    FALL,

    /** Butterflies: fly in loose loops, facing where they go, wings beating. Painted facing up. */
    FLUTTER,

    /** Blown sand: streaks carried fast by the wind, fading in and out in gusts. Painted lying flat, blowing right. */
    GUST,
}

/**
 * Things that move over the whole board, above the land and trails but below the players: falling
 * leaves, butterflies, blowing sand. The board is seen from above, so "falling" is a slow drift down
 * the screen, with a shadow on the ground below.
 */
internal class Drift(
    val sprites: List<MapSprite>,
    /** How many in each 100 x 100 board cells. */
    val count: Int,
    val style: DriftStyle = DriftStyle.FALL,
    /** Cells per second down the screen. */
    val fall: Float,
    /** Cells per second sideways. */
    val side: Float,
    /** In cells: how far a falling leaf sways, how wide a butterfly's loops are, how much sand wobbles. */
    val sway: Float,
    /** Falling: turns per second. Butterflies: wing beats per second. */
    val spin: Float = 0f,
    /** How far below it its shadow lies, in cells (0 = no shadow). */
    val height: Float = 0f,
)

/**
 * Cars driving along the streets around the page (City), below everything on the board: the page
 * hides them as they pass under its edge. Streets run every [block] cells both ways, centred on
 * multiples of [block] (where the surroundings tile puts them), with a lane each way.
 */
internal class Traffic(
    /** Painted facing up. */
    val cars: List<MapSprite>,
    /** How many in each 100 x 100 board cells. */
    val count: Int,
    val block: Float,
    /** From a street's middle to the middle of each lane, in cells. */
    val lane: Float,
    /** Cells per second. */
    val speed: Float,
)

/** What a map's art holds; [MapScenes] has one per map kind. */
internal class MapScene(
    /** Fixes the random patterns, so a map looks the same every time. */
    val seed: Long,
    val groundBase: Int,
    val ground: Brush.(Random) -> Unit,
    val aroundBase: Int,
    val around: Brush.(Random) -> Unit,
    val shimmer: (Brush.(Random) -> Unit)? = null,
    /** Scattered over the page. */
    val groundSprites: List<MapSprite>,
    /** One place for a decoration every this many cells, each way. */
    val spacing: Float,
    /** The share of places that get one. */
    val density: Float,
    /** Opacity of the decorations on the ground (under water they look a little faded). */
    val groundAlpha: Int = 255,
    val rings: List<RimRing>,
    /** Leaves or petals drifting over the board, or null. */
    val drift: Drift? = null,
    /** How fast the land around the page drifts by, in cells per second (the sea's waves), or 0. */
    val flow: Float = 0f,
    /** Cars on the streets around the page, or null. */
    val traffic: Traffic? = null,
) {
    val allSprites: List<MapSprite> =
        (groundSprites + rings.flatMap { it.sprites } + drift?.sprites.orEmpty() + traffic?.cars.orEmpty()).distinct()
}

/**
 * Painting helpers for map art. Shapes are given in the caller's units: board cells for tiles,
 * a 100 x 100 box for sprites.
 *
 * @param wrapSize for seamless tiles: [wrapped] repeats a shape that crosses an edge on the other
 * side, so the tile has no seams.
 */
internal class Brush(val canvas: Canvas, private val wrapSize: Float = 0f) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()

    private fun fill(color: Int): Paint = paint.apply {
        style = Paint.Style.FILL
        shader = null
        this.color = color
    }

    private fun stroke(color: Int, width: Float): Paint = paint.apply {
        style = Paint.Style.STROKE
        shader = null
        this.color = color
        strokeWidth = width
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    fun rect(left: Float, top: Float, right: Float, bottom: Float, color: Int) = canvas.drawRect(left, top, right, bottom, fill(color))

    fun roundRect(left: Float, top: Float, right: Float, bottom: Float, radius: Float, color: Int) =
        canvas.drawRoundRect(left, top, right, bottom, radius, radius, fill(color))

    fun circle(x: Float, y: Float, r: Float, color: Int) = canvas.drawCircle(x, y, r, fill(color))

    fun ring(x: Float, y: Float, r: Float, width: Float, color: Int) = canvas.drawCircle(x, y, r, stroke(color, width))

    fun oval(x: Float, y: Float, rx: Float, ry: Float, color: Int, degrees: Float = 0f) = turned(degrees, x, y) {
        canvas.drawOval(x - rx, y - ry, x + rx, y + ry, fill(color))
    }

    fun ovalLine(x: Float, y: Float, rx: Float, ry: Float, width: Float, color: Int, degrees: Float = 0f) = turned(degrees, x, y) {
        canvas.drawOval(x - rx, y - ry, x + rx, y + ry, stroke(color, width))
    }

    fun line(x1: Float, y1: Float, x2: Float, y2: Float, width: Float, color: Int) = canvas.drawLine(x1, y1, x2, y2, stroke(color, width))

    /** An arc of the circle around (x, y), from [start] degrees (0 = right, clockwise) through [sweep]. */
    fun arc(x: Float, y: Float, r: Float, start: Float, sweep: Float, width: Float, color: Int) =
        canvas.drawArc(x - r, y - r, x + r, y + r, start, sweep, false, stroke(color, width))

    /** A slice of the circle around (x, y), filled: a fan. */
    fun fan(x: Float, y: Float, r: Float, start: Float, sweep: Float, color: Int) =
        canvas.drawArc(x - r, y - r, x + r, y + r, start, sweep, true, fill(color))

    /** A soft round glow or blotch, fading out to its edge. */
    fun soft(x: Float, y: Float, r: Float, color: Int) {
        paint.style = Paint.Style.FILL
        paint.shader = RadialGradient(x, y, r, color, color and 0x00FFFFFF, Shader.TileMode.CLAMP)
        canvas.drawCircle(x, y, r, paint)
        paint.shader = null
    }

    fun shape(color: Int, build: Path.() -> Unit) {
        path.rewind()
        path.build()
        canvas.drawPath(path, fill(color))
    }

    fun shapeLine(color: Int, width: Float, build: Path.() -> Unit) {
        path.rewind()
        path.build()
        canvas.drawPath(path, stroke(color, width))
    }

    /** A star with [points] tips, the first pointing at [degrees] (-90 = up). */
    fun star(x: Float, y: Float, points: Int, outer: Float, inner: Float, color: Int, degrees: Float = -90f) =
        shape(color) { starPath(x, y, points, outer, inner, degrees) }

    fun starLine(x: Float, y: Float, points: Int, outer: Float, inner: Float, width: Float, color: Int, degrees: Float = -90f) =
        shapeLine(color, width) { starPath(x, y, points, outer, inner, degrees) }

    private fun Path.starPath(x: Float, y: Float, points: Int, outer: Float, inner: Float, degrees: Float) {
        for (k in 0 until points * 2) {
            val r = if (k % 2 == 0) outer else inner
            val a = (degrees * PI / 180 + k * PI / points).toFloat()
            if (k == 0) moveTo(x + cos(a) * r, y + sin(a) * r) else lineTo(x + cos(a) * r, y + sin(a) * r)
        }
        close()
    }

    /** Runs [block] with the canvas turned by [degrees] around (px, py). */
    inline fun turned(degrees: Float, px: Float, py: Float, block: Brush.() -> Unit) {
        if (degrees == 0f) {
            block()
            return
        }
        canvas.save()
        canvas.rotate(degrees, px, py)
        block()
        canvas.restore()
    }

    /**
     * Draws [block] at (x, y), and again one tile over on each side it comes within [reach] of, so a
     * shape crossing the tile's edge continues on the opposite edge.
     */
    inline fun wrapped(x: Float, y: Float, reach: Float, block: Brush.(Float, Float) -> Unit) {
        val w = wrapSizeOrZero()
        for (ox in -1..1) for (oy in -1..1) {
            val px = x + ox * w
            val py = y + oy * w
            if ((ox == 0 && oy == 0) || (w > 0f && px + reach > 0f && px - reach < w && py + reach > 0f && py - reach < w)) block(px, py)
        }
    }

    fun wrapSizeOrZero(): Float = wrapSize
}
