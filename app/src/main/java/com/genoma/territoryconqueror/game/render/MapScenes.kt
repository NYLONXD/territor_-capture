package com.genoma.territoryconqueror.game.render

import androidx.core.graphics.PathParser
import com.genoma.territoryconqueror.effects.EffectsConfig.Arena
import com.genoma.territoryconqueror.map.MapKind
import java.util.Random
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * What every map looks like: its ground, what lies around the page, and the little things
 * scattered over both. Tiles are painted in board cells ([MapArt.TILE_CELLS] across), sprites in a
 * 100 x 100 box.
 *
 * Decorations stay quiet next to the players: small, in the ground's own family of colours, and
 * always under everyone's land, which paves over them.
 */
internal object MapScenes {

    private const val W = MapArt.TILE_CELLS
    private const val WHITE = 0xFFFFFFFF.toInt()
    private const val BLACK = 0xFF000000.toInt()
    private const val TAU = (2 * PI).toFloat()

    fun of(kind: MapKind): MapScene = when (kind) {
        MapKind.CLASSIC -> classic()
        MapKind.MEADOW -> meadow()
        MapKind.FOREST -> forest()
        MapKind.DESERT -> desert()
        MapKind.CITY -> city()
        MapKind.OCEAN -> ocean()
        MapKind.ANIME -> anime()
    }

    private fun a(color: Int, alpha: Int) = ColorMath.withAlpha(color, alpha)
    private fun Long.c() = toInt()

    // ---------------------------------------------------------------------------------------------
    // Classic: a sheet of paper with a little grain, and a few pencil doodles.
    // ---------------------------------------------------------------------------------------------

    private fun classic() = MapScene(
        seed = 7,
        groundBase = 0,
        ground = { r ->
            repeat(9) { blotch(r, 3f, 6f, a(WHITE, 26)) } // paper is never quite even
            repeat(620) { speck(r, 0.05f + r.nextFloat() * 0.08f, a(WHITE, 90 + r.nextInt(120))) }
            repeat(70) {
                // Fibres.
                val x = r.nextFloat() * W
                val y = r.nextFloat() * W
                val angle = r.nextFloat() * TAU
                val length = 0.5f + r.nextFloat() * 1.1f
                wrapped(x, y, 2f) { px, py -> line(px, py, px + cos(angle) * length, py + sin(angle) * length, 0.09f, a(WHITE, 130)) }
            }
        },
        groundSprites = DOODLES.map { path ->
            MapSprite(5f) { shapeLine(WHITE, 5.5f) { addPath(PathParser.createPathFromPathData(path)) } }
        },
        spacing = Arena.DOODLE_SPACING,
        density = Arena.DOODLE_DENSITY,
        groundAlpha = (Arena.DOODLE_OPACITY * 255).toInt(),
        pencil = true,
        textureAlpha = (Arena.GRAIN_OPACITY * 255).toInt(),
        rings = emptyList(),
    )

    /** What a bored pencil draws in the margin: one line each, in SVG path syntax on a 100 x 100 square. */
    private val DOODLES = listOf(
        "M50 14 L61 40 L88 42 L67 60 L74 87 L50 72 L26 87 L33 60 L12 42 L39 40 Z", // star
        "M52 50 C58 44 66 52 60 60 C52 70 36 62 38 48 C40 32 62 26 74 40 C86 56 76 82 52 84 C28 84 14 64 20 42", // spiral
        "M26 70 C10 70 10 50 26 50 C26 32 50 28 56 42 C70 34 84 44 78 56 C92 58 90 70 78 70 Z", // cloud
        "M12 48 L88 16 L62 84 L46 58 Z M88 16 L46 58 L44 80 L55 67", // paper plane
        "M50 82 C20 60 12 44 18 30 C26 14 44 18 50 34 C56 18 74 14 82 30 C88 44 80 60 50 82 Z", // heart
        "M50 34 A16 16 0 1 1 49.9 34 M50 12 V22 M50 78 V88 M12 50 H22 M78 50 H88 M23 23 L30 30 M70 70 L77 77 M77 23 L70 30 M30 70 L23 77", // sun
        "M50 14 A36 36 0 1 1 49.9 14 M38 40 V47 M62 40 V47 M34 60 C42 72 58 72 66 60", // smile
        "M12 66 C30 30 56 30 52 52 C48 68 34 58 44 44 C56 30 74 34 86 44 M72 32 L88 45 L70 54", // looping arrow
        "M38 14 V86 M62 14 V86 M14 38 H86 M14 62 H86 M18 18 L31 31 M31 18 L18 31 M75 67 A7 7 0 1 1 74.9 67", // noughts and crosses
        "M50 41 C36 14 64 14 50 41 M58 47 C82 28 92 56 58 51 M55 58 C82 74 62 94 52 59 M45 58 C36 94 16 74 43 56 M42 50 C8 56 18 28 42 46", // flower
    )

    // ---------------------------------------------------------------------------------------------
    // Meadow: fresh grass in mowed stripes, daisies, clover, hedges all round.
    // ---------------------------------------------------------------------------------------------

    private fun meadow(): MapScene {
        val bush = MapSprite(12f, big = true) { bush(0xFFF7F3E8.c()) }
        val berryBush = MapSprite(11f, big = true) { bush(0xFFE8505B.c()) }
        return MapScene(
            seed = 11,
            groundBase = 0xFFA8D87C.c(),
            ground = { r ->
                for (i in 0 until 4 step 2) rect(i * 8f, 0f, i * 8f + 8f, W, 0x12FFFFFF) // mowed stripes
                repeat(280) { blade(r, if (r.nextBoolean()) a(0xFF86BE5C.c(), 170) else a(0xFFC4E99B.c(), 170)) }
                repeat(30) { speck(r, 0.12f, a(0xFFE8F7D2.c(), 170)) }
            },
            aroundBase = 0xFF6FA64E.c(),
            around = { r ->
                repeat(14) { blotch(r, 2f, 4f, a(0xFF5E9440.c(), 150)) }
                repeat(10) { blotch(r, 2f, 3.5f, a(0xFF86BC62.c(), 120)) }
                repeat(320) { blade(r, if (r.nextBoolean()) a(0xFF5C9140.c(), 180) else a(0xFF83B961.c(), 170)) }
                repeat(14) {
                    val x = r.nextFloat() * W
                    val y = r.nextFloat() * W
                    val petal = if (r.nextBoolean()) 0xFFFFF6D8.c() else 0xFFFFD84A.c()
                    wrapped(x, y, 1f) { px, py ->
                        circle(px, py, 0.17f, petal)
                        circle(px + 0.5f, py + 0.3f, 0.15f, petal)
                        circle(px + 0.1f, py + 0.6f, 0.16f, petal)
                    }
                }
            },
            groundSprites = listOf(
                MapSprite(2.2f, 3f) { daisy() },
                MapSprite(2.4f, 2f) { flowers(0xFFFFD43B.c(), 0xFFF29A1F.c()) },
                MapSprite(2.2f, 1.5f) { flowers(0xFFF7A8C8.c(), 0xFFFFE07A.c()) },
                MapSprite(2.5f, 2f) { clover() },
                MapSprite(3f, 4f) { tuft(0xFF79B94F.c(), 0xFF5E9C3B.c(), 0xFF9BD36C.c()) },
                MapSprite(2.2f, 1f) { pebbles(0xFFB7BBB0.c(), 0xFFD9DCD4.c()) },
            ),
            spacing = 8f,
            density = 0.75f,
            rings = listOf(
                RimRing(gap = 4.5f, spacing = 8.5f, sprites = listOf(bush, bush, berryBush), keep = 0.95f),
                RimRing(gap = 15f, spacing = 14f, sprites = listOf(bush, berryBush), keep = 0.55f),
            ),
            drift = Drift(
                sprites = listOf(
                    MapSprite(3.2f) { butterfly(0xFFFFD84A.c(), 0xFF3B2E1E.c(), 0xFFFFF6D0.c()) }, // brimstone
                    MapSprite(3f) { butterfly(0xFF6CB8F5.c(), 0xFF23395E.c(), WHITE) }, // blue
                    MapSprite(3.4f) { butterfly(0xFFF5993B.c(), 0xFF2E1E12.c(), WHITE) }, // monarch
                    MapSprite(2.9f) { butterfly(WHITE, 0xFF7E8592.c(), 0xFF3A3A3A.c()) }, // cabbage white
                ),
                count = 3,
                style = DriftStyle.FLUTTER,
                fall = 0.25f,
                side = 0.5f,
                sway = 7f,
                spin = 3f,
                height = 2.8f,
            ),
        )
    }

    private fun Brush.daisy() {
        circle(54f, 56f, 34f, a(0xFF2E5A1C.c(), 45))
        for (i in 0 until 7) turned(i * 360f / 7, 50f, 50f) { oval(50f, 28f, 10f, 20f, WHITE) }
        for (i in 0 until 7) turned(i * 360f / 7, 50f, 50f) { line(50f, 38f, 50f, 20f, 1.6f, a(0xFFD8D3C4.c(), 200)) }
        circle(50f, 50f, 13f, 0xFFFFC43A.c())
        circle(47f, 47f, 6f, 0xFFFFE08A.c())
    }

    private fun Brush.flowers(petal: Int, middle: Int) {
        for ((x, y, s) in listOf(Triple(33f, 38f, 1f), Triple(67f, 42f, 0.85f), Triple(48f, 69f, 0.9f))) {
            circle(x + 2f, y + 3f, 17f * s, a(0xFF2E5A1C.c(), 40))
            for (k in 0 until 5) turned(k * 72f, x, y) { circle(x, y - 9f * s, 8.5f * s, petal) }
            circle(x, y, 6f * s, middle)
        }
    }

    private fun Brush.clover() {
        val leaf = 0xFF5DA63F.c()
        line(50f, 52f, 60f, 88f, 3.5f, 0xFF4E8F35.c())
        for (k in 0 until 3) turned(k * 120f, 50f, 50f) {
            circle(43f, 30f, 13f, leaf)
            circle(57f, 30f, 13f, leaf)
            shape(leaf) {
                moveTo(31f, 34f)
                lineTo(50f, 52f)
                lineTo(69f, 34f)
                close()
            }
            line(50f, 48f, 50f, 24f, 2.2f, a(0xFFB9E39A.c(), 180))
        }
    }

    private fun Brush.tuft(dark: Int, darker: Int, light: Int) {
        oval(50f, 86f, 28f, 7f, a(0xFF2E5A1C.c(), 50))
        val blades = listOf(
            floatArrayOf(40f, 12f, 32f), floatArrayOf(45f, 28f, 12f), floatArrayOf(52f, 54f, 6f),
            floatArrayOf(57f, 74f, 14f), floatArrayOf(61f, 88f, 36f), floatArrayOf(47f, 40f, 24f), floatArrayOf(54f, 64f, 26f),
        )
        blades.forEachIndexed { i, (base, tipX, tipY) ->
            shape(if (i >= 5) light else if (i % 2 == 0) dark else darker) {
                moveTo(base - 5f, 88f)
                quadTo(base - 2f, (88f + tipY) / 2, tipX, tipY)
                quadTo(base + 3f, (88f + tipY) / 2, base + 5f, 88f)
                close()
            }
        }
    }

    private fun Brush.pebbles(stone: Int, shine: Int) {
        for ((x, y, s) in listOf(Triple(38f, 56f, 1f), Triple(64f, 46f, 0.75f), Triple(60f, 70f, 0.55f))) {
            oval(x + 2f, y + 4f, 17f * s, 11f * s, a(BLACK, 40))
            oval(x, y, 17f * s, 11f * s, stone)
            oval(x - 5f * s, y - 4f * s, 7f * s, 4f * s, shine)
        }
    }

    /** A butterfly seen from above, facing up, wings open. */
    private fun Brush.butterfly(wing: Int, edge: Int, spots: Int) {
        for (side in listOf(-1f, 1f)) {
            // Each wing in its edge colour first, a little larger: an outline.
            oval(50f + side * 22f, 36f, 24f, 19f, edge, side * -20f)
            oval(50f + side * 17f, 63f, 17.5f, 15.5f, edge, side * 25f)
        }
        for (side in listOf(-1f, 1f)) {
            oval(50f + side * 22f, 36f, 20.5f, 15.5f, wing, side * -20f)
            oval(50f + side * 17f, 63f, 14f, 12f, wing, side * 25f)
            circle(50f + side * 30f, 30f, 4.2f, spots)
            circle(50f + side * 20f, 38f, 3f, spots)
            circle(50f + side * 18f, 66f, 3.2f, spots)
        }
        oval(50f, 50f, 4.5f, 23f, 0xFF3A2A1E.c())
        circle(50f, 26f, 5f, 0xFF3A2A1E.c())
        line(48.5f, 24f, 41f, 9f, 1.8f, 0xFF3A2A1E.c())
        line(51.5f, 24f, 59f, 9f, 1.8f, 0xFF3A2A1E.c())
        circle(41f, 9f, 2.4f, 0xFF3A2A1E.c())
        circle(59f, 9f, 2.4f, 0xFF3A2A1E.c())
    }

    private fun Brush.bush(dots: Int) {
        oval(54f, 64f, 44f, 32f, a(BLACK, 60))
        val lumps = listOf(
            floatArrayOf(32f, 54f, 20f), floatArrayOf(52f, 38f, 23f), floatArrayOf(70f, 54f, 21f),
            floatArrayOf(50f, 66f, 21f), floatArrayOf(28f, 40f, 15f), floatArrayOf(72f, 36f, 15f),
        )
        for ((x, y, r) in lumps) circle(x, y, r, 0xFF4A8A36.c())
        for ((x, y, r) in lumps) circle(x - r * 0.22f, y - r * 0.28f, r * 0.64f, 0xFF5C9F42.c())
        for ((x, y, r) in lumps) circle(x - r * 0.38f, y - r * 0.42f, r * 0.28f, a(0xFF8FCB6A.c(), 200))
        for ((x, y) in listOf(40f to 46f, 60f to 30f, 66f to 60f, 30f to 58f, 52f to 56f, 78f to 44f)) {
            circle(x, y, 3.2f, dots)
            circle(x, y, 1.2f, 0xFFFFD84A.c())
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Forest: a mossy clearing, mushrooms and ferns, treetops all round.
    // ---------------------------------------------------------------------------------------------

    private fun forest(): MapScene {
        val oak = MapSprite(18f, big = true) { treetop(0xFF2E6A36.c(), 0xFF3B7E41.c(), 0xFF4C9450.c()) }
        val darkOak = MapSprite(16f, big = true) { treetop(0xFF285E33.c(), 0xFF33723C.c(), 0xFF428A4A.c()) }
        val pine = MapSprite(15f, big = true) { pine() }
        return MapScene(
            seed = 23,
            groundBase = 0xFF6E9A55.c(),
            ground = { r ->
                repeat(18) { blotch(r, 1.5f, 4f, if (it % 2 == 0) a(0xFF7DAA60.c(), 150) else a(0xFF5F8A48.c(), 150)) }
                repeat(40) { speck(r, 0.15f, a(0xFF8DB86C.c(), 170)) }
                val litter = intArrayOf(0xFF8A6A3A.c(), 0xFFB97A35.c(), 0xFFCFA14A.c(), 0xFF7E5530.c())
                repeat(90) {
                    val x = r.nextFloat() * W
                    val y = r.nextFloat() * W
                    val color = a(litter[r.nextInt(litter.size)], 175)
                    val turn = r.nextFloat() * 180f
                    wrapped(x, y, 0.5f) { px, py -> oval(px, py, 0.34f, 0.18f, color, turn) }
                }
                repeat(12) {
                    val x = r.nextFloat() * W
                    val y = r.nextFloat() * W
                    val length = 0.8f + r.nextFloat() * 0.8f
                    val angle = r.nextFloat() * TAU
                    wrapped(x, y, length) { px, py -> line(px, py, px + cos(angle) * length, py + sin(angle) * length, 0.1f, a(0xFF5E4428.c(), 160)) }
                }
            },
            aroundBase = 0xFF22402A.c(),
            around = { r ->
                // Treetops seen from above, in three layers.
                for ((count, color, size) in listOf(Triple(30, 0xFF284A2F.c(), 2.6f), Triple(24, 0xFF2F5C37.c(), 2.2f), Triple(16, 0xFF387041.c(), 1.8f))) {
                    repeat(count) {
                        val x = r.nextFloat() * W
                        val y = r.nextFloat() * W
                        val radius = size + r.nextFloat() * size * 0.7f
                        wrapped(x, y, radius * 1.4f) { px, py ->
                            circle(px + radius * 0.25f, py + radius * 0.3f, radius, a(BLACK, 70))
                            circle(px, py, radius, color)
                            circle(px - radius * 0.3f, py - radius * 0.3f, radius * 0.55f, a(0xFF6FB26F.c(), 55))
                        }
                    }
                }
            },
            groundSprites = listOf(
                MapSprite(2.8f, 1.6f) { mushroom(50f, 50f, 1f, 0xFFD8443A.c(), dots = true) },
                MapSprite(3f, 1.2f) {
                    mushroom(36f, 58f, 0.7f, 0xFFA86B3C.c(), dots = false)
                    mushroom(62f, 46f, 0.85f, 0xFFB97A45.c(), dots = false)
                },
                MapSprite(4.6f, 2f) { fern() },
                MapSprite(2.6f, 3f) { fallenLeaves() },
                MapSprite(4.4f, 0.7f) { stump() },
                MapSprite(3.6f, 1f) { mossyRock() },
                MapSprite(3f, 1.5f) { tuft(0xFF4F8A3B.c(), 0xFF3F7531.c(), 0xFF6CA552.c()) },
            ),
            spacing = 8.5f,
            density = 0.7f,
            rings = listOf(
                RimRing(gap = 6f, spacing = 10f, sprites = listOf(oak, darkOak, pine)),
                RimRing(gap = 18f, spacing = 13f, sprites = listOf(oak, pine), keep = 0.85f),
            ),
            drift = Drift(
                sprites = listOf(
                    MapSprite(2.4f) { leaf(0xFFE08A3A.c(), 0xFFB86A26.c()) },
                    MapSprite(2.2f) { leaf(0xFFE9BC45.c(), 0xFFC0952C.c()) },
                    MapSprite(2.4f) { leaf(0xFFC8553A.c(), 0xFF9C3F2A.c()) },
                    MapSprite(2.1f) { leaf(0xFF86B24E.c(), 0xFF628C36.c()) },
                ),
                count = 9,
                fall = 4.2f,
                side = 2f,
                sway = 1.8f,
                spin = 0.3f,
                height = 2.4f,
            ),
        )
    }

    /** One falling leaf, pointing right, with its midrib and stalk. */
    private fun Brush.leaf(color: Int, vein: Int) {
        shape(color) {
            moveTo(10f, 50f)
            cubicTo(28f, 22f, 66f, 20f, 92f, 50f)
            cubicTo(66f, 80f, 28f, 78f, 10f, 50f)
            close()
        }
        line(6f, 50f, 84f, 50f, 3f, vein)
        for (k in 0 until 3) {
            val x = 30f + k * 16f
            line(x, 50f, x + 10f, 38f, 2f, vein)
            line(x, 50f, x + 10f, 62f, 2f, vein)
        }
        oval(40f, 40f, 14f, 5f, a(WHITE, 60), -10f)
    }

    private fun Brush.mushroom(x: Float, y: Float, s: Float, cap: Int, dots: Boolean) {
        canvas.save()
        canvas.translate(x, y)
        canvas.scale(s, s)
        oval(2f, 34f, 26f, 7f, a(BLACK, 55))
        roundRect(-9f, -2f, 9f, 34f, 8f, 0xFFF1E4C8.c())
        roundRect(2f, 0f, 9f, 34f, 6f, 0xFFDCCBA8.c())
        shape(cap) {
            moveTo(-32f, 4f)
            cubicTo(-32f, -36f, 32f, -36f, 32f, 4f)
            quadTo(0f, 12f, -32f, 4f)
            close()
        }
        oval(-12f, -18f, 10f, 6f, a(WHITE, 90), -25f)
        if (dots) {
            circle(-16f, -10f, 5.5f, WHITE)
            circle(4f, -20f, 6.5f, WHITE)
            circle(18f, -6f, 4.5f, WHITE)
            circle(-2f, -3f, 3.5f, WHITE)
        }
        canvas.restore()
    }

    private fun Brush.fern() {
        circle(53f, 54f, 40f, a(BLACK, 35))
        for (i in 0 until 6) turned(i * 60f + 15f, 50f, 50f) {
            line(50f, 50f, 50f, 8f, 2.6f, 0xFF3D7030.c())
            for (k in 1..7) {
                val y = 50f - k * 5.6f
                val length = 9f * (1f - k / 9f)
                oval(50f - length * 0.6f, y, length * 0.65f, 2.6f, 0xFF4F8A3B.c(), 25f)
                oval(50f + length * 0.6f, y, length * 0.65f, 2.6f, 0xFF5A9645.c(), -25f)
            }
        }
    }

    private fun Brush.fallenLeaves() {
        for ((x, y, turn, color) in listOf(
            Leaf(38f, 42f, -30f, 0xFFD98B3A.c()),
            Leaf(62f, 56f, 40f, 0xFFE0B341.c()),
            Leaf(46f, 68f, 10f, 0xFFB8532F.c()),
        )) {
            oval(x + 1.5f, y + 2.5f, 16f, 8.5f, a(BLACK, 40), turn)
            oval(x, y, 16f, 8.5f, color, turn)
            turned(turn, x, y) { line(x - 13f, y, x + 13f, y, 1.6f, a(BLACK, 55)) }
        }
    }

    private data class Leaf(val x: Float, val y: Float, val turn: Float, val color: Int)

    private fun Brush.stump() {
        circle(54f, 57f, 33f, a(BLACK, 55))
        for (angle in listOf(20f, 140f, 250f)) turned(angle, 50f, 50f) { roundRect(50f, 44f, 86f, 56f, 6f, 0xFF6E4A2C.c()) }
        circle(50f, 50f, 30f, 0xFF7A5232.c())
        circle(50f, 50f, 25f, 0xFFCBA477.c())
        for (r in listOf(19f, 12.5f, 6f)) ring(50f, 50f, r, 1.8f, 0xFFAA8459.c())
        line(50f, 50f, 66f, 38f, 1.8f, 0xFF8E6A44.c())
        oval(30f, 36f, 9f, 6f, 0xFF6E9A4A.c(), -30f)
    }

    private fun Brush.mossyRock() {
        oval(53f, 62f, 34f, 22f, a(BLACK, 55))
        oval(50f, 56f, 33f, 23f, 0xFF878C85.c())
        oval(46f, 50f, 25f, 15f, 0xFFA2A69E.c())
        oval(42f, 40f, 16f, 8f, 0xFF6E9A4A.c(), -10f)
        circle(58f, 38f, 6f, 0xFF7FAE55.c())
        circle(32f, 46f, 5f, 0xFF6E9A4A.c())
    }

    private fun Brush.treetop(main: Int, mid: Int, light: Int) {
        circle(56f, 58f, 42f, a(BLACK, 80))
        val lumps = ArrayList<FloatArray>()
        for (k in 0 until 8) {
            val angle = k * TAU / 8 + 0.3f
            lumps += floatArrayOf(50f + cos(angle) * 26f, 50f + sin(angle) * 26f, 16f + (k % 3) * 1.5f)
        }
        lumps += floatArrayOf(50f, 50f, 30f)
        for ((x, y, r) in lumps) circle(x, y, r, main)
        for ((x, y, r) in lumps) circle(x - 3f, y - 4f, r * 0.7f, mid)
        circle(40f, 38f, 16f, light)
        circle(35f, 33f, 7f, a(0xFF79C070.c(), 200))
    }

    private fun Brush.pine() {
        circle(55f, 57f, 42f, a(BLACK, 80))
        star(50f, 50f, 9, 44f, 30f, 0xFF1C5538.c())
        star(50f, 50f, 9, 33f, 22f, 0xFF266B45.c(), degrees = -70f)
        star(50f, 50f, 9, 21f, 14f, 0xFF338052.c(), degrees = -90f)
        circle(50f, 50f, 5f, 0xFF4A9A62.c())
    }

    // ---------------------------------------------------------------------------------------------
    // Desert: warm sand in wind ripples, cacti and sandstone, dunes all round.
    // ---------------------------------------------------------------------------------------------

    private fun desert(): MapScene {
        val mesa = MapSprite(16f, big = true) { mesa() }
        val tallCactus = MapSprite(10f, big = true) { cactus() }
        val boulder = MapSprite(8f) { sandstone() }
        return MapScene(
            seed = 37,
            groundBase = 0xFFF3DFAE.c(),
            ground = { r ->
                val phases = FloatArray(16) { r.nextFloat() * TAU } // drawn once: the rows are painted three times
                verticallyWrapped {
                    for (row in 0 until 8) {
                        val y0 = row * 4f + 1.5f
                        val p1 = phases[row * 2]
                        val p2 = phases[row * 2 + 1]
                        val wave = { x: Float -> y0 + 0.55f * sin(TAU * x / 16 + p1) + 0.25f * sin(TAU * x / 8 + p2) }
                        shapeLine(a(0xFFE2C68A.c(), 230), 0.3f) { curve(wave) }
                        shapeLine(a(0xFFFDF1D3.c(), 220), 0.17f) { curve { wave(it) - 0.32f } }
                    }
                }
                repeat(380) { speck(r, 0.07f + r.nextFloat() * 0.04f, if (r.nextBoolean()) a(0xFFD2B479.c(), 150) else a(0xFFFFF8E6.c(), 160)) }
            },
            aroundBase = 0xFFE0B573.c(),
            around = { r ->
                val phases = FloatArray(8) { r.nextFloat() * TAU }
                verticallyWrapped {
                    for (row in 0 until 4) {
                        val y0 = row * 8f + 2f
                        val p1 = phases[row * 2]
                        val p2 = phases[row * 2 + 1]
                        val ridge = { x: Float -> y0 + 2.2f * sin(TAU * x / W + p1) + 0.6f * sin(TAU * x / 16 + p2) }
                        // The shady side of each dune.
                        shape(a(0xFFC99A58.c(), 150)) {
                            curve(ridge)
                            var x = W + 1f
                            while (x >= -1f) {
                                lineTo(x, ridge(x) + 2.4f + 0.8f * sin(TAU * x / W + p2))
                                x -= 0.5f
                            }
                            close()
                        }
                        shapeLine(a(0xFFF3D398.c(), 230), 0.32f) { curve(ridge) }
                        shapeLine(a(0xFFD3A86A.c(), 140), 0.16f) { curve { ridge(it) + 4.2f } }
                        shapeLine(a(0xFFD3A86A.c(), 120), 0.16f) { curve { ridge(it) + 5.6f } }
                    }
                }
                repeat(220) { speck(r, 0.09f, if (r.nextBoolean()) a(0xFFC9995A.c(), 150) else a(0xFFF4D9A6.c(), 150)) }
            },
            groundSprites = listOf(
                MapSprite(6.5f, 1f) { cactus() },
                MapSprite(3.4f, 1.5f) { barrelCactus() },
                MapSprite(3.8f, 1.5f) { sandstone() },
                MapSprite(2.2f, 2f) { pebbles(0xFFC9A27A.c(), 0xFFE2C49C.c()) },
                MapSprite(3.4f, 2f) { shrub() },
            ),
            spacing = 10f,
            density = 0.6f,
            rings = listOf(
                RimRing(gap = 6f, spacing = 15f, sprites = listOf(mesa, tallCactus, boulder), keep = 0.75f),
                RimRing(gap = 19f, spacing = 20f, sprites = listOf(mesa, tallCactus), keep = 0.6f),
            ),
            drift = Drift(
                sprites = listOf(
                    MapSprite(10f) { dustStreak(seed = 1) },
                    MapSprite(8f) { dustStreak(seed = 2) },
                    MapSprite(3.6f) { blownGrains() },
                    MapSprite(3.2f) { blownGrains() },
                ),
                count = 10,
                style = DriftStyle.GUST,
                fall = 1.2f,
                side = 13f,
                sway = 0.6f,
            ),
        )
    }

    private fun Brush.cactus() {
        val green = 0xFF5FA24B.c()
        val dark = 0xFF4A8A3A.c()
        oval(58f, 88f, 24f, 6f, a(BLACK, 60))
        roundRect(20f, 34f, 33f, 60f, 6.5f, green)
        roundRect(20f, 50f, 46f, 62f, 6f, green)
        roundRect(67f, 24f, 80f, 50f, 6.5f, green)
        roundRect(54f, 42f, 80f, 54f, 6f, green)
        roundRect(39f, 10f, 61f, 90f, 11f, green)
        for (x in listOf(45f, 50f, 55f)) line(x, 18f, x, 84f, 1.6f, dark)
        line(26.5f, 38f, 26.5f, 56f, 1.4f, dark)
        line(73.5f, 28f, 73.5f, 46f, 1.4f, dark)
        line(43f, 20f, 43f, 80f, 2.2f, a(0xFF86C26A.c(), 200))
        circle(50f, 11f, 4.5f, 0xFFF2708F.c())
        circle(50f, 11f, 1.8f, 0xFFFFE07A.c())
    }

    private fun Brush.barrelCactus() {
        oval(54f, 80f, 30f, 9f, a(BLACK, 55))
        circle(50f, 54f, 30f, 0xFF62A34C.c())
        for (k in 0 until 10) {
            val angle = k * TAU / 10
            line(50f + cos(angle) * 6f, 54f + sin(angle) * 6f, 50f + cos(angle) * 28f, 54f + sin(angle) * 28f, 1.6f, 0xFF4C8A3B.c())
        }
        circle(42f, 46f, 10f, a(0xFF8CC86F.c(), 140))
        for (k in 0 until 5) {
            val angle = k * TAU / 5
            circle(50f + cos(angle) * 8f, 32f + sin(angle) * 4f, 5f, 0xFFF5D547.c())
        }
        circle(50f, 32f, 4f, 0xFFF27FA0.c())
    }

    private fun Brush.sandstone() {
        oval(54f, 70f, 36f, 14f, a(BLACK, 60))
        shape(0xFFC98852.c()) {
            moveTo(16f, 66f)
            cubicTo(14f, 40f, 34f, 26f, 52f, 28f)
            cubicTo(74f, 28f, 88f, 44f, 86f, 64f)
            quadTo(52f, 76f, 16f, 66f)
            close()
        }
        shape(0xFFDDA46A.c()) {
            moveTo(24f, 50f)
            cubicTo(28f, 36f, 42f, 30f, 54f, 31f)
            cubicTo(68f, 32f, 78f, 40f, 80f, 50f)
            quadTo(52f, 56f, 24f, 50f)
            close()
        }
        line(30f, 61f, 72f, 62f, 1.5f, a(0xFFAF6E3F.c(), 200))
    }

    private fun Brush.shrub() {
        oval(52f, 72f, 28f, 9f, a(BLACK, 50))
        val tips = listOf(22f to 36f, 34f to 22f, 50f to 16f, 66f to 22f, 78f to 34f, 30f to 50f, 72f to 48f)
        for ((x, y) in tips) line(50f, 70f, x, y, 2.6f, 0xFF8C7448.c())
        for ((x, y) in tips) {
            circle(x, y, 3.4f, 0xFF9EA35A.c())
            circle((x + 50f) / 2 + 3f, (y + 70f) / 2, 2.6f, 0xFFB5B46A.c())
        }
    }

    /** A wisp of sand on the wind, blowing right: pale haze with grains along it. */
    private fun Brush.dustStreak(seed: Int) {
        oval(50f, 50f, 47f, 8f, a(0xFFD9B070.c(), 45))
        for (k in 0 until 5) {
            val off = k - 2
            val wave = sin((k + seed) * 1.7f) * 3f
            oval(50f + off * 12f, 50f + wave, 26f - abs(off) * 4f, 5f - abs(off) * 0.8f, a(0xFFFFF3D6.c(), 80))
        }
        oval(52f, 49f, 40f, 2.6f, a(0xFFFFF8E8.c(), 110))
        for (k in 0 until 11) {
            val x = 10f + k * 7.6f
            val y = 50f + ((k * 37 + seed * 11) % 9 - 4)
            line(x - 4f, y, x, y, 1f, a(0xFFC99A5C.c(), 90))
            circle(x, y, 1.3f, a(0xFFC99A5C.c(), 200))
        }
    }

    /** A few grains of sand flying right, each with a short trail. */
    private fun Brush.blownGrains() {
        for (k in 0 until 7) {
            val x = 18f + k * 11f
            val y = 50f + ((k * 29) % 13 - 6) * 2f
            line(x - 12f, y, x, y, 2f, a(0xFFC99A5C.c(), 110))
            circle(x, y, 2.6f, a(0xFFB98A50.c(), 230))
        }
    }

    private fun Brush.mesa() {
        oval(56f, 70f, 44f, 20f, a(BLACK, 70))
        shape(0xFFB96F40.c()) {
            moveTo(10f, 64f)
            lineTo(16f, 36f)
            lineTo(30f, 26f)
            lineTo(66f, 22f)
            lineTo(86f, 32f)
            lineTo(92f, 60f)
            quadTo(52f, 78f, 10f, 64f)
            close()
        }
        shape(0xFFDB9B60.c()) {
            moveTo(18f, 38f)
            lineTo(31f, 28f)
            lineTo(65f, 24f)
            lineTo(84f, 33f)
            lineTo(78f, 42f)
            lineTo(30f, 45f)
            close()
        }
        line(14f, 52f, 90f, 50f, 1.6f, a(0xFFA35E34.c(), 220))
        line(18f, 60f, 88f, 58f, 1.6f, a(0xFFA35E34.c(), 200))
        line(32f, 30f, 62f, 27f, 1.4f, a(0xFFF0C08A.c(), 220))
    }

    // ---------------------------------------------------------------------------------------------
    // City: a paved plaza downtown, rooftops and streets all round, cars driving by.
    // ---------------------------------------------------------------------------------------------

    /** Streets run every this many cells, both ways, centred on its multiples ([Traffic] drives there). */
    private const val BLOCK = 16f

    private val ROOFS = intArrayOf(
        0xFFC97B5A.toInt(), 0xFF8E9AAB.toInt(), 0xFFD9C6A5.toInt(), 0xFF9FC2B4.toInt(),
        0xFFE2D08F.toInt(), 0xFFB9A3C9.toInt(), 0xFFA7ADB5.toInt(), 0xFFD69A86.toInt(),
    )

    private fun city(): MapScene {
        val streetTree = MapSprite(6.5f) { streetTree() }
        return MapScene(
            seed = 97,
            groundBase = 0xFFD9D5CD.c(),
            ground = { r ->
                // Paving slabs, 2 cells square in a running bond, a few a shade lighter or darker.
                for (row in 0 until 16) for (col in 0 until 16) {
                    val shade = r.nextFloat()
                    val color = when {
                        shade < 0.14f -> 0xFFCFCAC1.c()
                        shade > 0.86f -> 0xFFE2DED7.c()
                        else -> continue
                    }
                    val x = col * 2f + (row % 2) + 1f
                    val y = row * 2f + 1f
                    wrapped(x, y, 1f) { px, py -> rect(px - 0.94f, py - 0.94f, px + 0.94f, py + 0.94f, color) }
                }
                val joint = 0xFFC2BDB4.c()
                for (row in 0..16) line(0f, row * 2f, W, row * 2f, 0.12f, joint)
                for (row in 0 until 16) for (col in 0..16) {
                    val x = col * 2f + (row % 2)
                    line(x, row * 2f, x, row * 2f + 2f, 0.12f, joint)
                }
                repeat(10) { blotch(r, 0.8f, 2f, a(0xFFBDB8AE.c(), 70)) }
                repeat(140) { speck(r, 0.06f, a(0xFF9E998F.c(), 110)) }
            },
            aroundBase = 0xFF5E636B.c(),
            around = { r ->
                repeat(160) { speck(r, 0.07f, a(0xFF4E525A.c(), 140)) }
                // Four blocks between streets 4 cells wide, centred on 0 and 16.
                for (by in 0..1) for (bx in 0..1) cityBlock(r, bx * BLOCK + 2f, by * BLOCK + 2f, BLOCK - 4f)
                roadMarkings()
            },
            groundSprites = listOf(
                MapSprite(2.4f, 2f) { manhole() },
                MapSprite(2.2f, 1f) { drainGrate() },
                MapSprite(3.8f, 1.2f) { bench() },
                MapSprite(4.2f, 1.5f) { planter() },
                MapSprite(2.4f, 1f) { lamp() },
                MapSprite(2.8f, 1.5f) { pigeons() },
                MapSprite(1.8f, 0.8f) { hydrant() },
            ),
            spacing = 9f,
            density = 0.6f,
            rings = listOf(RimRing(gap = 3.2f, spacing = 10f, sprites = listOf(streetTree), keep = 0.85f)),
            drift = Drift(
                sprites = listOf(
                    MapSprite(3.4f) { flyingPigeon(0xFFA3A8B0.c()) },
                    MapSprite(3.2f) { flyingPigeon(0xFFB7B2AA.c()) },
                ),
                count = 2,
                style = DriftStyle.FLUTTER,
                fall = 1.5f,
                side = 3.5f,
                sway = 3f,
                spin = 2.5f,
                height = 4f,
            ),
            traffic = Traffic(
                cars = listOf(
                    MapSprite(3.4f) { car(0xFFE2483D.c()) },
                    MapSprite(3.4f) { car(0xFF3A7BD5.c()) },
                    MapSprite(3.4f) { car(0xFFF2F2F2.c()) },
                    MapSprite(3.4f) { car(0xFF3FA36B.c()) },
                    MapSprite(3.6f) { car(0xFFF5C531.c(), taxi = true) },
                ),
                count = 12,
                block = BLOCK,
                lane = 0.95f,
                speed = 8f,
            ),
        )
    }

    /** One block: a sidewalk round it, then a park or one to four buildings seen from above. */
    private fun Brush.cityBlock(r: Random, x: Float, y: Float, size: Float) {
        rect(x, y, x + size, y + size, 0xFFB9BCC1.c())
        val kerb = 0xFF9EA2A8.c()
        line(x, y, x + size, y, 0.16f, kerb)
        line(x, y + size, x + size, y + size, 0.16f, kerb)
        line(x, y, x, y + size, 0.16f, kerb)
        line(x + size, y, x + size, y + size, 0.16f, kerb)
        val l = x + 0.9f
        val t = y + 0.9f
        val e = size - 1.8f
        if (r.nextFloat() < 0.2f) {
            park(r, l, t, e)
        } else {
            val cut = 0.4f + r.nextFloat() * 0.2f
            val parts = when (r.nextInt(4)) {
                0 -> listOf(floatArrayOf(l, t, l + e, t + e))
                1 -> listOf(floatArrayOf(l, t, l + e * cut, t + e), floatArrayOf(l + e * cut, t, l + e, t + e))
                2 -> listOf(floatArrayOf(l, t, l + e, t + e * cut), floatArrayOf(l, t + e * cut, l + e, t + e))
                else -> listOf(
                    floatArrayOf(l, t, l + e * cut, t + e * 0.5f), floatArrayOf(l + e * cut, t, l + e, t + e * 0.5f),
                    floatArrayOf(l, t + e * 0.5f, l + e * 0.45f, t + e), floatArrayOf(l + e * 0.45f, t + e * 0.5f, l + e, t + e),
                )
            }
            for ((pl, pt, pr, pb) in parts) building(r, pl + 0.15f, pt + 0.15f, pr - 0.15f, pb - 0.15f)
        }
        // A few trees on the sidewalk.
        repeat(1 + r.nextInt(3)) {
            val along = 1f + r.nextFloat() * (size - 2f)
            val (tx, ty) = when (r.nextInt(4)) {
                0 -> (x + along) to (y + 0.45f)
                1 -> (x + along) to (y + size - 0.45f)
                2 -> (x + 0.45f) to (y + along)
                else -> (x + size - 0.45f) to (y + along)
            }
            circle(tx + 0.25f, ty + 0.3f, 0.85f, a(BLACK, 60))
            circle(tx, ty, 0.85f, 0xFF4F9A48.c())
            circle(tx - 0.25f, ty - 0.25f, 0.4f, 0xFF6DB85C.c())
        }
    }

    /** A building from above: its shadow, the roof inside a parapet, and what stands on the roof. */
    private fun Brush.building(r: Random, l: Float, t: Float, right: Float, b: Float) {
        rect(l + 0.45f, t + 0.55f, right + 0.45f, b + 0.55f, a(BLACK, 70))
        val roof = ROOFS[r.nextInt(ROOFS.size)]
        rect(l, t, right, b, ColorMath.lerp(roof, BLACK, 0.22f))
        rect(l + 0.3f, t + 0.3f, right - 0.3f, b - 0.3f, roof)
        val w = right - l
        val h = b - t
        fun spot(margin: Float) = (l + margin + r.nextFloat() * (w - 2 * margin)) to (t + margin + r.nextFloat() * (h - 2 * margin))
        when (r.nextInt(5)) {
            0 -> { // solar panels
                val (sx, sy) = spot(1.6f)
                for (k in 0 until 3) for (m in 0 until 2) {
                    rect(sx - 1.3f + k * 0.9f, sy - 0.9f + m * 0.95f, sx - 0.5f + k * 0.9f, sy - 0.05f + m * 0.95f, 0xFF2F4B78.c())
                }
            }
            1 -> if (w > 3f && h > 3f) { // a little roof garden
                rect(l + 0.8f, t + 0.8f, right - 0.8f, b - 0.8f, 0xFF7DB85A.c())
                repeat(4) {
                    val (gx, gy) = spot(1.2f)
                    circle(gx, gy, 0.45f, 0xFF4F9A48.c())
                }
            }
            2 -> { // water tank
                val (wx, wy) = spot(1.2f)
                circle(wx + 0.2f, wy + 0.25f, 0.8f, a(BLACK, 60))
                circle(wx, wy, 0.8f, 0xFF8A6446.c())
                ring(wx, wy, 0.55f, 0.12f, 0xFF6B4A32.c())
            }
            else -> Unit
        }
        repeat(1 + r.nextInt(3)) { // air conditioning units
            val (ax, ay) = spot(0.9f)
            rect(ax - 0.45f + 0.15f, ay - 0.35f + 0.2f, ax + 0.45f + 0.15f, ay + 0.35f + 0.2f, a(BLACK, 50))
            rect(ax - 0.45f, ay - 0.35f, ax + 0.45f, ay + 0.35f, 0xFFD4D7DB.c())
            ring(ax, ay, 0.22f, 0.08f, 0xFF8E939A.c())
        }
        if (r.nextFloat() < 0.35f) {
            val (kx, ky) = spot(1f)
            rect(kx - 0.5f, ky - 0.3f, kx + 0.5f, ky + 0.3f, 0xFFA9D3E8.c()) // skylight
        }
    }

    private fun Brush.park(r: Random, l: Float, t: Float, e: Float) {
        rect(l, t, l + e, t + e, 0xFF7DB85A.c())
        line(l, t, l + e, t + e, 0.5f, 0xFFE6DCC4.c())
        line(l + e, t, l, t + e, 0.5f, 0xFFE6DCC4.c())
        circle(l + e / 2, t + e / 2, 1.2f, 0xFFE6DCC4.c())
        circle(l + e / 2, t + e / 2, 0.6f, 0xFF7FC6E0.c()) // a little fountain
        repeat(7) {
            val px = l + 0.8f + r.nextFloat() * (e - 1.6f)
            val py = t + 0.8f + r.nextFloat() * (e - 1.6f)
            circle(px + 0.25f, py + 0.3f, 0.8f, a(BLACK, 50))
            circle(px, py, 0.8f, 0xFF4F9A48.c())
            circle(px - 0.25f, py - 0.25f, 0.35f, 0xFF6DB85C.c())
        }
    }

    /** Dashed lines down the middle of every street, and zebra crossings by every junction. */
    private fun Brush.roadMarkings() {
        val paint = a(0xFFEDE7CF.c(), 210)
        val centres = listOf(0f, BLOCK, 2 * BLOCK)
        for (c in centres) {
            for (start in listOf(4f, BLOCK + 4f)) {
                var d = start
                while (d + 1.2f <= start + 8.2f) {
                    line(c, d, c, d + 1.2f, 0.18f, paint) // down a street
                    line(d, c, d + 1.2f, c, 0.18f, paint) // across one
                    d += 2.2f
                }
            }
        }
        for (ix in centres) for (iy in centres) {
            for (side in listOf(-1f, 1f)) {
                val near = 2.3f * side
                val far = 3.4f * side
                for (k in 0 until 6) {
                    val across = -1.4f + k * 0.56f
                    line(ix + across, iy + near, ix + across, iy + far, 0.3f, paint) // on the street above/below
                    line(ix + near, iy + across, ix + far, iy + across, 0.3f, paint) // on the street left/right
                }
            }
        }
    }

    private fun Brush.manhole() {
        circle(50f, 50f, 40f, 0xFF7D8188.c())
        ring(50f, 50f, 38f, 4f, 0xFF63676E.c())
        for (k in -2..2) {
            line(50f + k * 12f, 22f, 50f + k * 12f, 78f, 2.5f, 0xFF6E737A.c())
            line(22f, 50f + k * 12f, 78f, 50f + k * 12f, 2.5f, 0xFF6E737A.c())
        }
        arc(50f, 50f, 34f, 200f, 70f, 3f, a(WHITE, 70))
    }

    private fun Brush.drainGrate() {
        roundRect(18f, 30f, 82f, 70f, 6f, 0xFF6F737A.c())
        for (k in 0 until 6) line(26f + k * 9.6f, 36f, 26f + k * 9.6f, 64f, 4f, 0xFF44484E.c())
    }

    private fun Brush.bench() {
        roundRect(14f, 34f, 92f, 76f, 6f, a(BLACK, 50))
        for (end in listOf(14f, 80f)) roundRect(end, 28f, end + 6f, 70f, 2f, 0xFF4E5258.c())
        for (k in 0 until 4) roundRect(10f, 30f + k * 10f, 90f, 37f + k * 10f, 2.5f, if (k % 2 == 0) 0xFFB07A47.c() else 0xFFA06C3D.c())
    }

    private fun Brush.planter() {
        circle(54f, 56f, 34f, a(BLACK, 55))
        circle(50f, 52f, 32f, 0xFFC9C2B6.c())
        ring(50f, 52f, 30f, 3f, 0xFFA9A296.c())
        circle(50f, 52f, 26f, 0xFF7A5A3A.c())
        for ((x, y, r) in listOf(Triple(42f, 46f, 14f), Triple(58f, 44f, 13f), Triple(50f, 58f, 14f), Triple(50f, 48f, 15f))) circle(x, y, r, 0xFF4F9A48.c())
        circle(44f, 42f, 7f, 0xFF6DB85C.c())
        for ((x, y) in listOf(40f to 54f, 60f to 50f, 52f to 38f)) circle(x, y, 2.6f, 0xFFF29BB8.c())
    }

    private fun Brush.lamp() {
        circle(50f, 50f, 34f, a(0xFFFFF3B0.c(), 60))
        circle(53f, 54f, 14f, a(BLACK, 60))
        circle(50f, 50f, 14f, 0xFF4A4E55.c())
        circle(50f, 50f, 9f, 0xFFFFF3B0.c())
    }

    private fun Brush.pigeons() {
        for ((x, y, turn) in listOf(Triple(30f, 40f, -20f), Triple(66f, 36f, 30f), Triple(48f, 70f, 170f))) {
            oval(x + 2f, y + 3f, 14f, 8f, a(BLACK, 45), turn)
            oval(x, y, 14f, 8f, 0xFF8E939C.c(), turn)
            oval(x - 2f, y, 9f, 6f, 0xFFA3A8B0.c(), turn) // folded wing
            turned(turn, x, y) {
                circle(x + 13f, y, 5.5f, 0xFF6E737C.c())
                arc(x + 13f, y, 5.5f, 120f, 120f, 2f, 0xFF5FA38A.c()) // the green sheen on its neck
                circle(x + 19f, y, 1.6f, 0xFFE59A3B.c())
            }
        }
    }

    private fun Brush.hydrant() {
        circle(54f, 56f, 24f, a(BLACK, 55))
        circle(26f, 52f, 9f, 0xFFB8352D.c())
        circle(74f, 52f, 9f, 0xFFB8352D.c())
        circle(50f, 52f, 22f, 0xFFD9443A.c())
        circle(50f, 50f, 13f, 0xFFE8665C.c())
        circle(50f, 50f, 4f, 0xFFB8352D.c())
    }

    private fun Brush.streetTree() {
        circle(56f, 58f, 40f, a(BLACK, 70))
        roundRect(30f, 30f, 70f, 70f, 4f, 0xFF6F737A.c()) // the grate round its trunk
        for ((x, y, r) in listOf(Triple(36f, 44f, 20f), Triple(62f, 40f, 20f), Triple(56f, 64f, 21f), Triple(36f, 62f, 17f), Triple(50f, 50f, 24f))) circle(x, y, r, 0xFF3F8A3E.c())
        for ((x, y, r) in listOf(Triple(36f, 44f, 12f), Triple(62f, 40f, 12f), Triple(50f, 50f, 14f))) circle(x - 3f, y - 4f, r, 0xFF57A44C.c())
        circle(40f, 38f, 6f, a(0xFF8FD27A.c(), 200))
    }

    /** A car from above, facing up. */
    private fun Brush.car(body: Int, taxi: Boolean = false) {
        roundRect(35f, 15f, 71f, 91f, 12f, a(BLACK, 60))
        roundRect(32f, 12f, 68f, 88f, 12f, body)
        val glass = 0xFF2B3440.c()
        roundRect(36f, 28f, 64f, 42f, 5f, glass)
        roundRect(37f, 68f, 63f, 78f, 4f, glass)
        roundRect(37f, 42f, 63f, 68f, 6f, ColorMath.lerp(body, WHITE, 0.18f)) // roof
        line(40f, 31f, 47f, 31f, 2f, a(WHITE, 120)) // light on the windscreen
        circle(39f, 15f, 3f, 0xFFFFF6C2.c())
        circle(61f, 15f, 3f, 0xFFFFF6C2.c())
        roundRect(36f, 84f, 44f, 88f, 1.5f, 0xFFD93030.c())
        roundRect(56f, 84f, 64f, 88f, 1.5f, 0xFFD93030.c())
        if (taxi) {
            roundRect(42f, 50f, 58f, 58f, 2f, WHITE)
            for (k in 0 until 3) rect(44f + k * 4.5f, 52f, 46f + k * 4.5f, 56f, 0xFF2B2B2B.c())
        }
    }

    /** A pigeon in flight, from above, facing up, wings spread. */
    private fun Brush.flyingPigeon(wing: Int) {
        for (side in listOf(-1f, 1f)) {
            oval(50f + side * 25f, 46f, 25f, 9f, wing, side * 12f)
            oval(50f + side * 42f, 49f, 8f, 6f, 0xFF6E737C.c(), side * 12f) // dark wing tips
        }
        oval(50f, 74f, 9f, 9f, 0xFF7E838C.c()) // tail
        oval(50f, 52f, 8f, 20f, 0xFF8E939C.c())
        circle(50f, 30f, 7f, 0xFF6E737C.c())
        arc(50f, 30f, 7f, 20f, 140f, 2.4f, 0xFF5FA38A.c())
        circle(50f, 23f, 1.8f, 0xFFE59A3B.c())
    }

    // ---------------------------------------------------------------------------------------------
    // Ocean: a turquoise lagoon inside a beach, little islands in the open sea.
    // ---------------------------------------------------------------------------------------------

    private fun ocean(): MapScene {
        val palm = MapSprite(16f, big = true) { palmIsland() }
        val rock = MapSprite(6f) { seaRock() }
        return MapScene(
            seed = 53,
            groundBase = 0xFF5BCDB5.c(),
            ground = { r ->
                repeat(14) { blotch(r, 2f, 5f, if (it % 2 == 0) a(0xFF6CDAC3.c(), 130) else a(0xFF4BC0A8.c(), 120)) }
                val phases = FloatArray(8) { r.nextFloat() * TAU }
                verticallyWrapped {
                    for (row in 0 until 8) {
                        val y0 = row * 4f + 2f
                        val p = phases[row]
                        shapeLine(a(0xFF78DEC8.c(), 120), 0.22f) { curve { x -> y0 + 0.5f * sin(TAU * x / 16 + p) } }
                    }
                }
                repeat(24) {
                    // Light caught by the waves on the sandy floor.
                    val x = r.nextFloat() * W
                    val y = r.nextFloat() * W
                    val size = 0.8f + r.nextFloat() * 0.7f
                    val corners = FloatArray(12) { k -> (if (k % 2 == 0) 0.75f else 1f) * size * (0.8f + r.nextFloat() * 0.4f) }
                    wrapped(x, y, size * 1.3f) { px, py ->
                        shapeLine(a(WHITE, 50), 0.14f) {
                            for (k in 0 until 6) {
                                val angle = k * TAU / 6
                                val cx = px + cos(angle) * corners[k * 2]
                                val cy = py + sin(angle) * corners[k * 2 + 1]
                                if (k == 0) moveTo(cx, cy) else lineTo(cx, cy)
                            }
                            close()
                        }
                    }
                }
            },
            shimmer = { r ->
                repeat(40) {
                    val x = r.nextFloat() * W
                    val y = r.nextFloat() * W
                    val radius = 0.5f + r.nextFloat() * 0.6f
                    val start = r.nextFloat() * 360f
                    val sweep = 70f + r.nextFloat() * 50f
                    val alpha = 70 + r.nextInt(40)
                    wrapped(x, y, radius + 0.2f) { px, py -> arc(px, py, radius, start, sweep, 0.15f, a(WHITE, alpha)) }
                }
            },
            aroundBase = 0xFF1C6FA6.c(),
            around = { r ->
                repeat(12) { blotch(r, 3f, 6f, a(0xFF165F95.c(), 160)) }
                repeat(10) { blotch(r, 2f, 5f, a(0xFF2A83BC.c(), 120)) }
                repeat(36) {
                    val x = r.nextFloat() * W
                    val y = r.nextFloat() * W
                    val radius = 0.9f + r.nextFloat() * 0.5f
                    val alpha = 100 + r.nextInt(50)
                    wrapped(x, y, radius + 0.3f) { px, py -> arc(px, py, radius, 200f, 140f, 0.22f, a(WHITE, alpha)) }
                }
            },
            groundSprites = listOf(
                MapSprite(2.6f, 2f) { starfish() },
                MapSprite(2.3f, 2f) { shell() },
                MapSprite(4.2f, 1.6f) { seaweed() },
                MapSprite(4.4f, 1.4f) { coral() },
                MapSprite(3.2f, 1f) {
                    oval(52f, 58f, 30f, 20f, 0xFF3F9C8C.c())
                    oval(48f, 52f, 22f, 13f, 0xFF56B4A2.c())
                },
            ),
            spacing = 10f,
            density = 0.6f,
            groundAlpha = 215, // under water
            rings = listOf(
                RimRing(gap = 11f, spacing = 26f, sprites = listOf(palm, rock, palm), keep = 0.7f),
                RimRing(gap = 28f, spacing = 36f, sprites = listOf(palm, rock), keep = 0.5f),
            ),
            flow = 0.9f,
        )
    }

    private fun Brush.starfish() {
        star(50f, 50f, 5, 40f, 17f, 0xFFF08A4B.c())
        star(50f, 50f, 5, 28f, 11f, 0xFFF6A469.c())
        for (k in 0 until 5) {
            val angle = -PI.toFloat() / 2 + k * TAU / 5
            for (d in listOf(14f, 24f)) circle(50f + cos(angle) * d, 50f + sin(angle) * d, 2.2f, 0xFFFFD6A8.c())
        }
    }

    private fun Brush.shell() {
        fan(50f, 74f, 40f, 205f, 130f, 0xFFF6BBA8.c())
        for (k in 0 until 7) {
            val angle = (210f + k * 20f) * PI.toFloat() / 180f
            line(50f, 74f, 50f + cos(angle) * 38f, 74f + sin(angle) * 38f, 1.6f, 0xFFE09A86.c())
        }
        roundRect(42f, 70f, 58f, 82f, 4f, 0xFFE8A894.c())
    }

    private fun Brush.seaweed() {
        for ((x, color) in listOf(38f to 0xFF2F8A5E.c(), 52f to 0xFF3B9C6C.c(), 64f to 0xFF55B784.c())) {
            shapeLine(color, 6f) {
                moveTo(x, 92f)
                quadTo(x - 12f, 72f, x, 52f)
                quadTo(x + 12f, 32f, x - 2f, 10f)
            }
        }
    }

    private fun Brush.coral() {
        val branch = 0xFFF27FA0.c()
        val branches = listOf(
            floatArrayOf(50f, 86f, 50f, 56f), floatArrayOf(50f, 62f, 30f, 36f), floatArrayOf(50f, 58f, 70f, 30f),
            floatArrayOf(30f, 36f, 22f, 18f), floatArrayOf(30f, 36f, 38f, 15f), floatArrayOf(70f, 30f, 62f, 12f), floatArrayOf(70f, 30f, 82f, 20f),
        )
        for ((x1, y1, x2, y2) in branches) line(x1, y1, x2, y2, 7f, branch)
        for ((x, y) in listOf(22f to 18f, 38f to 15f, 62f to 12f, 82f to 20f)) circle(x, y, 5f, 0xFFFBA9C0.c())
    }

    private fun Brush.palmIsland() {
        ring(50f, 50f, 31f, 3f, a(WHITE, 180))
        circle(50f, 52f, 28f, 0xFFE0C68E.c())
        circle(50f, 50f, 27f, 0xFFF2DEAA.c())
        star(56f, 56f, 7, 30f, 10f, a(BLACK, 50))
        for (k in 0 until 7) turned(k * 360f / 7 + 10f, 50f, 50f) {
            oval(50f, 30f, 7.5f, 19f, 0xFF3C9A4A.c())
            line(50f, 46f, 50f, 14f, 1.4f, 0xFF2A7A38.c())
        }
        circle(50f, 50f, 6f, 0xFF7A5230.c())
        for ((x, y) in listOf(46f to 48f, 54f to 47f, 50f to 54f)) circle(x, y, 3.2f, 0xFF5E3E22.c())
    }

    private fun Brush.seaRock() {
        ring(50f, 52f, 36f, 4f, a(WHITE, 170))
        oval(50f, 52f, 30f, 22f, 0xFF5E7C86.c())
        oval(45f, 45f, 20f, 12f, 0xFF7895A0.c())
    }

    // ---------------------------------------------------------------------------------------------
    // Anime: an island in the sky, cherry blossom pink in manga dots, ink outlines, clouds.
    // ---------------------------------------------------------------------------------------------

    private const val INK = 0xFF2E2346
    private const val SAKURA = 0xFFFFB3C9

    private fun anime(): MapScene {
        val sakura = MapSprite(18f, big = true) { sakuraTree() }
        return MapScene(
            seed = 71,
            groundBase = 0xFFFFE4EC.c(),
            ground = { r ->
                // Screentone: a grid of dots that swell and shrink across the page.
                val step = W / 20
                for (row in 0 until 20) for (col in 0 until 20) {
                    val x = col * step + if (row % 2 == 1) step / 2 else 0f
                    val y = row * step + step / 2
                    val k = 0.5f + 0.5f * sin(TAU * x / W) * cos(TAU * y / W)
                    val radius = 0.09f + 0.13f * k
                    wrapped(x, y, radius) { px, py -> circle(px, py, radius, 0xFFF8C4D4.c()) }
                }
                repeat(26) {
                    val x = r.nextFloat() * W
                    val y = r.nextFloat() * W
                    val turn = r.nextFloat() * 180f
                    wrapped(x, y, 0.5f) { px, py -> oval(px, py, 0.34f, 0.2f, a(0xFFFFADC4.c(), 210), turn) }
                }
            },
            aroundBase = 0xFFBCD3FF.c(),
            around = { r ->
                repeat(8) { blotch(r, 3f, 6f, a(0xFFD3E2FF.c(), 150)) }
                // Two big clouds per tile, each its own shape: a flat-ish row of puffs and a few on top.
                for (cloud in 0 until 2) {
                    val x = (cloud + r.nextFloat() * 0.6f) * W / 2
                    val y = (cloud * 0.5f + 0.15f + r.nextFloat() * 0.25f) * W
                    val width = 4.5f + r.nextFloat() * 3f
                    val puffs = List(6) { k -> floatArrayOf(-width + k * width * 0.4f, r.nextFloat() * 0.6f, 1.5f + r.nextFloat() * 0.8f) } +
                        List(3) { floatArrayOf((r.nextFloat() - 0.5f) * width, -1.4f - r.nextFloat() * 0.8f, 2f + r.nextFloat() * 1f) }
                    wrapped(x, y, width + 4f) { px, py ->
                        for ((dx, dy, size) in puffs) circle(px + dx, py + dy + 0.5f, size, 0xFFA7BEF0.c())
                        for ((dx, dy, size) in puffs) circle(px + dx, py + dy, size + 0.22f, INK.c())
                        for ((dx, dy, size) in puffs) circle(px + dx, py + dy, size, WHITE)
                    }
                }
                repeat(14) {
                    val x = r.nextFloat() * W
                    val y = r.nextFloat() * W
                    wrapped(x, y, 0.6f) { px, py -> star(px, py, 4, 0.5f, 0.12f, a(WHITE, 220)) }
                }
            },
            groundSprites = listOf(
                MapSprite(2.6f, 3f) { blossom() },
                MapSprite(2.2f, 3f) { loosePetals() },
                MapSprite(2.2f, 1.4f) {
                    star(50f, 50f, 4, 44f, 10f, INK.c())
                    star(50f, 50f, 4, 38f, 7f, WHITE)
                    star(50f, 50f, 4, 18f, 4f, 0xFFFFD1E0.c())
                },
                MapSprite(1.9f, 0.6f) { heart() },
            ),
            spacing = 8f,
            density = 0.7f,
            rings = listOf(
                RimRing(gap = 5f, spacing = 15f, sprites = listOf(sakura), keep = 0.75f),
                RimRing(gap = 21f, spacing = 22f, sprites = listOf(sakura), keep = 0.45f),
            ),
            drift = Drift(
                sprites = listOf(
                    MapSprite(1.9f) { fallingPetal(SAKURA.c()) },
                    MapSprite(1.7f) { fallingPetal(0xFFFFCCDA.c()) },
                ),
                count = 14,
                fall = 3f,
                side = 2.6f,
                sway = 2.4f,
                spin = 0.45f,
                height = 1.6f,
            ),
        )
    }

    private fun Brush.blossom() {
        for (k in 0 until 5) turned(k * 72f, 50f, 50f) { oval(50f, 28f, 14f, 19.5f, INK.c()) }
        for (k in 0 until 5) turned(k * 72f, 50f, 50f) { oval(50f, 28f, 11.5f, 17f, SAKURA.c()) }
        for (k in 0 until 5) turned(k * 72f, 50f, 50f) {
            oval(50f, 31f, 5f, 8f, 0xFFFFD9E4.c())
            line(46f, 12f, 50f, 16f, 2f, INK.c())
            line(50f, 16f, 54f, 12f, 2f, INK.c())
        }
        circle(50f, 50f, 9f, INK.c())
        circle(50f, 50f, 7f, 0xFFFFE07A.c())
        for (k in 0 until 5) {
            val angle = -PI.toFloat() / 2 + (k + 0.5f) * TAU / 5
            circle(50f + cos(angle) * 12f, 50f + sin(angle) * 12f, 2f, 0xFFE8557F.c())
        }
    }

    private fun Brush.loosePetals() {
        for ((x, y, turn) in listOf(Triple(34f, 40f, -20f), Triple(64f, 34f, 50f), Triple(52f, 66f, 15f))) {
            oval(x, y, 15f, 10f, INK.c(), turn)
            oval(x, y, 12.5f, 7.5f, SAKURA.c(), turn)
            oval(x - 3f, y - 2f, 5f, 3f, 0xFFFFD9E4.c(), turn)
        }
    }

    /** A cherry petal, notched at its tip, with an ink outline. */
    private fun Brush.fallingPetal(color: Int) {
        val petal: android.graphics.Path.() -> Unit = {
            moveTo(50f, 90f)
            cubicTo(16f, 70f, 18f, 22f, 40f, 14f)
            lineTo(50f, 24f)
            lineTo(60f, 14f)
            cubicTo(82f, 22f, 84f, 70f, 50f, 90f)
            close()
        }
        shapeLine(INK.c(), 6f, petal)
        shape(color, petal)
        oval(44f, 46f, 7f, 16f, a(WHITE, 120), 10f)
    }

    private fun Brush.heart() {
        val heart: android.graphics.Path.() -> Unit = {
            moveTo(50f, 84f)
            cubicTo(8f, 58f, 16f, 18f, 50f, 36f)
            cubicTo(84f, 18f, 92f, 58f, 50f, 84f)
            close()
        }
        shapeLine(INK.c(), 7f, heart)
        shape(0xFFFF8FB1.c(), heart)
        oval(36f, 40f, 6f, 4f, a(WHITE, 190), -30f)
    }

    private fun Brush.sakuraTree() {
        circle(56f, 58f, 42f, a(0xFF5A4A8A.c(), 70))
        val lumps = ArrayList<FloatArray>()
        for (k in 0 until 8) {
            val angle = k * TAU / 8 + 0.2f
            lumps += floatArrayOf(50f + cos(angle) * 26f, 50f + sin(angle) * 26f, 16f + (k % 3) * 1.4f)
        }
        lumps += floatArrayOf(50f, 50f, 29f)
        for ((x, y, r) in lumps) circle(x, y, r + 3f, INK.c())
        for ((x, y, r) in lumps) circle(x, y, r, 0xFFFFB7CC.c())
        for ((x, y, r) in lumps) circle(x + 3f, y + 4f, r * 0.7f, 0xFFF59DB8.c())
        for ((x, y, r) in lumps) circle(x - 4f, y - 5f, r * 0.45f, 0xFFFFD3E0.c())
        for (k in 0 until 12) {
            val angle = k * 2.4f
            val d = 10f + (k * 7 % 25)
            circle(50f + cos(angle) * d, 50f + sin(angle) * d, 2.2f, WHITE)
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Helpers for tiles (board cells, wrapping round the edges)
    // ---------------------------------------------------------------------------------------------

    /** One blade of grass. */
    private fun Brush.blade(r: Random, color: Int) {
        val x = r.nextFloat() * W
        val y = r.nextFloat() * W
        val length = 0.45f + r.nextFloat() * 0.4f
        val lean = (r.nextFloat() - 0.5f) * 0.7f
        val dx = sin(lean) * length
        val dy = -cos(lean) * length
        wrapped(x, y, 1f) { px, py -> line(px, py, px + dx, py + dy, 0.11f, color) }
    }

    /** A tiny dot: grain of sand, fleck of moss. */
    private fun Brush.speck(r: Random, radius: Float, color: Int) {
        val x = r.nextFloat() * W
        val y = r.nextFloat() * W
        wrapped(x, y, radius) { px, py -> circle(px, py, radius, color) }
    }

    /** A soft patch of a slightly different shade. */
    private fun Brush.blotch(r: Random, minRadius: Float, maxRadius: Float, color: Int) {
        val x = r.nextFloat() * W
        val y = r.nextFloat() * W
        val radius = minRadius + r.nextFloat() * (maxRadius - minRadius)
        wrapped(x, y, radius) { px, py -> soft(px, py, radius, color) }
    }

    /** A line across the whole tile, y = [f] (x). Seamless when [f] repeats every tile. */
    private fun android.graphics.Path.curve(f: (Float) -> Float) {
        var x = -1f
        moveTo(x, f(x))
        while (x < W + 1f) {
            x += 0.5f
            lineTo(x, f(x))
        }
    }

    /** Draws [block] three times, a tile apart vertically, so rows near the top and bottom edges join up. */
    private inline fun Brush.verticallyWrapped(block: Brush.() -> Unit) {
        for (offset in listOf(-W, 0f, W)) {
            canvas.save()
            canvas.translate(0f, offset)
            block()
            canvas.restore()
        }
    }
}
