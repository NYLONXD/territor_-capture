package com.genoma.territoryconqueror.game.render

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import com.genoma.territoryconqueror.core.model.Grid
import com.genoma.territoryconqueror.map.GameMap
import com.genoma.territoryconqueror.map.GameMaps
import java.util.Random
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

/**
 * Draws the map a match is played on: the land around the round page, the page's edge, and its
 * ground with the decorations scattered over it ([MapArt]). On [GameMaps.Classic] it draws the
 * plain page in the theme's colours, exactly as the game did before maps.
 *
 * Works in board coordinates (the caller has moved and scaled the canvas) and only draws what is
 * inside `view`, the part of the board on screen. Nothing is allocated per frame: the decorations
 * are laid out once per page ([prepare]).
 */
internal class MapPainter {

    private class Placed(val x: Float, val y: Float, val half: Float, val sprite: MapSprite)

    var map: GameMap = GameMaps.Classic
        private set
    private var art: MapArt? = null

    private var groundShader: BitmapShader? = null
    private var aroundShader: BitmapShader? = null

    private var placedFor: Grid? = null
    private var decor: Array<Placed> = emptyArray()
    private var rim: Array<Placed> = emptyArray()

    private val texture = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val spritePaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val dst = RectF()

    /** Switches to [newMap]. The first time a map is used its art is painted, which takes a moment. */
    fun setMap(newMap: GameMap) {
        if (newMap == map) return
        map = newMap
        art = MapArt.of(newMap)
        groundShader = art?.let { tiled(it.ground) }
        aroundShader = art?.let { tiled(it.surroundings) }
        groundSprites = art?.scene?.groundSprites.orEmpty()
        rimSprites = art?.scene?.rings?.flatMap { it.sprites }?.distinct().orEmpty()
        placedFor = null
    }

    private fun tiled(bitmap: Bitmap) = BitmapShader(bitmap, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT).apply {
        setLocalMatrix(Matrix().apply { setScale(MapArt.TILE_CELLS / bitmap.width, MapArt.TILE_CELLS / bitmap.height) })
    }

    /** Lays the decorations out on [g]. Cheap when they already are. */
    fun prepare(g: Grid) {
        if (g === placedFor) return
        placedFor = g
        val scene = art?.scene
        if (scene == null) {
            decor = emptyArray()
            rim = emptyArray()
            return
        }
        // The same map always looks the same.
        val random = Random(map.id.hashCode() * 31L + g.size)

        val ground = ArrayList<Placed>()
        val step = scene.spacing
        val places = ceil(g.size / step).toInt()
        for (row in 0 until places) for (col in 0 until places) {
            if (random.nextFloat() >= scene.density) continue
            val x = (col + 0.1f + 0.8f * random.nextFloat()) * step
            val y = (row + 0.1f + 0.8f * random.nextFloat()) * step
            val sprite = pick(scene.groundSprites, random)
            val size = sprite.size * DECOR_SCALE * (0.85f + 0.3f * random.nextFloat())
            // Wholly on the page: the page's edge stays clean.
            if (hypot(x - g.center, y - g.center) + size * 0.5f > g.radius - 1f) continue
            ground += Placed(x, y, size / 2, sprite)
        }

        val around = ArrayList<Placed>()
        val edge = g.radius + map.shoreWidth
        for (ring in scene.rings) {
            val distance = edge + ring.gap
            val count = max(6, (2 * PI * distance / ring.spacing).toInt())
            for (i in 0 until count) {
                if (random.nextFloat() >= ring.keep) continue
                val angle = ((i + (random.nextFloat() - 0.5f) * 0.4f) * 2 * PI / count).toFloat()
                val d = distance + (random.nextFloat() - 0.5f) * ring.spacing * 0.35f
                val sprite = ring.sprites[random.nextInt(ring.sprites.size)]
                val size = sprite.size * (0.85f + 0.3f * random.nextFloat())
                around += Placed(g.center + cos(angle) * d, g.center + sin(angle) * d, size / 2, sprite)
            }
        }

        // Lower things in front of higher ones.
        decor = ground.sortedBy { it.y }.toTypedArray()
        rim = around.sortedBy { it.y }.toTypedArray()
    }

    private fun pick(sprites: List<MapSprite>, random: Random): MapSprite {
        var left = random.nextFloat() * sprites.sumOf { it.weight.toDouble() }.toFloat()
        for (sprite in sprites) {
            left -= sprite.weight
            if (left <= 0f) return sprite
        }
        return sprites.last()
    }

    /** The land around the page. On the classic page there is none: the screen colour shows. */
    fun drawSurroundings(canvas: Canvas, view: RectF) {
        val shader = aroundShader ?: return
        texture.shader = shader
        canvas.drawRect(view, texture)
        texture.shader = null
        drawSprites(canvas, rim, view, 255)
    }

    /**
     * The page's cut edge, and around it a shadow, a beach or an ink line, as the map has.
     * (x, y) is the page's centre and [r] its radius.
     */
    fun drawPageBase(canvas: Canvas, x: Float, y: Float, r: Float, palette: PlayerPalette) {
        if (map.isClassic) {
            paint.color = palette.boardOutline
            canvas.drawCircle(x, y + PAGE_THICKNESS, r, paint)
            return
        }
        val outer = r + map.shoreWidth
        paint.color = ColorMath.withAlpha(BLACK, 45)
        canvas.drawCircle(x + 0.8f, y + PAGE_THICKNESS + 1.6f, outer + 0.6f, paint)
        if (map.shore != null) {
            line.color = ColorMath.withAlpha(WHITE, 190) // surf on the beach
            line.strokeWidth = 1.1f
            canvas.drawCircle(x, y + PAGE_THICKNESS * 0.5f, outer + 0.9f, line)
        }
        map.inkLine?.let {
            paint.color = it
            canvas.drawCircle(x, y + PAGE_THICKNESS, outer + INK_WIDTH, paint)
        }
        paint.color = palette.boardOutline
        canvas.drawCircle(x, y + PAGE_THICKNESS, outer, paint)
        map.inkLine?.let {
            paint.color = it
            canvas.drawCircle(x, y, outer + INK_WIDTH, paint)
        }
        map.shore?.let {
            paint.color = it
            canvas.drawCircle(x, y, outer, paint)
            line.color = ColorMath.lerp(it, palette.boardOutline, 0.45f) // wet sand at the water's edge
            line.strokeWidth = 1.2f
            canvas.drawCircle(x, y, r + 0.5f, line)
        }
    }

    /**
     * The page's ground and the decorations laid out by [prepare]. Also repaints land that was set
     * free. (x, y) is the page's centre and [r] its radius.
     */
    fun drawGround(canvas: Canvas, x: Float, y: Float, r: Float, palette: PlayerPalette, view: RectF) {
        val shader = groundShader
        if (shader == null) {
            paint.color = palette.neutralTile
            canvas.drawCircle(x, y, r, paint)
            return
        }
        texture.shader = shader
        canvas.drawCircle(x, y, r, texture)
        texture.shader = null
        drawSprites(canvas, decor, view, art?.scene?.groundAlpha ?: 255)
    }

    /** The map's decorations for the ground (empty on the classic page). */
    var groundSprites: List<MapSprite> = emptyList()
        private set

    /** The map's decorations for around the page (empty on the classic page). */
    var rimSprites: List<MapSprite> = emptyList()
        private set

    /** One decoration, [size] cells across, centred on (x, y): for pictures of the map. */
    fun drawSprite(canvas: Canvas, sprite: MapSprite, x: Float, y: Float, size: Float, ground: Boolean) {
        val atlas = art?.atlas ?: return
        spritePaint.alpha = if (ground) art?.scene?.groundAlpha ?: 255 else 255
        dst.set(x - size / 2, y - size / 2, x + size / 2, y + size / 2)
        canvas.drawBitmap(atlas, sprite.src, dst, spritePaint)
    }

    private fun drawSprites(canvas: Canvas, items: Array<Placed>, view: RectF, alpha: Int) {
        val atlas = art?.atlas ?: return
        spritePaint.alpha = alpha
        for (i in items.indices) {
            val p = items[i]
            if (p.x + p.half < view.left || p.x - p.half > view.right || p.y + p.half < view.top || p.y - p.half > view.bottom) continue
            dst.set(p.x - p.half, p.y - p.half, p.x + p.half, p.y + p.half)
            canvas.drawBitmap(atlas, p.sprite.src, dst, spritePaint)
        }
    }

    companion object {
        /** How far the page's cut edge shows below it, in board cells. */
        const val PAGE_THICKNESS = 2.6f

        /** Decorations on the ground are drawn this much larger than their sprites' sizes. */
        private const val DECOR_SCALE = 1.3f

        /** The cartoon outline around the page and land, in board cells. */
        const val INK_WIDTH = 0.7f

        private const val WHITE = 0xFFFFFFFF.toInt()
        private const val BLACK = 0xFF000000.toInt()
    }
}
