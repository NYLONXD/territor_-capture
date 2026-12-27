package com.genoma.territoryconqueror.game.render

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import android.graphics.Shader
import com.genoma.territoryconqueror.core.model.Grid
import com.genoma.territoryconqueror.effects.EffectsConfig.Arena
import com.genoma.territoryconqueror.map.GameMap
import com.genoma.territoryconqueror.map.GameMaps
import java.util.Random
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Draws the map a match is played on: the land around the round page, the page's edge, and its
 * ground with the decorations scattered over it ([MapArt]). On [GameMaps.Classic] the page keeps
 * the theme's colours, with a little paper grain and pencil doodles on it.
 *
 * Works in board coordinates (the caller has moved and scaled the canvas) and only draws what is
 * inside `view`, the part of the board on screen. Nothing is allocated per frame: the decorations
 * are laid out once per page ([prepare]).
 *
 * Some maps move a little ([time]): the Ocean's water shimmers and its sea drifts by, and leaves
 * or petals fall over the Forest and Anime maps ([drawDrift]).
 */
internal class MapPainter {

    private class Placed(val x: Float, val y: Float, val half: Float, val sprite: MapSprite)

    var map: GameMap = GameMaps.Classic
        private set
    private var art: MapArt? = null

    /** The pencil's colour on maps drawn with one ([MapScene.pencil]). */
    private var pencil: PorterDuffColorFilter? = null
    private var pencilColor = 0

    private var groundShader: BitmapShader? = null
    private var aroundShader: BitmapShader? = null
    private var shimmerShader: BitmapShader? = null

    /**
     * Seconds of map motion, set by the renderer every frame. Left at 0, everything stands still
     * (the pictures in the menus, or with animations switched off on the phone).
     */
    var time: Float = 0f

    // Falling leaves or petals: one repeating pattern of them, PERIOD cells square.
    private var drift: Drift? = null
    private var driftX = FloatArray(0)
    private var driftY = FloatArray(0)
    private var driftPhase = FloatArray(0)
    private var driftPace = FloatArray(0)
    private var driftHalf = FloatArray(0)
    private var driftSprite: Array<MapSprite> = emptyArray()

    // Cars, in the same repeating pattern. Each keeps to one lane: a vertical one's x, a horizontal one's y.
    private var traffic: Traffic? = null
    private var carVertical = BooleanArray(0)
    private var carDirection = FloatArray(0)
    private var carLane = FloatArray(0)
    private var carStart = FloatArray(0)
    private var carSprite: Array<MapSprite> = emptyArray()

    private var placedFor: Grid? = null
    private var decor: Array<Placed> = emptyArray()
    private var rim: Array<Placed> = emptyArray()

    private val texture = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val spritePaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val driftPaint = Paint(Paint.FILTER_BITMAP_FLAG).apply { alpha = DRIFT_ALPHA }
    private val carPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val shadowPaint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
        colorFilter = PorterDuffColorFilter(BLACK, PorterDuff.Mode.SRC_IN) // the sprite's shape, in black
        alpha = 45
    }
    private val dst = RectF()

    /** Switches to [newMap]. The first time a map is used its art is painted, which takes a moment. */
    fun setMap(newMap: GameMap) {
        if (newMap == map && art != null) return
        map = newMap
        art = MapArt.of(newMap)
        pencil = null
        spritePaint.colorFilter = null
        groundShader = art?.let { tiled(it.ground) }
        aroundShader = art?.surroundings?.let { tiled(it) }
        shimmerShader = art?.shimmer?.let { tiled(it) }
        groundSprites = art?.scene?.groundSprites.orEmpty()
        rimSprites = art?.scene?.rings?.flatMap { it.sprites }?.distinct().orEmpty()
        placeDrift(art?.scene?.drift)
        placeTraffic(art?.scene?.traffic)
        placedFor = null
    }

    private fun placeTraffic(t: Traffic?) {
        traffic = t
        val count = ((t?.count ?: 0) * (PERIOD / 100f) * (PERIOD / 100f)).roundToInt()
        val random = Random(map.id.hashCode() * 23L)
        val streets = if (t == null) 1 else (PERIOD / t.block).roundToInt() // PERIOD is a whole number of blocks
        carVertical = BooleanArray(count) { random.nextBoolean() }
        carDirection = FloatArray(count) { if (random.nextBoolean()) 1f else -1f }
        // Driving on the right: going down the screen keeps to the left of it, going right to the lower half.
        carLane = FloatArray(count) {
            val side = if (carVertical[it]) -carDirection[it] else carDirection[it]
            random.nextInt(streets) * t!!.block + side * t.lane
        }
        carStart = FloatArray(count) { random.nextFloat() * PERIOD }
        carSprite = Array(count) { t!!.cars[random.nextInt(t.cars.size)] }
    }

    private fun placeDrift(d: Drift?) {
        drift = d
        // Drift.count is per 100 x 100 cells; the pattern is larger, so twins never share the screen.
        val count = ((d?.count ?: 0) * (PERIOD / 100f) * (PERIOD / 100f)).roundToInt()
        val random = Random(map.id.hashCode() * 17L)
        driftX = FloatArray(count) { random.nextFloat() * PERIOD }
        driftY = FloatArray(count) { random.nextFloat() * PERIOD }
        driftPhase = FloatArray(count) { random.nextFloat() * 2 * PI.toFloat() }
        driftPace = FloatArray(count) { 0.75f + random.nextFloat() * 0.5f }
        driftSprite = Array(count) { d!!.sprites[random.nextInt(d.sprites.size)] }
        driftHalf = FloatArray(count) { driftSprite[it].size * (0.4f + random.nextFloat() * 0.2f) }
    }

    /** The map's falling things, for pictures of the map (empty on maps without any). */
    val driftSprites: List<MapSprite> get() = drift?.sprites.orEmpty()

    /** How they move, or null on maps without any. */
    val driftStyle: DriftStyle? get() = drift?.style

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

    /** The land around the page. The classic page has none: the screen's colour shows. */
    fun drawSurroundings(canvas: Canvas, view: RectF) {
        val shader = aroundShader ?: return
        texture.shader = shader
        // Moving the canvas (not the shader) slides the texture under a rectangle that stays put.
        val flow = art?.scene?.flow ?: 0f
        val dx = time * flow
        val dy = time * flow * 0.35f
        canvas.save()
        canvas.translate(dx, dy)
        canvas.drawRect(view.left - dx, view.top - dy, view.right - dx, view.bottom - dy, texture)
        canvas.restore()
        texture.shader = null
        drawTraffic(canvas, view)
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
            // Surf on the beach, breathing in and out.
            val surf = sin(time * 1.4f)
            line.color = ColorMath.withAlpha(WHITE, (175 + 50 * surf).toInt())
            line.strokeWidth = 1.1f + 0.25f * surf
            canvas.drawCircle(x, y + PAGE_THICKNESS * 0.5f, outer + 0.9f + 0.35f * surf, line)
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
        val scene = art?.scene
        if (shader == null || scene == null || scene.pencil) {
            paint.color = palette.neutralTile
            canvas.drawCircle(x, y, r, paint)
        }
        if (shader == null || scene == null) return
        if (scene.pencil) takePencil(palette.marker)
        texture.shader = shader
        texture.colorFilter = pencil
        texture.alpha = scene.textureAlpha
        canvas.drawCircle(x, y, r, texture)
        texture.alpha = 255
        texture.colorFilter = null
        texture.shader = null
        drawSprites(canvas, decor, view, art?.scene?.groundAlpha ?: 255)
        shimmerShader?.let { drawShimmer(canvas, it, x, y, r) }
    }

    private fun takePencil(color: Int) {
        if (pencil != null && pencilColor == color) return
        pencilColor = color
        pencil = PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN)
        spritePaint.colorFilter = pencil
    }

    /**
     * A clear line around the page: this far and no further. Over the land, which may reach the edge,
     * and under every trail. (x, y) is the page's centre and [r] its radius.
     */
    fun drawBorder(canvas: Canvas, x: Float, y: Float, r: Float, palette: PlayerPalette) {
        // Its soft shadow on the page, then the line, then ink on maps drawn with it.
        line.color = ColorMath.withAlpha(BLACK, 34)
        line.strokeWidth = Arena.BORDER * 0.6f
        canvas.drawCircle(x, y, r - Arena.BORDER * 1.3f, line)
        line.color = palette.border
        line.strokeWidth = Arena.BORDER
        canvas.drawCircle(x, y, r - Arena.BORDER / 2, line)
        map.inkLine?.let {
            line.color = it
            line.strokeWidth = INK_WIDTH * 0.6f
            canvas.drawCircle(x, y, r - Arena.BORDER, line)
        }
    }

    /**
     * Light glinting on the water: the same glints twice, drifting different ways (the second turned
     * a quarter round), each fading in and out, so they seem to sparkle.
     */
    private fun drawShimmer(canvas: Canvas, glints: BitmapShader, x: Float, y: Float, r: Float) {
        texture.shader = glints
        for (pass in 0..1) {
            val dx = if (pass == 0) time * 1.1f else 11f - time * 0.8f
            val dy = if (pass == 0) time * 0.45f else 7f + time * 0.9f
            texture.alpha = (150 + 80 * sin(time * (1.9f + pass * 0.6f) + pass * 2.1f)).toInt()
            canvas.save()
            if (pass == 1) canvas.rotate(90f, x, y) // the page is round: turning round its centre leaves it in place
            canvas.translate(dx, dy)
            canvas.drawCircle(x - dx, y - dy, r, texture)
            canvas.restore()
        }
        texture.alpha = 255
        texture.shader = null
    }

    /**
     * Leaves or petals drifting over [view], above the land and under every trail, so they never hide
     * one. They belong to the board (the camera moves past them) and repeat every [PERIOD] cells, so wherever it looks some are falling.
     */
    fun drawDrift(canvas: Canvas, view: RectF) {
        val d = drift ?: return
        val atlas = art?.atlas ?: return
        for (i in driftX.indices) {
            val pace = driftPace[i]
            val phase = driftPhase[i]
            val half = driftHalf[i]
            val sprite = driftSprite[i]
            val x0: Float
            val y0: Float
            val turn: Float
            val flip: Float
            var alpha = DRIFT_ALPHA
            when (d.style) {
                DriftStyle.FALL -> {
                    x0 = driftX[i] + d.side * pace * time + sin(time * 0.9f * pace + phase) * d.sway
                    y0 = driftY[i] + d.fall * pace * time
                    turn = (phase * 57.3f + time * d.spin * 360f * (if (i % 2 == 0) 1 else -1)) % 360f
                    // Tumbling: seen edge-on now and then, never quite vanishing.
                    val tumble = cos(time * 1.7f * pace + phase)
                    flip = if (tumble < 0f) -(0.3f + 0.7f * -tumble) else 0.3f + 0.7f * tumble
                }
                DriftStyle.FLUTTER -> {
                    // Loops of two slow waves at different speeds, plus a little bobbing.
                    val a = time * 0.5f * pace + phase
                    val b = time * 0.37f * pace + phase * 1.3f
                    x0 = driftX[i] + d.side * pace * time + sin(a) * d.sway
                    y0 = driftY[i] + d.fall * pace * time + cos(b) * d.sway * 0.7f + sin(time * 3f + phase) * 0.3f
                    val vx = d.side * pace + cos(a) * d.sway * 0.5f * pace
                    val vy = d.fall * pace - sin(b) * d.sway * 0.7f * 0.37f * pace
                    turn = atan2(vy, vx) * DEGREES + 90f // painted facing up
                    // Wings beating: folded up to nearly edge-on, then wide open.
                    flip = 0.2f + 0.8f * abs(sin(time * d.spin * PI.toFloat() * pace + phase))
                }
                DriftStyle.GUST -> {
                    x0 = driftX[i] + d.side * pace * time
                    y0 = driftY[i] + d.fall * pace * time + sin(time * 2.3f * pace + phase) * d.sway
                    turn = atan2(d.fall, d.side) * DEGREES + sin(time * 1.7f + phase) * 4f
                    flip = 1f + 0.25f * sin(time * 1.3f + phase) // streaks stretch and shrink
                    // Each streak comes and goes with the gusts.
                    val gust = sin(time * 0.7f * pace + phase)
                    if (gust < 0.05f) continue
                    alpha = (gust * DRIFT_ALPHA).toInt()
                }
            }
            driftPaint.alpha = alpha
            eachCopy(x0, y0, view) { x, y ->
                if (d.height > 0f) drawTurned(canvas, atlas, sprite, x + d.height * 0.5f, y + d.height, half, turn, flip, shadowPaint)
                drawTurned(canvas, atlas, sprite, x, y, half, turn, flip, driftPaint)
            }
        }
        driftPaint.alpha = DRIFT_ALPHA
    }

    /**
     * Cars along the streets around the page. Drawn with the surroundings, before the page, so it
     * hides them as they drive under its edge.
     */
    private fun drawTraffic(canvas: Canvas, view: RectF) {
        val t = traffic ?: return
        val atlas = art?.atlas ?: return
        for (i in carLane.indices) {
            val direction = carDirection[i]
            val along = carStart[i] + direction * t.speed * time
            val vertical = carVertical[i]
            val sprite = carSprite[i]
            val half = sprite.size / 2
            // Painted facing up: down is half a turn, right a quarter.
            val turn = if (vertical) (if (direction > 0f) 180f else 0f) else (if (direction > 0f) 90f else 270f)
            eachCopy(if (vertical) carLane[i] else along, if (vertical) along else carLane[i], view) { x, y ->
                drawTurned(canvas, atlas, sprite, x + 0.25f, y + 0.4f, half, turn, 1f, shadowPaint)
                drawTurned(canvas, atlas, sprite, x, y, half, turn, 1f, carPaint)
            }
        }
    }

    /** Calls [draw] for every copy of a repeating pattern's point (x0, y0) that is on or near the screen. */
    private inline fun eachCopy(x0: Float, y0: Float, view: RectF, draw: (Float, Float) -> Unit) {
        var x = Drifting.firstCopy(x0, view.left - DRIFT_MARGIN, PERIOD)
        while (x < view.right + DRIFT_MARGIN) {
            var y = Drifting.firstCopy(y0, view.top - DRIFT_MARGIN, PERIOD)
            while (y < view.bottom + DRIFT_MARGIN) {
                draw(x, y)
                y += PERIOD
            }
            x += PERIOD
        }
    }

    private fun drawTurned(canvas: Canvas, atlas: Bitmap, sprite: MapSprite, x: Float, y: Float, half: Float, degrees: Float, flip: Float, paint: Paint) {
        canvas.save()
        canvas.translate(x, y)
        canvas.rotate(degrees)
        canvas.scale(flip, 1f)
        dst.set(-half, -half, half, half)
        canvas.drawBitmap(atlas, sprite.src, dst, paint)
        canvas.restore()
    }

    /** The map's decorations for the ground. */
    var groundSprites: List<MapSprite> = emptyList()
        private set

    /** The map's decorations for around the page (empty on the classic page). */
    var rimSprites: List<MapSprite> = emptyList()
        private set

    /** One decoration, [size] cells across, centred on (x, y) and turned by [degrees]: for pictures of the map. */
    fun drawSprite(canvas: Canvas, sprite: MapSprite, x: Float, y: Float, size: Float, ground: Boolean, degrees: Float = 0f) {
        val atlas = art?.atlas ?: return
        spritePaint.alpha = if (ground) art?.scene?.groundAlpha ?: 255 else 255
        canvas.save()
        canvas.rotate(degrees, x, y)
        dst.set(x - size / 2, y - size / 2, x + size / 2, y + size / 2)
        canvas.drawBitmap(atlas, sprite.src, dst, spritePaint)
        canvas.restore()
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

        /** Falling leaves and cars repeat every this many cells, across and down (a whole number of city blocks). */
        private const val PERIOD = 160f

        /** Leaves this close outside the view are drawn too, so none pops in at the edge. */
        private const val DRIFT_MARGIN = 6f

        private const val DRIFT_ALPHA = 235
        private const val DEGREES = (180 / PI).toFloat()

        /** Decorations on the ground are drawn this much larger than their sprites' sizes. */
        private const val DECOR_SCALE = 1.3f

        /** The cartoon outline around the page and land, in board cells. */
        const val INK_WIDTH = 0.7f

        private const val WHITE = 0xFFFFFFFF.toInt()
        private const val BLACK = 0xFF000000.toInt()
    }
}
